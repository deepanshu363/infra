import sys, glob, os
sys.path.insert(0, r"C:\Users\DeepanshuAggarwal\jarvis\repos\pdsValidation\ProTeTo")
sys.path.insert(0, r"C:\Users\DeepanshuAggarwal\jarvis\repos\pdsValidation\ProTeTo\test\app\orbit")
from runner import job_executor as je

# 1. detector vs real build-#4 consoles
tmp = sys.argv[1]
for f in sorted(glob.glob(os.path.join(tmp, "c_*.txt"))):
    txt = open(f, encoding="utf-8", errors="replace").read()
    print(f"{os.path.basename(f):55s} waiting={je._waiting_for_executor(txt)!r:16} node_connected={je._user_node_connected(txt)}")
# truncated at the wait (= what the runner saw mid-flight)
txt = open(os.path.join(tmp, "c_GeneralTesting_job_Artifactory_Test_2.txt"), encoding="utf-8").read()
mid = txt[: txt.index("Aborted by")]
print("Artifactory_Test #2 mid-flight ->", je._waiting_for_executor(mid))
assert je._waiting_for_executor(mid) == "mlos3_latest"
assert je._waiting_for_executor("Waiting for next available executor on 'pypeline'\nAgent pypeline-x is provisioned from template pypeline") is None
assert je._waiting_for_executor("There are no nodes with the label 'foo'") is None

# 2. simulated run: queued 5 polls, then node connects, then SUCCESS
class Seq:
    def __init__(s, frames): s.frames, s.i = frames, 0
WAIT = "[Pipeline] node\nStill waiting to schedule task\nWaiting for next available executor on \u2018mlos3_latest\u2019\n"
def make(frames, final, stall=0.25, timeout=5.0):
    ex = je.JobExecutor(orbit_api=None, job_path="P/J", timeout_seconds=timeout,
                        stall_threshold_seconds=stall, poll_interval_seconds=0.1,
                        enable_child_watcher=False)
    st = {"i": 0, "aborted": False}
    ex._invoke_job = lambda p: (None, object())
    ex._wait_for_build_to_start = lambda q: object()
    ex._safe_get_build_number = lambda q: 7
    ex._safe_build_url = lambda b: "u"
    def console(n):
        return frames[min(st["i"], len(frames) - 1)]
    def status(b, n):
        st["i"] += 1
        return final if st["i"] > len(frames) else None
    ex._fetch_console_safely = console
    ex._poll_terminal_status = status
    ex._abort_build = lambda n: st.__setitem__("aborted", True)
    return ex, st
# queued ~1.0s (> 0.25s stall) then connects -> must NOT be aborted
frames = [WAIT] * 10 + [WAIT + "Running on mlos3-abc\nINFO [node()] Running on node: mlos3-abc\n"] * 2
ex, st = make(frames, "SUCCESS")
out = ex.run()
print("queued-then-run:", out.status, "aborted:", st["aborted"]); assert out.status == "SUCCESS" and not st["aborted"]
# genuine hang (helper pod up, no wait line, no user node) -> STUCK_PROVISIONING
ex, st = make(["Agent pypeline-x is provisioned from template pypeline\n"] * 50, "SUCCESS")
out = ex.run()
print("genuine hang:", out.status, "aborted:", st["aborted"]); assert out.status == "STUCK_PROVISIONING"
# queued forever -> overall cap, message names the label
ex, st = make([WAIT] * 1000, "SUCCESS", timeout=0.8)
out = ex.run()
print("queued forever:", out.status, [p.note for p in ex._phase_transitions][-1]); assert out.status == "ABORTED_OVERALL_TIMEOUT"
print("ALL OK")
