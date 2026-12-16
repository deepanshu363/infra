from orbit_pypeline.lib.radar.configuration import build_configuration
import pytest


def test_get_value(mocker, monkeypatch):
    request = mocker.patch(
        'orbit_pypeline.lib.radar.common.request.get',
        return_value="test"
    )

    assert "test" == build_configuration.get_value("SomeKey")

    request.assert_called_once_with("buildconfiguration/getvalue?key=SomeKey", None)


def test_get_values_for_group(mocker, monkeypatch):
    request = mocker.patch(
        'orbit_pypeline.lib.radar.common.request.get',
        return_value="TestValue"
    )

    assert "TestValue" == build_configuration.get_values_for_group("TestGroup")

    request.assert_called_once_with("buildconfiguration/GetValuesForGroup?group=TestGroup", None)


def test_get_node_configuration_values_with_params(mocker, monkeypatch):
    mocker.patch(
        'orbit_pypeline.lib.radar.common.request.get',
        return_value={"CDA_MAX_CPU": 2,"CDA_MAX_MEMORY": 2}
    )
    assert (1,1024) == build_configuration.get_node_configuration_values(1,1)


def test_get_node_configuration_values_no_params(mocker, monkeypatch):
    mocker.patch(
        'orbit_pypeline.lib.radar.common.request.get',
        return_value={"CDA_DEFAULT_CPU": 1,"CDA_DEFAULT_MEMORY": 1}
    )
    assert (1,1024) == build_configuration.get_node_configuration_values()


def test_get_node_configuration_values_cpu_exception(mocker, monkeypatch):
    mocker.patch(
        'orbit_pypeline.lib.radar.common.request.get',
        return_value={"CDA_MAX_CPU": 2,"CDA_MAX_MEMORY": 2}
    )
    with pytest.raises(ValueError) as err_msg:
        build_configuration.get_node_configuration_values(3,1)
    assert "CPU must be a valid number between 1 and " in str(err_msg)


def test_get_node_configuration_values_memory_exception(mocker, monkeypatch):
    mocker.patch(
        'orbit_pypeline.lib.radar.common.request.get',
        return_value={"CDA_MAX_CPU": 2,"CDA_MAX_MEMORY": 2}
    )
    with pytest.raises(ValueError) as err_msg:
        build_configuration.get_node_configuration_values(1,3)
    assert "Memory must be a valid number between 1 and " in str(err_msg)
