$ErrorActionPreference = 'Stop'
$baseDir = 'c:\Users\DeepanshuAggarwal\jarvis\.claude\state\releases\4.19.0'

$rules = Get-Content 'c:\Users\DeepanshuAggarwal\jarvis\.claude\skills\map-prs-to-validation\rules.json' -Raw | ConvertFrom-Json
$prsDoc = Get-Content "$baseDir\prs.json" -Raw | ConvertFrom-Json
$discovery = Get-Content "$baseDir\discovery.json" -Raw | ConvertFrom-Json

# Build job set: dict keyed by job_url, value tracks merged plan entry
$jobs = [ordered]@{}

function Add-Job($url, $name, $source, $confidence, $why) {
    if (-not $url) { return }
    if ($jobs.Contains($url)) {
        $existing = $jobs[$url]
        if ($existing.confidence -lt $confidence) {
            $existing.confidence = $confidence
            $existing.source = $source
        }
        $existing.why = ($existing.why + "; " + $why) -replace '^; ',''
    } else {
        $jobs[$url] = [pscustomobject]@{
            job_url = $url
            name = $name
            source = $source
            confidence = $confidence
            why = $why
        }
    }
}

# 1. Baseline (QA doc) — every generic test with a job_url
foreach ($t in $discovery.qa_page.tests_generic) {
    if ($t.job_url) {
        Add-Job $t.job_url $t.name 'qa-doc' 100 'Generic baseline'
    }
}

# Stand-ins for Jenkins Validation / Radar Validation (no job_url in QA doc); use canonical Generic_Tests paths
Add-Job 'https://jenkins-qa.orbit.corp.entsec.com/product/proteto/job/ProTeTo/job/Generic_Tests/job/JenkinsValidation/' 'Jenkins Validation' 'qa-doc' 100 'Generic baseline'
Add-Job 'https://jenkins-qa.orbit.corp.entsec.com/product/proteto/job/ProTeTo/job/Generic_Tests/job/RadarValidation/' 'Radar Validation' 'qa-doc' 100 'Generic baseline'

# 2. Rule pass
$unmatchedFiles = New-Object System.Collections.Generic.List[object]
$ruleMatchCount = 0
$totalFileChecks = 0

foreach ($tp in $prsDoc.ticket_prs) {
    foreach ($pr in $tp.prs) {
        foreach ($file in $pr.changed_files) {
            $totalFileChecks++
            $repoPath = "repos/$($pr.repo)/$file"
            $matched = $false
            foreach ($rule in $rules.rules) {
                if ($repoPath -match $rule.pattern) {
                    $matched = $true
                    if ($rule.jobs.Count -gt 0) {
                        foreach ($j in $rule.jobs) {
                            Add-Job $j.job_url $j.name 'rule' $rule.confidence ("rule '{0}' on {1} ({2})" -f $rule.id, $file, $tp.ticket)
                        }
                        $ruleMatchCount++
                    }
                    break
                }
            }
            if (-not $matched) {
                $unmatchedFiles.Add([pscustomobject]@{
                    file = $repoPath
                    pr = $tp.ticket
                    pr_url = $pr.url
                })
            }
        }
    }
}

# 3. LLM pass — propose jobs for unmatched files (rule-of-thumb fallbacks for repos with no rules)
$unmatchedByRepo = $unmatchedFiles | Group-Object { ($_.file -split '/')[1] }

$llmProposals = @()

