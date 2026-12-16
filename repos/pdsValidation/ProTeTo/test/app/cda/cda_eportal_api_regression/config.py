"""
This config file is used in cda_api_regression test.
"""
base_config_for_test = \
    {
        'config_name': "Proteto-CDA-Reg-Base-Config",
        'test_suites': ['Interop internal: CDA sanity test']
    }
get_config_tests = ["Valid config", "Invalid config"]
free_lease_tests = ["Valid Guid", "Invalid Guid"]
config_id_from_pod_number_tests = ["Valid Pod", "Invalid Pod"]
create_pod_input = {
    "Config_Id": "",
    "Execute_Inputs": {"Type": "LEASE"},
    "Modify_Inputs": {
        "Product_Changes": [
            {"Product_Name": "Notepad++", "Product_Version": "7.8.8.*", "Action": "Add"},
            {"Product_Name": "7zip", "Product_Version": "19.0.0.*", "Action": "Add"},
            {"Product_Name": "Firefox", "Product_Version": "67.0.3.*", "Action": "Add"},
            {"Product_Name": "Chrome", "Product_Version": "87.0.4280.*", "Action": "Remove"}],
        "Machine_Changes": [
            {"Name": "W10X64", "Action": "Add"}
        ]
    }
}
modify_config_tests = [
    {"Test Case": "Valid Product Version Update", "expected_code": 200, "payload":
        {"Config_Id": "", "Product_Changes": [{"Product_Name": "EPO",
                                               "Product_To_Version": "5.10.0.*",
                                               "Action": "Update"}]}},
    {"Test Case": "Invalid Application assignement", "expected_code": 404, "payload":
        {"Config_Id": "", "Product_Changes": [{"Artifact_Assignments":
                                                   {"Application: INVALID": ["EPO"]},
                                               "Product_Name": "EPO",
                                               "Product_To_Version": "5.10.0.2428.10",
                                               "Action": "update"}]}},
    {"Test Case": "Valid Add Machine", "expected_code": 200, "payload":
        {'Config_Id': '', 'Machine_Changes': [{"Name": "W10X86",
                                               "Action": "add",
                                               "quantity": "3"}]}},
    {"Test Case": "Valid Remove Machine", "expected_code": 200, "payload":
        {'Config_Id': '', 'Machine_Changes': [{"Name": "W10X86",
                                               "Action": "remove",
                                               "quantity": "3"}]}},
    {"Test Case": "Valid Add Machine", "expected_code": 200, "payload":
        {'Config_Id': '', 'Machine_Changes': [{"Name": "W10X86",
                                               "Action": "add",
                                               "quantity": "3"}]}},
    {"Test Case": "Invalid Remove Machine", "expected_code": 400, "payload":
        {'Config_Id': '', 'Machine_Changes': [{"Name": "W10X86",
                                               "Action": "invalid_action",
                                               "quantity": "3"}]}},
    {"Test Case": "Invalid Product Version Update", "expected_code": 400, "payload":
        {"Config_Id": "", "Product_Changes": [{"Product_Name": "INVALID_PRODUCT",
                                               "Product_From_Version": "5.10.0.*",
                                               "Product_To_Version": "5.10.0.2428.18",
                                               "Action": "Update"}]}},
    {"Test Case": "Invalid Without Promostate Operator", "expected_code": 400, "payload":
        {"Config_Id": "", "Product_Changes": [{"Product_Name": "EPO",
                                               "Product_To_Version": "5.10.0.*",
                                               "Product_To_PromoState": "RTW",
                                               "Action": "Update"}]}},
    {"Test Case": "Valid With Promostate Operator", "expected_code": 200, "payload":
        {"Config_Id": "", "Product_Changes": [{"Product_Name": "EPO",
                                               "Product_To_Version": "5.10.0.*",
                                               "Product_To_PromoState": "RTW",
                                               "Product_To_PromoState_Operator": "attr.PromotionState.ge.",
                                               "Action": "Update"}]}},
    {"Test Case": "Valid Without Promostate", "expected_code": 200, "payload":
        {"Config_Id": "", "Product_Changes": [{"Product_Name": "EPO",
                                               "Product_To_Version": "5.10.0.*",
                                               "Product_To_PromoState_Operator": "attr.PromotionState.ge.",
                                               "Action": "Update"}]}},
    {"Test Case": "Valid Product Version Update", "expected_code": 200, "payload":
        {"Config_Id": "", "Product_Changes": [{"Product_Name": "EPO",
                                               "Product_From_Version": "5.10.0.*",
                                               "Product_To_Version": "5.10.0.2428.18",
                                               "Action": "Update"}]}},
    {"Test Case": "Invalid Version update", "expected_code": 400, "payload":
        {"Config_Id": "", "Product_Changes": [{"Product_Name": "EPO",
                                               "Product_To_Version": "0.1.2",
                                               "Action": "Update"}]}}

]
create_pod_tests = [
    {"Test Case": "Invalid Application assignement", "expected_code": 404, "payload":
        {"Config_Id": "", "Modify_Inputs": {"Product_Changes": [{"Artifact_Assignments":
                                                                     {"Application: INVALID": ["EPO"]},
                                                                 "Product_Name": "EPO",
                                                                 "Product_To_Version": "5.10.0.2428.10",
                                                                 "Action": "update"}]},
     "Execute_Inputs": {"Type": "AUTOMATION", "Test_Name": "EMPTY_TEST.py"}}
     },
    {"Test Case": "Valid Remove Machine", "expected_code": 202, "payload":
        {'Config_Id': '', "Modify_Inputs": {'Machine_Changes': [{"Name": "W10X86",
                                                                 "Action": "remove",
                                                                 "quantity": "3"}]},
         "Execute_Inputs": {"Type": "AUTOMATION", "Test_Name": "EMPTY_TEST.py"}}
     },
    {"Test Case": "Valid Add Machine", "expected_code": 202, "payload":
        {'Config_Id': '', "Modify_Inputs": {'Machine_Changes': [{"Name": "W10X86",
                                                                 "Action": "add",
                                                                 "quantity": "3"}]},
     "Execute_Inputs": {"Type": "AUTOMATION", "Test_Name": "EMPTY_TEST.py"}}
     },
    {"Test Case": "Invalid Remove Machine", "expected_code": 400, "payload":
        {'Config_Id': '', "Modify_Inputs": {'Machine_Changes': [{"Name": "W10X86",
                                                                 "Action": "invalid_action",
                                                                 "quantity": "3"}]},
     "Execute_Inputs": {"Type": "AUTOMATION", "Test_Name": "EMPTY_TEST.py"}}
     },
    {"Test Case": "Invalid Product Version Update", "expected_code": 400, "payload":
        {"Config_Id": "", "Modify_Inputs": {"Product_Changes": [{"Product_Name": "INVALID_PRODUCT",
                                                                 "Product_From_Version": "5.10.0.*",
                                                                 "Product_To_Version": "5.10.0.2428.18",
                                                                 "Action": "Update"}]},
     "Execute_Inputs": {"Type": "AUTOMATION", "Test_Name": "EMPTY_TEST.py"}}
     },
    {"Test Case": "Invalid Without Promostate Operator", "expected_code": 400, "payload":
        {"Config_Id": "", "Modify_Inputs": {"Product_Changes": [{"Product_Name": "EPO",
                                                                 "Product_To_Version": "5.10.0.*",
                                                                 "Product_To_PromoState": "RTW",
                                                                 "Action": "Update"}]},
     "Execute_Inputs": {"Type": "AUTOMATION", "Test_Name": "EMPTY_TEST.py"}}
     },
    {"Test Case": "Valid With Promostate Operator", "expected_code": 202, "payload":
        {"Config_Id": "", "Modify_Inputs": {"Product_Changes": [{"Product_Name": "EPO",
                                                                 "Product_To_Version": "5.9.0.*",
                                                                 "Product_To_PromoState": "RTW",
                                                                 "Product_To_PromoState_Operator": "attr.PromotionState.ge.",
                                                                 "Action": "Update"}]},
     "Execute_Inputs": {"Type": "AUTOMATION", "Test_Name": "EMPTY_TEST.py"}}
     },
    {"Test Case": "Invalid Version update", "expected_code": 400, "payload":
        {"Config_Id": "", "Modify_Inputs": {"Product_Changes": [{"Product_Name": "EPO",
                                                                 "Product_To_Version": "0.1.2",
                                                                 "Action": "Update"}]}},
     "Execute_Inputs": {"Type": "AUTOMATION", "Test_Name": "EMPTY_TEST.py"}
     }

]
validate_config_payload_with_error = {"Config_Id": "",
  "Execute_Inputs":{
      "Type":"LEASE"

   },
 	"Modify_Inputs":{
	"Product_Changes":[

	{
	            "Product_Name":"MA",
	            "Product_Version":"5.7.8.692.1",
	            "Action":"Add"
}

	]
	}

}
validate_config_payload = {"Config_Id": "",
  "Execute_Inputs":{
      "Type":"LEASE"

   }
}

validate_config_error_message = "Internal error :Exception occurred in ProcessResolvePBJQuery: There are no MA Builds of Version 5.7.8.692.1 that have the following artifacts: AIDe_EPOAGENTMETA, AIDp_EPOAGENT3000, AIDp_EPOAGENT3000META, AIDp_EPOAGENT5000META, AIDp_EPOAGENT3700LYNX, AIDp_EPOAGENT3700MACX, AIDp_EPOAGENT4600MLOS. Please modify this product's settings within your configuration so that it selects a valid build."
