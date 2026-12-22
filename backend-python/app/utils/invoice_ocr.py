"""
发票 OCR 字段抽取工具。

支持两类输入：
1) 电子发票 PDF（文本层）—— 使用 pdfplumber 提取文本，开箱即用；
2) 图片（PNG/JPG）—— 可选依赖 pytesseract + Pillow + Tesseract 二进制；
   未安装时给出明确的提示，不影响 PDF 链路。

字段抽取采用「正则规则 + 金额交叉校验」：优先从文本中定位发票号码、开票日期、
销售方、金额/税额/价税合计，再根据 价税合计 = 金额 + 税额 补齐缺失项。
可选由 LLM 做结构化规整（由路由层决定是否调用），正则结果始终作为兜底。
"""

import io
import logging
import re
from decimal import Decimal, InvalidOperation, ROUND_HALF_UP
from typing import Dict, List, Optional

from app.utils.pdf_parser import extract_text_from_pdf_bytes

logger = logging.getLogger(__name__)

MONEY_PATTERN = r"([0-9][0-9,]*(?:\.[0-9]{1,2})?)"
MAX_FILE_SIZE = 10 * 1024 * 1024

INVOICE_TYPES = (
    ("SPECIAL", ("专用发票", "增值税专用发票")),
    ("NORMAL", ("普通发票", "增值税普通发票")),
    ("ELECTRONIC", ("电子发票", "电子普通发票", "全电发票")),
)


def _to_decimal(value: Optional[str]) -> Optional[Decimal]:
    if value is None:
        return None
    cleaned = str(value).replace(",", "").replace("¥", "").replace("￥", "").strip()
    if not cleaned:
        return None
    try:
        return Decimal(cleaned).quantize(Decimal("0.01"), rounding=ROUND_HALF_UP)
    except (InvalidOperation, ValueError):
        return None


def _fmt(value: Optional[Decimal]) -> Optional[str]:
    return f"{value:.2f}" if value is not None else None


def _search(patterns: List[str], text: str) -> Optional[str]:
    for pattern in patterns:
        match = re.search(pattern, text, re.IGNORECASE | re.MULTILINE)
        if match:
            value = match.group(1).strip()
            if value:
                return value
    return None


def _normalize_date(raw: Optional[str]) -> Optional[str]:
    if not raw:
        return None
    digits = re.findall(r"\d+", raw)
    if len(digits) < 3:
        return None
    year, month, day = int(digits[0]), int(digits[1]), int(digits[2])
    if year < 1990 or year > 2100 or not 1 <= month <= 12 or not 1 <= day <= 31:
        return None
    return f"{year:04d}-{month:02d}-{day:02d}"


def _extract_invoice_type(text: str) -> Optional[str]:
    # 先判断专用发票，避免"电子普通发票"误判为电子专用
    if "专用发票" in text:
        return "SPECIAL"
    if "电子发票" in text or "全电发票" in text:
        return "ELECTRONIC"
    if "普通发票" in text:
        return "NORMAL"
    return None


def _extract_supplier(text: str) -> tuple:
    """销售方通常位于购买方信息之后，优先截取"销售方"附近文本，其次取最后一个名称。"""
    supplier_name = None
    supplier_tax_no = None

    seller_idx = max(text.rfind("销售方"), text.rfind("销方"))
    if seller_idx >= 0:
        block = text[seller_idx:seller_idx + 300]
        supplier_name = _search([
            r"名称[ \t]*[:：]?[ \t]*([^\s\r\n]{2,60})",
            r"名\s*称[ \t]*[:：]?[ \t]*([^\s\r\n]{2,60})",
        ], block)
        supplier_tax_no = _search([
            r"(?:纳税人识别号|统一社会信用代码|税号)[ \t]*[:：]?[ \t]*([0-9A-Z]{15,20})",
        ], block)

    if not supplier_name:
        names = re.findall(r"名称[ \t]*[:：]?[ \t]*([^\s\r\n]{2,60})", text)
        if names:
            supplier_name = names[-1].strip()
    if not supplier_tax_no:
        tax_nos = re.findall(r"(?:纳税人识别号|统一社会信用代码)[ \t]*[:：]?[ \t]*([0-9A-Z]{15,20})", text)
        if tax_nos:
            supplier_tax_no = tax_nos[-1].strip()

    return supplier_name, supplier_tax_no


