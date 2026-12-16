__copyright__ = "Copyright 2020, McAfee"
__author__ = "shravan_bommu@mcafee.com"
import sys
import argparse
import unittest
from utils.logger import Log
from lib.cda.aasdk_api.services import AASDKApi




class AASDKJobTests(unittest.TestCase):
    POD_NUM = None

    def tearDown(self):
        Log.info("-- tearDown() --")
        self.aasdkapiobj.close()

    def test_build_done(self):
        Log.info("-- test_build_done() --")
        self.aasdkapiobj = AASDKApi(pod_num=self.POD_NUM)
        resp = self.aasdkapiobj.get_build_done()
        status = resp.get('response')
        Log.info("status:{}".format(status))
        assert(status.get('result') is False)

    def test_get_job_id(self):
        Log.info("-- test_get_job_id() --")
        self.aasdkapiobj = AASDKApi(pod_num=self.POD_NUM)
        resp = self.aasdkapiobj.get_job_id()
        Log.info("Job_Id is: {}".format(resp.get('response')))
        assert((len(resp.get('response'))) == 36)

    def test_get_log_path(self):
        Log.info("-- test_get_log_path() --")
        self.aasdkapiobj = AASDKApi(pod_num=self.POD_NUM)
        resp = self.aasdkapiobj.get_log_path()
        Log.info("Log Path is: {}".format(resp.get('response')))
        assert("C:\Automation\AASDK\logs\AASDK-Service" in resp.get('response'))

    def test_get_results_url(self):
        Log.info("-- test_get_results_url() --")
        self.aasdkapiobj = AASDKApi(pod_num=self.POD_NUM)
        resp = self.aasdkapiobj.get_results_url()
        Log.info("Results url is: {}".format(resp.get('response')))
        assert ("http://cdaappstage001.beaeng.mfeeng.org" in resp.get('response'))


    def test_get_test_wrapper(self):
        Log.info("-- test_get_test_wrapper() --")
        self.aasdkapiobj = AASDKApi(pod_num=self.POD_NUM)
        resp = self.aasdkapiobj.get_test_wrapper()
        Log.info("Test Wrapper is: {}".format(resp.get('response')))
        assert ("null" == resp.get('response'))

    def test_get_triggred_bls_id(self):
        Log.info("-- test_get_triggred_bls_id() --")
        self.aasdkapiobj = AASDKApi(pod_num=self.POD_NUM)
        resp = self.aasdkapiobj.get_triggered_bls_id()
        Log.info("Triggered BLS id : {}".format(resp.get('response')))
        assert ("null" == resp.get('response'))

    def test_get_wrappers_params(self):
        Log.info("-- test_get_wrappers_params() --")
        self.aasdkapiobj = AASDKApi(pod_num=self.POD_NUM)
        resp = self.aasdkapiobj.get_wrappers_params()
        Log.info("Wrapper params are : {}".format(resp.get('response')))
        assert (resp.get('response') == {'Key1': '1'})

    # def test_post_results(self):
    #     Log.info("-- test_post_results() --")
    #     self.aasdkapiobj = AASDKApi(pod_num=self.POD_NUM)
    #     resp = self.aasdkapiobj.post_results(data={b"Results": b"this is test data for AASDK PostResults"})
    #     Log.info("Test Result Response is: {}".format(resp.get('response')))



if __name__ == '__main__':

    if len(sys.argv) > 0:
        AASDKJobTests.POD_NUM = sys.argv.pop()

    unittest.main()
