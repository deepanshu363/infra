"""
Merge the 6 new HTML sections into the existing primer HTML.

Insertion plan:
  - After existing #pki section, insert #signing-cave-paintings-to-kernel-modules + #certificates-anatomy
  - REPLACE existing #pkcs + #hsm sections with the new consolidated #hsms-pkcs11-fortanix
  - After that, insert #server-client-browser
  - Before existing #walk section, insert #full-flow
  - REPLACE existing #cheatsheet section with #linux-commands
  - Update the TOC on the left to reflect new anchors + section titles
"""
import json, re, sys, os

WF_OUT   = r'C:\Users\DEEPAN~1\AppData\Local\Temp\claude\c--Users-DeepanshuAggarwal-jarvis\20857c4e-268c-4e09-bf8d-7f9d0e0a1c4a\tasks\w34vl7kuk.output'
PRIMER   = r'c:\Users\DeepanshuAggarwal\jarvis\reports\deepanshu-network-devops-primer.html'
OUT      = PRIMER  # in place

with open(WF_OUT, 'r', encoding='utf-8') as f:
    data = json.load(f)
sections_raw = data['result']['sections']

# Map by label (from the workflow order): 0=signing, 1=certs, 2=hsm, 3=server-client-browser, 4=full-flow, 5=cheatsheet
sec = {
    'signing':      sections_raw[0]['section_html'],
    'certs':        sections_raw[1]['section_html'],
    'hsm':          sections_raw[2]['section_html'],
    'serverclient': sections_raw[3]['section_html'],
    'flow':         sections_raw[4]['section_html'],
    'commands':     sections_raw[5]['section_html'],
}

# Sanity check each starts with <h2 id=
for k, v in sec.items():
    if not v.lstrip().startswith('<h2'):
        print(f'WARNING: section {k} does not start with h2:', repr(v[:120]), file=sys.stderr)

with open(PRIMER, 'r', encoding='utf-8') as f:
    html = f.read()

# ---------- helpers ----------

def find_section_bounds(html, section_id):
    """Return (start_index, end_index) of the <h2 id="section_id"> ... up to next <h2 or </main>."""
    pat = re.compile(r'<h2\s+id="' + re.escape(section_id) + r'"', re.IGNORECASE)
    m = pat.search(html)
    if not m:
        raise RuntimeError(f'section id={section_id} not found in primer')
    start = m.start()
    # find next <h2 or the closing </main>
    end_pat = re.compile(r'(<h2\s+id=")|(</main>)', re.IGNORECASE)
    m2 = end_pat.search(html, start + 5)
    if not m2:
        raise RuntimeError(f'no section-terminator found after {section_id}')
    return start, m2.start()

def replace_section(html, section_id, new_html):
    s, e = find_section_bounds(html, section_id)
    return html[:s] + new_html.strip() + '\n\n' + html[e:]

def insert_after_section(html, section_id, new_html):
    _, e = find_section_bounds(html, section_id)
    return html[:e] + new_html.strip() + '\n\n' + html[e:]

def insert_before_section(html, section_id, new_html):
    s, _ = find_section_bounds(html, section_id)
    return html[:s] + new_html.strip() + '\n\n' + html[s:]

# ---------- do the merges ----------

# 1. REPLACE #cheatsheet with new #linux-commands (put this first so anchors don't shift under us)
html = replace_section(html, 'cheatsheet', sec['commands'])

# 2. REPLACE #hsm section with new #hsms-pkcs11-fortanix
html = replace_section(html, 'hsm', sec['hsm'])

# 3. REPLACE #pkcs section with #certificates-anatomy (since new hsm section subsumes pkcs content)
html = replace_section(html, 'pkcs', sec['certs'])

# 4. INSERT #signing before #pki  (new signing story sits between "how trust works" and "certs deep")
#    Actually we want it AFTER #pki so PKI intro grounds the reader first.
html = insert_after_section(html, 'pki', sec['signing'])

# 5. INSERT #server-client-browser AFTER #hsms-pkcs11-fortanix
html = insert_after_section(html, 'hsms-pkcs11-fortanix', sec['serverclient'])

# 6. INSERT #full-flow BEFORE #walk (the "story rewalked" section)
html = insert_before_section(html, 'walk', sec['flow'])

# ---------- update the TOC ----------

new_toc = '''<nav class="toc">
  <h2>Prologue</h2>
  <a href="#opening">The 500 that started it all</a>

  <h2>Linux foundations</h2>
  <a href="#filesystem">The filesystem is a house</a>
  <a href="#users">Users, groups, and root</a>
  <a href="#permissions">Permissions (rwx)</a>
  <a href="#commands">Every command we used</a>

  <h2>Networking from zero</h2>
  <a href="#ip">IP addresses</a>
  <a href="#dns">DNS: the phone book</a>
  <a href="#ports">Ports</a>
  <a href="#tcp">TCP: reliable pipes</a>
  <a href="#http">HTTP</a>
  <a href="#status">HTTP status codes</a>

  <h2>Trust &amp; crypto</h2>
  <a href="#tls">TLS &amp; the handshake we watched</a>
  <a href="#mtls">Mutual TLS</a>
  <a href="#pki">PKI: how trust works</a>
  <a href="#signing-cave-paintings-to-kernel-modules">Signing: cave paintings to kernel modules</a>
  <a href="#certificates-anatomy">Certificates: the gory anatomy</a>
  <a href="#hsms-pkcs11-fortanix">HSMs, PKCS#11 &amp; Fortanix</a>
  <a href="#server-client-browser">Server / client / browser code</a>

  <h2>Putting it together</h2>
  <a href="#full-flow">End-to-end: mouse to signed .ko</a>
  <a href="#walk">Following the trail</a>
  <a href="#mindset">The debugging mindset</a>
  <a href="#principles">DevOps principles it taught</a>

  <h2>Reference</h2>
  <a href="#linux-commands">Every Linux command</a>
  <a href="#glossary">Glossary</a>
</nav>'''

html = re.sub(r'<nav class="toc">.*?</nav>', new_toc, html, count=1, flags=re.DOTALL)

# ---------- write ----------

with open(OUT, 'w', encoding='utf-8') as f:
    f.write(html)

print(f'Merged. Final size: {len(html):,} chars ({len(html.splitlines()):,} lines).')
