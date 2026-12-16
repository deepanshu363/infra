# This script willl delete an artifact from the provided 
# ePO build so that it will not be returned in *.* queries

param
(
    [Parameter(Mandatory=$true)] $bstarServer,  # just the fqdn of the server. No protocol or port
    [Parameter(Mandatory=$true)] $epoBuild  # must be 5 part version ie: 5.10.0.3194.1
)


# Validate params
$hasError = $false
if( $bstarServer -match ':') {
    Write-Error "Invalid bstarServer. Value should be FQDN only. No protocols or ports."
    $hasError = $true
}
$parts = $epoBuild -split '\.'
if( $parts.count -ne 5) {
    ""
    Write-Error "Build number is not valid. Must be a five part build number. ex: 5.10.0.3194.1"
    $hasError = $true
}
if( $hasError) {
    exit
}

# Get needed info
$url = "https://{0}:9099/BASR/v2.0/BLSProxy/Projects/ePO/Builds?attr.Version={1}" -f $bstarServer, $epoBuild
$result = Invoke-RestMethod -Uri $url -Method Get -WebSession $session -ContentType $JSON_CONTENT

$hasID = [bool]( $result | Get-Member | Where-Object { $_.Name -match "BlsBuildId";  })
$hasArtifact = [bool]( $result | Get-Member | Where-Object { $_.Name -match "AIDa_EPOSetupExe" })

# Delete the artifact if we have the info we need
if( $hasID -and $hasArtifact) {
    $url = "https://{0}:9099/BASR/v2.0/BLSProxy/Builds/{1}/Attributes/AIDa_EPOSetupExe" -f $bstarServer, $result.BlsBuildId
    Invoke-RestMethod -Uri $url -Method Delete -WebSession $session -ContentType $JSON_CONTENT
} else {
    if( -not $hasID) {
        Write-Error "Build does not have property: BlsBuildId"
    }
    if( -not $hasArtifact) {
        Write-Error "Build does not have property: AIDa_EPOSetupExe"
    }
}
