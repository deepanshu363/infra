
param (
    [Parameter(Mandatory=$false)][string]$domain,
    [Parameter(Mandatory=$false)][string]$user
)

$MyInvocation.MyCommand.Name

if( [string]::IsNullOrEmpty($domain) -Or [string]::IsNullOrEmpty($name) )
{
    Write-Host "$( Get-Date ) Setting ACLs on c:\Automation folder for Everyone"
    Try
    {
        $everyoneUser = New-Object System.Security.Principal.SecurityIdentifier("S-1-1-0")
        $everyoneRule = New-Object System.Security.AccessControl.FileSystemAccessRule($everyoneUser, "FullControl", "Allow")

        $acl = Get-ACL c:\Automation
        $acl.SetAccessRule($everyoneRule)

        foreach ($file in $( Get-ChildItem C:\Automation -recurse ))
        {
            Set-ACL -Path $File.Fullname -AclObject $acl
        }
    }
    Catch
    {
        Write-Host "$( Get-Date ) Error setting ACLs on c:\Automation for Everyone. Hopefully not a big deal..."
    }
}
else
{
    Write-Host "$( Get-Date ) Setting ACLs on c:\Automation folder for domain user $domain\$user"
    Try
    {
        $domainRule = New-Object System.Security.AccessControl.FileSystemAccessRule("$domain\$user", "FullControl", "Allow")

        $acl = Get-ACL c:\Automation
        $acl.SetAccessRule($domainRule)

        foreach ($file in $( Get-ChildItem C:\Automation -recurse ))
        {
            Set-ACL -Path $File.Fullname -AclObject $acl
        }
    }
    Catch
    {
        Write-Host "$( Get-Date ) Error setting ACLs on c:\Automation for the domain user. Hopefully not a big deal..."
    }
}