def _extract_line_amounts(text: str) -> tuple:
    """处理票面"金额 税额"表头下一行两个数字的版式。"""
    lines = [line.strip() for line in text.splitlines() if line.strip()]
    for idx, line in enumerate(lines):
        if "金额" in line and "税额" in line and idx + 1 < len(lines):
            next_line = lines[idx + 1]
            numbers = re.findall(r"-?[0-9][0-9,]*(?:\.[0-9]{1,2})?", next_line)
            if len(numbers) >= 2:
                return numbers[0], numbers[1]
    return None, None


def _extract_amounts(text: str, warnings: List[str]) -> tuple:
    amount = tax_amount = total_amount = None

    # 1) 价税合计（小写）
    total_raw = _search([
        r"价税合计.*?[（(]\s*小写\s*[)）]\s*[¥￥]?[ \t]*" + MONEY_PATTERN,
        r"价税合计[^\n\r]*?[¥￥]\s*" + MONEY_PATTERN,
        r"价税合计[^\n\r]*?[:：]\s*[¥￥]?[ \t]*" + MONEY_PATTERN,
        r"(?:Total\s*Amount|Total)[ \t]*[:：]?[ \t]*[¥￥]?[ \t]*" + MONEY_PATTERN,
    ], text)
    total_amount = _to_decimal(total_raw)

    # 2) 不含税金额
    amount_raw = _search([
        r"不含税金额[ \t]*[:：]?[ \t]*[¥￥]?[ \t]*" + MONEY_PATTERN,
        r"(?<!价税)(?<!含税)金额[ \t]*[:：]?[ \t]*[¥￥]?[ \t]*" + MONEY_PATTERN,
        r"(?:^|\n)\s*Amount[ \t]*[:：]?[ \t]*[¥￥]?[ \t]*" + MONEY_PATTERN,
    ], text)
    amount = _to_decimal(amount_raw)

    # 3) 税额
    tax_raw = _search([
        r"合计税额[ \t]*[:：]?[ \t]*[¥￥]?[ \t]*" + MONEY_PATTERN,
        r"税额[ \t]*[:：]?[ \t]*[¥￥]?[ \t]*" + MONEY_PATTERN,
        r"Tax(?:\s*Amount)?[ \t]*[:：]?[ \t]*[¥￥]?[ \t]*" + MONEY_PATTERN,
    ], text)
    tax_amount = _to_decimal(tax_raw)

    # 4) 表头同行/下一行版式兜底
    if amount is None and tax_amount is None:
        line_amount, line_tax = _extract_line_amounts(text)
        amount = _to_decimal(line_amount)
        tax_amount = _to_decimal(line_tax)

    # 5) 金额交叉校验与补齐
    if total_amount is not None and amount is not None and tax_amount is None:
        tax_amount = (total_amount - amount).quantize(Decimal("0.01"))
        warnings.append("税额由价税合计减不含税金额推算")
    elif total_amount is not None and tax_amount is not None and amount is None:
        amount = (total_amount - tax_amount).quantize(Decimal("0.01"))
        warnings.append("不含税金额由价税合计减税额推算")
    elif total_amount is None and amount is not None and tax_amount is not None:
        total_amount = (amount + tax_amount).quantize(Decimal("0.01"))
        warnings.append("价税合计由金额加税额推算")
    elif total_amount is not None and amount is None and tax_amount is None:
        rate = _detect_tax_rate(text)
        if rate:
            amount = (total_amount / (Decimal("1") + rate)).quantize(Decimal("0.01"), rounding=ROUND_HALF_UP)
            tax_amount = (total_amount - amount).quantize(Decimal("0.01"))
            warnings.append(f"未识别到金额/税额，已按 {rate * 100:.0f}% 税率由价税合计拆分")
        else:
            amount = total_amount
            tax_amount = Decimal("0.00")
            warnings.append("未识别到不含税金额与税额，暂按价税合计全额作为不含税金额，请人工核对")

    return amount, tax_amount, total_amount


def _detect_tax_rate(text: str) -> Optional[Decimal]:
    match = re.search(r"税率[ \t]*[:：]?[ \t]*(\d{1,2})\s*%|(\d{1,2})\s*%", text)
    if not match:
        return None
    percent = int(match.group(1) or match.group(2))
    if percent <= 0 or percent >= 100:
        return None
    return (Decimal(percent) / Decimal("100")).quantize(Decimal("0.01"))


