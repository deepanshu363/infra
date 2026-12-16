import unittest
from lib.cda.api.services import CdaApi
from test.app.cda.sanity_tests.input_config.cda_portal_cda_viewer import CdaPortalCred
from lib.cda.nra.services import NRAApi
import os
import time

guid = ""
linux_cmd = 'python3 --version'
example_windows_cmd = 'c:\\windows\\system32\\cmd.exe /c "systeminfo | findstr /B /C:\"Domain\" /C:\"Host Name:\""'
machines_to_exclude = ["EPO", "SQL"]

username, password = CdaPortalCred.get_cred()
api_service = CdaApi(username=username, password=password)
ip_addresses = api_service.get_pod_machines_info(guid=guid, include_ctrl=False)

for machine in ip_addresses:
    ip = machine.get('IP')
    machine_name = machine.get('Machine_Name')
    print(f"Machine Name:{machine_name}")
    os.environ['no_proxy'] = machine.get('IP')
    if not any(x in machine_name for x in machines_to_exclude):
        nra_obj = NRAApi(ip)
        res = nra_obj.nra_async_execute(request_input=linux_cmd)
        time.sleep(5)
        res = nra_obj.downloading_a_file(filename=res['response']['OutputFile'])
        print(f"response: {res}")

if __name__ == '__main__':
    unittest.main()
