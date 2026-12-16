
 $bootstrapdir= 'C:\Automation'
 $file = 'GetNRABootstrap.bat'

 if( Test-Path $bootstrapdir'\GetNRABootstrap.bat'){
    write-host 'file exists'
 }
 else {
     if( Test-Path 'C:\Program Files\VMware\VMware Tools'){
         cd 'C:\Program Files\VMware\VMware Tools'
     } else {
         cd 'C:\Program Files (x86)\VMware\VMware Tools'
     }

     $command = '.\rpctool "info-get guestinfo.cda.controller.ip"'
     $result = iex $command

     IF([string]::IsNullOrEmpty($result)){
        write-host "string is empty $result"
     }
     else
     {
        write-host $result
     }
     $r = [System.Net.WebRequest]::Create("http://${result}:7071/v1/PodDeployment/GetNRABootstrap");
     $resp = $r.GetResponse();
     $respstream = $resp.GetResponseStream();
     $sr =new-object System.IO.StreamReader $respstream;
     $output = $sr.ReadToEnd();
     write-host $output
     $output | Set-Content GetNRABootstrap.bat
	 Set-Content -Path $bootstrapdir'\GetNRABootstrap.bat' -Value $output -Force
	 #Set-Content -Path $bootstrapdir'\file.bat' -Value 'echo hello world' -Force
 }
 
 cmd.exe /C $bootstrapdir'\GetNRABootstrap.bat'
 
 