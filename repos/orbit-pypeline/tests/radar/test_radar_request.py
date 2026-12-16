from orbit_pypeline.lib.radar.common.request import post, get
import responses
import pytest
import requests


@responses.activate
def test_get_request_success(monkeypatch, mocker):
    monkeypatch.setenv('RADAR_TOKEN', 'THE_TOKEN')
    mocker.patch(
        'orbit_pypeline.lib.common.env.getenv',
        return_value='dev'
    )
    responses.add(
        responses.GET,
        "https://radar-dev.orbit.corp.entsec.com:8080/v1/api/testget",
        json={"TestGetData": 12345},
        status=500
    )
    with pytest.raises(requests.exceptions.HTTPError) as err_msg:
        get("testget", {})
    assert "Internal Server Error" in str(err_msg)


@responses.activate
def test_get_request_failure(monkeypatch, mocker):
    monkeypatch.setenv('RADAR_TOKEN', 'THE_TOKEN')
    mocker.patch(
        'orbit_pypeline.lib.common.env.getenv',
        return_value='dev'
    )
    responses.add(
        responses.GET,
        "https://radar-dev.orbit.corp.entsec.com:8080/v1/api/testget",
        json={"TestGetData": 12345},
        status=200
    )
    response = get("testget", {})
    assert response["TestGetData"] == 12345


@responses.activate
def test_post_request_success_payload(monkeypatch, mocker):
    monkeypatch.setenv('RADAR_TOKEN', 'THE_TOKEN')
    mocker.patch(
        'orbit_pypeline.lib.common.env.getenv',
        return_value='dev'
    )
    responses.add(
        responses.POST,
        "https://radar-dev.orbit.corp.entsec.com:8080/v1/api/testpost",
        json={"TestPostData": "Success"},
        status=200
    )
    response = post("testpost", {})
    assert response["TestPostData"] == 'Success'


@responses.activate
def test_post_request_success_no_payload(monkeypatch, mocker):
    monkeypatch.setenv('RADAR_TOKEN', 'THE_TOKEN')
    mocker.patch(
        'orbit_pypeline.lib.common.env.getenv',
        return_value='dev'
    )
    responses.add(
        responses.POST,
        "https://radar-dev.orbit.corp.entsec.com:8080/v1/api/testpost",
        status=200
    )
    response = post("testpost", {})
    assert response == 'OK'


@responses.activate
def test_post_request_failure(monkeypatch, mocker):
    monkeypatch.setenv('RADAR_TOKEN', 'THE_TOKEN')
    mocker.patch(
        'orbit_pypeline.lib.common.env.getenv',
        return_value='dev'
    )
    responses.add(
        responses.POST,
        "https://radar-dev.orbit.corp.entsec.com:8080/v1/api/testpost",
        status=500
    )
    with pytest.raises(requests.exceptions.HTTPError) as err_msg:
        post("testpost", {})
    assert "Internal Server Error" in str(err_msg)
