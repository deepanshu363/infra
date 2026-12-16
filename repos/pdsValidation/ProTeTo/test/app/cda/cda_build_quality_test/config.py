__copyright__ = 'Copyright 2020, McAfee'
__author__ = 'shravan_bommu@mcafee.com'

cda_on_cda_url = 'http://{0}cdajmsv2.cda.bea.lab/{1}'
controller_only_config_id = '20765'
ep_ma_config_id = '23437'
template_to_duplicate = 1654
config_to_duplicate = 15815
create_config_sleep = 30  # The sleep time between each create config thread.

main_config_details = {'config_name': 'ProTeTo-Main',
                       'software': {'MA': {'version': '5.6.5.236.2'},
                                    'DXL_Broker': {'version': '6.0.0.203.1'},
                                    'DLP_Host': {'version': '11.4.200.14'},
                                    'EPSetup_Full': {'version': '10.6.1.1560.2'},
                                    'MNE': {'version': '5.2.0.5.0'},
                                    'EPO': {'version': '5.10.0.2428.18'}
                                    },
                       'machines': {'CONTROLLER': {'count': 1}, 'EPO Server': {'count': 1}, 'SQL Server': {'count': 1},
                                    'Win 10RS4 x86': {'count': 1}, 'DXL Broker': {'count': 1},
                                    'CentOS 7.3': {'count': 1}, 'OSX 10.15 Catalina': {'count': 1},
                                    'Win 10 x64': {'count': 1}, 'Oracle Linux 7': {'count': 1}},
                       'additional_settings': {'key1': {'value': 'value1', 'encrypt': True},
                                               'key2': {'value': 'value2'},
                                               'key3': {'value': 'value3', 'encrypt': False}
                                               }
                       }

main_config_edit = {
    'config_name': 'ProTeTo-Main',
    'machines_to_add': {
        "Win 10-19H2 x86": {"count": 1}, "Win 10-20H1 x64": {"count": 1}
    },
    'machines_to_remove': {
        'Win 10 x64': {'count': 1}, 'OSX 10.15 Catalina': {'count': 1},
        'CentOS 7.3': {'count': 1}, 'DXL Broker': {'count': 1}
    },
    'software': {
        "DXL_Broker": {"version": "6.1.0.175.2", "Action": "Delete"},
        "ePOCUTool": {"version": "2.0.0.949", "Action": "Add"}
    },
    'additional_settings': {
        "key1": {"Action": "Delete"},
        "key2": {"Action": "Delete"},
    },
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

pod_store_tests_config = {'input_data': {'config_name': 'ProTeTo-POD_STORE-ENS-DXL',
                                      "pod_re_use": True, "stored_pods_count": 1,
                                      'machines': {'CONTROLLER': {'count': 1}, "Win 10RS5 x64": {"count": 1},
                                                   'EPO Server': {'count': 1}, 'SQL Server': {'count': 1},
                                                   "Win 10RS5 x86": {"count": 1}, 'DXL Broker': {'count': 1}
                                                   },
                                      'software': {'MA': {'version': '5.7.0.194.1'},
                                                   'EPSetup_Full': {'version': '10.7.0.926.6'},
                                                   'DXL': {'version': '6.0.3.230.1'}
                                                   }
                                      },
                       'will_store': True,
                       'loop': 1,
                       'timeout': 10800
                       }

