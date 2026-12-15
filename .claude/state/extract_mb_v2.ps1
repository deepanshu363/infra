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

    # Repo identity
    $repoOwner = if ($text -match '<repoOwner>([^<]+)</repoOwner>') { $matches[1] } else { $null }
    $repository = if ($text -match '<repository>([^<]+)</repository>') { $matches[1] } else { $null }
    $apiUri = if ($text -match '<apiUri>([^<]+)</apiUri>') { $matches[1] } else { $null }
    $credId = if ($text -match '<credentialsId>([^<]+)</credentialsId>') { $matches[1] } else { $null }
    $sourceType = if ($text -match '<source class="([^"]+)"') { $matches[1] } else { $null }

    # ScriptPath
    $scriptPath = if ($text -match '<scriptPath>([^<]+)</scriptPath>') { $matches[1] } else { $null }

    # Branch discovery
    $githubStrategyId = if ($text -match 'github__branch_source\.BranchDiscoveryTrait><strategyId>(\d+)</strategyId>') { $matches[1] }
                       elseif ($text -match 'github__branch_source\.BranchDiscoveryTrait>\s*<strategyId>(\d+)</strategyId>') { $matches[1] }
                       else { $null }
    # Sometimes BranchDiscoveryTrait wraps strategyId on separate lines
    if (-not $githubStrategyId) {
        $m = [regex]::Match($text, 'BranchDiscoveryTrait[^<]*>(?:[^<]|<(?!/BranchDiscoveryTrait))*?<strategyId>(\d+)</strategyId>', 'Singleline')
        if ($m.Success) { $githubStrategyId = $m.Groups[1].Value }
    }

    $hasGithubBranchDiscovery = ($text -match 'github__branch_source\.BranchDiscoveryTrait')
    $hasGitBranchDiscovery = ($text -match 'git\.traits\.BranchDiscoveryTrait')
    $hasOriginPr = ($text -match 'OriginPullRequestDiscoveryTrait')
    $hasForkPr = ($text -match 'ForkPullRequestDiscoveryTrait')
    $hasTag = ($text -match 'TagDiscoveryTrait')

    # Wildcard filter includes/excludes
    $includes = $null; $excludes = $null
    $m = [regex]::Match($text, 'WildcardSCMHeadFilterTrait[^<]*>(?:.|\n)*?<includes>([^<]*)</includes>', 'Singleline')
    if ($m.Success) { $includes = $m.Groups[1].Value }
    $m = [regex]::Match($text, 'WildcardSCMHeadFilterTrait[^<]*>(?:.|\n)*?<excludes>([^<]*)</excludes>', 'Singleline')
    if ($m.Success) { $excludes = $m.Groups[1].Value }

    # Regex filter
    $regexFilter = $null
    $m = [regex]::Match($text, 'RegexSCMHeadFilterTrait[^<]*>(?:.|\n)*?<regex>([^<]*)</regex>', 'Singleline')
    if ($m.Success) { $regexFilter = $m.Groups[1].Value }

    # Periodic trigger spec
    $periodicSpec = $null
    $m = [regex]::Match($text, 'PeriodicFolderTrigger[^<]*>(?:.|\n)*?<spec>([^<]*)</spec>', 'Singleline')
    if ($m.Success) { $periodicSpec = $m.Groups[1].Value }

    $hasSkipInitial = ($text -match 'SkipInitialBuildOnFirstBranchIndexing')
    $hasNamedBranch = ($text -match 'NamedBranchBuildStrategy')
    $hasBranchRegexStrat = ($text -match 'BranchRegexBuildStrategyImpl')
    $hasChangeReqStrat = ($text -match 'ChangeRequestBuildStrategyImpl')
    $hasSuppressBranchProp = ($text -match 'NoTriggerBranchProperty|NoTriggerOrganizationFolderProperty|SuppressionStrategy')
    $disabled = if ($text -match '<disabled>([^<]+)</disabled>') { $matches[1] } else { 'unknown' }

    # Decide auto-build on new branch creation
    # In Jenkins multibranch: when a NEW branch is discovered during a re-indexing,
    # the multibranch project will trigger a build for that new branch by default.
    # SkipInitialBuildOnFirstBranchIndexing suppresses this ONLY during the FIRST
    # ever scan of the project, not during subsequent re-indexings.
    # If a NamedBranchBuildStrategy / BranchRegexBuildStrategy is present, the
    # branch must match its filter to be built.
    # If WildcardSCMHeadFilterTrait excludes the branch name, it is not discovered at all.
    $autoBuild = $true
    $autoBuildNote = ''
    if ($disabled -eq 'True' -or $disabled -eq 'true') {
        $autoBuild = $false
        $autoBuildNote = 'job disabled'
    } elseif ($hasNamedBranch -or $hasBranchRegexStrat) {
        $autoBuild = 'filtered'
        $autoBuildNote = 'build strategy restricts which branches build'
    } elseif ($excludes -and $excludes -ne '') {
        $autoBuildNote = "filter excludes '$excludes' but discovers others"
    }

    $out += [PSCustomObject]@{
        ConfigFile             = $f.Name
        SourceType             = $sourceType
        ApiUri                 = $apiUri
        RepoOwner              = $repoOwner
        Repository             = $repository
        CredentialsId          = $credId
        ScriptPath             = $scriptPath
        GithubBranchDiscovery  = $hasGithubBranchDiscovery
        GithubStrategyId       = $githubStrategyId
        GitBranchDiscovery     = $hasGitBranchDiscovery
        HasOriginPrDiscovery   = $hasOriginPr
        HasForkPrDiscovery     = $hasForkPr
        HasTagDiscovery        = $hasTag
        WildcardIncludes       = $includes
        WildcardExcludes       = $excludes
        RegexFilter            = $regexFilter
        PeriodicTriggerSpec    = $periodicSpec
        SkipInitialBuild       = $hasSkipInitial
        NamedBranchStrategy    = $hasNamedBranch
        BranchRegexStrategy    = $hasBranchRegexStrat
        ChangeRequestStrategy  = $hasChangeReqStrat
        SuppressBranchProp     = $hasSuppressBranchProp
        Disabled               = $disabled
        AutoBuildOnNewBranch   = $autoBuild
        AutoBuildNote          = $autoBuildNote
    }
}

$out | ConvertTo-Json -Depth 5 | Out-File -Encoding utf8 "C:/Users/DeepanshuAggarwal/jarvis/.claude/state/mb_details2_$Env.json"
$out | Format-Table ConfigFile, ScriptPath, GithubStrategyId, WildcardIncludes, WildcardExcludes, PeriodicTriggerSpec, SkipInitialBuild, NamedBranchStrategy, AutoBuildOnNewBranch -AutoSize | Out-String -Width 400 | Write-Host
