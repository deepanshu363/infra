from lib.ede.api.services import EdeApi
from utils.logger import Log


def run_ping_server_test():
    edeApiObj = EdeApi(None, None, "production")
    resp = edeApiObj.services_ping_server()
    return resp


if __name__ == "__main__":
    response = run_ping_server_test()
    Log.info(response)
    if response.text != "\"OK\"":
        Log.error("Server is not reachable")
        exit(1)
