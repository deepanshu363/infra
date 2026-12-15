// Diagnostic Jenkinsfile — parallel probes of signing servers + Radar from
// rhel81_latest, w2k22-orbit, w2k22-DLPAgent-orbit. QA targets.
//
// Structure follows orbit-validation/GeneralTesting/BullsEye:
//   env.BUILDVERSION top-level, scripted pipeline, single top-level node()
//   with parallel([...]) fan-out to per-label nodes and stages.
//
// USAGE
//   Paste into a "Pipeline script" text field of a scratch QA job
//   (fastest — no git push, so no risk of triggering the 18 orbit-validation
//   watchers). Or push to a *personal fork* on an exp-test/* branch.
//
// SAFETY: pure network probes (GET / TCP connect / TLS handshake). No writes.

env.BUILDVERSION   = '0.0.0'
env.DEBUGLEVEL     = 4
env.ORBIT_TEST_JOB = true

// QA targets — signing servers from Radar buildconfiguration + Radar itself
// (Radar is included because it's the endpoint that actually hung for 1h in
// the ensl-common failures; signing server itself worked fine there.)
def TARGETS = [
  [name: 'Radar-QA',            host: 'radar-qa.orbit.corp.entsec.com',           port: 8080, path: '/v1/api/Signing/Config?Type=linux_kernel_sign&Config=CURRENT'],
  [name: 'LinuxSign-QA-4567',   host: 'linux-fastsigningsvr-qa.corp.entsec.com',  port: 4567, path: '/'],
  [name: 'LinuxSign-QA-443',    host: 'linux-fastsigningsvr-qa.corp.entsec.com',  port: 443,  path: '/'],
  [name: 'MacSign-QA-4567',     host: 'mac-fastsigningsvr-qa.corp.entsec.com',    port: 4567, path: '/'],
  [name: 'MacSign-QA-443',      host: 'mac-fastsigningsvr-qa.corp.entsec.com',    port: 443,  path: '/'],
  [name: 'WinSign-POC-443',     host: 'signingpoc.corp.entsec.com',               port: 443,  path: '/'],
]

def NODES = ['rhel81_latest', 'w2k22-orbit', 'w2k22-DLPAgent-orbit']

node('rhel81_latest') {
  timeout(time: 1, unit: 'HOURS') {
    parallel(NODES.collectEntries { label ->
      [(label): { runOnNode(label, TARGETS) }]
    })
  }
}

// ----------------------------------------------------------------------------
def runOnNode(String label, List targets) {
  node(label) {
    def isWin = label.toLowerCase().startsWith('w2k') || label.toLowerCase().contains('windows')
    stage("[${label}] setup")          { setupInfo(label, isWin) }
    stage("[${label}] DNS")            { targets.each { t -> safeProbe('DNS',        t, label, isWin) } }
    stage("[${label}] TCP")            { targets.each { t -> safeProbe('TCP',        t, label, isWin) } }
    stage("[${label}] TLS")            { targets.each { t -> safeProbe('TLS',        t, label, isWin) } }
    stage("[${label}] HTTPS")          { targets.each { t -> safeProbe('HTTPS',      t, label, isWin) } }
    stage("[${label}] HTTPS-long")     {
      // Only Radar — this catches the 1-hour hang pattern; would waste time on healthy signing servers
      targets.findAll { it.name.startsWith('Radar') }.each { t -> safeProbe('HTTPS-LONG', t, label, isWin) }
    }
  }
}

def safeProbe(String method, Map t, String label, boolean isWin) {
  try {
    if (isWin) { probeWindows(method, t) } else { probeLinux(method, t) }
  } catch (err) {
    echo "[FAIL][${label}][${t.name}][${method}] jenkins-caught: ${err}"
  }
}

