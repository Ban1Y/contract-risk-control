from decimal import Decimal

import pytest
from fastapi.testclient import TestClient

import app.routers.ocr_router as ocr_router
from app.main import app
from app.utils.invoice_ocr import extract_invoice_from_bytes, parse_invoice_text


SAMPLE_TEXT = """增值税专用发票
发票号码：12345678901234567890
开票日期：2026年12月01日
购买方
名称：北京示例科技有限公司
纳税人识别号：91110000123456789X
销售方
名称：上海供应链有限公司
纳税人识别号：91310000987654321Y
金额 税额
1000.00 130.00
价税合计（大写）壹仟壹佰叁拾元整 （小写）¥1130.00
"""


@pytest.fixture
def client():
    return TestClient(app)


class TestParseInvoiceText:
    def test_parse_chinese_vat_invoice(self):
        result = parse_invoice_text(SAMPLE_TEXT)

        assert result["invoice_no"] == "12345678901234567890"
        assert result["invoice_date"] == "2026-12-01"
        assert result["supplier_name"] == "上海供应链有限公司"
        assert result["supplier_tax_no"] == "91310000987654321Y"
        assert Decimal(result["amount"]) == Decimal("1000.00")
        assert Decimal(result["tax_amount"]) == Decimal("130.00")
        assert Decimal(result["total_amount"]) == Decimal("1130.00")
        assert result["invoice_type"] == "SPECIAL"
        assert result["confidence"] == 100
        assert result["warnings"] == []

    def test_tax_split_from_total_when_rate_present(self):
        text = "增值税普通发票\n价税合计（小写）¥1130.00\n税率13%\n"
        result = parse_invoice_text(text)

        assert result["invoice_type"] == "NORMAL"
        assert Decimal(result["amount"]) == Decimal("1000.00")
        assert Decimal(result["tax_amount"]) == Decimal("130.00")
        assert Decimal(result["total_amount"]) == Decimal("1130.00")
        assert any("13%" in w for w in result["warnings"])

    def test_total_derived_from_amount_and_tax(self):
        text = "金额：1000.00\n税额：130.00\n"
        result = parse_invoice_text(text)

        assert Decimal(result["amount"]) == Decimal("1000.00")
        assert Decimal(result["tax_amount"]) == Decimal("130.00")
        assert Decimal(result["total_amount"]) == Decimal("1130.00")
        assert any("价税合计" in w for w in result["warnings"])
        assert result["confidence"] == 25

    def test_english_invoice_labels(self):
        text = "Invoice No: INV-2026-0001\nInvoice Date: 2026-11-30\nTotal: 565.00\nTax: 65.00\n"
        result = parse_invoice_text(text)

        assert result["invoice_no"] == "INV-2026-0001"
        assert result["invoice_date"] == "2026-11-30"
        assert Decimal(result["total_amount"]) == Decimal("565.00")
        assert Decimal(result["tax_amount"]) == Decimal("65.00")
        assert Decimal(result["amount"]) == Decimal("500.00")


class TestOcrEndpoint:
    def test_endpoint_success(self, client, monkeypatch):
        monkeypatch.setattr(
            ocr_router, "extract_invoice_from_bytes",
            lambda content, filename: (SAMPLE_TEXT, "PDF_TEXT")
        )
        monkeypatch.setattr(ocr_router.settings, "OPENAI_API_KEY", None)

        response = client.post(
            "/api/v1/ocr/invoice",
            files={"file": ("invoice.pdf", b"%PDF-1.4 fake-content", "application/pdf")},
        )

        assert response.status_code == 200
        body = response.json()
        assert body["code"] == 200
        data = body["data"]
        assert data["invoice_no"] == "12345678901234567890"
        assert data["supplier_name"] == "上海供应链有限公司"
        assert data["engine"] == "PDF_TEXT"
        assert Decimal(str(data["total_amount"])) == Decimal("1130.00")

    def test_endpoint_rejects_unsupported_extension(self, client):
        response = client.post(
            "/api/v1/ocr/invoice",
            files={"file": ("invoice.txt", b"plain text", "text/plain")},
        )
        assert response.status_code == 200
        body = response.json()
        assert body["code"] == 400
        assert "PDF" in body["message"]

    def test_endpoint_maps_value_error_to_400(self, client, monkeypatch):
        def raise_error(content, filename):
            raise ValueError("PDF 未提取到文本层")

        monkeypatch.setattr(ocr_router, "extract_invoice_from_bytes", raise_error)
        response = client.post(
            "/api/v1/ocr/invoice",
            files={"file": ("scan.pdf", b"%PDF-1.4", "application/pdf")},
        )
        body = response.json()
        assert body["code"] == 400
        assert "文本层" in body["message"]

    def test_endpoint_requires_file(self, client):
        response = client.post("/api/v1/ocr/invoice")
        assert response.status_code == 422


class TestExtractInvoiceBytes:
    def test_rejects_empty_content(self):
        with pytest.raises(ValueError, match="为空"):
            extract_invoice_from_bytes(b"", "invoice.pdf")

    def test_rejects_unsupported_extension(self):
        with pytest.raises(ValueError, match="仅支持"):
            extract_invoice_from_bytes(b"hello", "invoice.txt")


def _build_text_pdf(lines: list) -> bytes:
    import fitz

    doc = fitz.open()
    page = doc.new_page()
    y = 60
    for line in lines:
        page.insert_text((40, y), line, fontname="china-s", fontsize=11)
        y += 18
    data = doc.tobytes()
    doc.close()
    return data


class TestRealPdfExtraction:
    def test_pdf_text_layer_extracts_invoice_fields(self):
        pdf_bytes = _build_text_pdf([
            "增值税专用发票",
            "发票号码：87654321098765432109",
            "开票日期：2026年10月15日",
            "销售方",
            "名称：深圳示例供应链有限公司",
            "纳税人识别号：91440300MA5EXAMPLE",
            "金额 税额",
            "2000.00 260.00",
            "价税合计（大写）贰仟贰佰陆拾元整 （小写）¥2260.00",
        ])

        text, engine = extract_invoice_from_bytes(pdf_bytes, "invoice.pdf")
        result = parse_invoice_text(text)

        assert engine == "PDF_TEXT"
        assert result["invoice_no"] == "87654321098765432109"
        assert result["invoice_date"] == "2026-10-15"
        assert result["supplier_name"] == "深圳示例供应链有限公司"
        assert Decimal(result["amount"]) == Decimal("2000.00")
        assert Decimal(result["tax_amount"]) == Decimal("260.00")
        assert Decimal(result["total_amount"]) == Decimal("2260.00")
