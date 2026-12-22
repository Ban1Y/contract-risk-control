import logging
import time
import uuid

from fastapi import FastAPI, Request
from fastapi.middleware.cors import CORSMiddleware
from datetime import datetime

from app.config import settings
from app.routers import health, ocr_router, pdf_router, risk_router
from app.utils.trace import reset_trace_id, set_trace_id, setup_trace_logging

logging.basicConfig(
    level=logging.INFO,
    format="%(asctime)s | %(levelname)-5s | %(trace_id)s | %(name)s | %(message)s",
    datefmt="%Y-%m-%d %H:%M:%S",
)
setup_trace_logging()

app = FastAPI(
    title=settings.APP_NAME,
    version=settings.APP_VERSION,
    description="AI智能体中枢 - 合同风控分析服务",
    docs_url="/docs",
    redoc_url="/redoc"
)

# CORS 白名单化：允许 "*" 时不再开启 credentials，避免浏览器拒绝该组合
_cors_origins = [origin.strip() for origin in settings.CORS_ALLOWED_ORIGINS.split(",") if origin.strip()]
_allow_all_origins = "*" in _cors_origins

app.add_middleware(
    CORSMiddleware,
    allow_origins=["*"] if _allow_all_origins else _cors_origins,
    allow_credentials=not _allow_all_origins,
    allow_methods=["GET", "POST", "PUT", "DELETE", "OPTIONS"],
    allow_headers=["*"],
)

access_logger = logging.getLogger("access")


@app.middleware("http")
async def trace_id_middleware(request: Request, call_next):
    trace_id = request.headers.get("X-Trace-Id") or uuid.uuid4().hex[:16]
    token = set_trace_id(trace_id)
    try:
        response = await call_next(request)
        response.headers["X-Trace-Id"] = trace_id
        return response
    finally:
        reset_trace_id(token)


@app.middleware("http")
async def log_request_middleware(request: Request, call_next):
    start = time.perf_counter()
    method = request.method
    url = str(request.url)

    access_logger.info(">>> %s %s", method, url)

    response = await call_next(request)

    elapsed = (time.perf_counter() - start) * 1000
    access_logger.info(
        "<<< %s %s | status=%d | elapsed=%.1fms",
        method, url, response.status_code, elapsed,
    )
    return response


app.include_router(health.router, tags=["Health"])
app.include_router(risk_router.router)
app.include_router(pdf_router.router)
app.include_router(ocr_router.router)


@app.get("/")
async def root():
    return {
        "service": settings.APP_NAME,
        "version": settings.APP_VERSION,
        "timestamp": datetime.now().isoformat()
    }
