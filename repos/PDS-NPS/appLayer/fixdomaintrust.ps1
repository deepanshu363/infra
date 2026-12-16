$secpasswd = ConvertTo-SecureString "Welcome2mcafee" -AsPlainText -Force
$credential = New-Object System.Management.Automation.PSCredential ("Administrator", $secpasswd)

Reset-ComputerMachinePassword -Server cdadc01.cda.bea.lab 
