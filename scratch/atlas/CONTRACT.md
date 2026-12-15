# Orbit atlas: chapter fragment contract

You are writing one or more chapters of a single long HTML reference page: "Orbit infrastructure atlas".
Readers include any engineer: new Orbit team members, product-team devs, QA. They know CI/CD in
general but not Orbit. Explain from first principles, and go into extreme, accurate detail: real
component names, repos, files, endpoints, env vars, sequences, failure modes. Every claim must
come from the sources you read (knowledge files, repo code). If sources disagree, check the code
and say which is right. If something is unknown, say "not documented" rather than guessing.

## Output

Write ONLY an HTML fragment (no <html>, <head>, <body>, <style>, <script>) to the file path you are
given. One `<section class="chapter">` per chapter, using exactly this vocabulary (the page CSS styles
these classes; anything else renders unstyled):

```html
<section class="chapter" id="<chapter-id>">
  <header class="chapter-head">
    <p class="eyebrow">Chapter <N></p>
    <h2>Chapter title</h2>
    <p class="lede">Two or three sentences: what this layer is and why it exists.</p>
  </header>

  <h3 id="<chapter-id>-<slug>">Sub-section</h3>   <!-- every h3 needs a unique id, prefixed with the chapter id -->
  <p>Prose. <code>inline code</code>, <span class="path">repo/path/File.cs:42</span>.</p>
  <h4>Smaller heading</h4>
  <ul><li>...</li></ul>  <ol><li>...</li></ol>  (use <ol> only for real sequences)

  <div class="table-wrap"><table class="spec">
    <thead><tr><th>..</th></tr></thead><tbody><tr><td>..</td></tr></tbody>
  </table></div>

  <pre class="code"><code>escaped code here (&lt; &gt; &amp;)</code></pre>

  <aside class="note"><strong>Label.</strong> A tip or important fact.</aside>
  <aside class="note warn"><strong>Gotcha.</strong> A trap, failure mode or known bug.</aside>

  <dl class="terms"><dt>Term</dt><dd>Definition</dd></dl>

  <ol class="steps"><li><strong>Step name.</strong> What happens, who calls whom.</li></ol>  <!-- numbered flow -->

  <figure class="diagram">
    <svg viewBox="0 0 W H" role="img" aria-label="Same claim as the caption">
      ...
    </svg>
    <figcaption>One sentence stating what the picture shows.</figcaption>
  </figure>
</section>
```

## Diagram rules (inline SVG, 2-4 diagrams per chapter, only where they show a mechanism)

- Hand-written SVG with rect/line/path/polyline/text. No <style>, <script>, <foreignObject>, images.
- Use these classes (styled by the page in light and dark themes):
  - `class="box"` on rect: a component. `class="box hot"`: the one component the figure is about.
  - `class="zone"` on rect: a grouping boundary (network, cluster, VM) drawn dashed behind boxes.
  - `class="t"` on text: label (13px). `class="t s"`: small secondary label (11px). `class="t b"`: bold.
    `class="t z"`: zone title.
  - `class="edge"` on line/path/polyline: an arrow line. `class="edge dash"`: async/optional.
    `class="edge hot"`: the highlighted path.
  - Arrowheads: each SVG defines its own marker with a UNIQUE id, e.g.
    `<defs><marker id="ah-radar-1" viewBox="0 0 10 10" refX="9" refY="5" markerWidth="7" markerHeight="7" orient="auto-start-reverse"><path d="M0,0 L10,5 L0,10 z" class="ah"/></marker></defs>`
    then `marker-end="url(#ah-radar-1)"`. Prefix ids with your chapter id.
- Label arrows with what flows ("POST Build/BuildRecord", "AMQP provision", "JNLP connect").
- Width 640-960 in viewBox units; text at 11-13px; align to a grid; keep everything inside the viewBox.
- Use text-anchor="middle" for box labels; keep labels to a few words.

## Writing rules

- Plain, direct sentences. Active voice. No marketing tone. No emoji. No em-dash asides.
- Define every Orbit term at first use in your chapter (NPS, CDA, Radar, BOM, RTQA, BYOC, ...).
- Prefer tables for inventories (endpoints, env vars, labels, plugins, VMs) and ordered steps for flows.
- Each chapter: roughly 2,500-5,000 words of real content plus diagrams. Depth over breadth, but cover
  the whole chapter scope.
- NEVER include secrets: no passwords, API tokens, auth tokens (e.g. RemoteAuthToken values), private
  keys, IP addresses. Credential IDs/names (like `artifactory_trellix_cred`) and hostnames are fine.
- Escape HTML special characters in code and prose.
- Link to GHE source where useful: https://github.trellix.com/trellix-utilities/<repo>/blob/<branch>/<path>

## Sources

- Knowledge base: C:/Users/DeepanshuAggarwal/jarvis/.claude/knowledge/*.md (start with the files named
  in your brief; glossary.md for terms).
- Per-repo guides: C:/Users/DeepanshuAggarwal/jarvis/repos/<repo>/CLAUDE.md
- Code: C:/Users/DeepanshuAggarwal/jarvis/repos/<repo>/ (pipeline-common: read origin/development via
  `git -C <repo> show origin/development:<path>` when it matters; the local checkout is behind).

When done, report: file written, chapter ids and h3 ids (for the table of contents), word count, and
any source conflicts you resolved. Keep the report under 200 words.

## Additions for the deepening pass (2026-12-14)

New markup (the page CSS styles these):

```html
<h4>Code: what this excerpt shows</h4>
<p class="code-cap"><span class="path">repo/path/File.cs</span> · origin/development</p>
<pre class="code"><code>real excerpt, trimmed with // … where lines are skipped (HTML-escaped)</code></pre>
<p>Line-by-line explanation of what the excerpt does and why it matters.</p>

<div class="qa">
  <p class="q">Interview question?</p>
  <div class="a"><p>Model answer: precise, with names, numbers and trade-offs.</p></div>
</div>

<div class="table-wrap"><table class="spec">...</table></div>   (unchanged)
```

Rules for code excerpts:
- Copy REAL code from the repos (read current origin branches with `git -C <repo> show origin/<branch>:<path>`).
  Never invent code. Trim to 8-30 lines with `// …` (or `# …`) markers. Name the file and branch in `.code-cap`.
- Explain each excerpt in prose right after it.
- Config files (YAML, JSON, Terraform, Ansible, Jinja, nginx conf, systemd units, Dockerfiles) count as code.

Cross-links: link to other chapters with `<a href="#chapter-id">` or `<a href="#h3-id">`. Valid chapter ids:
overview, radar, jenkins, pipeline, provisioning, nodes, kubernetes, scaling, ansible, lifecycle, flows, credentials, operations, quality,
interview, glossary.

Before finishing, run `python C:/Users/DeepanshuAggarwal/jarvis/scratch/atlas/lint.py <your-file>` and fix all
issues. You can also render your chapter to PNG tiles and look at them:
`python C:/Users/DeepanshuAggarwal/jarvis/scratch/atlas/render.py <chapter-id>` → tiles in
`C:/Users/DeepanshuAggarwal/jarvis/scratch/atlas/shots/<chapter-id>-1400_NN.png` (view them with Read).
