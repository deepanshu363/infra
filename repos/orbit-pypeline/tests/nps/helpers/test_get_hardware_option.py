from orbit_pypeline.lib.nps.helpers import get_hardware_option


def test_get_hardware_option_default(mocker):
    mocker.patch(
        'orbit_pypeline.lib.common.config.get_value',
        side_effect=lambda x: '10' if x == 'CDA_MAX_CPU' else '5',
    )
    mock_logger = mocker.patch('orbit_pypeline.lib.nps.helpers.logger.warning')
    assert get_hardware_option({}, 'cpu') == 5
    mock_logger.assert_not_called()


def test_get_hardware_option_user(mocker):
    mocker.patch(
        'orbit_pypeline.lib.common.config.get_value',
        side_effect=lambda x: '10' if x == 'CDA_MAX_CPU' else '5',
    )
    mock_logger = mocker.patch('orbit_pypeline.lib.nps.helpers.logger.warning')
    assert get_hardware_option({ 'cpu': 7 }, 'cpu') == 7
    mock_logger.assert_not_called()


def test_get_hardware_option_max(mocker):
    mocker.patch(
        'orbit_pypeline.lib.common.config.get_value',
        side_effect=lambda x: '10' if x == 'CDA_MAX_CPU' else '5',
    )
    mock_logger = mocker.patch('orbit_pypeline.lib.nps.helpers.logger.warning')
    assert get_hardware_option({ 'cpu': 70 }, 'cpu') == 5
    mock_logger.assert_called_once_with('Requested name 70 exceeds limit 10.')