foreach ($g in $unmatchedByRepo) {
    $repo = $g.Name
    $sampleFiles = ($g.Group | Select-Object -First 6).file
    $sampleStr = $sampleFiles -join ', '
    $totalChanged = $g.Group.Count

    switch -Regex ($repo) {
        '^orbit-provisioner$' {
            # General provisioner code that didn't hit GCP/Processors patterns (e.g. Libraries/, appsettings, Controllers)
            $llmProposals += [pscustomobject]@{
                job_url = 'https://jenkins-qa.orbit.corp.entsec.com/product/proteto/job/ProTeTo/job/Generic_Tests/job/JenkinsServerProvisioning/'
                name = 'Jenkins Server Provisioning'
                confidence = 80
                why = "Provisioner code outside GCP/Processors rules touched ($totalChanged files: $sampleStr) -- re-run end-to-end Jenkins server provisioning"
            }
        }
        '^orbit-delivery$' {
            $llmProposals += [pscustomobject]@{
                job_url = 'https://jenkins-qa.orbit.corp.entsec.com/product/proteto/job/ProTeTo/job/Generic_Tests/job/JenkinsServerProvisioning/'
                name = 'Jenkins Server Provisioning'
                confidence = 70
                why = "orbit-delivery (ansible playbooks for the provisioner stack) changed ($totalChanged files: $sampleStr) -- provisioning end-to-end is the canonical smoke"
            }
        }
        '^orbit-terraform$' {
            $llmProposals += [pscustomobject]@{
                job_url = 'https://jenkins-qa.orbit.corp.entsec.com/product/proteto/job/ProTeTo/job/Generic_Tests/job/JenkinsServerProvisioning/'
                name = 'Jenkins Server Provisioning'
                confidence = 65
                why = "orbit-terraform infra-as-code changed ($totalChanged files: $sampleStr) -- verify a provisioned VM picks up new GCP networking/SA settings"
            }
        }
        '^radar-backend$' {
            # Files outside the typed rules (Builds/Bom/Credential/Provisioning/Membership) — fall back to RadarValidation
            $llmProposals += [pscustomobject]@{
                job_url = 'https://jenkins-qa.orbit.corp.entsec.com/product/proteto/job/ProTeTo/job/Generic_Tests/job/RadarValidation/'
                name = 'Radar Validation'
                confidence = 75
                why = "radar-backend changes outside the typed rules ($totalChanged files: e.g. $sampleStr) -- RadarValidation is the canonical full-API smoke"
            }
        }
        '^radar-client$' {
            $llmProposals += [pscustomobject]@{
                job_url = 'https://jenkins-qa.orbit.corp.entsec.com/product/proteto/job/ProTeTo/job/Generic_Tests/job/RadarUiSmoke/'
                name = 'Radar UI Smoke'
                confidence = 70
                why = "radar-client changes outside routes/ ($totalChanged files: $sampleStr) -- UI smoke run for regressions"
            }
        }
        '^orbit-reverse-proxy$' {
            $llmProposals += [pscustomobject]@{
                job_url = 'https://jenkins-qa.orbit.corp.entsec.com/product/proteto/job/ProTeTo/job/Generic_Tests/job/AuthValidation/'
                name = 'Auth & SSO Validation'
                confidence = 70
                why = "orbit-reverse-proxy changed ($totalChanged files: $sampleStr) -- auth pass-through + jenkins reachability via the proxy"
            }
        }
        '^orbit-jenkins-master-legacy$' {
            $llmProposals += [pscustomobject]@{
                job_url = 'https://jenkins-qa.orbit.corp.entsec.com/product/proteto/job/ProTeTo/job/PreReleaseSpotChek/'
                name = 'PreReleaseSpotChek'
                confidence = 65
                why = "orbit-jenkins-master-legacy template/config changed ($totalChanged files: $sampleStr) -- PreReleaseSpotChek is the broad Jenkins-master sanity"
            }
        }
        '^radar-uploader$' {
            $llmProposals += [pscustomobject]@{
                job_url = 'https://jenkins-qa.orbit.corp.entsec.com/product/proteto/job/ProTeTo/job/GeneralTesting/job/ArtifactoryUploadDownload/'
                name = 'ArtifactoryUploadDownload'
                confidence = 65
                why = "radar-uploader changed ($totalChanged files: $sampleStr) -- exercise upload/download flow"
            }
        }
        '^pipeline-common$' {
            # Already covered by rules, but fall-through if any non-vars/ files snuck through
            $llmProposals += [pscustomobject]@{
                job_url = 'https://jenkins-qa.orbit.corp.entsec.com/product/proteto/job/ProTeTo/job/GeneralTesting/job/PipelineCommonSpock/'
                name = 'pipeline-common Spock tests'
                confidence = 70
                why = "pipeline-common non-vars/ change ($totalChanged files: $sampleStr) -- Spock unit tests"
            }
        }
    }
}

foreach ($p in $llmProposals) {
    Add-Job $p.job_url $p.name 'llm' $p.confidence $p.why
}

$plan = $jobs.Values | Sort-Object @{e='source';desc=$true}, @{e='confidence';desc=$true}, @{e='name'}

$out = [ordered]@{
    release_version = $discovery.version
    summary = [ordered]@{
        total_jobs = $plan.Count
        qa_doc_baseline = ($plan | Where-Object source -eq 'qa-doc').Count
        rule_matched = ($plan | Where-Object source -eq 'rule').Count
        llm_proposed = ($plan | Where-Object source -eq 'llm').Count
        total_files_evaluated = $totalFileChecks
        files_matched_by_rule = $ruleMatchCount
        files_unmatched = $unmatchedFiles.Count
    }
    plan = $plan
    unmatched_files_sample = $unmatchedFiles | Select-Object -First 30
}

$out | ConvertTo-Json -Depth 10 | Set-Content "$baseDir\plan.json" -Encoding utf8

Write-Host "Plan written: $($plan.Count) jobs ($($out.summary.qa_doc_baseline) qa-doc / $($out.summary.rule_matched) rule / $($out.summary.llm_proposed) llm)"
Write-Host "Files evaluated: $totalFileChecks; matched by rule: $ruleMatchCount; unmatched: $($unmatchedFiles.Count)"
