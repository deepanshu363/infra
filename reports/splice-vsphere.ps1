$ErrorActionPreference = 'Stop'
$primer = "C:\Users\DeepanshuAggarwal\jarvis\reports\deepanshu-network-devops-primer.html"
$section = Get-Content "C:\Users\DeepanshuAggarwal\jarvis\reports\primer-sections\vmware-vsphere-vm-templates.html" -Raw

# Extract the anchor id and title from the section
if ($section -notmatch '<h2\s+id="([^"]+)"[^>]*>(.+?)</h2>') { throw "cannot find h2" }
$anchor = $Matches[1]
$title = $Matches[2] -replace '<[^>]+>',''
$label = $title
if ($label.Length -gt 60) {
    $dashIdx = $label.IndexOf([char]0x2014)
    if ($dashIdx -gt 0) { $label = $label.Substring(0, $dashIdx).TrimEnd() }
}

# TOC line to insert (match the primer style: full title with subtitle)
$tocLine = "  <a href=`"#$anchor`">$title</a>`n  "

# Content block to insert (wrap with comments)
$fragment = @"

<!-- ~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~ -->
<!-- GROUP-INSERT: VMware vSphere and VM templates (Packaging & deploy)  -->
<!-- ~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~ -->

$section

"@

$primerContent = Get-Content $primer -Raw

# --- Insert TOC entry ---
# We want vSphere in the "Packaging & deploy" group of the TOC, and specifically
# it should sit right BEFORE the docker-containers entry (VM before container makes
# pedagogical sense).
$tocDockerMarker = '<a href="#docker-containers">'
if ($primerContent -notmatch [regex]::Escape($tocDockerMarker)) {
    throw "cannot find TOC docker-containers marker"
}
$primerContent = $primerContent -replace [regex]::Escape($tocDockerMarker), ($tocLine + $tocDockerMarker)

# --- Insert content ---
# Insert BEFORE the docker-containers h2 so vSphere/VMs come first in the reading order.
$contentDockerMarker = '<h2 id="docker-containers">'
if ($primerContent -notmatch [regex]::Escape($contentDockerMarker)) {
    throw "cannot find content docker-containers marker"
}
$primerContent = $primerContent -replace [regex]::Escape($contentDockerMarker), ($fragment + $contentDockerMarker)

Set-Content -Encoding utf8 -Path $primer -Value $primerContent

"OK: primer now $((Get-Item $primer).Length) bytes ($(((Get-Content $primer) | Measure-Object -Line).Lines) lines)"
"section: $anchor -> `"$title`""
"TOC label: `"$label`""
