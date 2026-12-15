"""Pydantic schemas for the Servers + Provisioning + Script-console domain.

Field aliases preserve Radar's PascalCase wire format while exposing
idiomatic snake_case names to Python callers. ``populate_by_name=True``
lets tests / composite tools construct models with either style.
"""

from __future__ import annotations

from datetime import datetime
from typing import Any

from pydantic import BaseModel, ConfigDict, Field


class ServerLogEntry(BaseModel):
    """One entry from a server's ServerLogging audit trail."""

    model_config = ConfigDict(populate_by_name=True, extra="allow")

    type: str | None = Field(default=None, alias="Type")
    operation: str | None = Field(default=None, alias="Operation")
    message: str | None = Field(default=None, alias="Message")
    created_on: datetime | None = Field(default=None, alias="CreatedOn")
    timestamp: datetime | None = Field(default=None, alias="Timestamp")


class ServerDto(BaseModel):
    """Mirror of Radar's ServerDto returned from /Product/Server[s].

    Wire format is PascalCase; fields are aliased so we can also build
    instances with snake_case in Python code.
    """

    model_config = ConfigDict(populate_by_name=True, extra="allow")

    id: int | None = Field(default=None, alias="Id")
    server_id: int | None = Field(default=None, alias="ServerId")
    product_id: int | None = Field(default=None, alias="ProductId")
    product_short_name: str | None = Field(default=None, alias="ProductShortName")
    product_long_name: str | None = Field(default=None, alias="ProductLongName")
    template_name: str | None = Field(default=None, alias="TemplateName")
    template_version: str | None = Field(default=None, alias="TemplateVersion")
    vm_size: str | None = Field(default=None, alias="VMSize")
    ip: str | None = Field(default=None, alias="IP")
    vm_name: str | None = Field(default=None, alias="VMName")
    status: str | None = Field(default=None, alias="Status")
    url: str | None = Field(default=None, alias="Url")
    active: bool | None = Field(default=None, alias="Active")
    created_on: datetime | None = Field(default=None, alias="CreatedOn")
    logs: list[ServerLogEntry] | None = Field(default=None, alias="Logs")


# ---------------------------------------------------------------- #
# radar_list_servers
# ---------------------------------------------------------------- #
class ListServersInput(BaseModel):
    """Input for ``radar_list_servers`` - currently no parameters."""

    model_config = ConfigDict(populate_by_name=True)


class ListServersOutput(BaseModel):
    """Output for ``radar_list_servers``."""

    model_config = ConfigDict(populate_by_name=True)

    servers: list[ServerDto] = Field(default_factory=list)
    count: int = 0


# ---------------------------------------------------------------- #
# radar_get_server_for_product
# ---------------------------------------------------------------- #
class GetServerForProductInput(BaseModel):
    """Input for ``radar_get_server_for_product``."""

    model_config = ConfigDict(populate_by_name=True)

    product_id: int = Field(..., description="Radar Product.Id (integer).")


# Output is just ServerDto.


# ---------------------------------------------------------------- #
# radar_get_server_status
# ---------------------------------------------------------------- #
class GetServerStatusInput(BaseModel):
    """Input for ``radar_get_server_status``."""

    model_config = ConfigDict(populate_by_name=True)

    product_id: int = Field(..., description="Radar Product.Id (integer).")


class GetServerStatusOutput(BaseModel):
    """Output for ``radar_get_server_status``."""

    model_config = ConfigDict(populate_by_name=True)

    product_id: int
    status: str = Field(
        ...,
        description=(
            "Server lifecycle status string. Values observed in radar-client "
            "UI artifacts: 'Configuring', 'Ready', 'Error'. The backend "
            "ServerStatus enum may also emit 'Standby', 'Restarting', "
            "'Terminating' (not observed client-side - confirm against the "
            "radar-backend C# enum before triggering on them). Empty string "
            "if the server has not yet been assigned a status."
        ),
    )
    server_id: int | None = None
    active: bool | None = None


# ---------------------------------------------------------------- #
# radar_run_script_on_server  (WRITE, PROD-BANNED)
# ---------------------------------------------------------------- #
class RunScriptOnServerInput(BaseModel):
    """Input for ``radar_run_script_on_server``."""

    model_config = ConfigDict(populate_by_name=True)

    product_id: int = Field(..., description="Radar Product.Id of the target.")
    script_name: str = Field(
        ...,
        description=(
            "Name of a script in the JenkinsScripts table. Use Radar's "
            "/Server/GetScripts to discover available names + parameters."
        ),
    )
    parameters: dict[str, str] = Field(
        default_factory=dict,
        description=(
            "All <%placeholder%> values required by the named script. "
            "Missing keys cause Radar to raise BadRequestException."
        ),
    )


class RunScriptOnServerOutput(BaseModel):
    """Output for ``radar_run_script_on_server``.

    Radar deserializes Jenkins's /scriptText response into JenkinsResponse;
    we expose the raw dict alongside a parsed error string for convenience.
    """

    model_config = ConfigDict(populate_by_name=True, extra="allow")

    product_id: int | None = Field(default=None, alias="productId")
    error: str | None = Field(default=None, alias="error")
    result: str | None = Field(
        default=None,
        alias="result",
        description=(
            "Success/output string from Jenkins's /scriptText when the script "
            "ran without error. None when the per-product call failed (see "
            "'error')."
        ),
    )
    raw: dict[str, Any] = Field(default_factory=dict)


# ---------------------------------------------------------------- #
# radar_bulk_run_script  (WRITE, PROD-BANNED)
# ---------------------------------------------------------------- #
class BulkRunScriptInput(BaseModel):
    """Input for ``radar_bulk_run_script``."""

    model_config = ConfigDict(populate_by_name=True)

    product_ids: list[int] = Field(
        ...,
        min_length=1,
        max_length=16,
        description=(
            "1 to 16 Radar Product.Ids. Radar enforces "
            "MaxDegreeOfParallelism=16 on the server side; we mirror that "
            "cap here to make accidental over-fan-out impossible."
        ),
    )
    script_name: str = Field(..., description="Stored Jenkins script name.")
    parameters: dict[str, str] = Field(
        default_factory=dict,
        description="All <%placeholder%> values required by the named script.",
    )


class BulkRunScriptOutput(BaseModel):
    """Output for ``radar_bulk_run_script``."""

    model_config = ConfigDict(populate_by_name=True)

    results: list[RunScriptOnServerOutput] = Field(default_factory=list)
    count: int = 0
