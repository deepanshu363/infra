"""Tests for the catalog (Products / Components / GithubInstances) tools.

Payloads mirror radar-client's msw mocks (``src/test/mocks/products.ts``,
``src/test/mocks/launchpad.ts``) which are the source of truth for Radar JSON
shapes. PerProduct fields are prefixed (``ProductID``/``ProductShortName``/
``ProductLongName``); nested ``ComponentConfigs`` rows use bare
``Id``/``ShortName``/``LongName``.
"""

from __future__ import annotations

import httpx
import pytest
import respx

from radar_mcp.audit import AuditLogger
from radar_mcp.auth import AuthManager
from radar_mcp.cache import RadarCache
from radar_mcp.client import RadarClient
from radar_mcp.config import RadarConfig
from radar_mcp.errors import RadarNotFoundError, RadarValidationError
from radar_mcp.schemas.buildsystem import (
    GetProductInput,
    ListComponentsInput,
    SearchProductsInput,
)
from radar_mcp.tools.buildsystem_tools import (
    radar_get_product,
    radar_list_components,
    radar_list_github_instances,
    radar_list_products,
    radar_search_products,
)

QA = "https://radar-qa.orbit.corp.entsec.com:8080/v1"


# Product 1 carries a nested ComponentConfigs list (mirrors mock_products[0]
# in radar-client). Products 2/3 have empty ComponentConfigs to keep payload
# small while still letting list_components verify the nested-lookup path.
_PRODUCTS_PAYLOAD = [
    {
        "ProductID": 1,
        "ProductShortName": "proteto",
        "ProductLongName": "ProTeTo Suite",
        "Active": True,
        "CanKeepNodeOnFailure": False,
        "MaxVMSize": "small",
        "GUID": "GUID1",
        "ServerStatus": "ready",
        "ComponentConfigs": [
            {
                "Id": 11,
                "ShortName": "radar-be",
                "LongName": "Radar Backend Service",
                "Active": True,
                "WhitelistingPromotionState": 3,
                "WhitelistingExclusions": [],
            },
            {
                "Id": 12,
                "ShortName": "radar-fe",
                "LongName": "Radar Client",
                "Active": True,
                "WhitelistingPromotionState": None,
                "WhitelistingExclusions": ["legacy"],
            },
        ],
        "Components": [],
    },
    {
        "ProductID": 2,
        "ProductShortName": "radar",
        "ProductLongName": "Radar Backend",
        "Active": True,
        "CanKeepNodeOnFailure": True,
        "MaxVMSize": "medium",
        "GUID": "GUID2",
        "ServerStatus": "ready",
        "ComponentConfigs": [],
        "Components": [],
    },
    {
        "ProductID": 3,
        "ProductShortName": "ecm",
        "ProductLongName": "Endpoint Common Modules",
        "Active": False,
        "CanKeepNodeOnFailure": False,
        "MaxVMSize": "small",
        "GUID": "GUID3",
        "ServerStatus": "ready",
        "ComponentConfigs": [],
        "Components": [],
    },
]


_GITHUB_INSTANCES_PAYLOAD = [
    {
        "Id": 1,
        "Name": "ghe",
        "Domain": "github.trellix.com",
        "CloneUrl": "git@{0}:{1}/{2}.git",
        "SshCredentialId": "ssh-cred",
        "TokenCredentialId": "tok-cred",
        "UseProxy": False,
        "Active": True,
    }
]


def _client(http: httpx.AsyncClient, audit_path) -> RadarClient:
    cfg = RadarConfig(
        base_url=QA,
        user="svc",
        password="pw",  # type: ignore[arg-type]
        audit_log_path=audit_path,
    )
    auth = AuthManager(cfg, http)
    return RadarClient(cfg, auth, RadarCache(), AuditLogger(cfg), http_client=http)


def _mock_auth(router: respx.MockRouter) -> None:
    router.post(f"{QA}/api/Membership/AuthenticateService").mock(
        return_value=httpx.Response(200, json={"Token": "JWT", "Expiry": "2099"}),
    )


# --------------------------------------------------------------------------- #
# radar_list_products
# --------------------------------------------------------------------------- #


