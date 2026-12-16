__copyright__ = 'Copyright 2020, McAfee'
__author__ = 'balu_thomas@mcafee.com'


controller_only_config_id = '25333'
ep_ma_config_id = '59720'
dashboard_template_for_duplicate_test = "ProTeTo Test Template Duplicate -"
dashboard_config_for_duplicate_test = "ProTeTo Test Config Duplicate -"
template_to_duplicate = 1654
config_to_duplicate = 15815
create_config_sleep = 30  # The sleep time between each create config thread.
jmsadmin = "cda\jmsadmin"
base64_string_token = 'MDk4Y2JiMGUtOWE5MC00MGNjLTlkODgtNzM2NGE2NTNjNDYw'

delete_config_classic_view_details = {'config_name': 'ProTeTo-Delete-ClassicView'}
main_config_details = {'config_name': 'ProTeTo-Sanity-Check-Main',
                       'machine_template': 'ePO Only - Minimal Windows Clients',
                       'software': {'MA': {'version': '5.6.5.236.2'},
                                    'DXL_Broker': {'version': '6.0.0.203.1'},
                                    'DLP_Host': {'version': '11.4.200.14'},
                                    'EPSetup_Full': {'version': '10.6.1.1560.2'},
                                    'MNE': {'version': '5.2.0.5.0'},
                                    'EPO': {'version': '5.10.0.2428.18'}
                                    },
                       'machines': {'CONTROLLER': {'count': 1}, 'EPO Server': {'count': 1}, 'SQL Server (2k19)': {'count': 1},
                                    'Win 10-20H1 x86': {'count': 1}, 'Win 10-20H1 x64': {'count': 1},
                                    'Windows 11 22H2': {'count': 1},
                                    },
                       'additional_settings': {'key1': {'value': 'value1', 'encrypt': True},
                                               'key2': {'value': 'value2'},
                                               'key3': {'value': 'value3', 'encrypt': False}
                                               },
                       'additional_authors': ["Shravan Bommu"]
                       }
mvision_config_details = {'config_name': 'ProTeTo-Sanity-Check-MVision',
                            "pod_type": "MVISION_EPO_AWS",
                       'software': {'MVISION_EPO': {'version': 'Production'},
                                    'MA': {'version': 'Production'},
                                    'DXL_MVision': {'version': 'Production'},
                                    'EPSetup_Full': {'version': 'Production'},
                                    },
                       'machines': {'CONTROLLER - 2K16': {'count': 1}, 'MVISION EPO Server': {'count': 1},
                                    'Win 10-20H1 x86': {'count': 1}, 'Win 10-20H1 x64': {'count': 1},
                                    },
                       'additional_settings': {'key1': {'value': 'value1', 'encrypt': True},
                                               'key2': {'value': 'value2'},
                                               'key3': {'value': 'value3', 'encrypt': False}
                                               },
                       }

main_config_edit = {
    'config_name': 'ProTeTo-Sanity-Check-Main',
    'machines_to_add': {
        "Win 10-19H2 x86": {"count": 1}
    },
    'machines_to_remove': {
        'Win 10-20H1 x86': {'count': 1}, 'Win 10-20H1 x64': {'count': 1},
        'Windows 11 22H2': {'count': 1},
    },
    'software': {
        "CDAWrappers": {"version": "3.0.0.*", "Action": "Update"},
        'MA': {'version': '5.7.7.435.1', "Action": "Update"},
        "DXL_Broker": {"version": "6.0.0.203.1", "Action": "Delete"},
        "ePOCUTool": {"version": "2.0.0.949", "Action": "Add"}
    },
    'additional_settings': {
        "key1": {"Action": "Delete"},
        "key2": {"Action": "Delete"},
    },
    'delete_additional_authors': ["Shravan Bommu (shravan.bommu@trellix.com)"],
    'email_notification': False
}

main_config_modify_first = {"sendUpdatedEmail": "false", "failOnValidationerror": "true",
                            "Product_Changes": [
                                {"Product_Name": "EPO",
                                 "Product_From_Version": "5.10.0.2428.18",
                                 "Product_To_Version": "5.10.0.2428.1",
                                 "Action": "Update"
                                 },
                                {"Product_Name": "ePOCUTool",
                                 "Action": "Add",
                                 'Product_Version': '2.0.0.*'
                                 },
                                {"Product_Name": "MA",
                                 "Product_From_Version": "5.6.5.236.2",
                                 "Product_To_Version": "5.6.6.127.1",
                                 "Action": "Update",
                                 }
                            ]
                            }

main_config_modify_second = {"sendUpdatedEmail": "false", "failOnValidationerror": "true",
                             "Product_Changes": [
                                 {"Product_Name": "EPO",
                                  "Product_From_Version": "5.10.0.2428.1",
                                  "Product_To_Version": "5.10.0.2428.18",
                                  "Action": "Update"
                                  },
                                 {"Product_Name": "ePOCUTool",
                                  "Action": "remove",
                                  'Product_Version': '2.0.0.*'
                                  },
                                 {"Product_Name": "MA",
                                  "Product_From_Version": "5.6.6.127.1",
                                  "Product_To_Version": "5.6.5.236.2",
                                  "Action": "Update",
                                  }
                             ]
                             }

config_modify_list = [main_config_modify_first, main_config_modify_second]
