"""
Failure signature catalog for the Orbit Jenkins fanout runner.

Each signature maps a console pattern to a (category, headline, cause, action,
runbook) tuple so the GChat summary can tell operators *why* a child build
failed and which team should triage it.

Why Python literal (not YAML/JSON)
----------------------------------
pdsValidation requirements.txt does not include PyYAML or any schema library.
Keeping the catalog as a plain Python module avoids the dependency, gives
IDE/type-checker support, and a malformed entry surfaces at import time --
not at first-use during a master-job run on QA.

How priority works
------------------
Signatures are matched in DESCENDING `priority` order. The first match wins,
so put the most-specific rules at the top. Ties broken by list order.

Two examples:

  * `Failed to initialize BOM in Radar` is a misleading SURFACE message that
    appears for at least three distinct root causes (Windows E:\\workspace
    lock, stale mlos3 pip-config, raw Radar 400 on BUILDRECORD create).
    The three specific rules have priority 10 and the generic
    radar_buildrecord_create_failed rule has priority 8. So if a console
    contains BOTH the specific marker AND the generic surface, the specific
    rule wins. Generic rule fires only when none of the specific markers
    are present.

  * `Did you forget the def keyword?` is pure lint noise emitted on most
    Orbit builds. Priority 1 ensures it never shadows a real failure -- but
    it does get classified as PIPELINE_LINT for the "unknown / cosmetic"
    bucket renderer.

Match semantics
---------------
A rule may declare any of:

  match_any   : list[str] -- ANY substring present => candidate match
  match_all   : list[str] -- ALL substrings present => candidate match
  must_match  : list[str] -- ALL substrings present (additional must-have)
  not_match   : list[str] -- if ANY substring present, RULE DOES NOT FIRE
                              (used to prevent generic rules shadowing specifics)
  must_mention_any : list[str] -- at least one must also be present
                              (e.g. radar_404 must mention radar host)

All match strings are plain substrings. Regex would be more powerful but the
cost in foot-guns and ambiguous semantics is not worth it for a 20-rule
catalog. Add regex support only when an actual signature needs it.

Cross-refs
----------
Most KNOWN_* rules cite ``failure-modes.md`` rows so the GChat card can deep
link to the operator runbook. When adding a new rule, also add the row to
that doc.
"""
from typing import List, Optional


class Signature:
    """A single classification rule. Plain dataclass-like; no Pydantic dep."""

    __slots__ = (
        "id", "priority", "category", "emoji",
        "match_any", "match_all", "must_mention_any", "not_match",
        "headline", "cause", "action", "runbook", "surface_might_say",
    )

    def __init__(
        self,
        id,                                # short stable identifier
        priority,                          # int 1-10, higher = more specific
        category,                          # short uppercase token e.g. RADAR_404
        emoji,                             # one of: 🟠 🔧 🔴 ⚠️ ℹ️ ❓
        headline,                          # one-line human description
        match_any=None,                    # ANY substring match
        match_all=None,                    # ALL substrings must be present
        must_mention_any=None,             # at least one of these must appear
        not_match=None,                    # if ANY of these present, do not fire
        cause=None,                        # optional 1-2 line technical cause
        action=None,                       # optional 1-line operator action
        runbook=None,                      # optional pointer to doc/row
        surface_might_say=None,            # the misleading surface message (UI hint)
    ):
        self.id = id
        self.priority = priority
        self.category = category
        self.emoji = emoji
        self.match_any = list(match_any or ())
        self.match_all = list(match_all or ())
        self.must_mention_any = list(must_mention_any or ())
        self.not_match = list(not_match or ())
        self.headline = headline
        self.cause = cause
        self.action = action
        self.runbook = runbook
        self.surface_might_say = surface_might_say


