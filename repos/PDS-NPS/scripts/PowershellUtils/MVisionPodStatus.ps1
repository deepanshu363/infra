# This script finds undeleted pod resources

Param(
  [string] $accessKey,       # REQUIRED: The AWS Access Key. Script will prompt if not specified on command line.
  [string] $secretKey,       # REQUIRED: The AWS Secret Key. Script will prompt if not specified on command line.
  [switch] $hideValidPods,   # OPTIONAL: If specified valid pods are not shown 
  [switch] $hideInvalidPods, # OPTIONAL: If specified invalid pods are not shown
  [switch] $InstallAWSPS     # This will install the AWS Powershell Module if not present.
)


########################################################
# Param Validation 
########################################################

# Install AWS module if requested
if( $InstallAWSPS.IsPresent) {
    Install-Module -Name AWSPowerShell
    exit
}

# Make sure AWSPowerShell
if( (Get-Module -ListAvailable AWSPowerShell).length -eq 0) {
    Write-Host -ForegroundColor Red "You do not have AWSPowerShell installed."
    "To install it run this script with the InstallAWSPS command line switch"
    "   AWSAccountLimits.ps1 -InstallAWSPS"
    exit
}

if( $accessKey.length -eq 0) {
    $key = Read-Host 'Enter Access Key' -AsSecureString
    $accessKey = [Runtime.InteropServices.Marshal]::PtrToStringAuto([Runtime.InteropServices.Marshal]::SecureStringToBSTR($key))
}

if( $secretKey.length -eq 0) {
    $key = Read-Host 'Enter Secret Key' -AsSecureString
    $secretKey = [Runtime.InteropServices.Marshal]::PtrToStringAuto([Runtime.InteropServices.Marshal]::SecureStringToBSTR($key))
}

if( $hideValidPods.IsPresent -and $hideInvalidPods.IsPresent) {
    "You can not have both hideValidPods and hideInvalidPods specified on the command line."
    exit
}

$regions = @("us-west-1", "us-west-2", "us-east-1", "us-east-2")
$CredProfile = "AWSAccountLimits"

# Add the access info to the secure store
Set-AWSCredential -AccessKey $accessKey -SecretKey $secretKey -StoreAs $CredProfile

########################################################
# Region Specific Resources
########################################################
$allPods = @()
$validPods = @()


# Loop over regions gathering info

