from decimal import Decimal
import tempfile
import os

import pytest
from fastapi.testclient import TestClient

from app.main import app


@pytest.fixture
def client():
    return TestClient(app)


def create_test_pdf() -> str:
    content = b"""%PDF-1.4
1 0 obj
<< /Type /Catalog /Pages 2 0 R >>
endobj
2 0 obj
<< /Type /Pages /Kids [3 0 R] /Count 1 >>
endobj
3 0 obj
<< /Type /Page /Parent 2 0 R /MediaBox [0 0 612 792] >>
endobj
xref
0 4
0000000000 65535 f 
0000000009 00000 n 
0000000058 00000 n 
0000000115 00000 n 
trailer
<< /Size 4 /Root 1 0 R >>
startxref
190
%%EOF"""
    fd, path = tempfile.mkstemp(suffix=".pdf")
    with os.fdopen(fd, 'wb') as f:
        f.write(content)
    return path


class TestRiskReviewEndpoint:
    
    def test_review_endpoint_returns_mock_response(self, client):
        request_body = {
            "invoice_id": 1,
            "invoice_no": "INV-2024-001",
            "invoice_amount": "45000.00",
            "supplier_id": 1,
            "contract_id": 1,
            "contract_limit": "50000.00"
        }
        
        response = client.post("/api/v1/review", json=request_body)
        
        assert response.status_code == 200
        
        json_data = response.json()
        assert json_data["code"] == 200
        assert json_data["message"] == "success"
        
        data = json_data["data"]
        assert data["is_match"] is True
        assert data["risk_level"] == "低风险"
        assert Decimal(data["invoice_amount"]) == Decimal("45000.00")
        assert Decimal(data["contract_limit"]) == Decimal("50000.00")

    def test_review_endpoint_validates_request_missing_required_field(self, client):
        request_body = {
            "invoice_id": 1,
            "invoice_no": "INV-2024-001"
        }
        
        response = client.post("/api/v1/review", json=request_body)
        
        assert response.status_code == 422
        
        json_data = response.json()
        assert "detail" in json_data

    def test_review_endpoint_validates_request_invalid_type(self, client):
        request_body = {
            "invoice_id": "not_an_integer",
            "invoice_no": "INV-2024-001",
            "invoice_amount": "50850.00",
            "supplier_id": 1,
            "contract_id": 1
        }
        
        response = client.post("/api/v1/review", json=request_body)
        
        assert response.status_code == 422

    def test_review_endpoint_accepts_minimal_request(self, client):
        request_body = {
            "invoice_id": 2,
            "invoice_no": "INV-2024-002",
            "invoice_amount": "10000.00",
            "supplier_id": 2,
            "contract_id": 2,
            "contract_limit": "50000.00"
        }
        
        response = client.post("/api/v1/review", json=request_body)
        
        assert response.status_code == 200
        assert response.json()["data"]["risk_level"] == "低风险"

    def test_review_endpoint_amount_mismatch(self, client):
        request_body = {
            "invoice_id": 3,
            "invoice_no": "INV-2024-003",
            "invoice_amount": "56000.00",
            "supplier_id": 3,
            "contract_id": 3,
            "contract_limit": "50000.00"
        }
        
        response = client.post("/api/v1/review", json=request_body)
        
        assert response.status_code == 200
        data = response.json()["data"]
        assert data["is_match"] is False
        assert data["risk_level"] == "高风险"

    def test_review_endpoint_missing_limit_requires_manual_review(self, client):
        request_body = {
            "invoice_id": 4,
            "invoice_no": "INV-2024-004",
            "invoice_amount": "30000.00",
            "supplier_id": 4,
            "contract_id": 4
        }

        response = client.post("/api/v1/review", json=request_body)

        assert response.status_code == 200
        data = response.json()["data"]
        assert data["analysis_mode"] == "MISSING_CONTRACT_LIMIT"
        assert data["risk_level"] == "中风险"
        assert data["contract_limit"] is None
        assert data["risks"][0]["type"] == "合同限额缺失"

    def test_parse_pdf_endpoint_success(self, client):
        pdf_path = create_test_pdf()
        try:
            with open(pdf_path, 'rb') as f:
                response = client.post(
                    "/api/v1/pdf/parse",
                    files={"file": ("test.pdf", f, "application/pdf")}
                )
            
            assert response.status_code == 200
            json_data = response.json()
            assert json_data["code"] == 200
            assert json_data["data"]["file_name"] == "test.pdf"
            assert "page_count" in json_data["data"]
        finally:
            os.remove(pdf_path)

    def test_parse_pdf_endpoint_no_file(self, client):
        response = client.post("/api/v1/pdf/parse")
        assert response.status_code == 422
