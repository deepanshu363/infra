"""Promotion + Milestones domain tools.

Four MCP tools exposed:

* ``radar_list_milestones``  - GET milestone catalog (cached).
* ``radar_get_promotions``   - GET BuildMilestoneHistory for one build.
* ``radar_advance_promotion``- POST /api/Build/BuildMilestone (write).
* ``radar_promote_with_notify`` - composite: advance + ensure email
  Subscription so the in-server Notify action delivers to ``channel_email``.

The two write tools take ``confirm_prod_write`` as the final argument and
gate via ``client.write_guard``. The composite reaches the underlying
endpoints directly (no cross-tool imports) so policy fires twice - once
per Radar mutation.
"""

from __future__ import annotations

from typing import TYPE_CHECKING, Any

from radar_mcp.logging_setup import get_logger
from radar_mcp.schemas.promotion import (
    AdvancePromotionInput,
    AdvancePromotionOutput,
    BuildMilestoneOut,
    BuildMilestoneRecordOut,
    GetPromotionsInput,
    GetPromotionsOutput,
    ListMilestonesInput,
    ListMilestonesOutput,
    PromoteWithNotifyInput,
    PromoteWithNotifyOutput,
    SubscriptionOut,
)

if TYPE_CHECKING:
    from radar_mcp.client import RadarClient


_LOG = get_logger(__name__)


# ---------------------------------------------------------------------------- #
# READ tools.
# ---------------------------------------------------------------------------- #


async def radar_list_milestones(
    client: RadarClient,
    args: ListMilestonesInput,
) -> ListMilestonesOutput:
    """List the milestone progression catalog for one build.

    Wraps GET /api/Build/BuildMilestoneProgressions?BuildRecordId={id}. The
    rows are the milestones available in the build's product progression,
    each with an ``Actions`` list of configured action definitions (Id, Name,
    Description, MinPromotionState).

    Radar does NOT expose a global "all milestones" endpoint - the
    progressions endpoint is the only client-validated milestone-list surface,
    and it requires a BuildRecordId.

    Args:
        client: RadarClient instance.
        args: validated ListMilestonesInput - requires build_record_id.

    Returns:
        ListMilestonesOutput with ``milestones`` populated. Optionally
        filtered by ``min_promotion_state``.

    Errors:
        - RadarNotFoundError: build does not exist.
        - RadarAuthError: on 401/403.
        - RadarServerError: on 5xx.
    """
    raw_rows = await client.get(
        "/api/Build/BuildMilestoneProgressions",
        params={"BuildRecordId": args.build_record_id},
    )
    milestones = [
        BuildMilestoneOut.model_validate(row) for row in (raw_rows or [])
    ]
    if args.min_promotion_state is not None:
        threshold = args.min_promotion_state
        milestones = [
            m for m in milestones
            if (m.promotion_state or 0) >= threshold
        ]
    return ListMilestonesOutput(
        build_record_id=args.build_record_id, milestones=milestones,
    )


async def radar_get_promotions(
    client: RadarClient,
    args: GetPromotionsInput,
) -> GetPromotionsOutput:
    """Return the full milestone-transition history for one build.

    Wraps GET /api/Build/BuildMilestoneHistory. Each entry is a previous ->
    new milestone transition with the user, comment, timestamp, and the list
    of MilestoneActions (Info / Warning / Error) recorded for that transition.

    Args:
        client: RadarClient instance.
        args: validated GetPromotionsInput.

    Returns:
        GetPromotionsOutput with the per-build history.

    Errors:
        - RadarNotFoundError: if the build does not exist.
        - RadarAuthError: on 401/403.
    """
    raw = await client.get(
        "/api/Build/BuildMilestoneHistory",
        params={"BuildRecordId": args.build_record_id},
    )
    history = [
        BuildMilestoneRecordOut.model_validate(row) for row in (raw or [])
    ]
    return GetPromotionsOutput(
        build_record_id=args.build_record_id, history=history,
    )


# ---------------------------------------------------------------------------- #
# WRITE tools.
# ---------------------------------------------------------------------------- #


