__copyright__ = "Copyright 2022, Trellix"
__author__ = "balu_thomas@mcafee.com, Shravan.bommu@trellix.com"

"""
The configuration that will be used by CDA Portal libraries
"""

staging_url = "https://eportalstage.corp.entsec.com"
production_url = "https://eportal.corp.entsec.com"
refresh_configurations = '//*[@id="ConfigGrid"]/div/a[5]'
refresh_templates_xpath = '//*[@id="ReferenceConfigGrid"]/div/a[5]'
loading_image_class = 'k-loading-image'
cda_config_url_endpoint = '/Provisioning/CDAConfig?classicView=1'
cda_config_url_endpoint_actions = '/Provisioning/CDAConfig'
cda_dev_login_url_endpoint = "/Account/DevLogin"
dev_login_username_xpath = '//*[@id="usernameBox"]'
dev_login_password_xpath = '//*[@id="passBox"]'
dev_login_submit_xpath = '//*[@id="btnSubmit"]'
# ----------------------------------------------------------------------------------------------------------------------
create_config_button_prop = "location.href='/Provisioning/CDAConfig/CreateEx'"
create_config_button_xpath = "/html/body/div[1]/input[1]"
filter_by_name_xpath = "//*[@id='ConfigGrid']/table/thead/tr/th[4]/a[1]/span"
filter_by_id_xpath = "//*[@id='ConfigGrid']/table/thead/tr/th[3]/a[1]/span"
filter_sub_menu_xpath = "//span[contains(.,'Filter')]"
columns_sub_menu_xpath = "//span[contains(.,'Columns')]"
config_list_xpath = "//*[@id='ConfigGrid']/table/tbody/tr"
delete_config_href = "/Delete/"
delete_config_id = 'Delete_{0}'
delete_config_failure_class = "failure"
delete_alert_text = "Are you sure you want to delete CDA Configuration {}?"
hide_nav_bar_script = "var navBar = document.getElementsByClassName('navbar-fixed-top');var i;" \
                      "for (i = 0; i < navBar.length; i++) {{navBar[i].style.display = 'none';}}"
