from orbit_pypeline.lib.http.helpers import add_credentials, parse_dict, parse_request_options, execute_request, write_response, logger
import sys
import json
import requests
from unittest.mock import ANY


def test_add_credentials_with_token(mocker):
    mocker.patch('os.getenv', return_value='DUMMY_TOKEN')
    data = {'headers': {}}
    add_credentials(data)
    assert data['headers']['Authorization'] == 'Bearer DUMMY_TOKEN'


def test_add_credentials_with_username_password(mocker):
    mocker.patch('os.getenv', side_effect=lambda x, default: 'DUMMY_USERNAME' if x == 'REQUEST_USERNAME' else ('DUMMY_PASSWORD' if x == 'REQUEST_PASSWORD' else default))
    mock_b64 = mocker.patch('base64.b64encode', return_value=b'DUMMY_ENCODED_CREDENTIALS')
    data = {'headers': {}}
    add_credentials(data)
    assert data['headers']['Authorization'] == 'Basic DUMMY_ENCODED_CREDENTIALS'
    mock_b64.assert_called_once_with(b'DUMMY_USERNAME:DUMMY_PASSWORD')


def test_add_credentials_with_no_credentials(mocker):
    mocker.patch('os.getenv', return_value=None)
    data = {'headers': {}}
    add_credentials(data)
    assert 'Authorization' not in data['headers']


def test_parse_dict_existing_key(mocker):
    data = {'existing_key': {'subkey1': 123, 'subkey2': 'abc'}}
    mock_logger_error = mocker.patch.object(logger, 'error')
    mock_sys_exit = mocker.patch.object(sys, 'exit')
    result = parse_dict(data, 'existing_key')
    assert result == {'subkey1': '123', 'subkey2': 'abc'}
    mock_logger_error.assert_not_called()
    mock_sys_exit.assert_not_called()


def test_parse_dict_new_key(mocker):
    data = {}
    mock_logger_error = mocker.patch.object(logger, 'error')
    mock_sys_exit = mocker.patch.object(sys, 'exit')
    result = parse_dict(data, 'new_key')
    assert result == {}
    mock_logger_error.assert_not_called()
    mock_sys_exit.assert_not_called()


def test_parse_dict_invalid_format(mocker):
    data = {'invalid_key': 'not_a_dict'}
    mock_logger_error = mocker.patch.object(logger, 'error')
    mock_sys_exit = mocker.patch.object(sys, 'exit')
    parse_dict(data, 'invalid_key')
    mock_logger_error.assert_called_once_with("Invalid format for invalid_key. Expected dictionary, got not_a_dict.")
    mock_sys_exit.assert_called_once_with(4)


def test_parse_request_options_valid(mocker):
    mock_data = {
        'error': 'DUMMY_ERROR',
        'url': 'https://example.com/api',
        'headers': {'Content-Type': 'application/json'},
        'params': {'param1': 'value1'},
        'json': {'key': 'value'},
        'data': 'MOCK_DATA',
    }
    mocker.patch('builtins.open', mocker.mock_open(read_data=json.dumps(mock_data)))
    mock_logger_error = mocker.patch.object(logger, 'error')
    mock_sys_exit = mocker.patch.object(sys, 'exit')
    mocker.patch('json.load', return_value=mock_data)
    mock_parse_dict = mocker.patch('orbit_pypeline.lib.http.helpers.parse_dict', return_value={ 'parsed': 'value' })
    mock_add_credentials = mocker.patch('orbit_pypeline.lib.http.helpers.add_credentials')
    result = parse_request_options('dummy_request_file.json')
    assert result == {
        'url': 'https://example.com/api',
        'headers': {'parsed': 'value'},
        'params': {'parsed': 'value'},
        'json': {'key': 'value'},
        'data': 'MOCK_DATA',
    }
    mock_logger_error.assert_not_called()
    mock_sys_exit.assert_not_called()
    mock_add_credentials.assert_called_with(mock_data)
    assert mock_parse_dict.call_count == 2


def test_parse_request_options_missing_url(mocker):
    mock_data = {
        'headers': {'Content-Type': 'application/json'},
        'params': {'param1': 'value1'},
        'json': {'key': 'value'}
    }
    mocker.patch('builtins.open', mocker.mock_open(read_data=json.dumps(mock_data)))
    mock_logger_error = mocker.patch.object(logger, 'error')
    mock_sys_exit = mocker.patch.object(sys, 'exit')
    mocker.patch('json.load', return_value=mock_data)
    parse_request_options('dummy_request_file.json')
    mock_logger_error.assert_called_once_with("No url specified in the request file.")
    mock_sys_exit.assert_called_once_with(4)


def test_execute_request(mocker):
    request_data = {
        'method': 'GET',
        'url': 'https://example.com/api',
        'headers': {'Content-Type': 'application/json'},
        'params': {'param1': 'value1'},
        'data': 'MOCK_DATA',
        'json': {'key': 'value'}
    }
    mock_request = mocker.patch.object(requests, 'request')
    mock_request.return_value.status_code = 200
    mock_request.return_value.text = 'Response text'
    result = execute_request(request_data)
    mock_request.assert_called_once_with(
        method='GET',
        url='https://example.com/api',
        headers={'Content-Type': 'application/json'},
        params={'param1': 'value1'},
        json={'key': 'value'},
        data=b'MOCK_DATA',
        proxies={'http': None, 'https': None, 'HTTP': None, 'HTTPS': None},
        allow_redirects=True,
    )
    assert result.status_code == 200
    assert result.text == 'Response text'


def test_write_error_response_json(mocker):
    mock_logger_error = mocker.patch.object(logger, 'error')
    mock_open = mocker.patch('builtins.open', mocker.mock_open())
    mock_json_dump = mocker.patch('json.dump')
    response = type('Response', (), {
        'status_code': 404,
        'headers': {'content-type': 'text/plain'},
        'text': 'Not found',
    })
    write_response(response, 'test_response.json')
    mock_open.assert_called_once_with('test_response.json', 'w')
    mock_json_dump.assert_called_once_with(
        {"status": 404, "body": 'Not found'},
        ANY
    )
    mock_logger_error.assert_called_once_with(
       "Server responded with HTTP status 404 and body 'Not found'."
    )


def test_write_response_json(mocker):
    mock_logger_error = mocker.patch.object(logger, 'error')
    mock_open = mocker.patch('builtins.open', mocker.mock_open())
    mock_json_dump = mocker.patch('json.dump')
    response = type('Response', (), {
        'status_code': 200,
        'headers': {'content-type': 'application/json'},
        'json': lambda: {'key': 'value'},
    })
    write_response(response, 'test_response.json')
    mock_open.assert_called_once_with('test_response.json', 'w')
    mock_json_dump.assert_called_once_with(
        {"status": 200, "body": {"key": "value"}},
        ANY
    )
    mock_logger_error.assert_not_called()


def test_write_response_text(mocker):
    mock_logger_error = mocker.patch.object(logger, 'error')
    mock_open = mocker.patch('builtins.open', mocker.mock_open())
    mock_json_dump = mocker.patch('json.dump')
    response = type('Response', (), {
        'status_code': 200,
        'headers': {'content-type': 'text/plain'},
        'text': 'DUMMY_CONTENT',
    })
    write_response(response, 'test_response.json')
    mock_open.assert_called_once_with('test_response.json', 'w')
    mock_json_dump.assert_called_once_with(
        {"status": 200, "body": "DUMMY_CONTENT"},
        ANY
    )
    mock_logger_error.assert_not_called()