# Ordered list (highest priority FIRST after sort()). Each entry self-documents.
SIGNATURES: List[Signature] = [

    # ============================================================
    # PROVISIONING -- CDA / NPS rejected, timed out, or errored
    # ============================================================

    Signature(
        id="cda_create_pod_rejected",
        priority=10,
        category="PROVISIONING",
        emoji="🟠",
        match_any=["RuntimeError: Failed to create pod"],
        headline="ePortal/CDA rejected pod creation request",
        cause="POST createPod returned non-Ok",
        action="Check CDA_<OS>_CONFIGID, label exists in ePortal catalog, cost-center valid",
    ),

    Signature(
        id="cda_pod_timeout",
        priority=10,
        category="PROVISIONING",
        emoji="🟠",
        match_any=["TimeoutError: Timed out while waiting for the node"],
        headline="Pod never reached ready in 10min (CDA timeout)",
        cause="ePortal accepted but pod stuck in IN_PROGRESS for 60 polls",
        action="Likely vSphere DRS contention or IP pool exhausted. Check ePortal logs for the JobGuid",
    ),

    Signature(
        id="cda_completed_with_error",
        priority=10,
        category="PROVISIONING",
        emoji="🟠",
        match_any=["Job completed with errors", "'Job_Status': 'COMPLETED_WITH_ERROR'"],
        # M6 post-review: tightened to require CDA/ePortal context so this
        # rule doesn't false-fire on signing scripts that print the phrase
        # for benign warnings.
        must_mention_any=[
            "createPod",
            "JobGuid",
            "Job_Status",
            "eportal",
            "CDAAPI",
            "Provisioning",
        ],
        headline="CDA reported VM creation errored (lease leaked!)",
        cause="vSphere allocation failure / image clone failure / IP pool issue",
        action="Manually `nps release-node --job-guid <guid>` then investigate ePortal logs",
        runbook="reference_provisioning_routing.md",
    ),

    # ============================================================
    # NODE PROVISIONED BUT AGENT NEVER CONNECTED
    # ============================================================

    Signature(
        id="agent_never_connected",
        priority=9,
        category="NODE_OFFLINE",
        emoji="🟠",
        match_all=["Still waiting to schedule task", "is offline"],
        must_mention_any=["Provision node output"],  # confirms NPS provisionNode succeeded first
        headline="VM allocated but Jenkins agent never connected back",
        cause="Agent.jar download failed on VM, or :9092/SSH listener down post-boot",
        action="Check VM image; Windows: verify :9092 service; Linux: verify sshd + ORBIT_NODE_PUBLIC_SSH key",
    ),

    # ============================================================
    # KNOWN INFRA -- Windows VM workspace + drive issues
    # ============================================================

    Signature(
        id="win_workspace_access_denied",
        priority=10,
        category="WINDOWS_VM_INFRA",
        emoji="🔧",
        match_any=[r"AccessDeniedException: E:\workspace", "AccessDeniedException: E:\\workspace"],
        surface_might_say="Failed to initialize BOM in Radar",
        headline="Windows VM E:\\workspace lock (KNOWN -- NPS team)",
        cause="Stale workspace lock, ACL drift, or E:\\ drive missing on this Windows VM",
        action="Reboot the affected Windows VM or rebuild from golden image",
        runbook="failure-modes.md row #22",
    ),

    # ============================================================
    # KNOWN INFRA -- Pod template image issues
    # ============================================================

    Signature(
        id="stale_pip_config",
        priority=10,
        category="POD_TEMPLATE_INFRA",
        emoji="🔧",
        match_any=["No matching distribution found for orbit_pypeline"],
        surface_might_say="Failed to initialize BOM in Radar",
        headline="Pod template has stale pip config (KNOWN -- platform team)",
        cause="Pod's /etc/pip.conf points at pds-pypi-copy-dnu (no longer has orbit_pypeline 2.15+)",
        action="Platform team: rebuild pod image with /etc/pip.conf → pds-pypi-virtual; update K8s cloud config",
        runbook="failure-modes.md row #19",
    ),

    Signature(
        id="missing_hostname_binary",
        priority=10,
        category="POD_TEMPLATE_INFRA",
        emoji="🔧",
        match_all=["hostname: command not found"],
        headline="Build script called `hostname`, not present on this minimal image",
        cause="Minimal RHEL/rhel81 images strip the `inetutils`/`hostname` package",
        action="Replace `hostname` with `uname -n` or `$HOSTNAME` in build script",
        runbook="failure-modes.md row #17",
    ),

    Signature(
        id="agent_any_overrides_node",
        priority=10,
        category="JENKINSFILE_BUG",
        emoji="🔧",
        match_all=[
            "No signature of method: node.call()",
            "AnyScript.run(AnyScript.groovy",
        ],
        headline="Declarative `agent any` collides with pipeline-common's overridden node step",
        cause="pipeline-common's node() has no zero-arg overload; `agent any` hits the override",
        action="Use `agent { label '<node-label>' }` instead of `agent any`",
        runbook="failure-modes.md row #18",
    ),

    # ============================================================
    # KNOWN INFRA -- stale orbit-pypeline on long-lived node
    # ============================================================

    Signature(
        id="stale_pypeline_on_node",
        priority=10,
        category="NODE_INFRA",
        emoji="🔧",
        match_any=[
            "Unexpected version of orbit-pypeline installed on the build node",
            "is not installed or the version is different from the expected version",
        ],
        headline="Build node has outdated pypeline baked in",
        cause="Long-lived VM image's /usr/local/orbit/pypeline is older than env.ORBIT_PYPELINE_VERSION",
        action="Refresh node image; or bump ORBIT_PYPELINE_VERSION in Radar config if intentional",
    ),

    # ============================================================
    # APPLE NOTARIZATION (3 distinct known modes)
    # ============================================================

    Signature(
        id="apple_notary_403",
        priority=10,
        category="APPLE_NOTARIZATION",
        emoji="🔧",
        match_all=["HTTP status code: 403", "Invalid or inaccessible developer team ID"],
        headline="Apple notarization rejected -- credential rotation needed (KNOWN)",
        cause="Apple ID on QA/PROD notarization Mac no longer member of the team",
        action="Owner: orbit-signing team. Rotate Apple ID app-specific password on the Mac",
        runbook="failure-modes.md row #21",
    ),

    Signature(
        id="apple_stapler_66",
        priority=10,
        category="APPLE_NOTARIZATION",
        emoji="🔧",
        match_all=["Apple notarytool status: Accepted", "Staple command returned: 66"],
        headline="Apple stapler can't find expected .app dir inside .zip (KNOWN)",
        cause="Inner .app directory name doesn't match cert-prefixed .zip basename",
        action="Rename inner .app to match zip basename before zipping",
        runbook="failure-modes.md row #23",
    ),

    Signature(
        id="notary_wrong_input_format",
        priority=10,
        category="APPLE_NOTARIZATION",
        emoji="🔧",
        match_any=["Notarization can be done for kext, app, dmg & pkg"],
        headline="Notarization rejected unsupported file type (likely a .tar)",
        cause="signing.notarizeFiles got .tar/.tar.gz -- only .zip/.dmg/.pkg accepted",
        action="Unpack the .tar and zip the inner .app before notarizeFiles call",
        runbook="failure-modes.md row #20",
    ),

    # ============================================================
    # RADAR API FAILURES -- 404 and BuildRecord create
    # ============================================================

    # The famous "X Client Error: Not Found for url: URL" mess.
    # Specific enough to be useful (must mention Radar host or v1/api).
    Signature(
        id="radar_404",
        priority=9,
        category="RADAR_404",
        emoji="🔧",
        match_all=["requests.exceptions.HTTPError", "404 Client Error: Not Found"],
        must_mention_any=[
            "radar.orbit.corp.entsec.com",
            "radar-qa.orbit.corp.entsec.com",
            "/v1/api/",
        ],
        headline="Radar API returned 404 -- record/component not found",
        cause="BuildRecord / Component / Build_Guid lookup against Radar failed",
        action="Check ComponentName/ComponentVersion exist in Radar; verify Radar URL host",
    ),

    Signature(
        id="radar_buildrecord_create_failed",
        priority=8,   # lower than win_workspace + stale_pip (they share this surface)
        category="RADAR_API",
        emoji="🔧",
        match_any=["Failed to initialize BOM in Radar"],
        # Without these guards the rule would shadow more-specific causes
        # that ALSO produce "Failed to initialize BOM in Radar" as their surface.
        not_match=[
            "AccessDeniedException: E:\\workspace",
            "AccessDeniedException: E:\\\\workspace",
            "No matching distribution found for orbit_pypeline",
        ],
        headline="Failed to create BuildRecord in Radar (root cause unknown)",
        cause="Radar /Build/BuildRecord POST failed -- check env.BUILDVERSION, ComponentVersion, Radar health",
        action="Verify Jenkinsfile sets env.BUILDVERSION at top level; ping Radar API health",
        runbook="failure-modes.md row #5",
    ),

    # ============================================================
    # SSH / JNLP CONNECT FAILURE
    # ============================================================

    Signature(
        id="ssh_connect_refused",
        priority=9,
        category="SSH_CONNECT",
        emoji="🔧",
        # M5 post-review: "Connection refused" alone false-fires on Radar
        # HTTP errors, Docker push, etc. Require the actual SSH-specific
        # phrases that only appear when Jenkins SSHLauncher / orbit_node_ssh
        # fails to connect.
        match_any=[
            "ssh: connect to host",
            "Server refused our key",
            "SSHLauncher",
            "JSchException: Auth fail",
            "Auth cancel",
            "Connection refused (Connection refused)",
        ],
        headline="SSH connect to build node failed",
        cause="Node IP unreachable, sshd down, or ORBIT_NODE_PUBLIC_SSH key mismatch",
        action="Verify node IP reachable; check orbit user authorized_keys; rotate ORBIT_NODE_PUBLIC_SSH if needed",
    ),

    # ============================================================
    # PARENT FAN-OUT CASCADE (parent's own re-raise after children fail)
    # ============================================================

    Signature(
        id="child_cascade",
        priority=8,
        category="CHILD_CASCADE",
        emoji="🔴",
        match_any=[
            "One or more child jobs failed",
            "Load Testing Failed",  # NPS_Tests/load_main_job specific phrasing
            "compileAndSign failed",
            "Some jobs failed. Here are the details",
        ],
        headline="Parent failed because some children failed",
        cause="(see individual child failures listed under this parent)",
        action="Investigate each failed child separately",
    ),

    # ============================================================
    # COSMETIC NOISE -- downgrade to warning, not failure
    # ============================================================

    Signature(
        id="cost_center_undefined",
        priority=5,
        category="COSMETIC",
        emoji="⚠️",
        match_any=[
            "Could not fetch the cost center details",
            "Could not find the user info, and it will not be passed to ePortal",
        ],
        headline="Cost-center lookup fell back to Undefined (cosmetic on non-audit builds)",
        cause="Service-account-triggered build OR Radar /CostCenter/get returned error",
        action="Cosmetic -- no action unless chargeback being audited",
        runbook="failure-modes.md rows #3, #4",
    ),

    Signature(
        id="forgot_def_keyword",
        priority=1,
        category="PIPELINE_LINT",
        emoji="ℹ️",
        match_any=["Did you forget the `def` keyword"],
        headline="pipeline-common lint warning (cosmetic, not a failure)",
        cause="pipeline-common's own code smell -- buildProfile/bomResponse assigned without `def`",
        action="Ignore",
        runbook="failure-modes.md rows #1, #2",
    ),
]


# Sort once at import time so callers can iterate in priority order.
SIGNATURES.sort(key=lambda s: -s.priority)


def signatures() -> List[Signature]:
    """Return the sorted signature catalog. Safe to mutate the returned list."""
    return list(SIGNATURES)
