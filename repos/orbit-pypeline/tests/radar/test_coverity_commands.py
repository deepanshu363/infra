from orbit_pypeline.lib.radar.coverity import set_coverity_results
from tests import helpers


def test_coverity_urls(mocker):
    helpers.assert_post_url(mocker, set_coverity_results, 'coverity/coverityresults')


def test_set_coverity_results_callback(mocker):
    helpers.assert_callback(
        mocker,
        set_coverity_results,
        'orbit_pypeline.lib.radar.coverity.set_coverity_results.main',
        [
            'set-coverity-results',
            '-b', '123',
            '-z', '234',
            '-t', '345',
            '-a', '456',
            '-p', '567',
            '-d', 'Duration',
            '-u', 'URL',
            '-n', '678',
            '-o', '789',
            '-l', 'BuildTarget',
            '-m', "{'Cid': 123, 'Severity': 'sample', 'Classification': 'sample', 'Impact': 'sample', 'File': 'sample', 'Category': 'sample', 'Type': 'sample'}",
        ],
        {
            'BuildRecordId': 123,
            'FilesAnalyzed': 234,
            'TotalLOCAnalyzed': 345,
            'FunctionsAnalyzed': 456,
            'PathsAnalyzed': 567,
            'Duration': 'Duration',
            'URL': 'URL',
            'NewDefectsFound': 678,
            'OutstandingDefects': 789,
            'BuildTarget': 'BuildTarget',
            'DefectsList': [{'Cid': 123, 'Severity': 'sample', 'Classification': 'sample', 'Impact': 'sample', 'File': 'sample', 'Category': 'sample', 'Type': 'sample'}],
        }
    )
    helpers.assert_callback(
        mocker,
        set_coverity_results,
        'orbit_pypeline.lib.radar.coverity.set_coverity_results.main',
        [
            'set-coverity-results',
            '--BuildRecordId', '123',
            '--FilesAnalyzed', '234',
            '--TotalLOCAnalyzed', '345',
            '--FunctionsAnalyzed', '456',
            '--PathsAnalyzed', '567',
            '--Duration', 'Duration',
            '--URL', 'URL',
            '--NewDefectsFound', '678',
            '--OutstandingDefects', '789',
            '--BuildTarget', 'BuildTarget',
            '--DefectsList', "{'Cid': 123, 'Severity': 'sample', 'Classification': 'sample', 'Impact': 'sample', 'File': 'sample', 'Category': 'sample', 'Type': 'sample'}",
        ],
        {
            'BuildRecordId': 123,
            'FilesAnalyzed': 234,
            'TotalLOCAnalyzed': 345,
            'FunctionsAnalyzed': 456,
            'PathsAnalyzed': 567,
            'Duration': 'Duration',
            'URL': 'URL',
            'NewDefectsFound': 678,
            'OutstandingDefects': 789,
            'BuildTarget': 'BuildTarget',
            'DefectsList': [{'Cid': 123, 'Severity': 'sample', 'Classification': 'sample', 'Impact': 'sample', 'File': 'sample', 'Category': 'sample', 'Type': 'sample'}],
        }
    )
