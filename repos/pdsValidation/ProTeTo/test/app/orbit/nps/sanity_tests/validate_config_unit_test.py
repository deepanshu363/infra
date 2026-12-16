__copyright__ = "Copyright 2020, McAfee"
__author__ = "Mayank_Mishra@McAfee.com"

import unittest
from utils.logger import Log
from lib.cda.api.services import CdaApi
from lib.radar.api.services import RadarApi
from test.app.orbit.nps.sanity_tests.config import environment
from test.app.radar.config.get_radar_cred import RadarCred
from test.app.cda.unit_tests.input_config.cda_portal_cda_viewer import CdaPortalCred

from lib.cda.portal.config import staging_url, production_url


class NPSSanityCheck(unittest.TestCase):

    def setUp(self):
        Log.info("Initializing...")
        credential = RadarCred.get_cred()
        self.radar_api_obj = RadarApi(username=credential[0], password=credential[1], environment=environment)
        self.config_id = []
        self.isStage = False
        self.isProd = False
        self.get_environment_values()

    def get_environment_values(self):
        config_group_values = self.radar_api_obj.get_values_for_group(group_name='PIPELINE_COMMON_CONFIG')
        self.config_id.append(config_group_values['response']['CDA_WINDOWS_CONFIGID'])
        self.config_id.append(config_group_values['response']['CDA_LINUX_CONFIGID'])
        self.config_id.append(config_group_values['response']['CDA_OSX_CONFIGID'])
        # TODO: This will be needed to changed to ['response']['CDA_URL'] with Orbit next release
        self.cda_url = config_group_values['response']['CDA_TEST_URL']
        if "eportalstage.corpzone" in self.cda_url:
            Log.warn("CDA Stage is being used from Radar {0}...".format(environment))
        elif "eportal.corpzone" in self.cda_url:
            Log.warn("CDA Prod is being used from Radar {0}...".format(environment))
            self.isProd = True

    def test_configuration_ids(self):
        self.assertEqual(len(self.config_id), 3)


    def test_cda_url_in_radar(self):
        self.assertEqual(self.cda_url == staging_url or
                         self.cda_url == production_url, True)

    def test_get_cda_config_details(self):
        config_name_list = ['Orbit Base Config', 'Orbit Base Config - Linux', 'Orbit Base Config - OSX']
        fetched_config_name_list = []
        credentials = CdaPortalCred.get_cred()
        cda_endpoint_env = "staging"
        if self.isProd:
            cda_endpoint_env = "production"

        self.cda_api_obj = CdaApi(username=credentials[0], password=credentials[1], environment=cda_endpoint_env)
        for config in range(len(self.config_id)):
            api_response = self.cda_api_obj.get_config(config=self.config_id[config])
            self.assertEqual(api_response['response']['Status'] == "Ok", True)
            Log.info(api_response['response']['Status'])
            fetched_config_name_list.append(api_response['response']['Config']['Name'])
        self.cda_api_obj.close()
        self.assertEqual(fetched_config_name_list, config_name_list)

    def tearDown(self):
        self.radar_api_obj.close()


if __name__ == '__main__':
    unittest.main()
