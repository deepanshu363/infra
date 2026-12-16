__copyright__ = "Copyright 2020, McAfee"
__author__ = "Munichandra_Yadam@Mcafee.com"

from test.app.orbit.config.orbit_portal_cred import OrbitPortalCred
from test.app.radar.config.get_radar_cred import RadarCred
from utils.proteto_exception import ProtetoException
from lib.radar.portal.portal import RadarPortal
from lib.orbit.portal.portal import OrbitPortal
from utils.proteto_thread import ProtetoThread
from lib.orbit.api.services import OrbitApi
from utils.test_result import TestResults
from utils.logger import Log
from time import sleep
import argparse
import os
from test.app.orbit.sanity_config import jenkins_url, is_latest_version, environment, run_in_headless, sleep_time, \
    label_provision_job, service_tests_job, hello_windows, hello_linux, hello_mac, build_abort_test_job, \
    jenkins_mm_url, \
    label_provision_job_mm, service_tests_job_mm, build_abort_test_job_mm, hello_windows_mm, hello_linux_mm, \
    hello_mac_mm, mm_product_name, mm_vm_size, mm_template_name

test_obj = TestResults()
test_failed = False

"""
This Test Suite is used for running a spot check post deployment to Production Environment.
This can be executed of staging server as well
Test includes:
    1. Create MM Server, if doesn't exist. If exists, destroy it and re-create with latest released template
        Server: https://jenkins.orbit.corp.mcafee.com/product/orbitvalidation/
    1. Logging in to Orbit Shared and MM Server
        Shared Server: https://orbit.build.corp.mcafee.com/ or https://orbit.build.qa.corp.mcafee.com/
        MM Server: https://jenkins.orbit.corp.mcafee.com/product/orbitvalidation/
    2. Radar Server Login
    3. Executing threaded test on Shared & MM Server for each test listed below
        a. Linux Label Provisioning Test
        b. Services Test
        c. Build Abort Test
        d. Hello World Builds for Windows, Linux and OSX
"""


