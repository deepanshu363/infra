__copyright__ = "Copyright 2020, McAfee"
__author__ = "balu_thomas@mcafee.com, Shravan_bommu@mcafee.com"

from lib.cda.portal.config import create_config_button_xpath, create_config_name_text_xpath, \
    create_config_pod_re_use_enable_xpath, create_config_stored_pods, create_config_error_class, \
    create_config_save_xpath, create_config_test_suites, create_config_test_suites_list, create_config_pod_type, \
    create_config_pod_type_list, create_config_validation_class, create_config_environment, \
    create_config_machine_templates, create_config_software_table, software_components_table, sw_database_list, \
    create_config_machine_template_list, create_config_machine_table, create_config_table_machine_edit, \
    create_config_table_machine_delete, create_config_add_machine, create_config_machine_name, \
    create_config_machine_list, create_config_machine_quantity, create_config_machine_quantity_input, \
    create_config_machine_update, create_config_test_suites_span, create_config_stored_pods_input, \
    create_config_add_machine_label, software_override_default_button_xpath, software_add_edit_button_xpath, \
    software_add_button_xpath, software_add_name_xpath, software_add_name_list_xpath, software_add_version_xpath, \
    software_add_version_list_xpath, software_add_update_button, software_components_table_row, \
    software_add_promo_state_condition_xpath, software_add_promo_state_xpath, \
    software_add_promo_state_list_xpath, software_add_promo_state_condition_list_xpath, \
    software_add_change_promo_check_xpath, software_add_override_artifact_xpath, software_add_artifact_table, \
    software_add_artifact_table_row, software_add_artifact_edit_xpath, software_add_artifact_machines_xpath, \
    software_add_artifact_machines_list_xpath, software_add_artifact_update_button_xpath, \
    software_add_delete_button_xpath, additional_settings_xpath, additional_settings_add_button_xpath, \
    additional_author_field_xpath, additional_author_list_xpath, add_software_alert_text, \
    additional_setting_table_xapth, \
    additional_setting_delete_button_xpath, additional_setting_test_param_row, authors_list_x_path, \
    author_delete_button_x_path, get_test_suites_list_xpath, test_suite_delete_button_xpath, \
    pod_reuse_checkbox_status_xpath, template_checkbox_status_xpath, template_checkbox_click_xpath, \
    archive_checkbox_status_xpath, archive_checkbox_click_xpath, edit_config_email_checkbox_xpath, \
    edit_config_email_checkbox_status_xpath, new_config_email_checkbox_xpath, new_config_email_checkbox_status_xpath, \
    prevent_archive_checkbox_status_xpath, prevent_archive_checkbox_click_xpath, additional_settings_can_copy_xpath, \
    create_config_pod_location, create_config_pod_location_list,dashboard_create_plus_button_xpath, \
    dashboard_new_configuration_xpath
from utils.logger import Log
from utils.proteto_exception import ProtetoException

from time import sleep
from selenium.webdriver.common.keys import Keys


