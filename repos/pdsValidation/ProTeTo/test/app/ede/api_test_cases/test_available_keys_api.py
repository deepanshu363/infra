from lib.ede.api.services import EdeApi
from utils.logger import Log


def run_available_keys_test():
    edeApiObj = EdeApi(None, None, "production")
    resp = edeApiObj.services_available_keys()
    return resp


if __name__ == "__main__":
    response = run_available_keys_test()
    Log.info(response)
    if response.status_code != 200:
        Log.error("Request failed")
        exit(1)
