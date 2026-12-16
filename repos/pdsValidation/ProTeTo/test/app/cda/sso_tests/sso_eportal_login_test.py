from lib.cda.portal.portal import CdaPortal
from test.app.cda.unit_tests.input_config.cda_portal_cda_viewer import CdaPortalCred
username, password = CdaPortalCred.get_cred()
portal = CdaPortal(username, password, url="https://3xqcdajmsv2.cda.bea.lab/", headless=False, check_browser=True)
portal.get_browser().refresh()
input_data = {"config_id": "34106"}
config_id = portal.edit_config(input_data)
portal.close()