// ----------------------------------------------------------------------------
def setupInfo(String label, boolean isWin) {
  if (isWin) {
    powershell(label: "[${label}] setup", script: '''
      Write-Host "=========================================================="
      Write-Host "Started at $(Get-Date -Format o)"
      Write-Host "Host   : $(hostname)"
      Write-Host "User   : $env:USERNAME"
      Write-Host "OS     : $([System.Environment]::OSVersion.VersionString)"
      Write-Host "PS Ver : $($PSVersionTable.PSVersion)"
      Write-Host "IPs    : $((Get-NetIPAddress -AddressFamily IPv4 | Select-Object -ExpandProperty IPAddress) -join ', ')"
      Write-Host "----------------------------------------------------------"
      Write-Host "Cmdlet presence:"
      foreach ($c in 'Resolve-DnsName','Test-NetConnection','Invoke-WebRequest') {
        $p = Get-Command $c -ErrorAction SilentlyContinue
        if ($p) { Write-Host "  [OK] $c" } else { Write-Host "  [MISSING] $c" }
      }
      Write-Host "=========================================================="
    ''')
  } else {
    // rhel81_latest is a minimal container — coreutils + bash only.
    // No hostname/which/dig/nslookup. Use uname -n and python3 for DNS.
    sh(label: "[${label}] setup", script: '''#!/bin/bash
      set +e
      echo "=========================================================="
      echo "Started at $(date -u +'%Y-%m-%dT%H:%M:%SZ')"
      echo "Host   : $(uname -n)"
      echo "User   : $(whoami)"
      echo "OS     : $(uname -a)"
      echo "IPs    : $(hostname -I 2>/dev/null || ip -4 addr show 2>/dev/null | awk '/inet / {print $2}' | head -5)"
      echo "----------------------------------------------------------"
      echo "Tool presence (rhel81_latest is minimal — many will be missing):"
      for t in curl openssl nc python3 getent bc timeout dig nslookup; do
        p=$(command -v "$t" 2>/dev/null)
        [ -n "$p" ] && echo "  [OK] $t = $p" || echo "  [MISSING] $t"
      done
      echo "=========================================================="
    ''')
  }
}

// ============================================================================
// LINUX PROBES
// ============================================================================
def probeLinux(String method, Map t) {
  def h = t.host, p = t.port, path = t.path, name = t.name
  def script
  switch (method) {
    case 'DNS':
      script = """#!/bin/bash
        set +e
        echo "[${name}][DNS] getent hosts ${h}"
        START=\$(date +%s.%N); getent hosts ${h}; RC=\$?
        # rhel81 has no dig/nslookup — python3 as portable fallback
        python3 -c "import socket; print('[${name}][DNS] gethostbyname=', socket.gethostbyname('${h}'))" 2>&1
        END=\$(date +%s.%N); EL=\$(awk "BEGIN{print \$END-\$START}")
        [ \$RC -eq 0 ] && echo "[PASS][${name}][DNS] \${EL}s" || echo "[FAIL][${name}][DNS] rc=\$RC elapsed=\${EL}s"
      """
      break
    case 'TCP':
      script = """#!/bin/bash
        set +e
        echo "[${name}][TCP] python3 socket.connect(${h}:${p})"
        python3 - <<'PYEOF'
import socket, time
s = socket.socket(); s.settimeout(10); t0 = time.time()
try:
    s.connect(('${h}', ${p}))
    print(f"[PASS][${name}][TCP] connected in {time.time()-t0:.2f}s")
except Exception as e:
    print(f"[FAIL][${name}][TCP] {type(e).__name__} after {time.time()-t0:.2f}s: {e}")
finally:
    s.close()
PYEOF
      """
      break
    case 'TLS':
      script = """#!/bin/bash
        set +e
        if ! command -v openssl >/dev/null 2>&1; then
          echo "[SKIP][${name}][TLS] openssl not present — using python ssl fallback"
          python3 - <<'PYEOF'
import ssl, socket, time
ctx = ssl.create_default_context(); ctx.check_hostname=False; ctx.verify_mode=ssl.CERT_NONE
t0 = time.time()
try:
    with socket.create_connection(('${h}', ${p}), timeout=10) as sock:
        with ctx.wrap_socket(sock, server_hostname='${h}') as ss:
            cert = ss.getpeercert(binary_form=True)
            print(f"[PASS][${name}][TLS] cipher={ss.cipher()} proto={ss.version()} elapsed={time.time()-t0:.2f}s")
except Exception as e:
    print(f"[FAIL][${name}][TLS] {type(e).__name__} after {time.time()-t0:.2f}s: {e}")
PYEOF
          exit 0
        fi
        START=\$(date +%s.%N)
        echo "[${name}][TLS] openssl s_client -connect ${h}:${p}"
        timeout 15 openssl s_client -connect ${h}:${p} -servername ${h} -brief </dev/null 2>&1 | head -30; RC=\$?
        echo "---- cert ----"
        timeout 15 openssl s_client -connect ${h}:${p} -servername ${h} </dev/null 2>/dev/null \\
          | openssl x509 -noout -subject -issuer -dates 2>&1
        END=\$(date +%s.%N); EL=\$(awk "BEGIN{print \$END-\$START}")
        [ \$RC -eq 0 ] && echo "[PASS][${name}][TLS] \${EL}s" || echo "[FAIL][${name}][TLS] rc=\$RC elapsed=\${EL}s"
      """
      break
    case 'HTTPS':
      script = """#!/bin/bash
        set +e
        URL="https://${h}:${p}${path}"
        if command -v curl >/dev/null 2>&1; then
          echo "[${name}][HTTPS] curl -v --max-time 60 -k \\"\$URL\\""
          curl -sS -v -k --connect-timeout 10 --max-time 60 -o /dev/null \\
            -w 'CURL: HTTP=%{http_code} DNS=%{time_namelookup}s CONN=%{time_connect}s APPCONN=%{time_appconnect}s STARTTRANSFER=%{time_starttransfer}s TOTAL=%{time_total}s SIZE=%{size_download}B\\n' \\
            "\$URL" 2>&1 | tail -60
          RC=\${PIPESTATUS[0]}
          [ \$RC -eq 0 ] && echo "[PASS][${name}][HTTPS] curl rc=\$RC" || echo "[FAIL][${name}][HTTPS] curl rc=\$RC"
        fi
        echo "[${name}][HTTPS] python3 urllib3 (same client the pypeline uses)"
        python3 - <<'PYEOF'
import time, urllib3
urllib3.disable_warnings()
http = urllib3.PoolManager(cert_reqs='CERT_NONE', timeout=urllib3.Timeout(connect=10.0, read=60.0))
t0 = time.time()
try:
    r = http.request('GET', "https://${h}:${p}${path}", retries=False)
    print(f"[PASS][${name}][HTTPS] py status={r.status} bytes={len(r.data)} elapsed={time.time()-t0:.2f}s")
except Exception as e:
    print(f"[FAIL][${name}][HTTPS] py {type(e).__name__} after {time.time()-t0:.2f}s: {e}")
PYEOF
      """
      break
    case 'HTTPS-LONG':
      script = """#!/bin/bash
        set +e
        URL="https://${h}:${p}${path}"
        echo "[${name}][HTTPS-LONG] 5-min max-time probe (catches Radar hang pattern)"
        if command -v curl >/dev/null 2>&1; then
          curl -sS -k --connect-timeout 10 --max-time 300 -o /dev/null \\
            -w 'CURL: HTTP=%{http_code} DNS=%{time_namelookup}s CONN=%{time_connect}s APPCONN=%{time_appconnect}s STARTTRANSFER=%{time_starttransfer}s TOTAL=%{time_total}s\\n' \\
            "\$URL"
          RC=\$?
          [ \$RC -eq 0 ] && echo "[PASS][${name}][HTTPS-LONG] curl rc=\$RC" || echo "[FAIL][${name}][HTTPS-LONG] curl rc=\$RC"
        fi
        python3 - <<'PYEOF'
import time, urllib3
urllib3.disable_warnings()
http = urllib3.PoolManager(cert_reqs='CERT_NONE', timeout=urllib3.Timeout(connect=10.0, read=300.0))
t0 = time.time()
try:
    r = http.request('GET', "https://${h}:${p}${path}", retries=False)
    print(f"[PASS][${name}][HTTPS-LONG] py status={r.status} bytes={len(r.data)} elapsed={time.time()-t0:.2f}s")
except Exception as e:
    print(f"[FAIL][${name}][HTTPS-LONG] py {type(e).__name__} after {time.time()-t0:.2f}s: {e}")
PYEOF
      """
      break
    default:
      script = "echo '[SKIP][${name}][${method}] unknown method'"
  }
  sh(label: "[${name}][${method}]", script: script)
}

