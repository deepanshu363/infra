__copyright__ = "Copyright 2026, Trellix"
__author__ = "Deepanshu_Aggarwal@Trellix.com"

from utils.logger import Log
from lib.radar.api.config import (
    post_interop_test_record_url,
    post_interop_test_suite_result_url,
    post_interop_test_record_result_url,
)
from utils.json_operation import JsonOperation


class InterOpEndpoint:
    """Radar InterOp controller endpoints.

    The InterOp controller is the reporting target for PDS Validation
    (ProTeTo) regression results -- distinct from the Test controller, which
    carries product unit/integration results fed by radar-uploader at release.
    Posting an InterOp test record attaches a validation verdict (with its
    platform / architecture / release version) to a build record, where it
    surfaces on the Radar "Interop" tab for that build.

    Multi-call protocol (mirrors radar-backend InterOpController):
        1. post_interop_test_record        -> returns {InterOpTestRecordId}
        2. post_interop_test_suite_result  -> 204 (per-suite pass/fail counts)
        3. post_interop_test_record_result -> 204 (overall verdict)
    """

    @staticmethod
    def post_interop_test_record(input_data, http_post_function):
        """Create an InterOp test record on a build and return its id.

        Args:
            input_data: dict (or JSON string) with keys BuildRecordID, TestType,
                Platform, Architecture, URL, Suites (list of
                {TestSuiteName, TotalNumberOfTests}).
            http_post_function: bound RadarApi POST helper.

        Returns:
            Response dict from the API post call; on success the parsed body
            under 'response' carries InterOpTestRecordId.
        """
        Log.info("-- post_interop_test_record() --")
        if not isinstance(input_data, dict):
            input_data = JsonOperation.get_json(input_data)
        return http_post_function(url=post_interop_test_record_url, json=input_data)

    @staticmethod
    def post_interop_test_suite_result(input_data, http_post_function):
        """Set the pass/fail counts and result for one suite in a test record.

        Args:
            input_data: dict with keys TestRecordId, TestSuiteName, Passed,
                Failed, Result.
            http_post_function: bound RadarApi POST helper.

        Returns:
            Response dict from the API post call (204 No Content on success).
        """
        Log.info("-- post_interop_test_suite_result() --")
        if not isinstance(input_data, dict):
            input_data = JsonOperation.get_json(input_data)
        return http_post_function(url=post_interop_test_suite_result_url, json=input_data)

    @staticmethod
    def post_interop_test_record_result(input_data, http_post_function):
        """Set the overall verdict for a test record.

        Args:
            input_data: dict with keys TestRecordID and TestResult
                (one of Passed, Failed, Pending).
            http_post_function: bound RadarApi POST helper.

        Returns:
            Response dict from the API post call (204 No Content on success).
        """
        Log.info("-- post_interop_test_record_result() --")
        if not isinstance(input_data, dict):
            input_data = JsonOperation.get_json(input_data)
        return http_post_function(url=post_interop_test_record_result_url, json=input_data)
