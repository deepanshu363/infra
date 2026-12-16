from orbit_pypeline.lib.signing.common import monitoring
import pytest


def test_add_signing(mocker):
    mocker.patch(
        'orbit_pypeline.lib.radar.common.request.post',
        return_value={'test': 'test'}
    )

    assert monitoring.add_signing(123, "cert", "tool", "timestamp", "test", "file", 123, "Success") == {'test': 'test'}
