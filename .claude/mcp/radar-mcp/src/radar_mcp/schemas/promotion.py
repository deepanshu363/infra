"""Pydantic schemas for the Promotion + Milestones domain.

Radar uses PascalCase JSON keys; the Python models below use snake_case
attributes with ``alias=`` set to the PascalCase wire form. ``populate_by_name``
allows both shapes when validating, and ``by_alias=True`` should be passed on
``model_dump`` when serialising to send back to Radar.
"""

from __future__ import annotations

from typing import Any

from pydantic import BaseModel, ConfigDict, Field


# ---------------------------------------------------------------------------- #
# Outputs - mirror Radar DTO shapes.
# ---------------------------------------------------------------------------- #


class MilestoneActionOut(BaseModel):
    """One recorded action outcome for a milestone transition.

    Returned as part of /Build/BuildMilestoneHistory rows. Each action is the
    result of a Notify / TriggerJob / TagGithub etc. step executed by the
    milestone's action chain.
    """

    model_config = ConfigDict(populate_by_name=True, extra="allow")

    id: int | None = Field(default=None, alias="Id")
    build_milestones_record_id: int | None = Field(
        default=None, alias="BuildMilestonesRecordId",
    )
    name: str | None = Field(default=None, alias="Name")
    type: str | None = Field(
        default=None,
        alias="Type",
        description="One of 'Info', 'Warning', 'Error'.",
    )
    message: str | None = Field(default=None, alias="Message")
    build: dict[str, Any] | None = Field(default=None, alias="Build")
    timestamp: str | None = Field(default=None, alias="Timestamp")


class ProgressionActionOut(BaseModel):
    """One configured action attached to a milestone in the progression catalog.

    Returned by /Build/BuildMilestoneProgressions as part of each milestone's
    ``Actions`` list. This is the CATALOG shape (action definitions), distinct
    from MilestoneActionOut (recorded action OUTCOMES on a history row).
    """

    model_config = ConfigDict(populate_by_name=True, extra="allow")

    id: int | None = Field(default=None, alias="Id")
    name: str | None = Field(default=None, alias="Name")
    description: str | None = Field(default=None, alias="Description")
    min_promotion_state: int | None = Field(
        default=None, alias="MinPromotionState",
    )


class BuildMilestoneOut(BaseModel):
    """A row from /Build/BuildMilestoneProgressions for one build.

    Field names match Radar's DTO (note the inconsistent casing in the wire
    payload: ``BuildMileStoneId`` vs ``BuildMilestoneName``). ``Actions`` is
    the catalog-shape ProgressionActionOut, not the history-shape
    MilestoneActionOut.
    """

    model_config = ConfigDict(populate_by_name=True, extra="allow")

    build_milestone_id: int = Field(alias="BuildMileStoneId")
    build_milestone_name: str = Field(alias="BuildMilestoneName")
    build_milestone_level: int | None = Field(
        default=None, alias="BuildMileStoneLevel",
    )
    promotion_state: int | None = Field(default=None, alias="PromotionState")
    actions: list[ProgressionActionOut] | None = Field(
        default=None, alias="Actions",
    )


class ListMilestonesOutput(BaseModel):
    """Wrapper output containing the milestone progression catalog."""

    model_config = ConfigDict(populate_by_name=True)

    build_record_id: int
    milestones: list[BuildMilestoneOut]


class BuildMilestoneRecordOut(BaseModel):
    """One audit-trail entry for a build's milestone transitions."""

    model_config = ConfigDict(populate_by_name=True, extra="allow")

    build_milestones_record_id: int | None = Field(
        default=None, alias="BuildMilestonesRecordId",
    )
    build_record_id: int | None = Field(default=None, alias="BuildRecordId")
    previous_build_milestone: str | None = Field(
        default=None, alias="PreviousBuildMilestone",
    )
    new_build_milestone: str | None = Field(
        default=None, alias="NewBuildMilestone",
    )
    username: str | None = Field(default=None, alias="Username")
    comment: str | None = Field(default=None, alias="Comment")
    timestamp: str | None = Field(default=None, alias="Timestamp")
    actions: list[MilestoneActionOut] = Field(
        default_factory=list, alias="Actions",
    )


class GetPromotionsOutput(BaseModel):
    """Wrapper output containing the milestone history for one build."""

    model_config = ConfigDict(populate_by_name=True)

    build_record_id: int
    history: list[BuildMilestoneRecordOut]


# ---------------------------------------------------------------------------- #
# Inputs.
# ---------------------------------------------------------------------------- #


