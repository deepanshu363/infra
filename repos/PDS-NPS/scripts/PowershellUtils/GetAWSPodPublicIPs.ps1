# This script finds undeleted pod resources

Param(
  [string] $podNumbers,    # comma delimited list of pod numbers
  [switch] $InstallAWSPS   # This will install the AWS Powershell Module if not present.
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

if( $podNumbers.length -eq 0) {
    Write-Host -ForegroundColor Red "Missing Param podNumbers"
    exit
}
$pods = $podNumbers.Replace(' ','').Split(",")

########################################################
# Loop Over The Pods and Get Info
########################################################
$machines = @()
foreach( $pod in $pods) {
    $controller = $pod + "ctrl"

    try {
    $url = "http://" + "$controller" + ":7071/v1/Remoting/Execute?hostName=$controller&timeout=60&prependCmd=true"
    $body = @{ command="type c:\\Automation\\AWS\\credentials.tfvars"; }
    $response = Invoke-RestMethod -Method POST -Uri $url -Body ($body|ConvertTo-Json)
    $accountnum = $response.stdout.Replace(' ','').Split('=')[1].Split('"')[1]
    $accesskey = $response.stdout.Replace(' ','').Split('=')[2].Split('"')[1]
    $secretkey = $response.stdout.Replace(' ','').Split('=')[3].Split('"')[1]

    $url = "http://" + "$controller" + ":7071/v1/Remoting/Execute?hostName=$controller&timeout=60&prependCmd=true"
    $body = @{ command="find ""set AWS_DEFAULT_REGION"" c:\\Automation\\AWS\\apply.bat"; }
    $response = Invoke-RestMethod -Method POST -Uri $url -Body ($body|ConvertTo-Json)
    $region = $response.stdout.split('=')[1]
    }
    catch { 
        "Unable to connect to conttoller $controller"
        continue
    }



    # Filters are case sensitive
    $filterlower = @(
        @{
            name = 'tag:Name'
            values = "aa$($pod.tolower())*"
        }
    )
    $filterupper = @(
        @{
            name = 'tag:Name'
            values = "aa$($pod.toupper())*"
        }
    )


   # Get the public IP addresses
   $ips = (Get-EC2Address -AccessKey $accesskey -SecretKey $secretkey -Filter $filterlower -Region $region).PublicIp
   if( $ips.Length -gt 0) {
        foreach( $ip in $ips) {
            "$region  $accountnum  $pod  $ip"
        }
    } else {
        $ips = (Get-EC2Address -AccessKey $accesskey -SecretKey $secretkey -Filter $filterupper -Region $region).PublicIp
        if( $ips.Length -gt 0) {
            foreach( $ip in $ips) {
                "$region  $accountnum  $pod  $ip"
            }
        } else {
            "$region  $accountnum  $pod  No IP Addresses Found"
        }
    }
}
