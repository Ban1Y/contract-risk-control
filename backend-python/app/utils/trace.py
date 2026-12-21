"""请求级 traceId 上下文与日志注入，用于串联 Java 与 Python 两端日志。"""

import logging
from contextvars import ContextVar

_trace_id_var: ContextVar[str] = ContextVar("trace_id", default="-")


def set_trace_id(value: str):
    return _trace_id_var.set(value or "-")


def reset_trace_id(token) -> None:
    _trace_id_var.reset(token)


def get_trace_id() -> str:
    return _trace_id_var.get()


class TraceIdFilter(logging.Filter):
    """把当前请求的 traceId 注入到每条日志记录。"""

    def filter(self, record: logging.LogRecord) -> bool:
        record.trace_id = get_trace_id()
        return True


def setup_trace_logging() -> None:
    """统一日志格式，追加 traceId 字段。"""
    formatter = logging.Formatter(
        "%(asctime)s | %(levelname)-5s | %(trace_id)s | %(name)s | %(message)s",
        datefmt="%Y-%m-%d %H:%M:%S",
    )
    root = logging.getLogger()
    for handler in root.handlers:
        handler.setFormatter(formatter)
        if not any(isinstance(f, TraceIdFilter) for f in handler.filters):
            handler.addFilter(TraceIdFilter())
