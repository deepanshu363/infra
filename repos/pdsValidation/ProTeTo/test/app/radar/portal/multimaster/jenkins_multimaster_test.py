__copyright__ = "Copyright 2020, McAfee"
__author__ = "Mayank_Mishra@McAfee.com"

from test.app.radar.portal.multimaster.test_launchpad_mm import execute_ui_tests, radar_portal_login
from test.app.radar.portal.multimaster.jenkins_server_test import get_jenkins_server_instance_status, \
    destroy_jenkins_server_instance
from test.app.orbit.portal.multimaster.test_portal import orbit_portal_login, manage_orbit_job, trigger_build_in_jenkins
from time import sleep
from utils.logger import Log


def launchpad_test(portal_obj):
    execute_ui_tests(portal_obj)


def fetch_server_status(portal_obj, product_xpath=None):
    if product_xpath is not None:
        server_url = get_jenkins_server_instance_status(portal_obj, product_xpath)
    else:
        server_url = get_jenkins_server_instance_status(portal_obj)
    return server_url


def destroy_jenkins_server(portal_obj, product_xpath=None):
    if product_xpath is not None:
        ret_val = destroy_jenkins_server_instance(portal_obj, product_xpath)
    else:
        ret_val = destroy_jenkins_server_instance(portal_obj)
    if ret_val == 0:
        Log.info("Server successfully destroyed")
    elif ret_val == 5:
        Log.info("Server does not exists, nothing to destroy")


if __name__ == '__main__':
    ########################## Radar Testing ###########################################################################
    ### Login to the Radar Portal
    radar_portal_object = radar_portal_login()

    ### Open Launchpad, Check and destroy server, if any exists and come back to radar home page
    radar_portal_object.open_launchpad()
    destroy_jenkins_server(radar_portal_object)
    radar_portal_object.open_radar_homepage()

    ### Execute UI Test for Launchpad
    execute_ui_tests(radar_portal_object)
    sleep(2)
    radar_portal_object.open_radar_homepage()
    sleep(2)

    ### Get Jenkins Server URL
    radar_portal_object.open_launchpad()
    jenkins_server_url = fetch_server_status(radar_portal_object)
    Log.info("Jenkins server URL: {}".format(jenkins_server_url))
    sleep(2)

    ########################## Jenkins Testing #########################################################################
    ### Login to the Jenkins Portal
    orbit_portal_object = orbit_portal_login(server_url=jenkins_server_url, latest_version=True)
    sleep(2)

    ### Go to the job folder for managing job
    manage_orbit_job(orbit_portal_object)
    sleep(2)

    ### Trigger build
    trigger_build_in_jenkins(orbit_portal_object)

    ### Logout from the portal and close the browser window
    orbit_portal_object.logout()
    orbit_portal_object.close()

    ### Destroy the created server
    # destroy_jenkins_server(radar_portal_object)

    ### Logout from the portal and close the browser window
    radar_portal_object.logout()
    radar_portal_object.close()
