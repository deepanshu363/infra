__copyright__ = "Copyright 2020, McAfee"
__author__ = "Mayank_Mishra@McAfee.com"

from selenium.webdriver.common.keys import Keys

from utils.proteto_exception import ProtetoException
from utils.logger import Log
from time import sleep
from lib.radar.portal.config import radar_home_manage_jobs_button_xpath, radar_manage_product_form_id, \
    radar_manage_product_short_name_id, radar_manage_product_long_name_id, radar_manage_product_input_email_id, \
    radar_launchpad_cancel_button_id, radar_launchpad_submit_button_id, radar_manage_component_form_id, \
    radar_manage_component_short_name_id, radar_manage_component_long_name_id, radar_manage_job_form_id, \
    radar_manage_job_name_id, radar_manage_job_repo_url_id, radar_manage_job_scm_branch_id, \
    radar_manage_job_select_scm_git_xpath, radar_manage_job_pipeline_job_id, radar_manage_job_jenkins_file_path_id, \
    radar_change_job_active_status_no_id, radar_manage_server_form_id, radar_manage_server_status_xpath, \
    radar_manage_server_refresh_button_id, radar_manage_server_jenkins_url_xpath, \
    radar_manage_server_destroy_server_button_id, radar_manage_server_ip_value_xpath, \
    radar_manage_server_confirm_button_id, radar_manage_component_version_form_id, \
    radar_disable_component_version_active_status_id, radar_set_next_build_number_id, product_xpath_for_server, \
    jenkins_template_name_xpath_for_server, jenkins_template_version_xpath_for_server, jenkins_vm_size_id_new_server


