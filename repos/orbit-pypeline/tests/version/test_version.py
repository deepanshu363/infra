from orbit_pypeline.lib.version.main import main
import pkg_resources


def test_version_passes(capsys):
    expected = pkg_resources.require('orbit_pypeline')[0].version
    main()
    captured = capsys.readouterr()
    assert expected == captured.out.strip(), "The returned version is incorrect"
