# build-radar-flow-doc.ps1
# Reads .claude/state/radar-domains-research.json (10 domains, 99 entities, 248 endpoints, 58 flows, 84 composite suggestions)
# and writes .claude/knowledge/radar-flow.md - the canonical "how Radar actually works" reference.

[CmdletBinding()]
param(
    [string]$InputPath  = 'c:\Users\DeepanshuAggarwal\jarvis\.claude\state\radar-domains-research.json',
    [string]$OutputPath = 'c:\Users\DeepanshuAggarwal\jarvis\.claude\knowledge\radar-flow.md'
)

$ErrorActionPreference = 'Stop'

$domains = Get-Content $InputPath -Raw -Encoding utf8 | ConvertFrom-Json
$nowIso = (Get-Date).ToUniversalTime().ToString('yyyy-MM-ddTHH:mm:ssZ')

# Sanitize a string for markdown table cells - strip pipes and newlines.
function Sani([string]$s) {
    if (-not $s) { return '-' }
    return ($s -replace '\|','\|' -replace "[\r\n]+", ' ').Trim()
}

$out = New-Object System.Collections.Generic.List[string]

# ===== Top =====
$out.Add('# Radar - how it actually works (flow reference)')
$out.Add('')
$out.Add('_Generated ' + $nowIso + ' by ``build-radar-flow-doc.ps1`` from ``state/radar-domains-research.json`` (the 10-domain ``radar-deep-research-for-mcp`` workflow). Re-run the script to regenerate. The companion file is ``radar-api.md`` which covers the controller surface + auth deep-dive._')
$out.Add('')
$out.Add('This doc is organised by **domain**, not by controller. Each section answers "how does X work end-to-end in Radar" with entities + endpoints + ordered flow steps + key file:line citations.')
$out.Add('')

# ===== Table of contents =====
$out.Add('## Table of contents')
$out.Add('')
$out.Add('1. [Mental model](#mental-model)')
$out.Add('2. [Quick stats](#quick-stats)')
for ($i = 0; $i -lt $domains.Count; $i++) {
    $d = $domains[$i]
    # Anchor: lowercase, strip non-alpha, replace runs of non-alphanumeric with -
    $anchor = ($d.domain.ToLower() -replace '[^a-z0-9 ]', '' -replace ' +', '-').Trim('-')
    $out.Add("$($i+3). [$($d.domain)](#$anchor)")
}
$out.Add("$($domains.Count + 3). [Dependent-chain catalogue](#dependent-chain-catalogue)")
$out.Add("$($domains.Count + 4). [Composite-tool suggestions (drives the MCP design)](#composite-tool-suggestions)")
$out.Add('')

# ===== Mental model =====
$out.Add('## Mental model')
$out.Add('')
$out.Add('Radar is the **source-of-truth registry** behind Orbit: it owns Products, the Components inside them, the BuildSystemJobs that build those components, the Servers (Jenkins instances) those jobs run on, and the BuildRecords those jobs produce. Jenkins is the **execution layer**: it runs the jobs, calls back into Radar over REST to register every state change, and reads from Radar whenever it needs config that the dev wrote in the Radar UI.')
$out.Add('')
$out.Add('Roughly:')
$out.Add('')
$out.Add('```')
$out.Add(' Product')
$out.Add('   |')
$out.Add('   +-- Server (Jenkins instance, 1:1 active)')
$out.Add('   |')
$out.Add('   +-- Component')
$out.Add('         |')
$out.Add('         +-- ComponentConfig (variant - branch strategy, retention, etc)')
$out.Add('               |')
$out.Add('               +-- BuildSystemJob (a Jenkins pipeline)')
$out.Add('                     |')
$out.Add('                     +-- BuildRecord (one per Jenkins build)')
$out.Add('                           |')
$out.Add('                           +-- BuildSteps[]   (pipeline-common posts each stage)')
$out.Add('                           +-- Bom            (Bill of Materials - what went in)')
$out.Add('                           |     +-- CodeExport[]               (git checkouts)')
$out.Add('                           |     +-- OrbitDependency[]          (upstream Orbit builds)')
$out.Add('                           |     +-- EcmDependency[]            (ECM packages)')
$out.Add('                           |     +-- ArtifactoryDependency[]    (binary deps)')
$out.Add('                           |     +-- SymbolTransaction[]        (symbol-server pushes)')
$out.Add('                           +-- TestResults / AVScan / Defects / CodeCoverage')
$out.Add('                           +-- Promotion[]    (advance through milestones)')
$out.Add('```')
$out.Add('')

