from orbit_pypeline.lib.radar.verdir import set_verdir_results
from tests import helpers


def test_verdir_urls(mocker):
    helpers.assert_post_url(mocker, set_verdir_results, 'verdir/verdirresults')


def test_set_verdir_results_callback(mocker):
    helpers.assert_callback(
        mocker,
        set_verdir_results,
        'orbit_pypeline.lib.radar.verdir.set_verdir_results.main',
        [
            'set-verdir-results',
            '-b', '123',
            '-n', '234',
            '-a', '345',
            '-f', '456',
            '-s', 'Status',
            '-l', "{'File': 'myfile', 'Errors': ['error1', 'error2']}",
        ],
        {
            'BuildRecordID': 123,
            'BuildNumber': 234,
            'FilesAnalyzed': 345,
            'FailureCount': 456,
            'Status': 'Status',
            'FailureList': [{'File': 'myfile', 'Errors': ['error1', 'error2']}],
        }
    )
    helpers.assert_callback(
        mocker,
        set_verdir_results,
        'orbit_pypeline.lib.radar.verdir.set_verdir_results.main',
        [
            'set-verdir-results',
            '--BuildRecordID', '123',
            '--BuildNumber', '234',
            '--FilesAnalyzed', '345',
            '--FailureCount', '456',
            '--Status', 'Status',
            '--FailureList', "{'File': 'myfile', 'Errors': ['error1', 'error2']}",
        ],
        {
            'BuildRecordID': 123,
            'BuildNumber': 234,
            'FilesAnalyzed': 345,
            'FailureCount': 456,
            'Status': 'Status',
            'FailureList': [{'File': 'myfile', 'Errors': ['error1', 'error2']}],
        }
    )
