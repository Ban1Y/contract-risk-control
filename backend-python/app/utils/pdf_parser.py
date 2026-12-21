import io
import logging
import time
from typing import Dict, List, Optional

import httpx
import pdfplumber

from app.config import settings

logger = logging.getLogger(__name__)


class PdfParseResult:
    def __init__(
        self,
        full_text: str,
        page_count: int,
        tables: List[List[Dict[str, Optional[str]]]],
        file_name: str,
        file_size: int,
        pages: Optional[List[str]] = None,
    ):
        self.full_text = full_text
        self.page_count = page_count
        self.tables = tables
        self.file_name = file_name
        self.file_size = file_size
        self.pages = pages or []

    def to_dict(self) -> dict:
        return {
            "full_text": self.full_text,
            "page_count": self.page_count,
            "table_count": len(self.tables),
            "tables": self.tables,
            "file_name": self.file_name,
            "file_size": self.file_size,
            "text_preview": self.full_text[:500],
        }


def extract_text_from_pdf_bytes(file_bytes: bytes, file_name: str = "") -> PdfParseResult:
    t0 = time.perf_counter()
    logger.info("[PDF] 开始解析 | file=%s size=%d", file_name or "unknown", len(file_bytes))

    file_size = len(file_bytes)
    full_text_parts: List[str] = []
    page_texts: List[str] = []
    all_tables: List[List[Dict[str, Optional[str]]]] = []
    page_count = 0

    try:
        with pdfplumber.open(io.BytesIO(file_bytes)) as pdf:
            page_count = len(pdf.pages)

            for page in pdf.pages:
                page_text = ""
                try:
                    extracted = page.extract_text()
                    if extracted:
                        page_text = extracted
                        full_text_parts.append(extracted)
                except Exception as e:
                    logger.warning("[PDF] 单页解析异常，跳过: %s", e)
                page_texts.append(page_text)

                try:
                    page_tables = page.extract_tables()
                    if page_tables:
                        for table in page_tables:
                            if table and len(table) > 0:
                                headers = [str(h) if h else f"col_{i}" for i, h in enumerate(table[0])]
                                rows = []
                                for row in table[1:]:
                                    if row and any(cell for cell in row):
                                        row_dict = {}
                                        for i, cell in enumerate(row):
                                            if i < len(headers):
                                                row_dict[headers[i]] = str(cell) if cell else None
                                        rows.append(row_dict)
                                if rows:
                                    all_tables.append(rows)
                except Exception as e:
                    logger.warning("[PDF] 表格提取异常，跳过: %s", e)

        full_text = "\n".join(full_text_parts)
    except Exception as e:
        logger.error("[PDF] PDF文件损坏或格式不支持: file=%s error=%s", file_name, e)
        raise ValueError(f"PDF文件损坏或格式不支持: {file_name}") from e

    elapsed = (time.perf_counter() - t0) * 1000
    logger.info(
        "[PDF] 解析完成 | file=%s pages=%d text_len=%d tables=%d elapsed=%.1fms",
        file_name, page_count, len(full_text), len(all_tables), elapsed,
    )

    return PdfParseResult(
        full_text=full_text,
        page_count=page_count,
        tables=all_tables,
        file_name=file_name,
        file_size=file_size,
        pages=page_texts,
    )


async def download_pdf_bytes_async(pdf_url: str) -> bytes:
    """使用 httpx.AsyncClient 异步下载合同 PDF，避免阻塞事件循环。"""
    t0 = time.perf_counter()
    logger.info("[PDF] 开始异步下载 | url=%s", pdf_url)

    try:
        async with httpx.AsyncClient(
            timeout=settings.PDF_DOWNLOAD_TIMEOUT, follow_redirects=True
        ) as client:
            response = await client.get(pdf_url)
            response.raise_for_status()
    except httpx.TimeoutException as e:
        logger.error("[PDF] 下载超时: url=%s", pdf_url)
        raise ValueError(f"PDF下载超时: {pdf_url}") from e
    except httpx.HTTPStatusError as e:
        logger.error("[PDF] 下载失败: url=%s status=%d", pdf_url, e.response.status_code)
        raise ValueError(f"PDF下载失败(HTTP {e.response.status_code}): {pdf_url}") from e
    except Exception as e:
        logger.error("[PDF] 下载异常: url=%s error=%s", pdf_url, e)
        raise ValueError(f"PDF下载异常: {pdf_url}") from e

    logger.info(
        "[PDF] 异步下载完成 | size=%d elapsed=%.1fms",
        len(response.content), (time.perf_counter() - t0) * 1000,
    )
    return response.content


def extract_text_from_pdf_url(pdf_url: str) -> PdfParseResult:
    t0 = time.perf_counter()
    logger.info("[PDF] 开始下载 | url=%s", pdf_url)

    try:
        response = httpx.get(pdf_url, timeout=settings.PDF_DOWNLOAD_TIMEOUT, follow_redirects=True)
        response.raise_for_status()
    except httpx.TimeoutException as e:
        logger.error("[PDF] 下载超时: url=%s", pdf_url)
        raise ValueError(f"PDF下载超时: {pdf_url}") from e
    except httpx.HTTPStatusError as e:
        logger.error("[PDF] 下载失败: url=%s status=%d", pdf_url, e.response.status_code)
        raise ValueError(f"PDF下载失败(HTTP {e.response.status_code}): {pdf_url}") from e
    except Exception as e:
        logger.error("[PDF] 下载异常: url=%s error=%s", pdf_url, e)
        raise ValueError(f"PDF下载异常: {pdf_url}") from e

    download_elapsed = (time.perf_counter() - t0) * 1000
    logger.info("[PDF] 下载完成 | size=%d elapsed=%.1fms", len(response.content), download_elapsed)

    file_name = pdf_url.split("/")[-1] if "/" in pdf_url else "document.pdf"
    return extract_text_from_pdf_bytes(response.content, file_name)


def chunk_text_for_embedding(text: str, chunk_size: int = 1000, overlap: int = 200) -> List[str]:
    if len(text) <= chunk_size:
        return [text] if text.strip() else []

    chunks = []
    start = 0
    while start < len(text):
        end = start + chunk_size
        chunk = text[start:end]

        if end < len(text):
            last_period = chunk.rfind("。")
            last_newline = chunk.rfind("\n")
            break_point = max(last_period, last_newline)
            if break_point > chunk_size // 2:
                end = start + break_point + 1

        chunks.append(text[start:end].strip())
        start = end - overlap
        if start < 0:
            start = 0

    return chunks
