from orbit_pypeline.lib.radar.protex import set_protex_results
from tests import helpers


def test_protex_urls(mocker):
    helpers.assert_post_url(mocker, set_protex_results, 'protex/protexresults')


def test_set_protex_results_callback(mocker):
    helpers.assert_callback(
        mocker,
        set_protex_results,
        'orbit_pypeline.lib.radar.protex.set_protex_results.main',
        [
            'set-protex-results',
            '-b', '123',
            '-a', '234',
            '-s', '345',
            '-p', '456',
            '-n', '567',
            '-i', 'ProjectID',
            '-u', 'URL',
            '-r', 'RepoScanned',
            '-d', '678',
            '-t', '789',
            '-l', '890',
            '-e', '901',
            '-v', '012',
        ],
        {
            'BuildRecordID': 123,
            'FilesAnalyzed': 234,
            'FilesSkipped': 345,
            'PendingID': 456,
            'NoDiscoveries': 567,
            'ProjectID': 'ProjectID',
            'URL': 'URL',
            'RepoScanned': 'RepoScanned',
            'DiscoveredComponents': 678,
            'TotalComponents': 789,
            'TotalLicenses': 890,
            'PendingReview': 901,
            'LicenseViolations': 12,
        }
    )
    helpers.assert_callback(
        mocker,
        set_protex_results,
        'orbit_pypeline.lib.radar.protex.set_protex_results.main',
        [
            'set-protex-results',
            '--BuildRecordID', '123',
            '--FilesAnalyzed', '234',
            '--FilesSkipped', '345',
            '--PendingID', '456',
            '--NoDiscoveries', '567',
            '--ProjectID', 'ProjectID',
            '--URL', 'URL',
            '--RepoScanned', 'RepoScanned',
            '--DiscoveredComponents', '678',
            '--TotalComponents', '789',
            '--TotalLicenses', '890',
            '--PendingReview', '901',
            '--LicenseViolations', '012',
        ],
        {
            'BuildRecordID': 123,
            'FilesAnalyzed': 234,
            'FilesSkipped': 345,
            'PendingID': 456,
            'NoDiscoveries': 567,
            'ProjectID': 'ProjectID',
            'URL': 'URL',
            'RepoScanned': 'RepoScanned',
            'DiscoveredComponents': 678,
            'TotalComponents': 789,
            'TotalLicenses': 890,
            'PendingReview': 901,
            'LicenseViolations': 12,
        }
    )
