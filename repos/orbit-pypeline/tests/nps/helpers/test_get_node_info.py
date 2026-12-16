from orbit_pypeline.lib.nps.helpers import get_node_info


def test_get_node_info(mocker):
    mock_get = mocker.patch(
        'orbit_pypeline.lib.nps.common.request.get',
        return_value='{"json":"object"}',
    )
    result = get_node_info('DUMMY_GUID')
    assert result == { "json": "object" }
    mock_get.assert_called_once_with(
        'Metrics/CDAStatus/getPodBuildJsonForJob', { "JobId": 'DUMMY_GUID' }
    )
