__copyright__ = "Copyright 2020, McAfee"
__author__ = "Munichandra_Yadam@McAfee.com, Mayank_Mishra@McAfee.com"
"""
The configuration that will be used by Orbit Portal libraries
"""
staging_url = "https://orbit.build.qa.corp.mcafee.com/"
production_url = "https://orbit.build.corp.mcafee.com"

########################## Other Variables #############################################################################
is_latest_version = False

########################## Variable for Jenkins Login/Logout ###########################################################
jenkins_login_username_element_id = "j_username"
jenkins_login_password_element_name = "j_password",
jenkins_login_button_id = "yui-gen1-button"
jenkins_logout_button_xpath = '//*[@id="header"]/div[2]/span/a[2]/b'
jenkins_newer_version_login_xpath = '/html/body/div/div/form/div[3]/input'
jenkins_newer_version_logout_xpath = '//*[@id="header"]/div[3]/a[2]'

########################## Variable for Managing Jenkins ###############################################################
manage_jenkins_xpath = '//*[@id="tasks"]/div[6]/span/a/span[2]'
jenkins_newer_version_manage_jenkins_xpath = '//*[@id="tasks"]/div[6]/span/a/span[2]'
configure_system_xpath = '//*[@id="main-panel"]/div[3]/a/dl/dt'
test_name = "system_message"
sample_text = "This is proteto framework"
save_button_xpath = '/html/body/div[6]/div[2]/form/table/tbody/tr[578]/td/div[2]/div[2]/span[1]/span/button'

########################## Variable for Managing Job in Jenkins ########################################################
jenkins_click_folders_xpath_prefix = '//*[@id="job_'
jenkins_click_folders_xpath_suffix = '"]/td[3]/a'
jenkins_disable_enable_pipeline_job_button_id = 'yui-gen6-button'
jenkins_trigger_build_xpath = '//*[@id="tasks"]/div[4]/span/a/span[2]'
jenkins_trigger_build_submit_xpath = '//*[@id="yui-gen6-button"]'