duplicate_config_text = "return duplicateConfigPopup('{0}');"
duplicate_config_name_xpath = '//*[@id="sName"]'
duplicate_config_save_xpath = '//*[@id="submit-name"]'
filter_by_name_template_xpath = '//*[@id="ReferenceConfigGrid"]/table/thead/tr/th[4]/a[1]/span'
filter_sub_menu_template_css = 'span.k-menu-expand-arrow.k-icon.k-i-arrow-60-right'
clear_filter_id_template_css = 'div > form > div > div:nth-child(7) > button:nth-child(2)'
filter_by_id_template_xpath = '//*[@id="ReferenceConfigGrid"]/table/thead/tr/th[3]/a[1]/span'
template_list_xpath = '//*[@id="ReferenceConfigGrid"]/table/tbody/tr[1]'
duplicate_template_text = "return duplicateConfigPopup('{0}');"
duplicate_template_name_xpath = '//*[@id="sName"]'
duplicate_template_save_xpath = '//*[@id="submit-name"]'
show_templates_checkbox_xpath = '//label[contains(.,"Show Templates")]'
show_templates_checkbox_status_xpath = '//*[@id="showCDATemplatesCheckbox"]'
lease_config_link_xpath = '//*[@id="Lease_{0}"]'
lease_config_success_pop_up_class = 'success'
lease_config_failure_pop_up_class = 'failure'
config_grid_after_filter_xpath = '//*[@id="ConfigGrid"]/table/tbody/tr'
config_grid_jobs_link_text = 'Jobs'
job_grid_first_row_xpath = '//*[@id="grid_jobs_for_{0}"]/table/tbody/tr[1]'
job_grid_steps_xpath = '//*[@id="grid_jobs_for_{0}"]/table/tbody/tr[2]/td[2]/div[2]'
job_id_grid_replace = 'grid_job_steps_for_'
lease_template_link_xpath = '//*[@id="Lease_{0}"]'
template_grid_after_filter_xpath = '//*[@id="ReferenceConfigGrid"]/table/tbody/tr'
override_lease_config_warning_xpath = '/html/body/div[12]/div[3]/button[1]'
# ----------------------------------------------------------------------------------------------------------------------
create_config_name_text_xpath = "//*[@id=\"sName\"]"
create_config_pod_re_use_enable_xpath = '//*[@id="reuseEnabled"]'
create_config_stored_pods = '//*[@id="divGenConfig"]/div[1]/div[2]/div/div[3]/span/span/input[1]'
create_config_stored_pods_input = '//*[@id="maxStored"]'
create_config_error_class = "validationError"
create_config_validation_class = "validationStatus"
create_config_save_xpath = "//*[@id=\"submit_req\"]"
create_config_test_suites = '//*[@id="pbDivAllowedSuites"]/div/div'
create_config_test_suites_list = "//*[@id='allowedTestSuiteNames_listbox']/li[text() = '{0}']"
create_config_test_suites_span = '//*[@id="allowedTestSuiteNames_taglist"]/li/span[1]'
create_config_pod_type = '//*[@id="divGenConfig"]/div[1]/div[3]/div[1]/span'
create_config_pod_type_list = "//ul[@id='podType_listbox']"
create_config_pod_location = "//*[@id='divGenConfig']/div[1]/div[1]/div[2]/span/span"
create_config_pod_location_list = "//ul[@id='geo_listbox']"
create_config_environment = '//a[contains(text(),"Environment Topology")]'
create_config_machine_templates = '//*[@id="divGenConfig"]/div[1]/div[1]/div[1]/span/span/span[1]'
create_config_machine_template_list = '//ul[@id="machineTemplate_listbox"]'
create_config_machine_table = '//*[@id="Machines"]/table'
create_config_table_machine_edit = 'k-grid-edit'
create_config_table_machine_delete = 'k-grid-delete'
create_config_add_machine = '//a[contains(text(),"Add Machine")]'
create_config_machine_name = '//*[@id="srcMachine_listbox"]/li[text() = "{0}"]'
create_config_machine_list = '//*[@aria-owns="srcMachine_listbox"]'
create_config_add_machine_label = '//*[@id="Machines"]/table/tbody/tr[1]/td[2]/span[1]/span/span[1]'
create_config_machine_quantity = '//*[@id="Machines"]/table/tbody/tr[1]/td[5]/span[1]/span/input[1]'
create_config_machine_quantity_input = '//input[@id="Quantity"]'
create_config_machine_update = '//a[contains(text(),"Update")]'

# -------------------------------------------------------------------------------------------------------------------
sw_database_list = ['Python', 'EPO', 'Corretto', 'Chrome', 'TortoiseSVN', 'WinSCP', 'VMRC', 'NativeRestAgent',
                    'AASDKbld', 'InteropTool', 'TEF', 'MISDevTools', 'Git', 'CDAWrappers']

create_config_software_table = '//a[contains(text(),"Software Components")]'
add_software_component = '(//a[contains(text(),"Add")])[3]'
add_software_alert_text = 'Warning: A build number that ends in a (*) should have a set promo state to function ' \
                          'correctly. Are you sure that you want this configuration?'
