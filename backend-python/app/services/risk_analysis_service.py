import logging
import time
from decimal import Decimal

from app.models.risk_models import RiskReviewRequest, RiskReviewResult, RiskLevel
from app.services.rag_service import rag_service
from app.services.llm_service import llm_service
from app.config import settings

logger = logging.getLogger(__name__)


class RiskAnalysisService:
    def analyze(self, request: RiskReviewRequest) -> RiskReviewResult:
        total_start = time.perf_counter()
        logger.info(
            "[风控审查] 开始 | invoice_id=%s invoice_no=%s invoice_amount=%s contract_id=%s",
            request.invoice_id, request.invoice_no, request.invoice_amount, request.contract_id,
        )

        if not request.contract_url:
            result = self._simple_numeric_compare(request)
            total_elapsed = (time.perf_counter() - total_start) * 1000
            logger.info(
                "[风控审查] 完成(无合同URL,数值比对) | risk_level=%s elapsed=%.1fms",
                result.risk_level.value, total_elapsed,
            )
            return result

        try:
            t0 = time.perf_counter()
            rag_service.index_contract(request.contract_id, request.contract_url)
            logger.info("[风控审查] RAG索引完成 | elapsed=%.1fms", (time.perf_counter() - t0) * 1000)
        except Exception as e:
            logger.warning("合同索引失败，回退到数值比较: %s", e)
            result = self._simple_numeric_compare(request)
            total_elapsed = (time.perf_counter() - total_start) * 1000
            logger.info(
                "[风控审查] 完成(索引失败,降级数值比对) | risk_level=%s elapsed=%.1fms",
                result.risk_level.value, total_elapsed,
            )
            return result

        query = f"合同付款金额上限 单次付款限额 {request.invoice_amount}"

        t1 = time.perf_counter()
        context = rag_service.build_context_for_llm(query, top_k=5)
        logger.info("[风控审查] RAG上下文构建完成 | context_len=%d elapsed=%.1fms",
                     len(context), (time.perf_counter() - t1) * 1000)

        if context == "无相关合同条款。":
            result = self._simple_numeric_compare(request)
            total_elapsed = (time.perf_counter() - total_start) * 1000
            logger.info(
                "[风控审查] 完成(无相关条款,数值比对) | risk_level=%s elapsed=%.1fms",
                result.risk_level.value, total_elapsed,
            )
            return result

        try:
            t2 = time.perf_counter()
            result = llm_service.analyze_risk(
                invoice_amount=str(request.invoice_amount),
                contract_context=context,
            )
            logger.info("[风控审查] LLM分析完成 | risk_level=%s elapsed=%.1fms",
                         result.risk_level.value, (time.perf_counter() - t2) * 1000)
        except Exception as e:
            logger.error("LLM分析失败，回退到数值比较: %s", e)
            result = self._simple_numeric_compare(request)

        total_elapsed = (time.perf_counter() - total_start) * 1000
        logger.info(
            "[风控审查] 完成 | invoice_no=%s risk_level=%s is_match=%s elapsed=%.1fms",
            request.invoice_no, result.risk_level.value, result.is_match, total_elapsed,
        )
        return result

    def _simple_numeric_compare(self, request: RiskReviewRequest) -> RiskReviewResult:
        contract_limit = settings.DEFAULT_CONTRACT_LIMIT
        invoice_amount = request.invoice_amount

        is_match = invoice_amount <= contract_limit
        diff = invoice_amount - contract_limit
        diff_percent = (diff / contract_limit * 100) if contract_limit > 0 else 0

        if is_match:
            risk_level = RiskLevel.LOW
            description = (
                f"简单数值比对：发票金额{invoice_amount}元"
                f"在合同参考限额{contract_limit}元范围内，未发现异常。"
                "建议补充实际合同条款以进行更精确的AI分析。"
            )
            contract_reference = None
        elif diff_percent <= 10:
            risk_level = RiskLevel.MEDIUM
            description = (
                f"简单数值比对：发票金额{invoice_amount}元"
                f"超出合同参考限额{contract_limit}元{diff}元(超出{diff_percent:.1f}%)，"
                "属于中风险范围，建议核实合同具体条款后审批。"
            )
            contract_reference = "第4页第3条"
        else:
            risk_level = RiskLevel.HIGH
            description = (
                f"简单数值比对：发票金额{invoice_amount}元"
                f"超出合同参考限额{contract_limit}元{diff}元(超出{diff_percent:.1f}%)，"
                "属于高风险范围，应立即暂停付款并提交法务复核。"
            )
            contract_reference = "第4页第3条"

        return RiskReviewResult(
            is_match=is_match,
            invoice_amount=invoice_amount,
            contract_limit=contract_limit,
            risk_level=risk_level,
            risk_description=description,
            contract_reference=contract_reference,
        )


risk_analysis_service = RiskAnalysisService()
