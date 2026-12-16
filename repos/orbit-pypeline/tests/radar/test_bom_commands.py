from orbit_pypeline.lib.radar.bom import add_code_export, \
    add_ecm_dependency, \
    add_orbit_dependency, \
    add_symbol_transaction, \
    create_bom, \
    lock_bom, \
    set_agent, \
    set_av_dat_version, \
    set_ecm_mock_master_record
from tests import helpers


def test_bom_urls(mocker):
    helpers.assert_post_url(mocker, add_code_export, 'bom/codeexport')
    helpers.assert_post_url(mocker, add_ecm_dependency, 'bom/ecmdependency')
    helpers.assert_post_url(mocker, add_orbit_dependency, 'bom/orbitdependency')
    helpers.assert_post_url(mocker, add_symbol_transaction, 'bom/symboltransaction')
    helpers.assert_post_url(mocker, create_bom, 'bom/bom')
    helpers.assert_post_url(mocker, lock_bom, 'bom/lockbom')
    helpers.assert_post_url(mocker, set_agent, 'bom/agent', {'AgentId': [ 1, 2, 3]})
    helpers.assert_post_url(mocker, set_av_dat_version, 'bom/antivirusdatver')
    helpers.assert_post_url(mocker, set_ecm_mock_master_record, 'bom/ecmmockmasterrecord')


def test_bom_code_export_callback(mocker):
    helpers.assert_callback(
        mocker,
        add_code_export,
        'orbit_pypeline.lib.radar.bom.add_code_export.main',
        [
            'add-code-export',
            '-b', '123',
            '-t', 'BomType',
            '-s', 'ScmType',
            '-v', 'ScmVersion',
            '-p', 'ScmProtocol',
            '-r', 'ScmServer',
            '-a', 'ScmPath',
            '-c', 'ScmCommit',
            '-d', 'Credential',
            '-o', '234',
        ],
        {
            'BuildRecordId': 123,
            'BomType': 'BomType',
            'ScmType': 'ScmType',
            'ScmVersion': 'ScmVersion',
            'ScmProtocol': 'ScmProtocol',
            'ScmServer': 'ScmServer',
            'ScmPath': 'ScmPath',
            'ScmCommit': 'ScmCommit',
            'Credential': 'Credential',
            'ScmOrder': 234,
        }
    )
    helpers.assert_callback(
        mocker,
        add_code_export,
        'orbit_pypeline.lib.radar.bom.add_code_export.main',
        [
            'add-code-export',
            '--BuildRecordId', '123',
            '--BomType', 'BomType',
            '--ScmType', 'ScmType',
            '--ScmVersion', 'ScmVersion',
            '--ScmProtocol', 'ScmProtocol',
            '--ScmServer', 'ScmServer',
            '--ScmPath', 'ScmPath',
            '--ScmCommit', 'ScmCommit',
            '--Credential', 'Credential',
            '--ScmOrder', '234',
        ],
        {
            'BuildRecordId': 123,
            'BomType': 'BomType',
            'ScmType': 'ScmType',
            'ScmVersion': 'ScmVersion',
            'ScmProtocol': 'ScmProtocol',
            'ScmServer': 'ScmServer',
            'ScmPath': 'ScmPath',
            'ScmCommit': 'ScmCommit',
            'Credential': 'Credential',
            'ScmOrder': 234,
        }
    )


def test_bom_ecm_dependency_callback(mocker):
    helpers.assert_callback(
        mocker,
        add_ecm_dependency,
        'orbit_pypeline.lib.radar.bom.add_ecm_dependency.main',
        [
            'add-ecm-dependency',
            '-b', '123',
            '-t', 'BomType',
            '-m', 'EcmMasterId',
            '-p', 'EcmProjectName',
            '-n', 'EcmBuildNumber',
            '-a', 'EcmPackageNumber',
            '-v', 'EcmVersion',
            '-o', '234',
        ],
        {
            'BuildRecordId': 123,
            'BomType': 'BomType',
            'EcmMasterId': 'EcmMasterId',
            'EcmProjectName': 'EcmProjectName',
            'EcmBuildNumber': 'EcmBuildNumber',
            'EcmPackageNumber': 'EcmPackageNumber',
            'EcmVersion': 'EcmVersion',
            'ScmOrder': 234,
        }
    )
    helpers.assert_callback(
        mocker,
        add_ecm_dependency,
        'orbit_pypeline.lib.radar.bom.add_ecm_dependency.main',
        [
            'add-ecm-dependency',
            '--BuildRecordId', '123',
            '--BomType', 'BomType',
            '--EcmMasterId', 'EcmMasterId',
            '--EcmProjectName', 'EcmProjectName',
            '--EcmBuildNumber', 'EcmBuildNumber',
            '--EcmPackageNumber', 'EcmPackageNumber',
            '--EcmVersion', 'EcmVersion',
            '--ScmOrder', '234',
        ],
        {
            'BuildRecordId': 123,
            'BomType': 'BomType',
            'EcmMasterId': 'EcmMasterId',
            'EcmProjectName': 'EcmProjectName',
            'EcmBuildNumber': 'EcmBuildNumber',
            'EcmPackageNumber': 'EcmPackageNumber',
            'EcmVersion': 'EcmVersion',
            'ScmOrder': 234,
        }
    )


