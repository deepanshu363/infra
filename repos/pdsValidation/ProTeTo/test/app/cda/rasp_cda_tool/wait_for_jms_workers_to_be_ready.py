from utils.http_connection import HttpConnection
from utils.json_operation import JsonOperation
from utils.logger import Log
from time import sleep


def wait_for_jms_workers_to_be_ready(target_workers=15):
    Log.info("wait_for_jms_workers_to_be_ready")
    url = '/api/v1/Worker'
    http_connection = HttpConnection(endpoint='http://cdaappstage001.beaeng.mfeeng.org:9090')
    http_connection.set_trust_environment(False)
    while True:
        response = http_connection.get(url=url)
        response = response.content
        response = response.decode('utf8').replace("'", '"')
        all_workers = JsonOperation.get_json(response)
        total_current_work_count = 0
        for worker in all_workers:
            if "cdajmastage" in worker['url'] and worker['active'] is True:
                Log.info("{0} currentWorkCount is {1}".format(worker['url'], worker["currentWorkCount"]))
                total_current_work_count += worker['currentWorkCount']
        if total_current_work_count <= target_workers:
            return total_current_work_count

        Log.info("target_workers: {}".format(target_workers))
        Log.info("total_current_work_count: {}".format(total_current_work_count))
        Log.info("--------- Waiting for Worker ---------")
        sleep(60)