async def radar_advance_promotion(
    client: RadarClient,
    args: AdvancePromotionInput,
    confirm_prod_write: bool = False,
) -> AdvancePromotionOutput:
    """Advance a build to a new milestone.

    Calls POST /api/Build/BuildMilestone which runs the full validator chain,
    persists the BuildMilestonesRecord + updates BuildRecord.BuildMilestone,
    mirrors the change to the ECM mock, and then runs the configured action
    chain (which may TriggerJob downstream Jenkins jobs, TagGithub, Notify
    subscribers, TriggerAvScan, SetRetainPermanentlyFlag). Action errors do
    NOT roll back the milestone - they are surfaced as Type='Error' rows in
    the returned history.

    Prerequisites:
        - The build must exist.
        - The target milestone NAME must resolve to an Active=1 milestone.
        - The target's BuildMilestoneLevel must be >= current (or equal to
          current.CanRepeatMilestoneLevel); otherwise the
          MilestoneProgressionValidator returns 'You cannot progress from
          milestone X to milestone Y.' and Radar 400s.
        - The caller's user must have [ProductAction] rights on the build's
          product.

    Args:
        client: RadarClient instance.
        args: validated AdvancePromotionInput.
        confirm_prod_write: required True when targeting PROD. Claude must
            NEVER auto-set this; ask the user first.

    Returns:
        AdvancePromotionOutput - the same history the server returns, with
        the freshly-added transition included.

    Errors:
        - RadarProdWriteRequiresConfirmation: PROD + ``confirm_prod_write=False``.
        - RadarValidationError: validator returned non-empty (e.g. progression
          rule violated, AV scan not successful at threshold 100, build is
          cleaned up).
        - RadarNotFoundError: unknown milestone name or unknown build.
        - RadarAuthError: caller lacks ProductAction rights.
    """
    op_summary = (
        f"advance build {args.build_record_id} to milestone "
        f"{args.build_milestone!r}"
    )
    await client.write_guard(
        tool_name="radar_advance_promotion",
        op_summary=op_summary,
        confirm_prod_write=confirm_prod_write,
    )

    # Match radar-client wire shape: always send CustomTag (empty string when
    # unset) rather than omitting it.
    body = args.model_dump(by_alias=True)
    if body.get("CustomTag") is None:
        body["CustomTag"] = ""
    raw = await client.post("/api/Build/BuildMilestone", json=body)
    history: list[BuildMilestoneRecordOut] = []
    if isinstance(raw, list):
        for row in raw:
            if isinstance(row, dict):
                history.append(BuildMilestoneRecordOut.model_validate(row))
    return AdvancePromotionOutput(
        build_record_id=args.build_record_id, history=history,
    )


async def radar_promote_with_notify(
    client: RadarClient,
    args: PromoteWithNotifyInput,
    confirm_prod_write: bool = False,
) -> PromoteWithNotifyOutput:
    """Composite: advance a build's milestone, then ensure a notification
    subscription is in place so the in-server Notify action's email reaches
    the specified channel.

    Radar has no general-purpose "send notification" endpoint. Notifications
    are delivered automatically by the Notify action that fires as part of the
    promotion chain, but only to addresses subscribed to the matching
    Notification.Id for the build's product. This tool therefore:

    1. POSTs /api/Build/BuildMilestone to advance the build (subject to the
       usual validator chain - see ``radar_advance_promotion``).
    2. POSTs /api/Notification/Subscription to upsert the (ProductId,
       NotificationId, Email) subscription so that the Notify action that ran
       as part of step 1 - and any future Notify actions - deliver to
       ``channel_email``.

    Both steps are WRITES. ``write_guard`` fires for each, so on PROD a single
    ``confirm_prod_write=True`` covers both. If step 2 fails after step 1
    succeeds, the milestone advance is NOT rolled back (Radar has no rollback);
    the failure propagates and the caller can re-attempt the subscription.

    Args:
        client: RadarClient instance.
        args: validated PromoteWithNotifyInput.
        confirm_prod_write: required True on PROD.

    Returns:
        PromoteWithNotifyOutput with the post-advance history and the
        resulting SubscriptionDto.

    Errors:
        - RadarProdWriteRequiresConfirmation: PROD + no confirm.
        - RadarValidationError: progression rule violated, or invalid email
          domain (must match Smtp.ValidEmailDomains on the server).
        - RadarNotFoundError: unknown milestone name, unknown build, or
          unknown product/notification id.
    """
    advance_summary = (
        f"advance build {args.build_record_id} to milestone "
        f"{args.build_milestone!r}"
    )
    await client.write_guard(
        tool_name="radar_promote_with_notify",
        op_summary=advance_summary,
        confirm_prod_write=confirm_prod_write,
    )
    advance_body: dict[str, Any] = {
        "BuildRecordId": args.build_record_id,
        "BuildMilestone": args.build_milestone,
        "Comment": args.comment,
        "TagGithub": args.tag_github,
        # Client always sends CustomTag (even empty) - match wire format.
        "CustomTag": args.custom_tag if args.custom_tag is not None else "",
    }
    raw_history = await client.post(
        "/api/Build/BuildMilestone", json=advance_body,
    )
    history_iter: list[Any] = []
    if isinstance(raw_history, list):
        history_iter = raw_history
    history = [
        BuildMilestoneRecordOut.model_validate(row)
        for row in history_iter
        if isinstance(row, dict)
    ]

    sub_summary = (
        f"ensure notification subscription product={args.product_id} "
        f"notification={args.notification_id} email={args.channel_email!r}"
    )
    await client.write_guard(
        tool_name="radar_promote_with_notify",
        op_summary=sub_summary,
        confirm_prod_write=confirm_prod_write,
    )
    sub_body = {
        "NotificationId": args.notification_id,
        "ProductId": args.product_id,
        "Email": args.channel_email,
    }
    raw_sub = await client.post(
        "/api/Notification/Subscription", json=sub_body,
    )
    # Backend response shape is unverified - client mocks return [].
    # Accept dict (parse), list[dict] (parse first), else None.
    subscription: SubscriptionOut | None = None
    if isinstance(raw_sub, dict):
        subscription = SubscriptionOut.model_validate(raw_sub)
    elif isinstance(raw_sub, list) and raw_sub and isinstance(raw_sub[0], dict):
        subscription = SubscriptionOut.model_validate(raw_sub[0])

    return PromoteWithNotifyOutput(
        build_record_id=args.build_record_id,
        history=history,
        subscription=subscription,
    )


