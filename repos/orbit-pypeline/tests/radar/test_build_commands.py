from orbit_pypeline.lib.radar.build import create_build, \
    set_artifactory_url, \
    set_build_log, \
    set_build_milestone, \
    set_build_step, \
    set_node, \
    set_retain_build_permanently, \
    set_update_build_trend_report_milestone, \
    set_update_whitelist_status, \
    set_antivirus_dat_ver, \
    set_avscan_status, \
    set_build_record, \
    set_build_result
import pytest
from tests import helpers


def test_urls(mocker):
    helpers.assert_post_url(mocker, set_build_log, 'build/buildlog')
    helpers.assert_post_url(mocker, set_build_milestone, 'build/buildmilestone')
    helpers.assert_post_url(mocker, set_build_step, 'build/buildstep')
    helpers.assert_post_url(mocker, set_node, 'build/node')
    helpers.assert_post_url(mocker, set_retain_build_permanently, 'build/retainbuildpermanently')
    helpers.assert_post_url(mocker, set_update_build_trend_report_milestone, 'build/updatebuildtrendreportmilestone')
    helpers.assert_post_url(mocker, set_update_whitelist_status, 'build/updatewhiteliststatus')
    helpers.assert_post_url(mocker, set_antivirus_dat_ver, 'build/antivirusdatver')
    helpers.assert_post_url(mocker, set_avscan_status, 'build/avscanstatus')
    helpers.assert_post_url(mocker, set_build_record, 'build/buildrecord')
    helpers.assert_post_url(mocker, set_build_result, 'build/buildresult')
    helpers.assert_post_url(mocker, set_artifactory_url, 'build/artifactoryurl')


def test_set_build_milestone_callback(mocker):
    helpers.assert_callback(
        mocker,
        set_build_milestone,
        'orbit_pypeline.lib.radar.build.set_build_milestone.main',
        [
            'set-build-milestone',
            '-b', '123',
            '-m', "test",
            '-c', "comment",
            '-t'
        ],
        {
            'BuildRecordId': 123,
            'BuildMilestone': "test",
            'Comment': "comment",
            'TagGithub': True
        }
    )
    helpers.assert_callback(
        mocker,
        set_build_milestone,
        'orbit_pypeline.lib.radar.build.set_build_milestone.main',
        [
            'set-build-milestone',
            '--BuildRecordId', "123",
            '--BuildMilestone', "test",
            '--Comment', "comment"
        ],
        {
            'BuildRecordId': 123,
            'BuildMilestone': "test",
            'Comment': "comment",
            'TagGithub': False
        }
    )
    helpers.assert_callback(
        mocker,
        set_build_milestone,
        'orbit_pypeline.lib.radar.build.set_build_milestone.main',
        [
            'set-build-milestone',
            '--BuildRecordId', "123",
            '--BuildMilestone', "test"
        ],
        {
            'BuildRecordId': 123,
            'BuildMilestone': "test",
            'Comment': None,
            'TagGithub': False
        }
    )


def test_set_build_step_callback(mocker):
    helpers.assert_callback(
        mocker,
        set_build_step,
        'orbit_pypeline.lib.radar.build.set_build_step.main',
        [
            'set-build-step',
            '-b', '123',
            '-n', "test",
            '-r', "comment"
        ],
        {
            'BuildRecordID': 123,
            'StepName': "test",
            'StepResult': "comment"
        }
    )
    helpers.assert_callback(
        mocker,
        set_build_step,
        'orbit_pypeline.lib.radar.build.set_build_step.main',
        [
            'set-build-step',
            '--BuildRecordID', '123',
            '--StepName', "test",
            '--StepResult', "comment"
        ],
        {
            'BuildRecordID': 123,
            'StepName': "test",
            'StepResult': "comment"
        }
    )


def test_set_node_callback(mocker):
    helpers.assert_callback(
        mocker,
        set_node,
        'orbit_pypeline.lib.radar.build.set_node.main',
        [
            'set-node',
            '-b', '123',
            '-n', "test",
        ],
        {
            'BuildRecordId': 123,
            'NodeName': "test"
        }
    )
    helpers.assert_callback(
        mocker,
        set_node,
        'orbit_pypeline.lib.radar.build.set_node.main',
        [
            'set-node',
            '--BuildRecordId', '123',
            '--NodeName', "test",
        ],
        {
            'BuildRecordId': 123,
            'NodeName': "test"
        }
    )


