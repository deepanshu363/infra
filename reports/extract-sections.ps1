$ErrorActionPreference = 'Stop'
$dir = "C:\Users\DeepanshuAggarwal\.claude\projects\c--Users-DeepanshuAggarwal-jarvis\e9941af0-2468-4030-adb8-f7afcff2e24d\subagents\workflows\wf_05bf32c3-ad2"
$outDir = "C:\Users\DeepanshuAggarwal\jarvis\reports\primer-sections"
if (!(Test-Path $outDir)) { New-Item -ItemType Directory -Path $outDir | Out-Null }

$sections = @()
Get-ChildItem $dir -Filter 'agent-a*.jsonl' | ForEach-Object {
    $file = $_.FullName
    $lines = Get-Content $file
    foreach ($line in $lines) {
        try {
            $obj = $line | ConvertFrom-Json
        } catch { continue }

        # StructuredOutput tool_use content items in assistant messages
        if ($obj.type -ne 'assistant') { continue }
        if (-not $obj.message) { continue }
        if (-not $obj.message.content) { continue }
        foreach ($block in $obj.message.content) {
            if ($block.type -ne 'tool_use') { continue }
            if ($block.name -ne 'StructuredOutput') { continue }
            $input = $block.input
            if ($input.PSObject.Properties.Name -contains 'id' -and
                $input.PSObject.Properties.Name -contains 'title' -and
                $input.PSObject.Properties.Name -contains 'html') {
                $sections += [pscustomobject]@{
                    file  = $_.Name
                    id    = $input.id
                    title = $input.title
                    html  = $input.html
                }
                $slug = ($input.id -replace '[^a-zA-Z0-9\-_]', '_')
                $htmlPath = Join-Path $outDir "$slug.html"
                Set-Content -Encoding utf8 -Path $htmlPath -Value $input.html
                "wrote $slug from $($_.Name) ($([math]::Round($input.html.Length/1KB)) KB)"
            }
        }
    }
}
$sections | ForEach-Object { "$($_.id) | $($_.title)" } | Out-String -Width 300
"count: $($sections.Count)"