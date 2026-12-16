import re
from collections import OrderedDict

def filter_logs(log_text):
    # Patterns to ignore
    ignore_patterns = [
        r'^\+ ',
        r'^\*Error Message:\*$',
        r'^ERROR: Detailed Error Message:',
        r'/usr/local/orbit/pypeline/orbit -L ERROR http',
    ]

    # Patterns for important errors to always include
    important_patterns = [
        r'^ERROR: Failed to run job',
        r'^ERROR: Failed to execute parallel jobs',
        r'^ERROR: Build failed with result',
        r'^ERROR: Failure reason',
        r'^Failed to send e-mail',
    ]

    # Strings to exclude
    exclude_strings = [
        'WARN [node()] getUserId()', '"Level": "Error"', 'ERROR [node()] currentBuild.result : FAILURE',
        'ERROR [utils.stageFinal()]', 'currentBuild.result: FAILURE', 'PREBUILD: Body Properties',
        'PREBUILD: Error Properties:', 'DEBUG [node()] env.BUILD_COMMENT',
        '[rethrow.sendErrorNotification()]', 'COMPILE: Body Properties', 'DEBUG [notify.notifyBuild()]',
        'COMPILE: Error Properties:', 'DEBUG [radar.updateJobStatusInRadar()]', 'DEBUG [radar.markBuildStep()]',
        "suppressed:", "updateJobStatusInRadar", "Sending email", "updateBuildMileStoneInRadar",
        "[buildStatus:FAILED]", "DELIVERY: Body Properties", "+ /usr/local/orbit/pypeline/orbit -L DEBUG radar",
        "[radar.addBuildSigningInRadar()]", "DELIVERY : markBuildComplete", '"StepResult":', "INFO [node()]",
        "PACKAGE: Body Properties", "INFO: Parsing the logfile:"
    ]

    filtered_errors = OrderedDict()
    
    for line in log_text.split('\n'):
        line = line.strip()
        
        # Skip lines matching ignore patterns or exclude strings
        if any(re.match(pattern, line) for pattern in ignore_patterns) or \
           any(ex_str in line for ex_str in exclude_strings):
            continue
        
        # Always include important errors
        if any(re.match(pattern, line) for pattern in important_patterns):
            filtered_errors[line] = None
            continue
        
        # For other lines, check if they contain error-related keywords
        if re.search(r'\b(error|exception|failed)\b', line, re.IGNORECASE):
            # Remove variable parts like timestamps, URLs, file paths
            key = re.sub(r'\d+', 'X', line)
            key = re.sub(r'(https?://\S+|\S+\.json)', 'URL', key)
            key = re.sub(r'/\S+/', 'PATH/', key)
            
            if key not in filtered_errors:
                filtered_errors[key] = line

    # Further reduce similar messages
    final_errors = []
    for line in filtered_errors:
        if not any(error.split()[:3] == line.split()[:3] for error in final_errors):
            final_errors.append(line)

    return final_errors

# PR1i.1: extract BRID from REAL console formats emitted by pipeline-common.
# The historical literal "Orbit Build Record ID:" is NOT actually emitted
# by current pipeline-common -- this function returned None for every
# console for years. Now matches what the live console actually contains.
import re as _re_brid
_BRID_ENV_DUMP_RE = _re_brid.compile(
    r"BUILD_RECORD_ID\s*\(java\.lang\.String\):\s*(\d+)"
)
_BRID_NODE_API_RE = _re_brid.compile(r'"buildRecordID":\s*(\d+)')
_BRID_RADAR_API_RE = _re_brid.compile(r'"BuildRecordI[Dd]":\s*(\d+)')


def extract_build_record_id(log_text):
    """Return the Radar BuildRecord ID for this build, or None.

    Pipeline-common assigns env.BUILD_RECORD_ID after creating the record
    in Radar. Three places it surfaces in console:
      1. WorkflowScript env-dump line:
           BUILD_RECORD_ID (java.lang.String): 2099841
      2. JSON body of subsequent Build/Node API POSTs:
           "buildRecordID": 2099841
      3. JSON body of any subsequent Radar API POSTs (BuildMilestone, bom):
           "BuildRecordID": 2099841   or   "BuildRecordId": 2099841

    We search in priority order; first match wins.
    """
    if not log_text:
        return None
    for regex in (_BRID_ENV_DUMP_RE, _BRID_NODE_API_RE, _BRID_RADAR_API_RE):
        m = regex.search(log_text)
        if m:
            try:
                return int(m.group(1))
            except (TypeError, ValueError):
                continue
    return None

# Test the function
if __name__ == "__main__":
    # Your log_text here
    log_text = """
    *Error Message:*
    + /usr/local/orbit/pypeline/orbit -L ERROR http --request-file /home/jenkins/agent/workspace/ProTeTo/AllSigningJob/KickOffSignings/.orbit/http-379962-request.json --response-file /home/jenkins/agent/workspace/ProTeTo/AllSigningJob/KickOffSignings/.orbit/http-379962-response.json
    ERROR: Failed to run job ProTeTo/AllSigningJob/masign: No item named ProTeTo/AllSigningJob/masign found
    Failed in branch masign
    ERROR: Failed to execute parallel jobs: Job ProTeTo/AllSigningJob/masign failed: No item named ProTeTo/AllSigningJob/masign found
    ERROR: Build failed with result: FAILURE
    ERROR: Failure reason: Failed job: Job ProTeTo/AllSigningJob/masign failed: No item named ProTeTo/AllSigningJob/masign found
    ERROR: Build URL: https://jenkins.orbit.corp.entsec.com/product/proteto/job/ProTeTo/job/AllSigningJob/job/KickOffSignings/6/
    ERROR: Detailed Error Message: [ERROR http --request-file /home/jenkins/agent/workspace/ProTeTo/AllSigningJob/KickOffSignings/.orbit/http-902832-request.json --response-file /home/jenkins/agent/workspace/ProTeTo/AllSigningJob/KickOffSignings/.orbit/http-902832-response.json, ERROR]
    Failed to send e-mail to svc-pdsval-test because no e-mail address is known, and no default e-mail domain is configured
    """

    errors = filter_logs(log_text)
    for error in errors:
        print(error)