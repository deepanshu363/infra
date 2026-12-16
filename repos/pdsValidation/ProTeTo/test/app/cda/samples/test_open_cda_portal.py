__copyright__ = "Copyright 2020, McAfee"
__author__ = "balu_thomas@mcafee.com, Shravan_bommu@mcafee.com"

from lib.cda.portal.portal import CdaPortal

"""
A sample script to create a CDA Config
"""


cda_obj = CdaPortal(environment='Staging', headless=False, check_browser=False)
print(cda_obj.is_logged_in())
print(cda_obj.create_config({'config_name': "Test-Sel-Bal", "pod_re_use": True, "stored_pods_count": 1,
                             'software': {"MA": {"version": "6.0.0.*", 'promo_state': 'PACKAGE_PASSED',
                                                 'promo_state_condition': '=', 'artifact':
                                                     {'Package: EPOAGENT3000': {
                                                         'assignments': ["All Compatible Windows Client Machines"]
                                                        }
                                                      }
                                                 },
                                          "DXL_Broker": {"version": "6.1.0.*"},
                                          "Python": {"version": "3.7.0.*"},
                                          'EPO': {'delete': True}
                                          },
                             'machines': {"CONTROLLER": {"count": 1}},
                             'additional_settings': {'key1': {'value': 'value1', 'encrypt': True},
                                                     'key2': {'value': 'value2'},
                                                     'key3': {'value': 'value3', 'encrypt': False}
                                                     },
                             'additional_authors': ['balu_thomas@mcafee.com', 'shravan_bommu@mcafee.com']
                             }))

# cda_obj.create_config({'config_name': "Test-Sel", "pod_re_use": True, "stored_pods_count": 1,
#                        'test_suites': 'All', 'pod_type': 'GENERIC_ONPREM',
#                        'machine_template': 'ePO Only - Minimal Windows Clients',
#                        'machines': {"CONTROLLER": {"Count": 1}},
#                        'software_comp': {"Default": {}
#                                          }
#                        })

# print(cda_obj.duplicate_config_by_name('Controller Only - Balu', 'Controller Only - Balu_Dup'))
# print(cda_obj.duplicate_config_by_id(20765, 'Controller Only - Balu_Dup'))
cda_obj.close()
