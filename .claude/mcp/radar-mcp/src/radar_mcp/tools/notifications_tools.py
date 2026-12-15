"""Notifications + Events MCP tools.

Three tools:

* :func:`radar_get_recent_notifications` (READ) - returns the notification
  catalog joined with subscription state for one product (Radar has no
  list-all-notifications endpoint; the subscription join in
  ``/api/Notification/Subscriptions?productId=`` is the de-facto list).
* :func:`radar_send_notification` (WRITE) - subscribe an email recipient to
  a Notification by name, which is the only synchronous outbound channel
  Radar exposes. ``slack``/``gchat`` channels are unsupported and raise
  ``RadarValidationError``.
* :func:`radar_subscribe_to_event` (READ) - polls
  ``/api/Build/BuildMilestoneHistory`` on a fixed interval and returns the
  first observed milestone transition, or ``None`` on timeout.
"""

from __future__ import annotations

import asyncio
import time
from typing import TYPE_CHECKING, Any, Literal

from radar_mcp.errors import RadarValidationError
from radar_mcp.logging_setup import get_logger
from radar_mcp.schemas.notifications import (
    BuildStatusChangeEvent,
    GetRecentNotificationsInput,
    GetRecentNotificationsOutput,
    SendNotificationInput,
    SendNotificationOutput,
    SubscribeToEventInput,
    SubscribeToEventOutput,
    SubscriptionDto,
)

if TYPE_CHECKING:
    from radar_mcp.client import RadarClient


_LOG = get_logger(__name__)


async def radar_get_recent_notifications(
    client: RadarClient,
    args: GetRecentNotificationsInput,
) -> GetRecentNotificationsOutput:
    """List recent notifications for a product.

    Returns the Notification catalog joined with this product's subscriptions
    (see ``GET /api/Notification/Subscriptions?productId=...``). Each row's
    ``email`` is null when the product is not subscribed to that notification.
    Capped at ``limit`` (default 20).

    Args:
        client: shared RadarClient.
        args: ``product_id`` and ``limit``.

    Returns:
        ``GetRecentNotificationsOutput`` with the (capped) list.

    Errors:
        - RadarNotFoundError: product does not exist.
        - RadarAuthError: caller lacks rights on product.
    """
    raw = await client.get(
        "/api/Notification/Subscriptions",
        params={"productId": args.product_id},
    )
    items: list[SubscriptionDto] = []
    if isinstance(raw, list):
        for row in raw[: args.limit]:
            items.append(SubscriptionDto.model_validate(row))
    return GetRecentNotificationsOutput(
        product_id=args.product_id,
        notifications=items,
    )


