"""Pydantic schemas for the Catalog domain.

Covers the read-only catalog surface used by Wave B / Wave C composite tools:

* ``Product`` and ``ProductListItem`` - the top of the 4-level hierarchy.
* ``ComponentConfig`` - build-target catalog row under a product.
* ``GithubInstance`` - per-GHE-server config rows.

Every model populates from Radar's PascalCase JSON via field aliases while
also accepting snake_case Python construction (handy for tests).

Field naming note: the Radar backend serializes DTOs with
``PropertyNamingPolicy = null``, so JSON keys mirror C# property names
verbatim. For the Product entity the columns are prefixed with the entity
name (``ProductID``, ``ProductShortName``, ``ProductLongName``) while the
nested ``ComponentConfigs`` rows use bare ``Id``/``ShortName``/``LongName``.
These aliases are copied from radar-client's TypeScript types
(``src/redux/slices/launchpad/types.ts``) and msw mocks
(``src/test/mocks/products.ts``), which are the source of truth.
"""

from __future__ import annotations

from pydantic import BaseModel, ConfigDict, Field


class _RadarModel(BaseModel):
    """Base model: PascalCase aliases populate from JSON; snake_case in Python."""

    model_config = ConfigDict(populate_by_name=True, extra="ignore")


# --------------------------------------------------------------------------- #
# ComponentConfig
# --------------------------------------------------------------------------- #


class ComponentConfig(_RadarModel):
    """One row from ``Product.ComponentConfigs`` (nested under a product).

    Source of truth: ``radar-client`` ``Component`` type in
    ``src/redux/slices/launchpad/types.ts`` (16-23). Fields use bare
    ``Id``/``ShortName``/``LongName`` (not the ``Product*`` prefix).
    """

    id: int = Field(alias="Id")
    short_name: str = Field(alias="ShortName")
    long_name: str | None = Field(default=None, alias="LongName")
    active: bool | None = Field(default=None, alias="Active")
    whitelisting_promotion_state: int | None = Field(
        default=None,
        alias="WhitelistingPromotionState",
    )
    whitelisting_exclusions: list[str] = Field(
        default_factory=list,
        alias="WhitelistingExclusions",
    )


class ComponentConfigList(_RadarModel):
    """Envelope returned by ``radar_list_components``."""

    product_id: int
    components: list[ComponentConfig]


# --------------------------------------------------------------------------- #
# Product
# --------------------------------------------------------------------------- #


class ProductListItem(_RadarModel):
    """One row from ``GET /api/product/getAllProducts``.

    Field aliases match the Radar ``Product`` DTO exactly (see radar-client
    ``Product`` type, ``src/redux/slices/launchpad/types.ts`` lines 25-36, and
    ``src/test/mocks/products.ts``). Per-Product columns are prefixed with the
    entity name (``ProductID``/``ProductShortName``/``ProductLongName``).
    ``ComponentConfigs`` is returned nested inside this payload - we expose it
    so callers can read components without a second round trip.
    """

    id: int = Field(alias="ProductID")
    short_name: str = Field(alias="ProductShortName")
    full_name: str | None = Field(default=None, alias="ProductLongName")
    active: bool | None = Field(default=None, alias="Active")
    can_keep_node_on_failure: bool | None = Field(
        default=None,
        alias="CanKeepNodeOnFailure",
    )
    max_vm_size: str | None = Field(default=None, alias="MaxVMSize")
    guid: str | None = Field(default=None, alias="GUID")
    server_status: str | None = Field(default=None, alias="ServerStatus")
    component_configs: list[ComponentConfig] = Field(
        default_factory=list,
        alias="ComponentConfigs",
    )


class ProductList(_RadarModel):
    """Envelope returned by ``radar_list_products``."""

    products: list[ProductListItem]


# --------------------------------------------------------------------------- #
# GithubInstance
# --------------------------------------------------------------------------- #


class GithubInstance(_RadarModel):
    """One row from ``GET /api/GithubInstance/getAll``.

    Required fields (``Id``, ``Name``, ``Domain``, ``SshCredentialId``,
    ``TokenCredentialId``) match the radar-client ``GithubInstance`` type
    (``src/redux/slices/jobs/types.ts``) and the mock at
    ``src/test/mocks/launchpad.ts``. ``CloneUrl``/``UseProxy``/``Active`` are
    declared optional - the client never observes them but the backend may
    still return them; pydantic accepts either way thanks to ``extra='ignore'``
    and the optional defaults.
    """

    id: int = Field(alias="Id")
    name: str = Field(alias="Name")
    domain: str = Field(alias="Domain")
    clone_url: str | None = Field(default=None, alias="CloneUrl")
    ssh_credential_id: str | None = Field(default=None, alias="SshCredentialId")
    token_credential_id: str | None = Field(default=None, alias="TokenCredentialId")
    use_proxy: bool | None = Field(default=None, alias="UseProxy")
    active: bool | None = Field(default=None, alias="Active")


class GithubInstanceList(_RadarModel):
    """Envelope returned by ``radar_list_github_instances``."""

    instances: list[GithubInstance]


# --------------------------------------------------------------------------- #
# Tool inputs
# --------------------------------------------------------------------------- #


class GetProductInput(BaseModel):
    """Input for ``radar_get_product``.

    Exactly one of ``id`` or ``short_name`` must be supplied. Validation is
    enforced by the tool implementation (clearer error than a pydantic
    discriminated union, since the user-facing names matter for MCP).
    """

    id: int | None = Field(default=None, description="Numeric product id.")
    short_name: str | None = Field(
        default=None,
        description="Product short name (case-insensitive lookup).",
    )


class ListComponentsInput(BaseModel):
    """Input for ``radar_list_components``."""

    product_id: int = Field(..., description="Numeric product id.")


class SearchProductsInput(BaseModel):
    """Input for ``radar_search_products``."""

    query: str = Field(
        ...,
        min_length=1,
        description="Substring to match against short_name and full_name (case-insensitive).",
    )
    limit: int = Field(
        default=25,
        ge=1,
        le=200,
        description="Cap on returned hits. Default 25.",
    )


class SearchProductsResult(_RadarModel):
    """Envelope returned by ``radar_search_products``."""

    query: str
    hits: list[ProductListItem]
