from lib.ede.api.services import EdeApi
from utils.logger import Log


def run_get_ede_vms_test():
    edeApiObj = EdeApi(None, None, "production")
    param = {"key": "D5"}
    resp = edeApiObj.services_get_ede_vms(param)
    return resp


if __name__ == "__main__":
    response = run_get_ede_vms_test()
    Log.info(response)
    if response.status_code != 200:
        Log.error("Request failed")
        exit(1)
