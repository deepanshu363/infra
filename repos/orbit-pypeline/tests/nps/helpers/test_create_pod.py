from orbit_pypeline.lib.nps.helpers import create_pod
import pytest


def test_create_pod_success(mocker):
    mock_get_payload = mocker.patch(
        'orbit_pypeline.lib.nps.helpers.get_payload',
        return_value='DUMMY_PAYLOAD',
    )
    mock_post = mocker.patch(
        'orbit_pypeline.lib.nps.common.request.post',
        return_value={ 'Status': 'Ok', 'Content': { 'JobGuid': 'DUMMY_GUID' }},
    )
    result = create_pod('DUMMY_OPTIONS')
    assert result == 'DUMMY_GUID'
    mock_get_payload.assert_called_once_with('DUMMY_OPTIONS')
    mock_post.assert_called_once_with('Services/Provisioning/CDAAPI/createPod', 'DUMMY_PAYLOAD')


def test_create_pod_failure(mocker):
    with pytest.raises(RuntimeError) as e:
        mock_get_payload = mocker.patch(
            'orbit_pypeline.lib.nps.helpers.get_payload',
            return_value='DUMMY_PAYLOAD',
        )
        mock_post = mocker.patch(
            'orbit_pypeline.lib.nps.common.request.post',
            return_value={ 'Status': 'Failure' },
        )
        create_pod('DUMMY_OPTIONS')
        mock_get_payload.assert_called_once_with('DUMMY_OPTIONS')
        mock_post.assert_called_once_with('Services/Provisioning/CDAAPI/createPod', 'DUMMY_PAYLOAD')
    assert str(e.value) == "Failed to create pod: '{'Status': 'Failure'}'."
