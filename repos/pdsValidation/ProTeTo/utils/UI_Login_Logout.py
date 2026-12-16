__copyright__ = "Copyright 2020, McAfee"
__author__ = "balu_thomas@mcafee.com"

from utils.browser.chrome import Chrome
from utils.logger import Log
from time import sleep


class LoginPage:
    """
    Class representing the Splunk UI.
    """

    def __init__(self, username=None, password=None, url=None,
                 headless=False, check_browser=False, browser_link=None,
                 login_button_xpath=None):
        """
        Args:
            username (string): Username with which we should login
            password (string): Password of the user.
            url (string): Any custom url which should be tested.
            headless (boolean): If true we will not open the browser and continue the operations in background.
            check_browser (boolean): Boolean value that tells whether or not we need to check chrome driver.
                Defaults to *False*
            browser_link (string): Window handler if URL needs to be opened in same window
            login_button_xpath (string): Xpath for login button
        """
        Log.info("-- Login_page() --")
        if url is not None:
            self.__url = url
        else:
            Log.error('URL not provided')
        self.__username = username
        self.__password = password
        if login_button_xpath is not None:
            self.__login_button_xpath = login_button_xpath
        else:
            Log.error('XPath for Login button is not provided')
        if browser_link is None:
            self.__browser = Chrome(headless=headless, check_browser=check_browser)
        else:
            self.__browser = browser_link
            self.get_browser().open_new_tab()
        self.__browser.maximize()
        # self.__logged_in = None
        self.__browser.open_page(self.get_login_url())
        self.login()
        sleep(30)

    def login(self):
        self.get_browser().enter_text_id('username', self.__username)
        self.get_browser().enter_text_id('password', self.__password)
        self.get_browser().click_on_element_xpath(self.__login_button_xpath)

    def get_browser(self):
        return self.__browser

    def get_url(self):
        return self.__url

    def get_username(self):
        return self.__username

    def get_password(self):
        return self.__password

    def get_login_url(self):
        """
        An internal function that will form the url that will be used to open CDA e-portal initially.
        Returns:
            *login url* that will be used to open e-portal.
        """
        url = self.get_url()
        return url

    def close(self):
        """
        Function that can be used to close the browser (and the driver).
        Returns:
            None
        """
        Log.info("-- close() --")
        self.get_browser().close()
        # self.__is_closed = True

    '''
    def __del__(self):
        """
        Destructor of e-Portal class. This will try to close the browser opened by the constructor.
        Returns:
            None
        """
        # if not self.is_closed():
        self.close()
    '''