class CdaConfig:
    """
    Internal Helper class used by *lib.cda.portal.portal.CdaPortal* class. Contains functions related to creation and
    update of a config.
    """

    @staticmethod
    def create_config(portal, input_dict, dashboard=False):
        """
        The internal function that is used to create a cda config through e-portal
        Args:
            portal (lib.cda.portal.portal.CdaPortal or lib.cda.portal.portal.CdaDashboard):
             The cda portal object used to create the config
            input_dict (dict): A dictionary with all values required for creating the config through e-portal

        Returns:
            0 for pass
            1 for failure
        """
        Log.info("-- create_config() --")
        browser_obj = portal.get_browser()
        if dashboard is True:
            browser_obj.click_on_element_xpath(dashboard_create_plus_button_xpath)
            browser_obj.click_on_element_xpath(dashboard_new_configuration_xpath)
        else:
            browser_obj.click_on_element_xpath(create_config_button_xpath)
        output = CdaConfig.set_general_settings(portal, input_dict)
        if isinstance(output, ProtetoException):
            return ProtetoException('Error while setting the general settings.')
        output = CdaConfig.set_environment_topology(portal, input_dict)
        if isinstance(output, ProtetoException):
            return ProtetoException('Error while setting the environment topology.')
        output = CdaConfig.set_software_components(portal, input_dict)
        if isinstance(output, ProtetoException):
            return ProtetoException('Error while setting the software components.')
        output = CdaConfig.set_additional_settings(portal, input_dict)
        if isinstance(output, ProtetoException):
            return ProtetoException('Error while setting the additional settings.')
        output = CdaConfig.set_additional_authors(portal, input_dict)
        if isinstance(output, ProtetoException):
            return ProtetoException('Error while setting the additional authors.')
        output = CdaConfig.email_notification_update(portal, input_dict)
        if isinstance(output, ProtetoException):
            return ProtetoException('Error while setting the email notification update')
        if len(browser_obj.find_by_class(create_config_error_class)) == 0:
            browser_obj.click_on_element_xpath(create_config_save_xpath)
            Log.info("Config Saved")
            portal.check_data_loading()
        else:
            return ProtetoException("Error in Create Config Page.")
        return 0

    @staticmethod
    def set_general_settings(portal, input_dict):
        """
        Internal helper function that sets the fields related to general settings of CDA config
        Args:
            portal (.portal.CdaPortal): CDA Portal object
            input_dict (dict): dict with values to fill in the fields.

        Returns:
            0 for pass
            1 for fail
        """
        Log.info("-- set_general_settings() --")
        browser_obj = portal.get_browser()
        try:
            if 'config_name' in input_dict:
                browser_obj.enter_text_xpath(create_config_name_text_xpath, input_dict['config_name'])
                sleep(5)
                CdaConfig.check_validation_status(portal)
                CdaConfig.check_validation_status(portal)
                Log.info("Config Name Set")
            if 'pod_location' in input_dict:
                CdaConfig.set_pod_location(portal, input_dict)
                Log.info("pod_location Set")
            if 'pod_re_use' in input_dict:
                if input_dict['pod_re_use']:
                    CdaConfig.pod_reuse(portal, enable=True)
                else:
                    CdaConfig.pod_reuse(portal, enable=False)
                browser_obj.click_on_element_xpath(create_config_stored_pods)
                browser_obj.enter_text_xpath(create_config_stored_pods_input,
                                             Keys.BACKSPACE + str(input_dict['stored_pods_count']), clear_field=False)
                Log.info("POD Re-Use Set")
            if 'template' in input_dict:
                if input_dict['template']:
                    CdaConfig.template(portal, enable=True)
                    Log.info("template Enabled")
                else:
                    CdaConfig.template(portal, enable=False)
                    Log.info("template disabled")

            if 'archive' in input_dict:
                if input_dict['archive']:
                    CdaConfig.config_archive(portal, enable=True)
                    Log.info("Archive Enabled")
                else:
                    CdaConfig.config_archive(portal, enable=False)
                    Log.info("Archive disabled")
            if 'prevent_archival' in input_dict:
                if input_dict['prevent_archival']:
                    CdaConfig.prevent_archive(portal, enable=True)
                    Log.info("Prevent archive Enabled")
                else:
                    CdaConfig.prevent_archive(portal, enable=False)
                    Log.info("Prevent archive disabled")
            if 'pod_type' in input_dict:
                CdaConfig.set_pod_type(portal, input_dict)
                Log.info("pod_type Set")
            if 'delete_test_suites' in input_dict:
                CdaConfig.delete_test_suites(portal, input_dict["delete_test_suites"])
                Log.info("delete_test_suites Done...")
            if 'test_suites' in input_dict:
                counter = 0
                status = True
                while status:
                    CdaConfig.set_test_suites(portal, input_dict)
                    test_suite_span = browser_obj.find_by_xpath(create_config_test_suites_span)
                    for test_suite in input_dict['test_suites']:
                        for i in range(len(test_suite_span)):
                            if test_suite_span[i].text == test_suite:
                                Log.info("Test Suites Set: {}".format(test_suite))
                                status = False
                                break
                            else:
                                status = True

                    counter += 1
                    if counter > 3:
                        return ProtetoException("Could not set Test Suites")

        except Exception as err:
            return ProtetoException(err)
        return 0

    @staticmethod
    def set_pod_type(portal, input_config):
        """
        Internal helper function that sets fields related to pod type of CDA Config.
        Args:
            portal (.portal.CdaPortal): CDA Portal object
            input_config (dict): dict with values to fill in the fields

        Returns:
            0 for pass
            1 for fail
        """
        Log.info("-- set_pod_type() --")
        browser_obj = portal.get_browser()
        browser_obj.click_on_element_xpath("//body")
        CdaConfig.check_validation_status(portal)
        browser_obj.click_on_element_xpath(create_config_pod_type)
        sleep(3)
        pod_type_list = browser_obj.find_by_xpath(create_config_pod_type_list)[0]
        pod_type_list = browser_obj.find_by_tag_name("li", parent=pod_type_list)
        flag = False
        for element in pod_type_list:
            if element.text == input_config['pod_type']:
                element.click()
                sleep(1)
                browser_obj.accept_alert()
                flag = True
                Log.info("POD Type Set")
                break

        if not flag:
            Log.error("The type of POD not found in the List")
            return 1
        CdaConfig.check_validation_status(portal)
        return 0

    @staticmethod
    def set_test_suites(portal, input_dict):
        """
        Internal helper function that can be used to set the test suites of CDA config.
        Args:
            portal (.portal.CdaPortal): CDA Portal object
            input_dict (dict): dict with values for the config

        Returns:
            None
        """
        Log.info("-- set_test_suites() --")
        browser_obj = portal.get_browser()
        browser_obj.click_on_element_xpath("//body")
        CdaConfig.check_validation_status(portal)
        sleep(2)
        for test_suite in input_dict['test_suites']:
            browser_obj.click_on_element_xpath(create_config_test_suites)
            browser_obj.scroll_to_xpath(create_config_test_suites_list.format(test_suite))
            sleep(2)
            browser_obj.click_on_element_xpath(create_config_test_suites_list.format(test_suite))
            sleep(2)
        browser_obj.click_on_element_xpath("//body")
        CdaConfig.check_validation_status(portal)

    @staticmethod
    def set_environment_topology(portal, input_config):
        """
        Internal helper function used for setting fields related to environment topology of CDA config
        Args:
            portal (.portal.CdaPortal): CDA Portal Object
            input_config (dict): dict with values for the config

        Returns:
            None
        """
        Log.info("-- set_environment_topology() --")
        browser_obj = portal.get_browser()
        try:
            browser_obj.scroll_into_view(browser_obj.find_by_xpath(create_config_environment)[0], use_actions=True)
            browser_obj.click_on_element_xpath(create_config_environment)
            if 'machine_template' in input_config:
                CdaConfig.select_machine_template(portal, input_config)
            if 'machines' in input_config:
                CdaConfig.set_machines(portal, input_config)
            if 'machines_to_add' in input_config:
                machines_to_add = input_config["machines_to_add"]
                for machine in machines_to_add:
                    CdaConfig.add_machine(portal, machine, input_config['machines_to_add'][machine])
            if 'machines_to_remove' in input_config:
                machines_to_remove = input_config["machines_to_remove"]
                for machine in machines_to_remove:
                    CdaConfig.delete_machine(portal, machine)

        except Exception as err:
            return ProtetoException(err)
        return 0

    @staticmethod
    def select_machine_template(portal, input_config):
        """
        Internal helper function that can set the machine template of the CDA Config as per the need.
        Args:
            portal (.portal.CdaPortal): CDA Portal Object
            input_config (dict): dict with values for creation of the config

        Returns:
            0 for pass
            1 for fail
        """
        Log.info("-- select_machine_template() --")
        browser_obj = portal.get_browser()
        browser_obj.click_on_element_xpath("//body")
        browser_obj.click_on_element_xpath(create_config_machine_templates)
        CdaConfig.check_validation_status(portal)
        pod_type_list = browser_obj.find_by_xpath(create_config_machine_template_list)[0]
        pod_type_list = browser_obj.find_by_tag_name("li", parent=pod_type_list)
        flag = False
        for element in pod_type_list:
            if element.text == input_config['machine_template']:
                element.click()
                sleep(1)
                browser_obj.accept_alert()
                flag = True
                Log.info("Machine Template Set")
                break

        if not flag:
            Log.error("The Machine Template not found in the List")
            return 1
        return 0

    @staticmethod
    def set_machines(portal, input_config):
        """
        Internal helper function to set the machines of the config
        Args:
            portal (.portal.CdaPortal): CDA Portal object
            input_config (dict): dict with values for the config.

        Returns:
            None
        """
        Log.info("-- set_machines() --")
        machine_dict = CdaConfig.update_machine_list(portal, input_config)
        input_list = list(input_config['machines'].keys())
        for machine in input_list:
            if machine not in machine_dict:
                CdaConfig.add_machine(portal, machine, input_config['machines'][machine])

    @staticmethod
    def get_current_machines(portal):
        """
        Internal helper function that can return the current list of machines selected in the config with
        selenium elements.
        Args:
            portal (.portal.CdaPortal): Portal Object

        Returns:
            A dict with list of machines and its relevant elements.
                {<machine name>: {count: <count>, 'edit': <the edit button element of the machine>,
                 'delete': <delete button element of the machine}}
        """
        Log.info("-- get_current_machines() --")
        browser_obj = portal.get_browser()
        machine_dict = {}
        CdaConfig.check_validation_status(portal)
        machine_table = browser_obj.find_by_xpath(create_config_machine_table)[0]
        machine_table = browser_obj.find_by_tag_name('tr', machine_table)
        for row in machine_table:
            elements = browser_obj.find_by_tag_name('td', row)
            if len(elements) < 4:
                continue
            edit_button = browser_obj.find_by_class(create_config_table_machine_edit, elements[-1])[0]
            delete_button = browser_obj.find_by_class(create_config_table_machine_delete, elements[-1])[0]
            machine_dict[elements[1].text] = {'count': elements[4].text, 'edit': edit_button, 'delete': delete_button}
        return machine_dict

    @staticmethod
    def update_machine_list(portal, input_config):
        """
        Internal helper function that deletes unwanted machines from the list.
        Args:
            portal (.portal.CdaPortal): Portal Obecjt
            input_config (dict): dict wit values for the config

        Returns:
            dict of current machines
                {<machine name>: {count: <count>, 'edit': <the edit button element of the machine>,
                 'delete': <delete button element of the machine}}
        """
        Log.info("-- update_machine_list() --")
        browser_obj = portal.get_browser()
        input_list = input_config['machines']
        machine_dict = CdaConfig.get_current_machines(portal)
        current_machines = list(machine_dict.keys())
        for machine in current_machines:
            if machine not in input_list and machine.lower() != "controller":
                browser_obj.scroll_into_view(element=machine_dict[machine]['delete'], use_actions=True)
                machine_dict[machine]['delete'].click()
                browser_obj.accept_alert()
                machine_dict.pop(machine)
                portal.check_data_loading()
                CdaConfig.check_validation_status(portal)
                machine_dict = CdaConfig.get_current_machines(portal)
        Log.info("Updated Current Machine List with Input List")
        return machine_dict

    @staticmethod
    def delete_machine(portal, machine):
        """
        This function used to delete machine in CDA environment
        Args:
            portal (.portal.CdaPortal): Portal Object
            machine (str): Machine to delete

        Returns:
            None
        """
        Log.info("-- delete_machine() --")
        browser_obj = portal.get_browser()
        machine_dict = CdaConfig.get_current_machines(portal)
        current_machines = list(machine_dict.keys())
        Log.debug("Deleting machine '{}' from the config".format(machine))
        if machine in current_machines and machine.lower() != "controller":
            browser_obj.scroll_into_view(element=machine_dict[machine]['delete'], use_actions=True)
            machine_dict[machine]['delete'].click()
            browser_obj.accept_alert()
            machine_dict.pop(machine)
            portal.check_data_loading()
            CdaConfig.check_validation_status(portal)

    @staticmethod
    def add_machine(portal, name, machine_dict):
        """
        Internal helper function that can add new machines to the config
        Args:
            portal (.portal.CdaPortal): Portal Object
            name (string): Name of the Machine to be added.
            machine_dict (dict): A dict with details of machines to be added. E.g.: {"CONTROLLER": {"count": 1}}

        Returns:
            0 for pass
            1 for fail
        """
        Log.info("-- add_machine() --")
        browser_obj = portal.get_browser()
        CdaConfig.check_validation_status(portal)
        portal.check_data_loading()
        browser_obj.click_on_element_xpath(create_config_add_machine)
        sleep(5)
        counter = 0
        Log.debug("Adding machine '{}' to the config".format(name))
        while True:
            if counter > 5:
                break
            browser_obj.click_on_element_xpath(create_config_machine_list)
            sleep(5)
            browser_obj.click_on_element_xpath(create_config_machine_name.format(name))
            sleep(1)
            if browser_obj.find_by_xpath(create_config_add_machine_label)[0].text != name:
                counter += 1
                continue
            if 'count' in machine_dict:
                browser_obj.click_on_element_xpath(create_config_machine_quantity)
                browser_obj.enter_text_xpath(create_config_machine_quantity_input,
                                             Keys.BACKSPACE + str(machine_dict['count']), clear_field=False)
                browser_obj.click_on_element_xpath(create_config_machine_update)
                Log.info("Added " + name + " to the Machine List")
                break
        if counter > 5:
            Log.error("Could not add the specific machine")
            return 1
        return 0

    @staticmethod
    def set_software_components(portal, input_config):
        """
        Internal helper function that will set the software of the config as per the need
        Args:
            portal (.portal.CdaPortal): Portal Object
            input_config (dict): Dict with values to create the config

        Returns:
            None
        """
        Log.info("-- set_software_components() --")
        portal.hide_nav_bar()
        browser_obj = portal.get_browser()
        CdaConfig.check_validation_status(portal)
        try:
            if 'software' in input_config:
                browser_obj.scroll_into_view(element=browser_obj.find_by_xpath(create_config_software_table)[0],
                                             use_actions=True)
                browser_obj.click_on_element_xpath(create_config_software_table)
                sleep(2)
                portal.check_data_loading()

                required_software_list = input_config['software']
                current_software_list = CdaConfig.get_current_software(portal)
                if CdaConfig.check_this_call_for_edit_config(required_software_list):
                    CdaConfig.set_software_components_edit_config(portal, input_config)
                else:
                    for software in required_software_list:
                        if software in current_software_list:
                            row_number = current_software_list[software]['row_number']
                            if 'delete' in required_software_list[software] and \
                                    required_software_list[software]['delete']:
                                CdaConfig.delete_software(portal, row_number)
                            elif not CdaConfig.compare_software_dict(required_software_list[software],
                                                                     current_software_list[software]):
                                CdaConfig.update_software(portal, software, required_software_list[software],
                                                          row_number)
                        elif software not in current_software_list:
                            CdaConfig.add_software(portal, software, required_software_list[software])
                        sleep(5)
        except Exception as err:
            return ProtetoException(err)
        return 0

    @staticmethod
    def set_software_components_edit_config(portal, input_config):
        """
        Internal helper function that will edit the softwares of the CDA config as per the need
        Args:
            portal (.portal.CdaPortal): Portal Object
            input_config (dict): Dict with values to create the config

        Returns:
            0: success
            ProtetoException: Failure

        """
        try:
            required_software_list = input_config['software']
            for software in required_software_list:
                portal.check_data_loading()
                current_software_list = CdaConfig.get_current_software(portal)

                if required_software_list[software]["Action"] == "Add":
                    if software not in current_software_list:
                        CdaConfig.add_software(portal, software, required_software_list[software])
                elif required_software_list[software]["Action"] == "Delete":
                    if software in current_software_list:
                        row_number = current_software_list[software]['row_number']
                        CdaConfig.delete_software(portal, row_number)
                elif required_software_list[software]["Action"] == "Update":
                    if not CdaConfig.compare_software_dict(required_software_list[software],
                                                           current_software_list[software]):
                        row_number = current_software_list[software]['row_number']
                        CdaConfig.update_software(portal, software, required_software_list[software], row_number)
        except Exception as err:
            return ProtetoException(err)
        return 0

    @staticmethod
    def check_this_call_for_edit_config(obj):
        """
        TO check call for edit cofnig
        Args:
            obj (dict): software components

        Returns:
            True: if "Action" in obj
            False: if "Action" not in obj

        """
        if "Action" in obj:
            return True
        for k, v in obj.items():
            if isinstance(v, dict):
                return CdaConfig.check_this_call_for_edit_config(v)

    @staticmethod
    def compare_software_dict(input_dict, current_dict):
        """
        Internal helper function to compare two software dict. We will check values of keys of first dict is equal to
        the ones of second dict and not vice-versa.
        Args:
            input_dict (dict): The dict which should be compared to the current software dict.
            current_dict (dict): The dict representing the software from current software list.

        Returns:
            True if both dict values match.
            False if there is different.
        """
        Log.info("-- compare_software_dict() --")
        flag = True
        for key in input_dict:
            if (key in current_dict and input_dict[key] != current_dict[key]) or (key not in current_dict):
                flag = False
        return flag

    @staticmethod
    def update_software(portal, software_name, input_dict, row_number):
        """
        Function that can be used to edit a software in software component list
        Args:
            portal (.portal.CdaPortal): Portal Object.
            software_name (string): The name of the software to be updated.
            input_dict (dict): A dict with keys and values required to edit software details
            row_number (int): The row number where the software is listed in software table

        Returns:
            None
        """
        Log.info("-- update_software() --")
        browser_object = portal.get_browser()
        software_override_button = software_override_default_button_xpath.format(row_number)
        if browser_object.is_displayed_xpath(software_override_button):
            browser_object.click_on_element_xpath(software_override_button)
            sleep(1)
            browser_object.accept_alert()

        browser_object.click_on_element_xpath(software_add_edit_button_xpath.format(row_number))
        CdaConfig.add_software(portal, software_name, input_dict, True)

    @staticmethod
    def add_software(portal, software_name, input_dict, from_update=False):
        """
        Internal helper function to add a software. This is also used by update_software function as well.
        Args:
            portal (.portal.CdaPortal): CDA Portal Object
            software_name (string): Name of the software to be added.
            input_dict (dict): A dict with keys and values required to add or edit software details
            from_update (boolean): Flag to see if this function is called from update_software function or not.

        Returns:
            None
        """
        Log.info("-- add_software() --")
        browser_object = portal.get_browser()
        action = 'Update'
        if not from_update:
            action = 'Add'
            browser_object.click_on_element_xpath(software_add_button_xpath)
            browser_object.click_on_element_xpath(software_add_name_xpath)
            sleep(2)
            browser_object.enter_text_xpath(software_add_name_xpath, software_name, clear_field=True)
            sleep(2)
            browser_object.click_on_element_xpath(software_add_name_list_xpath.format(software_name))

        sleep(2)
        software_version = input_dict['version']
        Log.debug("{0} Software {1} with version {2}".format(action, software_name, software_version))
        browser_object.click_on_element_xpath(software_add_version_xpath)
        browser_object.enter_text_xpath(software_add_version_xpath, software_version, clear_field=True)
        sleep(2)
        browser_object.click_on_element_xpath(software_add_version_list_xpath.format(software_version))
        portal.check_data_loading()
        if 'promo_state' in input_dict:
            CdaConfig.set_software_promo_state(portal, input_dict)
        if 'artifact' in input_dict:
            CdaConfig.set_artifact(portal, input_dict['artifact'])
        browser_object.click_on_element_xpath(software_add_update_button)
        if browser_object.check_alert_exist():
            browser_object.accept_alert(confirm_text=add_software_alert_text)
            Log.info("Accepted Warning alert")
        portal.check_data_loading()

    @staticmethod
    def set_software_promo_state(portal, input_dict):
        """
        Internal helper function to set the promo state of a software in CDA Config
        Args:
            portal (.portal.CdaPortal): CDA Portal Object
            input_dict (dict): Input dict with details to set the promo state of a software

        Returns:
            None
        """
        Log.info("-- set_software_promo_state() --")
        browser = portal.get_browser()
        browser.click_using_actions(browser.find_by_xpath(software_add_change_promo_check_xpath)[0])
        sleep(1)
        if 'promo_state_condition' in input_dict:
            browser.click_on_element_xpath(software_add_promo_state_condition_xpath)
            browser.click_on_element_xpath(software_add_promo_state_condition_list_xpath.
                                           format(input_dict['promo_state_condition']))
        browser.click_on_element_xpath(software_add_promo_state_xpath)
        browser.click_on_element_xpath(software_add_promo_state_list_xpath.format(input_dict['promo_state']))
        sleep(5)

    @staticmethod
    def get_current_software(portal):
        """
        Internal helper function that will return the list of software currently displayed under Software Components
        Args:
            portal (.portal.CdaPortal): Portal Object

        Returns:
            A *dict* of software currently available under software components table. E.g. {'MA':{'version': '6.0.0.*',
                'promo_state': 'N/A', row_number: 12}}
        """
        Log.info("-- get_current_software() --")
        browser_object = portal.get_browser()
        software_list = {}

        rows = (len(browser_object.find_by_xpath(software_components_table)))
        for r in range(1, rows + 1):
            software_name = browser_object.get_text_by_xpath(software_components_table_row.format(r, 1))
            version = browser_object.get_text_by_xpath(software_components_table_row.format(r, 2))
            promo_state = browser_object.get_text_by_xpath(software_components_table_row.format(r, 4))
            software_list[software_name] = {'version': version, 'promo_state': promo_state, 'row_number': r}
        return software_list

    @staticmethod
    def set_artifact(portal, artifact_dict):
        """
        Internal helper function to override artifact assignments of a software
        Args:
            portal (.portal.CdaPortal): CDA portal Object
            artifact_dict (dict): A dict with details to set artifact assignment of a software

        Returns:
            None
        """
        Log.info("-- set-artifact() --")
        browser = portal.get_browser()
        browser.click_using_actions(browser.find_by_xpath(software_add_override_artifact_xpath)[0])
        portal.check_data_loading()
        current_artifacts = CdaConfig.get_current_artifacts(portal)
        for artifact in artifact_dict:
            if artifact in current_artifacts and 'assignments' in artifact_dict[artifact] and \
                    artifact_dict[artifact]['assignments'] != current_artifacts[artifact]['assignments']:
                CdaConfig.update_artifact(portal, artifact_dict[artifact], current_artifacts[artifact]['row_number'])

    @staticmethod
    def get_current_artifacts(portal):
        """
        Internal helper function to get the current artifacts of a software
        Args:
            portal (.portal.CdaPortal): CDA Portal object

        Returns:
            A *dict* of current artifacts of a software. E.g {'Extension: EPOAGENTMETA': {'assignments':
            [All Compatible EPO Machines, All Compatible MVISION Machines], 'row_number': 1}}
        """
        Log.info("-- get_current_artifacts() --")
        browser_object = portal.get_browser()
        artifact_list = {}
        rows = (len(browser_object.find_by_xpath(software_add_artifact_table)))
        for r in range(1, rows + 1):
            artifact = browser_object.get_text_by_xpath(software_add_artifact_table_row.format(r, 2))
            assignments = browser_object.get_text_by_xpath(software_add_artifact_table_row.format(r, 4))
            artifact_list[artifact] = {'assignments': [x.strip() for x in assignments.split(',')], 'row_number': r}
        return artifact_list

    @staticmethod
    def update_artifact(portal, artifact_dict, row_number):
        """
        Internal helper function to update the artifact assignments of a software
        Args:
            portal (.portal.CdaPortal): CDA Portal Object
            artifact_dict (dict): A dict with details to update the artifact assignments.
            row_number (int): The row number of the artifact to be edited under artifact table.

        Returns:
            None
        """
        Log.info("-- update_artifact() --")
        portal.check_data_loading()
        browser = portal.get_browser()
        browser.click_on_element_xpath(software_add_artifact_edit_xpath.format(row_number))
        sleep(5)
        browser.click_on_element_xpath(software_add_artifact_machines_xpath)
        browser.enter_text_xpath(software_add_artifact_machines_xpath, Keys.BACKSPACE * 10)
        for machine in artifact_dict['assignments']:
            browser.click_on_element_xpath(software_add_artifact_machines_list_xpath.format(machine))
        browser.enter_text_xpath(software_add_artifact_machines_xpath, Keys.TAB)
        browser.click_on_element_xpath(software_add_artifact_update_button_xpath)
        portal.check_data_loading()

    @staticmethod
    def delete_software(portal, row_number):
        """
        Internal helper function to delete a particular software from software list.
        Args:
            portal (.portal.CdaPortal): CDA Portal Object
            row_number (int): The current row number of the software under the software list

        Returns:
            None
        """
        Log.info("-- delete_software() --")
        browser_object = portal.get_browser()
        software_override_button = software_override_default_button_xpath.format(row_number)
        if browser_object.is_displayed_xpath(software_override_button):
            browser_object.scroll_into_view(element=browser_object.find_by_xpath(software_override_button)[0],
                                            use_actions=True)
            browser_object.click_on_element_xpath(software_override_button)
            sleep(1)
            browser_object.accept_alert()
        delete_button_list = browser_object.find_by_xpath(software_add_delete_button_xpath.format(row_number))
        for button in delete_button_list:
            if button.is_displayed():
                browser_object.scroll_into_view(element=button, use_actions=True)
                browser_object.click_using_actions(button)
                if browser_object.check_alert_exist():
                    browser_object.accept_alert(confirm_text="Are you sure you want to delete this record?")
                break

    @staticmethod
    def validate_default_software_components(browser_object):
        """
        Internal helper function that validates the list of software which will be listed by default in CDA.
        Args:
            browser_object (utils.browser.browser.Browser): Browser Object

        Returns:
            None
        """
        sw_list = []
        Log.info("-- validate_default_software_components() --")

        rows = (len(browser_object.find_by_xpath(software_components_table)))
        for r in range(1, rows + 1):
            sw_list.append(browser_object.get_text_by_xpath(software_components_table_row.format(r, 1)))

        if sw_list.sort() == sw_database_list.sort():
            Log.info("-- validated default software components successfully --")
        else:
            Log.info("-- Failed to verify default software components --")
            Log.info("-- Database List --")
            Log.info(sw_database_list)
            Log.info("-- Read List from CDA staging--")
            Log.info(sw_list)

    @staticmethod
    def validate_specific_version_of_sw_components(browser_obj, sw_ip_list):
        """
        Internal helper function that will validate different software against specified version of it.
        Args:
            browser_obj (browser.Browser): Browser object
            sw_ip_list (list): input list of software with the required version

        Returns:
            None
        """
        Log.info("-- validate_specific_version_of_sw_components() --")
        sw_list = []
        version_list = []

        rows = (len(browser_obj.find_by_xpath(software_components_table)))
        for r in range(1, rows + 1):
            sw_list.append(
                browser_obj.get_text_by_xpath(software_components_table + "[" + str(r) + "]/td[" + str(1) + "]"))
            version_list.append(
                browser_obj.get_text_by_xpath(software_components_table + "[" + str(r) + "]/td[" + str(2) + "]"))

        for dic in sw_ip_list:
            for component, version in dic.items():
                for i in range(len(sw_list)):
                    if sw_list[i] == component:
                        if version_list[i] == version:
                            Log.info("-- Verified --" + component + " version " + version)

    @staticmethod
    def check_validation_status(portal):
        """
        Internal helper function that checks that validation passes in e-portal while creating config
        Args:
            portal (.portal.CdaPortal): Portal object

        Returns:
            None
        """
        Log.info("-- check_validation_status() --")
        browser_obj = portal.get_browser()
        counter = 0
        while True:
            sleep(5)
            if len(browser_obj.find_by_class(create_config_validation_class)) == 0:
                break
            counter += 1
            if counter >= 12:
                Log.warn("Timeout while waiting for validation warning")
                break

    @staticmethod
    def check_validation_error(portal):
        """
        Internal helper function that checks for any validation error while creating the config.
        Args:
            portal (.portal.CdaPortal): Portal Object

        Returns:
            None
        """
        Log.info("-- check_validation_error() --")
        browser_obj = portal.get_browser()
        counter = 0
        while True:
            sleep(5)
            if len(browser_obj.find_by_class(create_config_error_class)) == 0:
                break
            counter += 1
            if counter >= 5:
                Log.error("Timeout while waiting for validation errors")
                Log.error(browser_obj.find_by_class(create_config_error_class)[0].text)
                break

    @staticmethod
    def set_additional_settings(portal, input_dict):
        """
        Internal helper function that can be used to set additional settings of config.
        Args:
            portal (.portal.CdaPortal): CDA Portal Object
            input_dict (dict): The input dict with values to be added under additional settings.

        Returns:
            None
        """
        Log.info("-- set_additional_settings() --")
        browser_object = portal.get_browser()
        try:
            if 'additional_settings' in input_dict:
                browser_object.scroll_into_view(element=browser_object.find_by_xpath(additional_settings_xpath)[0],
                                                use_actions=True)
                browser_object.click_on_element_xpath(additional_settings_xpath)

                for key in input_dict['additional_settings']:

                    if "Action" in input_dict['additional_settings'][key]:
                        CdaConfig.delete_test_parameter(portal, test_param=key)
                    else:
                        browser_object.click_on_element_xpath(additional_settings_add_button_xpath)
                        input_string = key + Keys.TAB + input_dict['additional_settings'][key]['value']
                        if 'encrypt' in input_dict['additional_settings'][key] and \
                                input_dict['additional_settings'][key]['encrypt']:
                            input_string += Keys.TAB + Keys.SPACE
                        else:
                            input_string += Keys.TAB
                        if len(browser_object.find_by_xpath(additional_settings_can_copy_xpath)):
                            if 'can_copy' in input_dict['additional_settings'][key] and \
                                    input_dict['additional_settings'][key]['can_copy']:
                                input_string += Keys.TAB + Keys.SPACE
                            else:
                                input_string += Keys.TAB

                        input_string += Keys.TAB + Keys.ENTER
                        browser_object.enter_text_using_actions(input_string)
                        sleep(2)
        except Exception as err:
            return ProtetoException(err)
        return 0

    @staticmethod
    def delete_test_parameter(portal, test_param=None):
        """
        Internal function to delete a test parameter
        Args:
            portal (.portal.CdaPortal): CDA Portal Object
            test_param (str): param to delete in the additional settings

        Returns:
            0: success
            ProtetoException : Error

        """
        Log.info("-- delete_test_parameter() --")
        browser_obj = portal.get_browser()
        CdaConfig.check_validation_status(portal)
        additional_setting_table = len(browser_obj.find_by_xpath(additional_setting_table_xapth))
        row_number = 0
        try:
            for row in range(1, additional_setting_table + 1):
                test_param_name = browser_obj.get_text_by_xpath(additional_setting_test_param_row.format(row, 1))
                if test_param == test_param_name:
                    row_number = row
                    continue
            if row_number == 0:
                return ProtetoException("Test param not found")
            delete_button_list = browser_obj.find_by_xpath(additional_setting_delete_button_xpath.format(row_number))
            for button in delete_button_list:
                if button.is_displayed():
                    browser_obj.scroll_into_view(element=button, use_actions=True)
                    browser_obj.click_using_actions(button)
                    if browser_obj.check_alert_exist():
                        browser_obj.accept_alert(confirm_text="Are you sure you want to delete this record?")
                    break
        except Exception as err:
            return ProtetoException(err)
        return 0

    @staticmethod
    def set_additional_authors(portal, input_dict):
        """
        Internal helper function to add additional authors to the config
        Args:
            portal (.portal.CdaPortal): CDA Portal Object
            input_dict (dict): A dict with values required for the additional authors

        Returns:
            None
        """
        Log.info("-- set_additional_authors() --")
        try:
            if 'additional_authors' in input_dict:
                browser_object = portal.get_browser()
                author_field = browser_object.find_by_xpath(additional_author_field_xpath)[0]
                browser_object.scroll_into_view(element=author_field, use_actions=True)
                browser_object.click_on_element_xpath(additional_author_field_xpath)
                for author in input_dict['additional_authors']:
                    browser_object.enter_text_using_actions(author)
                    sleep(5)
                    author_list = browser_object.find_by_xpath(additional_author_list_xpath)[0]
                    author_list = browser_object.find_by_tag_name('li', parent=author_list)[0]
                    author_list.click()
            if 'delete_additional_authors' in input_dict:
                browser_object = portal.get_browser()
                browser_object.click_on_element_xpath(additional_author_field_xpath)
                for author in input_dict['delete_additional_authors']:
                    CdaConfig.delete_author(portal, author)

        except Exception as err:
            return ProtetoException(err)
        return 0

    @staticmethod
    def delete_author(portal, author):
        """
        Internal function to delete author in existing authors list
        Args:
            portal (.portal.CdaPortal): CDA Portal Object
            author (str): author to delete

        Returns:
            0: success
            ProtetoException: Failure

        """
        Log.info("-- delete_author() --")
        browser_obj = portal.get_browser()
        try:
            list_of_existing_users = browser_obj.get_text_by_xpath(authors_list_x_path)
            list_of_existing_users = list_of_existing_users.split('\n')
            for i in range(len(list_of_existing_users)):
                if author == list_of_existing_users[i]:
                    browser_obj.click_on_element_xpath(author_delete_button_x_path.format(i + 1))
                    break
            if author not in list_of_existing_users:
                Log.info("{} not in existing users list".format(author))
                Log.info("Current Authors List:{}".format(list_of_existing_users))
        except Exception as err:
            return ProtetoException(err)
        return 0

    @staticmethod
    def delete_test_suites(portal, test_suites):
        """
        Internal function to delete test suite in existing test suites
        Args:
            portal (.portal.CdaPortal): CDA Portal Object
            test_suites (dict): test suites to delete

        Returns:
            0: success
            ProtetoException: Failure
        """
        Log.info("-- delete_test_suites() --")

        browser_obj = portal.get_browser()
        try:
            for test_suite in test_suites:
                list_of_test_suites = browser_obj.get_text_by_xpath(get_test_suites_list_xpath)
                list_of_test_suites = list_of_test_suites.split('\n')
                print(list_of_test_suites)
                for i in range(len(list_of_test_suites)):
                    if test_suite == list_of_test_suites[i]:
                        browser_obj.click_on_element_xpath(test_suite_delete_button_xpath.format(i + 1))
                        break
                if test_suite not in list_of_test_suites:
                    Log.info("{} not in existing test suites".format(test_suite))
                    Log.info("Current Test Suites List:{}".format(list_of_test_suites))
        except Exception as err:
            return ProtetoException(err)
        return 0

    @staticmethod
    def email_notification_update(portal, input_dict):
        """
        To update email notification configuration
        Args:
            portal (.portal.CdaPortal): CDA Portal Object
            input_dict (dict): A dict with values required for the additional authors

        Returns:

        """
        try:
            if 'email_notification' in input_dict:
                if input_dict['email_notification']:
                    CdaConfig.new_config_email_notification(portal, enable=True)
                else:
                    CdaConfig.new_config_email_notification(portal, enable=False)
        except Exception as err:
            return ProtetoException(err)
        return 0

    @staticmethod
    def pod_reuse(portal, enable):
        """
       This function can be used to POD-Reuse enable/disable
       Args:
           portal (.portal.CdaPortal): CDA Portal Object
           enable (Boolean): True/False

       Returns:
           None
       """
        Log.info("-- pod_reuse() --")
        browser_obj = portal.get_browser()
        checkbox_hidden_field = browser_obj.find_by_xpath(pod_reuse_checkbox_status_xpath)
        check_box_status = checkbox_hidden_field[0].get_attribute("checked")

        if check_box_status is None:  # checkbox is not currently checked
            if enable is True:
                browser_obj.click_using_actions(browser_obj.find_by_xpath(create_config_pod_re_use_enable_xpath)[0])
                Log.info("-- Pod-Reuse Enabled --")
        elif enable is False:  # checkbox is currently checked and the caller wants it unchecked
            browser_obj.click_using_actions(browser_obj.find_by_xpath(create_config_pod_re_use_enable_xpath)[0])
            Log.info("-- Pod-Reuse Disabled --")
        sleep(4)

    @staticmethod
    def template(portal, enable):
        """
       This function can be used to tempalte enable/disable
       Args:
           portal (.portal.CdaPortal): CDA Portal Object
           enable (Boolean): True/False

       Returns:
           None
       """
        Log.info("-- template() --")
        browser_obj = portal.get_browser()
        checkbox_hidden_field = browser_obj.find_by_xpath(template_checkbox_status_xpath)
        check_box_status = checkbox_hidden_field[0].get_attribute("checked")

        if check_box_status is None:  # checkbox is not currently checked
            if enable is True:
                browser_obj.click_using_actions(browser_obj.find_by_xpath(template_checkbox_click_xpath)[0])
                Log.info("-- Template Enabled --")
        elif enable is False:  # checkbox is currently checked and the caller wants it unchecked
            browser_obj.click_using_actions(browser_obj.find_by_xpath(template_checkbox_click_xpath)[0])
            Log.info("-- Template  Disabled --")
        sleep(4)

    @staticmethod
    def config_archive(portal, enable):
        """
       This function can be used to archive enable/disable
       Args:
           portal (.portal.CdaPortal): CDA Portal Object
           enable (Boolean): True/False

       Returns:
           None
       """
        Log.info("-- config_archive() --")
        browser_obj = portal.get_browser()
        checkbox_hidden_field = browser_obj.find_by_xpath(archive_checkbox_status_xpath)
        check_box_status = checkbox_hidden_field[0].get_attribute("checked")

        if check_box_status is None:  # checkbox is not currently checked
            if enable is True:
                browser_obj.click_using_actions(browser_obj.find_by_xpath(archive_checkbox_click_xpath)[0])
                Log.info("-- Archive Enabled --")
        elif enable is False:  # checkbox is currently checked and the caller wants it unchecked
            browser_obj.click_using_actions(browser_obj.find_by_xpath(archive_checkbox_click_xpath)[0])
            Log.info("-- Archive  Disabled --")
        sleep(4)

    @staticmethod
    def prevent_archive(portal, enable):
        """
        This function can be used to prevent archival enable/disable
        Args:
            portal (.portal.CdaPortal): CDA Portal Object
            enable (Boolean): True/False

        Returns:
            None
        """
        Log.info("-- prevent_archive() --")
        browser_obj = portal.get_browser()
        checkbox_hidden_field = browser_obj.find_by_xpath(prevent_archive_checkbox_status_xpath)
        check_box_status = checkbox_hidden_field[0].get_attribute("checked")

        if check_box_status is None:  # checkbox is not currently checked
            if enable is True:
                browser_obj.click_using_actions(browser_obj.find_by_xpath(prevent_archive_checkbox_click_xpath)[0])
                Log.info("-- Prevent Archival Enabled --")
        elif enable is False:  # checkbox is currently checked and the caller wants it unchecked
            browser_obj.click_using_actions(browser_obj.find_by_xpath(prevent_archive_checkbox_click_xpath)[0])
            Log.info("-- Prevent Archival  Disabled --")
        sleep(4)

    @staticmethod
    def new_config_email_notification(portal, enable):
        """
       This function can be used to enable/disable of email notification for new config
       Args:
           portal (.portal.CdaPortal): CDA Portal Object
           enable (Boolean): True/False

       Returns:
           None
       """
        Log.info("-- new_config_email_notification() --")
        browser_obj = portal.get_browser()
        browser_obj.scroll_to_xpath(xpath=new_config_email_checkbox_xpath, use_actions=True)
        checkbox = browser_obj.find_by_xpath(new_config_email_checkbox_xpath)
        checkbox_hidden_field = browser_obj.find_by_xpath(new_config_email_checkbox_status_xpath)
        check_box_status = checkbox_hidden_field[0].get_attribute("checked")

        if check_box_status is None:  # checkbox is not currently checked
            if enable is True:
                checkbox[0].click()
        elif enable is False:  # checkbox is currently checked and the caller wants it unchecked
            checkbox[0].click()
        sleep(4)

    @staticmethod
    def update_config_email_notification(portal, enable):
        """
       This function can be used to enable/disable of email notification for update config
       Args:
           portal (.portal.CdaPortal): CDA Portal Object
           enable (Boolean): True/False

       Returns:
           None
       """
        Log.info("-- update_config_email_notification() --")
        browser_obj = portal.get_browser()
        browser_obj.scroll_to_xpath(xpath=edit_config_email_checkbox_xpath, use_actions=True)
        checkbox = browser_obj.find_by_xpath(edit_config_email_checkbox_xpath)
        checkbox_hidden_field = browser_obj.find_by_xpath(edit_config_email_checkbox_status_xpath)
        check_box_status = checkbox_hidden_field[0].get_attribute("checked")

        if check_box_status is None:  # checkbox is not currently checked
            if enable is True:
                checkbox[0].click()
        elif enable is False:  # checkbox is currently checked and the caller wants it unchecked
            checkbox[0].click()
        sleep(4)

    @staticmethod
    def set_pod_location(portal, input_config):
        """
        Internal helper function that sets fields related to pod type of CDA Config.
        Args:
            portal (.portal.CdaPortal): CDA Portal object
            input_config (dict): dict with values to fill in the fields

        Returns:
            0 for pass
            1 for fail
        """
        Log.info("-- set_pod_location() --")
        browser_obj = portal.get_browser()
        browser_obj.click_on_element_xpath("//body")
        CdaConfig.check_validation_status(portal)
        browser_obj.click_on_element_xpath(create_config_pod_location)
        sleep(3)
        pod_location_list = browser_obj.find_by_xpath(create_config_pod_location_list)[0]
        pod_location_list = browser_obj.find_by_tag_name("li", parent=pod_location_list)
        flag = False
        for element in pod_location_list:
            if element.text == input_config['pod_location']:
                element.click()
                sleep(1)
                browser_obj.accept_alert()
                flag = True
                Log.info("POD Location Set")
                break

        if not flag:
            Log.error("The location of POD not found in the List")
            return 1
        CdaConfig.check_validation_status(portal)
        return 0
