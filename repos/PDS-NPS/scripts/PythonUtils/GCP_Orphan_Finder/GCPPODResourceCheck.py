
"""
Update GCP Project ID And server
python 3.13.3
pip install pyodbc
pip install google-cloud-compute
"""

import json
import os
import logging
from datetime import datetime
import pyodbc
from get_cda_db_read_only_creds import getCdaDbReadOnlyCreds
from google.cloud import compute_v1


def setup_logger():
    log_file = f"gcp_resource_check_{datetime.now().strftime('%Y%m%d_%H%M%S')}.log"

    logging.basicConfig(
        level=logging.INFO,
        format="%(asctime)s | %(levelname)s | %(message)s",
        handlers=[
            logging.FileHandler(log_file),
            logging.StreamHandler()
        ]
    )

def load_config(config_path="config.json"):
    with open(config_path, "r") as f:
        return json.load(f)


def get_completed_pods(cfg):
    db = cfg["database"]
    completed_value = cfg["filters"]["completed_value"]

    db_username, db_password = getCdaDbReadOnlyCreds.get_cred()

    conn_str = (
        f"DRIVER={{{db['driver']}}};"
        f"SERVER={db['server']};"
        f"DATABASE={db['database']};"
        f"UID={db_username};"
        f"PWD={db_password}"
    )

    conn = pyodbc.connect(conn_str)
    cursor = conn.cursor()

    query = """
            SELECT DISTINCT podNumber
            FROM [dbo].[CDAleases]
            WHERE Completed = ?
              AND podNumber IS NOT NULL \
            """

    cursor.execute(query, completed_value)

    pods = [str(row[0]).strip() for row in cursor.fetchall()]

    conn.close()
    return pods


def list_compute_resources(project_id, pod):

    filter_expr = f"name eq .*{pod}.*"

    instance_client = compute_v1.InstancesClient()
    disk_client = compute_v1.DisksClient()
    snapshot_client = compute_v1.SnapshotsClient()
    instant_snapshot_client = compute_v1.InstantSnapshotsClient()

    resources = {
        "instances": instance_client.aggregated_list,
        "disks": disk_client.aggregated_list,
        "snapshots": snapshot_client.list,  # global
        "instant-snapshots": instant_snapshot_client.aggregated_list
    }

    for res_name, list_func in resources.items():

        try:
            count = 0

            if res_name == "snapshots":
                # global resource
                request = compute_v1.ListSnapshotsRequest(
                    project=project_id,
                    filter=filter_expr
                )

                for item in list_func(request=request):
                    count += 1
                    logging.info(
                        f"{pod:<10} | {res_name:<18} | {item.name:<40} | {'global':<12} | {item.status:<10}"
                    )

            else:
                request = {"project": project_id, "filter": filter_expr}

                for zone, response in list_func(request=request):
                    location = zone.split("/")[-1]
                    items = getattr(response, res_name.replace("-", "_"), [])

                    for item in items:
                        count += 1
                        status = getattr(item, "status", "N/A")

                        logging.info(
                            f"{pod:<10} | {res_name:<18} | {item.name:<40} | {location:<12} | {status:<10}"
                        )

            # NOT_FOUND case
            if count == 0:
                logging.info(
                    f"{pod:<10} | {res_name:<18} | {'---':<40} | {'---':<12} | {'NOT_FOUND':<10}"
                )

        except Exception as e:
            logging.error(f"{pod:<10} | {res_name:<18} | ERROR: {str(e)}")

if __name__ == "__main__":
    setup_logger()
    cfg = load_config("config.json")

    # GCP project from config
    project = cfg["gcp"]["project_id"]

    # pods from DB
    pods_list = get_completed_pods(cfg)

    logging.info(f"{'POD':<10} | {'RESOURCE':<18} | {'NAME':<40} | {'ZONE':<12} | {'STATUS':<10}")
    logging.info("-" * 100)

    for pod in pods_list:
        list_compute_resources(project, pod)