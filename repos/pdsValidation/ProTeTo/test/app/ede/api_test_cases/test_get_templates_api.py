from lib.ede.api.services import EdeApi
from utils.logger import Log


def run_get_template_test():
    edeApiObj = EdeApi(None, None, "production")
    resp = edeApiObj.services_get_templates()
    return resp


if __name__ == "__main__":
    response = run_get_template_test()
    Log.info(response)
    if response.status_code != 200:
        Log.error("Request failed")
        exit(1)
