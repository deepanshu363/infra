from lib.radar.api.services import RadarApi
from test.app.radar.config.get_radar_cred import RadarCred
import os
import time

dir_path = os.path.dirname(os.path.realpath(__file__))

# Get username and password, establish connection
username, password = RadarCred.get_cred()
radarPortalObj = RadarApi(username, password)

# Post Protex Record using post api for a provided buildRecordID (ID provided in JSON file)
protex_test_record = dir_path + '\\request_json\\protex_record.json'
post_protex_record_response = radarPortalObj.post_protex_record(protex_test_record)

# Get BOM Record for a provided buildRecordID
bom_response = radarPortalObj.get_bom(193628)

# Get Protex Record for a provided buildRecordID
protex_record = radarPortalObj.get_protex_record(193628)

# Get Coverity Record for a provided buildRecordID
coverity_record = radarPortalObj.get_coverity_record(343898)

# Get Bullseye Record for a provided buildRecordID
bullseye_record = radarPortalObj.get_bullseye_record(343898)

# Print Response(s)
print(post_protex_record_response['response'])
print(bom_response['response'])
print(protex_record['response'])
print(coverity_record['response'])
print(bullseye_record['response'])
