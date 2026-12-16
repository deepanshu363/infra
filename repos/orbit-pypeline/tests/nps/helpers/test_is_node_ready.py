from orbit_pypeline.lib.nps.helpers import is_node_ready
import pytest


def test_is_node_ready_completed(mocker):
    mock_get = mocker.patch(
        'orbit_pypeline.lib.nps.common.request.get',
        return_value={ 'Content': { 'Job_Status': 'COMPLETED' }}
    )
    assert is_node_ready('DUMMY_GUID') == True
    mock_get.assert_called_once_with(
        'Services/Provisioning/CDAAPI/getJobStatus',
        { 'JobGuid': 'DUMMY_GUID' },
    )


def test_is_node_ready_in_progress(mocker):
    mock_get = mocker.patch(
        'orbit_pypeline.lib.nps.common.request.get',
        return_value={ 'Content': { 'Job_Status': 'IN_PROGRESS' }}
    )
    assert is_node_ready('DUMMY_GUID') == False
    mock_get.assert_called_once_with(
        'Services/Provisioning/CDAAPI/getJobStatus',
        { 'JobGuid': 'DUMMY_GUID' },
    )


def test_is_node_ready_error(mocker):
    with pytest.raises(RuntimeError) as e:
        mock_get = mocker.patch(
            'orbit_pypeline.lib.nps.common.request.get',
            return_value={ 'Content': { 'Job_Status': 'COMPLETED_WITH_ERROR' }}
        )
        is_node_ready('DUMMY_GUID')
    mock_get.assert_called_once_with(
        'Services/Provisioning/CDAAPI/getJobStatus',
        { 'JobGuid': 'DUMMY_GUID' },
    )
    assert str(e.value) == "Job completed with errors '{'Content': {'Job_Status': 'COMPLETED_WITH_ERROR'}}'."
