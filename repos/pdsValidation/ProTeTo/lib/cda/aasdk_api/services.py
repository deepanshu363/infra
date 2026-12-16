__copyright__ = "Copyright 2020, McAfee"
__author__ = "balu_thomas@mcafee.com, Shravan_bommu@mcafee.com"

from lib.cda.aasdk_api.end_points.mne import Mne
from utils.logger import Log
from utils.proteto_exception import ProtetoException
from lib.cda.aasdk_api.config import aasdk_url, aasdk_ctrl_url, no_proxy_ctrl_url
from utils.http_connection import HttpConnection
from lib.cda.aasdk_api.end_points.aasdk_podinfo import AASDKPODInfo
from lib.cda.aasdk_api.end_points.aasdk_job import AASDKJob
from lib.cda.aasdk_api.end_points.build import AASDKBuild
from lib.cda.aasdk_api.fedramp_api.harden_clients import HardenClients
from lib.cda.aasdk_api.fedramp_api.audit_clients import AuditClients
from utils.json_operation import JsonOperation
from lib.cda.aasdk_api.end_points.remoting import Remoting
from lib.cda.aasdk_api.end_points.mde import Mde
from lib.cda.aasdk_api.end_points.pod_management import PodManagement

from requests import Response
import os


class AASDKApi:
    """
    AASDKApi Class representing the interface to AASDK APIs. All features and functionality available in AASDK
    API will be represented as functions in this file or any other sub classes.
    """

    def __init__(self, pod_num=None):
        Log.info("-- AASDKApi() --")
        if pod_num is None:
            self.__endpoint = aasdk_url
        else:
            self.__endpoint = aasdk_ctrl_url.format(pod_num)
            os.environ['no_proxy'] = no_proxy_ctrl_url.format(pod_num)
        self.__http_connection = HttpConnection(endpoint=self.get_endpoint())

    def get_endpoint(self):
        return self.__endpoint

    def get_http_connection(self):
        return self.__http_connection

    def get_pod_number(self):
        Log.info("-- get_pod_number() --")
        return AASDKPODInfo.get_pod_number(self.__do_http_get)

    def get_servers(self, mvepo = None):
        Log.info("-- get_servers() --")
        if mvepo is None:
            return AASDKPODInfo.get_servers(self.__do_http_get)
        else:
            return AASDKPODInfo.get_servers(self.__do_http_get, param=mvepo)

    def get_clients(self):
        Log.info("-- get_clients() --")
        return AASDKPODInfo.get_clients(self.__do_http_get)

    def get_epo_urls(self):
        Log.info("-- get_epo_urls() --")
        return AASDKPODInfo.get_epo_urls(self.__do_http_get)

    def get_epo_details(self):
        Log.info("-- get_epo_urls() --")
        return AASDKPODInfo.get_epo_details(self.__do_http_get)

    def get_epo_prefix(self):
        Log.info("-- get_epo_profix() --")
        return AASDKPODInfo.get_epo_prefix(self.__do_http_get)

    def get_pod_config(self):
        Log.info("-- get_pod_config() --")
        return AASDKPODInfo.get_pod_config(self.__do_http_get)

    def get_pod_credentials(self):
        Log.info("-- get_pod_credentials() --")
        return AASDKPODInfo.get_pod_credentials(self.__do_http_get)

    def get_build_done(self):
        Log.info("-- get_build_done() --")
        return AASDKJob.get_build_done(self.__do_http_get)

    def get_job_id(self):
        Log.info("-- get_job_id() --")
        return AASDKJob.get_job_id(self.__do_http_get)

    def get_log_path(self):
        Log.info("-- get_log_path() --")
        return AASDKJob.get_log_path(self.__do_http_get)

    def get_results_url(self):
        Log.info("-- get_results_url() --")
        return AASDKJob.get_results_url(self.__do_http_get)

    def get_test_wrapper(self):
        Log.info("-- get_test_wrapper() --")
        return AASDKJob.get_test_wrapper(self.__do_http_get)

    def get_triggered_bls_id(self):
        Log.info("-- get_triggered_bls_id() --")
        return AASDKJob.get_triggered_bls_id(self.__do_http_get)

    def get_wrappers_params(self):
        Log.info("-- get_triggered_bls_id() --")
        return AASDKJob.get_wrappers_params(self.__do_http_get)

    def get_lease_details(self, mvepo=None):
        """
        Get LeaseDetails AASDK api call
        Args:
           mvepo(Boolean): MVision ePO machine required in the response or not.
        Returns:
           response (dict): A dict mapping keys status_code and response_text(api response) to corresponding values
        """
        Log.info("-- get_lease_details() --")
        if mvepo is None:
            return AASDKPODInfo.get_lease_details(self.__do_http_get)
        else:
            return AASDKPODInfo.get_lease_details(self.__do_http_get, param=mvepo)

    def get_machines(self, mvepo=None):
        """
        Get GetMachines AASDK api call
        Args:
           mvepo(Boolean): MVision ePO machine required in the response or not.
        Returns:
           response (dict): A dict mapping keys status_code and response_text(api response) to corresponding values
        """
        Log.info("-- get_machines() --")
        if mvepo is None:
            return AASDKPODInfo.get_machines(self.__do_http_get)
        else:
            return AASDKPODInfo.get_machines(self.__do_http_get, param=mvepo)

    def do_harden_clients(self, request_input=None):
        """
        Harden clients fedramp api call
        Args:
            request_input (dict): None, {"machines": "<machine1>, <machine2>"}, {"includeServers": "true"},
            {"allowUnsupported": "true"}

        Returns:
            response (dict): A dict mapping keys status_code and response_text(api response) to corresponding values
        """
        Log.info("-- do_harden_clients() --")
        return HardenClients.do_harden_clients(request_input, self.__do_http_post)

    def do_audit_clients(self, request_input=None):
        """
        Audit clients fedramp api call
        Args:
            request_input (dict): None, {"machines": "<machine1>, <machine2>"}, {"includeServers": "true"},
            {"allowUnsupported": "true"}

        Returns:
            response (dict): A dict mapping keys status_code and response_text(api response) to corresponding values
        """
        Log.info("-- do_audit_clients() --")
        return AuditClients.do_audit_clients(request_input, self.__do_http_post)

    def download_directory(self, hostname, source_directory, destination_directory):
        """
        AASDK API to download a directory from a machine in the POD to the controller
        Args:
            hostname (string): The hostname of the machine from where the directory has to be downloaded
            source_directory (string): The directory to be downloaded
            destination_directory (string): The directory to which the remote directory has to be downloaded

        Returns:
            response (dict): A dict with keys status, status_code and response_text(api response) to
            corresponding values
            ProtetoException in case of error

        """
        Log.info("-- download_directory() --")
        return Remoting.download_directory(hostname, source_directory, destination_directory, self.__do_http_post)

    def download_file(self, hostname, source_file, destination_file):
        """
        Args:
            hostname (string): The hostname of the machine from where the directory has to be downloaded
            source_file (string): The file to be downloaded
            destination_file (string): The complete file path including name to which the remote directory has
             to be downloaded

        Returns:
            response (dict): A dict with keys status, status_code and response_text(api response) to
            corresponding values
            ProtetoException in case of error

        """
        Log.info("-- download_file() --")
        return Remoting.download_file(hostname, source_file, destination_file, self.__do_http_post)

    def execute_async(self, hostname, command, timeout=60, prepend_command=True):
        """
        AASDK API to execute a command in a POD Machine asynchronously
        Args:
            hostname (string): The hostname of the machine where the command should be executed
            command (string): The command that needs to be executed.
            timeout (int): The max timeout to wait till the command is executed
            prepend_command (boolean): Whether to prepend cmd.exe /c in front of the command. If the machine is Linux
             or Mac, this will be ignored by AASDK

        Returns:
            response (dict): A dict with keys status, status_code and response_text(api response) to
            corresponding values
            ProtetoException in case of error
        """
        Log.info("-- execute_async() --")
        return Remoting.execute_async(hostname, command, timeout, prepend_command, self.__do_http_post)

    def get_execute_status(self, hostname, pid, start_time):
        """
        AASDK API to get the status of the command that was executed in a POD Machine using executeAsync API
        Args:
            hostname (string): The hostname of the machine where the command should be executed
            pid (string): The Process ID that was received from execute async command
            start_time (string): The start received from execute async command

        Returns:
            response (dict): A dict with keys status, status_code and response_text(api response) to
            corresponding values
            ProtetoException in case of error
        """
        Log.info("-- get_execute_status() --")
        return Remoting.get_execute_status(hostname, pid, start_time, self.__do_http_get)

    def mde_allow_used_sector_encryption(self, policy_name=None):
        """
        AASDK API to enable encryption of used space only in the clients with MDE
        Args:
            policy_name (string): *Optional* The name of the ePO Policy to be modified

        Returns:
            response (dict): A dict with keys status, status_code and response_text(api response) to
            corresponding values
            ProtetoException in case of error

        """
        Log.info("-- mde_allow_used_sector_encryption() --")
        return Mde.allow_used_sector_encryption(policy_name, self.__do_http_get)

    def mde_encrypt_client(self, machines=None):
        """
        AASDK API to encrypt the Clients of a POD
        Args:
            machines (list): *Optional* The name of the machines to be encrypted.

        Returns:
            response (dict): A dict with keys status, status_code and response_text(api response) to
            corresponding values
            ProtetoException in case of error

        """
        Log.info("-- mde_encrypt_client() --")
        return Mde.encrypt_client(machines, self.__do_http_get)

    def mde_decrypt_client(self, machines=None):
        """
        AASDK API to decrypt the Clients of a POD
        Args:
            machines (list): *Optional* The name of the machines to be decrypted.

        Returns:
            response (dict): A dict with keys status, status_code and response_text(api response) to
            corresponding values
            ProtetoException in case of error

        """
        Log.info("-- mde_decrypt_client() --")
        return Mde.decrypt_client(machines, self.__do_http_get)

    def disable_mde(self, machines=None):
        """
        AASDK API to disable MDE in the Clients of a POD
        Args:
            machines (list): *Optional* The name of the machines where MDE should be disabled

        Returns:
            response (dict): A dict with keys status, status_code and response_text(api response) to
            corresponding values
            ProtetoException in case of error

        """
        Log.info("-- disable_mde() --")
        return Mde.disable_mde(machines, self.__do_http_get)

    def mne_allow_used_space_encryption(self, policy_name=None):
        """
        AASDK API to enable encryption of used space only in the clients with MNE
        Args:
            policy_name (string): *Optional* The name of the ePO Policy to be modified

        Returns:
            response (dict): A dict with keys status, status_code and response_text(api response) to
            corresponding values
            ProtetoException in case of error

        """
        Log.info("-- mne_allow_used_space_encryption() --")
        return Mne.allow_used_space_encryption(policy_name, self.__do_http_get)

    def check_in_extension(self, epo_hostname, data):
        """
        The Function to call AASDK API to check in an extension in to the ePO
        Args:
            epo_hostname (string): The name of the ePO into which the extension has to be checked in.
            data (dict): The details of the extension to be checked in.
                        E.g.:  { "name": "DXL", "version": "3.0.0.334.1",
                         "extensionName": "dxl_help", "extensionVersion": "3.0.0.022" }

        Returns:
            response (dict): A dict with keys status, status_code and response_text(api response) to
            corresponding values
            ProtetoException in case of error
        """
        Log.info("-- check_in_extension() --")
        return PodManagement.check_in_extension(epo_hostname=epo_hostname, data=data,
                                                http_post_method=self.__do_http_post)

    def check_in_package(self, epo_hostname, data):
        """
        The Function to call AASDK API to check in a package in to the ePO
        Args:
            epo_hostname (string): The name of the ePO into which the package has to be checked in.
            data (dict): The details of the package to be checked in.
                        E.g.:  { "name": "DXL", "version": "3.0.0.334", "packageName": "DXL_____1000",
                         "packageVersion": "3.0.0" }

        Returns:
            response (dict): A dict with keys status, status_code and response_text(api response) to
            corresponding values
            ProtetoException in case of error
        """
        Log.info("-- check_in_package() --")
        return PodManagement.check_in_package(epo_hostname=epo_hostname, data=data,
                                              http_post_method=self.__do_http_post)

    def deploy_packages_to_endpoints(self, epo_hostname, data, branch=None, timeout=None, retries=None):
        """
        The Function to call AASDK API to deploy Packages to the Endpoints
        Args:
            epo_hostname (string): The name of the ePO from which the package has to be deployed.
            data (dict): The details of the package to be deployed.
                        E.g.:  {"taskName": "MY TASK NAME", "machines": ["935W7X64", "935W7X32"], "name": "DXL",
                         "version": "3.0.0.334", "packageName": "DXL_____1000", "packageVersion": "3.0.0" }
                          or
                           { "taskName": "MY TASK NAME", "machines": ["935W7X64", "935W7X32"], "name": "EPSetup_Full",
                            "version": "10.7.0.302.3", "packageName": "ENS_____1070", "packageVersion": "10.7.0",
                             "cmdLineArgs": "MODULES=\\"atp,fw,wc\\""}
            branch (string): *Optional* The branch in ePo to which Package has to be checked in.
            timeout (int): *Optional* The number of seconds to wait for the deploy to complete.
            retries (int): *Optional* The number of times the client task has to be retired.

        Returns:
            response (dict): A dict with keys status, status_code and response_text(api response) to
            corresponding values
            ProtetoException in case of error
        """
        Log.info("-- check_in_package() --")
        return PodManagement.deploy_packages_to_endpoints(epo_hostname=epo_hostname, data=data, branch=branch,
                                                          timeout=timeout, retries=retries,
                                                          http_post_method=self.__do_http_post)

    def deploy_sql_server_mgmt_studio(self, hostname):
        """
        The Function to call AASDK API to install MS SQL Server Management Studio in the SQL Server of the POD
        Args:
            hostname (string): The name of the machine to which SQL Management Studio

        Returns:
            response (dict): A dict with keys status, status_code and response_text(api response) to
            corresponding values
            ProtetoException in case of error
        """
        Log.info("-- deploy_sql_server_mgmt_studio() --")
        return PodManagement.deploy_sql_server_mgmt_studio(hostname=hostname, http_get_method=self.__do_http_get)

    def deploy_updates_to_endpoints(self, epo_hostname, data, branch=None):
        """
        The Function to call AASDK API to deploy updates or hotfix of a Package from ePO to Endpoints
        Args:
            epo_hostname (string): The name of the epo from which the update has to be deployed.
            data (dict): The details of the package to be updated.
                E.g.: {"taskName": "MY TASK NAME", "machines": ["935W7X64", "935W7X32"], "name": "DXL",
                        "version": "3.0.0.334", "packageName": "DXL_____1000", "packageVersion": "3.0.0" }
            branch (string): *Optional* The epo branch from which the package has to selected.

        Returns:
            response (dict): A dict with keys status, status_code and response_text(api response) to
            corresponding values
            ProtetoException in case of error
        """
        Log.info("-- deploy_updates_to_endpoints() --")
        return PodManagement.deploy_updates_to_endpoints(epo_hostname=epo_hostname, data=data,
                                                         branch=branch, http_post_method=self.__do_http_post)

    def deploy_upgrade_to_app_server(self, epo_hostname, data):
        """
        The Function to call AASDK API to deploy updates to an Appliance Server.
        Args:
            epo_hostname (string): The name of the epo from which the update has to be deployed.
            data (dict): The details of the Appliance Server to be updated.
                E.g.: {"servers":["XXXDXL"], "productName":"DXL","productVersion":"4.1.0.180",, "branch": "Current",
                        "extensions": ["DXLBrokerMgmt", "DXLClient", "DXLClientMgmt" ],
                         "packages": ["DXLPLAT_1000", "DXLBROKR1000" ]}

        Returns:
            response (dict): A dict with keys status, status_code and response_text(api response) to
            corresponding values
            ProtetoException in case of error
        """
        Log.info("-- deploy_upgrade_to_app_server() --")
        return PodManagement.deploy_upgrade_to_app_server(epo_hostname=epo_hostname, data=data,
                                                          http_post_method=self.__do_http_post)

    def get_current_snapshot(self, hostname):
        """
        The Function to call AASDK API to get current snapshot of a machine
        Args:
            hostname (string): The name of the machine who's snapshot has to be fetched.

        Returns:
            response (dict): A dict with keys status, status_code and response_text(api response) to
            corresponding values
            ProtetoException in case of error
        """
        Log.info("-- get_current_snapshot() --")
        return PodManagement.get_current_snapshot(hostname=hostname, http_get_method=self.__do_http_get)

    def get_extensions(self, product_name, product_version=None, extension_name=None, extension_version=None):
        """
        The Function to call AASDK API to fetch the details of extensions of a Product available in the ePO
        Args:
            product_name (string): The name of the product who's extension details has to be fetched
            product_version (string): *Optional* The version of the product who's extension details has to be fetched
            extension_name (string): *Optional* The name of the extension who's details has to be fetched
            extension_version (string): *Optional* The version of the extension who's details has to be fetched

        Returns:
            response (dict): A dict with keys status, status_code and response_text(api response) to
            corresponding values
            ProtetoException in case of error
        """
        Log.info("-- get_extensions() --")
        return PodManagement.get_extensions(product_name=product_name, product_version=product_version,
                                            extension_name=extension_name, extension_version=extension_version,
                                            http_get_method=self.__do_http_get)

    def get_packages(self, product_name, product_version=None, package_name=None, package_version=None):
        """
        The Function to call AASDK API to fetch the details of packages of a Product available in the ePO
        Args:
            product_name (string): The name of the product who's package details has to be fetched
            product_version (string): *Optional* The version of the product who's package details has to be fetched
            package_name (string): *Optional* The name of the package who's details has to be fetched
            package_version (string): *Optional* The version of the package who's details has to be fetched

        Returns:
            response (dict): A dict with keys status, status_code and response_text(api response) to
            corresponding values
            ProtetoException in case of error
        """
        Log.info("-- get_packages() --")
        return PodManagement.get_packages(product_name=product_name, product_version=product_version,
                                          package_name=package_name, package_version=package_version,
                                          http_get_method=self.__do_http_get)

    def get_pod_snapshots(self, include_time=None):
        """
        The Function to call AASDK API to fetch the details of all snapshots of the POD
        Args:
            include_time (boolean): *Optional* whether to return timestamp at which the snapshot was taken
             along with the name

        Returns:
            response (dict): A dict with keys status, status_code and response_text(api response) to
            corresponding values
            ProtetoException in case of error
        """
        Log.info("-- get_pod_snapshots() --")
        return PodManagement.get_pod_snapshots(include_time=include_time, http_get_method=self.__do_http_get)

    def get_vm_snapshots(self, hostname=None):
        """
        The Function to call AASDK API to fetch the details of all snapshots of a VM in the POD or of all VMs
        Args:
            hostname (string): *Optional* The name of the host for which the snapshot details has to be fetched

        Returns:
            response (dict): A dict with keys status, status_code and response_text(api response) to
            corresponding values
            ProtetoException in case of error
        """
        Log.info("-- get_vm_snapshots() --")
        return PodManagement.get_vm_snapshots(hostname=hostname, http_get_method=self.__do_http_get)

    def open_port_on_windows_clients(self, port_number):
        """
        The Function to call AASDK API to open a specific Port on all windows machines of the POD
        Args:
            port_number (int): The port number which has to be opened in the windows clients.

        Returns:
            response (dict): A dict with keys status, status_code and response_text(api response) to
            corresponding values
            ProtetoException in case of error
        """
        Log.info("-- open_port_on_windows_clients() --")
        return PodManagement.open_port_on_windows_clients(port_number=port_number, http_get_method=self.__do_http_get)

    def pod_snapshot_create(self, name):
        """
        The Function to call AASDK API to create snapshot of the POD
        Args:
            name (string): The name of the snapshot to be created.

        Returns:
            response (dict): A dict with keys status, status_code and response_text(api response) to
            corresponding values
            ProtetoException in case of error
        """
        Log.info("-- pod_snapshot_create() --")
        return PodManagement.pod_snapshot_create(name=name, http_post_method=self.__do_http_post)

    def pod_snapshot_delete(self, name):
        """
        The Function to call AASDK API to delete snapshot of the POD
        Args:
            name (int): The name of the snapshot to be deleted.

        Returns:
            response (dict): A dict with keys status, status_code and response_text(api response) to
            corresponding values
            ProtetoException in case of error
        """
        Log.info("-- pod_snapshot_delete() --")
        return PodManagement.pod_snapshot_delete(name=name, http_post_method=self.__do_http_post)

    def pod_snapshot_revert(self, name):
        """
        The Function to call AASDK API to revert snapshot of the POD
        Args:
            name (int): The name of the snapshot to be reverted.

        Returns:
            response (dict): A dict with keys status, status_code and response_text(api response) to
            corresponding values
            ProtetoException in case of error
        """
        Log.info("-- pod_snapshot_revert() --")
        return PodManagement.pod_snapshot_revert(name=name, http_post_method=self.__do_http_post)

    def pod_start(self):
        """
        The Function to call AASDK API to start all machines of the POD
        Args:

        Returns:
            response (dict): A dict with keys status, status_code and response_text(api response) to
            corresponding values
            ProtetoException in case of error
        """
        Log.info("-- pod_start() --")
        return PodManagement.pod_start(http_post_method=self.__do_http_post)

    def pod_stop(self):
        """
        The Function to call AASDK API to stop all machines of the POD
        Args:

        Returns:
            response (dict): A dict with keys status, status_code and response_text(api response) to
            corresponding values
            ProtetoException in case of error
        """
        Log.info("-- pod_stop() --")
        return PodManagement.pod_stop(http_post_method=self.__do_http_post)

    def set_efi_boot(self, host_names=None, secure_boot=None):
        """
        The Function to call AASDK API to change VM Boot Firmware to UEFI
        Args:
            host_names (list): *Optional* List of the host names in which UEFI has to be enabled
            secure_boot (boolean): *Optional* Whether or not secure_boot has to be enabled

        Returns:
            response (dict): A dict with keys status, status_code and response_text(api response) to
            corresponding values
            ProtetoException in case of error
        """
        Log.info("-- set_efi_boot() --")
        return PodManagement.set_efi_boot(host_names=host_names, secure_boot=secure_boot,
                                          http_post_method=self.__do_http_post)

    def uninstall_products_from_end_points(self, epo_hostname, data, branch=None, timeout=None):
        """
        The Function to call AASDK API to uninstall products from endpoints
        Args:
            epo_hostname (string): The hostname of the ePO machine in the POD
            data (dict): The details of the Product to be uninstalled.
                E.g.: { "packageName": "DXL_____1000", "version": "3.0.0.334",
                 "machines": ["935W7X64", "935W7X32"] }
            branch (string): *Optional* The branch in epo to be used
            timeout (int): *Optional* The timeout till which AASDK should wait

        Returns:
            response (dict): A dict with keys status, status_code and response_text(api response) to
            corresponding values
            ProtetoException in case of error
        """
        Log.info("-- uninstall_products_from_end_points() --")
        return PodManagement.uninstall_products_from_end_points(epo_hostname=epo_hostname, data=data, branch=branch,
                                                                timeout=timeout, http_post_method=self.__do_http_post)

    def set_promotion_state(self, product_name, product_version, promo_state):
        """
        Args:
            product_name (str): Build Product name
            product_version (str): Build product version
            promo_state (str): promo state Example1: "RELEASED TO QA (RTQA)", Example2: "SMOKE-TEST FAILED"

        Returns:
        """
        Log.info("-- set_promotion_state() --")
        return AASDKBuild.set_promotion_state(http_get_method=self.__do_http_get, product_name=product_name,
                                              product_version=product_version, promo_state=promo_state)

    def post_results(self, data):
        """
        This method used to post the results to aasdk using AASDK '/v1/Job/PostResults'
        Args:
            data (dict): Data to post

        Returns:
            Http Response
        """
        Log.info("-- post_results() --")
        return AASDKJob.post_results(http_post_method=self.__do_http_post, data=data)

    def __do_http_get(self, url, params=None, headers=None):
        Log.info("-- __do_http_get() --")
        return self.__do_http_request('get', url, params=params, headers=headers)

    def __do_http_post(self, url, params=None, headers=None, json=None, data=None):
        Log.info("-- __do_http_post() --")
        return self.__do_http_request('post', url, params=params, headers=headers, json=json, data=data)

    def __do_http_request(self, method, url, params=None, headers=None, json=None, data=None):
        Log.info("-- __do_http_request() --")
        try:
            if method == 'get':
                response = self.get_http_connection().get(url, params=params, headers=headers)
            elif method == 'post':
                response = self.get_http_connection().post(url=url, params=params, headers=headers,
                                                           json=json, data=data)
            else:
                Log.error("Unknown HTTP method " + str(method) + " requested.")
                return ProtetoException("Unknown HTTP method " + str(method) + " requested.")

            if not isinstance(response, Response):
                Log.error("Error while requesting the web call.")
                return ProtetoException("Error while requesting the web call. {}".format(response))

            status_code = response.status_code
            if status_code != 404 and status_code != 200:
                return {'status_code': response.status_code, 'status': False, 'response': response.text}

            json = JsonOperation.get_json(response.text)
            if isinstance(json, ProtetoException):
                json = response.text

            if json is None:
                return {'status_code': response.status_code, 'status': None, 'response': response.text}

            if not isinstance(json, (dict, list, str, bool, int)):
                Log.error("Could not convert response to JSON.")
                return ProtetoException("response text Could not convert response to JSON.")
            if status_code == 404:
                return_dict = {
                    'status_code': 404,
                    'response': json,
                    'status': False
                }
            elif not json:
                return_dict = {
                    'status_code': 200,
                    'response': json,
                    'status': False
                }
            else:
                return_dict = {
                    'status_code': 200,
                    'response': json,
                    'status': True
                }
            return return_dict
        except Exception as err:
            Log.error("Exception while performing HTTP Request. {}".format(err))
            return ProtetoException("Exception while performing HTTP Request. {}".format(err))

    def close(self):
        """
        Function that can be used to close the active http connection
        Returns:
             None
        """
        try:
            self.get_http_connection().close()
        except Exception as err:
            Log.error('Exception while closing AASDK Session. {0)'.format(err))

    def __del__(self):
        """
        destructor method, this is called when an object is garbage collected.
        Returns:
            None
        """
        self.close()