# ===== Quick stats =====
$totalEntities = ($domains | ForEach-Object { $_.entities.Count } | Measure-Object -Sum).Sum
$totalEndpoints = ($domains | ForEach-Object { $_.endpoints.Count } | Measure-Object -Sum).Sum
$totalFlows = ($domains | ForEach-Object { $_.flows.Count } | Measure-Object -Sum).Sum
$totalComposites = ($domains | ForEach-Object { $_.composite_tool_suggestions.Count } | Measure-Object -Sum).Sum

$out.Add('## Quick stats')
$out.Add('')
$out.Add('| Metric | Count |')
$out.Add('|---|---:|')
$out.Add("| Domains documented | $($domains.Count) |")
$out.Add("| Entities | $totalEntities |")
$out.Add("| API endpoints | $totalEndpoints |")
$out.Add("| Multi-step flows | $totalFlows |")
$out.Add("| Composite-tool suggestions | $totalComposites |")
$out.Add('')

# ===== Per-domain sections =====
foreach ($d in $domains) {
    $anchor = ($d.domain.ToLower() -replace '[^a-z0-9 ]', '' -replace ' +', '-').Trim('-')
    $out.Add("## $($d.domain)")
    $out.Add('')
    $out.Add('### Summary')
    $out.Add('')
    $out.Add($d.summary)
    $out.Add('')

    # Entities
    if ($d.entities -and $d.entities.Count -gt 0) {
        $out.Add('### Entities')
        $out.Add('')
        foreach ($e in $d.entities) {
            $title = '**' + $e.name + '**'
            if ($e.source_file) { $title += ' (`' + $e.source_file + '`)' }
            $out.Add($title)
            if ($e.purpose) { $out.Add('- _Purpose:_ ' + $e.purpose) }
            if ($e.key_fields -and $e.key_fields.Count -gt 0) {
                $out.Add('- _Fields:_ ' + (($e.key_fields | ForEach-Object { '`' + $_ + '`' }) -join ', '))
            }
            if ($e.foreign_keys -and $e.foreign_keys.Count -gt 0) {
                $out.Add('- _FKs:_ ' + (($e.foreign_keys | ForEach-Object { '`' + $_ + '`' }) -join ', '))
            }
            if ($e.enums_or_statuses -and $e.enums_or_statuses.Count -gt 0) {
                $out.Add('- _Enums/statuses:_')
                foreach ($s in $e.enums_or_statuses) { $out.Add("  - $s") }
            }
            if ($e.lifecycle) { $out.Add('- _Lifecycle:_ ' + $e.lifecycle) }
            $out.Add('')
        }
    }

    # Endpoints
    if ($d.endpoints -and $d.endpoints.Count -gt 0) {
        $out.Add('### Endpoints')
        $out.Add('')
        $out.Add('| Method | Path | Purpose | Auth | Callers | Prerequisites |')
        $out.Add('|---|---|---|---|---|---|')
        foreach ($e in $d.endpoints) {
            $method = if ($e.method) { Sani $e.method } else { '-' }
            $path = if ($e.path) { '`' + (Sani $e.path) + '`' } else { '-' }
            $purpose = Sani $e.purpose
            $auth = Sani $e.auth
            $callers = Sani $e.common_callers
            $prereqs = if ($e.prerequisite_calls -and $e.prerequisite_calls.Count -gt 0) {
                (($e.prerequisite_calls | ForEach-Object { Sani $_ }) -join '; ')
            } else { '-' }
            $out.Add("| $method | $path | $purpose | $auth | $callers | $prereqs |")
        }
        $out.Add('')

        # Detailed request/response shapes
        $hasShapes = $false
        foreach ($e in $d.endpoints) {
            if ($e.request_shape -or $e.response_shape) { $hasShapes = $true; break }
        }
        if ($hasShapes) {
            $out.Add('#### Request / response shapes')
            $out.Add('')
            foreach ($e in $d.endpoints) {
                if ($e.request_shape -or $e.response_shape) {
                    $hdr = '`' + (Sani $e.method) + ' ' + (Sani $e.path) + '`'
                    $out.Add($hdr)
                    if ($e.request_shape) { $out.Add('- _Request:_ ' + (Sani $e.request_shape)) }
                    if ($e.response_shape) { $out.Add('- _Response:_ ' + (Sani $e.response_shape)) }
                    $out.Add('')
                }
            }
        }
    }

    # Flows
    if ($d.flows -and $d.flows.Count -gt 0) {
        $out.Add('### Flows (multi-step operations)')
        $out.Add('')
        foreach ($f in $d.flows) {
            $out.Add('**' + (Sani $f.name) + '**')
            if ($f.trigger) { $out.Add('- _Trigger:_ ' + (Sani $f.trigger)) }
            if ($f.steps -and $f.steps.Count -gt 0) {
                $out.Add('- _Steps:_')
                $i = 1
                foreach ($s in $f.steps) {
                    $out.Add("  $i. $s")
                    $i++
                }
            }
            if ($f.outputs) { $out.Add('- _Outputs:_ ' + (Sani $f.outputs)) }
            if ($f.failure_modes -and $f.failure_modes.Count -gt 0) {
                $out.Add('- _Failure modes:_')
                foreach ($fm in $f.failure_modes) { $out.Add("  - $fm") }
            }
            $out.Add('')
        }
    }

    # Key files
    if ($d.key_files -and $d.key_files.Count -gt 0) {
        $out.Add('### Key files in radar-backend')
        $out.Add('')
        foreach ($k in $d.key_files) {
            $line = '- `' + $k.path + '`'
            if ($k.role) { $line += ' - ' + $k.role }
            if ($k.key_lines) { $line += ' (`' + $k.key_lines + '`)' }
            $out.Add($line)
        }
        $out.Add('')
    }

    # Open questions
    if ($d.open_questions -and $d.open_questions.Count -gt 0) {
        $out.Add('### Open questions / things to verify')
        $out.Add('')
        foreach ($q in $d.open_questions) { $out.Add("- $q") }
        $out.Add('')
    }

    $out.Add('---')
    $out.Add('')
}

