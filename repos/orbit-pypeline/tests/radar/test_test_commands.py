from orbit_pypeline.lib.radar.test import create_test_record, \
    set_test_case_result, \
    set_test_record_result
from tests import helpers


def test_urls(mocker):
    helpers.assert_post_url(mocker, create_test_record, 'test/testrecord', {})
    helpers.assert_post_url(mocker, set_test_case_result, 'test/testcaseresult')
    helpers.assert_post_url(mocker, set_test_record_result, 'test/testrecordresult')


def test_create_test_record_callback(mocker):
    helpers.assert_callback(
        mocker,
        create_test_record,
        'orbit_pypeline.lib.radar.test.create_test_record.main',
        [
            'create-test-record',
            '-b', '123',
            '-t', 'TestType',
            '-p', 'Platform',
            '-a', 'Architecture',
            # '-u', 'http://example.com',
            # '-r', 'Passed',
            '-s', "{'TestSuiteName': 'mysuite', 'TotalNumberOfTests': 123}",
        ],
        {
            'BuildRecordID': 123,
            'TestType': 'TestType',
            'Platform': 'Platform',
            'Architecture': 'Architecture',
            'URL': None,
            'Result': None,
            'Suites': [{'TestSuiteName': 'mysuite', 'TotalNumberOfTests': 123}],
        }
    )
    helpers.assert_callback(
        mocker,
        create_test_record,
        'orbit_pypeline.lib.radar.test.create_test_record.main',
        [
            'create-test-record',
            '-b', '123',
            '-t', 'TestType',
            '-p', 'Platform',
            '-a', 'Architecture',
            '-u', 'http://example.com',
            '-r', 'Passed',
            '-s', "{'TestSuiteName': 'mysuite', 'TotalNumberOfTests': 123}",
        ],
        {
            'BuildRecordID': 123,
            'TestType': 'TestType',
            'Platform': 'Platform',
            'Architecture': 'Architecture',
            'URL': 'http://example.com',
            'Result': 'Passed',
            'Suites': [{'TestSuiteName': 'mysuite', 'TotalNumberOfTests': 123}],
        }
    )
    helpers.assert_callback(
        mocker,
        create_test_record,
        'orbit_pypeline.lib.radar.test.create_test_record.main',
        [
            'create-test-record',
            '--BuildRecordID', '123',
            '--TestType', 'TestType',
            '--Platform', 'Platform',
            '--Architecture', 'Architecture',
            '--URL', 'URL',
            '--Result', 'Passed',
            '--Suites', '{"TestSuiteName": "mysuite", "TotalNumberOfTests": 123}',
        ],
        {
            'BuildRecordID': 123,
            'TestType': 'TestType',
            'Platform': 'Platform',
            'Architecture': 'Architecture',
            'URL': 'URL',
            'Result': 'Passed',
            'Suites': [{'TestSuiteName': 'mysuite', 'TotalNumberOfTests': 123}],
        }
    )


def test_set_test_case_result_callback(mocker):
    helpers.assert_callback(
        mocker,
        set_test_case_result,
        'orbit_pypeline.lib.radar.test.set_test_case_result.main',
        [
            'set-test-case-result',
            '-t', '123',
            '-s', 'TestSuiteName',
            '-n', 'TestCaseName',
            '-c', 'Passed',
        ],
        {
            'TestRecordId': 123,
            'TestSuiteName': 'TestSuiteName',
            'TestCaseName': 'TestCaseName',
            'TestCaseResult': 'Passed',
        }
    )
    helpers.assert_callback(
        mocker,
        set_test_case_result,
        'orbit_pypeline.lib.radar.test.set_test_case_result.main',
        [
            'set-test-case-result',
            '--TestRecordId', '123',
            '--TestSuiteName', 'TestSuiteName',
            '--TestCaseName', 'TestCaseName',
            '--TestCaseResult', 'Passed',
        ],
        {
            'TestRecordId': 123,
            'TestSuiteName': 'TestSuiteName',
            'TestCaseName': 'TestCaseName',
            'TestCaseResult': 'Passed',
        }
    )


def test_set_test_record_result_callback(mocker):
    helpers.assert_callback(
        mocker,
        set_test_record_result,
        'orbit_pypeline.lib.radar.test.set_test_record_result.main',
        [
            'set-test-record-result',
            '-t', '123',
            '-r', 'Passed',
        ],
        {
            'TestRecordID': 123,
            'TestResult': 'Passed',
        }
    )
    helpers.assert_callback(
        mocker,
        set_test_record_result,
        'orbit_pypeline.lib.radar.test.set_test_record_result.main',
        [
            'set-test-record-result',
            '--TestRecordID', '123',
            '--TestResult', 'Passed',
        ],
        {
            'TestRecordID': 123,
            'TestResult': 'Passed',
        }
    )
