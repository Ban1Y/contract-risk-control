import threading
import time
from collections import OrderedDict
from typing import Any, Optional, Tuple


class TtlCache:
    """线程安全的 TTL + LRU 缓存，用于缓存风控分析结论，避免重复调用大模型。"""

    def __init__(self, ttl_seconds: int = 1800, max_size: int = 500):
        self._ttl = ttl_seconds
        self._max_size = max(1, max_size)
        self._store: "OrderedDict[Tuple, Tuple[float, Any]]" = OrderedDict()
        self._lock = threading.Lock()

    def get(self, key: Tuple) -> Optional[Any]:
        now = time.time()
        with self._lock:
            item = self._store.get(key)
            if item is None:
                return None
            expires_at, value = item
            if expires_at <= now:
                self._store.pop(key, None)
                return None
            self._store.move_to_end(key)
            return value

    def set(self, key: Tuple, value: Any) -> None:
        expires_at = time.time() + self._ttl
        with self._lock:
            self._store[key] = (expires_at, value)
            self._store.move_to_end(key)
            while len(self._store) > self._max_size:
                self._store.popitem(last=False)

    def clear(self) -> None:
        with self._lock:
            self._store.clear()

    def __len__(self) -> int:
        with self._lock:
            return len(self._store)
