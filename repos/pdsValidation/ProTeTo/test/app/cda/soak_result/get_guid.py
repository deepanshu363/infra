from utils.proteto_exception import ProtetoException
from utils.logger import Log
from lib.cda.portal.portal import CdaPortal
from utils.UI_Login_Logout import LoginPage
from utils.browser.chrome import Chrome
from test.app.cda.soak_result.config import *
from test.app.cda.unit_tests.input_config.cda_portal_cda_viewer import CdaPortalCred

from time import sleep
from datetime import date
from datetime import timedelta


class GetJmsIdFromSplunk:
    """
        This Class can be used to get the JMS IDs of the Soak from splunk.
            fetch_latest_jms_ids:           Fetches the JMS IDs for the current date
            get_soak_jms_ids:               Fetches the JMS IDs for the Soak run
            get_all_jms_ids_for_given_date:    Fetches the JMS IDs for the provided date
    """

    def __init__(self, given_date=date.today() - timedelta(days=2)):
        cda_username, cda_password = CdaPortalCred.get_cred()
        splunk_password = cda_password
        self.error_list = ['no_job', 'still running']
        try:
            self.portal = CdaPortal(cda_username, cda_password, environment=environment)
        except:
            Log.info("Unable to open eportal")
            exit(1)
        self.window_handle = self.portal.get_browser()
        try:
            self.splunk_page = LoginPage(splunk_username, splunk_password,
                                         browser_link=self.window_handle, url=splunk_url,
                                         login_button_xpath=login_xpath)
        except:
            Log.info("Unable to open Splunk page")
            exit(1)
        self.window_handle = self.splunk_page.get_browser()

    def fetch_latest_jms_ids(self):
        Log.info("----fetch_latest_jms_ids()----")
        Log.info("----fetch_latest_jms_ids()  end----")
        return self.get_all_jms_ids_for_given_date(date.today())

    def get_soak_jms_ids(self, diff_day=1):
        """
        The method returns the Soak JMS IDs of previous day, 11PM & 4 PM run.
        """
        Log.info("----get_soak_jms_ids()----")
        xpath_dict = {}
        yesterday_date = date.today() - timedelta(days=diff_day)
        data = self.get_splunk_table_data(yesterday_date)
        for t in soak_time:
            returned_xpath_id = self.get_soak_xpath_ids(data, yesterday_date, t)
            t = str(t) + ":00"
            xpath_dict[t] = returned_xpath_id
        Log.info(xpath_dict)
        for items, value in xpath_dict.items():
            if value not in self.error_list:
                xpath_dict[items] = self.__getjmsid__(value)
        self.window_handle.close()
        Log.info("----get_soak_jms_ids() end----")
        return xpath_dict

    def get_all_jms_ids_for_given_date(self, provided_date):
        """
            The method takes date in the format YYYY-MM-DD
        """
        Log.info("----get_all_jms_ids_for_given_date()----")
        return_dict = {}
        data = self.get_splunk_table_data(provided_date)
        if data.__len__() == 0:
            return self.error_list[0]
        for jobs in data:
            time = str(jobs).split(':')[0]
            row_number = time[:1]
            time = time[-2:]
            value = [jms_id_xpath, row_number, ']']
            return_dict[time] = ''.join(value)
        Log.info('---get_all_jms_ids_for_given_date() end---')
        Log.info(return_dict)
        return return_dict

    def get_splunk_table_data(self, day):
        Log.info('---get_splunk_table_data()---')
        text = self.window_handle.get_text_by_xpath(result_table_xpath)
        Log.info(text)
        text = str(text).split('\n')
        temp = []
        for item in text:
            Log.info(item)
            if 'CDA_Soak ' in item and str(day) in item:
                Log.info(str(day))
                temp.append(item)
        text.clear()
        text = temp.copy()
        Log.info(text)
        Log.info("----get_splunk_table_data() end----")
        return text

    def get_soak_xpath_ids(self, splunk_table_data, soak_date, time):
        Log.info("----get_soak_xpath_ids()----")
        line = []
        for item in splunk_table_data:
            Log.info(str(soak_date) + ' ' + str(time) + ':')
            if str(soak_date) in (item.split(" "))[6] and\
                    (str(time) in (item.split(" "))[7][:2]): #Looking only in StartTime
                if 'finished' in item:
                    line.append(item[:1])
                    Log.info(line)
                    break
                else:
                    return self.error_list[1]
        if line.__len__() == 0:
            return self.error_list[0]
        line_number = line[0]
        Log.info(line_number)
        Log.info(line_number)

        xpath_wr = ['/html/body/div[2]/div/div[3]/div[3]/div/div/div[2]/div/div[2]/div/div[1]/div/div['
                    '1]/div/div/div/table/tbody/tr[', line_number, ']']

        Log.info(''.join(xpath_wr))
        Log.info('---get_soak_xpath_ids() end---')
        return ''.join(xpath_wr)

    def __getjmsid__(self, xpathid):
        Log.info('---__getjmsid__()---')
        retry = 5
        count = 0
        Log.info(xpathid)
        sleep(15)
        self.window_handle.switch_focus_to_tab(1)
        # Retry opening the page if it gives an error
        while count <= retry:
            self.window_handle.click_on_element_xpath(str(xpathid))
            sleep(5)
            self.window_handle.click_on_element_xpath(continue_button_xpath)
            sleep(5)
            self.window_handle.switch_focus_to_tab(2)
            try:
                self.window_handle.click_on_element_xpath(eportal_jms_id_xpath)
                sleep(5)
                self.window_handle.click_on_element_xpath(eportal_jms_id_xpath)
            except:
                Log.info("Element was not found. Retrying")
                retry += 1
                self.window_handle.close(2, True)
                self.window_handle.switch_focus_to_tab(1)
                sleep(5)
            else:
                break
        sleep(5)
        text = self.window_handle.get_text_by_xpath('/html/body/div')
        Log.info(text)
        text = str(text).split('\n')
        Log.info(text)
        text = str(text[1]).split(':')
        Log.info(text)
        text = text[4][:-1].strip()
        Log.info(text)
        self.window_handle.close(2, True)
        self.window_handle.switch_focus_to_tab(1)
        Log.info('---__getjmsid__()--- end')
        return text
