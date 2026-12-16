__copyright__ = "Copyright 2022, Trellix"
__author__ = "shravan.bommu@trellix.com"

import sys
import unittest
from lib.cda.aasdk_api.services import AASDKApi
from test.app.cda.aasdk_tests.unittests.test_data import *


class AASDKPODInfoTests(unittest.TestCase):
    POD_NUM = "A7E"

    def tearDown(self):
        self.aasdkapiobj.close()

    def test_lease_details(self):
        self.aasdkapiobj = AASDKApi(pod_num=self.POD_NUM)
        print("---------------------------------------------")
        print("---------------------------------------------")
        resp = self.aasdkapiobj.get_lease_details(mvepo=False)
        print("Test: v2/PodInfo/LeaseDetails?mvepo=false")
        machines = resp.get('response').get("machines")
        for machine in machines:
            print("role:{}".format(machine.get('role')))
        print("---------------------------------------------")
        print("---------------------------------------------")

        resp = self.aasdkapiobj.get_lease_details(mvepo=True)
        print("---------------------------------------------")
        print("---------------------------------------------")
        print("Test: v2/PodInfo/LeaseDetails?mvepo=true")
        machines = resp.get('response').get("machines")
        for machine in machines:
            print("role:{}".format(machine.get('role')))
        print("---------------------------------------------")
        print("---------------------------------------------")

        resp = self.aasdkapiobj.get_lease_details()
        print("---------------------------------------------")
        print("---------------------------------------------")
        print("Test: v2/PodInfo/LeaseDetails")
        machines = resp.get('response').get("machines")
        for machine in machines:
            print("role:{}".format(machine.get('role')))
        print("---------------------------------------------")
        print("---------------------------------------------")

        resp = self.aasdkapiobj.get_machines()
        print("---------------------------------------------")
        print("---------------------------------------------")
        print("Test: v2/PodInfo/GetMachines")
        machines = resp.get('response')
        for machine in machines:
            print("role:{}".format(machine.get('role')))
        print("---------------------------------------------")
        print("---------------------------------------------")

        resp = self.aasdkapiobj.get_machines(mvepo=False)
        print("---------------------------------------------")
        print("---------------------------------------------")
        print("Test: v2/PodInfo/GetMachines?mvepo=False")
        machines = resp.get('response')
        for machine in machines:
            print("role:{}".format(machine.get('role')))
        print("---------------------------------------------")
        print("---------------------------------------------")

        resp = self.aasdkapiobj.get_machines(mvepo=True)
        print("---------------------------------------------")
        print("---------------------------------------------")
        print("Test: v2/PodInfo/GetMachines?mvepo=true")
        machines = resp.get('response')
        for machine in machines:
            print("role:{}".format(machine.get('role')))
        print("---------------------------------------------")
        print("---------------------------------------------")

        resp = self.aasdkapiobj.get_servers()
        print("---------------------------------------------")
        print("---------------------------------------------")
        print("Test: v2/PodInfo/GetServers")
        machines = resp.get('response')
        for machine in machines:
            print("role:{}".format(machine.get('role')))
        print("---------------------------------------------")
        print("---------------------------------------------")

        resp = self.aasdkapiobj.get_servers(mvepo=True)
        print("---------------------------------------------")
        print("---------------------------------------------")
        print("Test: v2/PodInfo/GetServers?mvepo=true")
        machines = resp.get('response')
        for machine in machines:
            print("role:{}".format(machine.get('role')))
        print("---------------------------------------------")
        print("---------------------------------------------")

        resp = self.aasdkapiobj.get_servers(mvepo=False)
        print("---------------------------------------------")
        print("---------------------------------------------")
        print("Test: v2/PodInfo/GetServers?mvepo=false")
        machines = resp.get('response')
        for machine in machines:
            print("role:{}".format(machine.get('role')))
        print("---------------------------------------------")
        print("---------------------------------------------")

if __name__ == '__main__':

    if len(sys.argv) > 0:
        AASDKPODInfoTests.POD_NUM = sys.argv.pop()
    unittest.main()