software_components_table = '//*[@id="Softwares"]/table/tbody/tr'
software_components_table_row = '//*[@id="Softwares"]/table/tbody/tr[{0}]/td[{1}]'
software_components_table_columns = '//*[@id="Softwares"]/table/tbody/tr[1]/td'
software_override_default_button_xpath = "(//a[contains(text(),'Override Default')])[{}]"
software_add_edit_button_xpath = '//tr[{}]/td[7]/a'
software_add_delete_button_xpath = '//tr[{}]/td[7]/a[2]'
software_add_button_xpath = '//*[@id="Softwares"]/div/a'
software_add_name_xpath = '//*[@id="SoftwareName"]'
software_add_name_list_xpath = '//*[@id="SoftwareName_listbox"]/li[text() = "{0}"]'
software_add_version_xpath = '//*[@id="Version"]'
software_add_version_list_xpath = '//*[@id="Version_listbox"]/li[text() = "{0}"]'
software_add_update_button = '/html/body/div/div/div/div/a[text() = "Update"]'
software_add_change_promo_check_xpath = '//*[@id="divAddNewProduct"]/div[1]/div[4]/div[1]/label'
software_add_promo_state_condition_xpath = '//*[@id="divAddNewProduct"]/div[1]/div[4]/div[2]/span/span/span[2]/span'
software_add_promo_state_condition_list_xpath = '//*[@id="promoStateOperator_listbox"]/li[text() = "{0}"]'
software_add_promo_state_xpath = '//*[@id="divAddNewProduct"]/div[1]/div[4]/div[3]/span/span/span[2]/span'
software_add_promo_state_list_xpath = '//*[@id="PromoState_listbox"]/li[text() = "{0}"]'
software_add_override_artifact_xpath = '//*[@id="divAddNewProduct"]/div[1]/div[2]/div/label'
software_add_artifact_table = '//*[@id="newProdArtifactAssigns"]/table/tbody/tr'
software_add_artifact_table_row = '//*[@id="newProdArtifactAssigns"]/table/tbody/tr[{0}]/td[{1}]'
software_add_artifact_edit_xpath = '//*[@id="newProdArtifactAssigns"]/table/tbody/tr[{0}]/td[6]/a'
software_add_artifact_machines_xpath = '//*[@id="divEditArtifactAssignment"]/div/div[2]/div/div/div/input'
software_add_artifact_machines_list_xpath = '//*[@id="assignmentSelections_listbox"]/li[text() = "{0}"]'
software_add_artifact_update_button_xpath = '/html/body/div[15]/div[2]/div/div[2]/a[1]'

# -------------------------------------------------------------------------------------------------------------------
additional_settings_xpath = '//a[contains(text(),"Additional Settings")]'
additional_settings_add_button_xpath = '//*[@id="GridUserParameters"]/div/a'
additional_settings_can_copy_xpath = '//*[@id="CanCopy"]'
additional_author_field_xpath = '//*[@id="formUpdate"]/div[2]/div/input'
additional_author_list_xpath = '//*[@id="CCUserNames_listbox"]'

# -------------------------------------------------------------------------------------------------------------------
edit_href_xpath = "/UpdateEx/{0}"
edit_config_button_xpath = '//*[@id="ConfigGrid"]/table/tbody/tr[17]/td[10]/a[1]'
show_all_checkbox_xpath = "//label[contains(.,'Show All')]"
show_all_checkbox_status_xpath = "//*[@id='showAllCDAConfigsCheckbox']"
pod_reuse_checkbox_status_xpath = "//*[@id='reuseEnabled']"
share_stored_pod_checkbox_status_xpath = "//*[@id='shareEnabled']"
additional_setting_table_xapth = "//*[@id='GridUserParameters']/table/tbody/tr"
additional_setting_delete_button_xpath = '//*[@id="GridUserParameters"]/table/tbody/tr[{0}]/td[4]/a[text() = "Delete"]'
additional_setting_test_param_row = '//*[@id="GridUserParameters"]/table/tbody/tr[{0}]/td[{1}]'
authors_list_x_path = "//*[@id ='CCUserNames_taglist']"
author_delete_button_x_path = "//*[@id = 'CCUserNames_taglist']/li[{0}]/span[2]/span"
get_test_suites_list_xpath = "//*[@id='allowedTestSuiteNames_taglist']"
test_suite_delete_button_xpath = "//*[@id='allowedTestSuiteNames_taglist']/li[{}]/span[2]/span"
template_checkbox_status_xpath = "//*[@id='isReferenceConfig']"
template_checkbox_click_xpath = "//*[@id='divGenConfig']/div[1]/div[1]/div[3]/div/label"
archive_checkbox_status_xpath = "//*[@id='isArchived']"
archive_checkbox_click_xpath = "//*[@id='divGenConfig']/div[1]/div[1]/div[3]/div/span[1]/label"
prevent_archive_checkbox_status_xpath = "//*[@id='ExcludeFromArchive']"
prevent_archive_checkbox_click_xpath = "//*[@id='divGenConfig']/div[1]/div[1]/div[3]/div/span[2]/label"
new_config_email_checkbox_xpath = '//*[@id="formUpdate"]/label'
new_config_email_checkbox_status_xpath = "//*[@id='sendUpdatedEmail']"
edit_config_email_checkbox_xpath = '//*[@id="formUpdate"]/label'
edit_config_email_checkbox_status_xpath = "//*[@id='sendUpdatedEmail']"

