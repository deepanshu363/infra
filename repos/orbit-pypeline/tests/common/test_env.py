from orbit_pypeline.lib.common.env import getenv, setenv, add_argument
import pytest


def test_env():
    with pytest.raises(ValueError):
        getenv()
    setenv('FOOBAR')
    assert getenv() == 'FOOBAR', 'Expected environment to be FOOBAR'
    with pytest.raises(ValueError):
        setenv('BARBAR')
    assert getenv() == 'FOOBAR', 'Expected environment to still be FOOBAR'
