from lib.cda.api.services import CdaApi
import os
from test.cda_portal_cred import CdaPortalCred
from utils.json_operation import JsonOperation
from utils.logger import Log


def run_create_pod_api_test():
    username, password = CdaPortalCred.get_cred()
    dir_path = os.path.dirname(os.path.realpath(__file__))
    cdaApiObj = CdaApi(username, password)
    create_pod_json = dir_path + '\\create_pod_request.json'
    resp = cdaApiObj.create_pod(create_pod_json)
    resp = JsonOperation.get_json(resp.get('response'))
    Log.info(" Status : " + str(resp.get('Status')))
    if resp.get('Status') == "Ok":
        resp = resp.get('Content')
        Log.info(" JobGuid : " + str(resp.get('JobGuid')))
        Log.info(" Config_Id : " + str(resp.get('Config_Id')))
        Log.info(" Config_Name : " + str(resp.get('Config_Name')))

def run_test_results():
    username, password = CdaPortalCred.get_cred()
    cdaApiObj = CdaApi(username, password)
    resp = cdaApiObj.get_test_results("3d612e7b-bf3a-4a6c-a885-6070638378d2")
    print(resp)

if __name__ == "__main__":
    # run_create_pod_api_test()
    run_test_results()
