from orbit_pypeline.lib.nps.helpers import get_payload


def test_get_payload(mocker, monkeypatch):
    monkeypatch.setenv('ORBIT_NODE_PUBLIC_SSH', 'DUMMY_PUBLIC_KEY')
    mock_config = mocker.patch(
        'orbit_pypeline.lib.common.config.get_value',
        return_value=123,
    )
    mock_radar = mocker.patch(
        'orbit_pypeline.lib.radar.costcenter.cost_center.get',
        return_value={
                    "CostCenter": "1111", 
                    "BusinessGroup":"TestGroup",
                    "BusinessUnit": "TestUnit"
        }
    )
    mocker.patch(
        'orbit_pypeline.lib.nps.helpers.get_hardware_option',
        side_effect=lambda _,x: 4 if x == 'cpu' else 8
    )
    result = get_payload({
        'os': 'Windows',
        'label': 'DUMMY_LABEL',
        'product_name': 'DUMMY_PRODUCT_NAME',
        'vsphere_folder': 'DUMMY_VSPHERE_FOLDER',
        'build_system_login': 'testUserLogin'
    })
    mock_config.assert_called_once_with('CDA_WINDOWS_CONFIGID')
    assert result == {
        'Config_Id': 123,
        'Execute_Inputs': {'Type': 'LEASE'},
        'Modify_Inputs': {
            'Cost_Center_Info': {
                'Cost_Center': '1111',
                'Business_Group': 'TestGroup',
                'Business_Unit': 'TestUnit'
            },
            'Product_Changes': [],
            'Machine_Changes': [{
                'Name': 'DUMMY_LABEL',
                'Action': 'singlevm',
                'Attributes': {
                    'cpus': 4,
                    'memory': 8192,
                }
            }],
            'User_Parameters': {
                'OrbitProduct': 'DUMMY_PRODUCT_NAME',
                'ORBIT_ENV': 'DUMMY_VSPHERE_FOLDER',
                'PUBLIC_KEY': 'DUMMY_PUBLIC_KEY'
            }
        }
    }
