__copyright__ = "Copyright 2020, McAfee"
__author__ = "Shravan_bommu@mcafee.com"
import os
import json

import xml.etree.ElementTree as ET
from lib.cda.aasdk_api.services import AASDKApi
from utils.logger import Log
from utils.proteto_exception import ProtetoException


def promote_build(promo_state, pod_num = None):
    Log.info("--  promote_build()  --")
    try:
        triggered_item = None
        aasdk_obj = AASDKApi(pod_num=pod_num)
        resp = aasdk_obj.get_triggered_bls_id()
        Log.info("GetTriggeredBLSID response: {}".format(resp))
        bls_id = resp.get('response')
        Log.info("BLS ID: {}".format(bls_id))
        if bls_id == "null":
            Log.info("Sanity run not triggered by a build. Skipping build promotion.")
            return 0

        Log.info("Attempting to promote the triggered build")

        resp = aasdk_obj.get_pod_config()
        Log.info("GetPodConfig response: {}".format(resp))
        resp = resp.get('response')
        ali = resp["appLayer"]

        for item in ali:
            if str(item["BlsBuildId"]) == str(bls_id):
                triggered_item = item
                break

        xunitfilename = "C:\\tmp\\CDA_SANITY.xml"
        if not os.path.isdir("C:\\tmp"):
            os.mkdir("C:\\tmp")

        to_ret = 0

        if triggered_item:
            Log.info("Name: {}, Version:{}, promo_state:{}".format(triggered_item["Name"], triggered_item["Version"], promo_state))
            resp = aasdk_obj.set_promotion_state(triggered_item["Name"], triggered_item["Version"], promo_state)
            res = resp.get("response")

            if res["success"]:
                Log.info("Successfully promoted {0} {1} to {2}".format(triggered_item["Name"], triggered_item["Version"],
                                                                    promo_state))
                testsuite = ET.Element("testsuite", errors="0", failures="0", name="CDA_SANITY.PROMOTE_BUILD", skipped="0",
                                       tests="1", time="0.0")
                testcase = ET.SubElement(testsuite, "testcase", classname="CDA_SANITY.PROMOTE_BUILD",
                                         name="Promote {0} Build {1} to {2}".format(triggered_item["Name"],
                                                                                    triggered_item["Version"], promo_state),
                                         status="passed", time="0.0")
                ET.SubElement(testcase, "passed")
            else:
                Log.info("Failed to promote {0} {1} to {2}".format(triggered_item["Name"], triggered_item["Version"],
                                                                promo_state))
                testsuite = ET.Element("testsuite", errors="0", failures="1", name="CDA_SANITY.PROMOTE_BUILD", skipped="0",
                                       tests="1", time="0.0")
                testcase = ET.SubElement(testsuite, "testcase", classname="CDA_SANITY.PROMOTE_BUILD",
                                         name="Promote {0} Build {1} to {2}".format(triggered_item["Name"],
                                                                                    triggered_item["Version"], promo_state),
                                         status="failed", time="0.0")
                ET.SubElement(testcase, "failed")
                to_ret = 1

            ET.SubElement(testcase, "system-out").text = json.dumps(res)
            tree = ET.ElementTree(testsuite)
            tree.write(xunitfilename)
            data = {"resultsFiles": [xunitfilename]}
            d = json.dumps(data).encode('utf-8')
            aasdk_obj.post_results(data=d)
        else:
            Log.error("BLS ID: {} not in response of GetPodConfig".format(bls_id, resp))
            to_ret = 1
        return to_ret

    except Exception as err:
        Log.error("Error while executing promote_build")
        Log.error("{}".format(err))
        return ProtetoException("Error while executing promote_build")
