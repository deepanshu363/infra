import re, sys
from html.parser import HTMLParser
from pathlib import Path
KNOWN = set("""section header p h2 h3 h4 ul ol li code span strong em b i a div table thead tbody tr th td pre aside dl dt dd figure figcaption svg defs marker path rect line polyline polygon text tspan g circle ellipse br hr sup sub small title kbd abbr mark wbr""".split())
VOID = {"br","hr","wbr","path","rect","line","polyline","polygon","circle","ellipse"}
class P(HTMLParser):
    def __init__(s, f): super().__init__(convert_charrefs=False); s.f=f; s.st=[]; s.issues=[]
    def handle_starttag(s, t, a):
        if t not in KNOWN: s.issues.append(f"unknown tag <{t}> line {s.getpos()[0]}")
        if t not in VOID: s.st.append((t, s.getpos()[0]))
    def handle_startendtag(s, t, a):
        if t not in KNOWN: s.issues.append(f"unknown tag <{t}/> line {s.getpos()[0]}")
    def handle_endtag(s, t):
        if t in VOID: return
        if not s.st: s.issues.append(f"stray </{t}> line {s.getpos()[0]}"); return
        if s.st[-1][0]==t: s.st.pop(); return
        names=[x[0] for x in s.st]
        if t in names:
            while s.st and s.st[-1][0]!=t:
                o=s.st.pop(); s.issues.append(f"unclosed <{o[0]}> from line {o[1]} (closed by </{t}> line {s.getpos()[0]})")
            s.st.pop()
        else: s.issues.append(f"stray </{t}> line {s.getpos()[0]}")
import sys
HERE=Path(__file__).resolve().parent
files=[Path(a) if Path(a).is_absolute() else HERE/a for a in sys.argv[1:]] or sorted(HERE.glob("ch-*.html"))
for f in files:
    src=f.read_text(encoding="utf-8")
    p=P(f.name); p.feed(src)
    iss=p.issues+[f"unclosed <{t}> from line {l}" for t,l in p.st]
    iss+= [f"double-escaped '{m}' line {src[:i].count(chr(10))+1}" for m,i in [(m.group(0),m.start()) for m in re.finditer(r'&amp;(lt|gt|amp|quot);', src)]]
    iss+= [f"bare & line {src[:m.start()].count(chr(10))+1}: {src[m.start():m.start()+15]!r}" for m in re.finditer(r'&(?!(lt|gt|amp|quot|apos|nbsp|#\d+|#x[0-9a-fA-F]+|[a-zA-Z]+);)', src)]
    # svg bounds
    for sm in re.finditer(r'<svg viewBox="0 0 (\d+) (\d+)"(.*?)</svg>', src, re.S):
        W,H=int(sm.group(1)),int(sm.group(2))
        for tm in re.finditer(r'<text[^>]*x="([\d.]+)"[^>]*y="([\d.]+)"[^>]*>([^<]*)', sm.group(3)):
            x,y,t=float(tm.group(1)),float(tm.group(2)),tm.group(3)
            anchor='middle' if 'text-anchor="middle"' in tm.group(0) else ('end' if 'text-anchor="end"' in tm.group(0) else 'start')
            w=len(t)*6.6
            x0 = x-w/2 if anchor=='middle' else (x-w if anchor=='end' else x)
            if y>H or y<8 or x0<0 or x0+w>W+2: iss.append(f"svg text out of bounds ({W}x{H}) '{t[:30]}' at {x},{y}")
    print(f"== {f.name}: {len(iss)} issues"); [print("  ",i) for i in iss[:40]]
