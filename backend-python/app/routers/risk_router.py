from fastapi import APIRouter

from app.models.risk_models import (
    ApiResponse,
    RiskReviewRequest,
    RiskReviewResult,
)
from app.services.risk_analysis_service import risk_analysis_service

router = APIRouter(prefix="/api/v1", tags=["风控审查"])


@router.post(
    "/review",
    response_model=ApiResponse[RiskReviewResult],
    summary="发票合同交叉风控审查",
    description="接收发票和合同信息，自动进行PDF解析、RAG检索与大模型推理，返回风控分析结果。",
)
async def review_risk(request: RiskReviewRequest) -> ApiResponse[RiskReviewResult]:
    try:
        result = await risk_analysis_service.analyze(request)
        return ApiResponse.success(result)
    except ValueError as e:
        return ApiResponse.error(str(e), code=400)
    except Exception as e:
        return ApiResponse.error(f"风控审查服务异常: {str(e)}", code=500)
