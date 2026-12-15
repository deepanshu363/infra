// ============================================================================
// Diagnostic Jenkinsfile — deep probes of signing servers + Radar from rhel81_latest
//
// Targets updated from Radar Build Configuration values:
//   FS_LINUX_SIGNING_SERVER   = linux-fastsigningsvr.corp.entsec.com
//   FS_MAC_SIGNING_SERVER     = mac-fastsigningsvr.corp.entsec.com
//   FS_WINDOWS_SIGNING_SERVER = fastsigningsvr.corp.entsec.com
//   Radar (PROD)              = radar.orbit.corp.entsec.com:8080
//
// GOAL: prove where the connection is being dropped for the signing subnet.
// Previous probe showed DNS ok, TCP timeout — that's a silent packet drop
// somewhere between the build node and 10.37.115.0/24. These new tests
// tell us EXACTLY where the drop happens:
//   - ip route get <ip>        : what interface/gateway the OS picks
//   - tcptraceroute            : which hop drops the SYN
//   - mtr                      : per-hop packet loss
//   - tcpdump                  : did the SYN even leave the box? did anything come back?
//   - nc -zv                   : clean TCP probe with no HTTP noise
//   - direct-IP connect        : rules out DNS entirely
//   - iptables -L / nft list   : local firewall on the build node
//   - proxy env dump           : is a proxy secretly hijacking us?
//
// USAGE: paste as Pipeline script into a scratch job on the target Jenkins.
// SAFETY: pure network probes, no writes. Safe on QA and PROD.
// ============================================================================

env.BUILDVERSION   = '0.0.0'
env.DEBUGLEVEL     = 4
env.ORBIT_TEST_JOB = true

// PROD signing servers (per Radar Build Configuration screenshot)
def TARGETS = [
  [name: 'Radar-PROD',       host: 'radar.orbit.corp.entsec.com',            port: 8080, path: '/v1/api/Signing/Config?Type=linux_kernel_sign&Config=CURRENT'],
  [name: 'LinuxSign-4567',   host: 'linux-fastsigningsvr.corp.entsec.com',   port: 4567, path: '/'],
  [name: 'LinuxSign-443',    host: 'linux-fastsigningsvr.corp.entsec.com',   port: 443,  path: '/'],
  [name: 'MacSign-4567',     host: 'mac-fastsigningsvr.corp.entsec.com',     port: 4567, path: '/'],
  [name: 'MacSign-443',      host: 'mac-fastsigningsvr.corp.entsec.com',     port: 443,  path: '/'],
  [name: 'WinSign-443',      host: 'fastsigningsvr.corp.entsec.com',         port: 443,  path: '/'],
  [name: 'WinSign-4567',     host: 'fastsigningsvr.corp.entsec.com',         port: 4567, path: '/'],
]

node('rhel81_latest') {
  timeout(time: 1, unit: 'HOURS') {
    stage('setup')          { setupInfo() }
    stage('local network')  { localNetworkInfo() }
    stage('DNS')            { TARGETS.each { safeProbe('DNS',        it) } }
    stage('TCP')            { TARGETS.each { safeProbe('TCP',        it) } }
    stage('direct-IP TCP')  { TARGETS.each { safeProbe('DIRECT-IP',  it) } }
    stage('routing')        { TARGETS.each { safeProbe('ROUTE',      it) } }
    stage('traceroute')     { TARGETS.each { safeProbe('TRACE',      it) } }
    stage('mtr')            { TARGETS.each { safeProbe('MTR',        it) } }
    stage('tcpdump capture'){ TARGETS.each { safeProbe('PCAP',       it) } }
    stage('nc probe')       { TARGETS.each { safeProbe('NC',         it) } }
    stage('TLS')            { TARGETS.each { safeProbe('TLS',        it) } }
    stage('HTTPS')          { TARGETS.each { safeProbe('HTTPS',      it) } }
    stage('HTTPS-long')     {
      TARGETS.findAll { it.name.startsWith('Radar') }.each { safeProbe('HTTPS-LONG', it) }
    }
    stage('summary')        { printSummary() }
  }
}

