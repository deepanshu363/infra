// Diagnostic Jenkinsfile — POST /token to QA signing server from rhel81_latest.
// Reproduces the exact curl Saumya's AndroidSign build makes to authenticate
// against signingpoc.corp.entsec.com:4567.
//
// USAGE: paste into a "Pipeline script" text field of a scratch QA job.
//
// ⚠ SECURITY: password is hard-coded here for a one-shot debug run. For any
//   recurring use, move to Jenkins credentials.

env.BUILDVERSION   = '0.0.0'
env.DEBUGLEVEL     = 4
env.ORBIT_TEST_JOB = true

def SIGN_URL      = 'https://signingpoc.corp.entsec.com:4567/token'
def SIGN_USER     = 'orbit'
def SIGN_PASSWORD = 't1me4c0ffee@12'   // ⚠ plaintext for debug only

node('rhel81_latest') {
  timeout(time: 15, unit: 'MINUTES') {
    stage('auth-probe') {
      probeLinux(SIGN_URL, SIGN_USER, SIGN_PASSWORD)
    }
  }
}

// ----------------------------------------------------------------------------
// LINUX — the exact curl command, wrapped for logging & clear PASS/FAIL verdict
def probeLinux(String url, String user, String pass) {
  sh(label: 'curl POST /token', script: """#!/bin/bash
    set +e
    URL="${url}"
    USER="${user}"
    RAW_PASS="${pass}"
    ENC_PASS=\$(python3 -c "import urllib.parse,sys; print(urllib.parse.quote(sys.argv[1], safe=''))" "\$RAW_PASS")
    # Force-bypass corp proxy for the signing server (defensive; no_proxy usually covers .corp.entsec.com)
    export no_proxy="\${no_proxy},signingpoc.corp.entsec.com,.corp.entsec.com"
    echo "=========================================================="
    echo "Node        : \$(uname -n)"
    echo "Started at  : \$(date -u +'%Y-%m-%dT%H:%M:%SZ')"
    echo "URL         : \$URL"
    echo "User        : \$USER"
    echo "Password    : (encoded, length \${#ENC_PASS})"
    echo "http_proxy  : \${http_proxy:-<not set>}"
    echo "https_proxy : \${https_proxy:-<not set>}"
    echo "no_proxy    : \${no_proxy:-<not set>}"
    echo "=========================================================="
    echo ""
    echo "----- curl -v output -----"
    curl -sS -v -k \\
      --connect-timeout 10 --max-time 60 \\
      -X POST "\$URL" \\
      -H 'accept: application/json' \\
      -H 'Content-Type: application/x-www-form-urlencoded' \\
      -d "grant_type=&username=\$USER&password=\$ENC_PASS&scope=&client_id=&client_secret=" \\
      -w '\\n----- timing -----\\nHTTP=%{http_code} DNS=%{time_namelookup}s CONN=%{time_connect}s APPCONN=%{time_appconnect}s STARTTRANSFER=%{time_starttransfer}s TOTAL=%{time_total}s\\n' \\
      -o response_body.json
    RC=\$?
    echo ""
    echo "----- response body -----"
    cat response_body.json 2>/dev/null || echo "(no body)"
    echo ""
    if [ \$RC -eq 0 ]; then
      HTTP_CODE=\$(curl -sS -k -o /dev/null -w '%{http_code}' -X POST "\$URL" \\
        -H 'Content-Type: application/x-www-form-urlencoded' \\
        -d "grant_type=&username=\$USER&password=\$ENC_PASS&scope=&client_id=&client_secret=")
      case "\$HTTP_CODE" in
        200) echo "[PASS] Got HTTP 200 — auth succeeded, token issued" ;;
        401) echo "[FAIL] HTTP 401 — credentials rejected (same failure Saumya's build hit)" ;;
        403) echo "[FAIL] HTTP 403 — check whether corp Secure Web Gateway intercepted (look for proxy.ess.gslb.entsec.com in output)" ;;
        *)   echo "[FAIL] HTTP \$HTTP_CODE — unexpected response" ;;
      esac
    else
      echo "[FAIL] curl transport error, rc=\$RC (network/TLS problem, never reached auth)"
    fi
    rm -f response_body.json
  """)
}
