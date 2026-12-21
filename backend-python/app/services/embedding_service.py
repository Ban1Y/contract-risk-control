import logging
import os
from typing import List, Optional

import chromadb
from langchain_openai import OpenAIEmbeddings
from langchain_text_splitters import RecursiveCharacterTextSplitter

from app.config import settings

logger = logging.getLogger(__name__)


class EmbeddingService:
    def __init__(self):
        self.embeddings: Optional[OpenAIEmbeddings] = None
        self._chroma_client = None
        self._collection = None

    def _ensure_embeddings(self):
        if self.embeddings is None:
            api_key = settings.EMBEDDING_API_KEY or settings.OPENAI_API_KEY
            api_base = settings.EMBEDDING_API_BASE or settings.OPENAI_API_BASE

            if not api_key:
                raise RuntimeError("EMBEDDING_API_KEY 或 OPENAI_API_KEY 未配置")

            # DeepSeek 不提供 embeddings 接口，共用地址会让索引必然失败
            if not settings.EMBEDDING_API_BASE and api_base and "deepseek" in api_base.lower():
                logger.warning(
                    "[Embedding] 当前嵌入模型与聊天模型共用 DeepSeek 地址（%s），"
                    "但 DeepSeek 不提供 embeddings 接口；请配置 EMBEDDING_API_BASE/EMBEDDING_API_KEY "
                    "指向支持 embeddings 的服务，否则语义检索将持续降级为数值比对",
                    api_base,
                )

            self.embeddings = OpenAIEmbeddings(
                model=settings.EMBEDDING_MODEL,
                openai_api_key=api_key,
                openai_api_base=api_base,
            )

    def _init_chromadb(self):
        if self._chroma_client is not None:
            return
            
        persist_dir = settings.CHROMA_PERSIST_DIR
        os.makedirs(persist_dir, exist_ok=True)

        self._chroma_client = chromadb.PersistentClient(path=persist_dir)
        collection_name = "contract_risks"

        try:
            self._collection = self._chroma_client.get_collection(name=collection_name)
        except Exception:
            self._collection = self._chroma_client.create_collection(
                name=collection_name,
                metadata={"hnsw:space": "cosine"},
            )

    @property
    def collection(self):
        self._init_chromadb()
        return self._collection

    def embed_text(self, text: str) -> List[float]:
        self._ensure_embeddings()
        return self.embeddings.embed_query(text)

    def embed_documents(self, texts: List[str]) -> List[List[float]]:
        self._ensure_embeddings()
        return self.embeddings.embed_documents(texts)

    def split_text(self, text: str, chunk_size: int = 1000, overlap: int = 200) -> List[str]:
        splitter = RecursiveCharacterTextSplitter(
            chunk_size=chunk_size,
            chunk_overlap=overlap,
            separators=["\n\n", "\n", "。", "！", "？", "，", " ", ""],
        )
        return splitter.split_text(text)

    def index_document(self, doc_id: str, text: str, metadata: dict = None) -> int:
        chunks = self.split_text(text)
        if not chunks:
            return 0

        embeddings = self.embed_documents(chunks)
        ids = [f"{doc_id}_chunk_{i}" for i in range(len(chunks))]
        metadatas = [metadata or {} for _ in chunks]

        self.collection.add(
            ids=ids,
            embeddings=embeddings,
            documents=chunks,
            metadatas=metadatas,
        )
        return len(chunks)

    def index_pages(self, doc_id: str, pages: List[str], metadata: dict = None) -> int:
        """按页切块入库，chunk 元数据保留真实页码，供条款溯源与前端定位使用。

        同一合同重复分析时先清理旧 chunk，避免 Chroma 主键冲突与索引膨胀。
        """
        base_metadata = dict(metadata or {})
        contract_id = base_metadata.get("contract_id")
        if contract_id is not None:
            try:
                self.collection.delete(where={"contract_id": str(contract_id)})
            except Exception as e:
                logger.warning("[Embedding] 旧索引清理失败（可忽略）: %s", e)

        ids: List[str] = []
        documents: List[str] = []
        metadatas: List[dict] = []

        for page_no, page_text in enumerate(pages, start=1):
            if not page_text or not page_text.strip():
                continue
            for chunk_no, chunk in enumerate(self.split_text(page_text)):
                if not chunk.strip():
                    continue
                ids.append(f"{doc_id}_p{page_no}_c{chunk_no}")
                documents.append(chunk)
                meta = dict(base_metadata)
                meta["page"] = page_no
                meta["chunk_index"] = chunk_no
                metadatas.append(meta)

        if not documents:
            return 0

        # 同一文档内若出现重复主键，仅保留首次出现，避免 Chroma 报错
        unique_index = {}
        for index, chunk_id in enumerate(ids):
            unique_index.setdefault(chunk_id, index)
        if len(unique_index) != len(ids):
            keep = list(unique_index.values())
            ids = [ids[i] for i in keep]
            documents = [documents[i] for i in keep]
            metadatas = [metadatas[i] for i in keep]

        embeddings = self.embed_documents(documents)
        self.collection.add(
            ids=ids,
            embeddings=embeddings,
            documents=documents,
            metadatas=metadatas,
        )
        return len(documents)

    def is_indexed(self, contract_id: int, file_md5: Optional[str]) -> bool:
        """判断同一合同、同一文件是否已建过索引，用于跳过重复解析与重复嵌入。"""
        if not contract_id or not file_md5:
            return False
        try:
            result = self.collection.get(
                where={
                    "$and": [
                        {"contract_id": str(contract_id)},
                        {"md5": file_md5},
                    ]
                },
                limit=1,
            )
            return bool(result.get("ids"))
        except Exception as e:
            logger.warning("[Embedding] 索引命中检查失败（将重新索引）: %s", e)
            return False

    def search_similar(self, query: str, top_k: int = 5) -> List[dict]:
        query_embedding = self.embed_text(query)
        results = self.collection.query(
            query_embeddings=[query_embedding],
            n_results=top_k,
        )

        output = []
        if results["ids"] and results["ids"][0]:
            for i, doc_id in enumerate(results["ids"][0]):
                output.append({
                    "id": doc_id,
                    "document": results["documents"][0][i] if results["documents"] else "",
                    "distance": results["distances"][0][i] if results["distances"] else 0,
                    "metadata": results["metadatas"][0][i] if results["metadatas"] else {},
                })
        return output

    def delete_collection(self):
        try:
            if self._chroma_client:
                self._chroma_client.delete_collection(name="contract_risks")
            self._chroma_client = None
            self._collection = None
        except Exception:
            pass


embedding_service = EmbeddingService()