// ============================================================================
def safeProbe(String method, Map t) {
  try {
    probeLinux(method, t)
  } catch (err) {
    echo "[FAIL][${t.name}][${method}] jenkins-caught: ${err}"
  }
}

// ============================================================================
def setupInfo() {
  sh(label: 'setup', script: '''#!/bin/bash
    set +e
    echo "=========================================================="
    echo "PROBE START: $(date -u +'%Y-%m-%dT%H:%M:%SZ')"
    echo "Host        : $(uname -n)"
    echo "User        : $(whoami)"
    echo "OS          : $(uname -a)"
    echo "Kernel      : $(uname -r)"
    echo "Working dir : $(pwd)"
    echo "----------------------------------------------------------"
    echo "Tool presence (missing tools will be worked around):"
    for t in curl openssl nc python3 getent bc timeout dig nslookup \
             traceroute tcptraceroute mtr tcpdump nmap ip ss iptables ping host awk; do
      p=$(command -v "$t" 2>/dev/null)
      [ -n "$p" ] && echo "  [OK]      $t = $p" || echo "  [MISSING] $t"
    done
    echo "=========================================================="
  ''')
}

def localNetworkInfo() {
  sh(label: 'local network state', script: '''#!/bin/bash
    set +e
    echo "########## Interfaces (ip -o -4 addr) ##########"
    ip -o -4 addr show 2>/dev/null || echo "ip cmd missing"

    echo "########## Routing table (ip route) ##########"
    ip route 2>/dev/null || cat /proc/net/route

    echo "########## DNS resolver (/etc/resolv.conf) ##########"
    cat /etc/resolv.conf 2>/dev/null || echo "no /etc/resolv.conf"

    echo "########## /etc/hosts ##########"
    cat /etc/hosts 2>/dev/null | head -50

    echo "########## Proxy env vars (should be EMPTY inside pod normally) ##########"
    env | grep -Ei 'proxy|HTTP_|HTTPS_|no_proxy' || echo "  (no proxy env vars set)"

    echo "########## Local firewall (iptables) ##########"
    iptables -L -n -v 2>/dev/null | head -80 || echo "iptables not accessible from this container"

    echo "########## Local firewall (nft) ##########"
    nft list ruleset 2>/dev/null | head -60 || echo "nft not accessible"

    echo "########## Kernel TCP knobs ##########"
    for k in net.ipv4.tcp_syn_retries net.ipv4.tcp_synack_retries net.ipv4.tcp_retries2 net.ipv4.ip_forward; do
      v=$(sysctl -n $k 2>/dev/null)
      [ -n "$v" ] && echo "  $k = $v"
    done

    echo "########## Established sockets (ss -tan | head) ##########"
    ss -tan 2>/dev/null | head -20 || echo "ss unavailable"
  ''')
}

