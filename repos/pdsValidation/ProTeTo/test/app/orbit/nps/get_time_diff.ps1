[CmdletBinding(PositionalBinding = $false)]
param
(
    [Parameter(Mandatory = $true)][ValidateNotNullOrEmpty()][String] $dirPath='C:\Workspace\NPS_StressTest\linux\',
    [Parameter(Mandatory = $true)][ValidateNotNullOrEmpty()][String] $filter='timestamp.txt',
    [Parameter(Mandatory = $true)][ValidateNotNullOrEmpty()][String] $csvName='linux.csv'
)


$files_path = Get-ChildItem -Path $dirPath -Filter $filter -Recurse | foreach { ($_.PSPath -split "::")[1] }

$data_map = @{}
foreach ($file in $files_path){
    $dir_name = [int]((Split-Path $file -Parent)-replace '.*\\' -split '_')[0]

	$start_time = ""
    $end_time = ""
    $timestamp = @()
    $file_content = Get-Content -Path $file
	if ($file_content[0].contains("Test Start Time :")){
        $start_time = $file_content[0].Split(":",2)[1].Trim()
    }
    if ($file_content[1].contains("Test End Time :")){
        $end_time = $file_content[1].Split(":",2)[1].Trim()
    }
    $time_diff = New-TimeSpan -Start $start_time -End $end_time
    $time_diff = [math]::Round($time_diff.TotalMinutes,2)
    Write-Output $time_diff
    $data_map.Add($dir_name, $time_diff)
}

$data_map = $data_map.GetEnumerator() | Sort-Object -Property key
Write-Output $data_map
$csv_file_path = $dirPath + "\\" + $csvName
#$data_map | Export-Csv -Path C:\Workspace\NPS_StressTest\Test.csv -NoTypeInformation
Add-Content -Path $csv_file_path  -Value '"Nodes","Time_Taken_in_Minutes"'

$time_array = @()
foreach ($kvp in $data_map.GetEnumerator()){
    $time_array += "$($kvp.Key), $($kvp.Value)"
}

$time_array | foreach { Add-Content -Path  $csv_file_path -Value $_ }