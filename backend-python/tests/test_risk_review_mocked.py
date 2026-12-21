from decimal import Decimal
from unittest.mock import AsyncMock, patch

import pytest
from fastapi.testclient import TestClient

from app.main import app
from app.models.risk_models import RiskReviewResult, RiskLevel


@pytest.fixture
def client():
    return TestClient(app)


class TestRiskReviewWithMockedLLM:

    @patch("app.services.risk_analysis_service.rag_service")
    @patch("app.services.risk_analysis_service.llm_service")
    def test_review_with_mocked_llm_low_risk(self, mock_llm, mock_rag, client):
        mock_rag.index_contract_async = AsyncMock(return_value=5)
        mock_rag.build_context_for_llm.return_value = (
            "[条款 1] (约第3页附近)\n单次付款上限为50000元。\n"
            "[条款 2] (约第5页附近)\n累计付款不超过合同总金额。"
        )

        mock_llm.analyze_risk.return_value = RiskReviewResult(
            is_match=True,
            invoice_amount=Decimal("45000.00"),
            contract_limit=Decimal("50000.00"),
            risk_level=RiskLevel.LOW,
            risk_description="发票金额45000元在合同单次付款上限50000元范围内，未发现异常。",
            contract_reference="第3页第2条",
        )

        request_body = {
            "invoice_id": 1,
            "invoice_no": "INV-2024-001",
            "invoice_amount": "45000.00",
            "supplier_id": 1,
            "contract_id": 1,
            "contract_url": "http://localhost:9000/contracts/test.pdf",
        }

        response = client.post("/api/v1/review", json=request_body)

        assert response.status_code == 200
        json_data = response.json()
        assert json_data["code"] == 200

        data = json_data["data"]
        assert data["is_match"] is True
        assert data["risk_level"] == "低风险"
        assert Decimal(data["invoice_amount"]) == Decimal("45000.00")
        assert Decimal(data["contract_limit"]) == Decimal("50000.00")
        assert "未发现异常" in data["risk_description"]
        assert data["contract_reference"] == "第3页第2条"

        mock_rag.index_contract_async.assert_called_once_with(
            1, "http://localhost:9000/contracts/test.pdf", None
        )
        mock_rag.build_context_for_llm.assert_called_once()
        mock_llm.analyze_risk.assert_called_once()

    @patch("app.services.risk_analysis_service.rag_service")
    @patch("app.services.risk_analysis_service.llm_service")
    def test_review_with_mocked_llm_high_risk(self, mock_llm, mock_rag, client):
        mock_rag.index_contract_async = AsyncMock(return_value=3)
        mock_rag.build_context_for_llm.return_value = (
            "[条款 1] (约第4页附近)\n单次付款上限为50000元。"
        )

        mock_llm.analyze_risk.return_value = RiskReviewResult(
            is_match=False,
            invoice_amount=Decimal("65000.00"),
            contract_limit=Decimal("50000.00"),
            risk_level=RiskLevel.HIGH,
            risk_description="发票金额65000元超出合同单次付款上限50000元，超出30%，属于高风险。",
            contract_reference="第4页第3条",
        )

        request_body = {
            "invoice_id": 2,
            "invoice_no": "INV-2024-002",
            "invoice_amount": "65000.00",
            "supplier_id": 1,
            "contract_id": 2,
            "contract_url": "http://localhost:9000/contracts/contract2.pdf",
        }

        response = client.post("/api/v1/review", json=request_body)

        assert response.status_code == 200
        json_data = response.json()
        assert json_data["code"] == 200

        data = json_data["data"]
        assert data["is_match"] is False
        assert data["risk_level"] == "高风险"
        assert Decimal(data["invoice_amount"]) == Decimal("65000.00")
        assert "超出" in data["risk_description"]

    @patch("app.services.risk_analysis_service.rag_service")
    def test_review_rag_failure_fallback(self, mock_rag, client):
        mock_rag.index_contract_async = AsyncMock(side_effect=Exception("ChromaDB connection failed"))

        request_body = {
            "invoice_id": 3,
            "invoice_no": "INV-2024-003",
            "invoice_amount": "45000.00",
            "supplier_id": 1,
            "contract_id": 3,
            "contract_url": "http://localhost:9000/contracts/fail.pdf",
            "contract_limit": "50000.00",
        }

        response = client.post("/api/v1/review", json=request_body)

        assert response.status_code == 200
        json_data = response.json()
        assert json_data["code"] == 200

        data = json_data["data"]
        assert data["risk_level"] == "低风险"
        assert data["is_match"] is True

    @patch("app.services.risk_analysis_service.rag_service")
    @patch("app.services.risk_analysis_service.llm_service")
    def test_review_llm_failure_fallback(self, mock_llm, mock_rag, client):
        mock_rag.index_contract_async = AsyncMock(return_value=5)
        mock_rag.build_context_for_llm.return_value = (
            "[条款 1] (约第3页附近)\n单次付款上限为50000元。"
        )
        mock_llm.analyze_risk.side_effect = Exception("OpenAI API timeout")

        request_body = {
            "invoice_id": 4,
            "invoice_no": "INV-2024-004",
            "invoice_amount": "45000.00",
            "supplier_id": 1,
            "contract_id": 4,
            "contract_url": "http://localhost:9000/contracts/timeout.pdf",
            "contract_limit": "50000.00",
        }

        response = client.post("/api/v1/review", json=request_body)

        assert response.status_code == 200
        json_data = response.json()
        assert json_data["code"] == 200

        data = json_data["data"]
        assert data["risk_level"] == "低风险"
        assert data["is_match"] is True
