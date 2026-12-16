from orbit_pypeline.lib.radar.signing import configuration as signing_configuration
import pytest


def test_get_all(mocker, monkeypatch):
    request = mocker.patch(
        'orbit_pypeline.lib.radar.common.request.get',
        return_value="test"
    )
    assert "test" == signing_configuration.get_all()
    request.assert_called_once_with("signing/all")


def test_get_certificate_from_name(mocker, monkeypatch):
    return_data = {
        "Id": 2,
        "Name": "TestName",
        "PublicCert": "sasasasa",
        "KeyContainer": "sasas",
        "Hash": "sasasa",
        "Description": "sasasa",
        "DescriptionUrl": "sasas",
        "ExpirationDate": "0001-01-01T00:00:00",
        "SelfSigned": False
    }
    request = mocker.patch(
        'orbit_pypeline.lib.radar.common.request.get',
        return_value=return_data
    )
    assert return_data == signing_configuration.get_certificate_from_name("TestName")
    request.assert_called_once_with("signing/certificate?Name=TestName", None)


def test_get_service_from_type(mocker, monkeypatch):
    return_data = {
        "Id": 2,
        "Name": "fast",
        "Url": "http://example.com/",
        "Description": "on prem signing"
    }
    request = mocker.patch(
        'orbit_pypeline.lib.radar.common.request.get',
        return_value=return_data
    )
    assert return_data == signing_configuration.get_service_from_type(sign_type="TestType")
    request.assert_called_once_with("signing/service?Type=TestType", None)


def test_get_sign_type(mocker, monkeypatch):
    return_data = {
        "Id": 3,
        "Name": "sha2",
        "Description": "Authenticode signing",
        "HostedOn": "windows",
        "FileDifference": False,
        "ServiceName": "aws",
        "ServiceId": 2
    }
    request = mocker.patch(
        'orbit_pypeline.lib.radar.common.request.get',
        return_value=return_data
    )
    assert return_data == signing_configuration.get_sign_type(sign_type="sha2")
    request.assert_called_once_with("signing/type?Name=sha2", None)


def test_get_configuration_values(mocker, monkeypatch):
    request = mocker.patch(
        'orbit_pypeline.lib.radar.common.request.get',
        return_value="TestConfiguration"
    )
    assert "TestConfiguration" == signing_configuration.get_signing_configuration_values(sign_type="TestType", config="TestConfig")
    request.assert_called_once_with("signing/configuration", {"Type" : "TestType", "Config" : "TestConfig"})


def test_get_configuration_values_with_custom_Cert(mocker, monkeypatch):
    request = mocker.patch(
        'orbit_pypeline.lib.radar.common.request.get',
        return_value="TestConfiguration"
    )
    assert "TestConfiguration" == signing_configuration.get_signing_configuration_values(sign_type="TestType", config="TestConfig", custom_cert='TestCert')
    request.assert_called_once_with("signing/configuration", {"Type" : "TestType", "Config" : "TestConfig", "CustomCert" : "TestCert"})