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

    JAVA_SERVICE_URL: str = "http://localhost:8080"

    DEFAULT_CONTRACT_LIMIT: Decimal = Decimal("50000.00")

    class Config:
        env_file = ".env"
        env_file_encoding = "utf-8"


settings = Settings()
