from orbit_pypeline.lib.nps.provision_node import main


def test_main(mocker):
    mock_create_pod = mocker.patch(
        'orbit_pypeline.lib.nps.helpers.create_pod',
        return_value='DUMMY_GUID',
    )
    mock_wait_for_node = mocker.patch(
        'orbit_pypeline.lib.nps.helpers.wait_for_node'
    )
    mock_get_node_info = mocker.patch(
        'orbit_pypeline.lib.nps.helpers.get_node_info',
        return_value={
            'machines': [{
                'ip': 'DUMMY_IP',
                'vsphereName': 'DUMMY_NAME',
            }]
        }
    )
    mock_print = mocker.patch('builtins.print')
    main('DUMMY_PAYLOAD')
    mock_create_pod.assert_called_once_with('DUMMY_PAYLOAD')
    mock_wait_for_node.assert_called_once_with('DUMMY_GUID')
    mock_get_node_info.assert_called_once_with('DUMMY_GUID')
    mock_print.assert_called_once_with(
        '{"JobGuid": "DUMMY_GUID", "IpAddress": "DUMMY_IP", "NodeName": "DUMMY_NAME"}'
    )
