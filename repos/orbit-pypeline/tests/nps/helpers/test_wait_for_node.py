from orbit_pypeline.lib.nps.helpers import wait_for_node
import pytest


def test_wait_for_node_completed(mocker):
    mock_sleep = mocker.patch('time.sleep')
    mock_ready = mocker.patch(
        'orbit_pypeline.lib.nps.helpers.is_node_ready',
        return_value=True,
    )
    mocker.patch(
        'orbit_pypeline.lib.common.config.get_value',
        return_value=10,
    )
    wait_for_node('DUMMY_GUID')
    mock_ready.assert_called_once_with('DUMMY_GUID')
    mock_sleep.assert_not_called()


def test_wait_for_node_failed(mocker):
    with pytest.raises(TimeoutError) as e:
        mock_sleep = mocker.patch('time.sleep')
        mock_ready = mocker.patch(
            'orbit_pypeline.lib.nps.helpers.is_node_ready',
            return_value=False,
        )
        mock_release = mocker.patch(
            'orbit_pypeline.lib.nps.helpers.release_node',
            return_value=False,
        )
        mocker.patch(
            'orbit_pypeline.lib.common.config.get_value',
            return_value=10,
        )
        wait_for_node('DUMMY_GUID')
    assert mock_ready.call_count == 11
    assert mock_sleep.call_count == 10
    assert mock_release.call_count == 1
