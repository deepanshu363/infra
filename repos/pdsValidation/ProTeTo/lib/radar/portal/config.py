__copyright__ = "Copyright 2020, McAfee"
__author__ = "Mayank_Mishra@McAfee.com"

"""
The configuration that will be used by Radar Portal libraries
"""
staging_url = 'https://radar-qa.orbit.corp.entsec.com/'
production_url = 'https://radar.orbit.corp.entsec.com/'
icon_url=staging_url+'favicon.ico'

# <------------------------- Radar Login/Logout Page Variables -------------------------------------------------------->
radar_login_email_id = 'name'
radar_login_password_id = 'password'
radar_option_class = 'main-header-labels'
radar_logout_xpath = '//*[@id="main-header"]/div/div[2]/div[4]/span'
radar_login_button_id = 'login'
radar_home_xpath = '//*[@id="main-header"]/div/div[2]/div[1]/span'

# <------------------------- Radar Launchpad Variables ---------------------------------------------------------------->
radar_home_manage_jobs_button_xpath = '//*[@id="launchpad-link"]/a'
radar_home_open_launchpad_id = 'launchpad-link'
radar_manage_product_form_id = 'display-Product-form'
radar_manage_component_form_id = 'display-Component-form'
radar_manage_component_version_form_id = 'display-ComponentVersions-form'
radar_manage_job_form_id = 'display-Jobs-form'
radar_launchpad_submit_button_id = 'submit'
radar_launchpad_cancel_button_id = 'cancel'
radar_launchpad_cancel_button_xpath = '//*[@id="cancel"]'

# <------------------------- Variable for Managing Product ------------------------------------------------------------>
radar_manage_product_short_name_id = 'Product-short-name'
radar_manage_product_long_name_id = 'Product-long-name'
radar_manage_product_input_email_id = 'product-email'

# <------------------------- Variable for Managing Component ---------------------------------------------------------->
radar_select_component_xpath = '//*[@id="id"]/option[2]'
radar_manage_component_short_name_id = 'Component-short-name'
radar_manage_component_long_name_id = 'Component-long-name'

# <------------------------- Variable for Managing Component ---------------------------------------------------------->
radar_disable_component_version_active_status_id = 'version-active-no'
radar_set_next_build_number_id = 'version-next-build-number'

# <------------------------- Variable for Managing Job ---------------------------------------------------------------->
radar_manage_job_name_id = 'name'
radar_manage_job_select_scm_git_xpath = '//*[@id="scmProvider"]/option[3]'  # SCM is: Git
radar_manage_job_pipeline_job_id = 'pipeline-job'  # Job Type is: Pipeline
radar_manage_job_repo_url_id = 'scmRepositoryURL'
radar_manage_job_jenkins_file_path_id = 'scmScriptPath'
radar_manage_job_scm_branch_id = 'scmBranch'
radar_change_job_active_status_no_id = 'job-active-no'

# <------------------------- Variable for Managing Servers ------------------------------------------------------------>
product_xpath_for_server = '//*[@id="Servers-product"]/option[text()="{0}"]'
jenkins_template_name_xpath_for_server = '//*[@id="TemplateName-id"]/option[text()="{0}"]'
jenkins_template_version_xpath_for_server = '//*[@id="TemplateVersion-id"]/optgroup[1]/option[text()="{0}"]'
# TODO: Keeping this as a place holder, fix will be coming soon
# When using snapshot template version i.e., the ones not release use below xpath
# jenkins_template_version_xpath_for_server = '//*[@id="TemplateVersion-id"]/optgroup[2]/option[text()="{0}"]'
jenkins_vm_size_id_new_server = 'vm-size-{}'
radar_manage_server_form_id = 'display-Servers-form'
radar_manage_server_status_xpath = '//*[@id="launchpad-panel"]/div[2]/div[2]/div/form/div[6]/div[2]/div/div/' \
                                   'div[4]/span[2]'
radar_manage_server_refresh_button_id = 'refresh'
radar_manage_server_jenkins_url_xpath = '//*[@id="release-notes-link"]'
radar_manage_server_destroy_server_button_id = 'destroy-server'
radar_manage_server_ip_value_xpath = '//*[@id="launchpad-panel"]/div[2]/div[2]/div/form/div[6]/div[2]/div/div/' \
                                     'div[2]/span[2] '
radar_manage_server_confirm_button_id = 'ok'

# <------------------------- Variable for Build Details --------------------------------------------------------------->
radar_click_on_latest_build = '//*[@id="root"]/div/div/div[2]/div/div[2]/div/div/div[3]/div/div[2]/table/tbody/tr[1]'
radar_get_build_number = '//*[@id="build-tabs-pane-1"]/div/div/div[1]/div/div[2]/div[1]/table/tbody/tr[1]/td[2]'
radar_get_build_record_id = '//*[@id="build-tabs-pane-1"]/div/div/div[1]/div/div[2]/div[1]/table/tbody/tr[9]/td[2]'
radar_get_build_milestone = '//*[@id="build-page"]/div[2]/div/div[2]/div'

# <------------------------- Variable for Product Details ------------------------------------------------------------->
radar_build_now_button = 'build-now'
radar_trigger_build_submit_button_id = 'cancel'
radar_trigger_build_cancel_button_id = 'close'

# <------------------------- Variable for Build Trigger --------------------------------------------------------------->
radar_manage_build_triggers_form_id = 'triggers'
radar_create_build_trigger_button_id = 'create'
radar_build_trigger_name_id = 'name'
radar_set_build_trigger_component_div_xpath = '//div[4]/div/div[2]/div/div/div'
radar_set_build_trigger_component_xpath = '//div[2]/div/div[2]/div/div[3]'
radar_set_build_trigger_component_version_div_xpath = '//div[5]/div/div[2]/div/div/div'
radar_set_build_trigger_component_version_xpath = '//div[6]'
radar_set_build_trigger_select_milestone_div_xpath = '//div[6]/div/div[2]/div/div/div'
radar_set_build_trigger_select_milestone_xpath = '//div[2]/div/div[2]/div/div[2]'

radar_select_trigger_downstream_product_div_xpath = '//div[8]/div/div[2]/div/div/div'
radar_select_trigger_downstream_product_xpath = '//div[148]'
radar_select_trigger_downstream_component_div_xpath = '//div[9]/div/div[2]/div/div/div'
radar_select_trigger_downstream_component_xpath = '//div[2]/div/div[2]/div/div[3]'
radar_select_trigger_downstream_job_div_xpath = '//div[10]/div/div[2]/div/div/div'
radar_select_trigger_downstream_job_xpath = '//div[2]/div/div[2]/div/div[2]'
radar_submit_trigger_xpath = '//div[3]/button'
