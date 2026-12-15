$ErrorActionPreference = 'Stop'
$secDir = "C:\Users\DeepanshuAggarwal\jarvis\reports\primer-sections"
$primer = "C:\Users\DeepanshuAggarwal\jarvis\reports\deepanshu-network-devops-primer.html"

# Logical ordering. Each group has a heading (h2 wrapper appears in HTML as a divider comment)
# and a list of section files (without .html) to include in order.
$groups = @(
    @{ heading = 'Remote access — how you get in';
       toc     = 'Remote access';
       ids     = @('ssh-keys','putty','rdp','winrm-ssh-rdp') }
    @{ heading = 'Trust and crypto — deeper';
       toc     = 'Trust deeper';
       ids     = @('mtls-deep-dive') }
    @{ heading = 'Building software — turning source into binaries';
       toc     = 'Building software';
       ids     = @('visual-studio-builds','maven','gradle','bullseye-coverage') }
    @{ heading = 'Packaging and deploying — binaries into installers, containers, clusters';
       toc     = 'Packaging & deploy';
       ids     = @('installshield-windows-installers','apple-notarization','docker-containers','kubernetes-basics','artifact-repos-secrets') }
    @{ heading = 'DevOps essentials — the glue';
       toc     = 'DevOps essentials';
       ids     = @('extra-devops-knowledge') }
)

# Build the combined HTML fragment
$sb = New-Object System.Text.StringBuilder
[void]$sb.AppendLine('')
[void]$sb.AppendLine('<!-- ================================================================== -->')
[void]$sb.AppendLine('<!-- BEGIN: Extended primer sections (SSH, RDP, PuTTY, notarization,       -->')
[void]$sb.AppendLine('<!--        VS builds, InstallShield, Maven, Gradle, Bullseye, mTLS deep,   -->')
[void]$sb.AppendLine('<!--        Docker, Kubernetes, secrets, DevOps essentials)                -->')
[void]$sb.AppendLine('<!-- ================================================================== -->')
[void]$sb.AppendLine('')

foreach ($g in $groups) {
    [void]$sb.AppendLine('')
    [void]$sb.AppendLine('<!-- ~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~ -->')
    [void]$sb.AppendLine("<!-- GROUP: $($g.heading) -->")
    [void]$sb.AppendLine('<!-- ~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~ -->')
    [void]$sb.AppendLine('')
    foreach ($id in $g.ids) {
        $fp = Join-Path $secDir "$id.html"
        if (!(Test-Path $fp)) { throw "missing section: $fp" }
        $content = Get-Content $fp -Raw
        [void]$sb.AppendLine($content)
        [void]$sb.AppendLine('')
    }
}

$fragment = $sb.ToString()

# --- Build TOC additions ---
# Structure: for each group, emit <h2>heading</h2> + one <a href="#id">title</a> per section.
# We need each section's <h2 id="..."> title so we can link to it.
$tocSb = New-Object System.Text.StringBuilder
[void]$tocSb.AppendLine('')
[void]$tocSb.AppendLine('  <!-- Extended-primer TOC additions -->')
foreach ($g in $groups) {
    [void]$tocSb.AppendLine("  <h2>$($g.toc)</h2>")
    foreach ($id in $g.ids) {
        $fp = Join-Path $secDir "$id.html"
        $content = Get-Content $fp -Raw
        # Grab the <h2 id="..."> ... </h2> content
        if ($content -match '<h2\s+id="([^"]+)"[^>]*>(.+?)</h2>') {
            $anchor = $Matches[1]
            $title = $Matches[2] -replace '<[^>]+>',''  # strip inner tags
            # Prefer a short label for the TOC — use full title (with dash) if not too long, else split
            $label = $title
            if ($label.Length -gt 60) {
                # Grab everything before the em dash if present
                $dashIdx = $label.IndexOf([char]0x2014)
                if ($dashIdx -gt 0) { $label = $label.Substring(0, $dashIdx).TrimEnd() }
            }
            [void]$tocSb.AppendLine("  <a href=`"#$anchor`">$label</a>")
        }
    }
}

$tocFragment = $tocSb.ToString()

# --- Insert into primer file ---
$primerContent = Get-Content $primer -Raw

# 1) Insert TOC additions BEFORE the "Reference" h2 in the nav.toc
$tocMarker = '  <h2>Reference</h2>'
if ($primerContent -notmatch [regex]::Escape($tocMarker)) {
    throw "Could not find TOC 'Reference' heading marker"
}
$primerContent = $primerContent -replace [regex]::Escape($tocMarker), ($tocFragment + $tocMarker)

# 2) Insert content BEFORE the <h2 id="linux-commands"> marker
$contentMarker = '<h2 id="linux-commands">'
if ($primerContent -notmatch [regex]::Escape($contentMarker)) {
    throw "Could not find content 'linux-commands' marker"
}
$primerContent = $primerContent -replace [regex]::Escape($contentMarker), ($fragment + $contentMarker)

# Write back
Set-Content -Encoding utf8 -Path $primer -Value $primerContent

"OK: primer now $((Get-Item $primer).Length) bytes ($(((Get-Content $primer) | Measure-Object -Line).Lines) lines)"