// ============================================================================
def probeLinux(String method, Map t) {
  def h = t.host, p = t.port, path = t.path, name = t.name
  def script
  switch (method) {
    // ------------------------------------------------------------------------
    case 'DNS':
      script = """#!/bin/bash
        set +e
        echo "----- [${name}] DNS -----"
        echo "target = ${h}"
        # getent uses NSS = same path as libc / python / curl
        getent hosts ${h}
        RC=\$?
        # python fallback (works on minimal containers)
        python3 -c "
import socket
try:
    infos = socket.getaddrinfo('${h}', ${p}, socket.AF_UNSPEC, socket.SOCK_STREAM)
    for family, _, _, _, addr in infos:
        print(f'  addr {family.name}: {addr}')
except Exception as e:
    print(f'  ERROR: {e}')
"
        if [ \$RC -eq 0 ]; then echo "[PASS][${name}][DNS]"; else echo "[FAIL][${name}][DNS] rc=\$RC"; fi
      """
      break

    // ------------------------------------------------------------------------
    case 'TCP':
      script = """#!/bin/bash
        set +e
        echo "----- [${name}] TCP -----"
        python3 - <<PYEOF
import socket, time
s = socket.socket(); s.settimeout(10); t0 = time.time()
try:
    s.connect(('${h}', ${p}))
    print(f'[PASS][${name}][TCP] connected in {time.time()-t0:.2f}s')
    print(f'  local  = {s.getsockname()}')
    print(f'  remote = {s.getpeername()}')
except Exception as e:
    print(f'[FAIL][${name}][TCP] {type(e).__name__} after {time.time()-t0:.2f}s: {e}')
finally:
    s.close()
PYEOF
      """
      break

    // ------------------------------------------------------------------------
    case 'DIRECT-IP':
      // Skip DNS entirely — resolve once, then connect to the IP directly.
      // If DNS-resolve-then-connect works but this doesn't, DNS is fine and
      // it's a routing/firewall issue. If both fail the same way — same story.
      script = """#!/bin/bash
        set +e
        IP=\$(getent hosts ${h} | awk '{print \$1; exit}')
        echo "----- [${name}] DIRECT-IP (bypass DNS) -----"
        if [ -z "\$IP" ]; then
          echo "[SKIP][${name}][DIRECT-IP] no IP for ${h}"
          exit 0
        fi
        echo "resolved once: ${h} -> \$IP; now connecting to raw IP"
        python3 - <<PYEOF
import socket, time
s = socket.socket(); s.settimeout(10); t0 = time.time()
try:
    s.connect(('${IP}'.strip() or None, ${p}))
    print(f'[PASS][${name}][DIRECT-IP] connected in {time.time()-t0:.2f}s')
except Exception as e:
    print(f'[FAIL][${name}][DIRECT-IP] {type(e).__name__} after {time.time()-t0:.2f}s: {e}')
finally:
    s.close()
PYEOF
      """
      // Note: the python heredoc uses \$IP from the outer shell — pass via env instead
      script = """#!/bin/bash
        set +e
        IP=\$(getent hosts ${h} | awk '{print \$1; exit}')
        echo "----- [${name}] DIRECT-IP (bypass DNS) -----"
        if [ -z "\$IP" ]; then echo "[SKIP][${name}][DIRECT-IP] no IP for ${h}"; exit 0; fi
        echo "resolved: ${h} -> \$IP; now connecting to raw IP:${p}"
        HOSTIP="\$IP" PORT="${p}" NAME="${name}" python3 - <<'PYEOF'
import os, socket, time
ip, port, name = os.environ['HOSTIP'], int(os.environ['PORT']), os.environ['NAME']
s = socket.socket(); s.settimeout(10); t0 = time.time()
try:
    s.connect((ip, port))
    print(f'[PASS][{name}][DIRECT-IP] connected to {ip}:{port} in {time.time()-t0:.2f}s')
except Exception as e:
    print(f'[FAIL][{name}][DIRECT-IP] {type(e).__name__} after {time.time()-t0:.2f}s: {e}')
finally:
    s.close()
PYEOF
      """
      break

    // ------------------------------------------------------------------------
    case 'ROUTE':
      script = """#!/bin/bash
        set +e
        echo "----- [${name}] ROUTE -----"
        IP=\$(getent hosts ${h} | awk '{print \$1; exit}')
        [ -z "\$IP" ] && { echo "[SKIP][${name}][ROUTE] no IP"; exit 0; }
        echo "target: ${h} -> \$IP:${p}"
        echo "> ip route get \$IP"
        ip route get \$IP 2>&1 || echo "ip cmd missing"
        echo "> ip -o -4 route | grep -E '(default|via)'"
        ip -o -4 route 2>/dev/null | grep -E 'default|via' || true
      """
      break

    // ------------------------------------------------------------------------
    case 'TRACE':
      script = """#!/bin/bash
        set +e
        echo "----- [${name}] TRACE (TCP traceroute to port ${p}) -----"
        IP=\$(getent hosts ${h} | awk '{print \$1; exit}')
        [ -z "\$IP" ] && { echo "[SKIP][${name}][TRACE] no IP"; exit 0; }
        # Prefer tcptraceroute (uses SYN, more accurate than UDP for our case).
        if command -v tcptraceroute >/dev/null 2>&1; then
          echo "> tcptraceroute -n -w 3 -q 1 \$IP ${p}"
          timeout 60 tcptraceroute -n -w 3 -q 1 \$IP ${p} 2>&1 | head -40
        elif command -v traceroute >/dev/null 2>&1; then
          # traceroute -T requires root usually. Try, then fall back to UDP.
          echo "> traceroute -T -n -p ${p} -w 3 -q 1 \$IP  (TCP mode)"
          timeout 60 traceroute -T -n -p ${p} -w 3 -q 1 \$IP 2>&1 | head -40
          echo "> traceroute -n -w 3 -q 1 \$IP  (UDP fallback)"
          timeout 60 traceroute -n -w 3 -q 1 \$IP 2>&1 | head -40
        else
          # Pure-python TCP traceroute using TTL-limited SYNs (best-effort — may need root)
          echo "no traceroute installed; python TTL probe"
          HOSTIP="\$IP" PORT="${p}" python3 - <<'PYEOF'
import os, socket, struct
ip, port = os.environ['HOSTIP'], int(os.environ['PORT'])
for ttl in range(1, 20):
    s = socket.socket(socket.AF_INET, socket.SOCK_STREAM)
    s.setsockopt(socket.IPPROTO_IP, socket.IP_TTL, ttl)
    s.settimeout(2)
    try:
        s.connect((ip, port)); print(f'hop {ttl}: {ip} REACHED'); s.close(); break
    except socket.timeout:
        print(f'hop {ttl}: * (timeout)')
    except OSError as e:
        # errno 113 = No route to host (returned by intermediate ICMP TTL-exceeded)
        print(f'hop {ttl}: OSError errno={e.errno} {e.strerror}')
    finally:
        try: s.close()
        except: pass
PYEOF
        fi
      """
      break

    // ------------------------------------------------------------------------
    case 'MTR':
      script = """#!/bin/bash
        set +e
        echo "----- [${name}] MTR (per-hop loss + latency) -----"
        IP=\$(getent hosts ${h} | awk '{print \$1; exit}')
        [ -z "\$IP" ] && { echo "[SKIP][${name}][MTR] no IP"; exit 0; }
        if command -v mtr >/dev/null 2>&1; then
          echo "> mtr -T -P ${p} -c 5 -r -n \$IP"
          timeout 45 mtr -T -P ${p} -c 5 -r -n \$IP 2>&1 | head -30 || \
            timeout 45 mtr -c 5 -r -n \$IP 2>&1 | head -30
        else
          echo "[SKIP] mtr not installed"
        fi
      """
      break

    // ------------------------------------------------------------------------
    case 'PCAP':
      // The smoking-gun test. Start tcpdump in background filtering for this
      // dest, try one connect, kill tcpdump, print the packets.
      // - Outbound SYN + no reply       -> silent drop somewhere on the path (firewall)
      // - Outbound SYN + inbound RST    -> local firewall or destination refuses
      // - Outbound SYN + inbound ICMP   -> unreachable / TTL-exceeded from an intermediate
      // - No outbound SYN at all        -> local iptables OUTPUT rule blocked us
      script = """#!/bin/bash
        set +e
        echo "----- [${name}] PCAP (tcpdump around one connect attempt) -----"
        IP=\$(getent hosts ${h} | awk '{print \$1; exit}')
        [ -z "\$IP" ] && { echo "[SKIP][${name}][PCAP] no IP"; exit 0; }
        if ! command -v tcpdump >/dev/null 2>&1; then
          echo "[SKIP] tcpdump not installed"
          exit 0
        fi
        LOG=/tmp/pcap-${name}.log
        rm -f \$LOG
        echo "starting tcpdump for host \$IP and (port ${p} or icmp) -c 40 (10s cap)"
        timeout 12 tcpdump -nn -i any -c 40 "(host \$IP and (port ${p} or icmp))" >\$LOG 2>&1 &
        TDPID=\$!
        sleep 1
        echo "attempting connect..."
        HOSTIP="\$IP" PORT="${p}" python3 -c "
import os, socket, time
s = socket.socket(); s.settimeout(8); t0=time.time()
try:
    s.connect((os.environ['HOSTIP'], int(os.environ['PORT'])))
    print(f'connect ok in {time.time()-t0:.2f}s')
except Exception as e:
    print(f'connect failed after {time.time()-t0:.2f}s: {e}')
finally:
    s.close()
"
        wait \$TDPID 2>/dev/null
        echo "----- captured packets -----"
        cat \$LOG
        # Quick interpretation
        SENT=\$(grep -c 'Flags \\[S\\]' \$LOG)
        RCV_SA=\$(grep -c 'Flags \\[S\\.\\]' \$LOG)
        RCV_R=\$(grep -c 'Flags \\[R' \$LOG)
        RCV_ICMP=\$(grep -c 'ICMP' \$LOG)
        echo "----- interpretation -----"
        echo "  outbound SYN packets   : \$SENT"
        echo "  inbound  SYN-ACK       : \$RCV_SA"
        echo "  inbound  RST           : \$RCV_R"
        echo "  inbound  ICMP          : \$RCV_ICMP"
        if [ \$SENT -eq 0 ]; then
          echo "  --> local iptables OUTPUT blocked our SYN (never left the box)"
        elif [ \$RCV_SA -gt 0 ]; then
          echo "  --> destination reachable, TCP handshake works"
        elif [ \$RCV_R -gt 0 ]; then
          echo "  --> destination sent RST (port closed or local firewall on dest)"
        elif [ \$RCV_ICMP -gt 0 ]; then
          echo "  --> got ICMP back (unreachable / TTL exceeded / admin-prohibited)"
        else
          echo "  --> SILENT DROP: SYN left the box, nothing came back. Path firewall drop."
        fi
      """
      break

    // ------------------------------------------------------------------------
    case 'NC':
      script = """#!/bin/bash
        set +e
        echo "----- [${name}] NC (netcat probe) -----"
        if command -v nc >/dev/null 2>&1; then
          echo "> nc -zvw 5 ${h} ${p}"
          timeout 8 nc -zvw 5 ${h} ${p} 2>&1
          RC=\$?
          [ \$RC -eq 0 ] && echo "[PASS][${name}][NC] rc=0" || echo "[FAIL][${name}][NC] rc=\$RC"
        else
          echo "[SKIP][${name}][NC] nc not installed"
        fi
      """
      break

    // ------------------------------------------------------------------------
    case 'TLS':
      script = """#!/bin/bash
        set +e
        echo "----- [${name}] TLS -----"
        if command -v openssl >/dev/null 2>&1; then
          echo "> timeout 15 openssl s_client -connect ${h}:${p} -servername ${h} -brief </dev/null"
          timeout 15 openssl s_client -connect ${h}:${p} -servername ${h} -brief </dev/null 2>&1 | head -25
          echo "> cert dates"
          timeout 15 openssl s_client -connect ${h}:${p} -servername ${h} </dev/null 2>/dev/null \\
            | openssl x509 -noout -subject -issuer -dates 2>&1 || true
        else
          echo "openssl missing; python ssl fallback"
          HOST="${h}" PORT="${p}" NAME="${name}" python3 - <<'PYEOF'
import os, ssl, socket, time
ctx = ssl.create_default_context(); ctx.check_hostname=False; ctx.verify_mode=ssl.CERT_NONE
h, p, n = os.environ['HOST'], int(os.environ['PORT']), os.environ['NAME']
t0 = time.time()
try:
    with socket.create_connection((h, p), timeout=15) as sock:
        with ctx.wrap_socket(sock, server_hostname=h) as ss:
            print(f'[PASS][{n}][TLS] cipher={ss.cipher()} proto={ss.version()} elapsed={time.time()-t0:.2f}s')
except Exception as e:
    print(f'[FAIL][{n}][TLS] {type(e).__name__} after {time.time()-t0:.2f}s: {e}')
PYEOF
        fi
      """
      break

    // ------------------------------------------------------------------------
    case 'HTTPS':
      script = """#!/bin/bash
        set +e
        URL="https://${h}:${p}${path}"
        echo "----- [${name}] HTTPS \$URL -----"
        if command -v curl >/dev/null 2>&1; then
          curl -sS -v -k --connect-timeout 10 --max-time 60 -o /dev/null \\
            -w 'CURL: HTTP=%{http_code} DNS=%{time_namelookup}s CONN=%{time_connect}s APPCONN=%{time_appconnect}s TOTAL=%{time_total}s SIZE=%{size_download}B\\n' \\
            "\$URL" 2>&1 | tail -50
          RC=\${PIPESTATUS[0]}
          [ \$RC -eq 0 ] && echo "[PASS][${name}][HTTPS] curl rc=0" || echo "[FAIL][${name}][HTTPS] curl rc=\$RC"
        fi
        HOST="${h}" PORT="${p}" PATH_S="${path}" NAME="${name}" python3 - <<'PYEOF'
import os, time, urllib3
urllib3.disable_warnings()
h, p, pa, n = os.environ['HOST'], os.environ['PORT'], os.environ['PATH_S'], os.environ['NAME']
http = urllib3.PoolManager(cert_reqs='CERT_NONE', timeout=urllib3.Timeout(connect=10.0, read=60.0))
t0 = time.time()
try:
    r = http.request('GET', f'https://{h}:{p}{pa}', retries=False)
    print(f'[PASS][{n}][HTTPS] py status={r.status} bytes={len(r.data)} elapsed={time.time()-t0:.2f}s')
except Exception as e:
    print(f'[FAIL][{n}][HTTPS] py {type(e).__name__} after {time.time()-t0:.2f}s: {e}')
PYEOF
      """
      break

    // ------------------------------------------------------------------------
    case 'HTTPS-LONG':
      script = """#!/bin/bash
        set +e
        URL="https://${h}:${p}${path}"
        echo "----- [${name}] HTTPS-LONG (5-min max) \$URL -----"
        if command -v curl >/dev/null 2>&1; then
          curl -sS -k --connect-timeout 10 --max-time 300 -o /dev/null \\
            -w 'CURL: HTTP=%{http_code} DNS=%{time_namelookup}s CONN=%{time_connect}s TOTAL=%{time_total}s\\n' "\$URL"
          RC=\$?
          [ \$RC -eq 0 ] && echo "[PASS][${name}][HTTPS-LONG]" || echo "[FAIL][${name}][HTTPS-LONG] rc=\$RC"
        fi
      """
      break

    default:
      script = "echo '[SKIP][${name}][${method}] unknown method'"
  }
  sh(label: "[${name}][${method}]", script: script)
}

