__copyright__ = "Copyright 2020, McAfee"
__author__ = "Mayank_Mishra@McAfee.com, Munichandra_Yadam@Mcafee.com"

from lib.orbit.portal.portal import OrbitPortal
from utils.logger import Log
from test.app.orbit.config.orbit_portal_cred import OrbitPortalCred
from time import sleep
from test.app.orbit.portal.multimaster.test_config import jenkins_server_url, is_latest_version, jenkins_project, \
    jenkins_project_version, jenkins_component, jenkins_job


def orbit_portal_login(server_url=jenkins_server_url,
                       latest_version=is_latest_version):
    Log.info("--server_url: {}".format(server_url))
    Log.info("--latest_version: {}".format(latest_version))
    username, password = OrbitPortalCred.get_cred()
    portal_obj = OrbitPortal(username, password, headless=False, jenkins_latest_version=latest_version,
                             jenkins_url=server_url)
    return portal_obj


def manage_orbit_job(portal_obj, project=jenkins_project, project_version=jenkins_project_version,
                     component=jenkins_component, job=jenkins_job):
    portal_obj.manage_jenkins_job(project=project, project_version=project_version, component=component, job=job)


def update_job_active_status(portal_obj):
    portal_obj.change_job_active_status()


def trigger_build_in_jenkins(portal_obj):
    portal_obj.trigger_build()
    sleep(30)


if __name__ == '__main__':
    orbit_portal_obj = orbit_portal_login()
    sleep(3)

    manage_orbit_job(orbit_portal_obj)
    sleep(3)

    for i in range(10):
        trigger_build_in_jenkins(orbit_portal_obj)

    orbit_portal_obj.logout()
    sleep(2)
    orbit_portal_obj.close()
