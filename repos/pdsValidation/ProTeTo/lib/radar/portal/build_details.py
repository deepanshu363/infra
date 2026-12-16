__copyright__ = "Copyright 2020, McAfee"
__author__ = "Mayank_Mishra@McAfee.com"

from time import sleep
from utils.logger import Log
from lib.radar.portal.config import radar_click_on_latest_build, radar_get_build_number, radar_get_build_record_id, \
    radar_get_build_milestone


class BuildDetails:

    @staticmethod
    def __get_build_milestone(portal):
        """
        This method fetches the Build Milestone of the latest build. This is a private method and cannot be called
        directly.
        Args:
            portal (.portal.RadarPortal): Radar Portal Object.

        Returns:
            Build Milestone of the latest build.

        Raises:
            None.
        """
        build_milestone = portal.get_browser().get_text_by_xpath(radar_get_build_milestone)
        sleep(1)
        return build_milestone

    @staticmethod
    def __get_build_record_id_for_latest_build(portal):
        """
        This method fetches the Build Record ID of the latest build. This is a private method and cannot be called
        directly.
        Args:
            portal (.portal.RadarPortal): Radar Portal Object.

        Returns:
            Build Record ID of the latest build.

        Raises:
            None.
        """
        build_record_id = portal.get_browser().get_text_by_xpath(radar_get_build_record_id)
        sleep(1)
        return build_record_id

    @staticmethod
    def __get_build_number_for_latest_build(portal):
        """
        This method fetches the Orbit Build Number of the latest build. This is a private method and cannot be called
        directly.
        Args:
            portal (.portal.RadarPortal): Radar Portal Object

        Returns:
            Orbit Build Number of the latest build

        Raises:
            None.
        """
        build_number = portal.get_browser().get_text_by_xpath(radar_get_build_number)
        return build_number

    @staticmethod
    def get_latest_build_details(portal, radar_url, product_name, component_name, component_version):
        """
        This method fetches the latest build details.
        Args:
            portal (.portal.RadarPortal): Radar Portal Object.
            radar_url (string): Radar URL.
            product_name (string): Product Short Name.
            component_name (string): Component Short Name.
            component_version (string): Component Version.

        Returns:
            Dictionary Containing Build Details.
            Examples: {'build_number': '123456', 'build_record_id': '123456',
            'build_milestone': 'BUILD PASSED'}

        Raises:
            None.
        """
        url = radar_url + "Products/" + product_name + "/" + component_name + "/" + component_version
        Log.debug("URL: {}".format(url))
        number_of_tabs_opened = portal.get_browser().open_new_tab(url=url)
        Log.debug("Number of tabs opened: {}".format(number_of_tabs_opened))
        portal.get_browser().click_on_element_xpath(radar_click_on_latest_build)
        sleep(5)
        build_number = BuildDetails.__get_build_number_for_latest_build(portal)
        sleep(1)
        build_milestone = BuildDetails.__get_build_milestone(portal)
        sleep(1)
        build_record_id = BuildDetails.__get_build_record_id_for_latest_build(portal)
        sleep(1)
        portal.get_browser().close(tab_index=number_of_tabs_opened-1, close_tab=True)
        sleep(3)
        build_details_dict = {'build_number': build_number, 'build_record_id': build_record_id,
                              'build_milestone': build_milestone}
        Log.debug("build_details_dict: {}".format(build_details_dict))
        return build_details_dict
