"""Tests for RadarCache: TTL, dedup, invalidate, refresh_all."""

from __future__ import annotations

import asyncio
import time

import pytest

from radar_mcp.cache import RadarCache


@pytest.mark.asyncio
async def test_get_or_compute_caches_value() -> None:
    cache = RadarCache({"products": (16, 60)})
    calls = 0

    async def make() -> str:
        nonlocal calls
        calls += 1
        return "value"

    a = await cache.get_or_compute("products", "k", make)
    b = await cache.get_or_compute("products", "k", make)
    assert a == "value"
    assert b == "value"
    assert calls == 1


@pytest.mark.asyncio
async def test_get_or_compute_dedupes_concurrent_callers() -> None:
    cache = RadarCache({"products": (16, 60)})
    calls = 0

    async def slow() -> int:
        nonlocal calls
        calls += 1
        await asyncio.sleep(0.05)
        return 42

    results = await asyncio.gather(
        *[cache.get_or_compute("products", "k", slow) for _ in range(10)],
    )
    assert results == [42] * 10
    assert calls == 1


@pytest.mark.asyncio
async def test_ttl_expires() -> None:
    cache = RadarCache({"products": (16, 1)})
    calls = 0

    async def make() -> int:
        nonlocal calls
        calls += 1
        return calls

    first = await cache.get_or_compute("products", "k", make)
    assert first == 1
    time.sleep(1.1)
    second = await cache.get_or_compute("products", "k", make)
    assert second == 2


@pytest.mark.asyncio
async def test_invalidate_single_key() -> None:
    cache = RadarCache({"products": (16, 60)})
    await cache.get_or_compute("products", "a", _const(1))
    await cache.get_or_compute("products", "b", _const(2))
    cache.invalidate("products", "a")
    assert await cache.get_or_compute("products", "a", _const(99)) == 99
    assert await cache.get_or_compute("products", "b", _const(99)) == 2


@pytest.mark.asyncio
async def test_invalidate_all_in_cache() -> None:
    cache = RadarCache({"products": (16, 60)})
    await cache.get_or_compute("products", "x", _const(1))
    cache.invalidate("products")
    assert await cache.get_or_compute("products", "x", _const(99)) == 99


@pytest.mark.asyncio
async def test_refresh_all_wipes_every_cache() -> None:
    cache = RadarCache({"products": (16, 60), "servers": (16, 60)})
    await cache.get_or_compute("products", "p", _const(1))
    await cache.get_or_compute("servers", "s", _const(2))
    cache.refresh_all()
    stats = cache.stats()
    assert stats["products"]["currsize"] == 0
    assert stats["servers"]["currsize"] == 0


def test_unknown_cache_raises() -> None:
    cache = RadarCache({"products": (16, 60)})
    with pytest.raises(KeyError):
        cache.invalidate("nope")


def _const(v: int):  # type: ignore[no-untyped-def]
    async def f() -> int:
        return v

    return f