async def radar_send_notification(
    client: RadarClient,
    args: SendNotificationInput,
    confirm_prod_write: bool = False,
) -> SendNotificationOutput:
    """Send (subscribe an email to) a Radar notification.

    Radar's only outbound notification channel is SMTP email - there is no
    Slack, Google Chat, Teams, or generic webhook integration in the backend.
    Passing ``channel='slack'`` or ``channel='gchat'`` raises
    ``RadarValidationError``.

    The notification is delivered by writing a Subscription row
    (``POST /api/Notification/Subscription``); future milestone/event triggers
    that reference ``notification_name`` will then email ``email``. Use
    ``radar_get_recent_notifications`` to discover valid notification names.

    Args:
        client: shared RadarClient.
        args: ``product_id``, ``notification_name``, ``email``, ``channel``.
        confirm_prod_write: required True on PROD; Claude must never auto-set.

    Returns:
        ``SendNotificationOutput`` with the resulting subscription.

    Errors:
        - RadarProdWriteRequiresConfirmation: PROD without confirmation.
        - RadarValidationError: invalid channel or bad email domain (Radar
          rejects domains outside Smtp.ValidEmailDomains).
        - RadarNotFoundError: product or notification name not found.
    """
    await client.write_guard(
        "radar_send_notification",
        f"send notification {args.notification_name!r} to {args.email!r} for product {args.product_id}",
        confirm_prod_write,
    )

    if args.channel != "email":
        msg = (
            f"channel={args.channel!r} is not supported - Radar only emits via SMTP "
            "email. Use channel='email'."
        )
        raise RadarValidationError(msg)

    # Resolve notificationId from the catalog join.
    catalog = await client.get(
        "/api/Notification/Subscriptions",
        params={"productId": args.product_id},
    )
    notification_id: int | None = None
    available: list[str] = []
    if isinstance(catalog, list):
        for row in catalog:
            name = row.get("Name") or row.get("name")
            row_id = row.get("Id") or row.get("id")
            if name is not None:
                available.append(name)
            if name == args.notification_name and isinstance(row_id, int):
                notification_id = row_id
                break

    if notification_id is None:
        msg = (
            f"notification_name={args.notification_name!r} not found for "
            f"product_id={args.product_id}. Available: {available!r}"
        )
        raise RadarValidationError(msg)

    body = {
        "ProductId": args.product_id,
        "NotificationId": notification_id,
        "Email": args.email,
    }
    raw = await client.post("/api/Notification/Subscription", json=body)
    dto = SubscriptionDto.model_validate(raw) if isinstance(raw, dict) else None

    return SendNotificationOutput(
        subscribed=True,
        product_id=args.product_id,
        notification_id=notification_id,
        notification_name=args.notification_name,
        email=dto.email if dto is not None else args.email,
    )


def _row_signature(row: dict[str, Any]) -> tuple[Any, Any]:
    """Compact identity for a milestone-history row used for diff detection.

    The canonical row id field is ``BuildMilestonesRecordId`` per the
    server DTO; fall back to ``Id`` / ``id`` for safety.
    """
    rid = (
        row.get("BuildMilestonesRecordId")
        or row.get("Id")
        or row.get("id")
    )
    ts = row.get("Timestamp") or row.get("timestamp")
    return (rid, ts)


def _row_to_event(row: dict[str, Any], build_record_id: int) -> BuildStatusChangeEvent:
    """Translate one BuildMilestonesRecord row into our flat event shape.

    The server returns the previous/new milestone as STRING NAMES only
    (fields ``PreviousBuildMilestone`` / ``NewBuildMilestone``); there are
    no separate id columns on the history row. The ``*_milestone_id``
    fields on the event are therefore always None - kept for backward
    compatibility with prior callers; resolve them via
    /Build/BuildMilestoneProgressions if needed.
    """
    return BuildStatusChangeEvent(
        build_record_id=build_record_id,
        previous_milestone_id=None,
        previous_milestone_name=row.get("PreviousBuildMilestone"),
        new_milestone_id=None,
        new_milestone_name=row.get("NewBuildMilestone"),
        username=row.get("Username"),
        comment=row.get("Comment"),
        timestamp=row.get("Timestamp"),
        actions=row.get("Actions") or [],
    )


