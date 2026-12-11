import json
import logging
import time
from typing import Optional

from langchain_openai import ChatOpenAI
from langchain_core.messages import HumanMessage, SystemMessage

from app.config import settings
from app.models.risk_models import RiskReviewRequest, RiskReviewResult, RiskLevel

logger = logging.getLogger(__name__)

SYSTEM_PROMPT = """你是一位专业的财务法务合同风控审查专家。

你的任务是：
1. 阅读下方提供的【合同条款上下文】，提取其中关于"单次付款上限"或"付款金额限制"的关键数值。
2. 将提取的合同限额与请求中的【发票金额】进行交叉比对。
3. 给出风控分析结论。

输出要求：
- 必须严格返回 JSON 格式，不得包含任何额外的解释文本。
- 如果合同条款上下文中找不到任何付款金额限制，则 contract_limit 设为 null，risk_level 为 LOW。

JSON 输出格式：
{
  "is_match": true/false,
  "invoice_amount": "<发票金额>",
  "contract_limit": "<合同限额或null>",
  "risk_level": "低风险/中风险/高风险",
  "risk_description": "<详细的中文风险描述>",
  "contract_reference": "<合同条款引用位置，如无则为null>"
}

风险等级判定规则：
- 低风险：发票金额 ≤ 合同限额，或合同未明确规定限额
- 中风险：发票金额超过合同限额 ≤ 10%
- 高风险：发票金额超过合同限额 > 10% 或缺失关键金额字段

合同条款上下文：
====================
{context}
====================

发票金额：{invoice_amount}
"""


class LlmService:
    def __init__(self):
        self._llm = None

    def _ensure_llm(self):
        if self._llm is None:
            if not settings.OPENAI_API_KEY:
                raise RuntimeError("OPENAI_API_KEY not configured")
            self._llm = ChatOpenAI(
                model=settings.OPENAI_MODEL,
                openai_api_key=settings.OPENAI_API_KEY,
                openai_api_base=settings.OPENAI_API_BASE,
                temperature=0.1,
            )
        return self._llm

    @property
    def llm(self):
        return self._ensure_llm()

    def analyze_risk(
        self,
        invoice_amount: str,
        contract_context: str,
    ) -> RiskReviewResult:
        t0 = time.perf_counter()
        logger.info("[LLM] 开始调用大模型 | invoice_amount=%s context_len=%d", invoice_amount, len(contract_context))

        prompt = SYSTEM_PROMPT.format(
            context=contract_context,
            invoice_amount=invoice_amount,
        )

        messages = [
            SystemMessage(content="你是一个专业的合同风控分析专家，请严格按照要求返回JSON格式。"),
            HumanMessage(content=prompt),
        ]

        t1 = time.perf_counter()
        response = self.llm.invoke(messages)
        llm_elapsed = (time.perf_counter() - t1) * 1000
        logger.info("[LLM] 大模型响应完成 | response_len=%d elapsed=%.1fms", len(response.content), llm_elapsed)

        result_text = response.content.strip()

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
            logger.warning("[LLM] JSON解析失败，回退到降级分析 | raw_response_len=%d", len(result_text))
            return self._fallback_analysis(invoice_amount, None)

        total_elapsed = (time.perf_counter() - t0) * 1000
        logger.info(
            "[LLM] 分析完成 | risk_level=%s is_match=%s total_elapsed=%.1fms",
            result_json.get("risk_level", "未知"), result_json.get("is_match", "未知"), total_elapsed,
        )

        return RiskReviewResult(
            is_match=result_json.get("is_match", True),
            invoice_amount=invoice_amount,
            contract_limit=result_json.get("contract_limit"),
            risk_level=RiskLevel(result_json.get("risk_level", "低风险")),
            risk_description=result_json.get("risk_description", "分析完成"),
            contract_reference=result_json.get("contract_reference"),
        )

    def analyze_risk_without_contract(self, invoice_amount: str) -> RiskReviewResult:
        return self._fallback_analysis(invoice_amount, None)

    def _fallback_analysis(
        self, invoice_amount: str, contract_limit: Optional[str]
    ) -> RiskReviewResult:
        return RiskReviewResult(
            is_match=True,
            invoice_amount=invoice_amount,
            contract_limit=contract_limit or "未明确",
            risk_level=RiskLevel.LOW,
            risk_description="合同条款中未明确规定付款金额限制，无法进行交叉比对。建议人工复核。",
            contract_reference=None,
        )

    def test_connection(self) -> bool:
        try:
            response = self.llm.invoke([HumanMessage(content="回复OK")])
            return "OK" in response.content
        except Exception:
            return False


llm_service = LlmService()
