

def test_main(mocker):
    options = {
        'request_file': 'path/to/request/file',
        'response_file': 'path/to/response/file',
    }
    mock_parse_request = mocker.patch('orbit_pypeline.lib.http.helpers.parse_request_options')
    mock_execute_request = mocker.patch('orbit_pypeline.lib.http.helpers.execute_request')
    mock_write_response = mocker.patch('orbit_pypeline.lib.http.helpers.write_response')
    mock_parse_request.return_value = {'mocked': 'request'}
    mock_execute_request.return_value = {'mocked': 'response'}
    mock_write_response.return_value = None
    from orbit_pypeline.lib.http.main import main
    main(options)
    mock_parse_request.assert_called_once_with('path/to/request/file')
    mock_execute_request.assert_called_once_with({'mocked': 'request'})
    mock_write_response.assert_called_once_with({'mocked': 'response'}, 'path/to/response/file')
