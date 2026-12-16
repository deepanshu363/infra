from orbit_pypeline.lib.avscan.scanners.datManager import getCacheFolderPath, resolveDat, checkCache, \
    downloadDat, resolveCacheFolder, extractDatToTemp, getDatVersionFromText, deleteOutdatedDats
import responses, os, requests, pytest


def test_default_Cache_folder(monkeypatch,mocker):
    #Using default cache folder
    system = mocker.patch(
        'platform.system',
        return_value='Linux'
    )
    if(os.getenv('AVSCAN_DAT_CACHE_FOLDER') is not None):
        monkeypatch.delenv('AVSCAN_DAT_CACHE_FOLDER')
    assert getCacheFolderPath() == '/tmp/dats'
    system.assert_called_once()


def test_environment_cache_folder(monkeypatch):
    # Using environment variable
    monkeypatch.setenv('AVSCAN_DAT_CACHE_FOLDER', 'test/folder')
    assert getCacheFolderPath() == 'test/folder'

def test_resolve_dat(monkeypatch,mocker):
    resolveCacheFolder = mocker.patch(
        'orbit_pypeline.lib.avscan.scanners.datManager.resolveCacheFolder',
        return_value=None
    )
    checkCache = mocker.patch(
        'orbit_pypeline.lib.avscan.scanners.datManager.checkCache',
        return_value=None
    )
    downloadDat = mocker.patch(
        'orbit_pypeline.lib.avscan.scanners.datManager.downloadDat',
        return_value="/tmp/dat.zip"
    )
    extractDatToTemp = mocker.patch(
        'orbit_pypeline.lib.avscan.scanners.datManager.extractDatToTemp',
        return_value="/dummy/tmp/folder"
    )
    getDatVersionFromText = mocker.patch(
        'orbit_pypeline.lib.avscan.scanners.datManager.getDatVersionFromText',
        return_value="1234"
    )
    assert resolveDat() == {"DATLocation": "/dummy/tmp/folder", "DATVersion": "1234"}
    resolveCacheFolder.assert_called_once()
    checkCache.assert_called_once()
    downloadDat.assert_called_once()
    extractDatToTemp.assert_called_once()
    getDatVersionFromText.assert_called_once_with("/tmp/dat.zip")


def test_resolve_dat_cannot_download(monkeypatch,mocker):
    resolveCacheFolder = mocker.patch(
        'orbit_pypeline.lib.avscan.scanners.datManager.resolveCacheFolder',
        return_value=None
    )
    checkCache = mocker.patch(
        'orbit_pypeline.lib.avscan.scanners.datManager.checkCache',
        side_effect=[None, "/tmp/dat.zip"]
    )
    downloadDat = mocker.patch(
        'orbit_pypeline.lib.avscan.scanners.datManager.downloadDat',
        return_value=None
    )
    extractDatToTemp = mocker.patch(
        'orbit_pypeline.lib.avscan.scanners.datManager.extractDatToTemp',
        return_value="/dummy/tmp/folder"
    )
    getDatVersionFromText = mocker.patch(
        'orbit_pypeline.lib.avscan.scanners.datManager.getDatVersionFromText',
        return_value="1234"
    )
    assert resolveDat() == {"DATLocation": "/dummy/tmp/folder", "DATVersion": "1234"}
    resolveCacheFolder.assert_called_once()
    checkCache.assert_called()
    downloadDat.assert_called_once()
    extractDatToTemp.assert_called_once()
    getDatVersionFromText.assert_called_once_with("/tmp/dat.zip")


def test_resolve_dat_no_dat_available(monkeypatch, mocker):
    resolveCacheFolder = mocker.patch(
        'orbit_pypeline.lib.avscan.scanners.datManager.resolveCacheFolder',
        return_value=None
    )
    checkCache = mocker.patch(
        'orbit_pypeline.lib.avscan.scanners.datManager.checkCache',
        side_effect=[None, None]
    )
    downloadDat = mocker.patch(
        'orbit_pypeline.lib.avscan.scanners.datManager.downloadDat',
        return_value=None
    )
    extractDatToTemp = mocker.patch(
        'orbit_pypeline.lib.avscan.scanners.datManager.extractDatToTemp',
        return_value="/dummy/tmp/folder"
    )
    getDatVersionFromText = mocker.patch(
        'orbit_pypeline.lib.avscan.scanners.datManager.getDatVersionFromText',
        return_value="1234"
    )
    with pytest.raises(Exception) as e:
        resolveDat()
    assert "No DAT files available." in str(e)
    resolveCacheFolder.assert_called_once()
    checkCache.assert_called()
    downloadDat.assert_called_once()
    extractDatToTemp.assert_not_called()
    getDatVersionFromText.assert_not_called()


