__copyright__ = "Copyright 2020, McAfee"

from lib.cda.api.services import CdaApi
import os
from test.app.cda.unit_tests.input_config.cda_portal_cda_viewer import CdaPortalCred
dir_path = os.path.dirname(os.path.realpath(__file__))

username, password = CdaPortalCred.get_cred()
cdaApiObj = CdaApi('', "")

# modify_config_json = dir_path + '\\request_json\\modify_config.json'
# resp = cdaApiObj.modify_config(modify_config_json)
# print(resp)

resp = cdaApiObj.get_config(config="0")
print(resp)
#
# resp = cdaApiObj.get_config(config='POD Re-use Test')
# print(resp)


# duplicate_json_cfg = dir_path + '\\request_json\\duplicate_config.json'
# resp = cdaApiObj.duplicate_config(duplicate_json_cfg)
# print(resp)

# duplicate_config_dict = {
#     "fromConfigId": "13438",
#     "fromConfigName": "",
#     "newConfigName": "12asd44_Dupe1"
# }
#
# resp = cdaApiObj.duplicate_config(duplicate_config_dict)
# print(resp)


create_pod_json = dir_path + '\\request_json\\create_pod_request.json'

# data={ "Config_Id": '<config_id>',
#        "Execute_Inputs": {"Type":"LEASE"}}
# resp = cdaApiObj.create_pod(data)
# print(resp)



# resp = cdaApiObj.get_job_status(guid='fb198c82-61e4-4f09-83b7-038d2fa12175')
# print(resp)

#resp = cdaApiObj.free_lease(guid='628b44ed-3f2c-4892-ae91-9d77cf0f374f')
#print(resp)