def test_set_retain_build_permanently_callback(mocker):
    helpers.assert_callback(
        mocker,
        set_retain_build_permanently,
        'orbit_pypeline.lib.radar.build.set_retain_build_permanently.main',
        [
            'set-retain-build-permanently',
            '-b', '123'
        ],
        {
            'BuildRecordID': 123
        }
    )
    helpers.assert_callback(
        mocker,
        set_retain_build_permanently,
        'orbit_pypeline.lib.radar.build.set_retain_build_permanently.main',
        [
            'set-retain-build-permanently',
            '--BuildRecordID', '123'
        ],
        {
            'BuildRecordID': 123
        }
    )


def test_set_update_build_trend_report_milestone_callback(mocker):
    helpers.assert_callback(
        mocker,
        set_update_build_trend_report_milestone,
        'orbit_pypeline.lib.radar.build.set_update_build_trend_report_milestone.main',
        [
            'set-update-build-trend-report-milestone',
            '-i', '123',
            '-m', "Milestone"
        ],
        {
            'Id': 123,
            'Milestone': "Milestone"
        }
    )
    helpers.assert_callback(
        mocker,
        set_update_build_trend_report_milestone,
        'orbit_pypeline.lib.radar.build.set_update_build_trend_report_milestone.main',
        [
            'set-update-build-trend-report-milestone',
            '--Id', '123',
            '--Milestone', "Milestone"
        ],
        {
            'Id': 123,
            'Milestone': "Milestone"
        }
    )


def test_set_update_whitelist_status_callback(mocker):
    helpers.assert_callback(
        mocker,
        set_update_whitelist_status,
        'orbit_pypeline.lib.radar.build.set_update_whitelist_status.main',
        [
            'set-update-whitelist-status',
            '-s', "Successful",
            '-b', '123'
        ],
        {
            'WhitelistingStatus': "Successful",
            'BuildRecordID': 123
        }
    )
    helpers.assert_callback(
        mocker,
        set_update_whitelist_status,
        'orbit_pypeline.lib.radar.build.set_update_whitelist_status.main',
        [
            'set-update-whitelist-status',
            '--WhitelistingStatus', "Successful",
            '--BuildRecordID', '123'
        ],
        {
            'WhitelistingStatus': "Successful",
            'BuildRecordID': 123
        }
    )


def test_set_antivirus_dat_ver_callback(mocker):
    helpers.assert_callback(
        mocker,
        set_antivirus_dat_ver,
        'orbit_pypeline.lib.radar.build.set_antivirus_dat_ver.main',
        [
            'set-antivirus-dat-ver',
            '-i', '123',
            '-v', "123"
        ],
        {
            'NodeId': 123,
            'AntiVirusDatVer': "123"
        }
    )
    helpers.assert_callback(
        mocker,
        set_antivirus_dat_ver,
        'orbit_pypeline.lib.radar.build.set_antivirus_dat_ver.main',
        [
            'set-antivirus-dat-ver',
            '--NodeId', '123',
            '--AntiVirusDatVer', "123"
        ],
        {
            'NodeId': 123,
            'AntiVirusDatVer': "123"
        }
    )


def test_set_avscan_status_callback(mocker):
    helpers.assert_callback(
        mocker,
        set_avscan_status,
        'orbit_pypeline.lib.radar.build.set_avscan_status.main',
        [
            'set-avscan-status',
            '-i', '123',
            '-s', "Pass"
        ],
        {
            'NodeId': 123,
            'Status': "Pass"
        }
    )
    helpers.assert_callback(
        mocker,
        set_avscan_status,
        'orbit_pypeline.lib.radar.build.set_avscan_status.main',
        [
            'set-avscan-status',
            '--NodeId', '123',
            '--Status', "Pass"
        ],
        {
            'NodeId': 123,
            'Status': "Pass"
        }
    )


