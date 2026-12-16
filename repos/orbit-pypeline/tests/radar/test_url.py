from orbit_pypeline.lib.radar.common.url import geturl
import pytest


def test_dev(mocker):
    mocker.patch(
        'orbit_pypeline.lib.common.env.getenv',
        return_value='dev'
    )
    assert geturl() == 'https://radar-dev.orbit.corp.entsec.com:8080/v1/api/'


def test_qa(mocker):
    mocker.patch(
        'orbit_pypeline.lib.common.env.getenv',
        return_value='qa'
    )
    assert geturl() == 'https://radar-qa.orbit.corp.entsec.com:8080/v1/api/'


def test_prod(mocker):
    mocker.patch(
        'orbit_pypeline.lib.common.env.getenv',
        return_value='prod'
    )
    assert geturl() == 'https://radar.orbit.corp.entsec.com:8080/v1/api/'


def test_prod_with_endpoint(mocker):
    mocker.patch(
        'orbit_pypeline.lib.common.env.getenv',
        return_value='prod'
    )
    assert geturl('endpoint/method') == 'https://radar.orbit.corp.entsec.com:8080/v1/api/endpoint/method'


def test_prod_invalid_env(mocker):
    mocker.patch(
        'orbit_pypeline.lib.common.env.getenv',
        return_value='invalid'
    )
    with pytest.raises(ValueError):
        geturl()


def test_prod(mocker):
    mocker.patch(
        'orbit_pypeline.lib.common.env.getenv',
        return_value='prod'
    )
    assert geturl() == 'https://radar.orbit.corp.entsec.com:8080/v1/api/'


def test_prod_with_endpoint(mocker):
    mocker.patch(
        'orbit_pypeline.lib.common.env.getenv',
        return_value='prod'
    )
    assert geturl('endpoint/method') == 'https://radar.orbit.corp.entsec.com:8080/v1/api/endpoint/method'

