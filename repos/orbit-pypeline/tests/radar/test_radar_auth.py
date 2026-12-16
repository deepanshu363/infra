from orbit_pypeline.lib.radar.common.auth import authenticate, read_token, write_token
import pytest
import responses


def test_read_token(mocker):
    m = mocker.patch('builtins.open', mocker.mock_open(read_data='THE_TOKEN'))
    assert read_token('token.txt') == 'THE_TOKEN'
    m.assert_called_once_with('token.txt', 'r')


def test_fail_to_read_token(mocker):
    m = mocker.patch('builtins.open', side_effect=IOError)
    mocker.mock_open.side_effect = Exception
    assert read_token('token.txt') == None


def test_write_token(mocker):
    m = mocker.patch('builtins.open', mocker.mock_open())
    write_token('token.txt', 'THE_TOKEN')
    m.assert_called_once_with('token.txt', 'w')
    handle = m()
    handle.write.assert_called_once_with('THE_TOKEN')


def test_fail_to_write_token(mocker):
    m = mocker.patch('builtins.open', side_effect=IOError)
    mocker.mock_open.side_effect = Exception
    write_token('token.txt', 'THE_TOKEN')


def test_no_vars(monkeypatch):
    monkeypatch.delenv('RADAR_TOKEN', raising=False)
    monkeypatch.delenv('RADAR_TOKEN_FILE', raising=False)
    monkeypatch.delenv('RADAR_USERNAME', raising=False)
    monkeypatch.delenv('RADAR_PASSWORD', raising=False)
    monkeypatch.delenv('RADAR_ACCOUNT', raising=False)
    with pytest.raises(ValueError):
        authenticate()


def test_have_user_but_no_pass(monkeypatch):
    monkeypatch.delenv('RADAR_TOKEN', raising=False)
    monkeypatch.delenv('RADAR_TOKEN_FILE', raising=False)
    monkeypatch.setenv('RADAR_USERNAME', 'dave')
    monkeypatch.delenv('RADAR_PASSWORD', raising=False)
    monkeypatch.delenv('RADAR_ACCOUNT', raising=False)
    with pytest.raises(ValueError):
        authenticate()


def test_have_user_and_pass_but_invalid_account_type(monkeypatch):
    monkeypatch.delenv('RADAR_TOKEN', raising=False)
    monkeypatch.delenv('RADAR_TOKEN_FILE', raising=False)
    monkeypatch.setenv('RADAR_USERNAME', 'dave')
    monkeypatch.setenv('RADAR_PASSWORD', 'secret')
    monkeypatch.setenv('RADAR_ACCOUNT', 'nonsense')
    with pytest.raises(ValueError):
        authenticate()


def test_have_token_in_env(monkeypatch):
    monkeypatch.setenv('RADAR_TOKEN', 'THE_TOKEN')
    monkeypatch.delenv('RADAR_TOKEN_FILE', raising=False)
    monkeypatch.delenv('RADAR_USERNAME', raising=False)
    monkeypatch.delenv('RADAR_PASSWORD', raising=False)
    monkeypatch.delenv('RADAR_ACCOUNT', raising=False)
    assert authenticate() == 'THE_TOKEN'


def test_have_token_in_file(monkeypatch, mocker):
    monkeypatch.delenv('RADAR_TOKEN', raising=False)
    monkeypatch.setenv('RADAR_TOKEN_FILE', 'token.txt')
    monkeypatch.delenv('RADAR_USERNAME', raising=False)
    monkeypatch.delenv('RADAR_PASSWORD', raising=False)
    monkeypatch.delenv('RADAR_ACCOUNT', raising=False)
    read_token = mocker.patch(
        'orbit_pypeline.lib.radar.common.auth.read_token',
        return_value='THE_TOKEN'
    )
    assert authenticate() == 'THE_TOKEN'
    read_token.assert_called_once_with('token.txt')


@responses.activate
def test_have_user_and_pass_for_user_account(monkeypatch, mocker):
    monkeypatch.delenv('RADAR_TOKEN', raising=False)
    monkeypatch.delenv('RADAR_TOKEN_FILE', raising=False)
    monkeypatch.setenv('RADAR_USERNAME', 'dave')
    monkeypatch.setenv('RADAR_PASSWORD', 'secret')
    monkeypatch.delenv('RADAR_ACCOUNT', raising=False)
    mocker.patch(
        'orbit_pypeline.lib.radar.common.url.geturl',
        return_value='http://radar.example.com'
    )
    responses.add(
        responses.POST,
        'http://radar.example.com',
        json={'Token': 'THE_TOKEN'},
        status=200
    )
    assert authenticate() == 'THE_TOKEN'


@responses.activate
def test_have_user_and_pass_for_service_account(monkeypatch, mocker):
    monkeypatch.delenv('RADAR_TOKEN', raising=False)
    monkeypatch.delenv('RADAR_TOKEN_FILE', raising=False)
    monkeypatch.setenv('RADAR_USERNAME', 'dave')
    monkeypatch.setenv('RADAR_PASSWORD', 'secret')
    monkeypatch.setenv('RADAR_ACCOUNT', 'SERVICE')
    mocker.patch(
        'orbit_pypeline.lib.radar.common.url.geturl',
        return_value='http://radar.example.com'
    )
    responses.add(
        responses.POST,
        'http://radar.example.com',
        json={'Token': 'THE_TOKEN'},
        status=200
    )
    assert authenticate() == 'THE_TOKEN'


@responses.activate
def test_success_with_user_pass_and_cache(monkeypatch, mocker):
    monkeypatch.delenv('RADAR_TOKEN', raising=False)
    monkeypatch.setenv('RADAR_TOKEN_FILE', 'token.txt')
    monkeypatch.setenv('RADAR_USERNAME', 'dave')
    monkeypatch.setenv('RADAR_PASSWORD', 'secret')
    monkeypatch.delenv('RADAR_ACCOUNT', raising=False)
    mocker.patch(
        'orbit_pypeline.lib.radar.common.url.geturl',
        return_value='http://radar.example.com'
    )
    responses.add(
        responses.POST,
        'http://radar.example.com',
        json={'Token': 'THE_TOKEN'},
        status=200
    )
    read_token = mocker.patch(
        'orbit_pypeline.lib.radar.common.auth.read_token',
        return_value=None
    )
    write_token = mocker.patch(
        'orbit_pypeline.lib.radar.common.auth.write_token',
        return_value=None
    )
    assert authenticate() == 'THE_TOKEN'
    read_token.assert_called_once_with('token.txt')
    write_token.assert_called_once_with('token.txt', 'THE_TOKEN')

