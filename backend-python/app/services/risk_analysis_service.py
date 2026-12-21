"""
【文件定位】风控审查编排服务：Python 侧唯一入口，负责"索引 → 检索 → 大模型 → 降级"的全部分支

【在链路中的位置】
    Java RiskControlGatewayServiceImpl.sendToPythonService()
      → routers/risk_router.py  POST /api/v1/review
      → RiskAnalysisService.analyze()        ← 本文件
      → rag_service（索引 + 检索） / llm_service（结构化结论）
      → 返回 RiskReviewResult → Java 映射为 RiskAnalysisResponse 并写 t_risk_record

【四种 analysis_mode】（Java 与前端都靠它判断"这条结论是不是降级产物"）
    LLM                    正常语义核验，唯一允许写缓存的模式
    NUMERIC_FALLBACK       索引 / 检索 / LLM 任一步失败，退化为纯金额比对
    NO_CONTRACT_URL        合同没有文件，直接数值比对（若同时缺限额会被覆盖为下一种）
    MISSING_CONTRACT_LIMIT 合同未维护单次付款上限，无法给出金额结论
"""

import asyncio
import logging
import time
from decimal import Decimal
from typing import Optional

from app.models.risk_models import RiskItem, RiskReviewRequest, RiskReviewResult, RiskLevel
from app.services.rag_service import rag_service
from app.services.llm_service import llm_service
from app.config import settings
from app.utils.result_cache import TtlCache

logger = logging.getLogger(__name__)

# 这四个字符串会原样返回给 Java，并最终落库到 t_risk_record.analysis_mode
MODE_LLM = "LLM"                                 # 正常：大模型完成条款语义核验
MODE_NUMERIC_FALLBACK = "NUMERIC_FALLBACK"       # 降级：只比金额，无语义核验
MODE_NO_CONTRACT_URL = "NO_CONTRACT_URL"         # 降级：合同没有 PDF
MODE_MISSING_LIMIT = "MISSING_CONTRACT_LIMIT"    # 降级：合同没维护单次付款上限

# 只缓存大模型成功结论；降级结论不缓存，避免服务恢复后仍返回旧结果
_result_cache = TtlCache(
    ttl_seconds=settings.RESULT_CACHE_TTL_SECONDS,
    max_size=settings.RESULT_CACHE_MAX_SIZE,
)


