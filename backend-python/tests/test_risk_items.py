from decimal import Decimal
from unittest.mock import AsyncMock, patch

import pytest
from fastapi.testclient import TestClient

from app.main import app
from app.models.risk_models import RiskItem, RiskLevel, RiskReviewResult
from app.services.llm_service import LlmService


@pytest.fixture
def client():
    return TestClient(app)


def test_review_returns_structured_risks(client):
    """大模型返回的 risks 数组应原样透传给调用方，并规整等级字段。"""
    with patch("app.services.risk_analysis_service.rag_service") as mock_rag, \
            patch("app.services.risk_analysis_service.llm_service") as mock_llm:
        mock_rag.index_contract_async = AsyncMock(return_value=2)
        mock_rag.build_context_for_llm.return_value = "[条款 1]（第2页）\n单次付款上限为50000元。"
        mock_llm.analyze_risk.return_value = RiskReviewResult(
            is_match=False,
            invoice_amount=Decimal("58000.00"),
            contract_limit=Decimal("50000.00"),
            risk_level=RiskLevel.HIGH,
            risk_description="发票金额超出合同限额",
            contract_reference="第2页第1条",
            risks=[
                RiskItem(
                    type="金额超限",
                    severity="高风险",
                    page=2,
                    evidence="第2页第1条约定单次付款上限为50000元",
                    suggestion="暂停付款并提交法务复核",
                ),
                RiskItem(
                    type="发票信息不一致",
                    severity="中风险",
                    page=None,
                    evidence="发票税额与合同约定税率不一致",
                    suggestion="核对发票税率后重新提交",
                ),
            ],
        )

        response = client.post("/api/v1/review", json={
            "invoice_id": 99101,
            "invoice_no": "INV-RISK-001",
            "invoice_amount": "58000.00",
            "supplier_id": 1,
            "contract_id": 99101,
            "contract_url": "http://localhost:9000/contracts/risk-items.pdf",
            "contract_md5": "risk-items-md5-001",
        })

    assert response.status_code == 200
    data = response.json()["data"]
    assert len(data["risks"]) == 2
    assert data["risks"][0]["type"] == "金额超限"
    assert data["risks"][0]["severity"] == "高风险"
    assert data["risks"][0]["page"] == 2
    assert data["risks"][1]["page"] is None


class TestCreditRule:

    def test_low_credit_upgrades_low_risk_to_medium(self):
        level, note = LlmService()._apply_credit_rule(RiskLevel.LOW, Decimal("55"))
        assert level == RiskLevel.MEDIUM
        assert "55" in note

    def test_very_low_credit_forces_high_risk(self):
        level, note = LlmService()._apply_credit_rule(RiskLevel.LOW, Decimal("30"))
        assert level == RiskLevel.HIGH
        assert "40" in note

    def test_healthy_credit_keeps_level(self):
        level, note = LlmService()._apply_credit_rule(RiskLevel.LOW, Decimal("88"))
        assert level == RiskLevel.LOW
        assert note is None