// ============================================================================
// WINDOWS PROBES (PowerShell)
// ============================================================================
def probeWindows(String method, Map t) {
  def h = t.host, p = t.port, path = t.path, name = t.name
  def script
  switch (method) {
    case 'DNS':
      script = """
        \$ErrorActionPreference='Continue'
        Write-Host "[${name}][DNS] Resolve-DnsName ${h}"
        try {
          \$r = Resolve-DnsName -Name '${h}' -Type A -DnsOnly -ErrorAction Stop
          \$r | Format-Table Name,Type,IPAddress -AutoSize | Out-String | Write-Host
          Write-Host "[PASS][${name}][DNS]"
        } catch { Write-Host "[FAIL][${name}][DNS] \$(\$_.Exception.Message)" }
      """
      break
    case 'TCP':
      script = """
        \$sw=[Diagnostics.Stopwatch]::StartNew()
        try {
          \$r = Test-NetConnection -ComputerName '${h}' -Port ${p} -InformationLevel Detailed -WarningAction SilentlyContinue
          \$sw.Stop()
          Write-Host "[${name}][TCP] TcpTestSucceeded=\$(\$r.TcpTestSucceeded) RemoteAddress=\$(\$r.RemoteAddress) PingSucceeded=\$(\$r.PingSucceeded) Elapsed=\$([math]::Round(\$sw.Elapsed.TotalSeconds,2))s"
          if (\$r.TcpTestSucceeded) { Write-Host "[PASS][${name}][TCP]" } else { Write-Host "[FAIL][${name}][TCP] tcp not open" }
        } catch { \$sw.Stop(); Write-Host "[FAIL][${name}][TCP] elapsed=\$([math]::Round(\$sw.Elapsed.TotalSeconds,2))s err=\$(\$_.Exception.Message)" }
      """
      break
    case 'TLS':
      script = """
        try {
          \$sw=[Diagnostics.Stopwatch]::StartNew()
          \$tcp = New-Object System.Net.Sockets.TcpClient
          \$tcp.SendTimeout=15000; \$tcp.ReceiveTimeout=15000
          \$tcp.Connect('${h}', ${p})
          \$cb = { param(\$s,\$c,\$ch,\$se) return \$true } -as [System.Net.Security.RemoteCertificateValidationCallback]
          \$ssl = New-Object System.Net.Security.SslStream(\$tcp.GetStream(), \$false, \$cb)
          \$ssl.AuthenticateAsClient('${h}')
          \$cert = New-Object System.Security.Cryptography.X509Certificates.X509Certificate2 \$ssl.RemoteCertificate
          Write-Host "[${name}][TLS] Subject=\$(\$cert.Subject) Issuer=\$(\$cert.Issuer) NotAfter=\$(\$cert.NotAfter) Proto=\$(\$ssl.SslProtocol) Cipher=\$(\$ssl.CipherAlgorithm)/\$(\$ssl.CipherStrength)bit"
          \$sw.Stop(); Write-Host "[PASS][${name}][TLS] elapsed=\$([math]::Round(\$sw.Elapsed.TotalSeconds,2))s"
          \$ssl.Close(); \$tcp.Close()
        } catch { \$sw.Stop(); Write-Host "[FAIL][${name}][TLS] elapsed=\$([math]::Round(\$sw.Elapsed.TotalSeconds,2))s err=\$(\$_.Exception.Message)" }
      """
      break
    case 'HTTPS':
      script = """
        [System.Net.ServicePointManager]::ServerCertificateValidationCallback = { \$true }
        [System.Net.ServicePointManager]::SecurityProtocol = [System.Net.SecurityProtocolType]::Tls12 -bor [System.Net.SecurityProtocolType]::Tls11 -bor [System.Net.SecurityProtocolType]::Tls
        \$sw=[Diagnostics.Stopwatch]::StartNew()
        try {
          \$r = Invoke-WebRequest -Uri 'https://${h}:${p}${path}' -TimeoutSec 60 -UseBasicParsing -ErrorAction Stop
          \$sw.Stop()
          Write-Host "[PASS][${name}][HTTPS] status=\$(\$r.StatusCode) bytes=\$(\$r.RawContentLength) elapsed=\$([math]::Round(\$sw.Elapsed.TotalSeconds,2))s"
        } catch {
          \$sw.Stop()
          \$msg = if (\$_.Exception.Response) { "status=\$([int]\$_.Exception.Response.StatusCode) msg=\$(\$_.Exception.Message)" } else { "err=\$(\$_.Exception.Message)" }
          Write-Host "[FAIL][${name}][HTTPS] elapsed=\$([math]::Round(\$sw.Elapsed.TotalSeconds,2))s \$msg"
        }
      """
      break
    case 'HTTPS-LONG':
      script = """
        [System.Net.ServicePointManager]::ServerCertificateValidationCallback = { \$true }
        [System.Net.ServicePointManager]::SecurityProtocol = [System.Net.SecurityProtocolType]::Tls12 -bor [System.Net.SecurityProtocolType]::Tls11 -bor [System.Net.SecurityProtocolType]::Tls
        \$sw=[Diagnostics.Stopwatch]::StartNew()
        try {
          \$r = Invoke-WebRequest -Uri 'https://${h}:${p}${path}' -TimeoutSec 300 -UseBasicParsing -ErrorAction Stop
          \$sw.Stop()
          Write-Host "[PASS][${name}][HTTPS-LONG] status=\$(\$r.StatusCode) bytes=\$(\$r.RawContentLength) elapsed=\$([math]::Round(\$sw.Elapsed.TotalSeconds,2))s"
        } catch {
          \$sw.Stop()
          Write-Host "[FAIL][${name}][HTTPS-LONG] elapsed=\$([math]::Round(\$sw.Elapsed.TotalSeconds,2))s err=\$(\$_.Exception.Message)"
        }
      """
      break
    default:
      script = "Write-Host '[SKIP][${name}][${method}] unknown method'"
  }
  powershell(label: "[${name}][${method}]", script: script)
}
