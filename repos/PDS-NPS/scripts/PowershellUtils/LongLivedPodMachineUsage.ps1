# This script will get the last login date for the provided long lived pods. If not input params are given it will get 
# the data for all long lived pods. Getting the info for all pods take a really long time (24-48 hours). The script will
# prompt for vCenter login as well as database login. Output is written to LongLivedPodInfo.txt in the directory the scipt
# is run from. The file will be ovewritten so if you have run the script before make a copy of the old output if you want it.

param(
    [Parameter(Mandatory=$false)]
    [string]$paramPodNums,   # commma delimeted list of pod numbers to process

    [Parameter(Mandatory=$false)]
    [string]$paramPodNumsCSV # file with commma delimeted list of pod numbers to process
)


$majorVer = $PSVersionTable.PSVersion.Major
if( 7 -gt $majorVer) {
    "This script requires Powershell 7 or greater"
    exit
}

$vCenters= @('cda-vc01.beaeng.mfeeng.org', 'cda-vc02.beaeng.mfeeng.org')
$dbServer= 'cdasqlprod001.beaeng.mfeeng.org'


$vcCreds= Get-Credential -Message "Enter vCenter login creds"
$dbCreds= Get-Credential -Message "Enter database login creds"

####################################################################
# PROCESS PARAMETERS
####################################################################


$podNums= ''
$aPods= @()

if ($PSBoundParameters.ContainsKey('paramPodNums')) {
    $aPods= ($paramPodNums.Replace( ' ' ,'')) -split ',' 
}

if ($PSBoundParameters.ContainsKey('paramPodNumsCSV')) {
    if( Test-Path -Path $paramPodNumsCSV) {
        foreach($line in Get-Content $paramPodNumsCSV) {
            if( 0 -lt $line.Length) {
                $aPods+= ($line.Replace( ' ' ,'')) -split ',' 
            }
        } 
    } else {
        "Can't find file $paramPodNumsCSV"
        exit
    }
}

if( 0 -lt $aPods.Count){
    $podNums= "'{0}'" -f ($aPods -join "','")
}

####################################################################
# DATABASE
####################################################################
# SQL Connections
$dbUser= $dbCreds.username
$dbPass= [Runtime.InteropServices.Marshal]::PtrToStringAuto([Runtime.InteropServices.Marshal]::SecureStringToBSTR($dbCreds.password)); 

# Query
$where = ' WHERE l.Completed = 0 and l.IsLLP = 1 '
if( 0 -lt $podNums.Length){
    $where= $where + ' AND l.podNumber IN (' + $podNums + ')'
}
$order = ' ORDER BY l.PodNumber'

$sql= @'
    SELECT m.MachineName, m.osType, JSON_VALUE(ResolvedPodBuildJSON,'$.VCenterInfo.VCenterHostname') AS vCenter, u.Email, l.Created
    FROM CDALeases l
    INNER JOIN PortalUsers u ON u.Id = l.leaseRequestor_ID
    INNER JOIN JMS.JobQueue q
    ON l.jmsID = q.JobID
    CROSS APPLY OPENJSON (ResolvedPodBuildJSON, '$.machines')
	    WITH(
		    MachineName varchar (200) '$.vsphereName',
            osType varchar (200) '$.os_type'
	    ) as m    
'@
$sql+= $where
$sql+= $order

# Open connection
$connStr= "Server=$dbServer; Database=CDA; User ID=$dbUser; Password=$dbPass;"
$sqlConn= New-Object System.Data.SqlClient.SqlConnection($connStr)
$sqlConn.Open()

# Get data
$sqlCmd= $sqlConn.CreateCommand()
$sqlCmd.CommandText = $sql
$sqlAdpt= New-Object System.Data.SqlClient.SqlDataAdapter $sqlCmd
$sqlData= New-Object System.Data.DataSet
$sqlAdpt.Fill($sqlData) | out-null

