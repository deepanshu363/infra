__copyright__ = "Copyright 2020, McAfee"
__author__ = "balu_thomas@mcafee.com"

from utils.browser.chrome import Chrome
from lib.cda.portal.config import *
from utils.logger import Log
from lib.cda.portal.create_cda_config import CdaConfig
from lib.cda.portal.edit_cda_config import EditConfig
from selenium.webdriver.common.keys import Keys
from utils.proteto_exception import ProtetoException
from lib.cda.portal.manage_pod import ManagePod

from time import sleep


class CdaPortal:
    """
    Class representing the CDA e-portal. All features and functionality available in e-portal will be represented as
    functions in this file or any other sub classes.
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

    def __login(self):
        self.get_browser().enter_text_xpath(dev_login_username_xpath, self.__username)
        self.get_browser().enter_text_xpath(dev_login_password_xpath, self.__password)
        self.get_browser().click_on_element_xpath(dev_login_submit_xpath)
        sleep(5)
        self.get_browser().open_page(self.get_login_url() + cda_config_url_endpoint)
        sleep(5)
        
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
            if not self.is_logged_in(force=True):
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
            element = self.get_browser().find_by_attribute('class', 'k-button', 'onclick', create_config_button_prop)
            if len(element) < 1:
                self.__logged_in = False
                return False
            else:
                self.__logged_in = True
                return True

    def get_browser(self):
        return self.__browser

    def get_url(self):
        return self.__url

    def get_username(self):
        return self.__username

    def get_password(self):
        return self.__password

    def is_closed(self):
        return self.__is_closed

    def get_login_url(self):
        """
        An internal function that will form the url that will be used to open CDA e-portal initially.
        Returns:
            *login url* that will be used to open e-portal.
        """
        url = self.get_url().replace('/Provisioning/CDAConfig', '')
        return url
        # TODO
        # TODO
        # Commenting this out. IF we switch back to normal login we may have to enable this block again.
        # Can be removed after we get confirmation that cda works fine with SSO
        # if self.get_username() is not None and self.get_password() is not None:
        #     if 'https://' in url:
        #         url = url.replace("https://", "https://" + self.get_username() + ":" + self.get_password() + "@")
        #     elif 'http://' in url:
        #         url = url.replace("http://", "http://" + self.get_username() + ":" + self.get_password() + "@")
        #     else:
        #         url = self.get_username() + ":" + self.get_password() + "@" + url
        # return url

    def close(self):
        """
        Function that can be used to close the browser (and the driver).
        Returns:
            None
        """
        Log.info("-- close() --")
        self.get_browser().close()
        self.__is_closed = True

    def create_config(self, input_dict):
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

        Returns:
            Config ID of the new config if this function passes.

        """
        Log.info("-- create_config() --")
        output = CdaConfig.create_config(self, input_dict)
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
        self.get_browser().click_on_element_xpath(refresh_configurations)
        self.check_data_loading()

    def refresh_templates(self):
        """
        Function that can be used to refresh the list of templates.
        Returns:
            None.
        """
        Log.info("-- refresh_templates() --")
        self.get_browser().click_on_element_xpath(refresh_templates_xpath)
        self.check_data_loading()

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
        browser.scroll_into_view(browser.find_by_xpath(filter_by_name_xpath)[0], use_actions=True)
        sleep(1)
        browser.click_on_element_xpath(filter_by_name_xpath)
        sleep(1)
        browser.click_on_element_xpath(filter_sub_menu_xpath)
        sleep(1)
        browser.enter_text_using_actions(Keys.TAB + Keys.TAB + config_name + Keys.ENTER)
        self.check_data_loading()
        sleep(5)  # Its found that sometimes the rows does not load even after the check for data loading is added.
        config_id = self.__is_config_name_filtred(config_name)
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
        browser.scroll_into_view(browser.find_by_xpath(filter_by_id_xpath)[0], use_actions=True)
        sleep(1)
        browser.click_on_element_xpath(filter_by_id_xpath)
        sleep(1)
        browser.click_on_element_xpath(filter_sub_menu_xpath)
        sleep(2)
        browser.enter_text_using_actions(Keys.TAB + Keys.TAB + " " + config_id + Keys.ENTER)
        self.check_data_loading()
        config_name = self.__is_config_id_filtred(config_id)
        return config_name

    def filter_template_name(self, template_name):
        """
        This function will filter a particular template using name and returns the template id of it.
        Args:
            template_name (string): Name of the template to be filtered.

        Returns:
            Id of the template being filtered if the function passes.

        """
        Log.info("-- filter_template_name() --")
        browser = self.get_browser()
        self.check_data_loading()
        browser.click_on_element_xpath(filter_by_name_template_xpath)
        menu = browser.find_by_css_selector(filter_sub_menu_template_css)[1]
        browser.scroll_into_view(menu, use_actions=True)
        browser.click_using_actions(menu)
        browser.enter_text_using_actions(Keys.TAB + Keys.TAB + template_name + Keys.ENTER)
        self.check_data_loading()
        template_id = self.find_template_name(template_name)
        return template_id

    def filter_template_id(self, template_id):
        """
        This Function will filter a template using config id and returns the template name.
        Args:
            template_id (string or int): Id of the template being filtered.

        Returns:
            Name of the template being filtered if the function passes.
        """
        Log.info("-- filter_template_id() --")
        if isinstance(template_id, int):
            template_id = str(template_id)
        browser = self.get_browser()
        self.check_data_loading()
        browser.click_on_element_xpath(filter_by_id_template_xpath)
        menu = browser.find_by_css_selector(filter_sub_menu_template_css)[1]
        browser.scroll_into_view(menu, use_actions=True)
        browser.click_using_actions(menu)
        browser.enter_text_using_actions(Keys.TAB + Keys.TAB + " " + template_id + Keys.ENTER)
        self.check_data_loading()
        template_name = self.find_template_id(template_id)
        return template_name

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

    def __is_config_name_filtred(self, config_name):
        """
        This function searches for a particular config by name from the list of configurations currently
        shown in e-portal.
        Args:
            config_name (string): Name of the config being searched .

        Returns:
            The Id of the config if found.

        """
        Log.info("-- find_config_name() --")
        browser = self.get_browser()
        rows = browser.find_by_xpath(config_list_xpath)
        for row in rows:
            columns = browser.find_by_tag_name('td', parent=row)
            if columns[3].text == config_name:
                return columns[2].text
        return 1

    def __is_config_id_filtred(self, config_id):
        """
        This function will search for a particular config by id from the list of configurations currently
        shown in e-portal.
        Args:
            config_id (string or int): The Id of the config being searched.

        Returns:
            The Name of the config if found.
        """
        Log.info("-- find_config_id() --")
        browser = self.get_browser()
        rows = browser.find_by_xpath(config_list_xpath)
        if isinstance(config_id, int):
            config_id = str(config_id)
        for row in rows:
            columns = browser.find_by_tag_name('td', parent=row)
            if columns[2].text == config_id:
                return columns[3].text
        return 1

    def find_template_name(self, template_name):
        """
        This function searches for a particular template by name from the list of templates currently
        shown in e-portal.
        Args:
            template_name (string): Name of the template being searched .

        Returns:
            The Id of the template if found.

        """
        Log.info("-- find_template_name() --")
        browser = self.get_browser()
        rows = browser.find_by_xpath(template_list_xpath)
        for row in rows:
            columns = browser.find_by_tag_name('td', parent=row)
            if columns[3].text == template_name:
                return columns[2].text
        return 1

    def find_template_id(self, template_id):
        """
        This function will search for a particular template by id from the list of templates currently
        shown in e-portal.
        Args:
            template_id (string or int): The Id of the template being searched.

        Returns:
            The Name of the template if found.
        """
        Log.info("-- find_template_id() --")
        browser = self.get_browser()
        rows = browser.find_by_xpath(template_list_xpath)
        if isinstance(template_id, int):
            template_id = str(template_id)
        for row in rows:
            columns = browser.find_by_tag_name('td', parent=row)
            if columns[2].text == template_id:
                return columns[3].text
        return 1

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
        delete_id = delete_config_id.format(config_id)
        delete_element = browser.find_by_id(delete_id)
        if len(delete_element) != 1:
            Log.error("Could not find the delete link for the config, or many delete links found.")
            return 1
        delete_element = delete_element[0]
        browser.click_using_actions(delete_element)
        browser.accept_alert(confirm_text=delete_alert_text.format(config_id))
        sleep(5)
        self.check_data_loading()
        fail_popup = browser.find_by_class(delete_config_failure_class)
        if len(fail_popup) != 0:
            fail_popup = fail_popup[0]
            fail_popup = fail_popup.text
            Log.error(fail_popup)
            return ProtetoException(fail_popup)
        return 0

    def hide_nav_bar(self):
        """
        Function to hide the navigation bar of e-Portal to avoid accidental clicks.
        Returns:
            None
        """
        browser = self.get_browser()
        browser.execute_script(hide_nav_bar_script)

    def duplicate_config_by_name(self, config_name, new_config_name):
        """
        A function that can be used to duplicate a CDA Config after filtering the configs by name.
        Args:
            config_name (string): The name of the config to be duplicated.
            new_config_name (string): The name of the new config that will be created

        Returns:
            ID of the new Config if pass
            ProtetoException for error

        """
        Log.info("-- duplicate_config_by_name() --")
        self.get_browser().refresh()
        config_id = self.filter_config_name(config_name)
        if config_id == 1:
            Log.error("Could not find the given config")
            return ProtetoException("Could not find the given config")
        return self.__duplicate_config(config_id, new_config_name)

    def duplicate_config_by_id(self, config_id, new_config_name):
        """
        A function that can be used to duplicate a CDA Config after filtering the configs by id.
        Args:
            config_id (string or int): The name of the config to be duplicated.
            new_config_name (string): The name of the new config that will be created

        Returns:
            ID of the new Config if pass
            ProtetoException for error

        """
        Log.info("-- duplicate_config_by_id() --")
        self.get_browser().refresh()
        config_name = self.filter_config_id(config_id)
        if config_name == 1:
            Log.error("Could not find the given config")
            return ProtetoException("Could not find the given config")
        return self.__duplicate_config(config_id, new_config_name)

    def __duplicate_config(self, config_id, new_config_name):
        """
        Internal helper function that performs required actions to duplicate a config
        Args:
            config_id (string or int): The ID of the config to be duplicated
            new_config_name: The name to be given to the new config.

        Returns:
            ID of the new Config if pass
            ProtetoException for error
        """
        browser_object = self.get_browser()
        link_list = browser_object.find_by_attribute('tag_name', 'a',
                                                     'onclick', duplicate_config_text.format(config_id))
        if len(link_list) < 1:
            Log.error("Could not find Duplicate Link")
            return ProtetoException("Could not find Duplicate Link")
        link_list[0].click()
        browser_object.enter_text_xpath(duplicate_config_name_xpath, new_config_name)
        browser_object.click_on_element_xpath(duplicate_config_save_xpath)
        sleep(10)
        self.check_data_loading()
        self.clear_filter_id()
        self.clear_filter_name()
        new_config_id = self.filter_config_name(new_config_name)
        return new_config_id

    def duplicate_template_by_name(self, template_name, new_config_name):
        """
        A function that can be used to duplicate a CDA Template after filtering the templates by name.
        Args:
            template_name (string): The name of the template to be duplicated.
            new_config_name (string): The name of the new config that will be created

        Returns:
            ID of the new Config if pass
            ProtetoException for error

        """
        Log.info("-- duplicate_template_by_name() --")
        self.get_browser().refresh()
        template_id = self.filter_template_name(template_name)
        if template_id == 1:
            Log.error("Could not find the given template")
            return ProtetoException("Could not find the given config")
        new_config_id = self.__duplicate_template(template_id, new_config_name)
        self.clear_template_filter_name()
        return new_config_id

    def duplicate_template_by_id(self, template_id, new_config_name):
        """
        A function that can be used to duplicate a CDA Template after filtering the templates by id.
        Args:
            template_id (string or int): The name of the template to be duplicated.
            new_config_name (string): The name of the new config that will be created

        Returns:
            ID of the new Config if pass
            ProtetoException for error

        """
        Log.info("-- duplicate_template_by_id() --")
        self.get_browser().refresh()
        template_name = self.filter_template_id(template_id)
        if template_name == 1:
            Log.error("Could not find the given template")
            return ProtetoException("Could not find the given template")
        new_config_id = self.__duplicate_template(template_id, new_config_name)
        self.clear_template_filter_id()
        return new_config_id

    def __duplicate_template(self, template_id, new_config_name):
        """
        Internal helper function that performs required actions to duplicate a template
        Args:
            template_id (string or int): The ID of the template to be duplicated
            new_config_name: The name to be given to the new config.

        Returns:
            ID of the new Config if pass
            ProtetoException for error
        """
        browser_object = self.get_browser()
        link_list = browser_object.find_by_attribute('tag_name', 'a',
                                                     'onclick', duplicate_template_text.format(template_id))
        if len(link_list) < 1:
            Log.error("Could not find Duplicate Link")
            return ProtetoException("Could not find Duplicate Link")
        link_list[0].click()
        browser_object.enter_text_xpath(duplicate_template_name_xpath, new_config_name)
        browser_object.click_on_element_xpath(duplicate_template_save_xpath)
        sleep(10)
        self.check_data_loading()
        self.clear_filter_id()
        self.clear_filter_name()
        new_config_id = self.filter_config_name(new_config_name)
        self.clear_filter_name()
        return new_config_id

    def clear_filter_id(self):
        """
        Function that can be used to clear filter that is applied against ID columns of Config List Table

        Returns:
            0 for Success
            ProtetoException for Failure

        """
        Log.info("-- clear_filter_id() --")
        browser_object = self.get_browser()
        browser_object.refresh()
        self.check_data_loading()
        browser_object.scroll_into_view(browser_object.find_by_xpath(filter_by_id_xpath)[0], use_actions=True)
        browser_object.click_on_element_xpath(filter_by_id_xpath)
        sleep(2)
        browser_object.click_on_element_xpath(filter_sub_menu_xpath)
        sleep(1)
        browser_object.enter_text_using_actions(Keys.TAB * 4 + Keys.ENTER)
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
        browser_object = self.get_browser()
        browser_object.refresh()
        self.check_data_loading()
        browser_object.scroll_into_view(browser_object.find_by_xpath(filter_by_name_xpath)[0], use_actions=True)
        browser_object.click_on_element_xpath(filter_by_name_xpath)
        sleep(2)
        browser_object.click_on_element_xpath(filter_sub_menu_xpath)
        sleep(1)
        browser_object.enter_text_using_actions(Keys.TAB * 7 + Keys.ENTER)
        self.check_data_loading()

    def clear_template_filter_id(self):
        """
        Function that can be used to clear filter that is applied against ID columns of Template List Table

        Returns:
            0 for Success
            ProtetoException for Failure

        """
        Log.info("-- clear_template_filter_id() --")
        browser_object = self.get_browser()
        browser_object.refresh()
        self.check_data_loading()
        browser_object.scroll_into_view(browser_object.find_by_xpath(filter_by_id_template_xpath)[0], use_actions=True)
        browser_object.click_on_element_xpath(filter_by_id_template_xpath)
        sleep(2)
        menu = browser_object.find_by_css_selector(filter_sub_menu_template_css)[1]
        browser_object.scroll_into_view(menu, use_actions=True)
        sleep(2)
        menu.click()
        buttons = browser_object.find_by_css_selector(clear_filter_id_template_css)
        for button in buttons:
            if button.is_displayed():
                button.click()
                break
        self.check_data_loading()
        return 0

    def clear_template_filter_name(self):
        """
        Function that can be used to clear filter that is applied against Template Name columns of Template List Table

        Returns:
            0 for Success
            ProtetoException for Failure

        """
        Log.info("-- clear_template_filter_id() --")
        browser_object = self.get_browser()
        browser_object.refresh()
        self.check_data_loading()
        browser_object.scroll_into_view(browser_object.find_by_xpath(filter_by_name_template_xpath)[0],
                                        use_actions=True)
        browser_object.click_on_element_xpath(filter_by_name_template_xpath)
        sleep(2)
        menu = browser_object.find_by_css_selector(filter_sub_menu_template_css)[1]
        browser_object.scroll_into_view(menu, use_actions=True)
        sleep(2)
        browser_object.enter_text_using_actions(Keys.TAB * 7 + Keys.ENTER)
        self.check_data_loading()

    def show_all_configs(self, enable):
        """
       This function can be used to Show all configs enable/disable
       Args:
           enable (Boolean): True/False

       Returns:
           None
       """
        Log.info("-- show_all_configs() --")
        browser_obj = self.get_browser()
        checkbox = browser_obj.find_by_xpath(show_all_checkbox_xpath)
        checkbox_hidden_field = browser_obj.find_by_xpath(show_all_checkbox_status_xpath)
        check_box_status = checkbox_hidden_field[0].get_attribute("checked")

        if check_box_status is None:  # checkbox is not currently checked
            if enable is True:
                checkbox[0].click()
        elif enable is False:  # checkbox is currently checked and the caller wants it unchecked
            checkbox[0].click()
        sleep(4)

    def show_templates(self, enable):
        """
       This function can be used to Show or Hide Templates
       Args:
           enable (Boolean): True/False. If True templates will be displayed

       Returns:
           None
       """
        Log.info("-- show_templates() --")
        browser_obj = self.get_browser()
        checkbox = browser_obj.find_by_xpath(show_templates_checkbox_xpath)
        checkbox_hidden_field = browser_obj.find_by_xpath(show_templates_checkbox_status_xpath)
        check_box_status = checkbox_hidden_field[0].get_attribute("checked")

        if check_box_status is None:  # checkbox is not currently checked
            if enable is True:
                checkbox[0].click()
        elif enable is False:  # checkbox is currently checked and the caller wants it unchecked
            checkbox[0].click()
        sleep(4)

    def lease_config_by_id(self, config_id):
        """
        A function that can be used to lease a config after filtering the configs by id.
        Args:
            config_id (string or int): The ID of the config to be leased.

        Returns:
            Job ID of the new Lease Job if pass
            ProtetoException for error

        """
        Log.info("-- lease_config_by_id() --")
        self.get_browser().refresh()
        config_name = self.filter_config_id(config_id)
        if config_name == 1:
            Log.error("Could not find the given config")
            return ProtetoException("Could not find the given config")
        job_id = self.__lease_config(config_id)
        self.clear_filter_id()
        return job_id

    def lease_config_by_name(self, config_name):
        """
        A function that can be used to lease a config after filtering the configs by name.
        Args:
            config_name (string): The name of the config to be leased.

        Returns:
            Job ID of the new Lease Job if pass
            ProtetoException for error

        """
        Log.info("-- lease_config_by_name() --")
        self.get_browser().refresh()
        config_id = self.filter_config_name(config_name)
        if config_id == 1:
            Log.error("Could not find the given config")
            return ProtetoException("Could not find the given config")
        job_id = self.__lease_config(config_id)
        self.clear_filter_name()
        return job_id

    def __lease_config(self, config_id):
        """
        Internal Helper function to a lease a CDA Config by name or id.
        Args:
            config_id (string or int): The ID of the config to be leased

        Returns:
            Job ID of the new lease if pass
            ProtetoException for Error
        """
        Log.info("-- __lease_config() --")
        browser_object = self.get_browser()
        link_list = browser_object.find_by_xpath(lease_config_link_xpath.format(config_id))
        if len(link_list) < 1:
            Log.error("Could not find Lease Link")
            return ProtetoException("Could not find Lease Link")
        link_list[0].click()
        sleep(5)
        override = browser_object.find_by_xpath(override_lease_config_warning_xpath)
        if len(override) >= 1:
            override[0].click()
        counter = 10
        status = None
        while counter:
            sleep(10)
            if len(browser_object.find_by_class(lease_config_success_pop_up_class)):
                status = True
                break
            sleep(10)
            if len(browser_object.find_by_class(lease_config_failure_pop_up_class)):
                status = False
                break
            counter -= 1
        if not status:
            return ProtetoException("There was an error while trying to lease the config")

        browser_object.click_on_element_xpath(config_grid_after_filter_xpath)
        self.check_data_loading()
        browser_object.click_on_element_link_text(config_grid_jobs_link_text)
        self.check_data_loading()
        browser_object.click_on_element_xpath(job_grid_first_row_xpath.format(config_id))
        self.check_data_loading()
        step = browser_object.find_by_xpath(job_grid_steps_xpath.format(config_id))
        if not len(step):
            return ProtetoException("Could not find the Job GUID as Step inspection failed.")
        job_id = browser_object.get_attribute(step[0], 'id')
        job_id = job_id.replace(job_id_grid_replace, '')
        return job_id

    def lease_template_by_id(self, template_id):
        """
        A function that can be used to lease a template after filtering the templates by id.
        Args:
            template_id (string or int): The ID of the template to be leased.

        Returns:
            Job ID of the new Lease Job if pass
            ProtetoException for error

        """
        Log.info("-- lease_template_by_id() --")
        self.get_browser().refresh()
        template_name = self.filter_template_id(template_id)
        if template_name == 1:
            Log.error("Could not find the given template")
            return ProtetoException("Could not find the given template")
        job_id = self.__lease_template(template_id)
        self.clear_template_filter_id()
        return job_id

    def lease_template_by_name(self, template_name):
        """
        A function that can be used to lease a template after filtering the templates by name.
        Args:
            template_name (string): The name of the template to be leased.

        Returns:
            Job ID of the new Lease Job if pass
            ProtetoException for error

        """
        Log.info("-- lease_template_by_name() --")
        self.get_browser().refresh()
        template_id = self.filter_template_name(template_name)
        if template_id == 1:
            Log.error("Could not find the given template")
            return ProtetoException("Could not find the given template")
        job_id = self.__lease_template(template_id)
        self.clear_template_filter_name()
        return job_id

    def __lease_template(self, template_id):
        """
        Internal Helper function to a lease a CDA template by name or id.
        Args:
            template_id (string or int): The ID of the template to be leased

        Returns:
            Job ID of the new lease if pass
            ProtetoException for Error
        """
        Log.info("-- __lease_template() --")
        browser_object = self.get_browser()
        link_list = browser_object.find_by_xpath(lease_template_link_xpath.format(template_id))
        if len(link_list) < 1:
            Log.error("Could not find Lease Link")
            return ProtetoException("Could not find Lease Link")
        link_list[0].click()
        sleep(5)
        override = browser_object.find_by_xpath(override_lease_config_warning_xpath)
        if len(override) >= 1:
            override[0].click()
        counter = 10
        status = None
        while counter:
            sleep(10)
            if len(browser_object.find_by_class(lease_config_success_pop_up_class)):
                status = True
                break
            sleep(10)
            if len(browser_object.find_by_class(lease_config_failure_pop_up_class)):
                status = False
                break
            counter -= 1
        if not status:
            return ProtetoException("There was an error while trying to lease the template")

        browser_object.click_on_element_xpath(template_grid_after_filter_xpath)
        self.check_data_loading()
        browser_object.click_on_element_link_text(config_grid_jobs_link_text)
        self.check_data_loading()
        browser_object.click_on_element_xpath(job_grid_first_row_xpath.format(template_id))
        self.check_data_loading()
        step = browser_object.find_by_xpath(job_grid_steps_xpath.format(template_id))
        if not len(step):
            return ProtetoException("Could not find the Job GUID as Step inspection failed.")
        job_id = browser_object.get_attribute(step[0], 'id')
        job_id = job_id.replace(job_id_grid_replace, '')
        return job_id

    def get_leases(self, config_id):
        """
        Internal helper function that can return the current list of active pods in the config with
        selenium elements.
        Args:
            config_id (int): CDA Config ID

        Returns:
            List of leases(pod numbers)
        """
        Log.info("-- get_leases() --")
        try:
            self.expand_config(config_id)
            self.click_on_leases_tab()
            browser_obj = self.get_browser()
            self.display_all_leases_of_config(config_id=config_id)
            sleep(2)
            leases = []
            rows = len(browser_obj.find_by_xpath(leases_table_xapth.format(config_id)))
            for row in range(rows):
                leases.append(browser_obj.get_text_by_xpath(leases_table_xapth_pod_num.format(config_id, row + 1)))
            return leases
        except Exception as err:
            Log.error("Got Exception while Getting leases config {}".format(config_id))
            return ProtetoException("Got Exception while Getting leases config {}, Err: {}".
                                    format(config_id, err))

    def get_lease_details(self, config_id, pod_num):
        """
        Internal helper function that can return the current list of active pods in the config with
        selenium elements.
        Args:
            config_id (int): CDA Config ID
            pod_num (Str): POD NUM

        Returns:
            lease details of a pod.
        """
        Log.info("-- click_lease_details() --")
        try:
            self.expand_config(config_id)
            self.click_on_leases_tab()
            browser_obj = self.get_browser()
            self.display_all_leases_of_config(config_id)
            sleep(2)
            rows = len(browser_obj.find_by_xpath(leases_table_xapth.format(config_id)))
            for row in range(rows):
                if pod_num == browser_obj.get_text_by_xpath(leases_table_xapth_pod_num.format(config_id, row + 1)):
                    browser_obj.click_on_element_xpath(lease_details_xpath.format(config_id, row + 1))
                    sleep(10)
                    lease_details = browser_obj.get_text_by_xpath(leases_details_page_xpath)
                    return lease_details
        except Exception as err:
            Log.error("Got Exception while Extend config {}".format(config_id))
            return ProtetoException("Got Exception while Extend config {}, Err: {}".
                                    format(config_id, err))

    def display_all_leases_of_config(self, config_id):
        """
        Show all leases for the config in leases tab
        Args:
            config_id (int): CDA config ID

        Returns:
            None
        """
        Log.info("-- display_all_leases_of_config() --")
        browser_obj = self.get_browser()
        lease_items = browser_obj.find_by_xpath(leases_items_per_page_xpath.format(config_id))[0]
        browser_obj.scroll_into_view(lease_items, use_actions=True)
        lease_items.click()
        self.check_data_loading()
        for element in browser_obj.find_by_xpath(leases_all_items_xpath):
            if element.is_displayed():
                element.click()
        self.check_data_loading()

    def display_all_jobs_of_config(self, config_id):
        """
        Show all leases for the config in Jobs tab
        Args:
            config_id (int): CDA config ID

        Returns:
            None
        """
        Log.info("-- display_all_jobs_of_config() --")
        browser_obj = self.get_browser()
        browser_obj.click_on_element_xpath(jobs_items_per_page_xpath.format(config_id))
        self.check_data_loading()
        for element in browser_obj.find_by_xpath(jobs_all_items_xpath):
            if element.is_displayed():
                element.click()
        self.check_data_loading()

    def get_remaining_lease_time(self, config_id, pod_num):
        """
        Internal helper function that can return the current list of active pods in the config with
        selenium elements.
        Args:
            config_id (int): CDA Config ID
            pod_num (Str): POD Number

        Returns:
            ProtetoException  - Fail
            remaining_lease_time  - Success
        """
        Log.info("-- get_remaining_lease_time() --")
        try:
            self.expand_config(config_id)
            self.click_on_leases_tab()
            browser_obj = self.get_browser()
            self.display_all_leases_of_config(config_id=config_id)
            sleep(2)
            rows = len(browser_obj.find_by_xpath(leases_table_xapth.format(config_id)))
            for row in range(rows):
                if pod_num == browser_obj.get_text_by_xpath(leases_table_xapth_pod_num.format(config_id, row + 1)):
                    xpath = remaining_lease_time_xapth.format(config_id, row + 1)
                    remaining_lease_time = browser_obj.get_text_by_xpath(xpath)
                    return remaining_lease_time
        except Exception as err:
            Log.error("Got Exception while Getting remaining lease time Config: {} POD: {} Error: {}".
                      format(config_id, pod_num, err))
            return ProtetoException("Got Exception while Getting remaining lease time Config: {} POD: {} Error: {}".
                                    format(config_id, pod_num, err))

    def extend_the_lease(self, config_id, job_id):
        """
           Internal helper function that can return the current list of active pods in the config with
           selenium elements.
           Args:
               config_id (int): CDA Config ID
               job_id (.str): GUiD

           Returns:
               1  - Fail
               0  - Success
        """
        Log.info("-- extend_the_lease() --")
        try:
            self.expand_config(config_id)
            self.click_on_leases_tab()
            browser_obj = self.get_browser()
            self.display_all_leases_of_config(config_id=config_id)
            sleep(2)
            extend_url = self.get_login_url().replace("/Provisioning/CDAConfig", "") + extend_lease_link_xpath.format(
                job_id)
            extend_element = browser_obj.find_by_attribute('tag_name', 'a', 'href', extend_url)
            if len(extend_element) < 1:
                Log.error("Could not find the Extend link for the config")
                return ProtetoException("Could not find the Extend link for the config: {} GUID {}".
                                        format(config_id, job_id))
            extend_element = extend_element[0]
            browser_obj.click_using_actions(extend_element)
            sleep(2)
            browser_obj.click_on_element_xpath(yes_button_xpath)
            return 0
        except Exception as err:
            Log.error("Got Exception while Extend config {} JOBID {}".format(config_id, job_id))
            return ProtetoException("Got Exception while extend lease time Config: {} GUID {} Error: {}".
                                    format(config_id, job_id, err))

    def free_the_lease(self, config_id, job_id):
        """
           Internal helper function that can return the current list of active pods in the config with
           selenium elements.
           Args:
               config_id (int): CDA Config ID
               job_id (.str): GUiD

           Returns:
               1  - Fail
               0  - Success
        """
        Log.info("-- free_the_lease() --")
        try:
            self.expand_config(config_id)
            self.click_on_leases_tab()
            browser_obj = self.get_browser()
            self.display_all_leases_of_config(config_id=config_id)
            sleep(2)
            free_lease_url = self.get_login_url().replace("/Provisioning/CDAConfig", "") + free_lease_link_xpath.format(
                job_id)
            free_lease_element = browser_obj.find_by_attribute('tag_name', 'a', 'href', free_lease_url)
            if len(free_lease_element) < 1:
                Log.error("Could not find the Free link for the config")
                return ProtetoException("Could not find the Free link for the config")
            free_lease_element = free_lease_element[0]
            browser_obj.click_using_actions(free_lease_element)
            sleep(2)
            browser_obj.click_on_element_xpath(yes_button_xpath)
            self.check_data_loading()
            return 0
        except Exception as err:
            Log.error("Got Exception while Freeing config {} JOBID {}".format(config_id, job_id))
            return ProtetoException("Got Exception while freeing the lease Config: {} GUID {} Error: {}".
                                    format(config_id, job_id, err))

    def expand_config(self, config_id=None, config_name=None):
        """
        Expand Config
        Args:
               config_id (int): CDA Config ID
               config_name (.str): config_name
           Returns:
               0  - Success
        """
        Log.info("-- expand_config() --")
        self.show_all_configs(enable=True)
        if config_id is not None:
            self.filter_config_id(config_id)
        else:
            self.filter_config_name(config_name)
        self.get_browser().click_on_element_xpath(expand_config_xpath)
        sleep(3)
        return 0

    def click_on_leases_tab(self):
        """
        click_on_leases_tab
        Returns:
            0  - Success
        """
        Log.info("-- click_on_leases_tab() --")
        self.get_browser().click_on_element_xpath(leases_tab_xpath)
        sleep(5)
        return 0

    def click_on_jobs_tab(self):
        """
        click_on_jobs_tab
        Returns:
            0  - Success
        """
        Log.info("-- click_on_jobs_tab() --")
        self.get_browser().click_on_element_xpath(Jobs_tab_xpath)
        sleep(5)
        return 0

    def get_leases_using_jobs_tab(self, config_id):
        """
        Internal helper function that can return the current list of active pods in the config with
        selenium elements.
        Args:
            config_id (int): CDA Config ID

        Returns:
            List of leases(pod numbers)
        """
        Log.info("-- get_leases_using_jobs_tab() --")
        try:
            self.expand_config(config_id)
            self.click_on_jobs_tab()
            browser_obj = self.get_browser()
            leases = []
            sleep(2)
            self.display_all_jobs_of_config(config_id=config_id)
            rows = len(browser_obj.find_by_xpath(jobs_table_row_xpath.format(config_id)))
            for row in range(rows):
                leases.append(browser_obj.get_text_by_xpath(jobs_table_xapth_pod_num.format(config_id, row + 1)))

            return leases
        except Exception as err:
            Log.error("Got Exception while Getting leases using job tab Config: {}".format(config_id))
            return ProtetoException("Got Exception while Getting leases using job tab Config: {} ,"
                                    "Err: {} ".format(config_id, err))

    def click_on_test_results(self, config_id, job_id):
        """
           Internal helper function that can return the current list of active pods in the config with
           selenium elements.
           Args:
               config_id (int): CDA Config ID
               job_id (.str): GUiD

           Returns:
               1  - Fail
               0  - Success
        """
        Log.info("-- click_on_test_results() --")
        try:
            self.expand_config(config_id)
            self.click_on_jobs_tab()
            browser_obj = self.get_browser()
            sleep(2)
            self.display_all_jobs_of_config(config_id=config_id)
            sleep(5)
            test_result_url = \
                self.get_login_url().replace("/Provisioning/CDAConfig", "") + \
                jobs_test_results_href_xpath.format(job_id)
            edit_element = browser_obj.find_by_attribute('tag_name', 'a', 'href', test_result_url)
            if len(edit_element) < 1:
                Log.error("Could not find the Test Results link for the config")
                return ProtetoException("Could not find the Test Results link for the config")
            edit_element = edit_element[0]
            browser_obj.click_using_actions(edit_element)
            sleep(3)
            return 0
        except Exception as err:
            Log.error("Got Exception while click_on_test_results Config: {0} Guid: {1}. {2}".format(config_id,
                                                                                                    job_id, err))
            return ProtetoException("Got Exception while click_on_test_results Config: {} Guid: {}".
                                    format(config_id, job_id))

    def click_on_manage_link(self, config_id, job_id):
        """
           Function to open the manage link of a pod
           Args:
               config_id (int): CDA Config ID
               job_id (string): GUiD

           Returns:
               1  - Fail
               lib.cda.portal.manage_pod.ManagePod Object
        """
        Log.info("-- click_on_manage_link() --")
        try:
            self.expand_config(config_id)
            self.click_on_leases_tab()
            browser_obj = self.get_browser()
            self.display_all_leases_of_config(config_id=config_id)
            sleep(2)
            manage_url = self.get_login_url().replace("/Provisioning/CDAConfig", "") + leases_manage_link_xpath.format(
                job_id)
            manage_element = browser_obj.find_by_attribute('tag_name', 'a', 'href', manage_url)
            if len(manage_element) < 1:
                Log.error("Could not find the Manage link for the config")
                return 1
            manage_element = manage_element[0]
            browser_obj.click_using_actions(manage_element)
            sleep(3)
            return ManagePod(self)
        except Exception as err:
            Log.error("Got Exception while Click On Manage LINK config {0} JOBID {1}. {2}".
                      format(config_id, job_id, err))
            return 1

    def reopen(self):
        """
        Function that will reopen the homepage of CDA ePortal
        Returns:
            0 for success
            ProtetoException in case of error
        """
        Log.info("-- reopen() --")
        try:
            self.get_browser().open_page(self.get_login_url() + cda_config_url_endpoint)
        except Exception as err:
            return ProtetoException("Exception while reopening CDA Homepage. {}".format(err))

    def get_cda_config_page_url(self):
        """
        Function that will return the url of the CDA Config Page
        Returns:
            Url of the cda config page
        """
        return self.get_login_url() + cda_config_url_endpoint_actions

    def __del__(self):
        """
        Destructor of e-Portal class. This will try to close the browser opened by the constructor.
        Returns:
            None
        """
        if not self.is_closed():
            self.close()
