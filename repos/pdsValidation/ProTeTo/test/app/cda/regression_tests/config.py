cda_environment = 'staging'  # can be None, in that case cda_eportal_url and cda_api_url will be considered.
cda_eportal_url = 'http://cdaappstage001.beaeng.mfeeng.org/Provisioning/CDAConfig'
cda_api_url = 'http://cdaappstage001.beaeng.mfeeng.org/Services/'
epocutool_ver = "2.0.0.949"
update_ad = {"Config_Id": "",
             "Modify_Inputs":
                 {"Product_Changes": [{"Product_Name": "ActiveDirectory",
                                       "Product_To_Version": "0.2.0.*",
                                       "Action": "Update"}]},
             "Execute_Inputs": {"Type": "AUTOMATION", "Test_Name": "Interop internal: CDA sanity test"}
             }
remove_suvp_update_ad = {"Config_Id": "",
                         "Modify_Inputs":
                             {"Product_Changes": [{"Product_Name": "ActiveDirectory",
                                                   "Product_To_Version": "0.2.0.*",
                                                   "Action": "Update"},
                                                  {"Product_Name": "SUVP", "Product_Version": "*.*",
                                                   "Action": "Remove"}]},
                         "Execute_Inputs": {"Type": "AUTOMATION", "Test_Name": "Interop internal: CDA sanity test"}
                         }
remove_ad = {"Config_Id": "",
             "Modify_Inputs":
                 {"Machine_Changes": [{"Name": "ActiveDirectory", "Action": "remove"}],
                  "Product_Changes": [{"Product_Name": "ActiveDirectory",
                                       "Product_Version": "0.1.0.*",
                                       "Action": "Remove"}]
                  },
             "Execute_Inputs": {"Type": "AUTOMATION", "Test_Name": "Interop internal: CDA sanity test"}
             }
remove_ad_suvp = {"Config_Id": "",
                  "Modify_Inputs":
                      {"Machine_Changes": [{"Name": "ActiveDirectory", "Action": "Remove"}],
                       "Product_Changes": [{"Product_Name": "ActiveDirectory",
                                            "Product_Version": "0.1.0.*",
                                            "Action": "Remove"},
                                           {"Product_Name": "SUVP", "Product_Version": "*.*", "Action": "Remove"}]
                       },
                  "Execute_Inputs": {"Type": "AUTOMATION", "Test_Name": "Interop internal: CDA sanity test"}
                  }

remove_suvp = {"Config_Id": "",
               "Modify_Inputs":
                   {"Product_Changes": [{"Product_Name": "SUVP",
                                         "Product_Version": "*.*",
                                         "Action": "Remove"}]
                    },
               "Execute_Inputs": {"Type": "AUTOMATION", "Test_Name": "Interop internal: CDA sanity test"}
               }
remove_epocutool = {"Config_Id": "",
                    "Modify_Inputs": {"Product_Changes":
                                          [{"Product_Name": "ePOCUTool", "Product_Version": epocutool_ver,
                                            "Action": "Remove"}]
                                      },
                    "Execute_Inputs": {"Type": "AUTOMATION", "Test_Name": "Interop internal: CDA sanity test"}
                    }
remove_epocutool_update_ad = {"Config_Id": "",
                              "Modify_Inputs": {"Product_Changes":
                                                    [{"Product_Name": "ActiveDirectory",
                                                      "Product_To_Version": "0.2.0.*",
                                                      "Action": "Update"},
                                                     {"Product_Name": "ePOCUTool", "Product_Version": epocutool_ver,
                                                      "Action": "Remove"}]
                                                },
                              "Execute_Inputs": {"Type": "AUTOMATION", "Test_Name": "Interop internal: CDA sanity test"}
                              }
remove_epocutool_suvp_update_ad = {"Config_Id": "",
                                   "Modify_Inputs": {"Product_Changes":
                                                         [{"Product_Name": "ActiveDirectory",
                                                           "Product_To_Version": "0.2.0.*",
                                                           "Action": "Update"},
                                                          {"Product_Name": "ePOCUTool",
                                                           "Product_Version": epocutool_ver,
                                                           "Action": "Remove"},
                                                          {"Product_Name": "SUVP", "Product_Version": "*.*",
                                                           "Action": "Remove"}
                                                          ]
                                                     },
                                   "Execute_Inputs": {"Type": "AUTOMATION",
                                                      "Test_Name": "Interop internal: CDA sanity test"}
                                   }
remove_epocutool_suvp = {"Config_Id": "",
                         "Modify_Inputs": {"Product_Changes":
                             [
                                 {"Product_Name": "ePOCUTool",
                                  "Product_Version": epocutool_ver,
                                  "Action": "Remove"},
                                 {"Product_Name": "SUVP", "Product_Version": "*.*", "Action": "Remove"}
                             ]
                         },
                         "Execute_Inputs": {"Type": "AUTOMATION", "Test_Name": "Interop internal: CDA sanity test"}
                         }
tests_to_perform = {
    "Update AD": update_ad,
    "Remove AD": remove_ad,
    "Remove SUVP and Update AD": remove_suvp_update_ad,
    "Remove AD and SUVP": remove_ad_suvp,
    "Remove SUVP": remove_suvp,
    "Remove ePOCUTool": remove_epocutool,
    "Remove ePOCUTool and Update AD": remove_epocutool_update_ad,
    "Remove ePOCUTool SUVP and Update AD": remove_epocutool_suvp_update_ad,
    "Remove ePOCUTool and SUVP": remove_epocutool_suvp}

interval_api_call = 1
create_config_input = {
    'config_name': "Proteto Image Promotion Test",
    'test_suites': ['Interop internal: CDA sanity test'],
    'software':
        {
            "ActiveDirectory": {"version": "0.1.0.*"},
            "ePOCUTool": {"version": epocutool_ver},
            "DXL_Broker": {"version": "5.0.2.140.1"},
            "MA": {"version": "5.7.1.116.1"},
            "JTI_Server": {"version": "3.0.0.480.1"},
            "CLOUDBRIDGE2": {"version": "2.0.0.290"},
            "EPSetup_Full": {"version": "10.7.0.904.3"},
            "mcp-win-extension": {"version": "3.1.0.215.1"},
            "mcp-win-client": {"version": "3.1.0.215.1"},
            "HIPeX": {"version": "8.0.0.1334.1"},
            "HIP_ClientWin": {"version": "8.0.0.5257.4"},
            "DLP_Host": {"version": "11.5.0.15"},
            "MDE_Extension": {"version": "7.2.9.17.*"},
            "MDE_Client": {"version": "7.2.9.17.*"},
            "MAC_CCeXbld": {"version": "8.2.6.103"},
            "MAC_CC": {"version": "8.2.6.141.3"},
            "ProtectionWorkspace_Service": {"version": "1.0.0.1643"},
            "ProtectionWorkspace_UI": {"version": "1.0.0.1982"},
            "MVEDRAGENT": {"version": "3.1.0.485.2"},
            "PHOENIX-SERVER": {"version": "6.4.0.42"},
            "MVISION-EDR": {"version": "3.1.0.19"},
            "SUVP": {"version": "*.*"}
        },

    'machines':
        {
            'Active Directory': {'count': 1}, 'CONTROLLER': {'count': 1},
            "EPO Server": {"count": 1}, "SQL Server": {"count": 1},
            "DXL Broker": {"count": 1}, "TIE Server": {"count": 1},
            "Win 10RS5 x86": {"count": 1}, "Win 10-19H2 x64": {"count": 1}
        }
}
