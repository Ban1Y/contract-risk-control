import logging
import time

from fastapi import FastAPI, Request
from fastapi.middleware.cors import CORSMiddleware
from datetime import datetime

from app.config import settings
from app.routers import health, pdf_router, risk_router

logging.basicConfig(
    level=logging.INFO,
    format="%(asctime)s | %(levelname)-5s | %(name)s | %(message)s",
    datefmt="%Y-%m-%d %H:%M:%S",
)

app = FastAPI(
    title=settings.APP_NAME,
    version=settings.APP_VERSION,
    description="AI智能体中枢 - 合同风控分析服务",
    docs_url="/docs",
    redoc_url="/redoc"
)

app.add_middleware(
    CORSMiddleware,
    allow_origins=["*"],
    allow_credentials=True,
    allow_methods=["*"],
    allow_headers=["*"],
)

access_logger = logging.getLogger("access")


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


@app.get("/")
async def root():
    return {
        "service": settings.APP_NAME,
        "version": settings.APP_VERSION,
        "timestamp": datetime.now().isoformat()
    }
