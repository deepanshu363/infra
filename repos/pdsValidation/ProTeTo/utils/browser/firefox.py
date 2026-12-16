__copyright__ = "Copyright 2020, McAfee"
__author__ = "balu_thomas@mcafee.com"

from selenium.webdriver import Firefox as Fx
from selenium.webdriver.firefox.options import Options

from utils.browser.browser import Browser
from utils.logger import Log


class Firefox(Browser):
    """
    Class representing Firefox Web Browser
    """

    def __init__(self, headless=False):
        """

        Args:
            headless (bool): Whether to open the web page or to run the driver in background. Defaults to *False*.
        """
        Log.info("-- Firefox() --")
        options = {'headless': headless}
        super().__init__("Firefox", Options(), options)
        self.set_browser(Fx(options=self.get_options()))
