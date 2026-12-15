"""Pydantic schemas for the Notifications + Events domain.

Covers three MCP tools:

* ``radar_get_recent_notifications`` - GET recent notifications for a productId.
* ``radar_send_notification`` - POST a notification (gchat|slack|email).
* ``radar_subscribe_to_event`` - long-poll for a build status change.

Note on Radar's notification surface: Radar's first-party API only exposes
subscription management (``/api/Notification/Subscription`` +
``/api/Notification/Subscriptions``); it does NOT expose a list-recent endpoint
nor a generic outbound send endpoint. We model the subscription catalog as
the "recent notifications" surface (it is the de facto list-notifications
endpoint per notifications.json), and we route ``send_notification`` through
the same subscription mechanism (email channel only - gchat/slack channels
have no Radar backend and will raise RadarValidationError).
"""

from __future__ import annotations

from typing import Any, Literal

from pydantic import BaseModel, ConfigDict, Field


class SubscriptionDto(BaseModel):
    """One row from ``GET /api/Notification/Subscriptions?productId=...``.

    Email is null for notifications the product has not subscribed to.
    """

    model_config = ConfigDict(populate_by_name=True, extra="ignore")

    id: int = Field(alias="Id")
    name: str = Field(alias="Name")
    description: str | None = Field(default=None, alias="Description")
    email: str | None = Field(default=None, alias="Email")


class GetRecentNotificationsInput(BaseModel):
    """Input for ``radar_get_recent_notifications``."""

    model_config = ConfigDict(populate_by_name=True)

    product_id: int = Field(..., description="Radar Product.ProductId.")
    limit: int = Field(default=20, ge=1, le=100, description="Max rows to return.")


class GetRecentNotificationsOutput(BaseModel):
    """Output for ``radar_get_recent_notifications``."""

    model_config = ConfigDict(populate_by_name=True)

    product_id: int
    notifications: list[SubscriptionDto]


class SendNotificationInput(BaseModel):
    """Input for ``radar_send_notification``.

    ``channel`` must be ``email`` - Radar has no Slack/Google-Chat/Teams
    integration in this repo, so ``slack``/``gchat`` will raise.

    ``notification_name`` must match a row in the Notification catalog
    (e.g. ``Milestone Change``, ``Trigger Job Failure``). Use
    ``radar_get_recent_notifications`` to discover valid names.
    """

    model_config = ConfigDict(populate_by_name=True)

    product_id: int = Field(..., description="Radar Product.ProductId.")
    notification_name: str = Field(
        ..., description="Notification catalog Name, e.g. 'Milestone Change'.",
    )
    email: str = Field(
        ...,
        description=(
            "Recipient(s). Comma- or space-separated; domain must be in "
            "Smtp.ValidEmailDomains (mcafee.com, trellix.com)."
        ),
    )
    channel: Literal["email", "slack", "gchat"] = Field(
        default="email",
        description="Delivery channel. Only 'email' is supported by Radar today.",
    )


class SendNotificationOutput(BaseModel):
    """Output for ``radar_send_notification``."""

    model_config = ConfigDict(populate_by_name=True)

    subscribed: bool
    product_id: int
    notification_id: int
    notification_name: str
    email: str | None


class BuildStatusChangeEvent(BaseModel):
    """The change event returned by ``radar_subscribe_to_event``.

    Built from a diff of ``GET /api/Build/BuildMilestoneHistory`` polled
    every ``poll_interval_sec`` seconds.

    Note: BuildMilestoneHistory rows expose the previous/new milestone as
    STRING NAMES only (PreviousBuildMilestone / NewBuildMilestone). There
    are no separate id columns on the row, so ``previous_milestone_id``
    and ``new_milestone_id`` are ALWAYS None. They are retained for
    backward compatibility - resolve the name -> id via
    ``radar_list_milestones`` (BuildMilestoneProgressions) if needed.
    """

    model_config = ConfigDict(populate_by_name=True)

    build_record_id: int
    previous_milestone_id: int | None = Field(
        default=None,
        description="Always None - server does not expose this on history rows.",
    )
    previous_milestone_name: str | None = None
    new_milestone_id: int | None = Field(
        default=None,
        description="Always None - server does not expose this on history rows.",
    )
    new_milestone_name: str | None = None
    username: str | None = None
    comment: str | None = None
    timestamp: str | None = None
    actions: list[dict[str, Any]] = Field(default_factory=list)


class SubscribeToEventInput(BaseModel):
    """Input for ``radar_subscribe_to_event``.

    ``event`` is fixed to ``build_status_changed`` today (Radar has no other
    queryable event stream from this MCP's vantage point).
    """

    model_config = ConfigDict(populate_by_name=True)

    event: Literal["build_status_changed"] = Field(
        default="build_status_changed",
        description="Event type. Only 'build_status_changed' is supported.",
    )
    build_record_id: int = Field(..., description="Radar BuildRecord.Id to watch.")
    timeout_sec: int = Field(
        default=60,
        ge=1,
        le=3600,
        description="Upper bound on wall-clock waiting. Returned None on timeout.",
    )
    poll_interval_sec: int = Field(
        default=5,
        ge=1,
        le=60,
        description="Seconds between polls of BuildMilestoneHistory.",
    )


class SubscribeToEventOutput(BaseModel):
    """Output for ``radar_subscribe_to_event``.

    ``change`` is None when the timeout elapsed without observing a milestone
    transition. ``timed_out`` is the boolean form for ergonomic checks.
    """

    model_config = ConfigDict(populate_by_name=True)

    timed_out: bool
    elapsed_sec: float
    change: BuildStatusChangeEvent | None = None
