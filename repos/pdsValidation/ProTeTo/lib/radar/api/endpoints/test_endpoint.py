__copyright__ = "Copyright 2026, Trellix"
__author__ = "Deepanshu_Aggarwal@Trellix.com"

from utils.logger import Log
from lib.radar.api.config import post_test_record_url
from utils.json_operation import JsonOperation


class TestEndpoint:
    """Radar Test controller endpoints (the build's "Test" tab).

    This is the same controller radar-uploader writes to. POST Test/TestRecord
    accepts the whole record in one call -- suites, their test cases (each
    with a result) and the overall record result -- so no follow-up calls are
    needed. Contract (radar-backend Models/Local/Test/TestRecordModel.cs):

        {
          "BuildRecordID": int,
          "TestType": str (<=100, shown as the record label in the UI),
          "Platform": str (must exist in Radar's OS-platform taxonomy),
          "Architecture": "x86" | "x64",
          "URL": str (<=1000, optional),
          "Result": "Passed" | "Failed" | "Pending" (optional),
          "Suites": [
            {"TestSuiteName": str (<=500), "TotalNumberOfTests": int,
             "TestCases": [{"TestCaseName": str (<=1000),
                            "TestCaseResult": "Passed" | "Failed" | ...}]}
          ]
        }

    Returns {TestRecordId}. radar-client counts a case as passed/failed/skipped
    when its result starts with pass/fail/skip (case-insensitive).
    """

    __test__ = False  # not a pytest test class despite the name

    @staticmethod
    def post_test_record(input_data, http_post_function):
        """Create a test record (with suites + cases) on a build record."""
        Log.info("-- post_test_record() --")
        if not isinstance(input_data, dict):
            input_data = JsonOperation.get_json(input_data)
        return http_post_function(url=post_test_record_url, json=input_data)
