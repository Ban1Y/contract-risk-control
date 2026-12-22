import asyncio
import logging

from fastapi import APIRouter, File, UploadFile

from app.config import settings
from app.models.risk_models import ApiResponse
from app.utils.invoice_ocr import extract_invoice_from_bytes, parse_invoice_text

logger = logging.getLogger(__name__)

router = APIRouter(prefix="/api/v1/ocr", tags=["发票OCR"])

MERGE_KEYS = (
    "invoice_no",
    "invoice_date",
    "supplier_name",
    "supplier_tax_no",
    "amount",
    "tax_amount",
    "total_amount",
    "invoice_type",
)


def _merge_llm_fields(result: dict, text: str) -> dict:
    """
    正则结果缺失关键字段且已配置大模型时，调用 LLM 做结构化补全。
    LLM 失败或返回非法结构时静默回退到正则结果，不阻塞 OCR 主链路。
    """
    if not settings.OPENAI_API_KEY:
        return result
    if result.get("invoice_no") and result.get("total_amount"):
        return result

    try:
        from app.services.llm_service import llm_service

        refined = llm_service.extract_invoice_fields(text)
        if not isinstance(refined, dict):
            return result
        merged = dict(result)
        for key in MERGE_KEYS:
            value = refined.get(key)
            if value not in (None, ""):
                merged[key] = value
        merged["engine"] = merged.get("engine", "PDF_TEXT") + "+LLM"
        return merged
    except Exception as exc:
        logger.warning("[OCR] LLM 字段规整失败，使用正则结果: %s", exc)
        return result


def _recognize_sync(content: bytes, filename: str) -> dict:
    text, engine = extract_invoice_from_bytes(content, filename)
    result = parse_invoice_text(text)
    result["engine"] = engine
    result = _merge_llm_fields(result, text)
    return result


@router.post("/invoice", summary="识别发票并抽取结构化字段")
async def ocr_invoice(file: UploadFile = File(...)) -> ApiResponse[dict]:
    filename = file.filename or ""
    lower = filename.lower()
    if not lower.endswith((".pdf", ".png", ".jpg", ".jpeg", ".bmp", ".webp")):
        return ApiResponse.error("仅支持 PDF、PNG、JPG 格式的发票文件", code=400)

    try:
        content = await file.read()
        result = await asyncio.to_thread(_recognize_sync, content, filename)
        return ApiResponse.success(result)
    except ValueError as e:
        return ApiResponse.error(str(e), code=400)
    except Exception as e:
        logger.exception("[OCR] 发票识别异常")
        return ApiResponse.error(f"发票识别失败: {str(e)}", code=500)
