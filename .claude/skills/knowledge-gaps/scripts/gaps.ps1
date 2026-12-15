param(
    [string]$KnowledgeDir = "$PSScriptRoot\..\..\..\knowledge",
    [string]$ReposDir     = "$PSScriptRoot\..\..\..\..\repos"
)

$ErrorActionPreference = 'SilentlyContinue'

$patterns = '\bTBD\b|\bTODO\b|<unknown>|<TODO|\(populated by'
$results  = @()

# Knowledge files
if (Test-Path $KnowledgeDir) {
    Get-ChildItem -Path $KnowledgeDir -Filter *.md | ForEach-Object {
        $f = $_.FullName
        Select-String -Path $f -Pattern $patterns -AllMatches | ForEach-Object {
            $results += [PSCustomObject]@{
                File   = "knowledge/$($_.Filename)"
                Line   = $_.LineNumber
                Text   = $_.Line.Trim()
            }
        }
    }
}

# Per-repo CLAUDE.md files
if (Test-Path $ReposDir) {
    Get-ChildItem -Path $ReposDir -Directory | ForEach-Object {
        $cm = Join-Path $_.FullName "CLAUDE.md"
        if (Test-Path $cm) {
            Select-String -Path $cm -Pattern $patterns -AllMatches | ForEach-Object {
                $results += [PSCustomObject]@{
                    File = "repos/$($_.Filename.Replace('CLAUDE.md',''))CLAUDE.md"
                    Line = $_.LineNumber
                    Text = $_.Line.Trim()
                }
            }
        }
    }
}

# Output: grouped by file, line counts capped
$grouped = $results | Group-Object -Property File
foreach ($g in $grouped) {
    Write-Output ""
    Write-Output ("=== {0}  ({1} gaps) ===" -f $g.Name, $g.Count)
    $g.Group | Select-Object -First 10 | ForEach-Object {
        Write-Output ("  L{0}: {1}" -f $_.Line, $_.Text.Substring(0, [Math]::Min(120, $_.Text.Length)))
    }
    if ($g.Count -gt 10) {
        Write-Output ("  ... and {0} more" -f ($g.Count - 10))
    }
}

if (-not $results) {
    Write-Output "No knowledge gaps found in the scanned files."
}
