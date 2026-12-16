from utils.proteto_exception import ProtetoException

__copyright__ = "Copyright 2020, McAfee"
__author__ = "Shravan_bommu@mcafee.com"

from utils.logger import Log
from utils.url_strings import UrlStringHandling
from lib.cda.api.config import get_job_status_url
from lib.cda.api.objects.pod_machines_info import PodMachinesInfo


class GetPodMachineInfo:

    @staticmethod
    def get_ip_addresses(guid, include_ctrl, http_get_function):
        """
        Calls GetIpAddresses API
        Args:
            guid (string):CDA lease job id
            include_ctrl (boolean): if user wants to include ip address of ctrl, then provide include_ctrl = True
            http_get_function (function):HTTP GET request function for getJobStatus URL API.

        Returns:
            ip_addresses_list (list):  List of ip addresses of pod machines
        """
        Log.info("-- get_ip_addresses() --")
        get_job_status_url_guid = UrlStringHandling.url_join(get_job_status_url, guid)
        return_dict = http_get_function(get_job_status_url_guid)
        machines_info = return_dict["response"]["Content"]["Pod_Config"]["machines"]

        ip_addresses_list = []
        for machine in machines_info:
            name = machine["name"]
            if name[3:] == "CTRL" and include_ctrl is False:
                pass
            else:
                ip_addresses_list.append(machine["ip"])
        return ip_addresses_list

    @staticmethod
    def get_pod_machines_info(guid, include_ctrl, http_get_function, return_object=False):
        """
            Calls get_pod_machines_info API
            Args:
                guid (string):CDA lease job id
                include_ctrl (boolean): if user wants to ip address of ctrl, then provide include_ctrl = True
                http_get_function (function):HTTP GET request function for getJobStatus URL API.
                return_object (boolean): *Optional* If true we return a
                 lib.cda.api.objects.pod_machines_info.PodMachinesInfo object. Defaults to False

            Returns:
                return_dict (list):  List of dicts
                Example:[{'IP': '10.26.44.171', 'OS_Type': 'mac', 'Machine_Name': '0DAEPO', 'EPortal_Name': 'EPO'},
                 {'IP': '10.26.44.170', 'OS_Type': 'linux', 'Machine_Name': '0DAW10RS4X64',
                  'EPortal_Name': 'W10RS4X64'}]
        """
        Log.info("-- get_pod_machines_info() --")
        get_job_status_url_guid = UrlStringHandling.url_join(get_job_status_url, guid)
        return_dict = http_get_function(get_job_status_url_guid)
        if isinstance(return_dict, dict) and not return_dict['status']:
            return ProtetoException(return_dict['response'])
        if not isinstance(return_dict, dict):
            return ProtetoException("Error while getting POD Info")
        machines_info = return_dict["response"]["Content"]["Pod_Config"]["machines"]

        return_dict = []
        for machine in machines_info:
            name = machine["name"]
            if name[3:] == "CTRL" and include_ctrl is False:
                pass
            else:
                ip = machine["ip"]
                os = machine["os_type"]
                eportal_name = machine["ePortalMachineName"]
                os_family = machine['OSFamily']
                role = machine['role']
                machine_data = {"IP": ip, "OS_Type": os, "Machine_Name": name, "EPortal_name": eportal_name,
                                "OS_Family": os_family, "Role": role}
                return_dict.append(machine_data)
        if return_object:
            return PodMachinesInfo(return_dict)
        else:
            return return_dict
