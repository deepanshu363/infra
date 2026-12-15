param(
    [Parameter(Mandatory=$true)][ValidateSet('qa','prod')]
    [string]$Env
)

$ErrorActionPreference = 'Stop'

$dir = "C:/Users/DeepanshuAggarwal/jarvis/.claude/state/mb_configs_$Env"
$files = Get-ChildItem $dir -Filter *.xml

$out = @()
foreach ($f in $files) {
    $text = Get-Content -Raw $f.FullName
    if ($text -notmatch 'orbit-validation') { continue }

    # Reconstruct job URL from filename
    $jobUrl = 'https://' + ($f.BaseName -replace '_','/')
    # Fix common conversions: trailing slash markers and dots
    $jobUrl = $jobUrl -replace '/$',''
    # The filename used underscores for separators including dots; we need to preserve the actual URL.
    # Simpler: re-derive from the saved list

    # Parse the XML
    try {
        [xml]$xml = $text
    } catch {
        Write-Host "Parse err on $($f.Name)" -ForegroundColor Yellow
        continue
    }

    # Extract scriptPath
    $scriptPath = $null
    $nodes = $xml.SelectNodes('//scriptPath')
    if ($nodes.Count -gt 0) { $scriptPath = $nodes[0].InnerText }

    # Repo
    $repoOwner = $null; $repository = $null; $apiUri = $null; $credId = $null; $remote = $null
    $n = $xml.SelectNodes('//repoOwner'); if ($n.Count -gt 0) { $repoOwner = $n[0].InnerText }
    $n = $xml.SelectNodes('//repository'); if ($n.Count -gt 0) { $repository = $n[0].InnerText }
    $n = $xml.SelectNodes('//apiUri'); if ($n.Count -gt 0) { $apiUri = $n[0].InnerText }
    $n = $xml.SelectNodes('//credentialsId'); if ($n.Count -gt 0) { $credId = $n[0].InnerText }
    $n = $xml.SelectNodes('//remote'); if ($n.Count -gt 0) { $remote = $n[0].InnerText }

    # SCM source type
    $sourceType = ''
    $srcNodes = $xml.SelectNodes('//source')
    foreach ($s in $srcNodes) {
        $cls = $s.GetAttribute('class')
        if ($cls) { $sourceType = $cls }
    }

    # Branch discovery (GitHub: strategyId 1=exclude PRs, 2=only PRs, 3=all; Git: branches spec)
    $branchDiscoveryStrategyId = $null
    $n = $xml.SelectNodes('//*[local-name()="BranchDiscoveryTrait"]/strategyId')
    if ($n.Count -gt 0) { $branchDiscoveryStrategyId = $n[0].InnerText }

    $hasBranchDiscoveryTrait = ($text -match 'BranchDiscoveryTrait')
    $hasOriginPrTrait = ($text -match 'OriginPullRequestDiscoveryTrait')
    $hasForkPrTrait = ($text -match 'ForkPullRequestDiscoveryTrait')
    $hasTagDiscovery = ($text -match 'TagDiscoveryTrait')

    # Filter (includes/excludes)
    $includes = $null; $excludes = $null
    $n = $xml.SelectNodes('//*[local-name()="WildcardSCMHeadFilterTrait"]/includes')
    if ($n.Count -gt 0) { $includes = $n[0].InnerText }
    $n = $xml.SelectNodes('//*[local-name()="WildcardSCMHeadFilterTrait"]/excludes')
    if ($n.Count -gt 0) { $excludes = $n[0].InnerText }
    $regexInclude = $null
    $n = $xml.SelectNodes('//*[local-name()="RegexSCMHeadFilterTrait"]/regex')
    if ($n.Count -gt 0) { $regexInclude = $n[0].InnerText }

    # Periodic trigger
    $periodicSpec = $null
    $n = $xml.SelectNodes('//*[local-name()="PeriodicFolderTrigger"]/spec')
    if ($n.Count -gt 0) { $periodicSpec = $n[0].InnerText }

    # SkipInitialBuildOnFirstBranchIndexing build strategy
    $hasSkipInitial = ($text -match 'SkipInitialBuildOnFirstBranchIndexing')

    # SuppressBranchTrigger / similar suppressors
    $hasSuppressBranchProperty = ($text -match 'NoTriggerBranchProperty|NoTriggerOrganizationFolderProperty|SuppressionStrategy')

    # Disabled flag
    $disabled = $null
    $n = $xml.SelectNodes('/*/disabled')
    if ($n.Count -gt 0) { $disabled = $n[0].InnerText }

    # autoTrigger on new branch creation:
    # Multibranch projects auto-build any newly discovered head UNLESS a build strategy filters it out.
    # SkipInitialBuildOnFirstBranchIndexing only skips during the very FIRST indexing of the project,
    # not subsequent indexings, so new branches AFTER initial scan still trigger.
    # Therefore, with only SkipInitialBuildOnFirstBranchIndexing present, new branch -> auto-build = YES.
    # With NamedBranchBuildStrategyImpl or BranchRegexBuildStrategy restricting branch names, may be filtered.
    $hasNamedBranchStrategy = ($text -match 'NamedBranchBuildStrategy')
    $hasBranchRegexBuildStrategy = ($text -match 'BranchRegexBuildStrategyImpl')
    $hasAllBranchesStrategy = ($text -match 'AnyBranchBuildStrategyImpl|AllBranchesBuildStrategyImpl')

    $autoBuildOnNewBranch = $true
    if ($hasNamedBranchStrategy -or $hasBranchRegexBuildStrategy) { $autoBuildOnNewBranch = 'filtered' }

    $out += [PSCustomObject]@{
        ConfigFile             = $f.Name
        SourceType             = $sourceType
        ApiUri                 = $apiUri
        RepoOwner              = $repoOwner
        Repository             = $repository
        Remote                 = $remote
        CredentialsId          = $credId
        ScriptPath             = $scriptPath
        BranchDiscoveryStratId = $branchDiscoveryStrategyId
        HasBranchDiscovery     = $hasBranchDiscoveryTrait
        HasOriginPrDiscovery   = $hasOriginPrTrait
        HasForkPrDiscovery     = $hasForkPrTrait
        HasTagDiscovery        = $hasTagDiscovery
        Includes               = $includes
        Excludes               = $excludes
        RegexInclude           = $regexInclude
        PeriodicTriggerSpec    = $periodicSpec
        SkipInitialBuild       = $hasSkipInitial
        NamedBranchStrategy    = $hasNamedBranchStrategy
        BranchRegexStrategy    = $hasBranchRegexBuildStrategy
        SuppressBranchTrigger  = $hasSuppressBranchProperty
        Disabled               = $disabled
        AutoBuildOnNewBranch   = $autoBuildOnNewBranch
    }
}

$out | Format-Table ConfigFile, ScriptPath, Includes, Excludes, BranchDiscoveryStratId, SkipInitialBuild, PeriodicTriggerSpec, AutoBuildOnNewBranch -AutoSize | Out-String -Width 400

$outJson = "C:/Users/DeepanshuAggarwal/jarvis/.claude/state/mb_details_$Env.json"
$out | ConvertTo-Json -Depth 5 | Out-File -Encoding utf8 $outJson
Write-Host ""
Write-Host "Wrote $outJson"
