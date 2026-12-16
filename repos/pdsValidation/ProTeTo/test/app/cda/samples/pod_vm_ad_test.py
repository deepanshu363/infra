__copyright__ = "Copyright 2020, McAfee"
__author__ = "balu_thomas@mcafee.com"

from utils.logger import Log
from utils.ssh_connection import SshConnection
from utils.power_shell_connection import PowerShellConnection

"""
A sample script that can be used to send system commands to CDA POD VMs.
This will work from Clean Lab (Purple Zone) only.
"""

vm_ip_list = ["10.26.119.58"]

ad_username = "00Kintauto@00Kint.00K.local"
ad_password = "00Kintauto"

login_type = 'powershell'

# command = "hostname -f" # mac
command = "systeminfo | findstr /B /C:\"Domain\""  # windows
for vm in vm_ip_list:
    Log.info("Testing {}".format(vm))
    # this takes in the same kwargs as the WSMan object
    if login_type == 'ssh':
        ssh_obj = SshConnection(ip=vm, username=ad_username, password=ad_password)
        ssh_obj.connect()
        output = ssh_obj.execute_cmd(command)
        Log.info("Output: {}".format(output['output']).strip())
        ssh_obj.disconnect()
    else:
        ps_obj = PowerShellConnection(ip=vm, username=ad_username, password=ad_password)
        ps_obj.connect()
        # execute a cmd command
        output = ps_obj.execute_cmd(command)
        Log.info("Output: {}".format(output['output']).strip())
        ps_obj.disconnect()
    Log.info("----------------------------------------------------------------------------")
