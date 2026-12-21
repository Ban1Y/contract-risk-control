from pydantic_settings import BaseSettings
from typing import Optional
from decimal import Decimal


class Settings(BaseSettings):
    APP_NAME: str = "Contract Risk Control AI Service"
    APP_VERSION: str = "1.0.0"
    DEBUG: bool = True

    HOST: str = "0.0.0.0"
    PORT: int = 8000

    OPENAI_API_KEY: Optional[str] = None
    OPENAI_API_BASE: Optional[str] = None
    OPENAI_MODEL: str = "deepseek-chat"

    CHROMA_PERSIST_DIR: str = "./chroma_db"
    EMBEDDING_MODEL: str = "text-embedding-3-small"
    # 嵌入模型可单独配置供应商；为空时回退到 OPENAI_* 配置
    EMBEDDING_API_KEY: Optional[str] = None
    EMBEDDING_API_BASE: Optional[str] = None

    JAVA_SERVICE_URL: str = "http://localhost:8080"

    # CORS 白名单，逗号分隔；仅本地开发默认放开前端端口
    CORS_ALLOWED_ORIGINS: str = "http://localhost:5173,http://127.0.0.1:5173,http://localhost"

    # 外部调用超时与重试
    PDF_DOWNLOAD_TIMEOUT: float = 30.0
    LLM_REQUEST_TIMEOUT: float = 60.0
    LLM_MAX_RETRIES: int = 2

    # 风控结论缓存（按 invoice_id + contract_id + 文件MD5）
    RESULT_CACHE_TTL_SECONDS: int = 1800
    RESULT_CACHE_MAX_SIZE: int = 500

    class Config:
        env_file = ".env"
        env_file_encoding = "utf-8"


settings = Settings()
