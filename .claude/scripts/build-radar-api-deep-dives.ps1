# build-radar-api-deep-dives.ps1
# Reads .claude/state/radar-api-research.json (produced by learn-radar-api-deep workflow)
# and appends a "Deep dives" block + a "Speed: Radar vs Jenkins" headline block
# to .claude/knowledge/radar-api.md. Idempotent: re-running replaces the block.

[CmdletBinding()]
param(
    [string]$InputPath = 'c:\Users\DeepanshuAggarwal\jarvis\.claude\state\radar-api-research.json',
    [string]$OutputPath = 'c:\Users\DeepanshuAggarwal\jarvis\.claude\knowledge\radar-api.md'
)

$ErrorActionPreference = 'Stop'

$areas = Get-Content $InputPath -Raw -Encoding utf8 | ConvertFrom-Json
# Match by prefix - area names from the agent may contain Unicode (em-dash) that breaks literal lookup.
function Find-Area([string]$prefix) {
    foreach ($a in $areas) {
        if ($a.area -and $a.area.StartsWith($prefix)) { return $a }
    }
    return $null
}

$BEGIN = '<!-- BEGIN-GENERATED-DEEPDIVES -->'
$END   = '<!-- END-GENERATED-DEEPDIVES -->'

$nowIso = (Get-Date).ToUniversalTime().ToString('yyyy-MM-ddTHH:mm:ssZ')

$out = New-Object System.Collections.Generic.List[string]
$out.Add($BEGIN)
$out.Add('')
$out.Add('---')
$out.Add('')
$out.Add('# Deep dives (auth, data model, Jenkins linkage, job creation)')
$out.Add('')
$out.Add('_Generated: ' + $nowIso + ' by `build-radar-api-deep-dives.ps1` from `state/radar-api-research.json`. Source: `learn-radar-api-deep` workflow (4 parallel research agents over `repos/radar-backend`). Idempotent - re-running this script replaces the block between the BEGIN/END markers._')
$out.Add('')

# ===== HEADLINE: Speed comparison =====
$out.Add('## Headline: Radar API vs Jenkins for Jenkinsfile-path discovery')
$out.Add('')
$out.Add('**Use Radar.** Radar is the source of truth for every job''s Jenkinsfile path - `BuildSystemJobController.Create` writes `ScmScriptPath` to the DB before pushing the XML to Jenkins, so the DB value drives Jenkins, not the reverse.')
$out.Add('')
$out.Add('### The fast path (recommended)')
$out.Add('')
$out.Add('```')
$out.Add('1. Auth once: POST /v1/api/Membership/AuthenticateService')
$out.Add('   -> returns { Token, Expiry }. Better: use the 10-year service-account token already in Vault as orbit_radar_cred.')
$out.Add('')
$out.Add('2. List products: GET /v1/api/Product/GetAllProducts')
$out.Add('   -> returns [{ ProductId, ProductShortName, ... }, ...]')
$out.Add('')
$out.Add('3. Per product: GET /v1/api/BuildSystemJob/GetBuildSystemJobsByProductId?productId=N')
$out.Add('   -> returns [{ ProductShortName, ComponentConfigShortName, Name, Type (pipeline|mb pipeline),')
$out.Add('              ScmProvider, RepoOwner, RepoName, ScmScriptPath, ScmIncludes, ScmExcludes,')
$out.Add('              GithubInstance (CloneUrl+Domain), Url (full Jenkins folder URL), Active }, ...]')
$out.Add('')
$out.Add('   Construct repo URL: string.Format(githubInstance.CloneUrl, githubInstance.Domain, RepoOwner, RepoName)')
$out.Add('   Construct GHE blob URL: https://<domain>/<owner>/<repo>/blob/<branch>/<ScmScriptPath>')
$out.Add('```')
$out.Add('')
$out.Add('All header: `Authorization: Bearer <jwt>`. The Authorization header beats the `AuthToken` cookie - `UseAuthentication` reads the header.')
$out.Add('')
$out.Add('### Comparison')
$out.Add('')
$out.Add('| Approach | Calls per product (avg) | Latency | Source of truth? | Returns SCM info? | Auth |')
$out.Add('|---|---:|---|---|---|---|')
$out.Add('| Crawl Jenkins (current `jenkins-job -Action config`) | N folders x M components x K jobs (XML parse each) | multi-second per product | derived (XML written by Radar) | yes (in config.xml) | per-instance API token |')
$out.Add('| Radar API | 1 + ProductCount (cache products) | sub-second per call | yes - DB write happens BEFORE Jenkins XML push | yes (one JSON field per job) | one Bearer token, all products |')
$out.Add('')
$out.Add('For our 15-job catalog earlier: Jenkins crawl took ~29 min / 1.4M tokens (workflow). Radar would take ~2 HTTPS calls + a filter, sub-second total.')
$out.Add('')
$out.Add('### Caveats - when Jenkins is still the right call')
$out.Add('')
$out.Add('- Live build status, console logs, failed steps - Radar does not own these; always go to Jenkins.')
$out.Add('- Live discovered branches on a multibranch job - `ScmScriptPath` is per-job (constant), but the active branch list is discovered at Jenkins runtime. Use `GET /v1/api/JobTriggerConfig/GetJobBranches?id=...` (which itself proxies to Jenkins) if you need the live list.')
$out.Add('- Jobs created out-of-band in Jenkins (not via Radar API) - will not appear in Radar at all. For our 15-job catalog the `Orb_Func_Tests/linux,windows` (orbit-test-jobs repo) and `DockerImageUploadARM` (anurag-pattanayak/orbit-docker personal fork) are suspect - verify before relying purely on Radar.')
$out.Add('- `BuildSystemJobRepository.GetJobs` filters by `GithubInstance.Active && Product.Active==1 && ComponentConfig.Active==true` - disabled records are silently hidden. Fine for active QA surface, wrong for forensics on disabled jobs.')
$out.Add('- No single "all jobs everywhere" endpoint - must enumerate per product. If this becomes hot-path, lobby for `GET /api/BuildSystemJob/GetAll`.')
$out.Add('')

