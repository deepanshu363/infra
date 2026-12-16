__copyright__ = "Copyright 2020, McAfee"
__author__ = "Munichandra_Yadam@McAfee.com, Mayank_Mishra@McAfee.com"

from utils.browser.chrome import Chrome
from utils.logger import Log
from time import sleep
from lib.orbit.portal.config import staging_url, production_url, jenkins_login_username_element_id, \
    jenkins_login_password_element_name, jenkins_login_button_id, jenkins_logout_button_xpath, \
    jenkins_click_folders_xpath_prefix, jenkins_click_folders_xpath_suffix, manage_jenkins_xpath, \
    jenkins_disable_enable_pipeline_job_button_id, jenkins_newer_version_login_xpath, \
    jenkins_newer_version_logout_xpath, jenkins_newer_version_manage_jenkins_xpath, jenkins_trigger_build_xpath, \
    jenkins_trigger_build_submit_xpath


class OrbitPortal:
    """
    Class representing the Orbit Portal. All features and functionality for Jenkins will be represented as
    functions in this file or any other sub classes.
    """

    def __init__(self, user_name, user_pass, environment="Staging", jenkins_url=None, jenkins_latest_version=False,
                 headless=False):
        """

        Args:
            user_name: Username for Jenkins login.
            user_pass: Password for Jenkins login.
            environment: Environment in which tests needs to be executes, allowed values are staging and production.
             Defaults to staging
                1. Staging : Corresponds to https://orbit.build.qa.corp.mcafee.com
                2. Production: Corresponds to https://orbit.build.corp.mcafee.com
            jenkins_url: If the jenkins url is different from staging and production url, then the url can be passed
            against this parameter
            jenkins_latest_version: Set to False if it is not latest jenkins. Defaults to True
            headless: If true we will not open the browser and continue the operations in background.
        """
        Log.info("-- Orbit Portal() --")
        if jenkins_url is not None:
            self.__url = jenkins_url
        elif environment.lower() == 'production':
            self.__url = production_url
        else:
            self.__url = staging_url
        self.__browser = Chrome(headless)
        self.__browser.maximize()
        self.__browser.open_page(self.__url, refresh=True)
        self.__is_latest_version = jenkins_latest_version
        self.log_in(user_name, user_pass)

    def is_latest_jenkins_version(self):
        """
        This methods returns if the jenkins version is latest.
        Returns:
            True if jenkins version is latest else False.

        """
        return self.__is_latest_version

    def log_in(self, username, password):
        """
        This method is used to login the user to Jenkins.
        Args:
            username: Username for Login
            password: Password for Login

        Returns:
            None
        """
        Log.info("-- logging_in() --")
        self.get_browser().enter_text_id(jenkins_login_username_element_id, username)
        self.get_browser().enter_text_name(jenkins_login_password_element_name, password)
        self.get_browser().click_on_element_xpath(jenkins_newer_version_login_xpath)
        for i in range(1, 60):
            is_logged_in = self.get_browser().check_if_element_exists(jenkins_newer_version_manage_jenkins_xpath)
            if is_logged_in:
                Log.info("-- Logged in --")
                break
            else:
                Log.info("-- Sleeping for 10 seconds --")
                sleep(10)
                continue


    def get_browser(self):
        return self.__browser

    def close(self):
        """
        This method closes the browser
        Returns:
            None
        """
        Log.info("-- close() --")
        self.get_browser().close()

    def logout(self):
        """
        This method is used to logout from the portal.
        Returns:
            None
        """
        Log.info("-- logout() --")
        if self.is_latest_jenkins_version():
            self.get_browser().click_on_element_xpath(jenkins_newer_version_logout_xpath)
        else:
            self.get_browser().click_on_element_xpath(jenkins_logout_button_xpath)

    def manage_jenkins_job(self, solution='McAfee', solution_version='Corporate_Products', project=None,
                           project_version='NA', component=None, job=None):
        """
        This method opens up the Jenkins Job which is created using Radar.
        Args:
            solution: Solution Directory Name. Defaults to McAfee Directory.
            solution_version: Solution Version Directory Name. Defaults to Corporate_Products Directory.
            project: Project Directory Name. Matches to Product Short Name in Radar.
            project_version: Project Version Directory Name. Defaults to NA.
            component: Component Directory Name. Matches to Component Short Name in Radar.
            job: Job Directory Name. Matches to Job Name in Radar.

        Returns:
            None

        """
        Log.info("-- manage_jenkins_job() --")
        self.get_browser().click_on_element_xpath(jenkins_click_folders_xpath_prefix + solution +
                                                  jenkins_click_folders_xpath_suffix)
        sleep(2)
        self.get_browser().click_on_element_xpath(jenkins_click_folders_xpath_prefix + solution_version +
                                                  jenkins_click_folders_xpath_suffix)
        sleep(2)
        self.get_browser().click_on_element_xpath(jenkins_click_folders_xpath_prefix + project +
                                                  jenkins_click_folders_xpath_suffix)
        sleep(2)
        self.get_browser().click_on_element_xpath(jenkins_click_folders_xpath_prefix + project_version +
                                                  jenkins_click_folders_xpath_suffix)
        sleep(2)
        self.get_browser().click_on_element_xpath(jenkins_click_folders_xpath_prefix + component +
                                                  jenkins_click_folders_xpath_suffix)
        sleep(2)
        self.get_browser().click_on_element_xpath(jenkins_click_folders_xpath_prefix + job +
                                                  jenkins_click_folders_xpath_suffix)
        sleep(2)

    def change_job_active_status(self):
        """
        This method changes the enables/disables the job. If job is enabled, it disables the job and vice-versa
        Returns:
            None
        """
        self.get_browser().click_on_element_id(jenkins_disable_enable_pipeline_job_button_id)
        sleep(5)

    def trigger_build(self):
        """
        This method triggers the build for a job in Jenkins
        Returns:
            None
        """
        self.get_browser().click_on_element_xpath(jenkins_trigger_build_xpath)
        sleep(10)
        if self.get_browser().check_if_element_exists(jenkins_trigger_build_submit_xpath):
            self.get_browser().click_on_element_xpath(jenkins_trigger_build_submit_xpath)
            sleep(10)