async def radar_subscribe_to_event(
    client: RadarClient,
    args: SubscribeToEventInput,
) -> SubscribeToEventOutput:
    """Poll for a build status (milestone) change.

    This is a CLIENT-SIDE POLL, not a push subscription. Radar exposes no
    native long-poll, SSE, or SignalR endpoint, so this tool repeatedly
    issues GET /api/Build/BuildMilestoneHistory?BuildRecordId=... every
    ``poll_interval_sec`` seconds and returns the first new milestone
    transition observed. ``timeout_sec`` bounds wall-clock waiting; if no
    transition is seen before timeout, returns ``timed_out=True`` and
    ``change=None``.

    The baseline is captured on the first poll - only milestone records that
    appear AFTER the baseline (whose ``(BuildMilestonesRecordId, Timestamp)``
    signature did not exist at baseline) are emitted. This guarantees the
    tool reports a true change rather than the build's current state.

    Args:
        client: shared RadarClient.
        args: ``event``, ``build_record_id``, ``timeout_sec``, ``poll_interval_sec``.

    Returns:
        ``SubscribeToEventOutput`` - ``change`` populated on observed
        transition, ``None`` on timeout.

    Errors:
        - RadarNotFoundError: BuildRecord does not exist.
        - RadarValidationError: ``event`` is not ``build_status_changed``.
    """
    if args.event != "build_status_changed":
        msg = f"event={args.event!r} is not supported."
        raise RadarValidationError(msg)

    start = time.monotonic()

    # Baseline poll - capture the existing milestone history without emitting it.
    baseline_raw = await client.get(
        "/api/Build/BuildMilestoneHistory",
        params={"BuildRecordId": args.build_record_id},
    )
    seen: set[tuple[Any, Any]] = set()
    if isinstance(baseline_raw, list):
        for row in baseline_raw:
            if isinstance(row, dict):
                seen.add(_row_signature(row))

    while True:
        elapsed = time.monotonic() - start
        remaining = args.timeout_sec - elapsed
        if remaining <= 0:
            return SubscribeToEventOutput(
                timed_out=True,
                elapsed_sec=time.monotonic() - start,
                change=None,
            )

        # Sleep then poll. Cap sleep so a long interval still respects timeout.
        sleep_for = min(args.poll_interval_sec, max(remaining, 0))
        if sleep_for > 0:
            await asyncio.sleep(sleep_for)

        try:
            raw = await client.get(
                "/api/Build/BuildMilestoneHistory",
                params={"BuildRecordId": args.build_record_id},
            )
        except Exception:
            _LOG.warning(
                "subscribe_to_event_poll_failed",
                build_record_id=args.build_record_id,
            )
            raise

        if isinstance(raw, list):
            for row in raw:
                if not isinstance(row, dict):
                    continue
                sig = _row_signature(row)
                if sig not in seen:
                    event = _row_to_event(row, args.build_record_id)
                    return SubscribeToEventOutput(
                        timed_out=False,
                        elapsed_sec=time.monotonic() - start,
                        change=event,
                    )


def register(server: Any, client: RadarClient) -> None:  # noqa: ANN401
    """Register the notifications + events tools against the MCP server."""
    decorator = getattr(server, "tool", None)
    if decorator is None:  # pragma: no cover - SDK version mismatch
        _LOG.warning("server_missing_tool_decorator")
        return

    @decorator(
        name="radar_get_recent_notifications",
        description=radar_get_recent_notifications.__doc__ or "",
    )
    async def _get_recent(product_id: int, limit: int = 20) -> dict[str, Any]:
        out = await radar_get_recent_notifications(
            client,
            GetRecentNotificationsInput(product_id=product_id, limit=limit),
        )
        return out.model_dump()

    @decorator(
        name="radar_send_notification",
        description=radar_send_notification.__doc__ or "",
    )
    async def _send(
        product_id: int,
        notification_name: str,
        email: str,
        channel: Literal["email", "slack", "gchat"] = "email",
        confirm_prod_write: bool = False,
    ) -> dict[str, Any]:
        out = await radar_send_notification(
            client,
            SendNotificationInput(
                product_id=product_id,
                notification_name=notification_name,
                email=email,
                channel=channel,
            ),
            confirm_prod_write=confirm_prod_write,
        )
        return out.model_dump()

    @decorator(
        name="radar_subscribe_to_event",
        description=radar_subscribe_to_event.__doc__ or "",
    )
    async def _subscribe(
        build_record_id: int,
        event: Literal["build_status_changed"] = "build_status_changed",
        timeout_sec: int = 60,
        poll_interval_sec: int = 5,
    ) -> dict[str, Any]:
        out = await radar_subscribe_to_event(
            client,
            SubscribeToEventInput(
                event=event,
                build_record_id=build_record_id,
                timeout_sec=timeout_sec,
                poll_interval_sec=poll_interval_sec,
            ),
        )
        return out.model_dump()
