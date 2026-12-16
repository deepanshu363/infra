# Variables for load_test_main.py script
trigger_all_windows = False
trigger_win_lin = False
trigger_all_linux = False
trigger_all_osx = False
trigger_non_windows = True

# Variables for all_windows test
use_config_values = True
win_builds = 5
radar_portal_all_win_vars = {
    "product_for_mm_server": "ProTeTo-Test",
    "template_name_for_mm_server": "OrbitMasterLegacy",
    "template_version_for_mm_server": "1.0.1.612",
    "vm_size_for_mm_server": "Small",

}

radar_portal_all_win_xpaths = {
    "product_xpath_for_manage_server_form": "//*[@id='Servers-product']/option[text()='{}']",
    "template_name_xpath_for_manage_server_form": "//*[@id='TemplateName-id']/option[text()='{}']",
    "template_version_xpath_for_manage_server_form": "//*[@id='TemplateVersion-id']/optgroup[1]/option[text()='{}']",
    "vm_size_xpath_for_manage_server_form": "//*[@id='VMSize-id']/label[text()='{}']",
}

jenkins_portal_all_win_vars = {
    "jenkins_product_name": "proteto-test",
    "jenkins_component_name": "NPS_Tests",
    "jenkins_job_name": "load_main_job"
}

# Variables for windows and linux test
trigger_linux_builds = True
win_lin_builds = 2
radar_portal_win_lin_vars = {
    "product_for_mm_server": "proteto-test",
    "template_name_for_mm_server": "OrbitMasterLegacy",
    "template_version_for_mm_server": "1.0.1.684",
    "vm_size_for_mm_server": "Large",
}

radar_portal_win_lin_xpaths = {
    "product_xpath_for_manage_server_form": "//*[@id='Servers-product']/option[text()='{}']",
    "template_name_xpath_for_manage_server_form": "//*[@id='TemplateName-id']/option[text()='{}']",
    "template_version_xpath_for_manage_server_form": "//*[@id='TemplateVersion-id']/optgroup[1]/option[text()='{}']",
    "vm_size_xpath_for_manage_server_form": "//*[@id='VMSize-id']/label[text()='{}']",
}

jenkins_portal_win_lin_vars = {
    "jenkins_product_name": "proteto-test",
    "jenkins_component_name": "NPS_Tests",
    "jenkins_job_name": "load_main_job"
}

# Variables for linux test
trigger_linux_builds = True
linux_builds = 5
radar_portal_all_linux_vars = {
    "product_for_mm_server": "ProTeTo-Test",
    "template_name_for_mm_server": "OrbitMasterLegacy",
    "template_version_for_mm_server": "1.2.0.777",
    "vm_size_for_mm_server": "Large",

}

radar_portal_all_linux_xpaths = {
    "product_xpath_for_manage_server_form": "//*[@id='Servers-product']/option[text()='{}']",
    "template_name_xpath_for_manage_server_form": "//*[@id='TemplateName-id']/option[text()='{}']",
    "template_version_xpath_for_manage_server_form": "//*[@id='TemplateVersion-id']/optgroup[1]/option[text()='{}']",
    "vm_size_xpath_for_manage_server_form": "//*[@id='VMSize-id']/label[text()='{}']",
}

jenkins_portal_all_linux_vars = {
    "jenkins_product_name": "proteto-test",
    "jenkins_component_name": "NPS_Tests",
    "jenkins_job_name": "load_main_job"
}

# Variables for all_osx test
trigger_osx_builds = True
osx_builds = 2
radar_portal_all_osx_vars = {
    "product_for_mm_server": "ProTeTo-Test",
    "template_name_for_mm_server": "OrbitMasterLegacy",
    "template_version_for_mm_server": "1.2.0.777",
    "vm_size_for_mm_server": "Large",

}

radar_portal_all_osx_xpaths = {
    "product_xpath_for_manage_server_form": "//*[@id='Servers-product']/option[text()='{}']",
    "template_name_xpath_for_manage_server_form": "//*[@id='TemplateName-id']/option[text()='{}']",
    "template_version_xpath_for_manage_server_form": "//*[@id='TemplateVersion-id']/optgroup[1]/option[text()='{}']",
    "vm_size_xpath_for_manage_server_form": "//*[@id='VMSize-id']/label[text()='{}']",
}

jenkins_portal_all_osx_vars = {
    "jenkins_product_name": "proteto-test",
    "jenkins_component_name": "NPS_Tests",
    "jenkins_job_name": "load_main_job"
}

# Variables for non_windows test
trigger_non_windows_builds = True
non_windows_builds = 2
radar_portal_non_windows_vars = {
    "product_for_mm_server": "proteto-test",
    "template_name_for_mm_server": "OrbitMasterLegacy",
    "template_version_for_mm_server": "1.2.0.779",
    "vm_size_for_mm_server": "Large",

}

radar_portal_non_windows_xpaths = {
    "product_xpath_for_manage_server_form":  "//*[@id='Servers-product']/option[text()='{}']",
    "template_name_xpath_for_manage_server_form":  "//*[@id='TemplateName-id']/option[text()='{}']",
    "template_version_xpath_for_manage_server_form":  "//*[@id='TemplateVersion-id']/optgroup[1]/option[text()='{}']",
    "vm_size_xpath_for_manage_server_form":  "//*[@id='VMSize-id']/label[text()='{}']",
}

jenkins_portal_non_windows_vars = {
    "jenkins_product_name": "proteto-test",
    "jenkins_component_name": "NPS_Tests",
    "jenkins_job_name": "load_main_job"
}
