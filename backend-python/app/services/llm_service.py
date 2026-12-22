"""
【文件定位】LLM 服务：提示词构造 → 模型调用 → JSON 解析 → 结论规整 → 信用分兜底

【结构化输出】提示词强约束 + ChatOpenAI 的 response_format={"type":"json_object"}
              （见 _ensure_llm），不是 function calling；返回后 json.loads 失败即降级。

【重试】ChatOpenAI 自身 max_retries=0，重试由 _invoke_with_retry 自己做（指数退避，封顶 4s）。

【金额来源】invoice_amount / contract_limit / contract_amount 全部来自业务库字段（Java 传入），
          模型不做金额抽取，只做"是否超限 + 条款引用"的判断。
"""

import json
import logging
import time
from decimal import Decimal
from typing import List, Optional

from langchain_openai import ChatOpenAI
from langchain_core.messages import HumanMessage, SystemMessage

from app.config import settings
from app.models.risk_models import RiskItem, RiskReviewResult, RiskLevel

logger = logging.getLogger(__name__)

MODE_LLM = "LLM"
MODE_NUMERIC_FALLBACK = "NUMERIC_FALLBACK"

# 提示词里最关键的四条硬约束：
# 1) 只输出 JSON（解析失败会直接降级）；2) 页码不得编造，无法确定必须是 null；
# 3) 信用分 <60 不得给低风险、<40 不得低于高风险；4) 一条风险只描述一个问题。
SYSTEM_PROMPT = """你是一位专业的财务法务合同风控审查专家。

你的任务是：
1. 阅读下方提供的【合同条款上下文】，提取其中关于"单次付款上限"或"付款金额限制"的关键数值。
2. 将提取的合同限额与请求中的【发票金额】进行交叉比对。
3. 给出风控分析结论。
4. contract_reference 必须引用合同条款上下文里标注的真实页码，格式为“第4页第3条”；无法确定页码时置为 null，禁止编造页码。
5. risks 数组输出所有发现的风险项（可以是 0~N 条），每条包含 type、severity、page、evidence、suggestion；page 必须是上下文中的真实页码，无法确定时为 null。

输出要求：
- 必须严格返回 JSON 格式，不得包含任何额外的解释文本。
- 如果合同条款上下文中找不到任何付款金额限制，则 contract_limit 设为 null，risk_level 为 "低风险"，risks 输出空数组。
- system_contract_limit 是业务系统结构化字段中的合同单次付款上限，若该值存在且条款中也有约定，请说明二者是否一致。
- 一条风险项只描述一个独立问题，不要把多个问题合并成一条，也不要把同一个问题拆成多条。
- 供应商信用分低于 60 时，最终 risk_level 不得低于"中风险"；低于 40 时不得低于"高风险"，并在 risk_description 中说明信用因素。

JSON 输出格式（示例，请勿输出注释）：
{
  "is_match": false,
  "invoice_amount": "55000.00",
  "contract_limit": "50000.00",
  "risk_level": "高风险",
  "risk_description": "详细的中文风险描述",
  "contract_reference": "第4页第3条",
  "risks": [
    {
      "type": "金额超限",
      "severity": "高风险",
      "page": 4,
      "evidence": "第4页第3条约定单次付款上限为50000元",
      "suggestion": "暂停付款并提交法务复核付款条款"
    }
  ]
}

风险等级判定规则（只能输出：低风险 / 中风险 / 高风险）：
- 低风险：发票金额 ≤ 合同限额，或合同未明确规定限额
- 中风险：发票金额超过合同限额 ≤ 10%
- 高风险：发票金额超过合同限额 > 10% 或缺失关键金额字段

合同条款上下文：
====================
__CONTRACT_CONTEXT__
====================

发票金额（价税合计）：__INVOICE_AMOUNT__
业务系统合同单次付款上限：__CONTRACT_LIMIT__
合同总金额：__CONTRACT_AMOUNT__
供应商信用分（0-100，空表示未提供）：__SUPPLIER_CREDIT__
"""

RISK_LEVEL_ALIASES = {
    "低风险": RiskLevel.LOW,
    "低": RiskLevel.LOW,
    "LOW": RiskLevel.LOW,
    "中风险": RiskLevel.MEDIUM,
    "中": RiskLevel.MEDIUM,
    "MEDIUM": RiskLevel.MEDIUM,
    "高风险": RiskLevel.HIGH,
    "高": RiskLevel.HIGH,
    "HIGH": RiskLevel.HIGH,
}


def normalize_risk_level(value) -> RiskLevel:
    # 模型可能返回 "高风险" / "高" / "HIGH"，这里统一映射；
    # 无法识别时按低风险处理，后面还会被信用分规则再兜一次
    if isinstance(value, RiskLevel):
        return value
    if value is None:
        return RiskLevel.LOW
    text = str(value).strip()
    return RISK_LEVEL_ALIASES.get(text, RISK_LEVEL_ALIASES.get(text.upper(), RiskLevel.LOW))


