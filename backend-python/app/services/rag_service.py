import logging
import time
from typing import Dict, List, Optional

import httpx

from app.services.embedding_service import embedding_service
from app.utils.pdf_parser import extract_text_from_pdf_url

logger = logging.getLogger(__name__)


class RagService:
    def index_contract(self, contract_id: int, contract_url: str) -> int:
        t0 = time.perf_counter()
        logger.info("[RAG] 开始索引合同 | contract_id=%s url=%s", contract_id, contract_url)

        t1 = time.perf_counter()
        parse_result = extract_text_from_pdf_url(contract_url)
        logger.info(
            "[RAG] PDF解析完成 | file=%s pages=%d text_len=%d elapsed=%.1fms",
            parse_result.file_name, parse_result.page_count, len(parse_result.full_text),
            (time.perf_counter() - t1) * 1000,
        )

        metadata = {
            "contract_id": str(contract_id),
            "file_name": parse_result.file_name,
            "page_count": str(parse_result.page_count),
        }

        t2 = time.perf_counter()
        chunk_count = embedding_service.index_document(
            doc_id=f"contract_{contract_id}",
            text=parse_result.full_text,
            metadata=metadata,
        )
        logger.info(
            "[RAG] 向量索引完成 | chunks=%d elapsed=%.1fms",
            chunk_count, (time.perf_counter() - t2) * 1000,
        )

        logger.info(
            "[RAG] 合同索引完成 | contract_id=%s total_elapsed=%.1fms",
            contract_id, (time.perf_counter() - t0) * 1000,
        )
        return chunk_count

    def retrieve_relevant_clauses(self, query: str, top_k: int = 5) -> List[Dict]:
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
        if not results:
            logger.info("[RAG] 上下文构建完成 | 无相关条款 elapsed=%.1fms", (time.perf_counter() - t0) * 1000)
            return "无相关合同条款。"

        context_parts = []
        for i, result in enumerate(results):
            doc = result.get("document", "")
            meta = result.get("metadata", {})
            page_hint = meta.get("page_count", "未知")
            context_parts.append(f"[条款 {i+1}] (约第{page_hint}页附近)\n{doc}")

        context = "\n\n".join(context_parts)
        logger.info(
            "[RAG] 上下文构建完成 | clauses=%d context_len=%d elapsed=%.1fms",
            len(results), len(context), (time.perf_counter() - t0) * 1000,
        )
        return context

    def download_contract_content(self, contract_url: str) -> Optional[str]:
        try:
            response = httpx.get(contract_url, timeout=30)
            response.raise_for_status()
            return response.text
        except Exception:
            return None


rag_service = RagService()