# ===== Dependent-chain catalogue =====
$out.Add('## Dependent-chain catalogue')
$out.Add('')
$out.Add('Multi-step flows across domains - these are the high-value composite operations a QA engineer would script. Each is sourced from a domain''s ``flows`` array.')
$out.Add('')
$flowIdx = 1
foreach ($d in $domains) {
    if ($d.flows -and $d.flows.Count -gt 0) {
        foreach ($f in $d.flows) {
            $out.Add("### $flowIdx. $($f.name)")
            $out.Add('')
            $out.Add("_Domain:_ $($d.domain)")
            if ($f.trigger) { $out.Add('_Trigger:_ ' + $f.trigger) }
            $out.Add('')
            if ($f.steps -and $f.steps.Count -gt 0) {
                $out.Add('_Steps:_')
                $i = 1
                foreach ($s in $f.steps) {
                    $out.Add("$i. $s")
                    $i++
                }
                $out.Add('')
            }
            if ($f.outputs) { $out.Add('_Outputs:_ ' + $f.outputs); $out.Add('') }
            $flowIdx++
        }
    }
}
$out.Add('---')
$out.Add('')

# ===== Composite-tool suggestions =====
$out.Add('## Composite-tool suggestions')
$out.Add('')
$out.Add('These are the agents'' suggestions for what the Radar MCP should expose as first-class composite tools (vs raw endpoint wrappers). This drives the MCP design.')
$out.Add('')
foreach ($d in $domains) {
    if ($d.composite_tool_suggestions -and $d.composite_tool_suggestions.Count -gt 0) {
        $out.Add("### From: $($d.domain)")
        $out.Add('')
        foreach ($t in $d.composite_tool_suggestions) {
            $title = if ($t.name) { '**`' + $t.name + '`**' } else { '**(unnamed)**' }
            if ($t.purpose) { $title += ' - ' + $t.purpose }
            $out.Add($title)
            if ($t.inputs) { $out.Add('- _Inputs:_ ' + $t.inputs) }
            if ($t.outputs) { $out.Add('- _Outputs:_ ' + $t.outputs) }
            if ($t.internal_steps -and $t.internal_steps.Count -gt 0) {
                $out.Add('- _Internal steps:_')
                foreach ($s in $t.internal_steps) { $out.Add("  - $s") }
            }
            $out.Add('')
        }
    }
}

$out.Add('---')
$out.Add('')
$out.Add('_End of generated content. To regenerate run: ``powershell -NoProfile -File .claude/scripts/build-radar-flow-doc.ps1``_')

$content = ($out -join "`n")
$dir = Split-Path -Parent $OutputPath
if (-not (Test-Path $dir)) { New-Item -ItemType Directory -Path $dir -Force | Out-Null }
[System.IO.File]::WriteAllText($OutputPath, $content, [System.Text.UTF8Encoding]::new($false))
Write-Output ("OK wrote " + $OutputPath + " (" + $content.Length + " bytes; " + ($out | Measure-Object).Count + " lines)")
