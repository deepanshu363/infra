from lib.radar.portal.portal import RadarPortal
from test.app.radar.config.get_radar_cred import RadarCred
from time import sleep
from test.app.radar.portal.multimaster.ui_tests_config import product_xpath_for_manage_component_version, \
    component_xpath_for_manage_component_version, component_version_xpath_for_manage_component_version


def test_radar_functionality():
    # Get username and password, establish connection, open browser and enter credential
    username, password = RadarCred.get_cred()
    radar_portal_obj = RadarPortal(username, password, headless=False)
    sleep(5)

    radar_portal_obj.logout()
    sleep(3)
    radar_portal_obj.close()


if __name__ == '__main__':
    test_radar_functionality()
