__copyright__ = "Copyright 2020, McAfee"
__author__ = "Mayank_Mishra@McAfee.com"

jenkins_server_url = "https://orbit.build.qa.corp.mcafee.com"
radar_server_url = "https://radar.qa.corp.mcafee.com"

# User input for test
product_name = "Test-Mayank"
component_name = "Tests"
job_name = "Test_Job"
component_version = "4.0.0"
new_product_long_name = "new_product_long_name"
new_product_short_name = "new_product_short_name"
new_component_long_name = "new_component_long_name"
new_component_short_name = "new_component_short_name"
new_job_name = "new_job_name"
new_job_scm_repo_url = "new_job_scm_repo_url"
new_job_jenkins_file_path = "new_job_jenkins_file_path"
new_job_scm_branch = "new_job_scm_branch"
new_product_input_email = "new_product_input_email"
job_xpath_for_triggering_build_from_radar = '//div[2]/div/div[5]'
product_name_for_radar_build_trigger = 'Test-Mayank'
radar_build_trigger_name = 'Selenium_Test_Trigger'
jenkins_job_path_to_validate_radar_build_trigger = 'McAfee/Corporate_Products/Test-Mayank/NA/Test/Test_Job'

# Variables for Managing Product
create_new_product = False
submit_product_changes = True
existing_product_xpath = "//*[@id='Product-id']/option[text()='{}']"
existing_product_new_short_name = 'Test-Mayank'
existing_product_new_long_name = 'Test-Mayank1'
email = 'mayank_mishra@mcafee.com'

# Variables for Managing Component
create_new_component = False
submit_component_changes = True
existing_product_xpath_for_component = "//*[@id='Component-product-id']/option[text()='{}']"
existing_component_xpath_for_component = "//*[@id='id']/option[text()='{}']"
existing_component_new_short_name = 'Test'
existing_component_new_long_name = 'Test'

# Variables for Managing Component Version
submit_component_version_changes = True
product_xpath_for_manage_component_version = "//*[@id='component-product-id']/option[text()='{}']"
component_xpath_for_manage_component_version = "//*[@id='id']/option[text()='{}']"
component_version_xpath_for_manage_component_version = "//*[@id='versionId']/option[text()='{}']"

# Variables for Managing Job
create_new_job = False
submit_job_changes = True
existing_product_xpath_for_job = "//*[@id='job-product-id']/option[text()='{}']"
existing_component_xpath_for_job = "//*[@id='job-component-id']/option[text()='{}']"
existing_job_xpath = "//*[@id='job-id']/option[text()='{}']".format(job_name)
existing_job_new_name = 'Test_Job'
