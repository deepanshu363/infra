create_config = {
        'config_name': "UI Test Create Config- ProTeTo",
        "pod_type": "GENERIC_ONPREM",
        "pod_re_use": True,
        "stored_pods_count": 3,
        "prevent_archival": True,
        'test_suites': ['EMPTY_TEST_AND_LEASE', 'CDA_POD_RE_USE'],
        'machine_template': 'ePO Only - Minimal Windows Clients',
        'machines':
        {
                'CONTROLLER': {'count': 1},
                "EPO Server": {"count": 1}, "SQL Server": {"count": 1},
                "Win 10RS x64": {"count": 1}, "Win 10RS x86": {"count": 1}, "Win 10RS2 x64": {"count": 1}
        },
        'software':
        {
            "MA": {"version": "6.0.0.*"},
            "7zip": {"version": "19.0.0.0"}

        },
        'additional_settings': {
                "param1": {"value": "1"},
                "param2": {"value": "2"}
            },
        'additional_authors': {"Shravan Bommu (Shravan_Bommu@McAfee.com)", "Balu Thomas (Balu_Thomas@McAfee.com"},
        'email_notification': False
    }

edit_config = {
    'config_id': "25508",
    'config_name': "UI Test Edit Config- ProTeTo",
    "pod_re_use": False,
    "stored_pods_count": 1,
    "prevent_archival": False,
    "delete_test_suites": ['EMPTY_TEST_AND_LEASE', 'CDA_POD_RE_USE'],
    "test_suites": ["Interop internal: CDA API functional tests"],
    'machines_to_add': {"Win 10-19H2 x86": {"count": 1}, "Win 10-20H1 x64": {"count": 1}},
    'machines_to_remove': {"Win 10RS x64": {"count": 1}, "Win 10RS x86": {"count": 1}, "Win 10RS2 x64": {"count": 1}},
    'software':
        {
            "ActiveDirectory": {"version": "0.2.0.*", "Action": "Add"},
            "FedRamp": {"version": "*.*", "Action": "Add"},
            "MA": {"version": "6.0.0.*", "Action": "Delete"},
            "7zip": {"version": "18.6.0.0", "Action": "Update"},

        },
        'additional_settings': {
        "param1": {"Action": "Delete"},
        "param2": {"Action": "Delete"},
        "param3": {"value": "3"}
        },
        'delete_additional_authors': {"Shravan Bommu (Shravan_Bommu@McAfee.com)",
                                      "Balu Thomas (Balu_Thomas@McAfee.com"},
        'email_notification': True
}