#  Leases tab
lease_tab_xpath = "(//a[contains(text(),'Leases')])"
leases_table_xapth = '//*[@id="grid_leases_for_{}"]/table/tbody/tr'
leases_table_xapth_pod_num = '//*[@id="grid_leases_for_{}"]/table/tbody/tr[{}]/td[10]'
expand_config_xpath = "//div[@id='ConfigGrid']/table/tbody/tr/td/a"
leases_tab_xpath = "//li[2]/span"
lease_details_xpath = '//*[@id="grid_leases_for_{}"]/table/tbody/tr[{}]/td[11]/a[1]'
leases_details_page_xpath = '//*[@id="PopupPH"]'
yes_button_xpath = "//div[3]/button"
remaining_lease_time_xapth = '//*[@id="grid_leases_for_{}"]/table/tbody/tr[{}]/td[6]'
leases_items_per_page_xpath = '//div[@id="grid_leases_for_{}"]/div/span/span/span/span'
leases_all_items_xpath = "//li[contains(text(),'All')]"
leases_manage_link_xpath = '/Provisioning/PodManage?jmsID={}'
extend_lease_link_xpath = '/Services/Provisioning/CDA/extendLease?jmsID={}'
free_lease_link_xpath = '/Services/Provisioning/CDA/releaseLeaseNow?jmsID={}'

#  Jobs Tab
Jobs_tab_xpath = "(//a[contains(text(),'Jobs')])"
jobs_table_row_xpath = '//*[@id="grid_jobs_for_{}"]/table/tbody/tr'
jobs_table_xapth_pod_num = '//*[@id="grid_jobs_for_{}"]/table/tbody/tr[{}]/td[10]'
jobs_items_per_page_xpath = '//div[@id="grid_jobs_for_{}"]/div/span/span/span/span'
jobs_all_items_xpath = "//li[contains(text(),'All')]"
jobs_test_results_link_xpath = '//*[@id="grid_jobs_for_{}"]/table/tbody/tr[{}]/td[11]'
jobs_test_results_href_xpath = "/Metrics/GenMetrics/GuidDetails?guid={}"

# POD Actions ---------------------------------------------------------------------------------------------------------
pod_actions_button_xpath = "//a[contains(text(),'View POD Actions')]"
create_snapshot_link_xpath = "//*[@id='snapshotTab-tab-1']/span"
reload_snapshots_link_xpath = '//*[@id="refresh-button"]'
snapshot_name_text_xpath = "//input[@id='snapshotName']"
snapshot_create_button_xpath = "//input[@value='Create']"
view_snapshot_link_xpath = "//*[@id='snapshotTab-tab-2']/span[2]"
snapshot_list_xpath = "//select[@id='snapshotlist']"
snapshot_name_in_list_xpath = "//*[@id='snapshotlist']/option[contains(text(), '{0}')]"
snapshot_select_all_xpath = "//input[@type='checkbox']"
snapshot_select_machine_xpath = "//*[@id='{}']"
snapshot_revert_button_xpath = "//button[@id='snapshotrevert']"
snapshot_delete_button_xpath = "//button[@id='snapshotdelete']"
pod_machines_button_xpath = "//a[contains(text(),'View POD Machines')]"
power_off_pod_button_xpath = "//button[contains(text(),'Power On Pod')]"
power_on_pod_button_xpath = "//button[contains(text(),'Power Off Pod')]"
snapshot_individual_vms_xpath = "//*[@id='MachineSelection_Individual VMs']"
snapshot_include_memory_xpath = "//*[@id='includememory']"
snapshot_include_memory_label_xpath = "//label[contains(.,'Include Memory')]"
snapshot_all_machines_xpath = "//*[@id='selectall']"
snapshot_all_machines_label_xpath = "//label[contains(.,'Select All')]"
snapshot_machine_name_xpath = "//*[@id='{}']"
snapshot_machine_name_label_xpath = "//label[contains(.,'{}')]"
turn_off_pod_button_xpath = "//button[contains(text(),'Power Off Pod')]"
turn_on_pod_button_xpath = "//button[contains(text(),'Power On Pod')]"
pod_manage_clients_xpath = "//a[contains(text(),'Clients')]"
pod_manage_servers_xpath = "//a[contains(text(),'Servers')]"
pod_manage_events_xpath = "//a[contains(text(),'Events')]"
pod_manage_disk_usage_xpath = "//a[contains(text(),'Disk Usage')]"
pod_manage_clients_table_xpath = '//*[@id="Machines-1"]/div[1]/table/tbody'
pod_manage_servers_table_xpath = '//*[@id="Machines-2"]/div[1]/table/tbody'
pod_manage_events_table_xpath = '//*[@id="GridPodEvents"]/table/tbody'
pod_manage_disk_usage_stat_circle_css = '#Pod_Disk_Usage_By_Date circle:nth-child(3)'


