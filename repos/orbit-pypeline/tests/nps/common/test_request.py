from orbit_pypeline.lib.nps.common import request
from unittest.mock import MagicMock
import pytest
import requests


def test_get_headers(mocker):
    mock_creds = mocker.patch(
        'orbit_pypeline.lib.common.auth.get_credentials_from_environment',
        return_value=('DUMMY_USER', 'DUMMY_PASS'),
    )
    assert request.get_headers() == { 'apiUsername': 'DUMMY_USER', 'apiToken': 'DUMMY_PASS'}
    mock_creds.assert_called_once_with('CDA_USERNAME','CDA_PASSWORD')

def test_cda_url(mocker):
    mock_config = mocker.patch(
        'orbit_pypeline.lib.common.config.get_value',
        return_value='http://example.com',
    )
    assert request.cda_url('DUMMY_ENDPOINT') == 'http://example.com/DUMMY_ENDPOINT'
    mock_config.assert_called_once_with('CDA_URL')


def test_get_request_success(mocker):
    headers = { 'apiUsername': 'DUMMY_USER', 'apiToken': 'DUMMY_PASS'}
    mock_url = mocker.patch(
        'orbit_pypeline.lib.nps.common.request.cda_url',
        return_value='http://example.com/DUMMY_ENDPOINT',
    )
    response = MagicMock()
    response.ok = True
    response.json.return_value = 'DUMMY_JSON_PAYLOAD'

    mock_get = mocker.patch(
        'requests.get',
        return_value=response)

    mock_headers = mocker.patch(
        'orbit_pypeline.lib.nps.common.request.get_headers',
        return_value=headers,
    )
    assert request.get('DUMMY_ENDPOINT', 'DUMMY_PARAMS') == 'DUMMY_JSON_PAYLOAD'
    mock_url.assert_called_once_with('DUMMY_ENDPOINT')
    mock_headers.assert_called_once()
    mock_get.assert_called_once_with(
        'http://example.com/DUMMY_ENDPOINT',
        headers = headers,
        params='DUMMY_PARAMS',
        proxies={'http': None, 'https': None, 'HTTP': None, 'HTTPS': None},
    )


def test_get_request_failed(mocker):
    headers = { 'apiUsername': 'DUMMY_USER', 'apiToken': 'DUMMY_PASS'}
    with pytest.raises(RuntimeError):
        mock_url = mocker.patch(
            'orbit_pypeline.lib.nps.common.request.cda_url',
            return_value='http://example.com/DUMMY_ENDPOINT',
        )
        mock_logger = mocker.patch(
            'orbit_pypeline.lib.nps.common.request.logger.debug'
        )
        response = MagicMock()
        response.ok = False
        response.text = 'DUMMY_TEXT_PAYLOAD'
        response.raise_for_status.side_effect = RuntimeError('oops')
        mock_get = mocker.patch(
        'requests.get',
        return_value=response)
        mock_headers = mocker.patch(
            'orbit_pypeline.lib.nps.common.request.get_headers',
            return_value=headers,
        )
        request.get('DUMMY_ENDPOINT', 'DUMMY_PARAMS')
    mock_url.assert_called_once_with('DUMMY_ENDPOINT')
    mock_headers.assert_called_once()
    mock_get.assert_called_once_with(
        'http://example.com/DUMMY_ENDPOINT',
        headers = headers,
        params='DUMMY_PARAMS',
        proxies={'http': None, 'https': None, 'HTTP': None, 'HTTPS': None},
    )
    mock_logger.assert_called_once_with('DUMMY_TEXT_PAYLOAD')


def test_post_request_success(mocker):
    headers = { 'apiUsername': 'DUMMY_USER', 'apiToken': 'DUMMY_PASS'}
    mock_url = mocker.patch(
        'orbit_pypeline.lib.nps.common.request.cda_url',
        return_value='http://example.com/DUMMY_ENDPOINT',
    )
    response = MagicMock()
    response.ok = True
    response.json.return_value = 'DUMMY_JSON_PAYLOAD'

    mock_post = mocker.patch(
        'requests.post',
        return_value=response)

    mock_headers = mocker.patch(
        'orbit_pypeline.lib.nps.common.request.get_headers',
        return_value=headers,
    )
    assert request.post('DUMMY_ENDPOINT', 'DUMMY_JSON_PAYLOAD') == 'DUMMY_JSON_PAYLOAD'
    mock_url.assert_called_once_with('DUMMY_ENDPOINT')
    mock_headers.assert_called_once()
    mock_post.assert_called_once_with(
        'http://example.com/DUMMY_ENDPOINT',
        headers = headers,
        json='DUMMY_JSON_PAYLOAD',
        proxies={'http': None, 'https': None, 'HTTP': None, 'HTTPS': None},
    )


def test_post_request_failed(mocker):
    headers = { 'apiUsername': 'DUMMY_USER', 'apiToken': 'DUMMY_PASS'}
    with pytest.raises(RuntimeError):
        mock_url = mocker.patch(
            'orbit_pypeline.lib.nps.common.request.cda_url',
            return_value='http://example.com/DUMMY_ENDPOINT',
        )
        mock_logger = mocker.patch(
            'orbit_pypeline.lib.nps.common.request.logger.debug'
        )
        response = MagicMock()
        response.ok = False
        response.text = 'DUMMY_TEXT_PAYLOAD'
        response.raise_for_status.side_effect = RuntimeError('oops')
        mock_post = mocker.patch(
        'requests.post',
        return_value=response)

        mock_headers = mocker.patch(
            'orbit_pypeline.lib.nps.common.request.get_headers',
            return_value=headers,
        )

        request.post('DUMMY_ENDPOINT', 'DUMMY_PARAMS')

    mock_url.assert_called_once_with('DUMMY_ENDPOINT')
    mock_logger.assert_called_once_with('DUMMY_TEXT_PAYLOAD')
    mock_headers.assert_called_once()
    mock_post.assert_called_once_with(
        'http://example.com/DUMMY_ENDPOINT',
        headers = headers,
        json='DUMMY_PARAMS',
        proxies={'http': None, 'https': None, 'HTTP': None, 'HTTPS': None},
    )
