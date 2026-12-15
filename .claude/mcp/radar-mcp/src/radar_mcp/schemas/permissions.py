"""Pydantic v2 schemas for the auth + permissions tools.

These wrap the Radar ``MembershipController`` responses (LoggedInUserPermissions,
Groups, etc.) plus a couple of MCP-only synthetic outputs (whoami, health,
check_permission).

Radar uses PascalCase keys in some places and camelCase in others (the
LoggedInUserPermissions DTO is camelCase: ``isRoot``, ``global``,
``productGroups``; per-group records are camelCase too). Field aliases below
keep the Pythonic snake_case names while preserving the wire shape.
"""

from __future__ import annotations

from datetime import datetime
from typing import Literal

from pydantic import BaseModel, ConfigDict, Field


class _Base(BaseModel):
    """Common config: populate by name OR alias, ignore unknown extras."""

    model_config = ConfigDict(populate_by_name=True, extra="ignore")


# --------------------------------------------------------------------------- #
# /Membership/LoggedInUserPermissions response.
# --------------------------------------------------------------------------- #
class ProductPermissions(_Base):
    """One ProductGroup the calling user belongs to, plus the products it covers."""

    name: str = Field(..., description="ProductGroup name, e.g. 'PRODUCT ADMIN'.")
    permissions: list[str] = Field(
        default_factory=list,
        description="Permission strings (lower-case 'controller/action').",
    )
    product_ids: list[int] = Field(
        default_factory=list,
        alias="productIds",
        description="Product IDs to which this group membership applies.",
    )


class UserPermissions(_Base):
    """Full /Membership/LoggedInUserPermissions response."""

    is_root: bool = Field(
        ...,
        alias="isRoot",
        description="True if the user is in the ROOT group (full bypass).",
    )
    # The Radar field is literally named ``global`` (a Python reserved word).
    # We alias around it.
    global_permissions: list[str] = Field(
        default_factory=list,
        alias="global",
        description="Permission strings granted by global (non-product) Groups.",
    )
    product_groups: list[ProductPermissions] = Field(
        default_factory=list,
        alias="productGroups",
        description="Per-ProductGroup permission sets, with bound product IDs.",
    )


# --------------------------------------------------------------------------- #
# radar_whoami output.
# --------------------------------------------------------------------------- #
class WhoAmI(_Base):
    """Identity + token-expiry summary for the calling identity."""

    is_root: bool = Field(..., description="Whether the user is in ROOT.")
    user_label: str = Field(
        ...,
        description=(
            "Best-effort identity label. Today this is the configured Radar "
            "username (the service or LDAP user we authenticated as)."
        ),
    )
    env: Literal["qa", "prod"] = Field(..., description="Target Radar environment.")
    token_expires_at: datetime | None = Field(
        default=None,
        description="UTC expiry of the current JWT, or null if not yet logged in.",
    )
    global_permission_count: int = Field(
        ..., description="Number of global permission strings granted.",
    )
    product_group_count: int = Field(
        ..., description="Number of ProductGroups the user belongs to.",
    )


# --------------------------------------------------------------------------- #
# radar_health output.
# --------------------------------------------------------------------------- #
class HealthStatus(_Base):
    """Result of a cheap reachability + JWT-validity probe."""

    ok: bool = Field(..., description="True iff Radar replied 2xx to the probe call.")
    env: Literal["qa", "prod"] = Field(..., description="Target Radar environment.")
    base_url: str = Field(..., description="Resolved Radar base URL.")
    probe_path: str = Field(
        ..., description="The endpoint hit by the health check.",
    )
    detail: str = Field(
        ...,
        description="Short status note ('reachable', or an error summary).",
    )


# --------------------------------------------------------------------------- #
# /Membership/Groups response - the Groups portion.
# --------------------------------------------------------------------------- #
class GroupCount(_Base):
    """One global Group with summary counts (no user list)."""

    id: int = Field(..., description="Group ID.")
    name: str = Field(..., description="Group name (e.g. 'ROOT').")
    restricted: bool = Field(..., description="True if the group is restricted.")
    permissions: int = Field(
        default=0,
        description="Number of GroupPermissions on this group.",
    )
    users: int = Field(
        default=0,
        description="Number of GroupUsers on this group.",
    )


class ProductGroupCount(_Base):
    """One ProductGroup template with summary counts."""

    id: int = Field(..., description="ProductGroup ID.")
    name: str = Field(..., description="ProductGroup name (e.g. 'PRODUCT ADMIN').")
    restricted: bool = Field(..., description="True if restricted.")
    permissions: int = Field(default=0, description="Number of permissions.")
    users: int = Field(default=0, description="Number of product-group user bindings.")


class GroupsListing(_Base):
    """The /Membership/Groups response: counts for global + product groups."""

    user_groups: list[GroupCount] = Field(
        default_factory=list,
        alias="UserGroups",
        description="Global Groups with counts.",
    )
    product_groups: list[ProductGroupCount] = Field(
        default_factory=list,
        alias="ProductGroups",
        description="ProductGroup templates with counts.",
    )


# --------------------------------------------------------------------------- #
# radar_get_my_product_access output entry.
# --------------------------------------------------------------------------- #
class ProductAccess(_Base):
    """The calling user's effective access to one product."""

    product_id: int = Field(..., description="Product ID.")
    product_name: str | None = Field(
        default=None,
        description=(
            "Product name if resolvable; null otherwise. "
            "Resolution requires an extra Radar call and may be omitted by callers."
        ),
    )
    group_name: str = Field(
        ...,
        description="The ProductGroup name granting this access (e.g. 'PRODUCT ADMIN').",
    )
    permissions: list[str] = Field(
        default_factory=list,
        description="Permission strings granted via this group.",
    )


class MyProductAccess(_Base):
    """Wrapper around the per-product access list."""

    is_root: bool = Field(
        ...,
        description=(
            "True if the user is in ROOT. When true, the user implicitly has "
            "access to every product; the `entries` list will be empty unless "
            "the user is also explicitly bound via a ProductGroup."
        ),
    )
    entries: list[ProductAccess] = Field(
        default_factory=list,
        description="One row per (product, group) the user is explicitly bound to.",
    )


# --------------------------------------------------------------------------- #
# radar_check_permission input + output.
# --------------------------------------------------------------------------- #
class CheckPermissionInput(_Base):
    """Inputs for the dry-run permission check."""

    permission: str = Field(
        ...,
        description=(
            "Permission string in the Radar convention "
            "'<controllerNameLowered>controller/<actionLowered>', "
            "e.g. 'buildcontroller/buildrecord'."
        ),
    )
    product_id: int | None = Field(
        default=None,
        description=(
            "If set, also check per-product authorization (i.e. user must be in "
            "a ProductGroup that holds this permission AND be bound to this "
            "product via ProductGroupUser)."
        ),
    )


class CheckPermissionResult(_Base):
    """Outcome of the dry-run permission check."""

    allowed: bool = Field(..., description="Would the call be authorized?")
    reason: str = Field(
        ...,
        description="Human-readable explanation of why allowed or denied.",
    )
    via_path: Literal[
        "ROOT", "global", "product", "none",
    ] = Field(
        ...,
        description=(
            "How the allow decision was reached. 'ROOT' = bypass; "
            "'global' = held by a global Group; 'product' = held by a "
            "ProductGroup AND bound to the requested product; 'none' = denied."
        ),
    )
    via_group: str | None = Field(
        default=None,
        description="If allowed via a named group, that group's name.",
    )