// ============================================================================
def printSummary() {
  sh(label: 'summary', script: '''#!/bin/bash
    echo "=========================================================="
    echo "PROBE END: $(date -u +'%Y-%m-%dT%H:%M:%SZ')"
    echo ""
    echo "How to read the results above:"
    echo "  DNS PASS + TCP FAIL(timeout) + PCAP shows SYN out, nothing back"
    echo "    ==> SILENT DROP on the path. Firewall or route change blocking"
    echo "        this build subnet -> destination subnet. Ask netops."
    echo ""
    echo "  DNS PASS + TCP FAIL(refused) + PCAP shows SYN out, RST in"
    echo "    ==> Destination up but refusing. Service down on that port."
    echo ""
    echo "  DNS FAIL"
    echo "    ==> corp DNS record missing/broken. Ask DNS team."
    echo ""
    echo "  DNS PASS + TCP FAIL + PCAP shows NO SYN out"
    echo "    ==> LOCAL iptables/nft OUTPUT rule is blocking. Fix on this node."
    echo ""
    echo "  DNS PASS + TCP PASS + TLS FAIL"
    echo "    ==> handshake / cert problem. Not a network problem."
    echo ""
    echo "  DNS PASS + TCP PASS + TLS PASS + HTTPS 401/403/404"
    echo "    ==> reachable, credentials or URL wrong. Not a network problem."
    echo "=========================================================="
  ''')
}