class LlmService:
    def __init__(self):
        self._llm = None

    def _ensure_llm(self):
        # 懒加载单例：未配置 API Key 时抛错，由调用方转降级，而不是启动即失败
        if self._llm is None:
            if not settings.OPENAI_API_KEY:
                raise RuntimeError("OPENAI_API_KEY not configured")
            self._llm = ChatOpenAI(
                model=settings.OPENAI_MODEL,
                openai_api_key=settings.OPENAI_API_KEY,
                openai_api_base=settings.OPENAI_API_BASE,
                temperature=0.1,
                timeout=settings.LLM_REQUEST_TIMEOUT,
                max_retries=0,
                # 强约束模型返回 JSON 对象，降低解析失败概率
                model_kwargs={"response_format": {"type": "json_object"}},
            )
        return self._llm

    @property
    def llm(self):
        return self._ensure_llm()

    def analyze_risk(
        self,
        invoice_amount: str,
        contract_context: str,
        contract_limit: Optional[Decimal] = None,
        contract_amount: Optional[Decimal] = None,
        supplier_credit_score: Optional[Decimal] = None,
    ) -> RiskReviewResult:
        t0 = time.perf_counter()
        logger.info(
            "[LLM] 开始调用大模型 | invoice_amount=%s contract_limit=%s context_len=%d",
            invoice_amount, contract_limit, len(contract_context),
        )

        # 用 replace 而不是 f-string：合同条款正文里可能出现 {}，f-string 会直接报错
        prompt = (
            SYSTEM_PROMPT
            .replace("__CONTRACT_CONTEXT__", contract_context)
            .replace("__INVOICE_AMOUNT__", invoice_amount)
            .replace("__CONTRACT_LIMIT__", str(contract_limit) if contract_limit is not None else "未提供")
            .replace("__CONTRACT_AMOUNT__", str(contract_amount) if contract_amount is not None else "未提供")
            .replace("__SUPPLIER_CREDIT__",
                     str(supplier_credit_score) if supplier_credit_score is not None else "未提供")
        )

        messages = [
            SystemMessage(content="你是一个专业的合同风控分析专家，请严格按照要求返回JSON格式。"),
            HumanMessage(content=prompt),
        ]

        t1 = time.perf_counter()
        response = self._invoke_with_retry(messages)
        llm_elapsed = (time.perf_counter() - t1) * 1000
        logger.info("[LLM] 大模型响应完成 | response_len=%d elapsed=%.1fms", len(response.content), llm_elapsed)

        result_text = response.content.strip()

        # 即使要求只返回 JSON，模型仍可能包一层 ```json 代码块，这里做兜底剥离
        if result_text.startswith("```json"):
            result_text = result_text[7:]
        if result_text.startswith("```"):
            result_text = result_text[3:]
        if result_text.endswith("```"):
            result_text = result_text[:-3]

        result_text = result_text.strip()

        try:
            result_json = json.loads(result_text)
        except json.JSONDecodeError:
            # 解析失败 → 降级结论：analysis_mode=NUMERIC_FALLBACK，
            # 该 fallback 里 risk_level 固定 LOW，仅表示"没有结论"，不代表真的低风险
            logger.warning("[LLM] JSON解析失败，回退到降级分析 | raw_response_len=%d", len(result_text))
            return self._fallback_analysis(invoice_amount, contract_limit)

        parsed_limit = result_json.get("contract_limit")
        if parsed_limit is None:
            parsed_limit = contract_limit

        total_elapsed = (time.perf_counter() - t0) * 1000
        risks = self._parse_risks(result_json.get("risks"))

        risk_level = normalize_risk_level(result_json.get("risk_level"))
        risk_level, credit_note = self._apply_credit_rule(risk_level, supplier_credit_score)
        description = result_json.get("risk_description") or "分析完成"
        if credit_note:
            description = f"{description}（{credit_note}）"

        logger.info(
            "[LLM] 分析完成 | risk_level=%s is_match=%s risks=%d credit_score=%s total_elapsed=%.1fms",
            risk_level.value, result_json.get("is_match", "未知"),
            len(risks), supplier_credit_score, total_elapsed,
        )

        return RiskReviewResult(
            is_match=bool(result_json.get("is_match", True)),
            invoice_amount=invoice_amount,
            contract_limit=parsed_limit,
            risk_level=risk_level,
            risk_description=description,
            contract_reference=result_json.get("contract_reference"),
            analysis_mode=MODE_LLM,
            risks=risks,
            supplier_credit_score=supplier_credit_score,
        )

    def _apply_credit_rule(
        self, risk_level: RiskLevel, supplier_credit_score: Optional[Decimal]
    ) -> tuple:
        """供应商信用分兜底规则：低信用分不允许给出低风险结论。"""
        if supplier_credit_score is None:
            return risk_level, None

        # 两个阈值：<40 强制高风险；<60 不允许低风险（与提示词第 6 条一致）
        credit = Decimal(str(supplier_credit_score))
        if credit < 40:
            return RiskLevel.HIGH, f"供应商信用分 {credit} 低于 40，已按高风险处理"
        if credit < 60:
            if risk_level == RiskLevel.LOW:
                return RiskLevel.MEDIUM, f"供应商信用分 {credit} 低于 60，风险等级上调为中风险"
            return risk_level, f"供应商信用分 {credit} 低于 60"
        return risk_level, None

    def _parse_risks(self, raw_risks) -> List[RiskItem]:
        """把大模型返回的 risks 数组规整为 RiskItem，忽略非法条目。"""
        if not isinstance(raw_risks, list):
            return []

        items: List[RiskItem] = []
        for entry in raw_risks:
            if not isinstance(entry, dict):
                continue
            page = entry.get("page")
            try:
                page = int(page) if page is not None else None
            except (TypeError, ValueError):
                page = None
            items.append(RiskItem(
                type=str(entry.get("type") or "未分类风险"),
                severity=normalize_risk_level(entry.get("severity")).value,
                page=page,
                evidence=entry.get("evidence"),
                suggestion=entry.get("suggestion"),
            ))
        return items

    def _invoke_with_retry(self, messages):
        """带指数退避的调用重试，缓解 LLM 网关抖动导致的偶发失败。"""
        # 总尝试次数 = 配置的重试次数 + 首次；退避 1s、2s、4s 封顶
        attempts = max(0, settings.LLM_MAX_RETRIES) + 1
        last_error: Optional[Exception] = None

        for attempt in range(attempts):
            try:
                return self.llm.invoke(messages)
            except Exception as e:
                last_error = e
                logger.warning(
                    "[LLM] 第 %d/%d 次调用失败: %s",
                    attempt + 1, attempts, e,
                )
                if attempt < attempts - 1:
                    time.sleep(min(2 ** attempt, 4))

        raise last_error if last_error else RuntimeError("LLM 调用失败")

    def analyze_risk_without_contract(self, invoice_amount: str) -> RiskReviewResult:
        return self._fallback_analysis(invoice_amount, None)

    def _fallback_analysis(
        self, invoice_amount: str, contract_limit: Optional[Decimal]
    ) -> RiskReviewResult:
        # 注意语义：risk_level 固定 LOW、is_match 固定 False，含义是"没有结论"，
        # 不是"低风险"；调用方必须结合 analysis_mode 展示，避免被当成审批依据
        return RiskReviewResult(
            is_match=False,
            invoice_amount=invoice_amount,
            contract_limit=contract_limit,
            risk_level=RiskLevel.LOW,
            risk_description=(
                "大模型未返回可解析的结构化结论，本次未能完成条款语义核验。"
                "结论仅代表未完成核验，请人工复核合同付款条款。"
            ),
            contract_reference=None,
            analysis_mode=MODE_NUMERIC_FALLBACK,
        )

    def test_connection(self) -> bool:
        try:
            response = self.llm.invoke([HumanMessage(content="回复OK")])
            return "OK" in response.content
        except Exception:
            return False

    def extract_invoice_fields(self, invoice_text: str) -> dict:
        """从发票 OCR 文本中抽取结构化字段，供 OCR 路由在正则缺失关键字段时补全。"""
        prompt = (
            "请从下列发票文本中提取字段，严格返回 JSON 对象，不要输出额外解释。\n"
            "字段定义：invoice_no(发票号码,字符串)、invoice_date(开票日期,YYYY-MM-DD)、"
            "supplier_name(销售方名称)、supplier_tax_no(销售方纳税人识别号)、"
            "amount(不含税金额,字符串两位小数)、tax_amount(税额,字符串两位小数)、"
            "total_amount(价税合计,字符串两位小数)、invoice_type(SPECIAL/NORMAL/ELECTRONIC)。\n"
            "无法确定的字段设为 null，禁止编造。\n\n发票文本：\n" + invoice_text[:6000]
        )
        response = self._invoke_with_retry([
            SystemMessage(content="你是发票信息抽取助手，只输出 JSON。"),
            HumanMessage(content=prompt),
        ])
        text = (response.content or "").strip()
        if text.startswith("```json"):
            text = text[7:]
        if text.startswith("```"):
            text = text[3:]
        if text.endswith("```"):
            text = text[:-3]
        try:
            data = json.loads(text.strip())
            return data if isinstance(data, dict) else {}
        except json.JSONDecodeError:
            logger.warning("[OCR-LLM] 返回内容不是合法 JSON")
            return {}


llm_service = LlmService()
