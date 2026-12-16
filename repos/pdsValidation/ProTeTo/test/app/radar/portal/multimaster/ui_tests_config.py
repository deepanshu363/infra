__copyright__ = "Copyright 2020, McAfee"
__author__ = "Mayank_Mishra@McAfee.com"

# User Inputs for tests
product_name = 'Testing Job Mayank'

launchpad_tests_to_be_executed = {'manage_product', 'manage_product_negative', 'manage_component',
                                  'manage_component_negative', 'manage_job', 'manage_job_negative', 'manage_server',
                                  'manage_server_negative'}

# For Product
create_product_test = False
update_product_test = True
create_product_negative_test = True
update_product_negative_test = True

# For Component
create_component_test = False
update_component_test = True
create_component_negative_test = True
update_component_negative_test = True

# For Job
create_job_test = True
update_job_test = True
create_job_negative_test = True
update_job_negative_test = True
manage_job_negative_test = True

# For Server
create_server_test = True
update_server_test = True
create_server_negative_test = True

# Variables for create product test, update product test and negative tests
create_product_submit = False
update_product_submit = False
create_product_negative_submit = False
update_product_negative_submit = False
new_product_long_name = 'ProTeTo-Test'
new_product_short_name = 'ProTeTo-Test'
new_product_input_email = 'Mayank_Mishra@McAfee.com'
existing_product_long_name = 'Selenium-Test'
existing_product_short_name = 'Selenium-Test'
existing_product_input_email = 'Mayank_Mishra@McAfee.com'
existing_product_xpath = '//*[@id="Component-product-id"]/option[text()="Testing Job Mayank"]'

# Variables for create component test, update component test and negative tests
create_component_submit = False
update_component_submit = False
create_component_negative_submit = False
update_component_negative_submit = False
new_component_long_name = 'selTest_Component'
new_component_short_name = 'selTest_Component'
existing_product_xpath_for_component = '//*[@id="Component-product-id"]/option[text()="Testing Job Mayank"]'
existing_component_long_name = 'selenium_test'
existing_component_short_name = 'selenium_test'
existing_component_xpath = '//*[@id="id"]/option[3]'

# Variable for managing component version tests
manage_component_version_submit = False
product_xpath_for_manage_component_version = "//*[@id='component-product-id']/option[text()='{}']".format(product_name)
component_xpath_for_manage_component_version = "//*[@id='id']/option[text()='Test']"
component_version_xpath_for_manage_component_version = "//*[@id='versionId']/option[text()='0.0.1']"

# Variables for create job test, update job test and negative tests
create_job_submit = False
update_job_submit = False
create_job_negative_submit = False
update_job_negative_submit = False
manage_job_negative_submit = False
new_job_name = 'selTest_job'
existing_product_xpath_for_job = '//*[@id="Component-product-id"]/option[text()="Testing Job Mayank"]'
existing_component_xpath_for_job = '//*[@id="job-component-id"]/option[2]'
new_job_scm_repo_url = 'git@github-lvs.corpzone.internalzone.com:mmishra/Test.git'
new_job_jenkins_file_path = 'Jenkinsfile'
new_job_scm_branch = 'master'
existing_job_xpath = '//*[@id="job-id"]/option[2]'
existing_job_name = 'API_Test_Job'

# Variables for create server test, update server test and negative tests
create_server_submit = True
update_server_submit = False
create_server_negative_submit = False
product_xpath_for_server = '//*[@id="Component-product-id"]/option[text()="Testing Job Mayank"]'
jenkins_template_name_xpath_for_server = '//*[@id="TemplateName-id"]/option[2]'
jenkins_template_version_xpath_for_server = '//*[@id="TemplateVersion-id"]/optgroup[1]/option'
jenkins_vm_size_xpath_for_new_server = '//*[@id="VMSize-id"]/option[2]'
jenkins_vm_size_xpath_for_existing_server = '//*[@id="VMSize-id"]/option[3]'
