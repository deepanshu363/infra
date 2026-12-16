__copyright__ = "Copyright 2020, McAfee"
__author__ = "Shravan_bommu@mcafee.com"


"""
The configuration that will be used by AASDK API libraries
"""
aasdk_url = 'http://localhost:7071'
aasdk_ctrl_url = 'http://{}ctrl.cda.bea.lab:7071'
no_proxy_ctrl_url = '{}ctrl.cda.bea.lab'
get_pod_number = '/v1/PodInfo/GetPodNumber'
get_servers_url = '/v1/PodInfo/GetServers'
get_servers_url_with_param = '/v1/PodInfo/GetServers?mvepo='
get_clients_url = '/v1/PodInfo/GetClients'
get_epo_urls = '/v1/PodInfo/GetEpoUrls'
get_epo_details = '/v1/PodInfo/GetEpoDetails'
get_pod_prefix = '/v1/PodInfo/GetPodPrefix'
get_pod_config = '/v1/PodInfo/GetPodConfig'
get_lease_details = '/v2/PodInfo/LeaseDetails'
get_lease_details_with_param = '/v2/PodInfo/LeaseDetails?mvepo='
get_machines = '/v2/PodInfo/GetMachines'
get_machines_with_param = '/v2/PodInfo/GetMachines?mvepo='
get_pod_credentials = '/v1/PodInfo/GetPodCredentials'
get_build_done_url = '/v1/Job/BuildDone'
get_job_id_url = '/v1/Job/GetJobId'
get_log_path_url = '/v1/Job/GetLogPath'
get_results_url = '/v1/Job/GetResultsUrl'
get_test_wrapper_url = '/v1/Job/GetTestWrapper'
get_triggered_bls_id_url = '/v1/Job/GetTriggeredBLSID'
get_wrappers_params_url = '/v1/Job/GetWrapperParameters'
post_results_url = '/v1/Job/PostResults'
download_directory_url = '/v1/Remoting/DownloadDirectory'
download_file_url = '/v1/Remoting/DownloadFile'
execute_async_url = '/v1/Remoting/ExecuteAsync'
get_execute_status_url = '/v1/Remoting/GetExecuteStatus'

"""
MDE & MNE API
"""
mde_used_sector_encryption = '/v1/Products/MDE/AllowOnlyUsedSectorsForEncryption'
mde_decrypt_client = '/v1/Products/MDE/DecryptClient'
mde_encrypt_client = '/v1/Products/MDE/EncryptClient'
mde_disable = '/v1/Products/MDE/DisableMDE'
mne_used_space_encryption = '/v1/Products/MNE/BitlockerCanEncryptUsedSpaceOnly'

"""
POD Management APIs
"""
check_in_extension_url = '/v1/PodMgmt/CheckInExtension'
check_in_package_url = '/v1/PodMgmt/CheckInPackage'
deploy_packages_to_endpoints_url = '/v1/PodMgmt/DeployPackageToEndPoints'
deploy_sql_server_mgmt_studio_url = '/v1/PodMgmt/DeploySQLServerMgmtStudio'
deploy_updates_to_endpoints_url = '/v1/PodMgmt/DeployUpdateToEndPoints'
deploy_upgrade_to_app_server_url = '/v1/PodMgmt/DeployUpgradeToAppServer'
get_current_snapshot_url = '/v1/PodMgmt/GetCurrentSnapshot'
get_extension_url = '/v1/PodMgmt/GetExtensions'
get_packages_url = '/v1/PodMgmt/GetPackages'
get_pod_snapshots_url = '/v1/PodMgmt/GetPodSnapshots'
get_vm_snapshots_url = '/v1/PodMgmt/GetVMSnapshots'
open_port_on_windows_clients_url = '/v1/PodMgmt/OpenPortOnWindowsClients'
pod_snapshot_create_url = '/v1/PodMgmt/PodSnapshotCreate'
pod_snapshot_delete_url = '/v1/PodMgmt/PodSnapshotDelete'
pod_snapshot_revert_url = '/v1/PodMgmt/PodSnapshotRevert'
pod_start_url = '/v1/PodMgmt/PodStart'
pod_stop_url = '/v1/PodMgmt/PodStop'
set_efi_boot_url = '/v1/PodMgmt/SetEFIBoot'
uninstall_products_from_end_points_url = '/v1/PodMgmt/UninstallProductsFromEndPoints'

"""
The configuration that will be used by FED RAMP API libraries
"""
harden_clients_url = '/v1/Products/FedRamp/HardenClients'
audit_clients_url = '/v1/Products/FedRamp/AuditClients'

"""
Build APIs
"""
set_promotion_state_url = '/v1/Build/SetPromotionState'
