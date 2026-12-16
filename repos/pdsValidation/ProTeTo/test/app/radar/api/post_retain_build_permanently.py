__copyright__ = "Copyright 2020, McAfee"
__author__ = "Mayank_Mishra@McAfee.com"

from lib.radar.api.services import RadarApi
from test.app.radar.config.get_radar_cred import RadarCred
from utils.logger import Log
import os

dir_path = os.path.dirname(os.path.realpath(__file__))

# Get username and password, establish connection
username, password = RadarCred.get_cred()
radarPortalObj = RadarApi(username, password)

# Update Build Record using post api for a provided buildRecordID (ID provided in JSON file)
# JSON contains buildRecordID for Test-Mayank/Test/4.0.0/5.1
retain_build_json = dir_path + '\\request_json\\post_retain_build_permanently.json'
post_retain_build_response = radarPortalObj.post_retain_build_permanently(retain_build_json)


# Print Response(s)
Log.info(post_retain_build_response['response'])