def test_check_cache_no_files_found(monkeypatch,mocker):
    getCacheFolderPath = mocker.patch(
        'orbit_pypeline.lib.avscan.scanners.datManager.getCacheFolderPath',
        return_value="/tmp/cache"
    )
    timeFunc = mocker.patch(
        'time.time',
        return_value=999999
    )
    listdir = mocker.patch(
        'os.listdir',
        return_value=[]
    )
    assert checkCache() is None
    getCacheFolderPath.assert_called_once()
    timeFunc.assert_called_once()
    listdir.assert_called_once()


def test_check_cache_files_found(monkeypatch,mocker):
    getCacheFolderPath = mocker.patch(
        'orbit_pypeline.lib.avscan.scanners.datManager.getCacheFolderPath',
        return_value="/tmp/cache"
    )
    timeFunc = mocker.patch(
        'time.time',
        return_value=999999
    )
    listdir = mocker.patch(
        'os.listdir',
        return_value=["avvdat-1233.zip", "avvdat-1234.zip"]
    )
    getmtime = mocker.patch(
        'os.path.getmtime',
        side_effect=[909900, 909900, 999900]
    )
    pathJoin = mocker.patch(
        'os.path.join',
        side_effect=["/tmp/cache/avvdat-1233.zip","/tmp/cache/avvdat-1233.zip","/tmp/cache/avvdat-1234.zip"]
    )
    assert checkCache() == "/tmp/cache/avvdat-1234.zip"
    getCacheFolderPath.assert_called_once()
    timeFunc.assert_called_once()
    listdir.assert_called_once_with("/tmp/cache")


def test_check_cache_files_found_return_any(monkeypatch, mocker):
    getCacheFolderPath = mocker.patch(
        'orbit_pypeline.lib.avscan.scanners.datManager.getCacheFolderPath',
        return_value="/tmp/cache"
    )
    timeFunc = mocker.patch(
        'time.time',
        return_value=999999
    )
    listdir = mocker.patch(
        'os.listdir',
        return_value=["avvdat-1233.zip", "avvdat-1234.zip"]
    )
    getmtime = mocker.patch(
        'os.path.getmtime',
        side_effect=[909900, 909900, 999900]
    )
    pathJoin = mocker.patch(
        'os.path.join',
        side_effect=["/tmp/cache/avvdat-1233.zip","/tmp/cache/avvdat-1233.zip","/tmp/cache/avvdat-1234.zip"]
    )
    assert checkCache(any=True) == "/tmp/cache/avvdat-1234.zip"
    getCacheFolderPath.assert_called_once()
    getmtime.assert_called()
    pathJoin.assert_called()
    listdir.assert_called_once_with("/tmp/cache")


@responses.activate
def test_download_dat(monkeypatch, mocker):
    responses.add(
        responses.GET,
        'https://update.nai.com/products/commonupdater/current/vscandat1000/dat/0000/avvdat.ini',
        body="FileName=avvdat-1234.zip\r",  # Mocked text response
        status=200
    )
    mock_file_content = b'\"DUMMY_ZIP_FILE\"'
    responses.add(
        responses.GET,
        'https://update.nai.com/products/commonupdater/current/vscandat1000/dat/0000/avvdat-1234.zip',
        body=mock_file_content,  # Mocked text response
        status=200
    )
    getCacheFolderPath=mocker.patch(
        'orbit_pypeline.lib.avscan.scanners.datManager.getCacheFolderPath',
        return_value="/tmp/cache"
    )
    getDatVersionFromText = mocker.patch(
        'orbit_pypeline.lib.avscan.scanners.datManager.getDatVersionFromText',
        return_value="1234"
    )
    pathJoin = mocker.patch(
        'os.path.join',
        return_value="/tmp/cache/avvdat-1234.zip"
    )
    mocker.patch(
        're.findall',
        return_value=["avvdat-1234.zip"]
    )
    mocker.patch(
        'shutil.move',
        return_value=True
    )
    
    openMock = mocker.patch('builtins.open', mocker.mock_open())
    assert downloadDat() == "/tmp/cache/avvdat-1234.zip"
    getCacheFolderPath.assert_called_once()
    openMock.assert_called_once_with("/tmp/cache/avvdat-1234.zip", "wb")
    handle = openMock()
    handle.write.assert_called_once_with(b'\"DUMMY_ZIP_FILE\"')
   

