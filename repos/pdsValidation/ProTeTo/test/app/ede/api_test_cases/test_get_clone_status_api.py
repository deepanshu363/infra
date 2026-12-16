from lib.ede.api.services import EdeApi
from utils.logger import Log


def run_get_clone_status_test():
    edeApiObj = EdeApi(None, None, "production")
    key = "1A"
    resp = edeApiObj.services_get_clone_status(key)
    return resp


if __name__ == "__main__":
    response = run_get_clone_status_test()
    Log.info(response)
    if response.status_code != 200:
        Log.error("Request failed")
        exit(1)