# ---------------------------------------------------------------------------- #
# Registration.
# ---------------------------------------------------------------------------- #


def register(server: Any, client: RadarClient) -> None:  # noqa: ANN401
    """Register the four promotion tools against the MCP server."""
    decorator = getattr(server, "tool", None)
    if decorator is None:  # pragma: no cover - SDK version mismatch
        _LOG.warning("server_missing_tool_decorator")
        return

    @decorator(
        name="radar_list_milestones",
        description=radar_list_milestones.__doc__ or "",
    )
    async def _list_milestones_tool(
        build_record_id: int,
        min_promotion_state: int | None = None,
    ) -> dict[str, Any]:
        result = await radar_list_milestones(
            client,
            ListMilestonesInput(
                build_record_id=build_record_id,
                min_promotion_state=min_promotion_state,
            ),
        )
        return result.model_dump()

    @decorator(
        name="radar_get_promotions",
        description=radar_get_promotions.__doc__ or "",
    )
    async def _get_promotions_tool(build_record_id: int) -> dict[str, Any]:
        result = await radar_get_promotions(
            client, GetPromotionsInput(build_record_id=build_record_id),
        )
        return result.model_dump()

    @decorator(
        name="radar_advance_promotion",
        description=radar_advance_promotion.__doc__ or "",
    )
    async def _advance_promotion_tool(
        build_record_id: int,
        build_milestone: str,
        comment: str,
        tag_github: bool = False,
        custom_tag: str | None = None,
        confirm_prod_write: bool = False,
    ) -> dict[str, Any]:
        result = await radar_advance_promotion(
            client,
            AdvancePromotionInput(
                BuildRecordId=build_record_id,
                BuildMilestone=build_milestone,
                Comment=comment,
                TagGithub=tag_github,
                CustomTag=custom_tag,
            ),
            confirm_prod_write=confirm_prod_write,
        )
        return result.model_dump()

    @decorator(
        name="radar_promote_with_notify",
        description=radar_promote_with_notify.__doc__ or "",
    )
    async def _promote_with_notify_tool(
        build_record_id: int,
        build_milestone: str,
        comment: str,
        product_id: int,
        notification_id: int,
        channel_email: str,
        tag_github: bool = False,
        custom_tag: str | None = None,
        confirm_prod_write: bool = False,
    ) -> dict[str, Any]:
        result = await radar_promote_with_notify(
            client,
            PromoteWithNotifyInput(
                build_record_id=build_record_id,
                build_milestone=build_milestone,
                comment=comment,
                tag_github=tag_github,
                custom_tag=custom_tag,
                product_id=product_id,
                notification_id=notification_id,
                channel_email=channel_email,
            ),
            confirm_prod_write=confirm_prod_write,
        )
        return result.model_dump()