foreach( $region in $regions) {
    $vpcNames = @()
    $localValidPods = @()
    foreach( $tags in (Get-EC2Vpc -ProfileName $CredProfile -region $region).Tags) { 
        foreach( $tag in $tags) {
              if( $tag.Key -and $tag.Value -and ($tag.Key -eq 'Name' -and $tag.Value.Substring(0,2) -eq 'aa') ) {
                 $vpcNames+= $tag.Value
            }
        }
    }

    $vpcCount = $vpcNames | Group-Object -Property { $_.Substring( 0, 5) } -NoElement

    # Find orphaned VPCs
    foreach(  $itm in $vpcCount) {
        if( $itm.Count -eq 1) {
            # Orphaned VPC
            $orphan = [Array]::Find( $vpcNames, [Predicate[string]]{ $args[0].Substring( 0, 5) -eq $itm.Name })
            $allPods+= New-Object -Type PSObject -Property @{
                'PodNum' = $itm.Name
                'Status' = 'Orphan'
                'Type' = 'VPC:VPC'
                'Name' = $orphan
                'Region' = $region
            }
        } else {
            # Valid Pod
            $localValidPods+= $itm.Name
            $allPods+= New-Object -Type PSObject -Property @{
                'PodNum' = $itm.Name
                'Status' = 'Valid'
                'Type' = 'Pod'
                'Name' = $itm.Name
                'Region' = $region
            }
        }
    }
    
    if( -not $hideInvalidPods.IsPresent) {
        
        # Get Orphaned Key Pairs
        $badKeys = Get-EC2KeyPair -ProfileName $CredProfile -region $region | Where-Object { $_.KeyName.Substring( 0, 2) -eq 'aa' } | Select-Object -Property KeyName
        foreach( $pod in $localValidPods) {
            # For each valid pod remove those keys from the list
            $badKeys = $badKeys | Where-Object { $_.KeyName.substring( 0, 5) -ne $pod }
        }
        foreach( $key in $badKeys) {
            $allPods+= New-Object -Type PSObject -Property @{
                    'PodNum' = $key.KeyName.Substring( 0, 5)
                    'Status' = 'Orphan'
                    'Type' = 'EC2:KeyPair'
                    'Name' = $key.KeyName
                    'Region' = $region
            }
        }

        # Get Orphaned Elastic IPs
        $badIPs = (Get-EC2Address -ProfileName $CredProfile -region $region).Tags | Where-Object { $_.Key -eq 'Name' -and $_.Value.Substring( 0, 2) -eq 'aa' } | Select-Object -Property Value
        foreach( $pod in $localValidPods) {
            # For each valid pod remove those IPs from the list
            $badIPs = $badIPs | Where-Object { $_.Value.substring( 0, 5) -ne $pod }
        }
        foreach( $ip in $badIPs) {
            $allPods+= New-Object -Type PSObject -Property @{
                    'PodNum' = $ip.Value.Substring( 0, 5)
                    'Status' = 'Orphan'
                    'Type' = 'EC2:ElasticIP'
                    'Name' = $ip.Value
                    'Region' = $region
            }
        }

        # Get Orphaned Launch Templates
        $badLaunchTemplates = Get-EC2Template -ProfileName $CredProfile -region $region | Where-Object { $_.LaunchTemplateName.Substring( 0, 2) -eq 'aa' } | Select-Object -Property LaunchTemplateName
        foreach( $pod in $localValidPods) {
            # For each valid pod remove those tempaltes from the list
            $badLaunchTemplates = $badLaunchTemplates | Where-Object { $_.LaunchTemplateName.substring( 0, 5) -ne $pod }
        }
        foreach( $blt in $badLaunchTemplates) {
            $allPods+= New-Object -Type PSObject -Property @{
                    'PodNum' = $blt.LaunchTemplateName.Substring( 0, 5)
                    'Status' = 'Orphan'
                    'Type' = 'EC2:LaunchTemplate'
                    'Name' = $blt.LaunchTemplateName
                    'Region' = $region
            }
        }

        # Get Orphaned Auto Scaling Groups
        $badASGroups = Get-ASAutoScalingGroup -ProfileName $CredProfile -region $region | Where-Object { $_.AutoScalingGroupName.Substring( 0, 2) -eq 'aa' } | Select-Object -Property AutoScalingGroupName
        foreach( $pod in $localValidPods) {
            # For each valid pod remove those configs from the list
            $badASGroups = $badASGroups | Where-Object { $_.AutoScalingGroupName.substring( 0, 5) -ne $pod }
        }
        foreach( $group in $badASGroups) {
            $allPods+= New-Object -Type PSObject -Property @{
                    'PodNum' = $group.AutoScalingGroupName.Substring( 0, 5)
                    'Status' = 'Orphan'
                    'Type' = 'EC2:AutoScalingGroup'
                    'Name' = $group.AutoScalingGroupName
                    'Region' = $region
            }
        }

        # Get Orphaned Auto Scale Launch Configs
        $badASLaunchConfigs = Get-ASLaunchConfiguration -ProfileName $CredProfile -region $region | Where-Object { $_.LaunchConfigurationName.Substring( 0, 2) -eq 'aa' } | Select-Object -Property LaunchConfigurationName
        foreach( $pod in $localValidPods) {
            # For each valid pod remove those configs from the list
            $badASLaunchConfigs = $badASLaunchConfigs | Where-Object { $_.LaunchConfigurationName.substring( 0, 5) -ne $pod }
        }
        foreach( $template in $badASLaunchConfigs) {
            $allPods+= New-Object -Type PSObject -Property @{
                    'PodNum' = $template.LaunchConfigurationName.Substring( 0, 5)
                    'Status' = 'Orphan'
                    'Type' = 'EC2:AutoScaleLaunchConfig'
                    'Name' = $template.LaunchConfigurationName
                    'Region' = $region
            }
        }

    }


    $validPods+= $localValidPods
}