# CDA Dashboard configurations
cda_dashboard_url_endpoint = '/dashboard'
dashboard_create_plus_button_xpath = '//*[@id="fab"]/span'
dashboard_new_configuration_xpath = "//strong[contains(.,'Configuration')]"
dashboard_configs_grid_table_xpath = '//*[@id="ConfigGrid"]/table/tbody'
dashboard_config_name_menu_filter_xpath = "//div[5]/div[2]/div[2]/table/thead/tr/th[3]/a/span"
dashboard_config_id_menu_filter_xpath = '//div[5]/div[2]/div[2]/table/thead/tr/th[2]/a'
dashboard_include_template_checkbox_status_id = 'includeTemplates'
dashboard_all_users_checkbox_status_id = 'includeAllUserConfigs'
dashboard_include_template_checkbox_xpath = "//input[@id='includeTemplates']"
dashboard_all_users_checkbox_xpath = "//input[@id='includeAllUserConfigs']"
dashboard_duplicate_config_xapth = "//div[@title='Duplicate config id {}']"
dashboard_lease_config_xapth = "//div[@id='ConfigGrid']/table/tbody/tr/td[15]/div[3]"
dashboard_refresh_configurations = '//*[@id="ConfigGrid"]/div[1]/a[5]'
dashboard_delete_config_id_xpath = "//div[@onclick='return deleteConfigConfirm({})']"
dashboard_yes_button_xpath = "//button[contains(.,'Yes')]"
dashboard_actions_three_dots_xpath ="//div[@id='ConfigGrid']/table/tbody/tr/td[15]/div[4]"
dashboard_more_actions_run_tests_xpath = "//div[@id='ConfigGrid']/table/tbody/tr/td[15]/div[5]/div[2]/span[2]"
dashboard_select_interop_internal_cda_sanity_test_checkbox = "//input[@id='check-test-0']"
dashboard_test_run_run_xpath = "//button[contains(.,'Run')]"

dashboard_my_pods_grid_table_xpath = '//*[@id="LeaseGrid"]'
dashboard_pod_num_menu_filter_xpath = '//th/a/span'
dashboard_my_pods_columns_config_id_select_xpath = "//span[contains(.,'Config Id')]"
dashboard_my_pods_columns_job_id_id_select_xpath = "//span[contains(.,'Job GUID')]"
dashboard_my_pods_lease_details_xpath = "//span[contains(.,'Lease')]"
dashboard_my_pods_delete_pod_xpath = '//*[@id="LeaseGrid"]/table/tbody/tr/td[14]/div[1]'
dashboard_my_pods_refresh_xpath = "(//a[contains(@href, '#')])[34]"
dashboard_all_users_pods_checkbox_status_id = 'includeAllUserPods'
dashboard_all_users_pods_checkbox_xpath = "//input[@id='includeAllUserPods']"
dashboard_include_token_shared_checkbox_status_id = 'includeTokenShared'
dashboard_include_token_shared_checkbox_xpath = "//input[@id='includeTokenShared']"
dashboard_include_shared_automations_checkbox_status_id = 'includeSharedAutomations'
dashboard_include_shared_automations_checkbox_xpath = "//input[@id='includeSharedAutomations']"
dashboard_include_all_users_automations_checkbox_status_id = 'includeAllUserAutomations'
dashboard_include_all_users_automations_checkbox_xpath = "//input[@id='includeAllUserAutomations']"

dashboard_automations_grid_table_xpath = '//*[@id="AutomationsGrid"]'

