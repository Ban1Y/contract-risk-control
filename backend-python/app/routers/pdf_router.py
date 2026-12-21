import asyncio

from fastapi import APIRouter, File, UploadFile

from app.models.risk_models import ApiResponse
from app.utils.pdf_parser import extract_text_from_pdf_bytes

router = APIRouter(prefix="/api/v1/pdf", tags=["PDF解析"])


@router.post("/parse", summary="解析上传的PDF文件")
async def parse_pdf(file: UploadFile = File(...)) -> ApiResponse[dict]:
    if not file.filename or not file.filename.lower().endswith(".pdf"):
        return ApiResponse.error("只支持PDF格式文件", code=400)

    try:
        content = await file.read()
        if len(content) == 0:
            return ApiResponse.error("上传文件为空", code=400)
        # pdfplumber 为同步 CPU/IO 密集操作，放入线程池避免阻塞事件循环
        result = await asyncio.to_thread(
            extract_text_from_pdf_bytes, content, file.filename or "unknown.pdf"
        )
        return ApiResponse.success(result.to_dict())
    except ValueError as e:
        return ApiResponse.error(str(e), code=400)
    except Exception as e:
        return ApiResponse.error(f"PDF解析失败: {str(e)}", code=500)


@router.post("/parse/url", summary="通过URL解析PDF文件")
async def parse_pdf_by_url(url: str) -> ApiResponse[dict]:
    if not url:
        return ApiResponse.error("URL不能为空", code=400)

    from app.utils.pdf_parser import extract_text_from_pdf_url

    try:
        result = await asyncio.to_thread(extract_text_from_pdf_url, url)
        return ApiResponse.success(result.to_dict())
    except ValueError as e:
        return ApiResponse.error(str(e), code=400)
    except Exception as e:
        return ApiResponse.error(f"PDF解析失败: {str(e)}", code=500)
