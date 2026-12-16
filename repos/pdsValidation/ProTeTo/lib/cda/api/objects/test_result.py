__copyright__ = "Copyright 2021, McAfee"
__author__ = "balu_thomas@mcafee.com"


class TestResult:
    """
    A Class that represents the return value of getTestResults API.
    """

    def __init__(self, response):
        """

        Args:
            response (dict): The dict having the content of the response (response.text) that is returned by
             the API Service Class
        """
        self.results = []
        for result in response['Results']:
            self.results.append(Result(result))


class Result:
    """
    Class that represents Result data of a CDA test result
    """

    def __init__(self, result_dict):
        """

        Args:
            result_dict (dict): The dict with all details of a Result from the response of getTestResults API.
        """
        self.id = result_dict['ID']
        self.job_id = result_dict['jobGUID']
        self.test_suite_type = result_dict['testSuiteType']
        self.date_time = result_dict['createdOn'].replace('/', '')
        self.test_suites = []
        for test_suite in result_dict['testSuites']:
            self.test_suites.append(TestSuite(test_suite))


class TestSuite:
    """
    Class that represents Test Suite Data of a CDA Test Result
    """

    def __init__(self, test_suite_dict):
        """

        Args:
            test_suite_dict (dict): The dict with all details of a Test Suite from the response of getTestResults API.
        """
        self.id = test_suite_dict['ID']
        self.name = test_suite_dict['name']
        self.test_count = test_suite_dict['tests']
        self.failure_count = test_suite_dict['failures']
        self.error_count = test_suite_dict['errors']
        self.skip_count = test_suite_dict['skipped']
        self.time_taken = test_suite_dict['time']
        self.test_cases = []
        for test_case in test_suite_dict['testCases']:
            self.test_cases.append(TestCase(test_case))


class TestCase:
    """
    Class that represent the Test Case Data of a CDA Test Result
    """

    def __init__(self, test_case_dict):
        """

        Args:
            test_case_dict (dict): The dict with all details of a Test Case from the response of getTestResults API
        """
        self.id = test_case_dict['ID']
        self.error = test_case_dict['error']
        self.failure = test_case_dict['failure']
        self.class_name = test_case_dict['classname']
        self.name = test_case_dict['name']
        self.system_out = test_case_dict['systemOut']
        self.time_taken = test_case_dict['time']
        self.status = test_case_dict['status']
