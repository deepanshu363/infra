from lib.ecm.api.services import EcmApi
from utils.logger import Log
from test.app.ecm.test_config import user_name, password, setup, server_machine


def run_build_request_save_test():
    ecmApiObj = EcmApi(user_name, password, setup)
    param = {"noauth": 1, "BuildType": 0, "Remote": 1,
             "AddRecord": "1", "R_ProjectName": "Test-Proj-DNV_1", "R_Version": "1.0.0",
             "R_ConfigurationType": "Release", "R_ReleaseType": "Main", "R_Language": "English",
             "R_BuildMachine": server_machine}
    response = ecmApiObj.services_build_request_save(param)
    return response


if __name__ == "__main__":
    output = run_build_request_save_test()
    Log.info(output)
