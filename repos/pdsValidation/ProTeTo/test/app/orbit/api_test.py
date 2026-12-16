__copyright__ = "Copyright 2020, McAfee"
__author__ = "Mayank_Mishra@McAfee.com"

# This script is being used for Orbit Basic Automation Test Suite
import os
from time import sleep
from jenkins import Jenkins
from test.app.orbit.config.orbit_portal_cred import OrbitPortalCred


def get_build_specific_details(server_url, job_name, check_job_status=False):
    os.environ.setdefault("PYTHONHTTPSVERIFY", "0")
    username, password = OrbitPortalCred.get_cred()
    server = Jenkins(server_url, username=username, password=password)
    build_number = server.get_job_info(job_name)['lastBuild']['number']
    if check_job_status:
        build_status = check_build_status(server_obj=server, job_name=job_name, build_number=build_number)
        return build_status
    for i in range(1, 60):
        ret_dict = get_building_status(server_obj=server, job_name=job_name, build_number=build_number)
        build_status = ret_dict.get('build_status')
        if build_status:
            print("Building still going on,waiting for the build to complete...")
            print("Sleeping for 2 minutes")
            sleep(120)
            continue
        else:
            print("Building is completed, getting the orbit build number...")
            orbit_build_number = ret_dict.get('orbit_build_number')
            return str(orbit_build_number)


def get_building_status(server_obj, job_name, build_number):
    build_status = server_obj.get_build_info(job_name, build_number)['building']
    orbit_build_number = server_obj.get_build_info(job_name, build_number)['displayName']
    build_status_dict = {'build_status': build_status, 'orbit_build_number': orbit_build_number}
    return build_status_dict


def check_build_status(server_obj, job_name, build_number):
    build_status = server_obj.get_build_info(job_name, build_number)['building']
    return build_status


if __name__ == '__main__':
    get_build_specific_details(server_url="https://orbit.build.qa.corp.mcafee.com",
                               job_name="McAfee/Corporate_Products/Test-Mayank/NA/Test/Test_Job")
