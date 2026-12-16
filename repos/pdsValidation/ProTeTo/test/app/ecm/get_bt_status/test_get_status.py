from lib.ecm.api.services import EcmApi
from utils.logger import Log
from test.app.ecm.test_config import user_name, password, setup, masterid_src


def run_get_bt_status_test():
    ecmApiObj = EcmApi(user_name, password, setup)
    resp = ecmApiObj.services_get_status(masterid_src)
    Log.info(resp)


if __name__ == "__main__":
    run_get_bt_status_test()
