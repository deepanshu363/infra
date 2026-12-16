__copyright__ = "Copyright 2020, McAfee"
__author__ = "Mayank_Mishra@McAfee.com"

"""
The configuration that will be used by Radar API libraries
"""
staging_url = 'https://radar-qa.orbit.corp.entsec.com:8080/v1/api/'
production_url = 'https://radar.orbit.corp.entsec.com:8080/v1/api/'
authorization_url = 'Membership/Authenticate'

# <------------------------- Get Methods Variable --------------------------------------------------------------------->
get_bom_record_url = 'bom/Bom'
get_protex_record_url = 'Protex/ProtexResults'
get_build_records_url = 'Build/BuildRecords'
get_build_record_url = 'Build/BuildRecord'
get_console_log_url = 'Build/ConsoleLog'
get_coverity_record_url = 'Coverity/CoverityResults'
get_bullseye_record_url = 'CodeCoverage/CodeCoverageResults'
get_radar_configuration_groups_url = 'buildconfiguration/GetGroups'
get_values_for_group_url = 'buildconfiguration/GetValuesForGroup'

# <------------------------- Post Methods Variable --------------------------------------------------------------------->
post_protex_record_url = '/Protex/ProtexResults'
post_build_milestone_url = 'Build/BuildMilestone'
post_retain_build_permanently = 'Build/RetainBuildPermanently'
post_create_docker_image = 'DockerImage/Create'
post_update_docker_image = 'DockerImage/Update'
post_delete_docker_image = 'DockerImage/Delete'
post_reconfigure_server = 'Provisioning/Reconfigure'
# InterOp controller -- PDS Validation (ProTeTo) regression reporting target.
# NOTE: no leading slash; HttpConnection concatenates onto the base URL which
# already ends in '/v1/api/'. A leading slash would produce a double slash.
post_interop_test_record_url = 'InterOp/InterOpTestRecord'
post_interop_test_suite_result_url = 'InterOp/InterOpTestSuiteResult'
post_interop_test_record_result_url = 'InterOp/InterOpTestRecordResult'
# Test controller -- per-build "Test" tab (same target radar-uploader writes to).
post_test_record_url = 'Test/TestRecord'