def parse_invoice_text(text: str) -> Dict:
    """从发票文本中抽取结构化字段，返回可直接回填前端表单的字典。"""
    source = (text or "").replace("\u3000", " ").replace("\xa0", " ")
    warnings: List[str] = []

    invoice_no = _search([
        r"(?:发票号码|发票号|票据号码)[ \t]*[:：]?[ \t]*([0-9]{6,30})",
        r"Invoice\s*(?:No\.?|Number)[ \t]*[:：]?[ \t]*([0-9A-Za-z-]{6,30})",
    ], source)

    date_raw = _search([
        r"(?:开票日期|开具日期)[ \t]*[:：]?[ \t]*(\d{4}\s*[年\-/.]\s*\d{1,2}\s*[月\-/.]\s*\d{1,2}\s*日?)",
        r"(?:Invoice\s*Date|Date)[ \t]*[:：]?[ \t]*(\d{4}[-/.]\d{1,2}[-/.]\d{1,2})",
    ], source)
    invoice_date = _normalize_date(date_raw)

    supplier_name, supplier_tax_no = _extract_supplier(source)
    amount, tax_amount, total_amount = _extract_amounts(source, warnings)
    invoice_type = _extract_invoice_type(source)

    if amount is not None and amount <= 0 and total_amount and total_amount > 0:
        warnings.append("识别到的不含税金额不大于 0，请人工核对")
    if supplier_name is None:
        warnings.append("未识别到销售方名称，可手动选择供应商")

    key_fields = [invoice_no, invoice_date, total_amount, supplier_name]
    confidence = int(round(sum(1 for value in key_fields if value is not None) / len(key_fields) * 100))

    return {
        "invoice_no": invoice_no,
        "invoice_date": invoice_date,
        "supplier_name": supplier_name,
        "supplier_tax_no": supplier_tax_no,
        "amount": _fmt(amount),
        "tax_amount": _fmt(tax_amount),
        "total_amount": _fmt(total_amount),
        "invoice_type": invoice_type,
        "confidence": confidence,
        "warnings": warnings,
        "text_preview": source[:500],
    }


def _ocr_image(content: bytes) -> str:
    try:
        import pytesseract  # type: ignore
        from PIL import Image  # type: ignore
    except ImportError as exc:
        raise ValueError(
            "图片 OCR 依赖未安装：请执行 pip install pytesseract Pillow，并安装 Tesseract 可执行程序后重试；"
            "电子发票 PDF 可直接上传识别"
        ) from exc

    try:
        image = Image.open(io.BytesIO(content))
        try:
            return pytesseract.image_to_string(image, lang="chi_sim+eng")
        except Exception:
            # 未安装中文语言包时退化为英文识别，仍可抽取数字与英文标签
            return pytesseract.image_to_string(image, lang="eng")
    except ValueError:
        raise
    except Exception as exc:
        raise ValueError(f"图片 OCR 识别失败: {exc}") from exc


def extract_invoice_from_bytes(content: bytes, file_name: str = "") -> tuple:
    """
    返回 (full_text, ocr_engine)。
    电子发票 PDF 使用文本层；图片走可选 pytesseract。
    """
    if not content:
        raise ValueError("上传文件为空")
    if len(content) > MAX_FILE_SIZE:
        raise ValueError("文件大小超过 10MB 限制，请压缩后重试")

    lower_name = (file_name or "").lower()
    if lower_name.endswith(".pdf") or content[:5] == b"%PDF-":
        parsed = extract_text_from_pdf_bytes(content, file_name or "invoice.pdf")
        text = (parsed.full_text or "").strip()
        if len(text) < 5:
            raise ValueError("PDF 未提取到文本层，可能是扫描件；请上传电子发票原件或安装 Tesseract 后使用图片 OCR")
        return text, "PDF_TEXT"

    if lower_name.endswith((".png", ".jpg", ".jpeg", ".bmp", ".webp")):
        text = (_ocr_image(content) or "").strip()
        if len(text) < 5:
            raise ValueError("图片未识别到有效文字，请确认图片清晰度")
        return text, "TESSERACT"

    raise ValueError("仅支持 PDF、PNG、JPG 格式的发票文件")