class ListMilestonesInput(BaseModel):
    """Input for ``radar_list_milestones``.

    Radar has no global milestone catalog endpoint - the only client-validated
    list-milestones surface is /Build/BuildMilestoneProgressions which REQUIRES
    a BuildRecordId. The returned milestones are the catalog scoped to that
    build's product progression.
    """

    model_config = ConfigDict(populate_by_name=True)

    build_record_id: int = Field(
        ...,
        description=(
            "BuildRecordId whose milestone progression catalog should be "
            "returned. Required - Radar has no global catalog endpoint."
        ),
    )
    min_promotion_state: int | None = Field(
        default=None,
        description=(
            "Only return milestones whose PromotionState is greater than or "
            "equal to this value. Omit to return every milestone in the "
            "progression."
        ),
    )


class GetPromotionsInput(BaseModel):
    """Input for ``radar_get_promotions``."""

    model_config = ConfigDict(populate_by_name=True)

    build_record_id: int = Field(
        ...,
        description="BuildRecordId whose milestone history should be returned.",
    )


class AdvancePromotionInput(BaseModel):
    """Input for ``radar_advance_promotion``."""

    model_config = ConfigDict(populate_by_name=True)

    build_record_id: int = Field(
        ...,
        alias="BuildRecordId",
        description="BuildRecordId to advance.",
    )
    build_milestone: str = Field(
        ...,
        alias="BuildMilestone",
        description=(
            "Target milestone NAME (e.g. 'BUILD PASSED', 'RTQA'). Radar resolves "
            "name -> id; an unknown name raises RadarNotFoundError."
        ),
    )
    comment: str = Field(
        ...,
        alias="Comment",
        description="Free-text comment recorded on the BuildMilestonesRecord row.",
    )
    tag_github: bool = Field(
        default=False,
        alias="TagGithub",
        description=(
            "If True, the TagGithub action will tag the build's git refs (gated "
            "by Integrations.TagGithubStatus on the server)."
        ),
    )
    custom_tag: str | None = Field(
        default=None,
        alias="CustomTag",
        description=(
            "Override the auto-generated tag name used by TagGithub. Ignored if "
            "tag_github is False."
        ),
    )


class AdvancePromotionOutput(BaseModel):
    """Output for ``radar_advance_promotion``."""

    model_config = ConfigDict(populate_by_name=True)

    build_record_id: int
    history: list[BuildMilestoneRecordOut]


class PromoteWithNotifyInput(BaseModel):
    """Input for ``radar_promote_with_notify``.

    Composite that performs the advance, then upserts a Notification
    Subscription so that the in-server Notify action (which fires
    automatically as part of the promotion chain) delivers email to
    ``channel_email``.
    """

    model_config = ConfigDict(populate_by_name=True)

    build_record_id: int = Field(..., description="BuildRecordId to advance.")
    build_milestone: str = Field(
        ...,
        description="Target milestone NAME (resolved by Radar server).",
    )
    comment: str = Field(..., description="Comment recorded on the transition.")
    tag_github: bool = Field(
        default=False,
        description="Forwarded to the underlying advance call.",
    )
    custom_tag: str | None = Field(
        default=None,
        description="Forwarded to the underlying advance call.",
    )
    product_id: int = Field(
        ...,
        description=(
            "Product whose subscription should be ensured so Notify reaches "
            "channel_email."
        ),
    )
    notification_id: int = Field(
        ...,
        description=(
            "Notification.Id to subscribe (typically the 'Milestone Change' "
            "notification - call GET /api/Notification/Subscriptions to "
            "discover IDs)."
        ),
    )
    channel_email: str = Field(
        ...,
        description=(
            "Comma- or space-separated email list. Domains must be allowed by "
            "Smtp.ValidEmailDomains on the Radar server (typically "
            "'mcafee.com' or 'trellix.com')."
        ),
    )


class SubscriptionOut(BaseModel):
    """Result of the Subscription upsert that backs notify."""

    model_config = ConfigDict(populate_by_name=True, extra="allow")

    id: int | None = Field(default=None, alias="Id")
    name: str | None = Field(default=None, alias="Name")
    description: str | None = Field(default=None, alias="Description")
    email: str | None = Field(default=None, alias="Email")


class PromoteWithNotifyOutput(BaseModel):
    """Output for ``radar_promote_with_notify``.

    ``subscription`` may be None when the backend returns a non-dict body
    (e.g. an empty list per the client mock); the actual subscription state
    is still applied server-side even when this is None.
    """

    model_config = ConfigDict(populate_by_name=True)

    build_record_id: int
    history: list[BuildMilestoneRecordOut]
    subscription: SubscriptionOut | None = None
