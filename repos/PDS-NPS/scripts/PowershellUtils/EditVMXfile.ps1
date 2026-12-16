#Vcenter
$viServer  ="cda-vc01.beaeng.mfeeng.org"
$viUser = "*****"
$viPass = "*****"

$vconnect = Connect-VIServer -server $viServer -Protocol "https" -User $viUser -Password $viPass |Out-Null

$destfolder = "LVSTintri08"
$vmName = "CDA-Mac*-en-US"
$vms = Get-VM $vmName -Location $destfolder

#Below code will edit vmx file for all MAC Vms and set the hw.model
$vms| %{

    $vmx = New-Object VMware.Vim.VirtualMachineConfigSpec

    $vmx.extraConfig += New-Object VMware.Vim.OptionValue

    $vmv = $_ | Get-View
   
    # changing the Model Identifier to "MacBookPro13,2"
    $vmx.extraConfig[0].key = "hw.model"
    $vmx.extraConfig[0].value = "MacBookPro13,2"
    ($vmv).ReconfigVM_Task($vmx)

    $vmx.extraConfig[0].key = "board-id"
    $vmx.extraConfig[0].value = "Mac-66E35819EE2D0D05"
    ($vmv).ReconfigVM_Task($vmx)
    # Remove special characters from serial number.
    $vmx.extraConfig[0].key = "hw.model.reflectHost"
    $vmx.extraConfig[0].value = "TRUE"
    ($vmv).ReconfigVM_Task($vmx)

    $vmx.extraConfig[0].key = "serialNumber.reflectHost"
    $vmx.extraConfig[0].value = "TRUE"
    ($vmv).ReconfigVM_Task($vmx)

}