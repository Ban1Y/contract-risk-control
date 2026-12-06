from decimal import Decimal
from enum import Enum
from typing import Generic, Optional, TypeVar

from pydantic import BaseModel, Field

T = TypeVar("T")


class RiskLevel(str, Enum):
    LOW = "低风险"
    MEDIUM = "中风险"
    HIGH = "高风险"


class RiskReviewResult(BaseModel):
    is_match: bool = Field(
        ...,
        description="发票金额是否在合同限额内",
        json_schema_extra={"example": True}
    )
    invoice_amount: Decimal = Field(
        ...,
        description="发票金额",
        json_schema_extra={"example": "45000.00"}
    )
    contract_limit: Decimal = Field(
        ...,
        description="合同单次付款上限",
        json_schema_extra={"example": "50000.00"}
    )
    risk_level: RiskLevel = Field(
        ...,
        description="风险等级：低风险/中风险/高风险",
        json_schema_extra={"example": "低风险"}
    )
    risk_description: str = Field(
        ...,
        description="风险描述，详细说明风险原因和建议",
        json_schema_extra={"example": "发票金额45000元在合同单次付款上限50000元范围内，未发现异常。"}
    )
    contract_reference: Optional[str] = Field(
        default=None,
        description="合同条款引用，如页码和条款编号",
        json_schema_extra={"example": "第4页第3条"}
    )

    model_config = {
        "json_schema_extra": {
            "examples": [
                {
                    "is_match": True,
                    "invoice_amount": "45000.00",
                    "contract_limit": "50000.00",
                    "risk_level": "低风险",
                    "risk_description": "发票金额45000元在合同单次付款上限50000元范围内，未发现异常。",
                    "contract_reference": "第4页第3条"
                },
                {
                    "is_match": False,
                    "invoice_amount": "55000.00",
                    "contract_limit": "50000.00",
                    "risk_level": "高风险",
                    "risk_description": "发票金额55000元超出合同单次付款上限50000元，超出金额5000元，建议核实后处理。",
                    "contract_reference": "第4页第3条"
                }
            ]
        }
    }


class RiskReviewRequest(BaseModel):
    invoice_id: int = Field(
        ...,
        description="发票ID",
        json_schema_extra={"example": 1}
    )
    invoice_no: str = Field(
        ...,
        description="发票号码",
        json_schema_extra={"example": "INV-2024-001"}
    )
    invoice_amount: Decimal = Field(
        ...,
        description="发票金额（价税合计）",
        json_schema_extra={"example": "50850.00"}
    )
    supplier_id: int = Field(
        ...,
        description="供应商ID",
        json_schema_extra={"example": 1}
    )
    contract_id: int = Field(
        ...,
        description="合同ID",
        json_schema_extra={"example": 1}
    )
    contract_url: Optional[str] = Field(
        default=None,
        description="MinIO合同文件URL",
        json_schema_extra={"example": "http://localhost:9000/contracts/xxx.pdf"}
    )

    model_config = {
        "json_schema_extra": {
            "examples": [
                {
                    "invoice_id": 1,
                    "invoice_no": "INV-2024-001",
                    "invoice_amount": "50850.00",
                    "supplier_id": 1,
                    "contract_id": 1,
                    "contract_url": "http://localhost:9000/contracts/test-contract.pdf"
                }
            ]
        }
    }


class ApiResponse(BaseModel, Generic[T]):
    code: int = Field(default=200, description="响应状态码")
    message: str = Field(default="success", description="响应消息")
    data: Optional[T] = Field(default=None, description="响应数据")

    @classmethod
    def success(cls, data: T) -> "ApiResponse[T]":
        return cls(code=200, message="success", data=data)

    @classmethod
    def error(cls, message: str, code: int = 500) -> "ApiResponse[T]":
        return cls(code=code, message=message, data=None)

    model_config = {
        "json_schema_extra": {
            "examples": [
                {
                    "code": 200,
                    "message": "success",
                    "data": {
                        "is_match": True,
                        "invoice_amount": "45000.00",
                        "contract_limit": "50000.00",
                        "risk_level": "低风险",
                        "risk_description": "发票金额在合同限额内",
                        "contract_reference": "第4页第3条"
                    }
                }
            ]
        }
    }