class RiskAnalysisService:
    async def analyze(self, request: RiskReviewRequest) -> RiskReviewResult:
        """对外唯一方法：查缓存 → 分析 → 仅成功结论回写缓存。

        因为只有 LLM 模式会写缓存，"命中缓存"等价于"上次是正常语义核验"。
        """
        total_start = time.perf_counter()
        cache_key = self._build_cache_key(request)

        # 缓存键含发票 / 合同 / 文件指纹 / 金额 / 信用分，任一项变化都会重新分析
        cached = _result_cache.get(cache_key)
        if cached:
            logger.info(
                "[风控审查] 命中结论缓存 | invoice_id=%s contract_id=%s",
                request.invoice_id, request.contract_id,
            )
            return RiskReviewResult(**cached)

        logger.info(
            "[风控审查] 开始 | invoice_id=%s invoice_no=%s invoice_amount=%s contract_id=%s contract_limit=%s",
            request.invoice_id, request.invoice_no, request.invoice_amount,
            request.contract_id, request.contract_limit,
        )

        # 真正的分级降级全在 _do_analyze 里，本方法只负责缓存与日志
        result = await self._do_analyze(request)

        # 只有 LLM 模式才写缓存；降级结论不缓存，避免服务恢复后还反复返回旧结论
        if result.analysis_mode == MODE_LLM:
            try:
                _result_cache.set(cache_key, result.model_dump())
            except Exception as e:
                logger.warning("[风控审查] 结论缓存写入失败: %s", e)

        logger.info(
            "[风控审查] 完成 | invoice_no=%s risk_level=%s is_match=%s mode=%s elapsed=%.1fms",
            request.invoice_no, result.risk_level.value, result.is_match,
            result.analysis_mode, (time.perf_counter() - total_start) * 1000,
        )
        return result

    async def _do_analyze(self, request: RiskReviewRequest) -> RiskReviewResult:
        # 步骤 0：限额只认业务系统传入的 contract_limit，缺失就返回 None（不猜默认值）
        contract_limit = self._resolve_contract_limit(request)

        # 降级①：合同没有 PDF → 数值比对
        # （若此时限额也为空，_simple_numeric_compare 会把模式覆盖成 MISSING_CONTRACT_LIMIT）
        if not request.contract_url:
            return self._simple_numeric_compare(request, contract_limit, MODE_NO_CONTRACT_URL)

        # 降级②：索引失败（下载失败 / PDF 解析失败 / 嵌入服务不可用）→ 数值比对
        try:
            t0 = time.perf_counter()
            # 内部按 contract_id + md5 幂等，已索引过会直接返回 0，不重复嵌入
            await rag_service.index_contract_async(
                request.contract_id, request.contract_url, request.contract_md5
            )
            logger.info("[风控审查] RAG索引完成 | elapsed=%.1fms", (time.perf_counter() - t0) * 1000)
        except Exception as e:
            logger.warning("合同索引失败，回退到数值比较: %s", e)
            return self._simple_numeric_compare(request, contract_limit, MODE_NUMERIC_FALLBACK)

        # 检索 query 只围绕"付款上限 / 单次限额 / 发票金额"，避免召回无关条款
        query = f"合同付款金额上限 单次付款限额 {request.invoice_amount}"

        # 步骤 1：Top-K=5 检索并拼上下文；同步阻塞调用丢线程池，避免卡住事件循环
        t1 = time.perf_counter()
        context = await asyncio.to_thread(rag_service.build_context_for_llm, query, 5)
        logger.info("[风控审查] RAG上下文构建完成 | context_len=%d elapsed=%.1fms",
                    len(context), (time.perf_counter() - t1) * 1000)

        # 降级③：召回为空（扫描件无文本层 / 向量库为空都会走到这里）→ 不拿空上下文去问模型，
        # 这个字符串是 rag_service.build_context_for_llm 的固定哨兵值，两边必须同步修改
        if context == "无相关合同条款。":
            return self._simple_numeric_compare(request, contract_limit, MODE_NUMERIC_FALLBACK)

        # 降级④：LLM 调用异常（超时 / 鉴权失败 / 重试耗尽）→ 数值比对
        try:
            t2 = time.perf_counter()
            # LLM 调用为同步阻塞实现，放到线程池执行，避免阻塞事件循环
            result = await asyncio.to_thread(
                llm_service.analyze_risk,
                invoice_amount=str(request.invoice_amount),
                contract_context=context,
                contract_limit=contract_limit,
                contract_amount=request.contract_amount,
                supplier_credit_score=request.supplier_credit_score,
            )
            logger.info("[风控审查] LLM分析完成 | risk_level=%s elapsed=%.1fms",
                        result.risk_level.value, (time.perf_counter() - t2) * 1000)
            # 模型没给限额时回填业务系统的结构化字段，保证返回结果始终可展示
            if result.contract_limit is None:
                result.contract_limit = contract_limit
            return result
        except Exception as e:
            logger.error("LLM分析失败，回退到数值比较: %s", e)
            return self._simple_numeric_compare(request, contract_limit, MODE_NUMERIC_FALLBACK)

    def _build_cache_key(self, request: RiskReviewRequest) -> tuple:
        # 文件指纹优先用 md5：预签名 URL 每次都变，不能当缓存键的一部分；
        # 再叠加金额与信用分，避免"同一份合同但金额不同"被误判为同一结论
        file_identity = request.contract_md5 or request.contract_url or "-"
        return (
            request.invoice_id,
            request.contract_id,
            file_identity,
            str(request.invoice_amount),
            str(request.supplier_credit_score),
        )

    def _resolve_contract_limit(self, request: RiskReviewRequest) -> Optional[Decimal]:
        """只使用业务系统传入的合同单次付款上限；缺失时不再编造默认值。"""
        if request.contract_limit is not None:
            return request.contract_limit
        logger.warning(
            "[风控审查] 请求未携带合同限额，无法进行金额比对 | contract_id=%s",
            request.contract_id,
        )
        return None

    def _simple_numeric_compare(
        self,
        request: RiskReviewRequest,
        contract_limit: Optional[Decimal],
        analysis_mode: str,
    ) -> RiskReviewResult:
        invoice_amount = request.invoice_amount

        # 注意：这里会覆盖调用方传入的 analysis_mode —— "缺限额"优先级高于"无合同文件"，
        # 因为缺限额时无论有没有 PDF，都无法给出金额结论
        # 合同未维护限额时不做假想比对，直接提示人工补充，避免给出看似确定的结论
        if contract_limit is None:
            return RiskReviewResult(
                is_match=False,
                invoice_amount=invoice_amount,
                contract_limit=None,
                risk_level=RiskLevel.MEDIUM,
                risk_description="合同未维护单次付款上限，系统无法完成金额比对，请补充合同限额后重新发起审查。",
                contract_reference=None,
                analysis_mode=MODE_MISSING_LIMIT,
                risks=[
                    RiskItem(
                        type="合同限额缺失",
                        severity="中风险",
                        page=None,
                        evidence="业务系统合同单次付款上限为空",
                        suggestion="在合同管理中补充单次付款上限，或人工核对付款条款后审批。",
                    )
                ],
                supplier_credit_score=request.supplier_credit_score,
            )

        limit = contract_limit
        is_match = invoice_amount <= limit
        diff = invoice_amount - limit
        diff_percent = (diff / limit * 100) if limit > 0 else 0

        if is_match:
            risk_level = RiskLevel.LOW
            description = (
                f"简单数值比对：发票金额{invoice_amount}元"
                f"在合同单次付款上限{limit}元范围内，未发现异常。"
                "本次结论未经过合同原文语义核验，建议人工复核付款条款。"
            )
            contract_reference = None
        # 10% 阈值必须与 llm_service 提示词里的判定规则保持一致，否则两条路径结论口径会不一致
        elif diff_percent <= 10:
            risk_level = RiskLevel.MEDIUM
            description = (
                f"简单数值比对：发票金额{invoice_amount}元"
                f"超出合同单次付款上限{limit}元{diff}元(超出{diff_percent:.1f}%)，"
                "属于中风险范围，建议核实合同具体条款后审批。"
            )
            contract_reference = None
        else:
            risk_level = RiskLevel.HIGH
            description = (
                f"简单数值比对：发票金额{invoice_amount}元"
                f"超出合同单次付款上限{limit}元{diff}元(超出{diff_percent:.1f}%)，"
                "属于高风险范围，应立即暂停付款并提交法务复核。"
            )
            contract_reference = None

        # 供应商信用分兜底：信用越低，风险等级不允许过低
        credit = request.supplier_credit_score
        if credit is not None:
            credit_value = Decimal(str(credit))
            if credit_value < 40:
                risk_level = RiskLevel.HIGH
                description += f"（供应商信用分 {credit_value} 低于 40，已按高风险处理）"
            elif credit_value < 60 and risk_level == RiskLevel.LOW:
                risk_level = RiskLevel.MEDIUM
                description += f"（供应商信用分 {credit_value} 低于 60，风险等级上调为中风险）"

        if risk_level == RiskLevel.LOW:
            suggestion = "无需额外操作，建议按流程审批付款。"
        elif risk_level == RiskLevel.MEDIUM:
            suggestion = "核实合同付款条款后审批，必要时补充付款说明。"
        else:
            suggestion = "暂停付款并提交法务复核付款条款。"

        evidence = f"发票金额 {invoice_amount} 元，合同单次付款上限 {limit} 元"
        if not is_match:
            evidence += f"，超出 {diff} 元（{diff_percent:.1f}%）"

        return RiskReviewResult(
            is_match=is_match,
            invoice_amount=invoice_amount,
            contract_limit=limit,
            risk_level=risk_level,
            risk_description=description,
            contract_reference=contract_reference,
            analysis_mode=analysis_mode,
            risks=[
                RiskItem(
                    type="金额数值比对",
                    severity=risk_level.value,
                    page=None,
                    evidence=evidence,
                    suggestion=suggestion,
                )
            ],
            supplier_credit_score=credit,
        )


# 模块级单例：_result_cache 是进程内状态，多实例部署时各实例缓存互不可见
risk_analysis_service = RiskAnalysisService()