@pytest.mark.asyncio
async def test_list_products_happy_path(tmp_audit) -> None:
    with respx.mock() as router:
        _mock_auth(router)
        route = router.get(f"{QA}/api/Product/GetAllProducts").mock(
            return_value=httpx.Response(200, json=_PRODUCTS_PAYLOAD),
        )
        async with httpx.AsyncClient() as http:
            client = _client(http, tmp_audit)
            result = await radar_list_products(client)
            assert len(result.products) == 3
            assert result.products[0].id == 1
            assert result.products[0].short_name == "proteto"
            assert result.products[0].full_name == "ProTeTo Suite"
            assert result.products[0].max_vm_size == "small"
            assert result.products[0].guid == "GUID1"
            # Nested components surface on the product directly.
            assert len(result.products[0].component_configs) == 2
            assert result.products[0].component_configs[0].short_name == "radar-be"
            # Second call: served from cache, no second HTTP hit.
            again = await radar_list_products(client)
            assert len(again.products) == 3
        assert route.call_count == 1


# --------------------------------------------------------------------------- #
# radar_get_product
# --------------------------------------------------------------------------- #


@pytest.mark.asyncio
async def test_get_product_by_id(tmp_audit) -> None:
    with respx.mock() as router:
        _mock_auth(router)
        router.get(f"{QA}/api/Product/GetAllProducts").mock(
            return_value=httpx.Response(200, json=_PRODUCTS_PAYLOAD),
        )
        async with httpx.AsyncClient() as http:
            client = _client(http, tmp_audit)
            result = await radar_get_product(client, GetProductInput(id=2))
            assert result.id == 2
            assert result.short_name == "radar"


@pytest.mark.asyncio
async def test_get_product_by_short_name_case_insensitive(tmp_audit) -> None:
    with respx.mock() as router:
        _mock_auth(router)
        router.get(f"{QA}/api/Product/GetAllProducts").mock(
            return_value=httpx.Response(200, json=_PRODUCTS_PAYLOAD),
        )
        async with httpx.AsyncClient() as http:
            client = _client(http, tmp_audit)
            result = await radar_get_product(
                client, GetProductInput(short_name="ProTeTo"),
            )
            assert result.id == 1


@pytest.mark.asyncio
async def test_get_product_by_short_name_falls_back_to_dedicated_endpoint(
    tmp_audit,
) -> None:
    """When the cache has no match, short-name lookup hits the dedicated
    ``Product/GetProductByShortName`` endpoint (mirrors radar-client's
    ``fetchProductEpic``).
    """

    single_product = {
        "ProductID": 42,
        "ProductShortName": "newcomer",
        "ProductLongName": "Newcomer Suite",
        "Active": True,
        "CanKeepNodeOnFailure": False,
        "MaxVMSize": "small",
        "GUID": "GUID42",
        "ServerStatus": "ready",
        "ComponentConfigs": [],
        "Components": [],
    }
    with respx.mock() as router:
        _mock_auth(router)
        router.get(f"{QA}/api/Product/GetAllProducts").mock(
            return_value=httpx.Response(200, json=_PRODUCTS_PAYLOAD),
        )
        dedicated = router.get(
            f"{QA}/api/Product/GetProductByShortName",
        ).mock(return_value=httpx.Response(200, json=single_product))
        async with httpx.AsyncClient() as http:
            client = _client(http, tmp_audit)
            result = await radar_get_product(
                client, GetProductInput(short_name="newcomer"),
            )
            assert result.id == 42
            assert result.full_name == "Newcomer Suite"
        assert dedicated.call_count == 1


@pytest.mark.asyncio
async def test_get_product_validation_requires_one_arg(tmp_audit) -> None:
    with respx.mock() as router:
        _mock_auth(router)
        router.get(f"{QA}/api/Product/GetAllProducts").mock(
            return_value=httpx.Response(200, json=_PRODUCTS_PAYLOAD),
        )
        async with httpx.AsyncClient() as http:
            client = _client(http, tmp_audit)
            with pytest.raises(RadarValidationError):
                await radar_get_product(client, GetProductInput())
            with pytest.raises(RadarValidationError):
                await radar_get_product(
                    client, GetProductInput(id=1, short_name="proteto"),
                )


