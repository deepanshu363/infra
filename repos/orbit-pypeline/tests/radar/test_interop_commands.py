from orbit_pypeline.lib.radar.interop import create_interop_test_record, \
    set_interop_test_case_result, \
    set_interop_test_record_result, \
    set_interop_test_suite_result
from tests import helpers


def test_interop_urls(mocker):
    helpers.assert_post_url(mocker, create_interop_test_record, 'interop/interoptestrecord', {})
    helpers.assert_post_url(mocker, set_interop_test_case_result, 'interop/interoptestcaseresult')
    helpers.assert_post_url(mocker, set_interop_test_record_result, 'interop/interoptestrecordresult')
    helpers.assert_post_url(mocker, set_interop_test_suite_result, 'interop/interoptestsuiteresult')


def test_create_interop_test_record_callback(mocker):
    helpers.assert_callback(
        mocker,
        create_interop_test_record,
        'orbit_pypeline.lib.radar.interop.create_interop_test_record.main',
        [
            'create-interop-test-record',
            '-b', '123',
            '-t', 'TestType',
            '-p', 'Platform',
            '-a', 'Architecture',
            '-u', 'URL',
            '-s', "{'TestSuiteName': 'mysuite', 'TotalNumberOfTests': 123}",
        ],
        {
            'BuildRecordID': 123,
            'TestType': 'TestType',
            'Platform': 'Platform',
            'Architecture': 'Architecture',
            'URL': 'URL',
            'Suites': [{'TestSuiteName': 'mysuite', 'TotalNumberOfTests': 123}],
        }
    )
    helpers.assert_callback(
        mocker,
        create_interop_test_record,
        'orbit_pypeline.lib.radar.interop.create_interop_test_record.main',
        [
            'create-interop-test-record',
            '--BuildRecordID', '123',
            '--TestType', 'TestType',
            '--Platform', 'Platform',
            '--Architecture', 'Architecture',
            '--URL', 'URL',
            '--Suites', '{"TestSuiteName": "mysuite", "TotalNumberOfTests": 123}',
        ],
        {
            'BuildRecordID': 123,
            'TestType': 'TestType',
            'Platform': 'Platform',
            'Architecture': 'Architecture',
            'URL': 'URL',
            'Suites': [{'TestSuiteName': 'mysuite', 'TotalNumberOfTests': 123}],
        }
    )


def test_set_interop_test_case_result_callback(mocker):
    helpers.assert_callback(
        mocker,
        set_interop_test_case_result,
        'orbit_pypeline.lib.radar.interop.set_interop_test_case_result.main',
        [
            'set-interop-test-case-result',
            '-t', '123',
            '-s', 'TestSuiteName',
            '-c', 'Passed',
        ],
        {
            'TestRecordId': 123,
            'TestSuiteName': 'TestSuiteName',
            'TestCaseResult': 'Passed',
        }
    )
    helpers.assert_callback(
        mocker,
        set_interop_test_case_result,
        'orbit_pypeline.lib.radar.interop.set_interop_test_case_result.main',
        [
            'set-interop-test-case-result',
            '--TestRecordId', '123',
            '--TestSuiteName', 'TestSuiteName',
            '--TestCaseResult', 'Passed',
        ],
        {
            'TestRecordId': 123,
            'TestSuiteName': 'TestSuiteName',
            'TestCaseResult': 'Passed',
        }
    )


def test_set_interop_test_record_result_callback(mocker):
    helpers.assert_callback(
        mocker,
        set_interop_test_record_result,
        'orbit_pypeline.lib.radar.interop.set_interop_test_record_result.main',
        [
            'set-interop-test-record-result',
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
        set_interop_test_record_result,
        'orbit_pypeline.lib.radar.interop.set_interop_test_record_result.main',
        [
            'set-interop-test-record-result',
            '--TestRecordID', '123',
            '--TestResult', 'Passed',
        ],
        {
            'TestRecordID': 123,
            'TestResult': 'Passed',
        }
    )



def test_set_interop_test_suite_result_callback(mocker):
    helpers.assert_callback(
        mocker,
        set_interop_test_suite_result,
        'orbit_pypeline.lib.radar.interop.set_interop_test_suite_result.main',
        [
            'set-interop-test-suite-result',
            '-t', '123',
            '-s', 'TestSuiteName',
            '-p', '234',
            '-f', '345',
            '-r', 'Passed',
        ],
        {
            'TestRecordID': 123,
            'TestSuiteName': 'TestSuiteName',
            'Passed': 234,
            'Failed': 345,
            'Result': 'Passed',
        }
    )
    helpers.assert_callback(
        mocker,
        set_interop_test_suite_result,
        'orbit_pypeline.lib.radar.interop.set_interop_test_suite_result.main',
        [
            'set-interop-test-suite-result',
            '--TestRecordID', '123',
            '--TestSuiteName', 'TestSuiteName',
            '--Passed', '234',
            '--Failed', '345',
            '--Result', 'Passed',
        ],
        {
            'TestRecordID': 123,
            'TestSuiteName': 'TestSuiteName',
            'Passed': 234,
            'Failed': 345,
            'Result': 'Passed',
        }
    )
