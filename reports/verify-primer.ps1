$ErrorActionPreference = 'Stop'
$primer = "C:\Users\DeepanshuAggarwal\jarvis\reports\deepanshu-network-devops-primer.html"
$c = Get-Content $primer -Raw

# 1) All ids
$idMatches = [regex]::Matches($c, 'id="([^"]+)"')
$ids = @($idMatches | ForEach-Object { $_.Groups[1].Value } | Sort-Object -Unique)
"total unique ids: $($ids.Count)"

# 2) All href="#..." anchors in the TOC
$hrefMatches = [regex]::Matches($c, 'href="#([^"]+)"')
$hrefs = @($hrefMatches | ForEach-Object { $_.Groups[1].Value } | Sort-Object -Unique)
"total unique in-page hrefs: $($hrefs.Count)"

$missing = $hrefs | Where-Object { $_ -notin $ids }
if ($missing.Count -eq 0) {
    "OK: every TOC href resolves to an id"
} else {
    "BROKEN: $($missing.Count) hrefs without matching id:"
    $missing | ForEach-Object { "  #$_" }
}

# 3) Count boxes
"story boxes: $((@([regex]::Matches($c, 'class="story"')).Count))"
"remember boxes: $((@([regex]::Matches($c, 'class="remember"')).Count))"
"warn boxes: $((@([regex]::Matches($c, 'class="warn"')).Count))"
"deep boxes: $((@([regex]::Matches($c, 'class="deep"')).Count))"

# 4) Count h2 sections
"h2 sections total: $((@([regex]::Matches($c, '^<h2\s+id=', 'Multiline')).Count))"