@pytest.mark.asyncio
async def test_get_product_not_found(tmp_audit) -> None:
    with respx.mock() as router:
        _mock_auth(router)
        router.get(f"{QA}/api/Product/GetAllProducts").mock(
            return_value=httpx.Response(200, json=_PRODUCTS_PAYLOAD),
        )
        router.get(f"{QA}/api/Product/GetProductByShortName").mock(
            return_value=httpx.Response(404, json={"Error": "no such product"}),
        )
        async with httpx.AsyncClient() as http:
            client = _client(http, tmp_audit)
            with pytest.raises(RadarNotFoundError):
                await radar_get_product(client, GetProductInput(id=9999))
            with pytest.raises(RadarNotFoundError):
                await radar_get_product(
                    client, GetProductInput(short_name="nonexistent"),
                )


# --------------------------------------------------------------------------- #
# radar_list_components
# --------------------------------------------------------------------------- #


@pytest.mark.asyncio
async def test_list_components_happy_path(tmp_audit) -> None:
    """Components come from the nested ``Product.ComponentConfigs`` array."""

    with respx.mock() as router:
        _mock_auth(router)
        router.get(f"{QA}/api/Product/GetAllProducts").mock(
            return_value=httpx.Response(200, json=_PRODUCTS_PAYLOAD),
        )
        async with httpx.AsyncClient() as http:
            client = _client(http, tmp_audit)
            result = await radar_list_components(
                client, ListComponentsInput(product_id=1),
            )
            assert result.product_id == 1
            assert len(result.components) == 2
            assert result.components[0].short_name == "radar-be"
            assert result.components[0].whitelisting_promotion_state == 3
            assert result.components[1].whitelisting_exclusions == ["legacy"]


@pytest.mark.asyncio
async def test_list_components_unknown_product_raises_not_found(tmp_audit) -> None:
    with respx.mock() as router:
        _mock_auth(router)
        router.get(f"{QA}/api/Product/GetAllProducts").mock(
            return_value=httpx.Response(200, json=_PRODUCTS_PAYLOAD),
        )
        async with httpx.AsyncClient() as http:
            client = _client(http, tmp_audit)
            with pytest.raises(RadarNotFoundError):
                await radar_list_components(
                    client, ListComponentsInput(product_id=9999),
                )


# --------------------------------------------------------------------------- #
# radar_list_github_instances
# --------------------------------------------------------------------------- #


@pytest.mark.asyncio
async def test_list_github_instances_cached(tmp_audit) -> None:
    with respx.mock() as router:
        _mock_auth(router)
        route = router.get(f"{QA}/api/GithubInstance/GetAll").mock(
            return_value=httpx.Response(200, json=_GITHUB_INSTANCES_PAYLOAD),
        )
        async with httpx.AsyncClient() as http:
            client = _client(http, tmp_audit)
            r1 = await radar_list_github_instances(client)
            r2 = await radar_list_github_instances(client)
            assert len(r1.instances) == 1
            assert r1.instances[0].domain == "github.trellix.com"
            assert len(r2.instances) == 1
        assert route.call_count == 1


# --------------------------------------------------------------------------- #
# radar_search_products
# --------------------------------------------------------------------------- #


@pytest.mark.asyncio
async def test_search_products_substring(tmp_audit) -> None:
    with respx.mock() as router:
        _mock_auth(router)
        route = router.get(f"{QA}/api/Product/GetAllProducts").mock(
            return_value=httpx.Response(200, json=_PRODUCTS_PAYLOAD),
        )
        async with httpx.AsyncClient() as http:
            client = _client(http, tmp_audit)
            # Match against full_name ("Radar Backend") AND short_name ("radar").
            result = await radar_search_products(
                client, SearchProductsInput(query="rad"),
            )
            assert {p.short_name for p in result.hits} == {"radar"}
            # Cache hot: second call must not re-hit Radar.
            again = await radar_search_products(
                client, SearchProductsInput(query="proteto"),
            )
            assert {p.short_name for p in again.hits} == {"proteto"}
        assert route.call_count == 1


@pytest.mark.asyncio
async def test_search_products_limit(tmp_audit) -> None:
    with respx.mock() as router:
        _mock_auth(router)
        router.get(f"{QA}/api/Product/GetAllProducts").mock(
            return_value=httpx.Response(200, json=_PRODUCTS_PAYLOAD),
        )
        async with httpx.AsyncClient() as http:
            client = _client(http, tmp_audit)
            # Empty substring is rejected by the input schema, so use a
            # 1-char needle that matches every row, with limit=2.
            result = await radar_search_products(
                client, SearchProductsInput(query="e", limit=2),
            )
            assert len(result.hits) == 2
