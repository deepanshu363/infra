__copyright__ = "Copyright 2020, McAfee"
__author__ = "Mayank_Mishra@McAfee.com"

from lib.radar.api.services import RadarApi
from test.app.radar.config.get_radar_cred import RadarCred
from test.app.radar.api.input_config.api_tests_config import buildrecordid_to_fetch_build_record
from utils.logger import Log
import os

dir_path = os.path.dirname(os.path.realpath(__file__))

# Get username and password, establish connection
username, password = RadarCred.get_cred()
radarPortalObj = RadarApi(username, password)

# Get Build Record for a provided buildRecordID
build_record = radarPortalObj.get_build_record(buildrecordid_to_fetch_build_record)
Log.info('Build Record for BuildRecordID: {}'.format(buildrecordid_to_fetch_build_record))
Log.info(build_record['response'])
