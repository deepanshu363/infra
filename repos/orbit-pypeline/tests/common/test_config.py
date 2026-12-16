from orbit_pypeline.lib.common import config
import pytest

def test_get_config_value_load(mocker):
    mock_get_values = mocker.patch(
        'orbit_pypeline.lib.radar.configuration.build_configuration.get_values_for_group',
        return_value={ 'DUMMY_KEY': 'DUMMY_VALUE' },
    )
    mocker.patch.object(config, 'values', None)
    assert config.get_value('DUMMY_KEY') == 'DUMMY_VALUE'
    mock_get_values.assert_called_once_with('ORBIT_PYPELINE')


def test_get_config_value_reload(mocker):
    mock_get_values = mocker.patch(
        'orbit_pypeline.lib.radar.configuration.build_configuration.get_values_for_group',
        return_value={ 'DUMMY_KEY': 'DUMMY_VALUE' },
    )
    mocker.patch.object(config, 'values', { 'DUMMY_KEY': 'DUMMY_VALUE' })
    assert config.get_value('DUMMY_KEY') == 'DUMMY_VALUE'
    mock_get_values.assert_not_called()


def test_get_config_value_not_found(mocker):
    with pytest.raises(IndexError) as e:
        mock_get_values = mocker.patch(
            'orbit_pypeline.lib.radar.configuration.build_configuration.get_values_for_group',
            return_value={ 'DUMMY_KEY': 'DUMMY_VALUE' },
        )
        config.get_value('WILL_NOT_BE_FOUND')
    mock_get_values.assert_called_once_with('ORBIT_PYPELINE')
    assert str(e.value) == "Configuration value 'WILL_NOT_BE_FOUND' not found in Radar."


def test_get_env_or_config_value_from_environment(mocker, monkeypatch):
    monkeypatch.setenv('TEST_ENV_VAR', "1")
    mock_get_values = mocker.patch(
        'orbit_pypeline.lib.radar.configuration.build_configuration.get_values_for_group',
        return_value={ 'TEST_ENV_VAR': 'DIFFERENT_DUMMY_VALUE' },
    )
    mocker.patch.object(config, 'values', None)
    assert config.get_env_or_value('TEST_ENV_VAR') == '1'


def test_get_env_or_config_value_from_radar(mocker):
    mock_get_values = mocker.patch(
        'orbit_pypeline.lib.radar.configuration.build_configuration.get_values_for_group',
        return_value={ 'TEST_ENV_VAR': 'DIFFERENT_DUMMY_VALUE' },
    )
    mocker.patch.object(config, 'values', None)
    assert config.get_env_or_value('TEST_ENV_VAR') == 'DIFFERENT_DUMMY_VALUE'
    mock_get_values.assert_called_once_with('ORBIT_PYPELINE')

def test_get_env_or_config_value_not_found(mocker):
    with pytest.raises(IndexError) as e:
        mock_get_values = mocker.patch(
            'orbit_pypeline.lib.radar.configuration.build_configuration.get_values_for_group',
            return_value={ 'DUMMY_KEY': 'DUMMY_VALUE' },
        )
        config.get_env_or_value('WILL_NOT_BE_FOUND')
    assert str(e.value) == "Configuration value 'WILL_NOT_BE_FOUND' not found in Radar."