def test_bom_orbit_dependency_callback(mocker):
    helpers.assert_callback(
        mocker,
        add_orbit_dependency,
        'orbit_pypeline.lib.radar.bom.add_orbit_dependency.main',
        [
            'add-orbit-dependency',
            '-b', '123',
            '-t', 'BomType',
            '-d', 'DependencyBuildRecordId',
            '-o', '234',
        ],
        {
            'BuildRecordId': 123,
            'BomType': 'BomType',
            'DependencyBuildRecordId': 'DependencyBuildRecordId',
            'ScmOrder': 234,
        }
    )
    helpers.assert_callback(
        mocker,
        add_orbit_dependency,
        'orbit_pypeline.lib.radar.bom.add_orbit_dependency.main',
        [
            'add-orbit-dependency',
            '--BuildRecordId', '123',
            '--BomType', 'BomType',
            '--DependencyBuildRecordId', 'DependencyBuildRecordId',
            '--ScmOrder', '234',
        ],
        {
            'BuildRecordId': 123,
            'BomType': 'BomType',
            'DependencyBuildRecordId': 'DependencyBuildRecordId',
            'ScmOrder': 234,
        }
    )


def test_bom_symbol_transaction_callback(mocker):
    helpers.assert_callback(
        mocker,
        add_symbol_transaction,
        'orbit_pypeline.lib.radar.bom.add_symbol_transaction.main',
        [
            'add-symbol-transaction',
            '-b', '123',
            '-t', 'TransactionId',
        ],
        {
            'BuildRecordId': 123,
            'TransactionId': 'TransactionId',
        }
    )
    helpers.assert_callback(
        mocker,
        add_symbol_transaction,
        'orbit_pypeline.lib.radar.bom.add_symbol_transaction.main',
        [
            'add-symbol-transaction',
            '--BuildRecordId', '123',
            '--TransactionId', 'TransactionId',
        ],
        {
            'BuildRecordId': 123,
            'TransactionId': 'TransactionId',
        }
    )


def test_bom_create_bom_callback(mocker):
    helpers.assert_callback(
        mocker,
        create_bom,
        'orbit_pypeline.lib.radar.bom.create_bom.main',
        [
            'create-bom',
            '-b', '123',
            '-t', 'BomType',
            '-s', 'BuildSystem',
            '-v', 'BuildSystemVersion',
        ],
        {
            'BuildRecordId': 123,
            'BomType': 'BomType',
            'BuildSystem': 'BuildSystem',
            'BuildSystemVersion': 'BuildSystemVersion',
        }
    )
    helpers.assert_callback(
        mocker,
        create_bom,
        'orbit_pypeline.lib.radar.bom.create_bom.main',
        [
            'create-bom',
            '--BuildRecordId', '123',
            '--BomType', 'BomType',
            '--BuildSystem', 'BuildSystem',
            '--BuildSystemVersion', 'BuildSystemVersion',
        ],
        {
            'BuildRecordId': 123,
            'BomType': 'BomType',
            'BuildSystem': 'BuildSystem',
            'BuildSystemVersion': 'BuildSystemVersion',
        }
    )


def test_bom_lock_bom_callback(mocker):
    helpers.assert_callback(
        mocker,
        lock_bom,
        'orbit_pypeline.lib.radar.bom.lock_bom.main',
        [
            'lock-bom',
            '-b', '123',
        ],
        {
            'BuildRecordId': 123,
        }
    )
    helpers.assert_callback(
        mocker,
        lock_bom,
        'orbit_pypeline.lib.radar.bom.lock_bom.main',
        [
            'lock-bom',
            '--BuildRecordId', '123',
        ],
        {
            'BuildRecordId': 123,
        }
    )


def test_bom_agent_callback(mocker):
    helpers.assert_callback(
        mocker,
        set_agent,
        'orbit_pypeline.lib.radar.bom.set_agent.main',
        [
            'set-agent',
            '-b', '123',
            '-a', '234',
            '-a', '345',
        ],
        {
            'BuildRecordId': 123,
            'AgentId': [ 234, 345 ],
        }
    )
    helpers.assert_callback(
        mocker,
        set_agent,
        'orbit_pypeline.lib.radar.bom.set_agent.main',
        [
            'set-agent',
            '--BuildRecordId', '123',
            '--AgentId', '234',
            '--AgentId', '345',
        ],
        {
            'BuildRecordId': 123,
            'AgentId': [ 234, 345 ],
        }
    )


def test_bom_av_dat_version_callback(mocker):
    helpers.assert_callback(
        mocker,
        set_av_dat_version,
        'orbit_pypeline.lib.radar.bom.set_av_dat_version.main',
        [
            'set-av-dat-version',
            '-b', '123',
            '-v', 'AntiVirusDatVer',
        ],
        {
            'BuildRecordId': 123,
            'AntiVirusDatVer': 'AntiVirusDatVer',
        }
    )
    helpers.assert_callback(
        mocker,
        set_av_dat_version,
        'orbit_pypeline.lib.radar.bom.set_av_dat_version.main',
        [
            'set-av-dat-version',
            '--BuildRecordId', '123',
            '--AntiVirusDatVer', 'AntiVirusDatVer',
        ],
        {
            'BuildRecordId': 123,
            'AntiVirusDatVer': 'AntiVirusDatVer',
        }
    )


def test_bom_ecm_mock_master_record_callback(mocker):
    helpers.assert_callback(
        mocker,
        set_ecm_mock_master_record,
        'orbit_pypeline.lib.radar.bom.set_ecm_mock_master_record.main',
        [
            'set-ecm-mock-master-record',
            '-b', '123',
            '-r', '234',
        ],
        {
            'BuildRecordId': 123,
            'EcmMockMasterRecordId': 234,
        }
    )
    helpers.assert_callback(
        mocker,
        set_ecm_mock_master_record,
        'orbit_pypeline.lib.radar.bom.set_ecm_mock_master_record.main',
        [
            'set-ecm-mock-master-record',
            '--BuildRecordId', '123',
            '--EcmMockMasterRecordId', '234',
        ],
        {
            'BuildRecordId': 123,
            'EcmMockMasterRecordId': 234,
        }
    )

