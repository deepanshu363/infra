__copyright__ = "Copyright 2020, McAfee"
__author__ = "balu_thomas@mcafee.com, Shravan_bommu@mcafee.com"
"""
The configuration that will be used by CDA API libraries
"""
staging_url = "https://eportalstage.corp.entsec.com/Services/"
production_url = "https://eportal.corp.entsec.com/Services/"
auth_type = 'ntlm'
get_config_url = 'Provisioning/CDAAPI/getConfig'
duplicate_config_url = 'Provisioning/CDAAPI/duplicateConfig'
create_config_url = 'Provisioning/CDAAPI/createPod'
validate_config_url = 'Provisioning/CDAAPI/validateConfig'
get_job_status_url = '/Provisioning/CDAAPI/getJobStatus/'
modify_config_url = '/Provisioning/CDAAPI/modifyConfig'
free_lease_url = 'Provisioning/CDAAPI/freeLease/'
execute_async_url = 'Provisioning/CDAAPI/ExecuteAsync'
get_cda_machines_url = 'Provisioning/CDAAPI/getCDAMachines'
get_config_id_from_pod_num_url = 'Provisioning/CDAAPI/getConfigIdFromPodNumber'
get_test_results_url = 'Provisioning/CDAAPI/getTestResults/'
wait_for_execute_status_url = 'Provisioning/CDAAPI/WaitForExecuteStatus/'
get_lease_list_url = 'Provisioning/CDAAPI/getLeaseListForConfig/'
svc_extend_lease_url = 'Provisioning/CDA/svcExtendLease'
is_shareable_url = '/CDA/Configs/{}/isShareable/{}'
pod_usage_url = '/CDA/Users/{}/{}/podUsage'

