from lib.ede.api.services import EdeApi
from utils.logger import Log


def run_get_deployment_records_test():
    edeApiObj = EdeApi(None, None, "production")
    key = "ALL"
    resp = edeApiObj.services_get_deployment_records_vms(key)
    return resp


if __name__ == "__main__":
    response = run_get_deployment_records_test()
    Log.info(response)
    if response.status_code != 200:
        Log.error("Request failed")
        exit(1)
