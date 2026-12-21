"""真实 RAG 链路测试：真实切块、Chroma 向量检索 + Mock LLM。

不访问网络：嵌入模型替换为确定性的本地假向量，PDF 解析结果直接构造。
"""

import hashlib
from decimal import Decimal
from unittest.mock import patch

import pytest

from app.config import settings
from app.models.risk_models import RiskLevel, RiskReviewResult
from app.services.embedding_service import embedding_service
from app.services.llm_service import llm_service
from app.services.rag_service import rag_service
from app.utils.pdf_parser import PdfParseResult


class FakeEmbeddings:
    """基于哈希的确定性向量，保证检索可复现且无需外部 API。"""

    @staticmethod
    def _vector(text: str):
        digest = hashlib.sha256(text.encode("utf-8")).digest()
        return [byte / 255.0 for byte in digest[:16]]

    def embed_documents(self, texts):
        return [self._vector(text) for text in texts]

    def embed_query(self, text):
        return self._vector(text)


@pytest.fixture
def rag_env(tmp_path):
    """临时 Chroma 目录 + 假嵌入模型，测试结束后恢复全局状态。"""

    original_dir = settings.CHROMA_PERSIST_DIR
    original_embeddings = embedding_service.embeddings
    original_client = embedding_service._chroma_client
    original_collection = embedding_service._collection

    settings.CHROMA_PERSIST_DIR = str(tmp_path / "chroma")
    embedding_service.embeddings = FakeEmbeddings()
    embedding_service._chroma_client = None
    embedding_service._collection = None

    yield

    embedding_service.delete_collection()
    embedding_service._chroma_client = None
    embedding_service._collection = None
    embedding_service.embeddings = original_embeddings
    embedding_service._chroma_client = original_client
    embedding_service._collection = original_collection
    settings.CHROMA_PERSIST_DIR = original_dir


def build_parse_result() -> PdfParseResult:
    pages = [
        "第一条 付款条款：甲方单次付款上限为人民币50000元，超出需重新审批。",
        "第二条 累计付款：累计付款金额不得超过合同总金额100000元。",
        "第三条 争议解决：双方应友好协商，协商不成提交合同签订地法院。",
    ]
    return PdfParseResult(
        full_text="\n".join(pages),
        page_count=len(pages),
        tables=[],
        file_name="rag-test.pdf",
        file_size=1024,
        pages=pages,
    )


class TestRealRagWithMockLlm:

    def test_index_and_retrieve_keeps_real_page_numbers(self, rag_env):
        parse_result = build_parse_result()

        chunks = rag_service._index_parse_result(90001, parse_result, "md5-rag-90001")
        assert chunks >= 3

        assert embedding_service.is_indexed(90001, "md5-rag-90001") is True

        context = rag_service.build_context_for_llm("单次付款上限 金额限制", top_k=2)
        assert "第1页" in context or "第2页" in context
        assert "单次付款上限" in context

    def test_reindex_same_contract_is_idempotent(self, rag_env):
        parse_result = build_parse_result()

        first = rag_service._index_parse_result(90002, parse_result, "md5-rag-90002")
        second = rag_service._index_parse_result(90002, parse_result, "md5-rag-90002")

        assert first == second
        assert embedding_service.collection.count() == first

    def test_review_endpoint_uses_real_rag_context(self, rag_env):
        """走真实切块/索引/检索，仅 Mock 下载与 LLM，验证上下文里带真实页码。"""

        parse_result = build_parse_result()
        captured = {}

        async def fake_index(contract_id, contract_url, contract_md5):
            return rag_service._index_parse_result(contract_id, parse_result, contract_md5)

        def fake_llm(invoice_amount, contract_context, contract_limit=None,
                     contract_amount=None, supplier_credit_score=None):
            captured["context"] = contract_context
            captured["credit"] = supplier_credit_score
            return RiskReviewResult(
                is_match=True,
                invoice_amount=Decimal(invoice_amount),
                contract_limit=Decimal("50000.00"),
                risk_level=RiskLevel.LOW,
                risk_description="单次付款上限为50000元，发票金额未超限。",
                contract_reference="第1页第1条",
                analysis_mode="LLM",
                supplier_credit_score=supplier_credit_score,
            )

        from fastapi.testclient import TestClient
        from app.main import app
        from app.services import risk_analysis_service as service_module

        with patch.object(service_module.rag_service, "index_contract_async", fake_index), \
                patch.object(llm_service, "analyze_risk", fake_llm), \
                patch.object(service_module._result_cache, "get", return_value=None):
            response = TestClient(app).post("/api/v1/review", json={
                "invoice_id": 90003,
                "invoice_no": "INV-RAG-90003",
                "invoice_amount": "48000.00",
                "supplier_id": 1,
                "contract_id": 90003,
                "contract_url": "http://example.com/rag-test.pdf",
                "contract_md5": "md5-rag-90003",
                "contract_limit": "50000.00",
                "supplier_credit_score": "82.00",
            })

        assert response.status_code == 200
        data = response.json()["data"]
        assert data["analysis_mode"] == "LLM"
        assert data["risk_level"] == "低风险"
        assert "第1页" in captured["context"]
        assert "单次付款上限" in captured["context"]
        assert captured["credit"] == Decimal("82.00")