class SanityTests:
    def __init__(self, orbit_environment, headless_option, product_name, template_version, vm_size, template_name):
        os.environ.setdefault("PYTHONHTTPSVERIFY", "0")
        orb_username, orb_password = OrbitPortalCred.get_cred()
        radar_username, radar_password = RadarCred.get_cred()

        self.vm_size = vm_size
        self.product_name = product_name
        self.template_name = template_name
        self.template_version = template_version
        self.orbit_portal_obj = None
        self.radar_portal_obj = None
        self.orbit_mm_portal_obj = None
        self.jenkins_mm_url = None
        self.environment = orbit_environment
        if self.environment.lower() == "staging":
            self.jenkins_mm_url = "https://jenkins-qa.orbit.corp.mcafee.com/product/" + self.product_name.lower() + "/"
        else:
            self.jenkins_mm_url = "https://jenkins.orbit.corp.mcafee.com/product/" + self.product_name.lower() + "/"

        self.orbit_user = orb_username
        self.orbit_password = orb_password
        self.radar_user = radar_username
        self.radar_password = radar_password
        self.orbit_api_obj = OrbitApi(self.orbit_user, self.orbit_password, self.environment)
        self.orbit_mm_api_obj = OrbitApi(self.orbit_user, self.orbit_password, url=jenkins_mm_url)
        self.headless_option = headless_option
        self.template_version = template_version

    def __create_orbit_api_obj(self):
        self.orbit_mm_api_obj = OrbitApi(self.orbit_user, self.orbit_password, url=self.jenkins_mm_url)
        self.orbit_api_obj = OrbitApi(self.orbit_user, self.orbit_password, self.environment)

    def __clear_objects(self):
        del self.orbit_api_obj
        del self.orbit_mm_api_obj

    def mm_server_test(self):
        global test_failed
        test_case_id = ""
        try:
            test_case_id = test_obj.add_test_case("MM Server Test")
            test_obj.update_test_case_start_time(test_case_id)
            test_obj.update_test_case_environment(test_case_id=test_case_id, env=self.environment)
            Log.info("mm_server_test()")
            if self.template_version is None or not self.template_version.count('.') == 3:
                raise Exception("Please verify template version for MM server and provide a correct template version. "
                                "Need correct template version to create MM Server")

            self.radar_portal_obj = RadarPortal(username=self.radar_user, password=self.radar_password,
                                                environment=self.environment, headless=self.headless_option)
            sleep(3)
            self.radar_portal_obj.open_launchpad()
            sleep(1)
            # Create MM Server with latest released template which internally checks, destroys server if exists and
            # create a new server
            Log.debug("Parameters for MM Server: Product={0}, Template Version: {1}, VM Size={2}, Template Name={3}".
                      format(self.product_name, self.template_version, self.vm_size, self.template_name))
            self.radar_portal_obj.manage_server(product_name=self.product_name, template_version=self.template_version,
                                                vm_size=self.vm_size, template_name=self.template_name, submit=True)
            sleep(1)
            self.radar_portal_obj.close()
            test_obj.update_test_case_status(test_case_id, "Pass")
        except Exception as error:
            Log.error(str(error))
            test_failed = True
            test_obj.update_test_case_status(test_case_id, "Fail")

    def orbit_portal_login(self, server_url=jenkins_url, latest_version=is_latest_version):
        global test_failed
        test_case_id = ""
        try:
            test_case_id = test_obj.add_test_case("Orbit Portal Login Test")
            test_obj.update_test_case_start_time(test_case_id)
            test_obj.update_test_case_environment(test_case_id=test_case_id, env=self.environment)
            Log.step("orbit_portal_login()")
            Log.info("Jenkins Server URL: {}".format(server_url))
            Log.info("Is Latest Version: {}".format(latest_version))
            self.orbit_portal_obj = OrbitPortal(self.orbit_user, self.orbit_password, environment=self.environment,
                                                headless=self.headless_option, jenkins_latest_version=latest_version,
                                                jenkins_url=server_url)
            sleep(3)
            self.orbit_portal_obj.close()
            sleep(1)
            self.orbit_mm_portal_obj = OrbitPortal(self.orbit_user, self.orbit_password, headless=self.headless_option,
                                                   jenkins_latest_version=latest_version,
                                                   jenkins_url=self.jenkins_mm_url)
            sleep(3)
            self.orbit_mm_portal_obj.close()
            test_obj.update_test_case_status(test_case_id, "Pass")
        except Exception as error:
            Log.error(str(error))
            test_failed = True
            test_obj.update_test_case_status(test_case_id, "Fail")

    def radar_portal_login(self):
        global test_failed
        test_case_id = ""
        try:
            test_case_id = test_obj.add_test_case("Radar Portal Login Test")
            test_obj.update_test_case_start_time(test_case_id)
            test_obj.update_test_case_environment(test_case_id=test_case_id, env=self.environment)
            Log.step("radar_portal_login()")
            Log.info("Radar Environment: {}".format(self.environment))
            self.radar_portal_obj = RadarPortal(username=self.radar_user, password=self.radar_password,
                                                environment=self.environment, headless=self.headless_option)
            sleep(3)
            self.radar_portal_obj.close()
            test_obj.update_test_case_status(test_case_id, "Pass")

        except Exception as error:
            Log.error(str(error))
            test_failed = True
            test_obj.update_test_case_status(test_case_id, "Fail")

    def validate_linux_label_provisioning_test(self, mm_test=False):
        global test_failed
        api_object = None
        if mm_test:
            test_case_id = test_obj.add_test_case("Linux Label Provisioning - Multimaster")
        else:
            test_case_id = test_obj.add_test_case("Linux Label Provisioning Test")
        test_obj.update_test_case_start_time(test_case_id)
        test_obj.update_test_case_environment(test_case_id=test_case_id, env=self.environment)
        build_number = 0
        try:
            job_path = label_provision_job
            if mm_test:
                Log.debug("This is a MM Server Test")
                api_object = self.orbit_mm_api_obj
                job_path = label_provision_job_mm
            else:
                api_object = self.orbit_api_obj
            Log.step("validate_linux_label_provisioning_test()")
            api_object.trigger_jenkins_job(job_path)
            Log.info("Sleeping for {} minutes to allow job to get triggered before checking for status".
                     format(sleep_time / 60))
            sleep(sleep_time)
            for i in range(0, 30):
                Log.debug("Checking for the build status")
                Log.debug("Total Time Elapsed: {0} second(s)".format(i * 120))
                if build_number == 0:
                    build_number = api_object.get_build_number(job_path)
                build_info = api_object.get_build_info(job_name=job_path, build_number=build_number)
                if build_info['building']:
                    Log.debug("The build is still going on, sleeping for 120 seconds before re-checking")
                    sleep(120)
                    continue
                if not build_info['building'] and build_info['result'] == "SUCCESS":
                    test_obj.update_test_case_status(test_case_id, "Pass")
                    break
                else:
                    raise Exception("Build Milestone is Build Failed")

        except Exception as error:
            Log.error(str(error))
            test_failed = True
            test_obj.update_test_case_status(test_case_id, "Fail")
            test_obj.update_test_case_exit_message(test_case_id, exit_msg="Build {0} Failed, please check the logs...!"
                                                   .format(build_number))

    def validate_services_test(self, mm_test=False):
        global test_failed
        api_object = None
        if mm_test:
            test_case_id = test_obj.add_test_case("Services Test - Multimaster")
        else:
            test_case_id = test_obj.add_test_case("Services Test")
        test_obj.update_test_case_start_time(test_case_id)
        test_obj.update_test_case_environment(test_case_id=test_case_id, env=self.environment)
        build_number = 0
        try:
            job_path = service_tests_job
            if mm_test:
                Log.debug("This is a MM Server Test")
                api_object = self.orbit_mm_api_obj
                job_path = service_tests_job_mm
            else:
                api_object = self.orbit_api_obj
            Log.step("validate_services_test()")
            api_object.trigger_jenkins_job(job_path)
            Log.info("Sleeping for {} minutes to allow job to get triggered before checking for status".
                     format(sleep_time / 60))
            sleep(sleep_time)
            for i in range(0, 30):
                Log.debug("Checking for the build status")
                Log.debug("Total Time Elapsed: {0} second(s)".format(i * 300))
                if build_number == 0:
                    build_number = api_object.get_build_number(job_path)
                build_info = api_object.get_build_info(job_name=job_path, build_number=build_number)
                if build_info['building']:
                    Log.debug("The build is still going on, sleeping for 300 seconds before re-checking")
                    sleep(300)
                    continue
                if not build_info['building'] and build_info['result'] == "SUCCESS":
                    test_obj.update_test_case_status(test_case_id, "Pass")
                    break
                else:
                    raise Exception("Build Milestone is Build Failed")

        except Exception as error:
            Log.error(str(error))
            test_failed = True
            test_obj.update_test_case_status(test_case_id, "Fail")
            test_obj.update_test_case_exit_message(test_case_id, exit_msg="Build {0} Failed, please check the logs...!"
                                                   .format(build_number))

    def validate_build_abort_test(self, mm_test=False):
        global test_failed
        api_object = None
        if mm_test:
            test_case_id = test_obj.add_test_case("Abort Running Build Test - Multimaster")
        else:
            test_case_id = test_obj.add_test_case("Abort Running Build Test")
        test_obj.update_test_case_start_time(test_case_id)
        test_obj.update_test_case_environment(test_case_id=test_case_id, env=self.environment)
        build_number = 0
        try:
            job_path = build_abort_test_job
            if mm_test:
                Log.debug("This is a MM Server Test")
                api_object = self.orbit_mm_api_obj
                job_path = build_abort_test_job_mm
            else:
                api_object = self.orbit_api_obj
            Log.step("validate_build_abort_test()")
            api_object.trigger_jenkins_job(job_path)
            Log.info("Sleeping for {} minutes to allow job to get triggered before checking for status".
                     format(sleep_time / 60))
            sleep(sleep_time)
            for i in range(0, 30):
                Log.debug("Checking for the build status")
                Log.debug("Total Time Elapsed: {0} second(s)".format(i * 60))
                if build_number == 0:
                    build_number = api_object.get_build_number(job_path)
                build_info = api_object.get_build_info(job_name=job_path, build_number=build_number)
                # Abort the build only once
                if i == 0:
                    api_object.stop_my_build(job_name=job_path, build_number=build_number)

                if build_info['building']:
                    Log.debug("The build is still going on, sleeping for 60 seconds before re-checking")
                    sleep(60)
                    continue

                if not build_info['building'] and build_info['result'] == "ABORTED":
                    test_obj.update_test_case_status(test_case_id, "Pass")
                    test_obj.update_test_case_exit_message(test_case_id, exit_msg="Build Aborted Successfully")
                    break
                else:
                    raise Exception("Build Milestone is Build Failed")

        except Exception as error:
            Log.error(str(error))
            test_failed = True
            test_obj.update_test_case_status(test_case_id, "Fail")
            test_obj.update_test_case_exit_message(test_case_id, exit_msg="Unable to abort build {0}, please check the"
                                                                          " logs...! {1}".format(build_number,
                                                                                                 str(error)))

    def execute_hello_world_jobs_test(self, mm_test=False):
        global test_failed
        api_object = None
        if mm_test:
            test_case_id = test_obj.add_test_case("Execute Hello World Test - Multimaster")
        else:
            test_case_id = test_obj.add_test_case("Execute Hello World Test")
        test_obj.update_test_case_start_time(test_case_id)
        test_obj.update_test_case_environment(test_case_id=test_case_id, env=self.environment)
        windows_build_number = 0
        linux_build_number = 0
        mac_build_number = 0
        try:
            windows_job_path = hello_windows
            linux_job_path = hello_linux
            mac_job_path = hello_mac
            if mm_test:
                Log.debug("This is a MM Server Test")
                api_object = self.orbit_mm_api_obj
                windows_job_path = hello_windows_mm
                linux_job_path = hello_linux_mm
                mac_job_path = hello_mac_mm
            else:
                api_object = self.orbit_api_obj
            Log.step("execute_hello_world_jobs_test()")
            api_object.trigger_jenkins_job(windows_job_path)
            api_object.trigger_jenkins_job(linux_job_path)
            api_object.trigger_jenkins_job(mac_job_path)
            Log.info("Sleeping for {} minutes to allow job to get triggered before checking for status".
                     format(sleep_time / 60))
            sleep(sleep_time)
            for i in range(0, 30):
                Log.debug("Checking for latest build status")
                if windows_build_number == 0:
                    windows_build_number = api_object.get_build_number(windows_job_path)
                if linux_build_number == 0:
                    linux_build_number = api_object.get_build_number(linux_job_path)
                if mac_build_number == 0:
                    mac_build_number = api_object.get_build_number(mac_job_path)
                windows_build_info = api_object.get_build_info(job_name=windows_job_path,
                                                               build_number=windows_build_number)
                linux_build_info = api_object.get_build_info(job_name=linux_job_path,
                                                             build_number=linux_build_number)
                mac_build_info = api_object.get_build_info(job_name=mac_job_path,
                                                           build_number=mac_build_number)

                if windows_build_info['building'] or linux_build_info['building'] or mac_build_info['building']:
                    Log.debug("Hello World builds are still going on, sleeping for 120 seconds before re-checking")
                    sleep(120)
                    continue
                building_status_list = [windows_build_info['building'], linux_build_info['building'],
                                        mac_build_info['building']]
                build_result_list = [windows_build_info['result'], linux_build_info['result'], mac_build_info['result']]
                if not all(building_status_list) and all(build_result_list):
                    Log.debug("All Hello_World builds are completed")
                    test_obj.update_test_case_status(test_case_id, "Pass")
                    break
                else:
                    raise Exception("Hello World builds Failed, please check logs...!")

        except Exception as error:
            Log.error(str(error))
            test_failed = True
            test_obj.update_test_case_status(test_case_id, "Fail")
            test_obj.update_test_case_exit_message(test_case_id, exit_msg=str(error))

    def trigger_threaded_test(self):
        self.__clear_objects()
        self.__create_orbit_api_obj()
        thread_list = []

        label_provisioning_thread = ProtetoThread(target=self.validate_linux_label_provisioning_test,
                                                  name="label_provisioning_thread")
        sleep(1)
        services_test_thread = ProtetoThread(target=self.validate_services_test,
                                             name="services_test_thread")
        sleep(1)
        build_abort_thread = ProtetoThread(target=self.validate_build_abort_test,
                                           name="build_abort_thread")
        sleep(1)
        hello_world_build_thread = ProtetoThread(target=self.execute_hello_world_jobs_test,
                                                 name="hello_world_build_thread")
        sleep(1)

        label_provisioning_thread_mm = ProtetoThread(target=self.validate_linux_label_provisioning_test,
                                                     name="label_provisioning_thread_mm", args=(bool(True),))
        sleep(1)
        services_test_thread_mm = ProtetoThread(target=self.validate_services_test,
                                                name="services_test_thread_mm", args=(bool(True),))
        sleep(1)
        build_abort_thread_mm = ProtetoThread(target=self.validate_build_abort_test,
                                              name="build_abort_thread_mm", args=(bool(True),))
        sleep(1)
        hello_world_build_thread_mm = ProtetoThread(target=self.execute_hello_world_jobs_test,
                                                    name="hello_world_build_thread_mm", args=(bool(True),))
        sleep(1)

        # Append shared server threads
        thread_list.append(label_provisioning_thread)
        thread_list.append(services_test_thread)
        thread_list.append(build_abort_thread)
        thread_list.append(hello_world_build_thread)
        # Append MM server threads
        thread_list.append(label_provisioning_thread_mm)
        thread_list.append(services_test_thread_mm)
        thread_list.append(build_abort_thread_mm)
        thread_list.append(hello_world_build_thread_mm)

        # Start the shared server threads
        label_provisioning_thread.start()
        sleep(2)
        build_abort_thread.start()
        sleep(2)
        services_test_thread.start()
        sleep(2)
        hello_world_build_thread.start()
        sleep(2)

        # Start the MM server threads
        label_provisioning_thread_mm.start()
        sleep(2)
        build_abort_thread_mm.start()
        sleep(2)
        services_test_thread_mm.start()
        sleep(2)
        hello_world_build_thread_mm.start()
        sleep(2)

        Log.debug("Threaded Tests have been triggered")
        Log.debug("Waiting for all the threaded tests to complete")
        for thread in thread_list:
            return_value = thread.join()
            if isinstance(return_value, ProtetoException):
                Log.error("Thread {0} failed with error: {1}".format(thread.getName(), return_value))