def test_set_build_record_callback(mocker):
    helpers.assert_callback(
        mocker,
        set_build_record,
        'orbit_pypeline.lib.radar.build.set_build_record.main',
        [
            'set-build-record',
            '-j', "test",
            '-n', '123',
            '-p', "test",
            '-c', "test",
            '-v', "test",
            '-b', "test",
            '-m', "test",
            '-u', "test",
            '-s', "test",
            '-o', "test",
            '-y', "test",
            '-k', "test",
            '-r', "test",
            '-t', "test",
            '-a', "test",
            '-q', "test",
            '-x', "test",
            '-w', "test",
            '-i', "test",
            '-f', "test",
            '-g', "1234-5678"
        ],
        {
            'BuildSystemJobName': "test",
            'BuildSystemNumber': 123,
            'Product': "test",
            'Component': "test",
            'ComponentVersion': "test",
            'Branch': "test",
            'BuildMilestone': "test",
            'URL': "test",
            'Solution': "test",
            'SolutionVersion': "test",
            'ProductVersion': "test",
            'KickOffComment': "test",
            'UserInfo': "test",
            'Type': "test",
            'BugTrackingProjectName': "test",
            'BugTrackingProjectVersion': "test",
            'BugTrackingComponents': "test",
            'PackageToBuildNumber': "test",
            'PackageToLatestBuildMilestone': "test",
            'PackageType': "test",
            'GUID': "1234-5678"
        }
    )
    helpers.assert_callback(
        mocker,
        set_build_record,
        'orbit_pypeline.lib.radar.build.set_build_record.main',
        [
            'set-build-record',
            '--BuildSystemJobName', "test",
            '--BuildSystemNumber', '123',
            '--Product', "test",
            '--Component', "test",
            '--ComponentVersion', "test",
            '--Branch', "test",
            '--BuildMilestone', "test",
            '--URL', "test",
            '--Solution', "test",
            '--SolutionVersion', "test",
            '--ProductVersion', "test",
            '--KickOffComment', "test",
            '--UserInfo', "test",
            '--Type', "test",
            '--BugTrackingProjectName', "test",
            '--BugTrackingProjectVersion', "test",
            '--BugTrackingComponents', "test",
            '--PackageToBuildNumber', "test",
            '--PackageToLatestBuildMilestone', "test",
            '--PackageType', "test",
            '--GUID', "1234-5678"
        ],
        {
            'BuildSystemJobName': "test",
            'BuildSystemNumber': 123,
            'Product': "test",
            'Component': "test",
            'ComponentVersion': "test",
            'Branch': "test",
            'BuildMilestone': "test",
            'URL': "test",
            'Solution': "test",
            'SolutionVersion': "test",
            'ProductVersion': "test",
            'KickOffComment': "test",
            'UserInfo': "test",
            'Type': "test",
            'BugTrackingProjectName': "test",
            'BugTrackingProjectVersion': "test",
            'BugTrackingComponents': "test",
            'PackageToBuildNumber': "test",
            'PackageToLatestBuildMilestone': "test",
            'PackageType': "test",
            'GUID': "1234-5678"
        }
    )
    helpers.assert_callback(
        mocker,
        set_build_record,
        'orbit_pypeline.lib.radar.build.set_build_record.main',
        [
            'set-build-record',
            '-j', "test",
            '-n', '123',
            '-p', "test",
            '-c', "test",
            '-v', "test",
            '-b', "test",
            '-m', "test",
            '-u', "test",
            '-s', "test",
            '-o', "test",
            '-y', "test"
        ],
        {
            'BuildSystemJobName': "test",
            'BuildSystemNumber': 123,
            'Product': "test",
            'Component': "test",
            'ComponentVersion': "test",
            'Branch': "test",
            'BuildMilestone': "test",
            'URL': "test",
            'Solution': "test",
            'SolutionVersion': "test",
            'ProductVersion':  "test",
            'KickOffComment': None,
            'UserInfo': None,
            'Type': None,
            'BugTrackingProjectName': None,
            'BugTrackingProjectVersion': None,
            'BugTrackingComponents': None,
            'PackageToBuildNumber': None,
            'PackageToLatestBuildMilestone': None,
            'PackageType': None,
            'GUID': None
        }
    )


def test_set_build_record_without_parameters(mocker):
    request_mock = mocker.patch('orbit_pypeline.lib.radar.common.request.post')
    stdin_mock = mocker.patch('orbit_pypeline.lib.radar.common.stdin.get')
    stdin_mock.return_value.isatty.return_value = True
    payload = { 'FOO': 'BAR' }
    set_build_record.main(payload)
    request_mock.assert_called_once_with('build/buildrecord', payload)


