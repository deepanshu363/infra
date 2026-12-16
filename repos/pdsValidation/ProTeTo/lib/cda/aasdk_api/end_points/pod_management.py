__copyright__ = "Copyright 2020, McAfee"
__author__ = "balu_thomas@mcafee.com"

from utils.logger import Log
from lib.cda.aasdk_api.config import check_in_extension_url, check_in_package_url, deploy_packages_to_endpoints_url, \
    deploy_sql_server_mgmt_studio_url, deploy_updates_to_endpoints_url, deploy_upgrade_to_app_server_url, \
    get_current_snapshot_url, get_extension_url, get_packages_url, get_pod_snapshots_url, get_vm_snapshots_url, \
    open_port_on_windows_clients_url, pod_snapshot_create_url, pod_snapshot_delete_url, pod_snapshot_revert_url, \
    pod_start_url, pod_stop_url, set_efi_boot_url, uninstall_products_from_end_points_url


class PodManagement:

    @staticmethod
    def check_in_extension(epo_hostname, data, http_post_method):
        """
        The Function to call AASDK API to check in an extension in to the ePO
        Args:
            epo_hostname (string): The name of the ePO into which the extension has to be checked in.
            data (dict): The details of the extension to be checked in.
                        E.g.:  { "name": "DXL", "version": "3.0.0.334.1",
                         "extensionName": "dxl_help", "extensionVersion": "3.0.0.022" }
            http_post_method (function): HTTP POST function

        Returns:
            response (dict): A dict with keys status, status_code and response_text(api response) to
            corresponding values
            ProtetoException in case of error
        """
        Log.info("-- check_in_extension() --")
        params = {'ePOHostName': epo_hostname}
        return http_post_method(url=check_in_extension_url, json=data, params=params)

    @staticmethod
    def check_in_package(epo_hostname, data, http_post_method):
        """
        The Function to call AASDK API to check in a package in to the ePO
        Args:
            epo_hostname (string): The name of the ePO into which the package has to be checked in.
            data (dict): The details of the package to be checked in.
                        E.g.:  { "name": "DXL", "version": "3.0.0.334", "packageName": "DXL_____1000",
                         "packageVersion": "3.0.0" }
            http_post_method (function): HTTP POST function

        Returns:
            response (dict): A dict with keys status, status_code and response_text(api response) to
            corresponding values
            ProtetoException in case of error
        """
        Log.info("-- check_in_package() --")
        params = {'ePOHostName': epo_hostname}
        return http_post_method(url=check_in_package_url, json=data, params=params)

    @staticmethod
    def deploy_packages_to_endpoints(epo_hostname, data, branch, timeout, retries, http_post_method):
        """
        The Function to call AASDK API to deploy Packages to the Endpoints
        Args:
            epo_hostname (string): The name of the ePO from which the package has to be deployed.
            branch (string): The branch in ePo to which Package has to be checked in.
            timeout (int): The number of seconds to wait for the deploy to complete.
            retries (int): The number of times the client task has to be retired.
            data (dict): The details of the package to be deployed.
                        E.g.:  {"taskName": "MY TASK NAME", "machines": ["935W7X64", "935W7X32"], "name": "DXL",
                         "version": "3.0.0.334", "packageName": "DXL_____1000", "packageVersion": "3.0.0" }
                          or
                           { "taskName": "MY TASK NAME", "machines": ["935W7X64", "935W7X32"], "name": "EPSetup_Full",
                            "version": "10.7.0.302.3", "packageName": "ENS_____1070", "packageVersion": "10.7.0",
                             "cmdLineArgs": "MODULES=\\"atp,fw,wc\\""}
            http_post_method (function): HTTP POST function

        Returns:
            response (dict): A dict with keys status, status_code and response_text(api response) to
            corresponding values
            ProtetoException in case of error
        """
        Log.info("-- check_in_package() --")
        params = {'ePOHostName': epo_hostname}
        if branch is not None:
            params['branch'] = branch
        if timeout is not None:
            params['timeout'] = timeout
        if retries is not None:
            params['retries'] = retries
        return http_post_method(url=deploy_packages_to_endpoints_url, json=data, params=params)

    @staticmethod
    def deploy_sql_server_mgmt_studio(hostname, http_get_method):
        """
        The Function to call AASDK API to install MS SQL Server Management Studio in the SQL Server of the POD
        Args:
            hostname (string): The name of the machine to which SQL Management Studio
            http_get_method (function): HTTP GET function

        Returns:
            response (dict): A dict with keys status, status_code and response_text(api response) to
            corresponding values
            ProtetoException in case of error
        """
        Log.info("-- deploy_sql_server_mgmt_studio() --")
        params = {'hostname': hostname}
        return http_get_method(url=deploy_sql_server_mgmt_studio_url, params=params)

    @staticmethod
    def deploy_updates_to_endpoints(epo_hostname, data, branch, http_post_method):
        """
        The Function to call AASDK API to deploy updates or hotfix of a Package from ePO to Endpoints
        Args:
            epo_hostname (string): The name of the epo from which the update has to be deployed.
            branch (string): The epo branch from which the package has to selected.
            data (dict): The details of the package to be updated.
                E.g.: {"taskName": "MY TASK NAME", "machines": ["935W7X64", "935W7X32"], "name": "DXL",
                        "version": "3.0.0.334", "packageName": "DXL_____1000", "packageVersion": "3.0.0" }
            http_post_method (function): HTTP POST function

        Returns:
            response (dict): A dict with keys status, status_code and response_text(api response) to
            corresponding values
            ProtetoException in case of error
        """
        Log.info("-- deploy_updates_to_endpoints() --")
        params = {'ePOHostName': epo_hostname}
        if branch is not None:
            params['branch'] = branch
        return http_post_method(url=deploy_updates_to_endpoints_url, params=params, json=data)

    @staticmethod
    def deploy_upgrade_to_app_server(epo_hostname, data, http_post_method):
        """
        The Function to call AASDK API to deploy updates to an Appliance Server.
        Args:
            epo_hostname (string): The name of the epo from which the update has to be deployed.
            data (dict): The details of the Appliance Server to be updated.
                E.g.: {"servers":["XXXDXL"], "productName":"DXL","productVersion":"4.1.0.180",, "branch": "Current",
                        "extensions": ["DXLBrokerMgmt", "DXLClient", "DXLClientMgmt" ],
                         "packages": ["DXLPLAT_1000", "DXLBROKR1000" ]}
            http_post_method (function): HTTP POST function

        Returns:
            response (dict): A dict with keys status, status_code and response_text(api response) to
            corresponding values
            ProtetoException in case of error
        """
        Log.info("-- deploy_upgrade_to_app_server() --")
        params = {'ePOHostName': epo_hostname}
        return http_post_method(url=deploy_upgrade_to_app_server_url, params=params, json=data)

    @staticmethod
    def get_current_snapshot(hostname, http_get_method):
        """
        The Function to call AASDK API to get current snapshot of a machine
        Args:
            hostname (string): The name of the machine who's snapshot has to be fetched.
            http_get_method (function): HTTP GET function

        Returns:
            response (dict): A dict with keys status, status_code and response_text(api response) to
            corresponding values
            ProtetoException in case of error
        """
        Log.info("-- get_current_snapshot() --")
        params = {'hostName': hostname}
        return http_get_method(url=get_current_snapshot_url, params=params)

    @staticmethod
    def get_extensions(product_name, product_version, extension_name, extension_version, http_get_method):
        """
        The Function to call AASDK API to fetch the details of extensions of a Product available in the ePO
        Args:
            product_name (string): The name of the product who's extension details has to be fetched
            product_version (string): The version of the product who's extension details has to be fetched
            extension_name (string): The name of the extension who's details has to be fetched
            extension_version (string): The version of the extension who's details has to be fetched
            http_get_method (function): HTTP GET function

        Returns:
            response (dict): A dict with keys status, status_code and response_text(api response) to
            corresponding values
            ProtetoException in case of error
        """
        Log.info("-- get_extensions() --")
        params = {'productName': product_name}
        if product_version is not None:
            params['productVersion'] = product_version
        if extension_name is not None:
            params['extensionName'] = extension_name
        if extension_version is not None:
            params['extensionVersion'] = extension_version
        return http_get_method(url=get_extension_url, params=params)

    @staticmethod
    def get_packages(product_name, product_version, package_name, package_version, http_get_method):
        """
        The Function to call AASDK API to fetch the details of packages of a Product available in the ePO
        Args:
            product_name (string): The name of the product who's package details has to be fetched
            product_version (string): The version of the product who's package details has to be fetched
            package_name (string): The name of the package who's details has to be fetched
            package_version (string): The version of the package who's details has to be fetched
            http_get_method (function): HTTP GET function

        Returns:
            response (dict): A dict with keys status, status_code and response_text(api response) to
            corresponding values
            ProtetoException in case of error
        """
        Log.info("-- get_packages() --")
        params = {'productName': product_name}
        if product_version is not None:
            params['productVersion'] = product_version
        if package_name is not None:
            params['packageName'] = package_name
        if package_version is not None:
            params['packageVersion'] = package_version
        return http_get_method(url=get_packages_url, params=params)

    @staticmethod
    def get_pod_snapshots(include_time, http_get_method):
        """
        The Function to call AASDK API to fetch the details of all snapshots of the POD
        Args:
            include_time (boolean): whether to return timestamp at which the snapshot was taken along with the name
            http_get_method (function): HTTP GET function

        Returns:
            response (dict): A dict with keys status, status_code and response_text(api response) to
            corresponding values
            ProtetoException in case of error
        """
        Log.info("-- get_pod_snapshots() --")
        params = None
        if include_time is not None:
            params['includeTime'] = include_time
        return http_get_method(url=get_pod_snapshots_url, params=params)

    @staticmethod
    def get_vm_snapshots(hostname, http_get_method):
        """
        The Function to call AASDK API to fetch the details of all snapshots of a VM in the POD or of all VMs
        Args:
            hostname (string): The name of the host for which the snapshot details has to be fetched
            http_get_method (function): HTTP GET function

        Returns:
            response (dict): A dict with keys status, status_code and response_text(api response) to
            corresponding values
            ProtetoException in case of error
        """
        Log.info("-- get_vm_snapshots() --")
        params = None
        if hostname is not None:
            params = {'hostName': hostname}
        return http_get_method(url=get_vm_snapshots_url, params=params)

    @staticmethod
    def open_port_on_windows_clients(port_number, http_get_method):
        """
        The Function to call AASDK API to open a specific Port on all windows machines of the POD
        Args:
            port_number (int): The port number which has to be opened in the windows clients.
            http_get_method (function): HTTP GET function

        Returns:
            response (dict): A dict with keys status, status_code and response_text(api response) to
            corresponding values
            ProtetoException in case of error
        """
        Log.info("-- open_port_on_windows_clients() --")
        params = {'portNumber': port_number}
        return http_get_method(url=open_port_on_windows_clients_url, params=params)

    @staticmethod
    def pod_snapshot_create(name, http_post_method):
        """
        The Function to call AASDK API to create snapshot of the POD
        Args:
            name (string): The name of the snapshot to be created.
            http_post_method (function): HTTP POST function

        Returns:
            response (dict): A dict with keys status, status_code and response_text(api response) to
            corresponding values
            ProtetoException in case of error
        """
        Log.info("-- pod_snapshot_create() --")
        params = {'name': name}
        return http_post_method(url=pod_snapshot_create_url, params=params)

    @staticmethod
    def pod_snapshot_delete(name, http_post_method):
        """
        The Function to call AASDK API to delete snapshot of the POD
        Args:
            name (int): The name of the snapshot to be deleted.
            http_post_method (function): HTTP POST function

        Returns:
            response (dict): A dict with keys status, status_code and response_text(api response) to
            corresponding values
            ProtetoException in case of error
        """
        Log.info("-- pod_snapshot_delete() --")
        params = {'name': name}
        return http_post_method(url=pod_snapshot_delete_url, params=params)

    @staticmethod
    def pod_snapshot_revert(name, http_post_method):
        """
        The Function to call AASDK API to revert snapshot of the POD
        Args:
            name (int): The name of the snapshot to be reverted.
            http_post_method (function): HTTP POST function

        Returns:
            response (dict): A dict with keys status, status_code and response_text(api response) to
            corresponding values
            ProtetoException in case of error
        """
        Log.info("-- pod_snapshot_revert() --")
        params = {'name': name}
        return http_post_method(url=pod_snapshot_revert_url, params=params)

    @staticmethod
    def pod_start(http_post_method):
        """
        The Function to call AASDK API to start all machines of the POD
        Args:
            http_post_method (function): HTTP POST function

        Returns:
            response (dict): A dict with keys status, status_code and response_text(api response) to
            corresponding values
            ProtetoException in case of error
        """
        Log.info("-- pod_start() --")
        return http_post_method(url=pod_start_url)

    @staticmethod
    def pod_stop(http_post_method):
        """
        The Function to call AASDK API to stop all machines of the POD
        Args:
            http_post_method (function): HTTP POST function

        Returns:
            response (dict): A dict with keys status, status_code and response_text(api response) to
            corresponding values
            ProtetoException in case of error
        """
        Log.info("-- pod_stop() --")
        return http_post_method(url=pod_stop_url)

    @staticmethod
    def set_efi_boot(host_names, secure_boot, http_post_method):
        """
        The Function to call AASDK API to change VM Boot Firmware to UEFI
        Args:
            host_names (list): List of the host names in which UEFI has to be enabled
            secure_boot (boolean): Whether or not secure_boot has to be enabled
            http_post_method (function): HTTP POST function

        Returns:
            response (dict): A dict with keys status, status_code and response_text(api response) to
            corresponding values
            ProtetoException in case of error
        """
        Log.info("-- set_efi_boot() --")
        params = {}
        if host_names is not None:
            params = {'hostnames': host_names}
        if secure_boot is not None:
            params['secureboot'] = secure_boot
        return http_post_method(url=set_efi_boot_url, json=params)

    @staticmethod
    def uninstall_products_from_end_points(epo_hostname, data, branch, timeout, http_post_method):
        """
        The Function to call AASDK API to uninstall products from endpoints
        Args:
            epo_hostname (string): The hostname of the ePO machine in the POD
            data (dict): The details of the Product to be uninstalled.
                E.g.: { "packageName": "DXL_____1000", "version": "3.0.0.334",
                 "machines": ["935W7X64", "935W7X32"] }
            branch (string): The branch in epo to be used
            timeout (int): The timeout till which AASDK should wait
            http_post_method (function): HTTP POST function

        Returns:
            response (dict): A dict with keys status, status_code and response_text(api response) to
            corresponding values
            ProtetoException in case of error
        """
        Log.info("-- uninstall_products_from_end_points() --")
        params = {'ePOHostName': epo_hostname}
        if branch is not None:
            params = {'branch': branch}
        if timeout is not None:
            params['timeout'] = timeout
        return http_post_method(url=uninstall_products_from_end_points_url, params=params, json=data)
