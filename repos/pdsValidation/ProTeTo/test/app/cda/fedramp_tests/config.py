Fedramp_supported_machines_config = \
    {
        'config_name': "Proteto - Fedramp - Test",
        'software':
            {
                "ActiveDirectory": {"version": "0.2.0.*"},
                "FedRamp": {"version": "*.*"},
                "DXL_Broker": {"version": "6.0.0.240.1"},
                "MA": {"version": "5.6.6.232.2"},
                "JTI_Server": {"version": "3.0.1.119.1"},
                "EPSetup_Full": {"version": "10.6.1.1605.9"},
                "DLP_Host": {"version": "11.5.0.41"}
            },

        'machines':
            {
                'Active Directory': {'count': 1}, 'CONTROLLER': {'count': 1},
                "EPO Server": {"count": 1}, "SQL Server": {"count": 1},
                "DXL Broker": {"count": 1}, "TIE Server": {"count": 1},
                "Win 10RS2 x64": {"count": 1}, "Win 10RS2 x86": {"count": 1}, "Win 10RS3 x64": {"count": 1},
                "Win 10RS3 x86": {"count": 1}, "Win 10RS4 x64": {"count": 1}, "Win 10RS4 x86": {"count": 1},
                "Win 2016": {"count": 1}, "Win 10RS5 x86": {"count": 1}, "Win 10RS5 x64": {"count": 1},
                "Win 2019": {"count": 1}, "Win 10-19H1 x86": {"count": 1}, "Win 10-19H1 x64": {"count": 1},
                "Win 10-19H2 x64": {"count": 1}, "Win 10-19H2 x86": {"count": 1}, "Win 10-20H1 x64": {"count": 1},
                "Win 10-20H1 x86": {"count": 1}
                 }
    }
expected_res_machine_list = ["W10RS2X64", "W10RS2X86","2K16", "W200464",
                             "W200486", "W10RS3X86", "W190386", "W190364", "W10RS3X64", "W10RS5X64",
                             "W10RS4X64", "2K19", "W10RS4X86", "W10RS5X86", "W190964", "W190986"]

request_input = None
cda_environment = 'staging'  # can be None, in that case cda_eportal_url and cda_api_url will be considered.
cda_eportal_url = 'http://cdaappstage001.beaeng.mfeeng.org/Provisioning/CDAConfig'
cda_api_url = 'http://cdaappstage001.beaeng.mfeeng.org/Services/'
config_details = [Fedramp_supported_machines_config]
ad_linux_username = 'appsadm'
ad_linux_password = 'welcome'
ad_mac_username = 'interop'
ad_mac_password = 'Welcome2mcafee'
ad_windows_username = '{}intauto@{}int.{}.local'
ad_windows_password = '{}intauto'
ping_epo_fqdn = "ping {}EPO.{}int.{}.local"
ctrl_machine_name = "{}CTRL"
ping_epo_machine_name = "ping {}EPO"
