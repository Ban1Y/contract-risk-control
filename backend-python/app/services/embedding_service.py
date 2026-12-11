import os
from typing import List, Optional

import chromadb
from langchain_openai import OpenAIEmbeddings
from langchain_text_splitters import RecursiveCharacterTextSplitter

from app.config import settings


class EmbeddingService:
    def __init__(self):
        self.embeddings: Optional[OpenAIEmbeddings] = None
        self._chroma_client = None
        self._collection = None

    def _ensure_embeddings(self):
        if self.embeddings is None:
            if settings.OPENAI_API_KEY:
                self.embeddings = OpenAIEmbeddings(
                    model=settings.EMBEDDING_MODEL,
                    openai_api_key=settings.OPENAI_API_KEY,
                    openai_api_base=settings.OPENAI_API_BASE,
                )
            else:
                raise RuntimeError("OPENAI_API_KEY not configured")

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