$LongLivedVMs= @()
foreach( $row in $sqlData.Tables[0]) {
    $LongLivedVMs+= New-Object -Type PSObject -Property @{
        'name'= $row.MachineName
        'os'  = $row.osType
        'vc'  = $row.vCenter -replace 'https://', ''
        'email' = $row.Email
        'created'= $row.Created
    }
}
$sqlConn.Close()


####################################################################
# LOOP OVER MACHINES
####################################################################
$machineInfo= @()
$dateformat= "yyyy-MM-dd HH:mm:ss"
$rowCount= $sqlData.Tables[0].Rows.Count
$rowCurrent= 0
$podCurrent= ""
$vSphereName = ""
$vSphereConn
$outfile = ".\LongLivedPodInfo.txt"
foreach( $LongLivedVM in $LongLivedVMs) {
    if( 0 -eq $rowCurrent % 10){
        "Processing row $($rowCurrent+1) of $rowCount"
    }
    $rowCurrent++

    $machine= $LongLivedVM.name
    $os=  $LongLivedVM.os
    $email= $LongLivedVM.email
    $created= [datetime]$LongLivedVM.created
    $pod= (-join $machine[0..2])
    $controller = $pod + 'CTRL'
    $url= "http://" + "$controller" + ".cda.bea.lab:7071/v1/Remoting/Execute?hostName=$machine&timeout=60&prependCmd=true"

    # If we are seeing a new pod then write the previous pod to the output file
    if( $pod -ne $podCurrent){
        if( "" -eq $podCurrent){
            'PodNumber, Machine, State, Date' | Out-File -FilePath $outfile -Force  # Write header
        } else {
            $machineInfo | Select-Object 'PodNumber', 'Machine', 'State', 'Date', 'Email' | Export-Csv -Path $outfile -NoTypeInformation -Append -NoHeader
            $machineInfo= @() # clear the array 
        }

    }
    $podCurrent= $pod



    # Set VC connection if not already connected. There is overhead in this but timeouts 
    # were happing because the script runs for so long so this is a necessary evil
    $vc= $LongLivedVM.vc
    if( $vSphereName -ne $vc){
        # if this is the first connection then don't close the old one
        if( "" -ne $vSphereName) {
            Disconnect-VIServer -Server $vSphereConn -Confirm:$false | Out-Null
        }

        # vCenter Connection
        Set-PowerCLIConfiguration -InvalidCertificateAction Ignore -Scope Session -Confirm:$false -DefaultVIServerMode Multiple -ParticipateInCEIP $false | Out-Null
        $vSphereConn= Connect-VIServer -Server $vc -Credential $vcCreds
        $vSphereName= $vc
    }
 
#DEBUG-----------------------------------------
    $machine

    $vm= Get-VM -Name $machine
    if( $vm.powerstate -eq "poweredon") {
        if( 'windows' -eq $os) {
            $command= 'powershell -file \\CDAFILESRV001\SharedData\wsmith\last_rdp.ps1'
            $body= @{ command="$command"; }
            try{
                $response= Invoke-RestMethod -Method POST -Uri $url -Body ($body|ConvertTo-Json) -TimeoutSec 120

                #response will look something like this, only one row
                #2024-12-13 03:31:49, cdaauto
                #
                #or resonse will look something like this if no RDP connections have been made
                #Get-WinEvent : No events were found that match the specified selection criteria.
                #At \\CDAFILESRV001\SharedData\wsmith\last_rdp.ps1:1 char:1
                #+ Get-WinEvent -MaxEvents 1 -FilterHashtable @{LogName='Microsoft-Windo ...
                #+ ~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~
                #    + CategoryInfo          : ObjectNotFound: (:) [Get-WinEvent], Exception
                #    + FullyQualifiedErrorId : NoMatchingEventsFound,Microsoft.PowerShell.Commands.GetWinEventCommand
                
                # If line starts with 202 then assume we have a valid date. This check will break in 2030. If we are steal dealing with 
                # long lived pods taking up too much disk space in 2030 then we probably have bigger problems than this date check.
                if( '202' -eq $response.stdOut.Substring(0,3)) {
                    $date= (($response.stdOut -split ",")[0])
                    $vmDatetime = [datetime]$date

                    # some of the base images have a last connection stored in the logs. This can cause last connection to be from before
                    # the pod was created. If the last connection date was earlier than pod create date we set it to no last connection
                    if( $vmDatetime -le $created) {
                        $date= '0'
                    } 
                } else {
                    $date= '0'
                }

                $machineInfo+= New-Object -Type PSObject -Property @{
                    'PodNumber' = $pod
                    'Machine'   = $machine
                    'State'     = $vm.powerstate
                    'Date'      = $date
                    'Email'     = $email
                }
            }
            catch {
                    $machineInfo+= New-Object -Type PSObject -Property @{
                        'PodNumber' = $pod
                        'Machine'   = $machine
                        'State'     = $_.ToString()
                        'Date'      = 0
                        'Email'     = $email
                    }
            }

        } elseif( 'linux' -eq $os) { 
            $command= 'sh -c "lastlog | grep 202[4-9]"'
            $body= @{ command="$command"; }
            try {
                $response= Invoke-RestMethod -Method POST -Uri $url -Body ($body|ConvertTo-Json) -TimeoutSec 120

                #response will look something like the below, could be many rows
                #gdm              tty1                      Fri Dec 13 23:00:24 +0000 2024
                #appsadm          pts/0    10.92.76.41      Fri Oct 11 15:58:55 +0000 2024

                $maxdate= Get-Date 0
                if( 0 -ne $response.stdOut.length){  # if there has not been an SSH connection then stdOut will be empty
                    $logins= $response.stdOut -split '\n' # break text blob into lines
                    foreach( $line in $logins){
                        $chunks= $line -split "\s+" # break apart the line so we can grab date pieces
                        $len = $chunks.Length
                        $year= $chunks[$len-1]
                        $month= $chunks[$len-5]
                        $day= $chunks[$len-4]
                        $time= $chunks[$len-3]
                        $datestring= "$month $day, $year $time"
                        $date= Get-Date $datestring
                        if( $date -gt $maxdate){
                            $maxdate = $date
                        }
                    }
                }
                
                if( $maxdate -eq (Get-Date 0)){
                    $date = '0'
                } else {
                    # some of the base images have a last connection stored in the logs. This can cause last connection to be from before
                    # the pod was created. If the last connection date was earlier than pod create date we set it to no last connection
                    if( $date -le $created) {
                        $date= '0'
                    } else {
                        $date = $maxdate.ToString( $dateformat)
                    }
                }

                $machineInfo+= New-Object -Type PSObject -Property @{
                    'PodNumber' = $pod
                    'Machine'   = $machine
                    'State'     = $vm.powerstate
                    'Date'      = $date
                    'Email'     = $email
                }
            }
            catch {
                $machineInfo+= New-Object -Type PSObject -Property @{
                    'PodNumber' = $pod
                    'Machine'   = $machine
                    'State'     = $_.ToString()
                    'Date'      = 0
                    'Email'     = $email
                }
            }
                
        } else {
            $machineInfo+= New-Object -Type PSObject -Property @{
                    'PodNumber' = $pod
                    'Machine'   = $machine
                    'State'     = 'MacNotAlowed'
                    'Date'      = 0
                    'Email'     = $email
            }
        }
    } else {
        #Get the date when the VM was powerd off
        $date= (Get-VIevent -Entity $vm -MaxSamples ([int]::MaxValue) |
            where{$_ -is [VMware.Vim.VmPoweredOffEvent]} |
                Sort-Object -Property CreatedTime)[-1].CreatedTime

        $machineInfo+= New-Object -Type PSObject -Property @{
            'PodNumber' = $pod
            'Machine'   = $machine
            'State'     = $vm.powerstate
            'Date'      = $date.ToString( $dateformat)
            'Email'     = $email
        }
    }
}

# Final Cleanup
$machineInfo | Select-Object 'PodNumber','Machine','State','Date' | Export-Csv -Path $outfile -NoTypeInformation -Append -NoHeader
Disconnect-VIServer -Server $vSphereConn -Confirm:$false 


