__copyright__ = "Copyright 2020, McAfee"
__author__ = "Mayank_Mishra@McAfee.com"

import argparse
import os

from utils.logger import Log
from lib.orbit.api.services import OrbitApi
from utils.proteto_exception import ProtetoException
from test.app.orbit.config.orbit_portal_cred import OrbitPortalCred


def get_details_for_mm_server(orbit_api_obj):
    script_to_be_executed = """
        def cloudLabels = [] 
        Jenkins.getInstance().getLabels().each{label -> if(label.getClouds()){cloudLabels.add("${label.name}")}}
        print cloudLabels
    """

    ret_data = orbit_api_obj.execute_script(jenkins_script=script_to_be_executed)
    ret_data = ret_data.replace("[", "").replace("])]}", "")
    ret_data = list(ret_data.split(", "))
    return ret_data


def get_plugin_details(orbit_api_obj):
    ret_data = orbit_api_obj.get_installed_plugins()
    val_dict = {}
    for key, val in ret_data.items():
        val_dict[key[0]] = val['version']

    return val_dict


def compare_labels(jenkins_shared_instance_obj, jenkins_mm_instance_obj):
    missing_labels = []
    jenkins_shared_server_labels = get_details_for_mm_server(jenkins_shared_instance_obj)
    jenkins_mm_server_labels = get_details_for_mm_server(jenkins_mm_instance_obj)
    for item in jenkins_shared_server_labels:
        if item not in jenkins_mm_server_labels:
            missing_labels.append(item)
    return missing_labels


def compare_plugins(jenkins_shared_instance_obj, jenkins_mm_instance_obj):
    missing_plugins = {}
    jenkins_shared_server_plugins = get_plugin_details(jenkins_shared_instance_obj)
    jenkins_mm_server_plugins = get_plugin_details(jenkins_mm_instance_obj)
    for key, value in jenkins_shared_server_plugins.items():
        if key not in jenkins_mm_server_plugins.keys():
            missing_plugins[key] = value
    return missing_plugins


def validate_cli():
    parser = argparse.ArgumentParser(description="Parameters for comparing Jenkins MM Configuration")

    parser.add_argument("-u", "--jenkins_mm_url", required=True, type=str, help="Jenkins MM server URL")
    parser.add_argument("-e", "--env", required=True, type=str,
                        help="Jenkins shared server instance name. This will be used to compare Jenkins MM "
                             "Configuration. Example: Production / Staging")
    parser.add_argument("-cf", "--compare_filter", required=True, type=str,
                        help="Jenkins configuration comparison filter. Allowed Values: labels/plugins/all where: "
                             "labels-> will compare docker label on Jenkins MM Server against provided shared instance"
                             "plugins-> will compare plugins on Jenkins MM Server against provided shared instance "
                             "all-> will compare docker labels and plugins"
                        )
    return parser.parse_args()


def main(cli_args):
    credential = OrbitPortalCred.get_cred()
    orbit_shared_obj = OrbitApi(username=credential[0], password=credential[1], environment=cli_args.env)
    orbit_mm_obj = OrbitApi(username=credential[0], password=credential[1], url=cli_args.jenkins_mm_url)
    config_mismatch = False
    if cli_args.compare_filter.lower() == "labels":
        missing_labels = compare_labels(orbit_shared_obj, orbit_mm_obj)
        if len(missing_labels) > 0:
            config_mismatch = True
            Log.info("Total missing labels: {0}".format(len(missing_labels)))
            Log.info(missing_labels)
    elif cli_args.compare_filter.lower() == "plugins":
        missing_plugins = compare_plugins(orbit_shared_obj, orbit_mm_obj)
        if len(missing_plugins) > 0:
            config_mismatch = True
            Log.info("Total missing plugins: {0}".format(len(missing_plugins)))
            Log.info(missing_plugins)
    elif cli_args.compare_filter.lower() == "all":
        missing_labels = compare_labels(orbit_shared_obj, orbit_mm_obj)
        missing_plugins = compare_plugins(orbit_shared_obj, orbit_mm_obj)
        if len(missing_labels) > 0:
            config_mismatch = True
            Log.info("Total missing labels: {0}".format(len(missing_labels)))
            Log.info(missing_labels)
        if len(missing_plugins) > 0:
            config_mismatch = True
            Log.info("Total missing plugins: {0}".format(len(missing_plugins)))
            Log.info(missing_plugins)
    else:
        Log.critical("Specified filter doesn't matches the allowed values")
        Log.debug("Allowed filters: labels/plugins/all")
        exit(1)

    if config_mismatch:
        raise ProtetoException("Configuration mismatch found on given Jenkins MM Server: {0} while comparing with "
                               "Jenkins {1} shared instance".format(cli_args.jenkins_mm_url, cli_args.env))


if __name__ == '__main__':
    os.environ.setdefault("PYTHONHTTPSVERIFY", "0")
    args = validate_cli()
    main(args)
