from lib.radar.portal.portal import RadarPortal
from test.app.radar.config.get_radar_cred import RadarCred
from time import sleep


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
