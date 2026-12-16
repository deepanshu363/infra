__copyright__ = "Copyright 2020, McAfee"
__author__ = "Mayank_Mishra@McAfee.com"

from time import sleep
from utils.logger import Log
from lib.radar.portal.config import radar_manage_build_triggers_form_id, radar_create_build_trigger_button_id, \
    radar_build_now_button, radar_trigger_build_submit_button_id, radar_trigger_build_cancel_button_id, \
    radar_build_trigger_name_id, radar_set_build_trigger_component_div_xpath, radar_set_build_trigger_component_xpath, \
    radar_set_build_trigger_component_version_div_xpath, radar_set_build_trigger_component_version_xpath, \
    radar_set_build_trigger_select_milestone_div_xpath, radar_set_build_trigger_select_milestone_xpath, \
    radar_select_trigger_downstream_product_div_xpath, radar_select_trigger_downstream_product_xpath, \
    radar_select_trigger_downstream_component_div_xpath, radar_select_trigger_downstream_component_xpath, \
    radar_select_trigger_downstream_job_div_xpath, radar_select_trigger_downstream_job_xpath, radar_submit_trigger_xpath


class ProductDetails:

    @staticmethod
    def set_build_triggers(portal, radar_url, product_name, build_trigger_name=None):
        """
        This method sets a build trigger in Radar
        Args:
            portal (.portal.RadarPortal): Radar Portal Object.
            radar_url (string): Radar URL.
            product_name (string): Radar Product Short Name.
            build_trigger_name (string): Build Trigger Name

        Returns:
            0 if trigger is set successfully.

        Raises:
            None.
        """
        browser_obj = portal.get_browser()
        url = radar_url + "Products/" + product_name + "/"
        Log.debug("URL: {}".format(url))
        number_of_tabs_opened = portal.get_browser().open_new_tab(url=url)
        Log.debug("number of tabs opened: {}".format(number_of_tabs_opened))
        sleep(3)
        browser_obj.click_on_element_id(radar_manage_build_triggers_form_id)
        sleep(5)
        browser_obj.click_on_element_id(radar_create_build_trigger_button_id)
        Log.debug("Sleeping for 25 seconds")
        sleep(25)
        # Provide Trigger Name
        browser_obj.enter_text_id(radar_build_trigger_name_id, build_trigger_name)
        sleep(10)
        # When milestone is reached section ===========================================================================>
        # Select component
        browser_obj.click_on_element_xpath(radar_set_build_trigger_component_div_xpath)
        sleep(2)
        browser_obj.click_on_element_xpath(radar_set_build_trigger_component_xpath)
        sleep(3)
        # Select component Version
        browser_obj.click_on_element_xpath(radar_set_build_trigger_component_version_div_xpath)
        sleep(2)
        browser_obj.click_on_element_xpath(radar_set_build_trigger_component_version_xpath)
        sleep(3)
        # Select milestone trigger
        browser_obj.click_on_element_xpath(radar_set_build_trigger_select_milestone_div_xpath)
        sleep(2)
        browser_obj.click_on_element_xpath(radar_set_build_trigger_select_milestone_xpath)
        sleep(3)

        # Trigger this Job section ====================================================================================>
        # Select Product
        browser_obj.click_on_element_xpath(radar_select_trigger_downstream_product_div_xpath)
        sleep(1)
        browser_obj.click_on_element_xpath(radar_select_trigger_downstream_product_xpath)
        sleep(3)
        # Select Component
        browser_obj.click_on_element_xpath(radar_select_trigger_downstream_component_div_xpath)
        sleep(1)
        browser_obj.click_on_element_xpath(radar_select_trigger_downstream_component_xpath)
        sleep(3)
        # Select Job
        browser_obj.click_on_element_xpath(radar_select_trigger_downstream_job_div_xpath)
        sleep(1)
        browser_obj.click_on_element_xpath(radar_select_trigger_downstream_job_xpath)
        sleep(3)
        # Submit Trigger Button
        browser_obj.click_on_element_xpath(radar_submit_trigger_xpath)
        # Close the opened Tab
        portal.get_browser().close(tab_index=number_of_tabs_opened - 1, close_tab=True)
        return 0

    @staticmethod
    def trigger_build_from_radar(portal, radar_url, product_name, component_name, component_version, job_xpath):
        """
        This method triggers build from Radar
        Args:
            portal (.portal.RadarPortal): Radar Portal Object.
            radar_url (string): Radar URL.
            product_name (string): Product Short Name.
            component_name (string): Component Short Name.
            component_version (string): Component Version
            job_xpath (string): xpath of the job which needs to be triggered from Radar

        Returns:
            0 if successfully triggered.

        Raises:
            None
        """
        url = radar_url + "Products/" + product_name + "/" + component_name + "/" + component_version
        Log.debug("URL: {}".format(url))
        number_of_tabs_opened = portal.get_browser().open_new_tab(url=url)
        Log.debug("Number of tabs opened: {}".format(number_of_tabs_opened))
        portal.get_browser().click_on_element_id(radar_build_now_button)
        # Select job from the list
        portal.get_browser().click_on_element_xpath(job_xpath)
        portal.get_browser().click_on_element_id(radar_trigger_build_submit_button_id)
        sleep(5)
        portal.get_browser().click_on_element_id(radar_trigger_build_cancel_button_id)
        # Close the opened Tab
        portal.get_browser().close(tab_index=number_of_tabs_opened - 1, close_tab=True)
        return 0
