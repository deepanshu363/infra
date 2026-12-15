from orbit_pypeline.lib.common import config
from orbit_pypeline.lib.nps.common import request
from orbit_pypeline.lib.radar.costcenter import cost_center
import json
import logging
import time
import os


logger = logging.getLogger('orbit-pypeline')


def get_node_info(job_guid):
    logger.info('Getting build node information...')
    data = request.get('Metrics/CDAStatus/getPodBuildJsonForJob', { 'JobId': job_guid })
    # The response from cda is double json encoded
    return json.loads(data)


def get_hardware_option(options, name):
    value = int(config.get_value('CDA_DEFAULT_' + name.upper()))
    if name in options and options[name] is not None:
        limit = int(config.get_value('CDA_MAX_' + name.upper()))
        if options[name] <= limit:
            value = options[name]
        else:
            logger.warning(f'Requested name {options[name]} exceeds limit {limit}.')
    return value

def get_payload(options):
    node_os = options['os'].upper()
    config_id = config.get_value(f'CDA_{node_os}_CONFIGID')
    cpu = get_hardware_option(options, 'cpu')
    memory = get_hardware_option(options, 'memory')
    public_key = os.getenv("ORBIT_NODE_PUBLIC_SSH")
    cost_center_details = {
        "CostCenter": "0",
        "BusinessGroup":"Undefined",
        "BusinessUnit": "Undefined"
    }
    try:
        cost_center_details = cost_center.get(
            {
                "productShortName": options["product_name"].replace("_", " "),
                "buildSystemLogin": options["build_system_login"],
            },
            True
        )
    except Exception as err:
        logger.warning(f"Could not fetch the cost center details: {err}")
    return {
        'Config_Id': config_id,
        'Execute_Inputs': {'Type': 'LEASE'},
        'Modify_Inputs': {
            'Cost_Center_Info': {
                'Cost_Center': cost_center_details['CostCenter'],
                'Business_Group': cost_center_details['BusinessGroup'],
                'Business_Unit': cost_center_details['BusinessUnit']
            },
            'Product_Changes': [],
            'Machine_Changes': [{
                'Name': options['label'],
                'Action': 'singlevm',
                'Attributes': {
                    'cpus': cpu,
                    'memory': memory * 1024,
                    'gcp_cpu_arc': options.get('cpu_arc', 'ANY').upper(),
                }
            }],
            'User_Parameters': {
                'OrbitProduct': options['product_name'],
                'ORBIT_ENV': options['vsphere_folder'],
                'PUBLIC_KEY': public_key
            }
        }
    }


def create_pod(options):
    logger.info('Creating pod...')
    payload = get_payload(options)
    logger.debug(payload)
    response = request.post('Services/Provisioning/CDAAPI/createPod', payload)
    if response['Status'] == 'Ok':
        logger.info(f'Successfully created pod')
        return response['Content']['JobGuid']
    else:
        raise RuntimeError(f"Failed to create pod: '{response}'.")


def is_node_ready(job_guid):
    response = request.get('Services/Provisioning/CDAAPI/getJobStatus', { 'JobGuid': job_guid })
    status = response['Content']['Job_Status']
    if status == 'COMPLETED_WITH_ERROR':
        raise RuntimeError(f"Job completed with errors '{response}'.")
    return status == 'COMPLETED'


def release_node(job_guid):
    logger.info('Releasing pod...')
    return request.get(
        'Services/Provisioning/CDAAPI/freeLease',
        { 'jobGuid': job_guid },
    )


def extend_lease(job_guid):
    logger.info('Extending node lease...')
    response = request.get(
        'Services/Provisioning/CDA/svcExtendLease',
        { 'jmsID': job_guid },
    )
    if not response.get('Success'):
        raise RuntimeError(f"Failed to extend lease: '{response.get('StatusMessage')}'.")


def wait_for_node(job_guid):
    logger.debug('Waiting for node to become ready...')
    wait = int(config.get_value('CDA_POLLING_WAIT'))
    retries = int(config.get_value('CDA_POLLING_RETRIES'))
    ready = is_node_ready(job_guid)
    while not ready and retries > 0:
        time.sleep(wait)
        ready = is_node_ready(job_guid)
        retries -= 1
    if not ready:
        release_node(job_guid)
        raise TimeoutError('Timed out while waiting for the node.')
