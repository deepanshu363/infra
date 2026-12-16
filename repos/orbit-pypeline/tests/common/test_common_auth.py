from orbit_pypeline.lib.common.auth import get_credentials_from_environment
import pytest


def test_no_vars(monkeypatch):
    monkeypatch.delenv('CDA_USERNAME', raising=False)
    monkeypatch.delenv('CDA_PASSWORD', raising=False)
    with pytest.raises(ValueError):
        get_credentials_from_environment('CDA_USERNAME','CDA_PASSWORD')


def test_have_user_but_no_pass(monkeypatch):
    monkeypatch.setenv('CDA_USERNAME', 'dave')
    monkeypatch.delenv('CDA_PASSWORD', raising=False)
    with pytest.raises(ValueError):
        get_credentials_from_environment('CDA_USERNAME','CDA_PASSWORD')


def test_have_no_user_and_pass(monkeypatch):
    monkeypatch.delenv('CDA_USERNAME',  raising=False)
    monkeypatch.setenv('CDA_PASSWORD', 'secret')
    with pytest.raises(ValueError):
        get_credentials_from_environment('CDA_USERNAME','CDA_PASSWORD')


def test_have_user_and_pass_for_user_account(monkeypatch):
    monkeypatch.setenv('CDA_USERNAME', 'dave')
    monkeypatch.setenv('CDA_PASSWORD', 'secret')
    assert get_credentials_from_environment('CDA_USERNAME','CDA_PASSWORD') == ('dave', 'secret')
