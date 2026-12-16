# ==========================================
# Auto Format E Drive (MBR Version)
# ==========================================

Write-Output "Starting disk auto-format (MBR)..."

# Wait a few seconds for disk to appear
Start-Sleep -Seconds 5

# Find non-OS disk (avoid Disk 0)
$disk = Get-Disk | Where-Object {
    $_.Number -ne 0 -and
            $_.Size -gt 1GB
} | Select-Object -First 1

if ($null -eq $disk) {
    Write-Output "No secondary disk found. Exiting."
    exit 0
}

Write-Output "Disk found: Number=$($disk.Number) PartitionStyle=$($disk.PartitionStyle) Status=$($disk.OperationalStatus)"

# Bring disk online if needed
if ($disk.OperationalStatus -eq 'Offline') {
    Set-Disk -Number $disk.Number -IsOffline $false
}

# Remove read-only if needed
Set-Disk -Number $disk.Number -IsReadOnly $false -ErrorAction SilentlyContinue

# Refresh disk object
$disk = Get-Disk -Number $disk.Number

# If RAW ? initialize as MBR
if ($disk.PartitionStyle -eq 'RAW') {

    Write-Output "Initializing disk as MBR..."
    Initialize-Disk -Number $disk.Number -PartitionStyle MBR -ErrorAction Stop

    $partition = New-Partition `
        -DiskNumber $disk.Number `
        -UseMaximumSize `
        -DriveLetter E

    Format-Volume `
        -Partition $partition `
        -FileSystem NTFS `
        -NewFileSystemLabel "Automation" `
        -Confirm:$false `
        -Force

    Write-Output "Disk initialized and formatted successfully as E:"
    exit 0
}

# If already MBR but no volume
$volume = Get-Volume -DiskNumber $disk.Number -ErrorAction SilentlyContinue

if (-not $volume) {

    Write-Output "Disk has partition table but no volume. Creating partition..."

    $partition = New-Partition `
        -DiskNumber $disk.Number `
        -UseMaximumSize `
        -DriveLetter E

    Format-Volume `
        -Partition $partition `
        -FileSystem NTFS `
        -NewFileSystemLabel "Automation" `
        -Confirm:$false `
        -Force

    Write-Output "Partition created and formatted as E:"
    exit 0
}

Write-Output "Disk already formatted. Nothing to do."
exit 0