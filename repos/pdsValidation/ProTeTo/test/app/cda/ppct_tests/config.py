create_config = {
        'config_name': "ProTeTo-PPCT Test-",
        "pod_type": "DYNAMIC_ENDPOINT",
        'test_suites': ['Interop internal: CDA sanity test'],
        'machine_template': 'Full Server Stack - Minimal Windows Clients',
        'machines':
        {
                'CONTROLLER': {'count': 1},
                "EPO Server": {"count": 1}, "SQL Server": {"count": 1},
                "DXL Broker": {"count": 1}, "TIE Server": {"count": 1},
                "Win 7 x64": {"count": 1}, "Win 7 x86": {"count": 1}, "Win 8.1 x64": {"count": 1},
                "Win 8.1 x86": {"count": 1}, "Win 10RS2 x64": {"count": 1},
                "Win 10RS2 x86": {"count": 1}, "Win 10RS3 x64": {"count": 1}, "Win 10RS3 x86": {"count": 1},
                "Win 10RS4 x64": {"count": 1}, "Win 10RS4 x86": {"count": 1}, "Win 2008R2": {"count": 1},
                "Win 2012R2": {"count": 1}, "Win 2016": {"count": 1}, "Win 10RS5 x86": {"count": 1},
                "Win 10RS5 x64": {"count": 1}, "Win 2019": {"count": 1},  "Win 10-19H1 x86": {"count": 1},
                "Win 10-19H1 x64": {"count": 1}, "Win 10-19H2 x64": {"count": 1},  "Win 10-19H2 x86": {"count": 1},
                "Win 10-20H1 x64": {"count": 1}, "Win 10-20H1 x86": {"count": 1},  "Win 10-20H2 x64": {"count": 1},
                "Win 10-20H2 x86": {"count": 1}

        },
        'software':
        {
            "MA": {"version": "5.7.1"}, "DXL_Broker": {"version": "6.0.0"}, "JTI_Server": {"version": "3.0.1"},
            "ePOCUTool": {"version": "2.0.0"}, "CLOUDBRIDGE2": {"version": "2.0.0"}, "EPSetup_Full": {"version": "10.5.5"},
            "mcp-win-extension": {"version": "4.0.0"}, "mcp-win-client": {"version": "4.0.0"}, "ENDP_ATP_EX": {"version": "10.5.5"},
            "HostATP": {"version": "10.5.5"}, "HIPeX": {"version": "8.0.0"}, "HIP_ClientWin": {"version": "8.0.0"},
            "DLP_Host": {"version": "11.6.0"}, "MDE_Extension": {"version": "7.2.10"}, "MDE_Client": {"version": "8.0.0"},
            "EEFF": {"version": "5.3.1"}, "MAC_CCeXbld": {"version": "8.3.2"}, "MAC_CC": {"version": "8.3.2"},
            "ProtectionWorkspace_Service": {"version": "1.0.0"}, "ProtectionWorkspace_UI": {"version": "1.0.0"},
            "MVEDRAGENT": {"version": "3.3.0"}, "PHOENIX-SERVER": {"version": "6.4.0"}, "MVISION-EDR": {"version": "3.3.0"},
            "SUVP": {"version": "*.*"}


        },
        'email_notification': False
    }

bls_name_mappings = {"DXL_Broker": "DXL_Full", "EPSetup_Full": "EPSetup", "mcp-win-extension": "mcp-win",
                     "mcp-win-client": "mcp-win",  "HIP_ClientWin": "HIP_Client"
                     }

cda_environment = 'staging'  # can be None, in that case cda_eportal_url and cda_api_url will be considered.
cda_eportal_url = 'http://cdaappstage001.beaeng.mfeeng.org/Provisioning/CDAConfig'
cda_api_url = 'http://cdaappstage001.beaeng.mfeeng.org/Services/'
config_type_to_lease = ["RTW"]  # Example Test Types "Latest version"
create_pod_payload = {
    "Config_Id": "",
    "Execute_Inputs": {"Type": "LEASE"}
    }
interval_api_call = 1

