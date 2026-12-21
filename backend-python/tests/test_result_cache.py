from decimal import Decimal
from unittest.mock import AsyncMock, patch

import pytest
from fastapi.testclient import TestClient

from app.main import app
from app.models.risk_models import RiskLevel, RiskReviewResult
from app.utils.result_cache import TtlCache


@pytest.fixture
def client():
    return TestClient(app)


class TestTtlCache:

    def test_expired_entry_returns_none(self):
        cache = TtlCache(ttl_seconds=0, max_size=10)
        cache.set(("a",), {"value": 1})
        assert cache.get(("a",)) is None

    def test_lru_eviction_keeps_max_size(self):
        cache = TtlCache(ttl_seconds=60, max_size=2)
        cache.set(("a",), 1)
        cache.set(("b",), 2)
        cache.set(("c",), 3)
        assert len(cache) == 2
        assert cache.get(("a",)) is None
        assert cache.get(("c",)) == 3


class TestRiskAnalysisCache:

    def test_second_review_reuses_cached_result(self, client):
        request_body = {
            "invoice_id": 99001,
            "invoice_no": "INV-CACHE-001",
            "invoice_amount": "45000.00",
            "supplier_id": 1,
            "contract_id": 99001,
            "contract_url": "http://localhost:9000/contracts/cache-hit.pdf",
            "contract_md5": "cache-test-md5-0001",
        }

        with patch("app.services.risk_analysis_service.rag_service") as mock_rag, \
                patch("app.services.risk_analysis_service.llm_service") as mock_llm:
            mock_rag.index_contract_async = AsyncMock(return_value=3)
            mock_rag.build_context_for_llm.return_value = (
                "[条款 1]（第2页）\n单次付款上限为50000元。"
            )
            mock_llm.analyze_risk.return_value = RiskReviewResult(
                is_match=True,
                invoice_amount=Decimal("45000.00"),
                contract_limit=Decimal("50000.00"),
                risk_level=RiskLevel.LOW,
                risk_description="发票金额在合同单次付款上限范围内。",
                contract_reference="第2页第1条",
            )

            first = client.post("/api/v1/review", json=request_body)
            second = client.post("/api/v1/review", json=request_body)

        assert first.status_code == 200
        assert second.status_code == 200
        assert first.json()["data"]["risk_level"] == second.json()["data"]["risk_level"]
        # 第二次命中缓存，不应重复下载/索引，也不应重复调用大模型
        assert mock_rag.index_contract_async.await_count == 1
        assert mock_llm.analyze_risk.call_count == 1
