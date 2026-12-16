__copyright__ = "Copyright 2020, McAfee"
__author__ = "balu_thomas@mcafee.com"

from selenium.webdriver import Chrome as Ch
from selenium.webdriver.chrome.options import Options
import sys
import subprocess
from xml.etree import ElementTree
from selenium.common.exceptions import WebDriverException
import zipfile
from io import BytesIO
import os

from utils.browser.browser import Browser
from utils.browser.config import chrome_driver_url
from utils.logger import Log
from utils.http_connection import HttpConnection


class Chrome(Browser):
    """
    The Class representing Chrome Web Browser
    """

    def __init__(self, headless=False, check_browser=False):
        """

        Args:
            headless (boolean): Whether to open the web page or to run the driver in background. Defaults to *False*
            check_browser (boolean) : Whether to check for correct version of chrome driver or not. Defaults to *False*
        """
        Log.info("-- Chrome() --")
        if check_browser:
            self.__check_driver()
        options = {'headless': headless}
        chrome_options = Options()
        if sys.platform.startswith('linux'):
            options.update({"no-sandbox": True})
            chrome_options.add_argument("--no-sandbox")
        chrome_options.add_argument('log-level=3')
        super().__init__("Chrome", chrome_options, options)
        self.set_browser(Ch(options=self.get_options(), service_log_path=os.devnull))
        self.ch = Ch(options=self.get_options())
        self.set_browser(self.ch)

    @staticmethod
    def __check_driver():
        """
        Internal helper function that will compare current browser version and driver version and download latest
         driver if required.
        Args:

        Returns:
            None
        """
        try:
            os.environ['NO_PROXY'] = 'localhost'
            options = Options()
            options.headless = True
            chrome_object = Ch(options=options)
            chrome_version = chrome_object.capabilities['browserVersion']
            driver_version = chrome_object.capabilities['chrome']['chromedriverVersion'].split()[0].strip()
            chrome_object.close()
            chrome_object.quit()
            if chrome_version.split('.')[0] > driver_version.split('.')[0]:
                Log.debug('Need to download latest driver.')
                Chrome.__download_driver(chrome_version)
        except WebDriverException:
            Log.debug("Driver not found, will download latest driver.")
            try:
                chrome_version = Chrome.__get_chrome_version()
                if chrome_version is None:
                    return None
                Chrome.__download_driver(chrome_version)
            except Exception as err:
                Log.warn("Exception while getting latest driver. {}".format(err))
        except Exception as err:
            Log.warn("There was an error while checking for chrome driver. {}".format(err))

    @staticmethod
    def __download_driver(version):
        """
        Internal helper function that will download the appropriate chrome driver. The downloaded file will be placed
         under the directory where the Python is installed and we expect this path to be available under environment
          variable PATH
        Args:
            version (string): The version of the driver to be downloaded

        Returns:
            None
        """
        http_object = HttpConnection(chrome_driver_url)
        response = http_object.get('')
        xml_root = ElementTree.fromstring(response.text)
        repo_chrome_version = None
        for k in xml_root.iter('{http://doc.s3.amazonaws.com/2006-03-01}Key'):
            if k.text.find(version.split('.')[0] + '.') == 0:
                repo_chrome_version = k.text.split('/')[0]
        if repo_chrome_version is None:
            return None

        platform, arch = Chrome.__get_platform()
        download_url = repo_chrome_version + '/chromedriver_' + platform + arch + '.zip'
        response = http_object.get(download_url, debug_log=False)

        if platform == 'win':
            file_name = 'chromedriver.exe'
        else:
            file_name = 'chromedriver'
        python_dir = sys.executable
        python_dir = os.path.dirname(python_dir)

        with zipfile.ZipFile(BytesIO(response.content)) as zip_file:
            zip_file.extract(file_name, python_dir)

    @staticmethod
    def __get_chrome_version():
        """
        Internal helper function that will return the Current Chrome Version
        Returns:
            String if the chrome version is found
            None if the its not found
        """
        try:
            platform, arch = Chrome.__get_platform()
            if platform == 'linux':
                with subprocess.Popen(['chromium-browser', '--version'], stdout=subprocess.PIPE) as process:
                    version = process.stdout.read().decode('utf-8').replace('Chromium', '').strip()
            elif platform == 'mac':
                process = subprocess.Popen(['/Applications/Google Chrome.app/Contents/MacOS/Google Chrome',
                                            '--version'], stdout=subprocess.PIPE)
                version = process.communicate()[0].decode('UTF-8').replace('Google Chrome', '').strip()
            elif platform == 'win':
                process = subprocess.Popen(['reg', 'query', 'HKEY_CURRENT_USER\\Software\\Google\\Chrome\\BLBeacon',
                                            '/v', 'version'], stdout=subprocess.PIPE, stderr=subprocess.DEVNULL,
                                           stdin=subprocess.DEVNULL)
                version = process.communicate()[0].decode('UTF-8').strip().split()[-1]
            else:
                return None
            return version
        except Exception as err:
            Log.warn("Exception while getting the chrome version installed in the system. {}".format(err))
            return None

    @staticmethod
    def __get_platform():
        """
        Internal helper function that will return us the platform and architecture of the machine in which the
         test is running
        Returns:
            A tuple where first element is the platform like mac, linux, win etc and second element is architecture
             64 or 32

        """
        arch = '64'
        if sys.platform.startswith('linux'):
            platform = 'linux'
        elif sys.platform == 'darwin':
            platform = 'mac'
        elif sys.platform.startswith('win'):
            platform = 'win'
            arch = '32'
        else:
            platform = None
        return platform, arch

    def add_cookie(self,auth_token):
        """
        This method helps to store auth-token in the session cookie
        This method accepts 1 argument : a dict containing the token and expiry
        Returns:
            Prints "cookie set successfully" if the operation succeed
        """
        authToken=auth_token.get('token')
        cookie_dict = {'name': 'AuthToken', 'value': authToken}
        try:
            self.ch.add_cookie(cookie_dict)
            Log.info("cookie set successfully")
        except Exception as e:
            Log.warn(e)
            Log.error("Error!!")