def test_set_build_record_with_parameters_empty_string(mocker):
    request_mock = mocker.patch('orbit_pypeline.lib.radar.common.request.post')
    stdin_mock = mocker.patch('orbit_pypeline.lib.radar.common.stdin.get')
    stdin_mock.return_value.isatty.return_value = False
    stdin_mock.return_value.readlines.return_value = ['']
    payload = { 'FOO': 'BAR' }
    set_build_record.main(payload)
    request_mock.assert_called_once_with('build/buildrecord', payload)


def test_set_build_record_with_parameters(mocker):
    request_mock = mocker.patch('orbit_pypeline.lib.radar.common.request.post')
    stdin_mock = mocker.patch('orbit_pypeline.lib.radar.common.stdin.get')
    stdin_mock.return_value.isatty.return_value = False
    stdin_mock.return_value.readlines.return_value = ['{"PARAM_NAME":"DUMMY_VALUE"}']
    set_build_record.main({ 'FOO': 'BAR' })
    request_mock.assert_called_once_with('build/buildrecord', { 'FOO': 'BAR', 'Parameters': {"PARAM_NAME":"DUMMY_VALUE"} })


def test_set_build_record_with_exception_parsing_parameters(mocker):
    with pytest.raises(Exception) as e_info:
        stdin_mock = mocker.patch('orbit_pypeline.lib.radar.common.stdin.get')
        stdin_mock.return_value.isatty.return_value = False
        stdin_mock.return_value.readlines.return_value = ['INVALID']
        set_build_record.main({ 'FOO': 'BAR' })
    assert str(e_info.value) == 'Failed to parse build parameters as JSON from STDIN'


def test_set_build_result_callback(mocker):
    helpers.assert_callback(
        mocker,
        set_build_result,
        'orbit_pypeline.lib.radar.build.set_build_result.main',
        [
            'set-build-result',
            '-b', '123',
            '-r', "Pass",
            '-c', "comment"
        ],
        {
            'BuildRecordId': 123,
            'BuildResult': "Pass",
            'BuildComment': "comment"
        }
    )
    helpers.assert_callback(
        mocker,
        set_build_result,
        'orbit_pypeline.lib.radar.build.set_build_result.main',
        [
            'set-build-result',
            '--BuildRecordId', '123',
            '--BuildResult', "Pass",
            '--BuildComment', "comment"
        ],
        {
            'BuildRecordId': 123,
            'BuildResult': "Pass",
            'BuildComment': "comment"
        }
    )
    helpers.assert_callback(
        mocker,
        set_build_result,
        'orbit_pypeline.lib.radar.build.set_build_result.main',
        [
            'set-build-result',
            '--BuildRecordId', '123',
            '--BuildResult', "Pass"
        ],
        {
            'BuildRecordId': 123,
            'BuildResult': "Pass",
            'BuildComment': None
        }
    )


def test_set_artifactory_url_callback(mocker):
    helpers.assert_callback(
        mocker,
        set_artifactory_url,
        'orbit_pypeline.lib.radar.build.set_artifactory_url.main',
        [
            'set-artifactory-url',
            '-b', '123',
            '-s', "test",
            '-r', "test",
            '-u', "test",
            '-a', "test"
        ],
        {
            'BuildRecordID': 123,
            'ArtifactoryServer': "test",
            'ArtifactsRoot': "test",
            'ArtifactoryURL': "test",
            'ArtifactoryBuildURL': "test"
        }
    )
    helpers.assert_callback(
        mocker,
        set_artifactory_url,
        'orbit_pypeline.lib.radar.build.set_artifactory_url.main',
        [
            'set-artifactory-url',
            '--BuildRecordID', '123',
            '--ArtifactoryServer', "test",
            '--ArtifactsRoot', "test",
            '--ArtifactoryURL', "test",
            '--ArtifactoryBuildURL', "test"
        ],
        {
            'BuildRecordID': 123,
            'ArtifactoryServer': "test",
            'ArtifactsRoot': "test",
            'ArtifactoryURL': "test",
            'ArtifactoryBuildURL': "test"
        }
    )


