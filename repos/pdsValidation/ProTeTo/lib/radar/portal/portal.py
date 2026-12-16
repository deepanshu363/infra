__copyright__ = "Copyright 2020, McAfee"
__author__ = "Mayank_Mishra@McAfee.com"

from utils.browser.chrome import Chrome
from utils.logger import Log
from time import sleep
from lib.radar.api.services import RadarApi
from lib.radar.portal.launchpad import Launchpad
from lib.radar.portal.build_details import BuildDetails
from lib.radar.portal.product_details import ProductDetails
from lib.radar.portal.config import radar_login_email_id, radar_login_password_id, radar_option_class, \
    radar_logout_xpath, staging_url, production_url, radar_login_button_id, radar_home_xpath,icon_url


class RadarPortal:
    """
    Class representing the Radar Portal. All features and functionality for Radar will be represented as
    functions in this file or any other sub classes.
    """

    def __init__(self, username, password, environment="Staging", headless=True, sso_login=True):
        """

        Args:
            username: Username for Radar login.
            password: Password for Radar login.
            environment: Environment in which tests needs to be executes, allowed values are staging and production.
            Defaults to staging.
                1. Staging : Corresponds to https://radar-qa.orbit.corp.entsec.com
                2. Production: Corresponds to https://radar.orbit.corp.entsec.com
            headless: If true we will not open the browser and continue the operations in background. Defaults to True.
            sso_login: Set to true if allows SSO login. Defaults to True.
        """
        Log.info("-- Radar Portal Test --")
        if environment.lower() == 'staging':
            self.__url = staging_url
        else:
            self.__url = production_url
        self.__browser = Chrome(headless)
        self.__browser.maximize()
        # TODO: Remove else part once Radar is completely moved to SSO
        if sso_login:
            radar_api_obj = RadarApi(username, password, environment=environment)
            auth_token = radar_api_obj.get_auth_token()
            try:
                # Updating the cookie for an unuthenticated page
                self.__browser.open_page(icon_url, refresh=False, sso_page=True)
                self.get_browser().add_cookie(auth_token)
                self.__browser.open_page(self.__url, refresh=False, sso_page=True)
                sleep(1)
                self.get_browser().refresh()
                sleep(7)
            except Exception as local_storage_exception:
                Log.debug("Failed with error: {}".format(local_storage_exception))
        else:
            self.__browser.open_page(self.__url, refresh=True)
            self.log_in(username, password)
        self.__logged_in = None

    def log_in(self, username, password):
        """
        This method is used to login the user to Radar.
        Args:
            username: Username for Radar login.
            password: Password for Radar login.

        Returns:
            None
        """
        Log.info("-- logging_in() --")
        self.get_browser().enter_text_id(radar_login_email_id, username)
        self.get_browser().enter_text_id(radar_login_password_id, password)
        self.get_browser().click_on_element_id(radar_login_button_id)

    def get_browser(self):
        return self.__browser

    def close(self):
        """
        This method closes the browser.
        Returns:
            None
        """
        Log.info("-- close() --")
        self.get_browser().close()

    def logout(self):
        """
        This method is used to logout from the Radar Portal.
        Returns:
            None
        """
        Log.info("-- logout() --")
        # TODO: Remove try-except once Radar is completely on SSO
        try:
            self.get_browser().execute_script("window.localStorage.clear();")
        except Exception as local_storage_exception:
            Log.debug("Unable to clear local storage: {}".format(local_storage_exception))

        self.get_browser().click_on_element_class(radar_option_class)
        self.get_browser().click_on_element_xpath(radar_logout_xpath)

    def open_launchpad(self):
        """
        This method opens launchpad for managing product, component, server and job.
        Returns:
            0 if launchpad is opened successfully.
            ProtetoException if there is any error.

        """
        Launchpad.open_launchpad_home(self)

    def manage_product(self, product_long_name=None, product_short_name=None, input_email=None,
                       create_new_product=False, update_product=False, product_xpath=None, submit=False):
        """
        This method opens Manage Products form in Radar and create a new product or updates an existing one.
        Args:
            product_long_name (string): Long Name of the Product.
            product_short_name (string): Short Name of the Product.
            input_email (string): Email DL of User's Email ID for communications.
            create_new_product (boolean): Set to True if creating a new product in radar. Defaults to False.
            update_product (boolean): Set to True if updating an existing product in radar. Defaults to False.
            product_xpath (string): xpath of the existing product which needs to be updated.
            submit (boolean): Set to True if want to submit the changes. Defaults to False.

        Returns:
            0 if successful.
            ProtetoException if there is any error.

        """
        ret_val = Launchpad.launchpad_manage_product(self, product_long_name, product_short_name, input_email,
                                                     create_new_product, update_product, product_xpath, submit)
        return ret_val

    def manage_component(self, product_xpath=None, component_xpath=None, component_long_name=None,
                         component_short_name=None, create_new_component=False, update_component=False,
                         submit=False):
        """
        This method opens Manage Components form in Radar and create a new component or updates an existing one.
        Args:
            product_xpath (string): xpath of the Product for which component needs to created/updated.
            component_xpath(string): xpath of the Component which needs to be updated.
            component_long_name (string): Long Name of the Component.
            component_short_name (string): Short Name of the Component.
            create_new_component (boolean): Set to True if creating a new component. Defaults to False.
            update_component (boolean): Set to True if updating an existing component. Defaults to False.
            submit (boolean): Set to True if want to submit the changes. Defaults to False.

        Returns:
            0 if successful.
            ProtetoException if there is any error.

        """
        ret_val = Launchpad.launchpad_manage_component(self, product_xpath, component_xpath, component_long_name,
                                                       component_short_name,
                                                       create_new_component, update_component, submit)
        return ret_val

    def manage_component_version(self, product_xpath=None, component_xpath=None, component_version_xpath=None,
                                 active_status=True, next_build_number=None, submit=False):
        """
        This method opens and manages the component version in Radar Launchpad
        Args:
            product_xpath (string): xpath of the Product to manage component version.
            component_xpath (string): xpath of the component to manage component version.
            component_version_xpath (string): xpath of the component version.
            active_status (boolean): Change the active status.
            next_build_number (int): Set next build number.
            submit (boolean): Set to True if want to submit the changes.

        Returns:
            0 if successful.
            ProtetoException if there is any error.
        """
        ret_val = Launchpad.launchpad_manage_component_version(self, product_xpath, component_xpath,
                                                               component_version_xpath, active_status,
                                                               next_build_number, submit)
        return ret_val

    def manage_job(self, product_xpath=None, component_xpath=None, job_xpath=None, job_name=None, repository_url=None,
                   jenkins_file_path=None, branch=None, create_new_job=False, update_job=False, inactive=False,
                   submit=False):
        """
        This method opens Manage Jobs form in Radar and create a new Job or updates an existing one.
        SCM by default is set to Git and Job Type defaults to pipeline.
        Args:
            product_xpath (string): xpath of the Product for which job needs to created/updated.
            component_xpath (string): xpath of the Component for which job needs to created/updated.
            job_xpath (string): xpath of the Job which needs to be updated.
            job_name (string): Job Name.
            repository_url (string): Repository URL which contains Jenkinsfile.
            jenkins_file_path (string): Relative Path to Jenkinsfile.
            branch (string): SCM Branch.
            create_new_job (boolean): Set to True if creating a new Job. Defaults to False.
            update_job (boolean): Set to True if updating an existing job. Defaults to False.
            inactive (boolean): Set to True if jobs needs to made inactive. Defaults to False
            submit (boolean): Set to True if want to submit the changes. Defaults to False.

        Returns:
            0 if successful.
            ProtetoException if there is any error.

        """
        ret_val = Launchpad.launchpad_manage_job(self, product_xpath, component_xpath, job_xpath, job_name,
                                                 repository_url,
                                                 jenkins_file_path, branch, create_new_job, update_job, inactive,
                                                 submit)
        return ret_val

    def manage_server(self, product_name=None, template_version=None, vm_size="small",
                      template_name="OrbitMasterLegacy", submit=False):
        """
        This method opens Manage Servers form in Radar and create a new server or updates an existing one.
        Args:
            product_name (string): Name of the product for which server needs to be created.
            template_version (string): Template version.
            vm_size (string): Name of the VM Size to be created. Can be either of small, medium, large.
                Letters should be in lowercase. Defaults to small.
            template_name (string): Template Name. Defaults to OrbitMasterLegacy.
            submit (boolean): Set to True if want to submit the changes. Defaults to False.

        Returns:
            0 if successful.
            ProtetoException if there is any error.

        """
        ret_val = Launchpad.launchpad_manage_server(self, product_name, template_version, vm_size, template_name,
                                                    submit)
        return ret_val

    def get_server_status(self, product_name=None):
        """
        This method checks the status of the Jenkins server for a product.
        Args:
            product_name (string): Name of the product for which status needs to be checked.

        Returns:
            2 if server status is Error.
            5 if failed to fetch server status in specified time.
            server url: if server exist and status is Ready.

        """
        ret_val = Launchpad.launchpad_get_server_status(self, product_name=product_name)
        return ret_val

    def destroy_server(self, product_name=None):
        """
        This method destroys the Jenkins server for a product.
        Args:
            product_name (string): Name of the product whose server needs to be destroyed.

        Returns:
            0 if server destroyed successfully.
            2 if no server exists and nothing to destroy.
            5 if failed to fetch server status in specified time.

        """
        ret_val = Launchpad.launchpad_destroy_server(self, product_name)
        return ret_val

    def open_radar_homepage(self):
        """
        This methods open the Radar Homepage. Can be called from any screen. Accepts no parameter(s)
        Returns:
            None
        """
        Log.info("-- open_radar_homepage() --")
        self.get_browser().click_on_element_class(radar_option_class)
        self.get_browser().click_on_element_xpath(radar_home_xpath)

    def get_latest_build_details(self, product_name=None, component_name=None, component_version=None):
        """
        This method fetches the latest build details.
        Args:
            product_name (string): Product Short Name.
            component_name (string): Component Short Name.
            component_version (string): Component Version.

        Returns:
            Dictionary Containing Build Details.
            Examples: {'build_number': '123456', 'build_record_id': '123456',
            'build_milestone': 'BUILD PASSED'}
        """
        build_details_dict = BuildDetails.get_latest_build_details(self, radar_url=self.__url,
                                                                   product_name=product_name,
                                                                   component_name=component_name,
                                                                   component_version=component_version)
        return build_details_dict

    def set_build_triggers(self, product_name, build_trigger_name):
        """
        This method sets a build trigger in Radar
        Args:
            product_name (string): Radar Product Short Name.
            build_trigger_name (string): Build Trigger Name

        Returns:
            0 if trigger is set successfully.
        """
        ProductDetails.set_build_triggers(self, radar_url=self.__url, product_name=product_name,
                                          build_trigger_name=build_trigger_name)

    def trigger_build_from_radar(self, product_name=None, component_name=None, component_version=None, job_xpath=None):
        """
        This method triggers build from Radar
        Args:
            product_name (string): Product Short Name.
            component_name (string): Component Short Name.
            component_version (string): Component Version
            job_xpath (string): xpath of the job which needs to be triggered from Radar

        Returns:
            0 if successfully triggered.
        """
        ProductDetails.trigger_build_from_radar(self, radar_url=self.__url, product_name=product_name,
                                                component_name=component_name, component_version=component_version,
                                                job_xpath=job_xpath)