function Render-Area($a, [string]$heading) {
    $b = New-Object System.Collections.Generic.List[string]
    $b.Add("## $heading")
    $b.Add('')
    $b.Add('### Summary')
    $b.Add('')
    $b.Add($a.summary.Trim('"'))
    $b.Add('')

    if ($a.endpoints -and $a.endpoints.Count -gt 0) {
        $b.Add('### Endpoints')
        $b.Add('')
        $b.Add('| Method | Path | Purpose | Auth | Request | Response |')
        $b.Add('|---|---|---|---|---|---|')
        foreach ($e in $a.endpoints) {
            $method = if ($e.method) { $e.method } else { '-' }
            $path = if ($e.path) { '`' + $e.path + '`' } else { '-' }
            $purpose = if ($e.purpose) { ($e.purpose -replace '\|','\|' -replace "[\r\n]+", ' ') } else { '-' }
            $auth = if ($e.auth) { $e.auth -replace '\|','\|' } else { '-' }
            $reqs = if ($e.request_shape) { ($e.request_shape -replace '\|','\|' -replace "[\r\n]+", ' ') } else { '-' }
            $resp = if ($e.response_shape) { ($e.response_shape -replace '\|','\|' -replace "[\r\n]+", ' ') } else { '-' }
            $b.Add("| $method | $path | $purpose | $auth | $reqs | $resp |")
        }
        $b.Add('')
    }

    if ($a.data_model -and $a.data_model.Count -gt 0) {
        $b.Add('### Data model')
        $b.Add('')
        foreach ($d in $a.data_model) {
            $entity = if ($d.entity) { $d.entity } else { '?' }
            $where = if ($d.table_or_file) { ' (`' + $d.table_or_file + '`)' } else { '' }
            $b.Add("**$entity$where**")
            if ($d.fields_of_interest -and $d.fields_of_interest.Count -gt 0) {
                $b.Add('- Fields: ' + (($d.fields_of_interest | ForEach-Object { '`' + $_ + '`' }) -join ', '))
            }
            if ($d.relationships -and $d.relationships.Count -gt 0) {
                foreach ($r in $d.relationships) { $b.Add("- $r") }
            }
            $b.Add('')
        }
    }

    if ($a.flow_steps -and $a.flow_steps.Count -gt 0) {
        $b.Add('### Flow (ordered)')
        $b.Add('')
        foreach ($s in $a.flow_steps) { $b.Add("- $s") }
        $b.Add('')
    }

    if ($a.key_files -and $a.key_files.Count -gt 0) {
        $b.Add('### Key files')
        $b.Add('')
        foreach ($k in $a.key_files) {
            $line = '- `' + $k.path + '`'
            if ($k.role) { $line += " - $($k.role)" }
            if ($k.key_lines) { $line += ' (`' + $k.key_lines + '`)' }
            $b.Add($line)
        }
        $b.Add('')
    }

    if ($a.speed_implications) {
        $b.Add('### Speed implications')
        $b.Add('')
        $b.Add(($a.speed_implications -replace '\\n', "`n").Trim('"'))
        $b.Add('')
    }

    if ($a.open_questions -and $a.open_questions.Count -gt 0) {
        $b.Add('### Open questions / things to verify')
        $b.Add('')
        foreach ($q in $a.open_questions) { $b.Add("- $q") }
        $b.Add('')
    }
    return ($b -join "`n")
}

$out.Add((Render-Area (Find-Area 'Authentication') 'Auth and Token Flow (deep)'))
$out.Add('')
$out.Add((Render-Area (Find-Area 'Product / Component') 'Product / Component / Job data model (deep)'))
$out.Add('')
$out.Add((Render-Area (Find-Area 'Product -') 'Product to Jenkins Server linkage (deep)'))
$out.Add('')
$out.Add((Render-Area (Find-Area 'Job Creation') 'Job creation flow: Radar API to Jenkins reflection (deep)'))
$out.Add('')

$out.Add('---')
$out.Add('')
$out.Add('_Open questions across the four areas are aggregated above per section. If any block a release-validation step, file a focused investigation or grep against the repo directly._')
$out.Add('')
$out.Add($END)
$newBlock = ($out -join "`n")

$existing = if (Test-Path $OutputPath) { Get-Content $OutputPath -Raw -Encoding utf8 } else { '' }
$startIdx = $existing.IndexOf($BEGIN)
$endIdx = $existing.IndexOf($END)
if ($startIdx -ge 0 -and $endIdx -gt $startIdx) {
    $endIdx += $END.Length
    $merged = $existing.Substring(0, $startIdx) + $newBlock + $existing.Substring($endIdx)
} else {
    $merged = $existing.TrimEnd() + "`n`n" + $newBlock + "`n"
}

[System.IO.File]::WriteAllText($OutputPath, $merged, [System.Text.UTF8Encoding]::new($false))
Write-Output ("OK wrote " + $OutputPath + " (" + $merged.Length + " bytes; deep-dives block " + $newBlock.Length + " bytes)")
