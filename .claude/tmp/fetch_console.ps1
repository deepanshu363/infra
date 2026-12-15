param([string]$Url,[string]$Out,[int]$MaxIter=300)
$ErrorActionPreference='Stop'
. C:\Users\DeepanshuAggarwal\jarvis\.claude\scripts\load-env.ps1
[System.Net.ServicePointManager]::ServerCertificateValidationCallback = {$true}
[Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12
$pair="$($env:JENKINS_USER):$($env:JENKINS_TOKEN)"
$basic=[Convert]::ToBase64String([Text.Encoding]::ASCII.GetBytes($pair))
if(Test-Path $Out){Remove-Item $Out}
New-Item -ItemType File -Force $Out | Out-Null
$start=0
$iter=0
while($iter -lt $MaxIter){
  $iter++
  $u="$Url/logText/progressiveText?start=$start"
  $req=[System.Net.HttpWebRequest]::Create($u)
  $req.Headers.Add('Authorization',"Basic $basic")
  $req.Timeout=180000
  $req.ReadWriteTimeout=180000
  $req.KeepAlive=$false
  try{
    $resp=$req.GetResponse()
    $more=$resp.Headers['X-More-Data']
    $newSize=$resp.Headers['X-Text-Size']
    $stream=$resp.GetResponseStream()
    $ms=New-Object IO.MemoryStream
    $stream.CopyTo($ms)
    $bytes=$ms.ToArray()
    $stream.Close()
    $ms.Close()
    $resp.Close()
    $text=[Text.Encoding]::UTF8.GetString($bytes)
    [IO.File]::AppendAllText($Out,$text)
    $msg = "iter " + $iter + ": got " + $bytes.Length + " bytes, size=" + $newSize + ", more=" + $more
    Write-Host $msg
    if($newSize){ $start=[int]$newSize }
    if($more -ne 'true'){ break }
  } catch {
    $errMsg = "err iter " + $iter + " at " + $start + " : " + $_.Exception.Message
    Write-Host $errMsg
    Start-Sleep -Seconds 3
    if($iter -gt 5 -and $bytes.Length -eq 0){ break }
  }
}
Write-Host "final start=$start file=$((Get-Item $Out).Length)"
