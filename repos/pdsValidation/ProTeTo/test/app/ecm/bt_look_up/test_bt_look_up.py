from lib.ecm.api.services import EcmApi
from utils.logger import Log
from test.app.ecm.test_config import user_name, password, setup


def run_bt_look_up_test():
    ecmApiObj = EcmApi(user_name, password, setup)
    param = {"noauth": 1, "BuildsCount": 1, "Type": 0,
             "ProjectName": "Test-Proj-DNV_1", "BuildVersion": "1.0.0", "BuildNumber": 194}
    response = ecmApiObj.services_bt_look_up(param)
    return response


if __name__ == "__main__":
    output = run_bt_look_up_test()
    if output.status_code != 200:
        Log.info("BT lookup failed. Exiting")
        exit(-1)