def main(args):
    orbit_env = args.env if args.env is not None else environment
    product_name = args.product if args.product is not None else mm_product_name
    vm_size = args.vm_size if args.vm_size is not None else mm_vm_size
    template_name = args.template_name if args.template_name is not None else mm_template_name
    vm_size = vm_size.lower()
    cli_args_headless = eval(args.headless)
    is_headless = cli_args_headless if cli_args_headless else run_in_headless

    # Create Test Result Object
    test_obj.set_test_suite_name("Orbit Release Spot Test")
    test_obj.set_test_suite_id(4003004)
    assert test_obj.get_test_suite_name() == "Orbit Release Spot Test"
    test_obj.set_test_suite_status("Pass")
    assert test_obj.get_test_suite_status() == "Pass"

    try:
        # Call Tests
        main_obj = SanityTests(orbit_environment=orbit_env, headless_option=is_headless, product_name=product_name,
                               template_version=args.template_version, vm_size=vm_size, template_name=template_name)
        main_obj.radar_portal_login()
        main_obj.mm_server_test()
        main_obj.orbit_portal_login()
        #main_obj.trigger_threaded_test()

    except Exception as error:
        # Save Test Results
        Log.error(str(error))
        test_obj.set_test_suite_exit_message("Tests execution failed, please check the status of each test")

    if test_failed:
        test_obj.set_test_suite_exit_message("Tests execution failed, please check the status of each test")
    else:
        test_obj.set_test_suite_exit_message("Tests Execution Successful")
    test_obj.save_test_results(publish=False)


def parse_cli_data():
    parser = argparse.ArgumentParser(description="Orbit Spot Test Input(s)")
    parser.add_argument("-e", "--env", required=False, help="Orbit Environment to run Spot Test against, "
                                                            "Defaults to Production")
    parser.add_argument("-tv", "--template_version", required=True, help="Template Version to create MM Server")
    parser.add_argument("-p", "--product", required=False, help="Product Name to create MM Server")
    parser.add_argument("-v", "--vm_size", required=False, help="VM Size for MM Server")
    parser.add_argument("-tn", "--template_name", required=False, help="Template Name to create MM Server")
    parser.add_argument("-rh", "--headless", required=False, help="Set to True if all the tests should be "
                                                                  "executed in Headless Mode")
    input_data = parser.parse_args()
    return input_data


if __name__ == '__main__':
    cli_args = parse_cli_data()
    main(cli_args)