@responses.activate
def test_download_dat_failed(monkeypatch, mocker):
    responses.add(
        responses.GET,
        'https://update.nai.com/products/commonupdater/current/vscandat1000/dat/0000/avvdat.ini',
        body="FileName=avvdat-1234.zip\r",  # Mocked text response
        status=200
    )
    mock_file_content = b'\"DUMMY_ZIP_FILE\"'
    responses.add(
        responses.GET,
        'https://update.nai.com/products/commonupdater/current/vscandat1000/dat/0000/avvdat-1234.zip',
        body=mock_file_content,  # Mocked text response
        status=500
    )
    getCacheFolderPath=mocker.patch(
        'orbit_pypeline.lib.avscan.scanners.datManager.getCacheFolderPath',
        return_value="/tmp/cache"
    )
    pathJoin = mocker.patch(
        'os.path.join',
        return_value="/tmp/cache/avvdat-1234.zip"
    )
    mocker.patch(
        're.findall',
        return_value=["avvdat-1234.zip"]
    )
    openMock = mocker.patch('builtins.open', mocker.mock_open())
    assert downloadDat() == None
    getCacheFolderPath.assert_called_once()
    openMock.assert_not_called()


def test_resolve_cache_folder(monkeypatch, mocker):
    getCacheFolderPath = mocker.patch(
        'orbit_pypeline.lib.avscan.scanners.datManager.getCacheFolderPath',
        return_value="/tmp/cache"
    )
    getDownloadFolderPath = mocker.patch(
        'orbit_pypeline.lib.avscan.scanners.datManager.getDownloadFolderPath',
        return_value="/tmp/cache/tmp"
    )
    pathExists = mocker.patch(
        'os.path.exists',
        return_value=False
    )
    makeDirs = mocker.patch(
        'os.makedirs',
        return_value=True
    )
    resolveCacheFolder()
    getCacheFolderPath.assert_called_once()
    getDownloadFolderPath.assert_called_once()
    pathExists.assert_has_calls([mocker.call("/tmp/cache"), mocker.call("/tmp/cache/tmp")])
    makeDirs.assert_has_calls([mocker.call("/tmp/cache"), mocker.call("/tmp/cache/tmp")])


def test_extract_dat_to_temp(monkeypatch, mocker):
    mktemp = mocker.patch(
        'tempfile.mkdtemp',
        return_value="/tmp/dummy12345"
    )
    mock_zip = mocker.MagicMock()
    zipfile = mocker.patch(
        'zipfile.ZipFile',
        return_value=mock_zip
    )
    assert extractDatToTemp("foo.zip") == "/tmp/dummy12345"
    mktemp.assert_called_once()
    zipfile.assert_called_once_with("foo.zip", "r")


def test_get_dat_version_from_text(monkeypatch, mocker):
    assert getDatVersionFromText("some content >avvdat-1234.zip<") == "1234"


def test_delete_outdated_dats(mocker, monkeypatch):
    getCacheFolderPath = mocker.patch(
        'orbit_pypeline.lib.avscan.scanners.datManager.getCacheFolderPath',
        return_value="/tmp/cache"
    )
    listdir = mocker.patch(
        'os.listdir',
        return_value=["avvdat-1233.zip", "avvdat-1234.zip"]
    )
    getmtime = mocker.patch(
        'os.path.getmtime',
        side_effect=[909900, 909900, 999900]
    )
    pathJoin = mocker.patch(
        'os.path.join',
        side_effect=["/tmp/cache/avvdat-1233.zip","/tmp/cache/avvdat-1233.zip","/tmp/cache/avvdat-1234.zip"]
    )
    remove = mocker.patch(
        'os.remove'
    )
    assert deleteOutdatedDats() is True
    getCacheFolderPath.assert_called_once()
    remove.assert_called_once_with("/tmp/cache/avvdat-1233.zip")
    listdir.assert_called_once_with("/tmp/cache")


def test_delete_outdated_dats_already_optimized(mocker, monkeypatch):
    getCacheFolderPath = mocker.patch(
        'orbit_pypeline.lib.avscan.scanners.datManager.getCacheFolderPath',
        return_value="/tmp/cache"
    )
    listdir = mocker.patch(
        'os.listdir',
        return_value=["avvdat-1234.zip"]
    )
    getmtime = mocker.patch(
        'os.path.getmtime',
        side_effect=[909900, 909900]
    )
    pathJoin = mocker.patch(
        'os.path.join',
        side_effect=["/tmp/cache/avvdat-1233.zip","/tmp/cache/avvdat-1233.zip","/tmp/cache/avvdat-1234.zip"]
    )
    remove = mocker.patch(
        'os.remove'
    )
    assert deleteOutdatedDats() is True
    getCacheFolderPath.assert_called_once()
    remove.assert_not_called()
    getmtime.assert_not_called()
    pathJoin.assert_not_called()
    listdir.assert_called_once_with("/tmp/cache")