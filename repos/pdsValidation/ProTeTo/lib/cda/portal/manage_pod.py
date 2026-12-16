__copyright__ = "Copyright 2021, McAfee"
__author__ = "balu_thomas@mcafee.com, Shravan.bommu@trellix.com"

from utils.logger import Log
from utils.proteto_exception import ProtetoException
from lib.cda.portal.config import pod_actions_button_xpath, pod_machines_button_xpath, create_snapshot_link_xpath, \
    snapshot_name_text_xpath, snapshot_all_machines_xpath, snapshot_machine_name_xpath, snapshot_include_memory_xpath, \
    snapshot_individual_vms_xpath, snapshot_create_button_xpath, lease_config_success_pop_up_class, \
    view_snapshot_link_xpath, snapshot_list_xpath, snapshot_name_in_list_xpath, snapshot_select_all_xpath, \
    snapshot_select_machine_xpath, snapshot_revert_button_xpath, snapshot_delete_button_xpath, \
    snapshot_all_machines_label_xpath, snapshot_include_memory_label_xpath, snapshot_machine_name_label_xpath, \
    turn_on_pod_button_xpath, turn_off_pod_button_xpath, pod_manage_clients_xpath, pod_manage_disk_usage_xpath, \
    pod_manage_events_xpath, pod_manage_servers_xpath, pod_manage_clients_table_xpath, pod_manage_servers_table_xpath, \
    pod_manage_events_table_xpath, pod_manage_disk_usage_stat_circle_css, reload_snapshots_link_xpath

from time import sleep


