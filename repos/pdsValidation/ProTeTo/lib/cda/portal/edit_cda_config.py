__copyright__ = "Copyright 2020, McAfee"
__author__ = "balu_thomas@mcafee.com, Shravan_bommu@mcafee.com"

from lib.cda.portal.config import edit_href_xpath, create_config_error_class, create_config_save_xpath
from utils.logger import Log
from utils.proteto_exception import ProtetoException
from lib.cda.portal.create_cda_config import CdaConfig


class EditConfig:
    """
    Internal Helper class used by *lib.cda.portal.portal.CdaPortal* class. Contains functions related to creation and
    update of a config.
    """

    @staticmethod
    def edit_config(portal, input_dict):
        """
        This function used to edit a CDA Config.
        All other sub modules called from here.
        Args:
            portal (.portal.CdaPortal): CDA Portal Object
            input_dict (dict): A dict with values required for the edit a cda config
                Example: edit_config = {
                                        'config_id': "25508",
                                        'config_name': "UI Test Edit Config - ProTeTo",
                                        "pod_re_use": False,
                                        "stored_pods_count": 1,
                                        "prevent_archival": False,
                                        "delete_test_suites": {'EMPTY_TEST_AND_LEASE'},
                                        "test_suites": "Interop internal: CDA API functional tests",
                                        'machines_to_add': {"Win 10-19H2 x86": {"count": 1},
                                                            "Win 10-20H1 x64": {"count": 1}},
                                        'machines_to_remove': {"Win 10RS x64": {"count": 1},
                                                                "Win 10RS x86": {"count": 1}},
                                        'software':
                                            {
                                                "ActiveDirectory": {"version": "0.2.0.*", "Action": "Add"},
                                                "MA": {"version": "6.0.0.*", "Action": "Delete"},
                                                "7zip": {"version": "18.6.0.0", "Action": "Update"},
                                            },
                                            'additional_settings': {
                                            "param1": {"Action": "Delete"},
                                            "param3": {"value": "3"}
                                            },
                                            'delete_additional_authors': {"Shravan Bommu (Shravan_Bommu@McAfee.com)"},
                                            'email_notification': True
                                }
        Returns:
            0: Success
            1: Fail to find the Edit link for the config
            ProtetoException: Any exception occurred while the test in progress.

        """
        Log.info("-- edit_config() --")
        config_id = input_dict.get("config_id")
        portal.show_all_configs(enable=True)
        Log.debug("Config to Edit: {}".format(portal.filter_config_id(config_id)))
        portal.check_data_loading()
        browser_obj = portal.get_browser()

        edit_url = portal.get_cda_config_page_url() + edit_href_xpath.format(config_id)
        edit_element = browser_obj.find_by_attribute('tag_name', 'a', 'href', edit_url)
        if len(edit_element) < 1:
            Log.error("Could not find the Edit link for the config")
            return 1
        edit_element = edit_element[0]
        browser_obj.click_using_actions(edit_element)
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
