__copyright__ = "Copyright 2022, Trellix"
__author__ = "shravan.bommu@trellix.com"

from utils.browser.chrome import Chrome
from lib.cda.portal.config import *
from utils.logger import Log
from lib.cda.portal.create_cda_config import CdaConfig
from lib.cda.portal.edit_cda_config import EditConfig
from selenium.webdriver.common.keys import Keys
from utils.proteto_exception import ProtetoException
from lib.cda.portal.manage_pod import ManagePod

from time import sleep


class PodDetails:

    def __init__(self):
        self.config_id = None
        self.config_name = None
        self.job_id = None
        self.pod_status = None
        self.requester = None
        self.pod_num = None
        self.created_time = None
        self.end_time = None
        self.remaining_lease_time = None
        self.lease_details = None


class CdaDashboard:
    """
    Class representing the CDA e-portal. All features and functionality available in e-portal dashboard will be
    represented as functions in this file or any other sub classes.
    """
    def __init__(self, username=None, password=None, environment="Staging", url=None,
                 headless=False, check_browser=False):
        """

        Args:
            username (string): Username with which we should login to the e-portal
            password (string): Password of the user.
            environment (string): Environment in which test run, valid values are
                1. Staging
                2. Production
            url (string): Any custom url which should be tested. When url is provided, environment argument
                will not be considered. (like cda on cda)
            headless (boolean): If true we will not open the browser and continue the operations in background.
            check_browser (boolean): Boolean value that tells whether or not we need to check chrome driver.
                Defaults to *False*
        """
        Log.info("-- CdaPortal() --")
        if url is not None:
            self.__url = url
        elif environment.lower() == 'production':
            self.__url = production_url
        else:
            self.__url = staging_url
        self.__username = username
        self.__password = password
        self.__browser = Chrome(headless=headless, check_browser=check_browser)
        self.__browser.maximize()
        self.__logged_in = None
        self.__browser.open_page(self.get_login_url() + cda_dev_login_url_endpoint)
        self.__login()
        self.__check_and_reload()

        self.__is_closed = False

    def get_login_url(self):
        """
        An internal function that will form the url that will be used to open CDA e-portal initially.
        Returns:
            *login url* that will be used to open e-portal.
        """
        url = self.get_url().replace('/dashboard', '')
        return url

    def get_url(self):
        return self.__url

    def __login(self):
        self.get_browser().enter_text_xpath(dev_login_username_xpath, self.__username)
        self.get_browser().enter_text_xpath(dev_login_password_xpath, self.__password)
        self.get_browser().click_on_element_xpath(dev_login_submit_xpath)
        sleep(5)
        self.get_browser().open_page(self.get_login_url() + cda_dashboard_url_endpoint)
        sleep(5)

    def get_browser(self):
        return self.__browser

    def __check_and_reload(self):
        """
        A internal helper function that can be used to reload CDA ePortal if the page is not loaded properly.
         It retries up to 5 times.
        Returns:
            0 if the CDA ePortal is loaded properly
            ProtetoException if CDA ePortal is not loaded properly
        """
        Log.info("-- __check_and_reload() --")
        i = 5
        while i > 0:
            status = self.is_logged_in(force=True)
            if not status:
                self.get_browser().refresh()
            else:
                return 0
            i -= 1
        return ProtetoException('CDA ePortal not loaded properly')

    def is_logged_in(self, force=False):
        """
        Function that can be used to check if user is logged in or not
        Args:
            force (boolean): If True it checks for an element in browser that will be available only when user is
                logged in. If False we return the current value of the attribute. Defaults to *False*

        Returns:
            *True* if user is logged in
            *False* if user is not logged in

        """
        Log.info("-- is_logged_in() --")
        if not force and self.__logged_in is not None:
            return self.__logged_in
        else:
            element = self.get_browser().find_by_attribute('id', "fab", 'title',
                                                           "Select an item to create")
            if len(element) < 1:
                self.__logged_in = False
                return False
            else:
                self.__logged_in = True
                return True

    def create_config(self, input_dict, dashboard=True):
        """
        This function can be used to create CDA config in e-Portal.
        Args:
            input_dict (dict): A python dictionary with values that will be required for fields present in
                create config page of e-portal. Below is sample for the same.

            {'config_name': "Test-Sel-Bal", "pod_re_use": True, "stored_pods_count": 1, 'test_suites': 'All',
             'pod_type': 'GENERIC_ONPREM', 'machine_template': 'ePO Only - Minimal Windows Clients',
             'software': {"Default_With_Specific_version": {"Python": "2.7.13.*", "EPO": "5.10.0.*",
             "Corretto": "1.8.0.*" , "Chrome": "54.0.2840.24", "TortoiseSVN": "1.9.4.*", "WinSCP": "5.15.4.*",
             "VMRC": "10.0.6.*" , "NativeRestAgent": "2.3.0.*", "AASDKbld": "2.3.0.*",
             "InteropTool": "2.3.0.*", "TEF": "5.3.0.*" , "MISDevTools": "1.2.0.*", "Git": "2.18.0.1",
             "CDAWrappers": "1.0.0.*"}}, 'machines': {"CONTROLLER": {"Count": 1}, "CentOS 7.3": {"Count": 1}}
            }
            dashboard (boolean): Input param for config create using dashboard or classic view
        Returns:
            Config ID of the new config if this function passes.

        """
        Log.info("-- create_config() --")
        output = CdaConfig.create_config(self, input_dict,dashboard)
        if isinstance(output, ProtetoException):
            return output
        self.filter_config_name(input_dict['config_name'])
        self.check_data_loading()
        self.refresh_configurations()
        return self.__is_config_name_filtred(input_dict['config_name'])

    def edit_config(self, input_dict):
        """
        This function used to edit a CDA Config.
        All other sub modules called from here.
        Args:
            input_dict (dict): A dict with values required for the edit a cda config
                Example input_dict given in EditConfig.edit_config method.
        Returns:
            Config name: Success
            ProtetoException: Any exception occurred while the test in progress.

        """
        Log.info("-- edit_config() --")
        output = EditConfig.edit_config(self, input_dict)
        if isinstance(output, ProtetoException):
            return output
        self.filter_config_name(input_dict['config_name'])
        return self.__is_config_name_filtred(input_dict['config_name'])

    def refresh_configurations(self):
        """
        Function that can be used to refresh the list of configurations.
        Returns:
            None.
        """
        Log.info("-- refresh_configurations() --")
        self.get_browser().click_using_actions_with_xpath(dashboard_refresh_configurations)
        self.check_data_loading()

    def lease_config(self, config_name=None, config_id=None):
        """Leases a POD from the dashboard.

        This method allows the user to pass either a `config_name` or a `config_id`, or both.
        If both parameters are provided, the method verifies if the `config_id` corresponds to the given `config_name`.

        Args:
            config_name (str, optional): The name of the POD configuration.
            config_id (str, optional): The ID of the POD configuration.

        Returns:
            None
        """
        Log.info("-- lease_pod() --")
        if config_id is None and config_name is None:
            return ProtetoException("config_id and config_name is None provided")
        elif config_name is not None and config_id is not None:
            response_config_name = self.filter_config_id(config_id=config_id)
            if response_config_name != config_name:
                return ProtetoException("Given Config ID {} not corresponds to the give Config name {}".
                                 format(config_id, config_name))
        elif config_name is not None:
            self.filter_config_name(config_name=config_name)
        else:
            self.filter_config_id(config_id=config_id)
        browser = self.get_browser()
        browser.click_on_element_xpath(dashboard_lease_config_xapth)
        browser.click_on_element_xpath(dashboard_yes_button_xpath)
        return 0

    def test_run(self, config_name=None, config_id=None):
        """Leases a POD from the dashboard.

        This method allows the user to pass either a `config_name` or a `config_id`, or both.
        If both parameters are provided, the method verifies if the `config_id` corresponds to the given `config_name`.

        Args:
            config_name (str, optional): The name of the POD configuration.
            config_id (str, optional): The ID of the POD configuration.

        Returns:
            None
        """
        Log.info("-- test_run() --")
        if config_id is None and config_name is None:
            return ProtetoException("config_id and config_name is None provided")
        elif config_name is not None and config_id is not None:
            response_config_name = self.filter_config_id(config_id=config_id)
            if response_config_name != config_name:
                return ProtetoException("Given Config ID {} not corresponds to the give Config name {}".
                                        format(config_id, config_name))
        elif config_name is not None:
            self.filter_config_name(config_name=config_name)
        else:
            self.filter_config_id(config_id=config_id)
        browser = self.get_browser()
        browser.click_using_actions_with_xpath(dashboard_actions_three_dots_xpath)
        sleep(1)
        browser.click_on_element_xpath(dashboard_more_actions_run_tests_xpath)
        sleep(5)
        # work on below
        browser.click_using_actions_with_xpath(dashboard_select_interop_internal_cda_sanity_test_checkbox)
        sleep(1)
        browser.click_on_element_xpath(dashboard_test_run_run_xpath)
        sleep(1)
        browser.click_on_element_xpath(dashboard_yes_button_xpath)
        sleep(3)
        return 0

    def check_data_loading(self):
        """
        This function checks if the the e-portal data is being refreshed/loaded.
        Returns:
            None.
        """
        Log.info("-- check_data_loading() --")
        counter = 0
        while True:
            sleep(3)
            if len(self.get_browser().find_by_class(loading_image_class)) == 0:
                break
            counter += 1
            if counter > 25:
                Log.error("Timeout while waiting for loading bar to disappear")
                break

    def filter_config_name(self, config_name):
        """
        This function will filter a particular config using name and returns the config id of it.
        Args:
            config_name (string): Name of the config to be filtered.

        Returns:
            Id of the config being filtered if the function passes.

        """
        Log.info("-- filter_config_name() --")
        browser = self.get_browser()
        self.check_data_loading()
        browser.scroll_into_view(browser.find_by_xpath(dashboard_configs_grid_table_xpath)[0], use_actions=True)
        sleep(1)
        browser.click_using_actions_with_xpath(dashboard_config_name_menu_filter_xpath)
        sleep(2)
        browser.click_using_actions_with_xpath(filter_sub_menu_xpath)
        sleep(0)
        browser.enter_text_using_actions(Keys.TAB + Keys.TAB + config_name + Keys.ENTER)
        self.check_data_loading()
        sleep(5)  # Its found that sometimes the rows does not load even after the check for data loading is added.
        config_id = self.__is_config_name_filtred(config_name)
        Log.info("config Id for {}: {}".format(config_name, config_id))
        return config_id

    def filter_config_id(self, config_id):
        """
        This Function will filter a config using config id and returns the config name.
        Args:
            config_id (string or int): Id of the config being filtered.

        Returns:
            Name of the Config being filtered if the function passes.
        """
        Log.info("-- filter_config_id() --")
        if isinstance(config_id, int):
            config_id = str(config_id)
        browser = self.get_browser()
        self.check_data_loading()
        browser.scroll_into_view(browser.find_by_xpath(dashboard_configs_grid_table_xpath)[0], use_actions=True)
        sleep(1)
        browser.click_using_actions_with_xpath(dashboard_config_id_menu_filter_xpath)
        sleep(1)
        browser.click_on_element_xpath(filter_sub_menu_xpath)
        sleep(1)
        browser.enter_text_using_actions(Keys.TAB + Keys.TAB + " " + config_id + Keys.ENTER)
        self.check_data_loading()
        config_name = self.__is_config_id_filtred(config_id)
        return config_name

    def __is_config_id_filtred(self, config_id):
        """
        This function will search for a particular config by id from the list of configurations currently
        shown in e-portal.
        Args:
            config_id (string or int): The Id of the config being searched.

        Returns:
            The Name of the config if found.
        """
        Log.info("-- __is_config_id_filtred() --")
        try:
            browser = self.get_browser()
            rows = browser.find_by_xpath(dashboard_configs_grid_table_xpath)
            if isinstance(config_id, int):
                config_id = str(config_id)
            for row in rows:
                columns = browser.find_by_tag_name('td', parent=row)
                if columns[1].text == config_id:
                    return columns[2].text
            return 1
        except Exception as err:
            Log.error("Exception while filter the config Id: {}".format(err))
            return ProtetoException("Exception while filter the config Id: {}".format(err))

    def __is_config_name_filtred(self, config_name):
        """
        This function searches for a particular config by name from the list of configurations currently
        shown in e-portal.
        Args:
            config_name (string): Name of the config being searched .

        Returns:
            The Id of the config if found.

        """
        Log.info("-- __is_config_name_filtred() --")
        try:
            browser = self.get_browser()
            rows = browser.find_by_xpath(dashboard_configs_grid_table_xpath)
            for row in rows:
                columns = browser.find_by_tag_name('td', parent=row)
                if columns[2].text == config_name:
                    return columns[1].text
            return 1
        except Exception as err:
            Log.error("Exception while filter the config Id: {}".format(err))
            return ProtetoException("Exception while filter the config Id: {}".format(err))

    def delete_config_by_name(self, config_name):
        """
        This function will delete a config if its found after filtering the config list using name
        Args:
            config_name (string): Name of the config to be deleted.
        Returns:
            0: if config is deleted.
            1: if error occurs.
            ProtetoException: If there was an error processing your request.
                              (free all active leases before attempting delete))

        """
        Log.info("-- delete_config_name() --")
        browser = self.get_browser()
        config_id = self.filter_config_name(config_name)
        if config_id == 1:
            Log.error("Could not find the given config")
            return 1
        delete_xpath = dashboard_delete_config_id_xpath.format(config_id)
        browser.click_using_actions_with_xpath(delete_xpath)
        sleep(1)
        browser.click_on_element_xpath(dashboard_yes_button_xpath)
        sleep(5)
        self.check_data_loading()
        fail_popup = browser.find_by_class(delete_config_failure_class)
        if len(fail_popup) != 0:
            fail_popup = fail_popup[0]
            fail_popup = fail_popup.text
            Log.error(fail_popup)
            return ProtetoException(fail_popup)
        return 0

    def filter_pod_num(self, pod_num):
        """
        This function will filter a given pod number and returns the config name of pod and status of pod.
        Args:
            pod num (string): Name of the pod number to be filtered.

        Returns:
            PodDetails Object that contains config_id, config_name,job_id,pod_status,requester,
                   pod_num,created_time,end_time,remaining_lease_time,lease_details

        """
        Log.info("-- filter_pod_num() --")
        browser = self.get_browser()
        self.check_data_loading()
        browser.scroll_into_view(browser.find_by_xpath(dashboard_my_pods_grid_table_xpath)[0], use_actions=True)
        sleep(1)
        browser.click_on_element_xpath(dashboard_pod_num_menu_filter_xpath)
        sleep(1)
        browser.click_on_element_xpath(columns_sub_menu_xpath)
        browser.click_on_element_xpath(dashboard_my_pods_columns_config_id_select_xpath)
        browser.click_on_element_xpath(dashboard_my_pods_columns_job_id_id_select_xpath)
        browser.click_on_element_xpath(filter_sub_menu_xpath)
        sleep(1)
        browser.enter_text_using_actions(Keys.TAB + Keys.TAB + pod_num + Keys.ENTER)
        self.check_data_loading()
        sleep(5)  # Its found that sometimes the rows does not load even after the check for data loading is added.
        pod_details = self.get_pod_info_from_my_pods(pod_num)
        Log.info("config Name for {}: {}".format(pod_num, pod_details.config_name))
        return pod_details

    def get_pod_info_from_my_pods(self, pod_num):
        """
       This function searches for a particular config by name from the list of configurations currently
       shown in e-portal.
       Args:
           pod_num (string): Pod Number

       Returns:
           PodDetails Object that contains config_id, config_name,job_id,pod_status,requester,
           pod_num,created_time,end_time,remaining_lease_time,lease_details
       """
        Log.info("-- get_pod_info_from_my_pods() --")
        pod_details = PodDetails()
        pod_details.pod_num = pod_num

        browser = self.get_browser()
        rows = browser.find_by_xpath(dashboard_my_pods_grid_table_xpath)
        for row in rows:
            columns = browser.find_by_tag_name('td', parent=row)
            if columns[0].text == pod_num:
                pod_details.config_id = columns[1].text
                pod_details.config_name = columns[2].accessible_name
                pod_details.pod_status = columns[3].text
                pod_details.requester = columns[4].text
                pod_details.job_id = columns[7].text
                pod_details.created_time = columns[8].text
                pod_details.end_time = columns[10].text
                pod_details.remaining_lease_time = columns[11].text
                browser.click_on_element_xpath(dashboard_my_pods_lease_details_xpath)
                sleep(10)
                pod_details.lease_details = browser.get_text_by_xpath(leases_details_page_xpath)
                browser.enter_text_using_actions(Keys.ESCAPE)
                return pod_details
        return 1

    def delete_pod(self, pod_num, config_name):
        """
          This function delete the pod and confirms pod deletion successful or not
          Args:
              pod_num (string): Pod Number
              config_name (string): config name need to pass to check the pod associate with user given config

          Returns:
              ProTeToException: In case of any failure
              0: If pod deletes successfully.
        """
        pod_details = self.filter_pod_num(pod_num)
        if pod_details.config_name == config_name:
            if pod_details.pod_status == "Ready" or pod_details.pod_status == "Fail":
                browser = self.get_browser()
                browser.click_on_element_xpath(dashboard_my_pods_delete_pod_xpath)
                sleep(0.5)
                browser.click_on_element_xpath(dashboard_yes_button_xpath)
                sleep(0.5)
                browser.click_on_element_xpath(dashboard_my_pods_refresh_xpath)
                sleep(0.5)
                self.check_data_loading()
                fail_popup = browser.find_by_class(delete_config_failure_class)
                if len(fail_popup) != 0:
                    fail_popup = fail_popup[0]
                    fail_popup = fail_popup.text
                    Log.error(fail_popup)
                    return ProtetoException(fail_popup)
                return 0
            else:
                ProtetoException("POD is not in Ready status to delete")
        else:
            ProtetoException("config name not matching with input config name")

    def duplicate_config_by_name(self, config_name, new_config_name, is_template=False):
        """
        A function that can be used to duplicate a CDA Template after filtering the templates by name.
        Args:
            config_name (string): The name of the template to be duplicated.
            new_config_name (string): The name of the new config that will be created
            is_template (Boolean): if supplied config_name is template
        Returns:
            ID of the new Config if pass
            ProtetoException for error

        """
        Log.info("-- duplicate_template_by_name() --")
        self.get_browser().refresh()
        self.show_templates(enable=is_template)
        config_id = self.filter_config_name(config_name)
        if config_id == 1:
            Log.error("Could not find the given config")
            return ProtetoException("Could not find the given config")
        new_config_id = self.__duplicate_config(new_config_name, config_id)
        self.clear_filter_name()
        return new_config_id

    def __duplicate_config(self, new_config_name, config_id):
        """
        Internal helper function that performs required actions to duplicate a template
        Args:
            new_config_name: The name to be given to the new config.

        Returns:
            ID of the new Config if pass
            ProtetoException for error
        """
        browser_object = self.get_browser()
        browser_object.click_using_actions_with_xpath(dashboard_duplicate_config_xapth.format(config_id))
        sleep(1)
        browser_object.enter_text_xpath(duplicate_config_name_xpath, new_config_name)
        browser_object.click_on_element_xpath(duplicate_config_save_xpath)
        sleep(10)
        self.check_data_loading()
        self.clear_filter_id()
        self.clear_filter_name()
        new_config_id = self.filter_config_name(new_config_name)
        return new_config_id

    def clear_filter_id(self):
        """
        Function that can be used to clear filter that is applied against ID columns of Config List Table

        Returns:
            0 for Success
            ProtetoException for Failure

        """
        Log.info("-- clear_filter_id() --")
        browser = self.get_browser()
        browser.refresh()
        self.check_data_loading()
        browser.scroll_into_view(browser.find_by_xpath(dashboard_configs_grid_table_xpath)[0], use_actions=True)
        sleep(1)
        browser.click_using_actions_with_xpath(dashboard_config_id_menu_filter_xpath)
        sleep(1)
        browser.click_on_element_xpath(filter_sub_menu_xpath)
        sleep(1)
        browser.enter_text_using_actions(Keys.TAB * 7 + Keys.ENTER)
        self.check_data_loading()
        return 0

    def clear_filter_name(self):
        """
        Function that can be used to clear filter that is applied against Config Name columns of Config List Table

        Returns:
            0 for Success
            ProtetoException for Failure

        """
        Log.info("-- clear_filter_name() --")
        browser = self.get_browser()
        browser.refresh()
        self.check_data_loading()
        browser.scroll_into_view(browser.find_by_xpath(dashboard_configs_grid_table_xpath)[0], use_actions=True)
        browser.click_using_actions_with_xpath(dashboard_config_name_menu_filter_xpath)
        sleep(2)
        browser.click_using_actions_with_xpath(filter_sub_menu_xpath)
        sleep(1)
        browser.enter_text_using_actions(Keys.TAB * 7 + Keys.ENTER)
        self.check_data_loading()

    def show_templates(self, enable=True):
        """
       This function can be used to Show or Hide Templates
       Args:
           enable (Boolean): True/False. If True templates will be displayed

       Returns:
           None
       """
        Log.info("-- show_templates() --")
        browser = self.get_browser()
        browser.scroll_into_view(browser.find_by_xpath(dashboard_configs_grid_table_xpath)[0], use_actions=True)
        checkbox_status = browser.find_by_id(dashboard_include_template_checkbox_status_id)
        if not checkbox_status[0].is_selected() and enable is True:
            browser.click_using_actions_with_xpath(dashboard_include_template_checkbox_xpath)
        elif checkbox_status[0].is_selected() and enable is False:
            browser.click_using_actions_with_xpath(dashboard_include_template_checkbox_xpath)
        else:
            pass
        sleep(5)   # To Refresh/Load to templates
        return checkbox_status[0].is_selected()

    def show_all_configs(self, enable=True):
        """
       This function can be used to Show or Hide Templates
       Args:
           enable (Boolean): True/False. If True All users configs will be displayed

       Returns:
           None
       """
        Log.info("-- show_templates() --")
        browser = self.get_browser()
        browser.scroll_into_view(browser.find_by_xpath(dashboard_configs_grid_table_xpath)[0], use_actions=True)
        checkbox_status = browser.find_by_id(dashboard_all_users_checkbox_status_id)
        if not checkbox_status[0].is_selected() and enable is True:
            browser.click_using_actions_with_xpath(dashboard_all_users_checkbox_xpath)
        elif checkbox_status[0].is_selected() and enable is False:
            browser.click_using_actions_with_xpath(dashboard_all_users_checkbox_xpath)
        else:
            pass
        sleep(5)   # To Refresh/Load to templates
        return checkbox_status[0].is_selected()

    def show_all_users_pods(self, enable=True):
        """
       This function can be used to Show or Hide Templates
       Args:
           enable (Boolean): True/False. If True All users pods will be displayed

       Returns:
           None
       """
        Log.info("-- show_templates() --")
        browser = self.get_browser()
        browser.scroll_into_view(browser.find_by_xpath(dashboard_my_pods_grid_table_xpath)[0], use_actions=True)
        checkbox_status = browser.find_by_id(dashboard_all_users_pods_checkbox_status_id)
        if not checkbox_status[0].is_selected() and enable is True:
            browser.click_using_actions_with_xpath(dashboard_all_users_pods_checkbox_xpath)
        elif checkbox_status[0].is_selected() and enable is False:
            browser.click_using_actions_with_xpath(dashboard_all_users_pods_checkbox_xpath)
        else:
            pass
        sleep(5)  # To Refresh/Load to templates
        return checkbox_status[0].is_selected()

    def show_include_token_shared_configs(self, enable=True):
        """
       This function can be used to Show or Hide Templates
       Args:
           enable (Boolean): True/False. If True templates will be displayed

       Returns:
           None
       """
        Log.info("-- show_templates() --")
        browser = self.get_browser()
        browser.scroll_into_view(browser.find_by_xpath(dashboard_configs_grid_table_xpath)[0], use_actions=True)
        checkbox_status = browser.find_by_id(dashboard_include_token_shared_checkbox_status_id)
        if not checkbox_status[0].is_selected() and enable is True:
            browser.click_using_actions_with_xpath(dashboard_include_token_shared_checkbox_xpath)
        elif checkbox_status[0].is_selected() and enable is False:
            browser.click_using_actions_with_xpath(dashboard_include_token_shared_checkbox_xpath)
        else:
            pass
        sleep(5)  # To Refresh/Load to templates
        return checkbox_status[0].is_selected()

    def show_include_shared_automations(self, enable=True):
        """
       This function can be used to Show or Hide Templates
       Args:
           enable (Boolean): True/False. If True templates will be displayed

       Returns:
           None
       """
        Log.info("-- show_templates() --")
        browser = self.get_browser()
        browser.scroll_into_view(browser.find_by_xpath(dashboard_automations_grid_table_xpath)[0], use_actions=True)
        checkbox_status = browser.find_by_id(dashboard_include_shared_automations_checkbox_status_id)
        if not checkbox_status[0].is_selected() and enable is True:
            browser.click_using_actions_with_xpath(dashboard_include_shared_automations_checkbox_xpath)
        elif checkbox_status[0].is_selected() and enable is False:
            browser.click_using_actions_with_xpath(dashboard_include_shared_automations_checkbox_xpath)
        else:
            pass
        sleep(5)  # To Refresh/Load to templates
        return checkbox_status[0].is_selected()

    def show_all_users_automations(self, enable=True):
        """
       This function can be used to Show or Hide Templates
       Args:
           enable (Boolean): True/False. If True templates will be displayed

       Returns:
           None
       """
        Log.info("-- show_templates() --")
        browser = self.get_browser()
        browser.scroll_into_view(browser.find_by_xpath(dashboard_automations_grid_table_xpath)[0], use_actions=True)
        checkbox_status = browser.find_by_id(dashboard_include_all_users_automations_checkbox_status_id)
        if not checkbox_status[0].is_selected() and enable is True:
            browser.click_using_actions_with_xpath(dashboard_include_all_users_automations_checkbox_xpath)
        elif checkbox_status[0].is_selected() and enable is False:
            browser.click_using_actions_with_xpath(dashboard_include_all_users_automations_checkbox_xpath)
        else:
            pass
        sleep(5)  # To Refresh/Load to templates
        return checkbox_status[0].is_selected()

    def get_cda_config_page_url(self):
        """
        Function that will return the url of the CDA Config Page
        Returns:
            Url of the cda config page
        """
        return self.get_login_url() + cda_config_url_endpoint_actions

    def hide_nav_bar(self):
        """
        Function to hide the navigation bar of e-Portal to avoid accidental clicks.
        Returns:
            None
        """
        browser = self.get_browser()
        browser.execute_script(hide_nav_bar_script)

    def close(self):
        """
        Function that can be used to close the browser (and the driver).
        Returns:
            None
        """
        Log.info("-- close() --")
        self.get_browser().close()
        self.__is_closed = True