class ManagePod:
    """
    Class that will host the functions that are available under Manage POD page of ePortal UI
    """

    def __init__(self, portal, pod_number=None, job_guid=None):
        """
        The object that will represent the POD Manage page of a POD
        Args:
            portal (lib.cda.portal.portal.CdaPortal): The cda portal object
            pod_number (string): *Optional* The number of the POD whose Manage Page have to opened
            job_guid (string): *Optional* The Job GUID of the POD
        """
        Log.info("-- ManagePod() --")
        self.__portal = portal
        self.__pod_number = pod_number
        self.__job_guid = job_guid
        self.__browser_object = self.__portal.get_browser()

    def get_browser(self):
        """
        Internal getter function that returns the base browser object of the Portal
        Returns:
            Browser Object of the Portal Class
        """
        return self.__browser_object

    def get_portal_object(self):
        """
        Internal getter function that return the portal object
        Returns:
            CDA Portal Object
        """
        Log.info("-- get_portal_object() --")
        return self.__portal

    def open_pod_actions(self):
        """
        The function that will open the POD Actions Page of a POD.
        Args:
        Returns:
            0 for Success
            ProtetoException in case of any errors
        """
        Log.info("-- open_pod_actions() --")
        try:
            browser_object = self.get_browser()
            browser_object.click_on_element_xpath(pod_actions_button_xpath)
            browser_object.wait_for_element_clickable_xpath(pod_machines_button_xpath)
            return 0
        except Exception as err:
            Log.error("Exception while opening POD Actions Page. {}".format(err))
            return ProtetoException(err)

    def open_pod_machines(self):
        """
        The function that will open the POD Machines Page of a POD.
        Args:
        Returns:
            0 for Success
            ProtetoException in case of any errors
        """
        Log.info("-- open_pod_machines() --")
        try:
            browser_object = self.get_browser()
            browser_object.click_on_element_xpath(pod_machines_button_xpath)
            browser_object.wait_for_element_clickable_xpath(pod_actions_button_xpath)
            return 0
        except Exception as err:
            Log.error("Exception while opening POD Machines Page. {}".format(err))
            return ProtetoException(err)

    def reload_snapshots(self):
        """
        This Function used to refresh theList of available snapshots
        Args:
        Returns:
            0 for Success
            ProtetoException for any error
        """
        try:
            browser_object = self.get_browser()
            self.get_portal_object().check_data_loading()
            browser_object.click_on_element_xpath(reload_snapshots_link_xpath)
            return 0
        except Exception as err:
            Log.error("Exception while reload Snapshots. {}".format(err))
            return ProtetoException(err)

    def create_snapshot(self, snapshot_name, machines=None, include_memory=False, timeout=240):
        """
        Function that can be used to create snapshot of a POD
        Args:
            snapshot_name (string): Name to be provided while taking the snapshot
            machines (dict): *Optional* The dict of machines whose snapshot should be taken.
                Content of the dict should be like {'MACHINE_NAME_1': True, 'MACHINE_NAME_2': False}
            include_memory (boolean): *Optional* Whether to take snapshot with memory or not, defaults to False
            timeout (int): *Optional* How much seconds we should wait for Snapshot should be taken. Defaults to 240s
        Returns:
            0 for Success
            ProtetoException for any error
        """
        Log.info("-- create_snapshot() --")
        try:
            browser_object = self.get_browser()
            self.get_portal_object().check_data_loading()
            browser_object.click_on_element_xpath(create_snapshot_link_xpath)
            self.get_portal_object().check_data_loading()
            browser_object.click_on_element_xpath(snapshot_name_text_xpath)
            browser_object.enter_text_xpath(snapshot_name_text_xpath, snapshot_name)
            if machines is not None and len(machines) > 0:
                if not self.__is_checked_hidden_checkbox(snapshot_individual_vms_xpath):
                    individual_vms = browser_object.find_by_xpath(snapshot_individual_vms_xpath)[0]
                    browser_object.click_using_actions(individual_vms)
                if self.__is_checked_hidden_checkbox(snapshot_all_machines_xpath):
                    select_all_label = browser_object.find_by_xpath(snapshot_all_machines_label_xpath)[0]
                    browser_object.click_using_actions(select_all_label)
                for machine in machines:
                    checked = self.__is_checked_hidden_checkbox(snapshot_machine_name_xpath.format(machine))
                    if (machines[machine] and not checked) or (not machines[machine] and checked):
                        machine_element = \
                            browser_object.find_by_xpath(snapshot_machine_name_label_xpath.format(machine))[0]
                        browser_object.click_using_actions(machine_element)

            if include_memory:
                if not self.__is_checked_hidden_checkbox(snapshot_include_memory_xpath):
                    include_memory = browser_object.find_by_xpath(snapshot_include_memory_label_xpath)[0]
                    browser_object.click_using_actions(include_memory)

            create_button = browser_object.find_by_xpath(snapshot_create_button_xpath)[0]
            browser_object.scroll_into_view(element=create_button, use_actions=True)
            create_button.click()
            browser_object.wait_for_element_visible_class(lease_config_success_pop_up_class, timeout=timeout)
            sleep(5)
            return 0
        except Exception as err:
            Log.error("Exception while creating a Snapshot. {}".format(err))
            return ProtetoException(err)

    def __is_checked_hidden_checkbox(self, xpath):
        """
       Internal helper function that returns whether a hidden checkbox or radio button is checked or not.
       Args:
           xpath (string): The xpath of the element which has to be checked

       Returns:
           True if checkbox is checked
           False if checkbox is not checked
           ProtetoException in case of any error
       """
        Log.info("-- __is_checked_hidden_checkbox() --")
        try:
            browser_obj = self.get_browser()
            checkbox_hidden_field = browser_obj.find_by_xpath(xpath)
            check_box_status = checkbox_hidden_field[0].get_attribute("checked")
            return check_box_status
        except Exception as err:
            Log.error("There was an error while attempting to enable/disable a checkbox. {}".format(err))
            return ProtetoException(err)

    def view_snapshot(self, snapshot_name):
        """
        Function that will select a particular Snapshot from the list and show its details in ePortal
        Args:
            snapshot_name (string): Name of the Snapshot to be viewed

        Returns:
            0 for Succeess
            ProtetoException in case of error
        """
        Log.info("-- view_snapshot() --")
        try:
            browser_object = self.get_browser()
            self.get_portal_object().check_data_loading()
            browser_object.click_on_element_xpath(view_snapshot_link_xpath)
            self.get_portal_object().check_data_loading()
            browser_object.click_on_element_xpath(snapshot_list_xpath)
            self.get_portal_object().check_data_loading()
            browser_object.click_on_element_xpath(snapshot_name_in_list_xpath.format(snapshot_name))
            self.get_portal_object().check_data_loading()
            browser_object.click_on_element_xpath('/html/body')
            return 0
        except Exception as err:
            Log.error("There was an exception while viewing Snapshot. {}".format(err))
            return ProtetoException(err)

    def revert_snapshot(self, snapshot_name, select_all=True, machines=None, timeout=240):
        """
        Function that can revert snapshot of the POD in ePortal
        Args:
            snapshot_name (string): The name of the Snapshot to which the POD should be reverted to.
            select_all (boolean): *Optional* Whether to select snapshot of all machines or not. Defaults to True
            machines (list): *Optional* The list of machines whose Snapshot should be reverted
            timeout (int): *Optional* The timeout till which we should wait for snapshot to be reverted.
             Defaults to 240s

        Returns:
            0 for Success
            ProtetoException for error
        """
        Log.info("-- revert_snapshot() --")
        try:
            if machines and len(machines):
                select_all = False
            self.get_portal_object().check_data_loading()
            result = self.view_snapshot(snapshot_name)
            if isinstance(result, ProtetoException):
                raise result
            browser_object = self.get_browser()
            if select_all:
                browser_object.check_checkbox_xpath(snapshot_select_all_xpath)
            else:
                browser_object.uncheck_checkbox_xpath(snapshot_select_all_xpath)
                for machine in machines:
                    browser_object.check_checkbox_xpath(snapshot_select_machine_xpath.format(machine))

            revert_button = browser_object.find_by_xpath(snapshot_revert_button_xpath)[0]
            browser_object.scroll_into_view(revert_button, use_actions=True)
            revert_button.click()
            sleep(2)
            browser_object.accept_alert()
            browser_object.wait_for_element_visible_class(lease_config_success_pop_up_class, timeout=timeout)
            return 0
        except Exception as err:
            Log.error("Exception while Reverting the snapshot. {}".format(err))
            return ProtetoException(err)

    def delete_snapshot(self, snapshot_name, select_all=True, machines=None, timeout=240):
        """
        Function that can delete snapshot of the POD in ePortal
        Args:
            snapshot_name (string): The name of the Snapshot to be deleted.
            select_all (boolean): *Optional* Whether to select snapshot of all machines or not. Defaults to True
            machines (list): *Optional* The list of machines whose Snapshot should be deleted
            timeout (int): *Optional* The timeout to wait for snapshot to be deleted. Defaults to 240s

        Returns:
            0 for Success
            ProtetoException for error
        """
        Log.info("-- delete_snapshot() --")
        try:
            if machines and len(machines):
                select_all = False

            self.get_portal_object().check_data_loading()
            result = self.view_snapshot(snapshot_name)
            if isinstance(result, ProtetoException):
                raise result
            browser_object = self.get_browser()
            if select_all:
                browser_object.check_checkbox_xpath(snapshot_select_all_xpath)
            else:
                browser_object.uncheck_checkbox_xpath(snapshot_select_all_xpath)
                for machine in machines:
                    browser_object.check_checkbox_xpath(snapshot_select_machine_xpath.format(machine))

            delete_button = browser_object.find_by_xpath(snapshot_delete_button_xpath)[0]
            browser_object.scroll_into_view(delete_button, use_actions=True)
            delete_button.click()
            sleep(2)
            browser_object.accept_alert()
            browser_object.wait_for_element_visible_class(lease_config_success_pop_up_class, timeout=timeout)
            return 0
        except Exception as err:
            Log.error("Exception while Deleting the snapshot. {}".format(err))
            return ProtetoException(err)

    def turn_off_pod(self, timeout=100):
        """
        Function that can be used to turn off a POD using ePortal
        Returns:
            0 for Success
            ProtetoException for Failure
        """
        Log.info("-- turn_off_pod() --")
        try:
            browser_obj = self.get_browser()
            browser_obj.click_on_element_xpath(turn_off_pod_button_xpath)
            sleep(5)
            browser_obj.wait_for_element_visible_class(lease_config_success_pop_up_class, timeout=timeout)
            return 0
        except Exception as err:
            Log.error("Exception while turning off the POD. {}".format(err))
            return ProtetoException(err)

    def turn_on_pod(self, timeout=100):
        """
        Function that can be used to turn on a POD using ePortal
        Returns:
            0 for Success
            ProtetoException for Failure
        """
        Log.info("-- turn_on_pod() --")
        try:
            browser_obj = self.get_browser()
            browser_obj.click_on_element_xpath(turn_on_pod_button_xpath)
            sleep(5)
            browser_obj.wait_for_element_visible_class(lease_config_success_pop_up_class, timeout=timeout)
            return 0
        except Exception as err:
            Log.error("Exception while turning on the POD. {}".format(err))
            return ProtetoException(err)

    def get_clients(self):
        """
        Function that will open Clients tab of a POD manage Page and fetch client details
        Returns:
            A list of dicts with details of Client machines found
            ProTeToException in case of error
        """
        Log.info("-- get_clients() --")
        try:
            browser_obj = self.get_browser()
            portal_obj = self.get_portal_object()
            browser_obj.click_on_element_xpath(pod_manage_clients_xpath)
            portal_obj.check_data_loading()
            clients_table_body = browser_obj.find_by_xpath(pod_manage_clients_table_xpath)
            if len(clients_table_body) < 1:
                return []
            clients_table_rows = browser_obj.find_by_tag_name('tr', parent=clients_table_body[0])
            columns = ['name', 'ip', 'tenant', 'os_type', 'os_version', 'os_edition', 'os_language', 'bitness', 'cpus',
                       'disk_size', 'memory', 'power_status']
            return_list = []
            for row in clients_table_rows:
                client_columns = browser_obj.find_by_tag_name('td', row)
                client_columns = [text.text if len(browser_obj.find_by_tag_name('a', text)) == 0
                                  else browser_obj.find_by_tag_name('a', text)[0].text
                                  for text in client_columns]
                client_columns = [x for x in client_columns if x.strip() != '']
                if len(client_columns) < 1:
                    continue
                return_list.append(dict(zip(columns, client_columns)))
            return return_list
        except Exception as err:
            Log.error("Exception while getting Client details from POD Manage Page. {}".format(err))
            return ProtetoException(err)

    def get_servers(self):
        """
        Function that will open Servers tab of a POD manage Page and fetch Server details
        Returns:
            A list of dicts with details of Server machines found
            ProTeToException in case of error
        """
        Log.info("-- get_servers() --")
        try:
            browser_obj = self.get_browser()
            portal_obj = self.get_portal_object()
            browser_obj.click_on_element_xpath(pod_manage_servers_xpath)
            portal_obj.check_data_loading()
            servers_table_body = browser_obj.find_by_xpath(pod_manage_servers_table_xpath)[0]
            servers_table_rows = browser_obj.find_by_tag_name('tr', parent=servers_table_body)
            columns = ['name', 'ip', 'tenant', 'os_type', 'os_version', 'os_edition', 'os_language', 'bitness', 'cpus',
                       'disk_size', 'memory', 'power_status']
            return_list = []
            for row in servers_table_rows:
                server_columns = browser_obj.find_by_tag_name('td', row)
                server_columns = [text.text if len(browser_obj.find_by_tag_name('a', text)) == 0
                                  else browser_obj.find_by_tag_name('a', text)[0].text
                                  for text in server_columns]
                server_columns = [x for x in server_columns if x.strip() != '']
                if len(server_columns) < 1:
                    continue
                return_list.append(dict(zip(columns, server_columns)))
            return return_list
        except Exception as err:
            Log.error("Exception while getting Servers details from POD Manage Page. {}".format(err))
            return ProtetoException(err)

    def get_events(self):
        """
        Function that will open Events tab of a POD manage Page and fetch Event details
        Returns:
            A list of dicts with details of Events found
            ProTeToException in case of error
        """
        Log.info("-- get_events() --")
        try:
            browser_obj = self.get_browser()
            portal_obj = self.get_portal_object()
            browser_obj.click_on_element_xpath(pod_manage_events_xpath)
            portal_obj.check_data_loading()
            events_table_body = browser_obj.find_by_xpath(pod_manage_events_table_xpath)[0]
            events_table_rows = browser_obj.find_by_tag_name('tr', parent=events_table_body)
            columns = ['name', 'type', 'description', 'time_stamp']
            return_list = []
            for row in events_table_rows:
                event_columns = browser_obj.find_by_tag_name('td', row)
                event_columns = [text.text for text in event_columns if text.text.strip() != '']
                if len(event_columns) < 1:
                    continue
                return_list.append(dict(zip(columns, event_columns)))
            return return_list
        except Exception as err:
            Log.error("Exception while getting Event details from POD Manage Page. {}".format(err))
            return ProtetoException(err)

    def check_disk_usage(self):
        """
        Function that will open Disk Usage tab of Manage POD Page and make sure data is loaded
        Returns:
            True in case the disks stats are Loaded
            False in case the disks stats are not loaded
            ProtetoException in case of any error

        """
        Log.info("-- check_disk_usage() --")
        try:
            browser_obj = self.get_browser()
            portal_object = self.get_portal_object()
            browser_obj.click_on_element_xpath(pod_manage_disk_usage_xpath)
            portal_object.check_data_loading()
            graph_circles = browser_obj.find_by_css_selector(pod_manage_disk_usage_stat_circle_css)
            if len(graph_circles) < 1:
                return False
            else:
                return True
        except Exception as err:
            Log.error("Exception while checking Disk Usage of the POD. {}".format(err))
            return ProtetoException(err)
