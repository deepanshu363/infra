"""Render chapters to PNG tiles with headless Chrome: python render.py radar credentials ..."""
import re, subprocess, sys
from pathlib import Path
from PIL import Image
HERE=Path(__file__).resolve().parent; S=HERE/"shots"; S.mkdir(exist_ok=True)
CHROME=r"C:/Program Files/Google/Chrome/Application/chrome.exe"
shell=(HERE/"shell.html").read_text(encoding="utf-8")
secs={}
for f in HERE.glob("ch-*.html"):
    for m in re.finditer(r'<section class="chapter" id="([a-z0-9-]+)">.*?</section>', f.read_text(encoding="utf-8"), re.S): secs[m.group(1)]=m.group(0)
width=int(next((a.split("=")[1] for a in sys.argv if a.startswith("--w=")), "1400"))
for cid in [a for a in sys.argv[1:] if not a.startswith("--")]:
    page=shell.replace("{{TOC}}","").replace("{{BODY}}",secs[cid]).replace("{{N_CHAPTERS}}","-").replace("{{N_FIGURES}}","-").replace("{{N_WORDS}}","-")
    page=page.replace('<header class="hero">','<header class="hero" hidden>')
    hp=S/f"{cid}.html"; hp.write_text("<!doctype html><meta charset=utf-8>"+page, encoding="utf-8")
    png=S/f"{cid}-{width}.png"
    subprocess.run([CHROME,"--headless=new","--disable-gpu","--hide-scrollbars",f"--window-size={width},60000",f"--screenshot={png}",hp.as_uri()],capture_output=True,timeout=180)
    im=Image.open(png).convert("RGB"); w,h=im.size; px=im.load(); bg=px[w-3,h-3]; last=h-1
    while last>0 and all(px[x,last]==bg for x in range(0,w,25)): last-=1
    for old in S.glob(f"{cid}-{width}_*.png"): old.unlink()
    n=0
    for top in range(0,last,2600):
        im.crop((0,top,w,min(top+2600,last+10))).save(S/f"{cid}-{width}_{n:02d}.png"); n+=1
    print(cid, "height", last, "tiles", n)