########################################################
# Account Wide Resources
########################################################
if( -not $hideInvalidPods.IsPresent) {
    # Get Lists of Resources
    $badBuckets  = Get-S3Bucket      -ProfileName $CredProfile | Where-Object { $_.BucketName -match "-aa[0-9][0-9a-zA-Z][0-9a-zA-Z]" } | Select-Object -Property BucketName
    $badUsers    = Get-IAMUserList   -ProfileName $CredProfile | Where-Object { $_.UserName -match "aa[0-9][0-9a-zA-Z][0-9a-zA-Z]-" }   | Select-Object -Property UserName
    $badRoles    = Get-IAMRoleList   -ProfileName $CredProfile | Where-Object { $_.RoleName -match "aa[0-9][0-9a-zA-Z][0-9a-zA-Z]-" }   | Select-Object -Property RoleName
    $badPolicies = Get-IAMPolicyList -ProfileName $CredProfile | Where-Object { $_.PolicyName -match "aa[0-9][0-9a-zA-Z][0-9a-zA-Z]-" } | Select-Object -Property PolicyName
    $badProfiles = Get-IAMInstanceProfileList -ProfileName $CredProfile | Where-Object { $_.InstanceProfileName -match "aa[0-9][0-9a-zA-Z][0-9a-zA-Z]-" } | Select-Object -Property InstanceProfileName
    # The CFDist call is different from the others above. It requires a reqion for the call to be run from. The check is still account wide even though a region is specified.
    $badCFDists  = Get-CFDistributionList     -ProfileName $CredProfile -Region us-west-1 | Where-Object { $_.Comment -match "aa[0-9][0-9a-zA-Z][0-9a-zA-Z]-" } | Select-Object -Property Comment
    

    # Remove valid pod data from the lists of resources
    foreach( $pod in $validPods) {
        $badBuckets  = $badBuckets  | Where-Object { $_.BucketName -notmatch "-"+$pod }
        $badUsers    = $badUsers    | Where-Object { $_.UserName -notmatch $pod+"-" }
        $badRoles    = $badRoles    | Where-Object { $_.RoleName -notmatch $pod+"-" }
        $badPolicies = $badPolicies | Where-Object { $_.PolicyName -notmatch $pod+"-" }
        $badProfiles = $badProfiles | Where-Object { $_.InstanceProfileName -notmatch $pod+"-" }
        $badCFDists  = $badCFDists  | Where-Object { $_.Comment -notmatch $pod+"-" }
    }

    # Bad Buckets
    foreach( $bucket in $badBuckets) {        
        # Filter buckets that actually do not exist (i.e will be eventually "fully deleted" by AWS)
        try {
            Get-S3BucketLocation -ProfileName $CredProfile -BucketName $bucket.BucketName
        }
        catch {
            if ($_.Exception.Message -like "*bucket does not exist") {
                Write-Host (" # Ignoring s3 bucket:""{0}"", reason:""{1}""" -f ($bucket.BucketName.ToUpper(), $_.Exception.Message))
                continue
            }
        }

        # Get the pod number
        $bucket.BucketName -match "-aa[0-9][0-9a-zA-Z][0-9a-zA-Z]" > $null
        $podNum = ($matches.0).Substring( 1,5) # $matches is the internal powershell var for storing match results
        $allPods+= New-Object -Type PSObject -Property @{
            'PodNum' = $podNum
            'Status' = 'Orphan'
            'Type' = 'S3:Bucket'
            'Name' = $bucket.BucketName
            'Region' = "Account"
        }
    }

    # Bad Users
    foreach( $user in $badUsers) {
        $user.UserName -match "aa[0-9][0-9a-zA-Z][0-9a-zA-Z]-" > $null
        $podNum = ($matches.0).Substring( 0,5) # $matches is the internal powershell var for storing match results
        $allPods+= New-Object -Type PSObject -Property @{
            'PodNum' = $user.UserName.Substring( 0, 5)
            'Status' = 'Orphan'
            'Type' = 'IAM:USER'
            'Name' = $user.UserName
            'Region' = "Account"
        }
    }

    # Bad Roles
    foreach( $role in $badRoles) {
        # Get the pod number
        $role.RoleName -match "aa[0-9][0-9a-zA-Z][0-9a-zA-Z]-" > $null
        $podNum = ($matches.0).Substring( 0,5) # $matches is the internal powershell var for storing match results
        $allPods+= New-Object -Type PSObject -Property @{
            'PodNum' = $podNum
            'Status' = 'Orphan'
            'Type' = 'IAM:Role'
            'Name' = $role.RoleName
            'Region' = "Account"
        }
    }

    # Bad Policies
    foreach( $policy in $badPolicies) {
        # Get the pod number
        $policy.PolicyName -match "aa[0-9][0-9a-zA-Z][0-9a-zA-Z]-" > $null
        $podNum = ($matches.0).Substring( 0,5) # $matches is the internal powershell var for storing match results
        $allPods+= New-Object -Type PSObject -Property @{
            'PodNum' = $podNum
            'Status' = 'Orphan'
            'Type' = 'IAM:Policy'
            'Name' = $policy.PolicyName
            'Region' = "Account"
        }
    }

    # Bad Instance Profiles
    foreach( $profile in $badProfiles) {
        # Get the pod number
        $profile.InstanceProfileName -match "aa[0-9][0-9a-zA-Z][0-9a-zA-Z]-" > $null
        $podNum = ($matches.0).Substring( 0,5) # $matches is the internal powershell var for storing match results
        $allPods+= New-Object -Type PSObject -Property @{
            'PodNum' = $podNum
            'Status' = 'Orphan'
            'Type' = 'IAM:InstanceProfile'
            'Name' = $profile.InstanceProfileName
            'Region' = "Account"
        }
    }

    # Bad Cloudfront Dists
    foreach( $dist in $badCFDists) {
        # Get the pod number
        $dist.Comment -match "aa[0-9][0-9a-zA-Z][0-9a-zA-Z]-" > $null
        $podNum = ($matches.0).Substring( 0,5) # $matches is the internal powershell var for storing match results
        $allPods+= New-Object -Type PSObject -Property @{
            'PodNum' = $podNum
            'Status' = 'Orphan'
            'Type' = 'CF:CloudFrontDistribution'
            'Name' = $dist.Comment
            'Region' = "Account"
        }
    }
}

########################################################
# Display and Cleanup
########################################################
if( $hideValidPods.IsPresent) {
    $allPods | Where-Object { $_.Status -eq 'Orphan' } | Select-Object 'Region', 'Status', 'Type', 'PodNum', 'Name' | Sort-Object -Property 'Region', 'Type', 'PodNum', 'Name' | Format-Table
} elseif ($hideInvalidPods.IsPresent) {
    $allPods | Where-Object { $_.Status -eq 'Valid' } | Select-Object 'Region', 'Status', 'Type', 'PodNum', 'Name' | Sort-Object -Property 'Region', 'Type', 'PodNum', 'Name' | Format-Table
} else {
    $allPods | Select-Object 'Region', 'Status', 'Type', 'PodNum', 'Name' | Sort-Object -Property 'Region', 'Status', 'Type', 'PodNum', 'Name' | Format-Table
}
Remove-AWSCredentialProfile -ProfileName $CredProfile -Force