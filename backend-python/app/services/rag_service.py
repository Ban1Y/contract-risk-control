"""
【文件定位】RAG 服务：合同 PDF → 分页文本 → 向量化入库 → Top-K 检索 → 拼提示词上下文

【幂等】同一 contract_id + 同一文件 md5 已索引则跳过重建（见 index_contract_async 开头），
        对应"同一份合同反复分析不会重复嵌入"。

【页码来源】metadata 的 "page" 由 embedding_service.index_pages 逐页写入；
            build_context_for_llm 把页码拼进上下文，大模型只能引用这里出现过的页码。

【异常策略】本文件不吞主链路异常：下载 / 解析 / 嵌入失败都向上抛，
            由 risk_analysis_service 捕获后转 NUMERIC_FALLBACK。
"""

import asyncio
import logging
import time
from typing import Dict, List, Optional

import httpx

from app.config import settings
from app.services.embedding_service import embedding_service
from app.utils.pdf_parser import (
    PdfParseResult,
    download_pdf_bytes_async,
    extract_text_from_pdf_bytes,
    extract_text_from_pdf_url,
)

logger = logging.getLogger(__name__)


class RagService:
    def _build_metadata(self, contract_id: int, parse_result: PdfParseResult,
                        contract_md5: Optional[str]) -> dict:
        """每条向量的公共元数据；page 不在这里，由 index_pages 按页单独写入。"""
        metadata = {
            "contract_id": str(contract_id),
            "file_name": parse_result.file_name,
            "page_count": str(parse_result.page_count),
        }
        if contract_md5:
            metadata["md5"] = contract_md5
        return metadata

    def _index_parse_result(self, contract_id: int, parse_result: PdfParseResult,
                            contract_md5: Optional[str]) -> int:
        metadata = self._build_metadata(contract_id, parse_result, contract_md5)

        t2 = time.perf_counter()
        # 优先按"页"索引：page 随每条向量写入 metadata，模型引用的页码才可信；
        # 抽不出分页时退化为整篇切块（页码信息丢失，前端定位能力下降）
        if parse_result.pages:
            chunk_count = embedding_service.index_pages(
                doc_id=f"contract_{contract_id}",
                pages=parse_result.pages,
                metadata=metadata,
            )
        else:
            logger.warning("[RAG] 未解析到分页文本，回退整篇切块 | contract_id=%s", contract_id)
            chunk_count = embedding_service.index_document(
                doc_id=f"contract_{contract_id}",
                text=parse_result.full_text,
                metadata=metadata,
            )
        logger.info(
            "[RAG] 向量索引完成 | chunks=%d elapsed=%.1fms",
            chunk_count, (time.perf_counter() - t2) * 1000,
        )
        return chunk_count

    def index_contract(self, contract_id: int, contract_url: str,
                       contract_md5: Optional[str] = None) -> int:
        """同步索引入口（保留给脚本/测试使用）。"""
        t0 = time.perf_counter()
        logger.info("[RAG] 开始索引合同 | contract_id=%s url=%s", contract_id, contract_url)

        parse_result = extract_text_from_pdf_url(contract_url)
        chunk_count = self._index_parse_result(contract_id, parse_result, contract_md5)
        logger.info(
            "[RAG] 合同索引完成 | contract_id=%s chunks=%d total_elapsed=%.1fms",
            contract_id, chunk_count, (time.perf_counter() - t0) * 1000,
        )
        return chunk_count

    async def index_contract_async(self, contract_id: int, contract_url: str,
                                   contract_md5: Optional[str] = None) -> int:
        """异步索引入口：异步下载 + 线程池解析/嵌入，避免阻塞事件循环。

        同一 contract_id + 文件 MD5 已索引时直接跳过，保证重复分析幂等。
        """
        t0 = time.perf_counter()

        # 幂等闸门：同一合同 + 同一 MD5 已索引就直接返回 0，跳过下载 / 解析 / 嵌入
        if embedding_service.is_indexed(contract_id, contract_md5):
            logger.info(
                "[RAG] 命中已有索引，跳过重建 | contract_id=%s md5=%s",
                contract_id, contract_md5,
            )
            return 0

        logger.info("[RAG] 开始索引合同(异步) | contract_id=%s url=%s", contract_id, contract_url)
        # 预签名 URL 有时效，必须现取现用，所以先异步下载成字节流再交给线程池解析
        pdf_bytes = await download_pdf_bytes_async(contract_url)

        def _parse_and_index() -> int:
            # pdfplumber 解析与嵌入计算都是阻塞操作，整体丢线程池执行
            parse_result = extract_text_from_pdf_bytes(
                pdf_bytes,
                file_name=contract_url.split("/")[-1] if "/" in contract_url else "contract.pdf",
            )
            logger.info(
                "[RAG] PDF解析完成 | file=%s pages=%d text_len=%d",
                parse_result.file_name, parse_result.page_count, len(parse_result.full_text),
            )
            return self._index_parse_result(contract_id, parse_result, contract_md5)

        chunk_count = await asyncio.to_thread(_parse_and_index)
        logger.info(
            "[RAG] 合同索引完成(异步) | contract_id=%s chunks=%d total_elapsed=%.1fms",
            contract_id, chunk_count, (time.perf_counter() - t0) * 1000,
        )
        return chunk_count

    def retrieve_relevant_clauses(self, query: str, top_k: int = 5) -> List[Dict]:
        """纯向量检索：没有 rerank，也没有关键词混合召回。"""
        t0 = time.perf_counter()
        results = embedding_service.search_similar(query, top_k)
        logger.info(
            "[RAG] 语义检索完成 | query_len=%d top_k=%d hits=%d elapsed=%.1fms",
            len(query), top_k, len(results), (time.perf_counter() - t0) * 1000,
        )
        return results

    def build_context_for_llm(self, query: str, top_k: int = 5) -> str:
        t0 = time.perf_counter()
        results = self.retrieve_relevant_clauses(query, top_k)
        # 固定哨兵串：risk_analysis_service 靠字符串相等判断"召回为空"并降级，改动必须两边同步
        if not results:
            logger.info("[RAG] 上下文构建完成 | 无相关条款 elapsed=%.1fms", (time.perf_counter() - t0) * 1000)
            return "无相关合同条款。"

        context_parts = []
        for i, result in enumerate(results):
            doc = result.get("document", "")
            meta = result.get("metadata", {})
            page_no = meta.get("page", "未知")
            # 页码必须显式写进上下文，模型才可能正确引用（提示词要求不得编造页码）
            context_parts.append(f"[条款 {i+1}]（第{page_no}页）\n{doc}")

        context = "\n\n".join(context_parts)
        logger.info(
            "[RAG] 上下文构建完成 | clauses=%d context_len=%d elapsed=%.1fms",
            len(results), len(context), (time.perf_counter() - t0) * 1000,
        )
        return context

    def download_contract_content(self, contract_url: str) -> Optional[str]:
        # 旧版"整篇纯文本"下载入口：异常统一返回 None；
        # 主链路已改用 PDF 字节流 + pdfplumber，这里保留给脚本或兼容调用
        try:
            response = httpx.get(contract_url, timeout=settings.PDF_DOWNLOAD_TIMEOUT,
                                 follow_redirects=True)
            response.raise_for_status()
            return response.text
        except Exception:
            return None


rag_service = RagService()
