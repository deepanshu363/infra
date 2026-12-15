---
name: index-jenkins
description: Crawl Jenkins instances (QA + PROD) to build a tree of instances → folders → jobs, with last-build status. Writes .claude/knowledge/jenkins-index.md. Use when the user says "/index-jenkins" or asks to map / refresh Jenkins.
---

# index-jenkins

Builds a fresh map of every reachable Jenkins instance, its folder tree, and the leaf jobs.

## Procedure

1. **Discover instances on each host.** For each of `JENKINS_URL_QA` and `JENKINS_URL_PROD`:
   - There's no host-level listing API (root returns 404). Use the user's known-instances list from `.claude/knowledge/jenkins-index.md` and probe each.
   - Also probe a handful of candidate paths (`/product/<team>`) the user has hinted at. If a candidate returns 200 on `<path>/whoAmI/api/json`, it's a real instance.

2. **For each confirmed instance**, run `scripts/walk-jenkins.ps1 -Url <instance-base>` to recursively walk the folder tree (depth-limited to 4, jobs-per-level cap 200) and emit Markdown.

3. **Merge** all instance trees into `.claude/knowledge/jenkins-index.md`, replacing the old "Known instances" section. Preserve the header + "How to update" + "Hosts" sections.

4. **Update mtime stamp** in the header (`Last refreshed: <ISO-date>`).

5. **Report** to the user: counts (instances, folders, leaf jobs), and anything surprising (failed builds at top level, unreachable instances).

## Inputs

None — uses env vars loaded from `settings.local.json`.

## Output format (each instance)

```markdown
### <instance-name>  (`<base-url>`)

- ADMIN/
- <Folder>/
  - <SubFolder>/
    - <leaf-job> — last #<N> <result>
```

## Guardrails

- Read-only against Jenkins. Never trigger a build.
- Skip the `ADMIN` folder's contents — they're admin tooling, not validation jobs.
- If an instance returns 403 on a folder, note it as `(no access)` and continue.
- Cap output at ~500 lines total; if Jenkins has more, summarize lower-priority folders.