def test_set_build_log_callback(mocker):
    helpers.assert_callback(
        mocker,
        set_build_log,
        'orbit_pypeline.lib.radar.build.set_build_log.main',
        [
            'set-build-log',
            '-b', '123',
            '-m', "{'Level': 'test', 'Type': 'test1', 'Message': 'test2', 'Service': 'test3'}"
        ],
        {
            'BuildRecordId': 123,
            'Messages': [{'Level': 'test', 'Type': 'test1', 'Message': 'test2', 'Service': 'test3'}]
        }
    )
    helpers.assert_callback(
        mocker,
        set_build_log,
        'orbit_pypeline.lib.radar.build.set_build_log.main',
        [
            'set-build-log',
            '-b', '123',
            '-m', "{'Level': 'test', 'Type': 'test1', 'Message': 'test2', 'Stage': 'test3', 'Service': 'test4'}"
        ],
        {
            'BuildRecordId': 123,
            'Messages': [{'Level': 'test', 'Type': 'test1', 'Message': 'test2', 'Stage': 'test3', 'Service': 'test4'}]
        }
    )
    helpers.assert_callback(
        mocker,
        set_build_log,
        'orbit_pypeline.lib.radar.build.set_build_log.main',
        [
            'set-build-log',
            '--BuildRecordId', '123',
            '--Messages', "{'Level': 'test', 'Type': 'test1', 'Message': 'test2', 'Stage': 'test3', 'Service': 'test4'}"
        ],
        {
            'BuildRecordId': 123,
            'Messages': [{'Level': 'test', 'Type': 'test1', 'Message': 'test2', 'Stage': 'test3', 'Service': 'test4'}]
        }
    )

def test_create_build_callback(mocker):
    helpers.assert_callback(
        mocker,
        create_build,
        'orbit_pypeline.lib.radar.build.create_build.main',
        [
            'create-build',
            '-p', 'ProductTest',
            '-c', 'ComponentTest',
            '-v', '1.0.0',
            '-n', '30',
            '-z', '2',
            '-b', 'development',
            '-m', 'BUILD PASSED',
            '-y', "{'BuildMilestone': 'QUEUED', 'Comment':'Queueing build', 'Timestamp':'2021-12-31T00:15:36.0000000-00:00', 'Username':'jdoe'}",
            '-y', "{'BuildMilestone': 'BUILD PASSED', 'Comment':'The build passed', 'Timestamp':'2021-12-31T00:15:45.0000000-00:00', 'Username':'jdoe'}",
            '-u', 'http://url',
            '-r', 'SUCCESSFUL',
            '-t', 'Default',
            '-s', 'Orbit',
            '-k', '1.0.0',
            '-o', 'true',
            '-i', '123',
            '-a', "{'ArtifactoryServer': 'https://artifactory.trellix.com/artifactory/','ArtifactoryURL': 'https://artifactory.trellix.com/artifactory/RADAR_BACKEND-local/Radar_Backend_1.0.0/6/','ArtifactoryBuildURL': 'https://artifactory.trellix.com/artifactory/webapp/#/builds/Radar_Backend_1.0.0/6','ArtifactsRoot': 'RADAR_BACKEND-local/Radar_Backend_1.0.0/b6/'}",
            '-f', "{'Server': 'testserver', 'RelativePath':'testpath'}"
        ],
        {
            'ProductName': 'ProductTest',
            'ComponentName': 'ComponentTest',
            'ComponentVersion': '1.0.0',
            'BuildNumber': 30,
            'PackageNumber': 2,
            'Branch': 'development',
            'BuildMilestone': 'BUILD PASSED',
            'BuildMilestoneHistory': [{'BuildMilestone': 'QUEUED', 'Comment':'Queueing build', 'Timestamp':'2021-12-31T00:15:36.0000000-00:00', 'Username':'jdoe'},{'BuildMilestone': 'BUILD PASSED', 'Comment':'The build passed', 'Timestamp':'2021-12-31T00:15:45.0000000-00:00', 'Username':'jdoe'}],
            'BuildUrl': 'http://url',
            'BuildResult': 'SUCCESSFUL',
            'Type': 'Default',
            'BuildSystemName': 'Orbit',
            'BuildSystemVersion': '1.0.0',
            'BomLocked': True,
            'OriginalIdentifier': 123,
            'BuildArtifactArtifactory': {'ArtifactoryServer': 'https://artifactory.trellix.com/artifactory/','ArtifactoryURL': 'https://artifactory.trellix.com/artifactory/RADAR_BACKEND-local/Radar_Backend_1.0.0/6/','ArtifactoryBuildURL': 'https://artifactory.trellix.com/artifactory/webapp/#/builds/Radar_Backend_1.0.0/6','ArtifactsRoot': 'RADAR_BACKEND-local/Radar_Backend_1.0.0/b6/'},
            'BuildArtifactFileshare': {'Server': 'testserver', 'RelativePath':'testpath'}
        }
    )
