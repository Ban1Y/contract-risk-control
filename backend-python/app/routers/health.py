from fastapi import APIRouter
from datetime import datetime
from typing import Dict, Any

router = APIRouter()


@router.get("/health")
async def health_check() -> Dict[str, Any]:
    return {
        "status": "ok",
        "service": "python-ai-service",
        "timestamp": datetime.now().isoformat()
    }


@router.get("/config")
async def get_config() -> Dict[str, Any]:
    from app.config import settings
    return {
        "app_name": settings.APP_NAME,
        "version": settings.APP_VERSION,
        "debug": settings.DEBUG,
        "model": settings.OPENAI_MODEL
    }
