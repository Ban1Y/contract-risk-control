"""
【文件定位】Python 侧数据契约，与 Java DTO 一一对应（Java 用 SNAKE_CASE 策略自动转换字段名）

    RiskReviewRequest    ← Java RiskAnalysisRequest        （入参）
    RiskReviewResult     → Java RiskAnalysisResponse       （出参，Java 再落 t_risk_record）
    ApiResponse          ← 统一响应包 {code, message, data}，Java extractFromApiResponse 依赖此结构

金额统一 Decimal 并以字符串序列化，避免浮点误差。
"""

from decimal import Decimal
from enum import Enum
from typing import Generic, List, Optional, TypeVar

from pydantic import BaseModel, Field

T = TypeVar("T")


class RiskLevel(str, Enum):
    # 枚举值直接是中文，落库与前端展示共用；Java 侧拿不到匹配值时回退为 "UNKNOWN"
    LOW = "低风险"
    MEDIUM = "中风险"
    HIGH = "高风险"


class RiskItem(BaseModel):
    """单条结构化风险项，由大模型或数值降级逻辑产出，前端直接渲染。"""

    type: str = Field(
        ...,
        description="风险类型，如：金额超限、付款条款缺失、发票信息不一致",
        json_schema_extra={"example": "金额超限"}
    )
    severity: str = Field(
        ...,
        description="风险等级：低风险/中风险/高风险",
        json_schema_extra={"example": "高风险"}
    )
    # page 是前端 PDF 预览的定位锚点：有值才能跳页高亮，为 null 时只能纯文本展示
    page: Optional[int] = Field(
        default=None,
        description="合同原文页码，无法确定时为 null",
        json_schema_extra={"example": 4}
    )
    evidence: Optional[str] = Field(
        default=None,
        description="合同原文证据或比对依据",
        json_schema_extra={"example": "第4页第3条约定单次付款上限为50000元"}
    )
    suggestion: Optional[str] = Field(
        default=None,
        description="处理建议",
        json_schema_extra={"example": "暂停付款并提交法务复核付款条款"}
    )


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
    # 取值优先级：业务系统结构化字段 > 大模型从条款中提取的值；两者都没有时为 null
    contract_limit: Optional[Decimal] = Field(
        default=None,
        description="合同单次付款上限（优先取业务系统结构化字段，缺省时为大模型从条款中提取的值）",
        json_schema_extra={"example": "50000.00"}
    )
    # Java 侧靠这个字段判断 degraded：只要不是 LLM，就视为降级结论
    analysis_mode: str = Field(
        default="LLM",
        description="分析模式：LLM-大模型语义核验；NUMERIC_FALLBACK-数值比对降级；NO_CONTRACT_URL-无合同文件；SERVICE_UNAVAILABLE-服务不可用",
        json_schema_extra={"example": "LLM"}
    )
    risks: List[RiskItem] = Field(
        default_factory=list,
        description="结构化风险项列表，可包含多条；无风险时为空数组",
    )
    supplier_credit_score: Optional[Decimal] = Field(
        default=None,
        description="供应商信用分（0-100），参与风险等级判定",
        json_schema_extra={"example": "82.00"}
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
        description="MinIO合同文件URL（可下载的预签名地址）",
        json_schema_extra={"example": "http://localhost:9000/contracts/xxx.pdf"}
    )
    contract_name: Optional[str] = Field(
        default=None,
        description="合同名称",
        json_schema_extra={"example": "2024年度采购框架合同"}
    )
    # 优先于大模型从 PDF 抽到的值：金额的可信来源是业务库，不是模型
    contract_limit: Optional[Decimal] = Field(
        default=None,
        description="合同单次付款上限（来自业务系统结构化字段，优先于大模型提取值）",
        json_schema_extra={"example": "50000.00"}
    )
    contract_amount: Optional[Decimal] = Field(
        default=None,
        description="合同总金额",
        json_schema_extra={"example": "500000.00"}
    )
    # md5 同时用于两处：向量索引幂等（rag_service）与结论缓存键（risk_analysis_service）
    contract_md5: Optional[str] = Field(
        default=None,
        description="合同文件MD5，用于索引幂等与结论缓存",
        json_schema_extra={"example": "d41d8cd98f00b204e9800998ecf8427e"}
    )
    supplier_credit_score: Optional[Decimal] = Field(
        default=None,
        description="供应商信用分（0-100），来自业务系统",
        json_schema_extra={"example": "82.00"}
    )
    supplier_name: Optional[str] = Field(
        default=None,
        description="供应商名称",
        json_schema_extra={"example": "华东电子科技有限公司"}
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
