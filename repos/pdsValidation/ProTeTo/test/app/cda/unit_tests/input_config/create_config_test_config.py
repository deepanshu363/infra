__copyright__ = "Copyright 2020, McAfee"
__author__ = "balu_thomas@mcafee.com"

input_data = {'config_name': "Test-Sel-Bal", 'test_suites': 'All', 'pod_type': 'GENERIC_ONPREM',
              'machine_template': 'ePO Only - Minimal Windows Clients',
              'software': {"Default_With_Specific_version": {"Python": "2.7.13.*", "EPO": "5.10.0.*",
                                                             "Corretto": "1.8.0.*", "Chrome": "54.0.2840.24",
                                                             "TortoiseSVN": "1.9.4.*", "WinSCP": "5.15.4.*",
                                                             "VMRC": "10.0.6.*", "NativeRestAgent": "2.3.0.*",
                                                             "AASDKbld": "2.3.0.*", "InteropTool": "2.3.0.*",
                                                             "TEF": "5.3.0.*", "MISDevTools": "1.2.0.*",
                                                             "Git": "2.18.0.1", "CDAWrappers": "1.0.0.*"}},
              'machines': {"CONTROLLER": {"count": 1}, "CentOS 7.3": {"count": 1}}
              }
environment = 'staging'
