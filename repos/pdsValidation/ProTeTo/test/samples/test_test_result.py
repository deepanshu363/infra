import unittest
from utils.test_result import TestResults
from utils.logger import Log


class MyTestCase(unittest.TestCase):

    @staticmethod
    def test_test_result_class():
        Log.info("-- test_test_result_class() --")
        test_obj = TestResults()
        test_obj.set_test_suite_name("Test ProTeTo Test Results")
        test_obj.set_test_suite_id(12345)
        assert test_obj.get_test_suite_name() == "Test ProTeTo Test Results"
        test_obj.set_test_suite_status("Pass")
        assert test_obj.get_test_suite_status() == "Pass"
        test_case_id = test_obj.add_test_case("Test Case 1")
        test_obj.update_test_case_start_time(test_case_id)
        test_obj.update_test_case_status(test_case_id, "Pass")
        result = test_obj.get_test_suite_data()
        assert result.get("status") == 'Pass'
        test_case_id = test_obj.add_test_case("Test Case 2")
        test_obj.update_test_case_start_time(test_case_id)
        test_obj.update_test_case_status(test_case_id, "Fail")
        test_obj.set_test_suite_exit_message("Test Completed successfully")
        test_step_result = test_obj.get_test_cases()
        for step in test_step_result:
            (key, value), = step.items()
            if key == test_case_id:
                assert value.get("status") == 'Fail'
        assert "Fail" == test_obj.set_test_suite_status()
        result = test_obj.save_test_results(publish=True)
        for k, v in result.items():
            if k == "status":
                assert v == 'Fail'
            print("{}: {}".format(k, v))
        test_obj.update_test_case_status(test_case_id, "Pass")
        assert "Pass" == test_obj.set_test_suite_status()
        test_case_id = test_obj.add_test_case("Test Case 3")
        test_obj.update_test_case_status(test_case_id, "Fail")
        assert "Fail" == test_obj.set_test_suite_status()


if __name__ == '__main__':
    unittest.main()
