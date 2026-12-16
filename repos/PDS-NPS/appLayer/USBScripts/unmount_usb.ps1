$vol = get-wmiobject -Class Win32_Volume | where FileSystem -eq 'FAT32' | where{$_.Name -eq 'U:\'}
$vol.DriveLetter = $null
$vol.Put()
$vol.Dismount($false, $false)