class Launchpad:
    """
    Class representing the methods which will be used for all the operations related to Radar Launchpad.
    Methods in this class should not be called directly.
    """

    @staticmethod
    def open_launchpad_home(portal):
        """
        This method opens the launchpad in Radar.
        Args:
            portal (.portal.RadarPortal): Radar Portal Object.

        Returns:
            None
        """
        try:
            Log.info("-- open_launchpad() --")

            portal.get_browser().click_on_element_xpath(radar_home_manage_jobs_button_xpath)
            return 0
        except Exception as err:
            return ProtetoException(err)

    @staticmethod
    def launchpad_manage_product(portal, product_long_name, product_short_name, input_email, create_new_product,
                                 update_product, product_xpath, submit):
        """
        This method opens Manage Products Form in Radar.
        Args:
            portal (.portal.RadarPortal): Radar Portal Object.
            product_long_name (string): Product Long Name.
            product_short_name (string): Product Short Name.
            input_email (string): Email DL/ID.
            create_new_product (boolean): Set to True if creating a new product in radar.
            update_product (boolean): Set to True if updating an existing product in radar.
            product_xpath (boolean): xpath of the existing product which needs to be updated.
            submit (boolean): Set to True if want to submit the changes.

        Returns:
            0 if successful.
            ProtetoException if there is any error.

        """
        browser_obj = portal.get_browser()
        try:
            Log.info("-- launchpad_manage_product() --")
            browser_obj.click_on_element_id(radar_manage_product_form_id)
            if create_new_product:
                sleep(2)
                if product_long_name is not None and product_short_name is not None and input_email is not None:
                    browser_obj.enter_text_id(radar_manage_product_short_name_id, product_short_name)
                    browser_obj.enter_text_id(radar_manage_product_long_name_id, product_long_name)
                    browser_obj.enter_text_id(radar_manage_product_input_email_id, input_email)
                    sleep(2)
                    browser_obj.scroll_into_view(radar_launchpad_cancel_button_id, element_type="id")
                    sleep(2)
                else:
                    Log.error("New product details not provided")
                    raise Exception("New product details not provided")

            elif update_product:
                if product_xpath is not None:
                    browser_obj.click_on_element_xpath(product_xpath)
                    if product_long_name is None:
                        Log.info("Product Long Name is not passed, skipping to update")
                        sleep(2)
                    else:
                        browser_obj.enter_text_id(radar_manage_product_long_name_id, product_long_name)
                        sleep(2)
                    if product_short_name is None:
                        Log.info("Product Short Name is not passed, skipping to update")
                        sleep(2)
                    else:
                        browser_obj.enter_text_id(radar_manage_product_short_name_id, Keys.BACK_SPACE * 25)
                        browser_obj.enter_text_id(radar_manage_product_short_name_id, product_short_name)
                        sleep(2)
                    if input_email is None:
                        Log.info("Input email is not passed, skipping to update")
                        sleep(2)
                    else:
                        browser_obj.enter_text_id(radar_manage_product_input_email_id, input_email)
                else:
                    raise Exception("Product details not provided")
                sleep(2)
                browser_obj.scroll_into_view(radar_launchpad_cancel_button_id, element_type="id")
                sleep(2)
            if submit:
                browser_obj.click_on_element_id(radar_launchpad_submit_button_id)
                sleep(5)
                browser_obj.click_on_element_id(radar_launchpad_cancel_button_id)
            else:
                browser_obj.click_on_element_id(radar_launchpad_cancel_button_id)
            return 0
        except Exception as err:
            try:
                browser_obj.click_on_element_id(radar_launchpad_cancel_button_id)
            except Exception as inner_err:
                Log.warn("Unable to close the Manage Product Form: {}".format(inner_err))
                return ProtetoException(err)

    @staticmethod
    def launchpad_manage_component(portal, product_xpath, component_xpath, component_long_name, component_short_name,
                                   create_new_component, update_component, submit):
        """
        This method opens Manage Components Form in Radar.
        Args:
            portal (.portal.RadarPortal): Radar Portal Object.
            product_xpath (string): xpath of the Product for which component needs to created/updated.
            component_xpath (string): xpath of the Component which needs to be updated.
            component_long_name (string): Long Name of the Component.
            component_short_name (string): Short Name of the Component.
            create_new_component (boolean): Set to True if creating a new component.
            update_component (boolean): Set to True if updating an existing component.
            submit (boolean): Set to True if want to submit the changes.

        Returns:
            0 if successful.
            ProtetoException if there is any error.

        """
        browser_obj = portal.get_browser()
        try:
            Log.info("-- launchpad_manage_component() --")
            browser_obj.click_on_element_id(radar_manage_component_form_id)
            sleep(2)
            if product_xpath is not None:
                browser_obj.click_on_element_xpath(product_xpath)
            else:
                raise Exception("Product xpath not provided for managing component")

            if create_new_component:
                sleep(2)
                if component_long_name is not None and component_short_name is not None:
                    browser_obj.enter_text_id(radar_manage_component_short_name_id, component_short_name)
                    browser_obj.enter_text_id(radar_manage_component_long_name_id, component_long_name)
                    sleep(3)
                    browser_obj.scroll_into_view(radar_launchpad_cancel_button_id, element_type="id")
                    sleep(3)
                else:
                    raise Exception("New Component details not provided")
            elif update_component:
                if component_xpath is None:
                    raise Exception("Component xpath not provided for managing component")
                browser_obj.click_on_element_xpath(component_xpath)
                sleep(3)
                browser_obj.scroll_into_view(radar_launchpad_cancel_button_id, element_type="id")
                if component_long_name is None:
                    Log.info("Component Long Name is not passed, skipping to update")
                    sleep(2)
                else:
                    browser_obj.enter_text_id(radar_manage_component_long_name_id, component_long_name)
                    sleep(2)
                if component_short_name is None:
                    Log.info("Component Short Name is not passed, skipping to update")
                    sleep(2)
                else:
                    browser_obj.enter_text_id(radar_manage_component_short_name_id, Keys.BACK_SPACE * 25)
                    browser_obj.enter_text_id(radar_manage_component_short_name_id, component_short_name)
                    sleep(2)
                sleep(3)
            if submit:
                browser_obj.click_on_element_id(radar_launchpad_submit_button_id)
                sleep(5)
                browser_obj.click_on_element_id(radar_launchpad_cancel_button_id)
            else:
                browser_obj.click_on_element_id(radar_launchpad_cancel_button_id)
            return 0
        except Exception as err:
            try:
                browser_obj.click_on_element_id(radar_launchpad_cancel_button_id)
            except Exception as inner_err:
                Log.warn("Unable to close the Manage Component Form: {}".format(inner_err))
                return ProtetoException(err)

    @staticmethod
    def launchpad_manage_component_version(portal, product_xpath, component_xpath, component_version_xpath,
                                           active_status, next_build_number, submit):
        """
        This method opens and manages the component version in Radar Launchpad
        Args:
            portal (.portal.RadarPortal): Radar Portal Object.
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
        browser_obj = portal.get_browser()
        try:
            Log.info("-- launchpad_manage_component_version() --")
            browser_obj.click_on_element_id(radar_manage_component_version_form_id)
            sleep(2)
            if product_xpath is not None:
                browser_obj.click_on_element_xpath(product_xpath)
                sleep(2)
            else:
                raise Exception("Product xpath not provided for managing component version")
            if component_xpath is not None:
                browser_obj.click_on_element_xpath(component_xpath)
                sleep(2)
            else:
                raise Exception("Component xpath not provided for managing component version")
            if component_version_xpath is not None:
                browser_obj.click_on_element_xpath(component_version_xpath)
                sleep(2)
            else:
                raise Exception("Component Version xpath not provided for managing component version")
            if not active_status:
                browser_obj.click_on_element_id(radar_disable_component_version_active_status_id)
                sleep(2)
            if next_build_number is not None:
                Log.info("Selecting next build number as {}".format(next_build_number))
                browser_obj.enter_text_id(radar_set_next_build_number_id, next_build_number)
                sleep(2)
            if submit:
                browser_obj.click_on_element_id(radar_launchpad_submit_button_id)
                sleep(5)
                browser_obj.click_on_element_id(radar_launchpad_cancel_button_id)
            else:
                browser_obj.click_on_element_id(radar_launchpad_cancel_button_id)
            return 0
        except Exception as err:
            try:
                browser_obj.click_on_element_id(radar_launchpad_cancel_button_id)
            except Exception as inner_err:
                Log.warn("Unable to close the Manage Component Version Form: {}".format(inner_err))
                return ProtetoException(err)

    @staticmethod
    def launchpad_manage_job(portal, product_xpath, component_xpath, job_xpath, job_name, repository_url,
                             jenkins_file_path, branch, create_new_job, update_job, inactive, submit):
        """
        This method opens Manage Jobs Form in Radar.
        Args:
            portal (.portal.RadarPortal): Radar Portal Object.
            product_xpath (string): xpath of the Product for which job needs to created/updated.
            component_xpath (string): xpath of the Component for which job needs to created/updated.
            job_xpath (string): xpath of the Job which needs to be updated.
            job_name (string): Job Name.
            repository_url (string): Repository URL which contains Jenkinsfile.
            jenkins_file_path (string): Relative Path to Jenkinsfile.
            branch (string): SCM Branch.
            create_new_job (boolean): Set to True if creating a new Job.
            update_job (boolean): Set to True if updating an existing job.
            inactive (boolean): Set to True if jobs needs to made inactive.
            submit (boolean): Set to True if want to submit the changes.

        Returns:
            0 if successful.
            ProtetoException if there is any error.

        """
        browser_obj = portal.get_browser()
        try:
            Log.info("-- launchpad_manage_job() --")
            browser_obj.click_on_element_id(radar_manage_job_form_id)
            sleep(1)
            browser_obj.scroll_into_view(radar_launchpad_cancel_button_id, element_type="id")
            sleep(1)
            if product_xpath is not None and component_xpath is not None:
                browser_obj.click_on_element_xpath(product_xpath)
                sleep(3)
                browser_obj.click_on_element_xpath(component_xpath)
            else:
                raise Exception("Product and component xpath not provided for managing component")
            if create_new_job:
                sleep(3)
                if job_name is not None and repository_url is not None and jenkins_file_path is not None and \
                        branch is not None:
                    browser_obj.enter_text_id(radar_manage_job_name_id, job_name)
                    browser_obj.click_on_element_xpath(radar_manage_job_select_scm_git_xpath)
                    browser_obj.click_on_element_id(radar_manage_job_pipeline_job_id)
                    browser_obj.enter_text_id(radar_manage_job_repo_url_id, repository_url)
                    browser_obj.enter_text_id(radar_manage_job_jenkins_file_path_id, jenkins_file_path)
                    browser_obj.enter_text_id(radar_manage_job_scm_branch_id, branch)
                    sleep(5)
                else:
                    raise Exception("New Job Details not provided for managing component")
            elif update_job:
                if job_xpath is not None:
                    browser_obj.scroll_into_view(radar_launchpad_cancel_button_id)
                    sleep(1)
                    browser_obj.click_on_element_xpath(job_xpath)
                    if job_name is None:
                        Log.info("Job Name is not passed, skipping to update")
                        sleep(2)
                    else:
                        browser_obj.enter_text_id(radar_manage_job_name_id, job_name)
                        sleep(2)
                    if repository_url is None:
                        Log.info("Repository URL is not passed, skipping to update")
                        sleep(2)
                    else:
                        browser_obj.enter_text_id(radar_manage_job_repo_url_id, repository_url)
                        sleep(2)
                    if jenkins_file_path is None:
                        Log.info("Jenkinsfile path is not passed, skipping to update")
                        sleep(2)
                    else:
                        browser_obj.enter_text_id(radar_manage_job_jenkins_file_path_id, jenkins_file_path)
                        sleep(2)
                    if branch is None:
                        Log.info("Branch is not passed, skipping to update")
                        sleep(2)
                    else:
                        browser_obj.enter_text_id(radar_manage_job_scm_branch_id, branch)
                    if inactive:
                        browser_obj.click_on_element_id(radar_change_job_active_status_no_id)
                        sleep(2)
                else:
                    raise Exception("Product details not provided")

                sleep(2)
            if submit:
                browser_obj.click_on_element_id(radar_launchpad_submit_button_id)
                sleep(5)
                browser_obj.click_on_element_id(radar_launchpad_cancel_button_id)
            else:
                browser_obj.click_on_element_id(radar_launchpad_cancel_button_id)
            return 0
        except Exception as err:
            try:
                browser_obj.click_on_element_id(radar_launchpad_cancel_button_id)
            except Exception as inner_err:
                Log.warn("Unable to close the Manage Job Form: {}".format(inner_err))
                return ProtetoException(err)

    @staticmethod
    def launchpad_manage_server(portal, product_name, template_version, vm_size="small",
                                template_name="OrbitMasterLegacy", submit=False):
        """
        This method opens Manage Servers Form in Radar.
        Args:
            portal (.portal.RadarPortal): Radar Portal Object.
            product_name (string): Name of the product for which server needs to be created.
            template_version (string): Template version.
            vm_size (string): Name of the VM Size to be created. Can be either of small, medium, large.
                Letters should be in lowercase. Defaults to small.
            template_name (string): Template Name. Defaults to OrbitMasterLegacy.
            submit (boolean): Set to True if want to submit the changes.


        Returns:
            0 if successful.
            ProtetoException if there is any error.

        """
        browser_obj = portal.get_browser()
        try:
            Log.info("-- launchpad_manage_server() --")
            if product_name is not None and template_version is not None:
                Launchpad.refresh_launchpad_form(portal)
                sleep(1)
                browser_obj.click_on_element_id(radar_manage_server_form_id)
                sleep(3)
                browser_obj.click_on_element_xpath(product_xpath_for_server.format(product_name))
                sleep(2)

                # Check if MM Server already exists, if exists destroy it.
                server_status = Launchpad.launchpad_get_server_status(portal, product_name=product_name)
                if (isinstance(server_status, str) or server_status == 2) and "Server does not exists" \
                        not in server_status:
                    if server_status == 2:
                        Log.debug("Current MM server status is: Error")
                    Log.warn("MM Server already exist, destroying current instance and provisioning a new one")
                    return_status = Launchpad.launchpad_destroy_server(portal, product_name=product_name)
                    if not return_status == 0:
                        raise ProtetoException("Failed to destroy server for the product, can't proceed. "
                                               "Please check Radar UI")

                Launchpad.refresh_launchpad_form(portal)
                sleep(1)
                browser_obj.click_on_element_id(radar_manage_server_form_id)
                sleep(1)
                # Create Server
                browser_obj.click_on_element_xpath(product_xpath_for_server.format(product_name))
                sleep(2)
                browser_obj.click_on_element_xpath(jenkins_template_name_xpath_for_server.format(template_name))
                sleep(2)
                browser_obj.click_on_element_xpath(jenkins_template_version_xpath_for_server.format(template_version))
                sleep(2)
                browser_obj.click_on_element_id(jenkins_vm_size_id_new_server.format(vm_size))
                sleep(2)
            else:
                raise Exception("Product_xpath for managing server not provided for managing component")

            if submit:
                browser_obj.click_on_element_id(radar_launchpad_submit_button_id)
                sleep(2)
                browser_obj.click_on_element_id(radar_manage_server_confirm_button_id)
                sleep(10)

                # After submitting the Create-Server button, fetch the server status before return
                # Also return the new server URL
                Log.debug("Fetching Server Provisioning Status and URL......!")
                server_status = Launchpad.launchpad_get_server_status(portal, product_name=product_name)
                return server_status
        except Exception as err:
            raise ProtetoException(err)
        finally:
            Launchpad.refresh_launchpad_form(portal, current_form_id=radar_manage_server_form_id)

    @staticmethod
    def launchpad_get_server_status(portal, product_name):
        """
        This method checks the status of the Jenkins server for a product.
        Args:
            portal (.portal.RadarPortal): Radar Portal Object.
            product_name (string): Name of the product for which status needs to be checked.

        Returns:
            2 if server status is Error.
            5 if failed to fetch server status in specified time.
            server url: if server exist and status is Ready.

        """
        browser_obj = portal.get_browser()
        try:
            Log.info("-- launchpad_get_server_status() --")
            Launchpad.refresh_launchpad_form(portal)
            browser_obj.click_on_element_id(radar_manage_server_form_id)
            sleep(2)
            browser_obj.click_on_element_xpath(product_xpath_for_server.format(product_name))
            sleep(5)
            if not browser_obj.check_if_element_exists(radar_manage_server_status_xpath):
                return "Server does not exists"
            for i in range(1, 90):
                server_status = browser_obj.get_text_by_xpath(radar_manage_server_status_xpath)
                Log.info(server_status)
                if server_status == 'Error':
                    raise Exception("Server Status is found as Error, coming out")
                if server_status == 'Ready':
                    server_url = browser_obj.get_text_by_xpath(radar_manage_server_jenkins_url_xpath)
                    sleep(3)
                    return server_url
                if not (server_status == 'Ready'):
                    Log.info('--Sleeping for 20 seconds--')
                    sleep(20)
                    browser_obj.click_on_element_id(radar_manage_server_refresh_button_id)
                    continue
            sleep(2)
            return 5
        except Exception as err:
            Log.error(str(err))
            return 2
        finally:
            Launchpad.refresh_launchpad_form(portal, current_form_id=radar_manage_server_form_id)

    @staticmethod
    def launchpad_destroy_server(portal, product_name):
        """
        This method destroys the Jenkins server for a product.
        Args:
            portal (.portal.RadarPortal): Radar Portal Object.
            product_name (string): Name of the product whose server needs to be destroyed.

        Returns:
            0 if server destroyed successfully.
            2 if no server exists and nothing to destroy.
            5 if failed to fetch server status in specified time.

        """
        browser_obj = portal.get_browser()
        try:
            Log.info("-- launchpad_destroy_server() --")
            Launchpad.refresh_launchpad_form(portal)
            browser_obj.click_on_element_id(radar_manage_server_form_id)
            sleep(2)

            browser_obj.click_on_element_xpath(product_xpath_for_server.format(product_name))
            sleep(3)
            exists = browser_obj.check_if_element_exists(radar_manage_server_destroy_server_button_id,
                                                         element_type='id')
            if exists:
                Log.debug("Destroying MM Server")
                for i in range(1, 90):
                    server_status = browser_obj.get_text_by_xpath(radar_manage_server_status_xpath)
                    server_ip_address = browser_obj.get_text_by_xpath(radar_manage_server_ip_value_xpath)
                    if not server_ip_address == 'N/A':
                        if not (server_status == 'Provisioning' or server_status == 'Configuring'):
                            browser_obj.click_on_element_id(radar_manage_server_destroy_server_button_id)
                            sleep(2)
                            browser_obj.click_on_element_id(radar_manage_server_confirm_button_id)
                            sleep(15)
                            return 0
                        else:
                            break
                    else:
                        Log.info('--Sleeping for 20 seconds--')
                        sleep(20)
                        browser_obj.click_on_element_id(radar_manage_server_refresh_button_id)
                        continue
                sleep(2)
                return 5
            else:
                return 2
        except Exception as err:
            Log.error("Unable to destroy server")
            raise ProtetoException(err)
        finally:
            Launchpad.refresh_launchpad_form(portal, current_form_id=radar_manage_server_form_id)

    @staticmethod
    def refresh_launchpad_form(portal, managing_product=False, current_form_id=None):
        sleep(2)
        if managing_product:
            portal.get_browser().click_on_element_id(radar_manage_job_form_id)
        else:
            portal.get_browser().click_on_element_id(radar_manage_product_form_id)
        sleep(2)
        if current_form_id is not None:
            portal.get_browser().click_on_element_id(current_form_id)
            sleep(2)
