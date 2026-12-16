from orbit_pypeline.lib.common import machine

def test_power_off(monkeypatch, mocker):
    system = mocker.patch(
        'platform.system',
        return_value="Windows"
    )
    run = mocker.patch(
        'subprocess.run'
    )
    machine.power_off()
    system.assert_called_once()
    run.assert_called_once_with("shutdown -s -f -t 60")

