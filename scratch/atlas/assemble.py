"""Assemble the Orbit atlas from chapter fragments into one HTML page."""
import html
import re
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
OUT = HERE / "orbit-atlas.html"
GLOSSARY_MD = Path("C:/Users/DeepanshuAggarwal/jarvis/.claude/knowledge/glossary.md")
ORDER = ["overview", "radar", "jenkins", "pipeline", "provisioning", "nodes", "kubernetes", "scaling", "ansible", "lifecycle", "flows",
         "credentials", "operations", "quality", "interview"]

SECTION_RE = re.compile(r'<section class="chapter" id="([a-z0-9-]+)">.*?</section>', re.S)


def load_sections():
    found = {}
    for f in sorted(HERE.glob("ch-*.html")):
        text = f.read_text(encoding="utf-8")
        for m in SECTION_RE.finditer(text):
            found[m.group(1)] = m.group(0)
    missing = [c for c in ORDER if c not in found]
    return found, missing


def renumber(sec: str, n: int) -> str:
    return re.sub(r'<p class="eyebrow">\s*Chapter\s*\d+\s*</p>', f'<p class="eyebrow">Chapter {n}</p>', sec, count=1)


def strip_tags(s: str) -> str:
    return html.unescape(re.sub(r"<[^>]+>", "", s)).strip()


def md_inline(s: str) -> str:
    s = html.escape(s, quote=False)
    s = re.sub(r"\[\[([^\]|#]+)(?:#[^\]]*)?\]\]", r"\1", s)
    s = re.sub(r"\[([^\]]+)\]\([^)]+\)", r"\1", s)
    s = re.sub(r"\*\*([^*]+)\*\*", r"<strong>\1</strong>", s)
    s = re.sub(r"`([^`]+)`", r"<code>\1</code>", s)
    return s


def glossary_section(n: int) -> str:
    rows, seen = [], set()
    for line in GLOSSARY_MD.read_text(encoding="utf-8").splitlines():
        if not line.startswith("| **") and not line.startswith("| `") and not line.startswith("| ["):
            continue
        cells = [c.strip() for c in line.strip().strip("|").split("|")]
        if len(cells) < 3:
            continue
        term, kind, definition = cells[0], cells[1], "|".join(cells[2:])
        key = strip_tags(md_inline(term)).lower()
        if key in seen:
            continue
        # Drop entries that only make sense inside the QA team's tooling.
        if term.startswith("**/") or "State dir" in term or "Deepanshu" in definition and kind == "Jira project":
            continue
        seen.add(key)
        rows.append((key, md_inline(term), md_inline(kind), md_inline(definition)))
    rows.sort(key=lambda r: r[0].lstrip("[`/:"))
    items = "\n".join(
        f'    <dt>{t} <span class="kind">{k}</span></dt><dd>{d}</dd>' for _, t, k, d in rows)
    return f'''<section class="chapter" id="glossary">
  <header class="chapter-head">
    <p class="eyebrow">Appendix</p>
    <h2>Glossary</h2>
    <p class="lede">{len(rows)} Orbit terms, abbreviations and proper nouns, in alphabetical order.</p>
  </header>
  <dl class="terms glossary">
{items}
  </dl>
</section>'''


def toc(sections):
    out = []
    for sec in sections:
        sid = re.search(r'id="([a-z0-9-]+)"', sec).group(1)
        eyebrow = strip_tags(re.search(r'<p class="eyebrow">(.*?)</p>', sec, re.S).group(1))
        title = strip_tags(re.search(r"<h2[^>]*>(.*?)</h2>", sec, re.S).group(1))
        subs = re.findall(r'<h3 id="([^"]+)"[^>]*>(.*?)</h3>', sec, re.S)
        num = eyebrow.replace("Chapter ", "") if eyebrow.startswith("Chapter") else "A"
        sub_html = ""
        if subs:
            sub_html = "<ul>" + "".join(
                f'<li><a href="#{i}">{html.escape(strip_tags(t))}</a></li>' for i, t in subs) + "</ul>"
        out.append(f'<li data-chapter="{sid}"><a class="toc-ch" href="#{sid}"><span class="toc-n">{num}</span>'
                   f'<span>{html.escape(title)}</span></a>{sub_html}</li>')
    return "\n".join(out)


def main():
    found, missing = load_sections()
    if missing and "--allow-missing" not in sys.argv:
        sys.exit(f"missing chapters: {missing}")
    sections = []
    n = 0
    for cid in ORDER:
        if cid in found:
            n += 1
            sections.append(renumber(found[cid], n))
    sections.append(glossary_section(n + 1))
    body = "\n\n".join(sections)
    n_fig = body.count('<figure class="diagram"')
    words = len(re.sub(r"<[^>]+>", " ", body).split())
    page = (HERE / "shell.html").read_text(encoding="utf-8")
    page = (page.replace("{{TOC}}", toc(sections))
                .replace("{{BODY}}", body)
                .replace("{{N_CHAPTERS}}", str(n))
                .replace("{{N_FIGURES}}", str(n_fig))
                .replace("{{N_WORDS}}", f"{round(words, -3):,}"))
    OUT.write_text(page, encoding="utf-8")
    print(f"wrote {OUT.name}: {n} chapters, {n_fig} diagrams, ~{words} words, {OUT.stat().st_size // 1024} KB"
          + (f", MISSING {missing}" if missing else ""))


if __name__ == "__main__":
    main()
