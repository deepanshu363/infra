__copyright__ = "Copyright 2020, McAfee"
__author__ = "Mayank_Mishra@McAfee.com"

from lib.radar.api.services import RadarApi
from test.app.radar.config.get_radar_cred import RadarCred
from utils.logger import Log
import os

dir_path = os.path.dirname(os.path.realpath(__file__))


def update_milestone_in_radar(radar_portal_obj):
    # Update Build Record using post api for a provided buildRecordID (ID provided in JSON file)
    # JSON contains buildRecordID for Test-Mayank/Test/4.0.0/4.1
    build_milestone_update_json = dir_path + '\\request_json\\post_build_milestone.json'
    post_build_milestone_response = radar_portal_obj.post_build_milestone(build_milestone_update_json)
    # Print Response(s)
    Log.info(post_build_milestone_response['status_code'])


if __name__ == '__main__':
    # Get username and password, establish connection
    username, password = RadarCred.get_cred()
    radarPortalObj = RadarApi(username, password)
    update_milestone_in_radar(radar_portal_obj=radarPortalObj)
