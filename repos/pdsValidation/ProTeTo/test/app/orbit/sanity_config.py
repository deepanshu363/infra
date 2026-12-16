jenkins_url = None
jenkins_mm_url = "https://jenkins.orbit.corp.mcafee.com/product/orbitvalidationmm/"
environment = "production"
run_in_headless = False
is_latest_version = True
sleep_time = 240

# Shared Server Jobs
"""
label_provision_job = "McAfee/Corporate_Products/Orbit-Validation/NA/orbit1/provision-labels"
service_tests_job = "McAfee/Corporate_Products/Orbit-Validation/NA/orbit1/Services-Test"
build_abort_test_job = "McAfee/Corporate_Products/Orbit-Validation/NA/orbit1/kill-job"
hello_windows = "McAfee/Corporate_Products/Orbit-Validation/NA/orbit1/Hello-World-Windows"
hello_linux = "McAfee/Corporate_Products/Orbit-Validation/NA/orbit1/Hello-World-Linux"
hello_mac = "McAfee/Corporate_Products/Orbit-Validation/NA/orbit1/Hello-World-Mac"
"""
label_provision_job = "McAfee/Corporate_Products/Orbit-Validation/NA/Sanity-Tests/provision-labels"
service_tests_job = "McAfee/Corporate_Products/Orbit-Validation/NA/Sanity-Tests/Services-Test"
build_abort_test_job = "McAfee/Corporate_Products/Orbit-Validation/NA/Sanity-Tests/kill-job"
hello_windows = "McAfee/Corporate_Products/Orbit-Validation/NA/Sanity-Tests/Hello-World-Windows"
hello_linux = "McAfee/Corporate_Products/Orbit-Validation/NA/Sanity-Tests/Hello-World-Linux"
hello_mac = "McAfee/Corporate_Products/Orbit-Validation/NA/Sanity-Tests/Hello-World-Mac"

# MM Server Jobs
label_provision_job_mm = "McAfee/Corporate_Products/OrbitValidationMM/NA/Sanity-Tests/provision-labels"
service_tests_job_mm = "McAfee/Corporate_Products/OrbitValidationMM/NA/Sanity-Tests/Services-Test"
build_abort_test_job_mm = "McAfee/Corporate_Products/OrbitValidationMM/NA/Sanity-Tests/kill-job"
hello_windows_mm = "McAfee/Corporate_Products/OrbitValidationMM/NA/Sanity-Tests/Hello-World-Windows"
hello_linux_mm = "McAfee/Corporate_Products/OrbitValidationMM/NA/Sanity-Tests/Hello-World-Linux"
hello_mac_mm = "McAfee/Corporate_Products/OrbitValidationMM/NA/Sanity-Tests/Hello-World-Mac"

# Variables for Server Creation
product_xpath_for_server = '//*[@id="Servers-product"]/option[text()="OrbitValidation"]'
jenkins_template_name_xpath_for_server = '//*[@id="TemplateName-id"]/option[text()="OrbitMasterLegacy"]'
jenkins_template_version_xpath_for_server = '//*[@id="TemplateVersion-id"]/optgroup[1]/option[text()="1.3.0.867"]'
jenkins_vm_size_xpath_for_new_server = '//*[@id="VMSize-id"]/option[2]'
jenkins_vm_size_xpath_for_existing_server = '//*[@id="VMSize-id"]/option[3]'

# Variable for MM Server
mm_product_name = 'OrbitValidationMM'
mm_vm_size = 'small'
mm_template_name = 'OrbitMasterLegacy'
