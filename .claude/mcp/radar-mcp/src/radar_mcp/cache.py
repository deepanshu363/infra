"""Named TTL caches with per-key in-flight deduplication.

When two coroutines ask for the same key at the same time and the entry is
missing, only one round-trip happens; the other waits on the same lock and
returns the freshly cached value.
"""

from __future__ import annotations

from collections.abc import Awaitable, Callable, Hashable
from typing import Any

import asyncio

from cachetools import TTLCache

# (max_size, ttl_seconds) per named cache. Sizes are generous because every
# entry is JSON-ish and small; TTLs match the design doc.
_CACHE_DEFS: dict[str, tuple[int, int]] = {
    "products": (256, 300),
    "servers": (256, 300),
    "github_instances": (64, 300),
    "jobs_per_product": (1024, 30),
    "permissions": (64, 60),
}


class RadarCache:
    """Container for the named caches used across the MCP."""

    def __init__(self, defs: dict[str, tuple[int, int]] | None = None) -> None:
        """Build the cache container.

        Args:
            defs: optional override of ``{name: (max_size, ttl_seconds)}``.
                Tests can supply tiny TTLs.
        """
        d = defs or _CACHE_DEFS
        self._caches: dict[str, TTLCache[Hashable, Any]] = {
            name: TTLCache(maxsize=size, ttl=ttl) for name, (size, ttl) in d.items()
        }
        # One asyncio.Lock per (cache_name, key) for in-flight dedup.
        self._key_locks: dict[tuple[str, Hashable], asyncio.Lock] = {}
        # Guards mutation of _key_locks itself.
        self._meta_lock = asyncio.Lock()

    def _require(self, cache_name: str) -> TTLCache[Hashable, Any]:
        """Return the named cache or raise KeyError with a clear message."""
        if cache_name not in self._caches:
            msg = f"Unknown cache name: {cache_name!r}. Known: {sorted(self._caches)}"
            raise KeyError(msg)
        return self._caches[cache_name]

    async def _acquire_key_lock(self, cache_name: str, key: Hashable) -> asyncio.Lock:
        """Get-or-create an ``asyncio.Lock`` for the given (cache, key)."""
        composite = (cache_name, key)
        async with self._meta_lock:
            lock = self._key_locks.get(composite)
            if lock is None:
                lock = asyncio.Lock()
                self._key_locks[composite] = lock
        return lock

    async def get_or_compute(
        self,
        cache_name: str,
        key: Hashable,
        compute: Callable[[], Awaitable[Any]],
    ) -> Any:  # noqa: ANN401 - caller-defined return type
        """Return the cached value, computing it once if missing.

        Concurrent callers for the same key share the in-flight computation
        via a per-key lock.
        """
        cache = self._require(cache_name)
        if key in cache:
            return cache[key]

        lock = await self._acquire_key_lock(cache_name, key)
        async with lock:
            # Re-check under the lock - someone may have populated it.
            if key in cache:
                return cache[key]
            value = await compute()
            cache[key] = value
            return value

    def invalidate(self, cache_name: str, key: Hashable | None = None) -> None:
        """Drop a single key, or the entire named cache if ``key`` is None."""
        cache = self._require(cache_name)
        if key is None:
            cache.clear()
            return
        cache.pop(key, None)

    def refresh_all(self) -> None:
        """Wipe every cache. Used by the future ``radar_refresh_cache`` tool."""
        for c in self._caches.values():
            c.clear()

    def stats(self) -> dict[str, dict[str, int]]:
        """Report size/maxsize/ttl per cache (handy for diagnostics)."""
        return {
            name: {
                "currsize": len(c),
                "maxsize": c.maxsize,
                "ttl": int(c.ttl),
            }
            for name, c in self._caches.items()
        }
