from orbit_pypeline.lib.nps.release_node import main


def test_main(mocker):
    mock_post = mocker.patch('orbit_pypeline.lib.nps.common.request.get')
    main({ 'job_guid': '123456' })
    mock_post.assert_called_once_with(
        'Services/Provisioning/CDAAPI/freeLease',
        {'jobGuid': '123456'}
    )
