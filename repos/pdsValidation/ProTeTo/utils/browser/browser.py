from selenium.webdriver import ActionChains

__copyright__ = "Copyright 2020, McAfee"
__author__ = "balu_thomas@mcafee.com"

from selenium.webdriver.common.by import By
from selenium.webdriver.support.wait import WebDriverWait
from selenium.webdriver.support import expected_conditions
from selenium.common.exceptions import TimeoutException
from time import sleep
import re

from utils.proteto_exception import ProtetoException
from utils.logger import Log


class Browser:
    """
    The class that replicates the functionality provided by Selenium. This class will be overridden by Chrome or
    Firefox or IE class. Do not call the instance of this class directly, instead use Chrome or Firefox classes.
    """

    def __init__(self, name, options_obj, options):
        """

        Args:
            name (string): name of the browser like 'chrome' etc.
            options_obj (webdriver Options): Options object of the respective web browser driver.
            options (dict): The selenium driver options to be added to this drive instance.
        """
        Log.info("-- Browser() --")
        self.__name = name
        self.__options = options_obj
        for k, v in dict(options).items():
            setattr(self.get_options(), k, v)
        self.__browser = None
        self.__tabs = 0

    def open_page(self, address, refresh=False, sso_page=False):
        """
        Function to load/open a web page
        Args:
            address (string): The url of the web page to be opened.
            refresh (boolean): Whether to refresh the page or not after initial page load is complete.
            sso_page (boolean): Set to True if the web application is SSO login enabled

        Returns:
            0 if passes
            ProtetoException if fails
        """
        Log.info("-- open_page() --")
        if address is not None and isinstance(address, str):
            log_address = str(address)
            log_address = re.sub(r'[\w]+:[\w@!#$%^&*()]+@', '', log_address)
            Log.info("Opening " + str(log_address))
            if sso_page:
                self.login_sso_applications(url=address)
            else:
                self.get_browser().get(address)
            if refresh:
                sleep(5)
                self.refresh()
            return 0
        else:
            raise ProtetoException("Need to provide valid URL address (String)")

    def get_browser(self):
        return self.__browser

    def close(self, tab_index=None, close_tab=False):
        """
        Function to close the browser and the web driver
        Args:
            tab_index: tab index which needs to be closed
            close_tab: Set to true when you want to close tab by tab index. Defaults to False and it will close all the
            tabs opened in current browser window.

        Returns:
            None
        """
        Log.info("-- close() --")
        if close_tab is True and tab_index is not None:
            self.get_browser().close()
            self.switch_focus_to_tab(tab_index=tab_index - 1)
        else:
            number_of_tabs = len(self.get_browser().window_handles)
            for i in reversed(range(number_of_tabs)):
                self.switch_focus_to_tab(tab_index=i)
                self.get_browser().close()
                sleep(2)

    def set_browser(self, browser):
        Log.info("-- set_browser() --")
        self.__browser = browser

    def get_options(self):
        return self.__options

    def maximize(self):
        """
        This function will maximize the browser window in the screen.
        Returns:
            None
        """
        Log.info("-- maximize() --")
        self.get_browser().maximize_window()

    def screenshot(self, file_path):
        """
        The function to take screenshot of current state of web browser.
        Args:
            file_path (string): The path to which the screenshot have to be saved.

        Returns:
            None
        """
        Log.info("-- screenshot() --")
        if not str(file_path).endswith('.png'):
            file_path += '.png'
        self.get_browser().save_screenshot(file_path)

    def refresh(self):
        """
        Function to refresh the web page
        Returns:
            None
        """
        Log.info("-- refresh() --")
        self.get_browser().refresh()

    def check_if_element_exists(self, element, element_type='xpath'):
        """

        Args:
            element: ID/XPATH of the element
            element_type: element type as xpath/id. Defaults to xpath

        Returns:
            True if element exists
            False if element does not exists
        """
        Log.info("-- check_if_element_exists() --")
        element_exists = False
        if element_type == 'xpath':
            element_exists = self.get_browser().find_elements_by_xpath(element)
        if element_type == 'id':
            element_exists = self.get_browser().find_elements_by_id(element)
        if not element_exists:
            return False
        return True

    def find_by_class(self, class_name, parent=None):
        """
        Find the elements of a web page by given class name
        Args:
            class_name (string): The class name of the elements(s) being searched
            parent (web element): Option parent variable under which the element has to be found

        Returns:
            list of elements with the given class name
        """
        Log.info("-- find_by_class() --")
        if parent is not None:
            return parent.find_elements_by_class_name(class_name)
        return self.get_browser().find_elements_by_class_name(class_name)

    def find_by_xpath(self, xpath, parent=None):
        """
        Find the elements of a web page by given xpath
        Args:
           xpath (string): The xpath of the element(s) being searched
           parent (web element): Option parent variable under which the element has to be found

        Returns:
           list of elements with the given xpath
       """
        Log.info("-- find_by_xpath() --")
        if parent is not None:
            return parent.find_elements_by_xpath(xpath)
        return self.get_browser().find_elements_by_xpath(xpath)

    def find_by_link_text(self, text, parent=None):
        """
        Find the elements of a web page by text of the link
        Args:
            text (string): The link text to be searched for
            parent (web element): The *Optional* parent web element under which the element has to be searched.

        Returns:
            list of element with given link text
        """
        Log.info("-- find_by_link_text() --")
        if parent is not None:
            return parent.find_elements_by_link_text(text)
        return self.get_browser().find_elements_by_link_text(text)

    def find_by_css_selector(self, css_selector, parent=None):
        """
        Find the elements of a web page by given css selector
        Args:
           css_selector (string): The css selector of the element(s) being searched
           parent (web element): Option parent variable under which the element has to be found

        Returns:
           list of elements with the given css selector
        """
        Log.info("-- find_by_css_selector() --")
        if parent is not None:
            return parent.find_elements_by_css_selector(css_selector)
        return self.get_browser().find_elements_by_css_selector(css_selector)

    def get_text_by_xpath(self, xpath):
        """
        Function to find the text of an element searched by xpath
        Args:
           xpath (string): The xpath of the element(s) being searched

        Returns:
           A string which contains the text from the web element.
        """
        Log.info("-- get_text_by_xpath() --")
        return self.get_browser().find_element_by_xpath(xpath).text

    def find_by_id(self, element_id, parent=None):
        """
        Find the elements of a web page by given id
        Args:
           element_id (string): The id of the element(s) being searched
           parent (web element): Option parent variable under which the element has to be found

        Returns:
           list of elements with the given id
        """
        Log.info("-- find_by_id() --")
        if parent is not None:
            return parent.find_elements_by_id(element_id)
        return self.get_browser().find_elements_by_id(element_id)

    def find_by_name(self, element_name, parent=None):
        """
        Find the elements of a web page by given name
        Args:
           element_name (string): The name of the element(s) being searched
           parent (web element): Option parent variable under which the element has to be found

        Returns:
           list of elements with the given name
        """
        Log.info("-- find_by_name() --")
        if parent is not None:
            return parent.find_elements_by_name(element_name)
        return self.get_browser().find_elements_by_name(element_name)

    def find_by_tag_name(self, tag_name, parent=None):
        """
        Find the elements of a web page by given tag_name like 'a', 'h1', 'div' etc.
        Args:
           tag_name (string): The tag name of the element(s) being searched
           parent (web element): Option parent variable under which the element has to be found

        Returns:
           list of elements with the given tag name
        """
        Log.info("-- find_by_tag_name() --")
        if parent is not None:
            return parent.find_elements_by_tag_name(tag_name)
        return self.get_browser().find_elements_by_tag_name(tag_name)

    @staticmethod
    def get_attribute(element, attribute_key):
        """
        Function returns the attribute of a given web element.
        Args:
            element (web element): The web element who's attribute value has to be returned
            attribute_key (string): The attribute of element to be searched

        Returns:
            A string which is the value of the given key's attribute.
        """
        return element.get_attribute(attribute_key)

    def find_by_attribute(self, element_type, element_name, attribute_key, attribute_value):
        """
        Find the elements of a web page by given element type and attribute value
        Args:
           element_type (string): The element type like id, class, name etc
           element_name (string): The name of the element, like class name, or element id etc.
           attribute_key (string): The attribute of the element
           attribute_value (string): The value of the attribute.

        Returns:
           list of elements with the given element type and attribute for pass
           ProtetoException for failure.
        """
        Log.info("-- find_by_attribute() --")
        elements = None
        if element_type.lower() == 'class':
            elements = self.find_by_class(element_name)
        elif element_type.lower() == 'tag_name':
            elements = self.find_by_tag_name(element_name)
        elif element_type.lower() == 'id':
            elements = self.find_by_id(element_name)
        else:
            ProtetoException("Unknown element type provided")

        return_list = []
        for element in elements:
            if self.get_attribute(element, attribute_key) == attribute_value:
                return_list.append(element)

        return return_list

    def wait_for_element_clickable_id(self, element_id, timeout=60):
        """
        Function to keep web driver on hold till a element is clickable and searched by id.
        Args:
            element_id (string): The id of the element to be searched.
            timeout (int): By default 60 seconds

        Returns:
            None
        """
        Log.info("-- wait_for_element_clickable_id() --")
        WebDriverWait(self.get_browser(),
                      timeout).until(expected_conditions.element_to_be_clickable((By.ID, element_id)))

    def wait_for_element_clickable_class(self, element_class, timeout=60):
        """
        Function to keep web driver on hold till a element is clickable and searched by class name.
        Args:
            element_class (string): The class name of the element to be searched.
            timeout (int): By default 60 seconds

        Returns:
            None
        """
        Log.info("-- wait_for_element_clickable_class() --")
        WebDriverWait(self.get_browser(),
                      timeout).until(expected_conditions.element_to_be_clickable((By.CLASS_NAME, element_class)))

    def wait_for_element_clickable_xpath(self, xpath, timeout=60):
        """
        Function to keep web driver on hold till a element is clickable and searched by xpath.
        Args:
            xpath (string): The xpath of the element to be searched.
            timeout (int): By default 60 seconds

        Returns:
            None
        """
        Log.info("-- wait_for_element_clickable_xpath() --")
        WebDriverWait(self.get_browser(),
                      timeout).until(expected_conditions.element_to_be_clickable((By.XPATH, xpath)))

    def wait_for_element_clickable_css_selector(self, css_selector, timeout=60):
        """
        Function to keep web driver on hold till a element is clickable and searched by css selector.
        Args:
            css_selector (string): The css selector of the element to be searched.
            timeout (int): By default 60 seconds

        Returns:
            None
        """
        Log.info("-- wait_for_element_clickable_css_selector() --")
        WebDriverWait(self.get_browser(),
                      timeout).until(expected_conditions.element_to_be_clickable((By.CSS_SELECTOR, css_selector)))

    def wait_for_element_clickable_link_text(self, text, timeout=60):
        """
        Function to keep web driver on hold till a element is clickable and searched by link text.
        Args:
            text (string): The link text of the element to be searched.
            timeout (int): By default 60 seconds

        Returns:
            None
        """
        Log.info("-- wait_for_element_clickable_link_text() --")
        WebDriverWait(self.get_browser(),
                      timeout).until(expected_conditions.element_to_be_clickable((By.LINK_TEXT, text)))

    def wait_for_element_visible_id(self, element_id, timeout=60):
        """
        Function to keep web driver on hold till a element is visible and searched by id.
        Args:
            element_id (string): The id of the element to be searched.
            timeout (int): By default 60 seconds

        Returns:
            None
        """
        Log.info("-- wait_for_element_visible_id() --")
        WebDriverWait(self.get_browser(),
                      timeout).until(expected_conditions.presence_of_element_located((By.ID, element_id)))

    def wait_for_element_visible_name(self, element_name, timeout=60):
        """
        Function to keep web driver on hold till a element is visible and searched by name.
        Args:
            element_name (string): The name of the element to be searched.
            timeout (int): By default 60 seconds

        Returns:
            None
        """
        Log.info("-- wait_for_element_visible_name() --")
        WebDriverWait(self.get_browser(),
                      timeout).until(expected_conditions.presence_of_element_located((By.NAME, element_name)))

    def wait_for_element_visible_xpath(self, xpath, timeout=60):
        """
        Function to keep web driver on hold till a element is visible and searched by xpath.
        Args:
            xpath (string): The xpath of the element to be searched.
            timeout (int): By default 60 seconds

        Returns:
            None
        """
        Log.info("-- wait_for_element_visible_xpath() --")
        WebDriverWait(self.get_browser(),
                      timeout).until(expected_conditions.presence_of_element_located((By.XPATH, xpath)))

    def wait_for_element_visible_class(self, class_name, timeout=60):
        """
        Function to keep web driver on hold till a element is visible and searched by class name.
        Args:
            class_name (string): The class name of the element to be searched.
            timeout (int): By default 60 seconds

        Returns:
            None
        """
        Log.info("-- wait_for_element_visible_class() --")
        WebDriverWait(self.get_browser(),
                      timeout).until(expected_conditions.presence_of_element_located((By.CLASS_NAME, class_name)))

    def wait_for_element_visible_css(self, css_selector, timeout=60):
        """
        Function to keep web driver on hold till a element is visible and searched by css selector.
        Args:
            css_selector (string): The css selector of the element to be searched.
            timeout (int): By default 60 seconds

        Returns:
            None
        """
        Log.info("-- wait_for_element_visible_css() --")
        WebDriverWait(self.get_browser(),
                      timeout).until(expected_conditions.presence_of_element_located((By.CSS_SELECTOR, css_selector)))

    def wait_for_element_visible_link_text(self, text, timeout=60):
        """
        Function to keep web driver on hold till a element is visible and searched by link text.
        Args:
            text (string): The link text of the element to be searched.
            timeout (int): By default 60 seconds

        Returns:
            None
        """
        Log.info("-- wait_for_element_visible_link_text() --")
        WebDriverWait(self.get_browser(),
                      timeout).until(expected_conditions.presence_of_element_located((By.LINK_TEXT, text)))

    def click_on_element_class(self, class_name, attribute_key=None, attribute_name=None, timeout=60):
        """
        The function to click on an element which is searched using class name
        Args:
            class_name (string): Name of the class of the element
            attribute_key (string): *Optional* attribute key of the element
            attribute_name (string): *Optional* attribute value of the key of the element
            timeout (int): Default is 60 seconds

        Returns:
            None
        """
        Log.info("-- click_on_element_class() --")
        self.wait_for_element_clickable_class(class_name, timeout)
        if attribute_key is not None and attribute_name is not None:
            element = self.find_by_attribute('class', class_name, attribute_key, attribute_name)[0]
        else:
            element = self.find_by_class(class_name)[0]
        element.click()

    def click_on_element_id(self, element_id, attribute_key=None, attribute_name=None, timeout=60):
        """
        The function to click on an element which is searched using id
        Args:
            element_id (string): Id of the element
            attribute_key (string): *Optional* attribute key of the element
            attribute_name (string): *Optional* attribute value of the key of the element
            timeout (int): Default is 60 seconds

        Returns:
            None
        """
        Log.info("-- click_on_element_id() --")
        self.wait_for_element_clickable_id(element_id, timeout)
        if attribute_key is not None and attribute_name is not None:
            element = self.find_by_attribute('class', element_id, attribute_key, attribute_name)[0]
        else:
            element = self.find_by_id(element_id)[0]
        element.click()

    def click_on_element_xpath(self, xpath, timeout=60):
        """
        The function to click on an element which is searched using xpath
        Args:
            xpath (string): Name of the class of the element
            timeout (int): Default is 60 seconds

        Returns:
            None
        """
        Log.info("-- click_on_element_xpath() --")
        self.wait_for_element_clickable_xpath(xpath, timeout)
        element = self.find_by_xpath(xpath)[0]
        element.click()

    def click_on_element_css_selector(self, css_selector, timeout=60):
        """
        The function to click on an element which is searched using css selector
        Args:
            css_selector (string): Name of the class of the element
            timeout (int): Default is 60 seconds

        Returns:
            None
        """
        Log.info("-- click_on_element_css_selector() --")
        self.wait_for_element_clickable_css_selector(css_selector, timeout)
        element = self.find_by_css_selector(css_selector)[0]
        element.click()

    def click_on_element_link_text(self, text, timeout=60):
        """
        The function to click on an element which is searched using link text
        Args:
            text (string): Name of the link text of the element
            timeout (int): Default is 60 seconds

        Returns:
            None
        """
        Log.info("-- click_on_element_link_text() --")
        self.wait_for_element_clickable_link_text(text, timeout)
        element = self.find_by_link_text(text)[0]
        element.click()

    def enter_text_class(self, class_name, text, clear_field=True):
        """
        Function to enter text to an text field element searched using class name
        Args:
            class_name (string): Class name of the text field element to which the text has to be entered.
            text (string): The text to be entered to the text field element
            clear_field (boolean): Whether or not to clear the text field before entering the text.

        Returns:
            None
        """
        Log.info("-- enter_text_class() --")
        self.wait_for_element_visible_class(class_name)
        field = self.find_by_class(class_name)[0]
        if clear_field:
            field.clear()
        field.send_keys(str(text))

    def enter_text_id(self, element_id, text):
        """
        Function to enter text to an text field element searched using id
        Args:
            element_id (string): Id of the text field element to which the text has to be entered.
            text (string): The text to be entered to the text field element

        Returns:
            None
        """
        Log.info("-- enter_text_id() --")
        self.wait_for_element_visible_id(element_id)
        field = self.find_by_id(element_id)[0]
        field.clear()
        field.send_keys(str(text))

    def enter_text_xpath(self, xpath, text, clear_field=True):
        """
        Function to enter text to an text field element searched using xpath
        Args:
            xpath (string): Xpath of the text field element to which the text has to be entered.
            text (string): The text to be entered to the text field element
            clear_field (boolean): Whether or not to clear the text field before entering the text.

        Returns:
            None
        """
        Log.info("-- enter_text_xpath() --")
        self.wait_for_element_visible_xpath(xpath)
        field = self.find_by_xpath(xpath)[0]
        if clear_field:
            field.clear()
        field.send_keys(str(text))

    def enter_text_name(self, name, text, clear_field=True):
        """
        Function to enter text to an text field element searched using element name
        Args:
            name (string): Name of the text field element to which the text has to be entered.
            text (string): The text to be entered to the text field element
            clear_field (boolean): Whether or not to clear the text field before entering the text.

        Returns:
            None
        """
        Log.info("-- enter_text_name() --")
        self.wait_for_element_visible_name(name)
        field = self.find_by_name(name)[0]
        if clear_field:
            field.clear()
        field.send_keys(str(text))

    def check_checkbox_xpath(self, xpath, key=None):
        """
        Function to check a checkbox searched using xpath. If the checkbox is already checked no action is taken
        Args:
            xpath (string): The xpath of the checkbox element
            key (string): *Optional* key to be entered in special cases.

        Returns:
            None
        """
        Log.info("-- check_checkbox_xpath() --")
        self.wait_for_element_visible_xpath(xpath)
        field = self.find_by_xpath(xpath)[0]
        if not field.is_selected():
            if key is not None:
                field.send_keys(key)
            else:
                field.click()
        else:
            Log.info("The check box is already checked. " + xpath)

    def uncheck_checkbox_xpath(self, xpath, key=None):
        """
        Function to uncheck a checkbox searched using xpath. If the checkbox is already unchecked no action is taken
        Args:
            xpath (string): The xpath of the checkbox element
            key (string): *Optional* key to be entered in special cases.

        Returns:
            None
        """
        Log.info("-- uncheck_checkbox_xpath() --")
        self.wait_for_element_visible_xpath(xpath)
        field = self.find_by_xpath(xpath)[0]
        if field.is_selected():
            if key is not None:
                field.send_keys(key)
            else:
                field.click()
        else:
            Log.info("The check box is already unchecked. " + xpath)

    def check_checkbox_css(self, css_selector):
        """
        Function to check a checkbox searched using css selector. If the checkbox is already checked no action is taken
        Args:
            css_selector (string): The xpath of the checkbox element

        Returns:
            None
        """
        Log.info("-- check_checkbox_css() --")
        self.wait_for_element_visible_css(css_selector)
        field = self.find_by_css_selector(css_selector)[0]
        if not field.is_selected():
            field.click()
        else:
            Log.info("The check box is already checked. " + css_selector)

    def execute_script(self, script, *args):
        """
        Function that will execute a script in the current web page
        Args:
            script (string): A script code that needs to be executed.
            *args (any): *Optional* arguments to be passed to the script

        Returns:
            None
        """
        Log.info("-- execute_script() --")
        self.get_browser().execute_script(script, args)

    def accept_alert(self, confirm_text=None):
        """
        Function to accept an alert opened in the web page.
        Args:
            confirm_text (String): *Optional* text of the alert box that needs to verified.

        Returns:
            0 on pass
            1 on fail
        """
        Log.info("-- accept_alert() --")
        browser_obj = self.get_browser()
        alert = browser_obj.switch_to.alert
        if confirm_text is not None:
            alert_text = str(alert.text)
            if alert_text.lower() != confirm_text.lower():
                Log.error("Wrong alert text found")
                Log.error("Expected: " + confirm_text)
                Log.error("Got: " + alert_text)
                return 1
        alert.accept()
        return 0

    def scroll_into_view(self, element, element_type='xpath', use_actions=False):
        """
        A function to scroll the window to a specific element
        *TODO*
        Args:
            element (web element): The element to which the window has to be scrolled
            element_type (string): The type of element to which we need to scroll. By default 'xpath'.
            use_actions (boolean): Where to use Actions to do the scroll

        Returns:
            None
        """
        # TODO Need to add support for all types of web elements.
        Log.info("-- scroll_into_view() --")
        if use_actions:
            actions = ActionChains(self.get_browser())
            actions.move_to_element(element).perform()
            return 0
        if element_type == 'xpath':
            self.find_by_xpath(element)
        if element_type == 'id':
            self.find_by_id(element)

    def scroll_to_xpath(self, xpath, use_actions=False):
        """
        A function to scroll the window to a specific xapth using scroll_into_view function

        Args:
            xpath (string): The xpath which we need to scroll.
            use_actions (boolean): Where to use Actions to do the scroll

        Returns:
            None
        """
        if use_actions is False:
            self.scroll_into_view(element=xpath, use_actions=False)
        else:
            self.scroll_into_view(element=self.find_by_xpath(xpath)[0], use_actions=True)

    def click_using_actions(self, element):
        """
        Function to click on an element using ActionChains
        Args:
            element (web element): The element on which we need to click

        Returns:
            None
        """
        Log.info("-- click_using_actions() --")
        actions = ActionChains(self.get_browser())
        actions.move_to_element(element)
        actions.pause(2)
        actions.click(element)
        actions.perform()

    def click_using_actions_with_xpath(self, xpath):
        """
        Function to click on an element using ActionChains
        Args:
            xpath (string): The xpath which we need to click.

        Returns:
            None
        """
        Log.info("-- click_using_actions() --")
        actions = ActionChains(self.get_browser())
        element = (self.get_browser()).find_element_by_xpath(xpath)
        actions.move_to_element(element)
        actions.pause(2)
        actions.click(element)
        actions.perform()

    def enter_text_using_actions(self, text):
        """
        Function which will allow us to enter text using ActionChains
        Args:
            text (string): The text to be entered.

        Returns:
            None
        """
        Log.info("-- enter_text_using_actions() --")
        actions = ActionChains(self.get_browser())
        actions.send_keys(text)
        actions.pause(1)
        actions.perform()

    def check_alert_exist(self, wait_time=10):
        """
        This method used to check alert exist or not
        Args:
            wait_time (int): Timeout to check alert pop up

        Returns:
            True: If alert window exists
            False: If alert window not exists
        """
        try:
            WebDriverWait(self.get_browser(), wait_time).until(expected_conditions.alert_is_present(),
                                                               'Timeout Waiting for Alert')
            return True
        except TimeoutException:
            return False

    def open_new_tab(self, url=None):
        """
        This method opens up a new tab in same windows and changes the focus on the new tab.
        Args:
            url: URL to be opened in new tab

        Returns:
            Number of tabs currently opened
        """
        browser_obj = self.get_browser()
        self.execute_script("window.open('');")
        Log.debug("Changing focus on new tab")
        self.__tabs = len(browser_obj.window_handles)
        self.switch_focus_to_tab(tab_index=self.__tabs - 1)
        if url is not None:
            browser_obj.get(url)
        return self.__tabs

    def switch_focus_to_tab(self, tab_index=None):
        """
        This method switches the focus on opened new tab
        Args:
            tab_index: Index of the tab to switch the focus. Defaults to 0 which is change the focus on first tab.

        Returns:
            None
        """
        browser_obj = self.get_browser()
        if tab_index is not None:
            browser_obj.switch_to.window(browser_obj.window_handles[tab_index])
        else:
            browser_obj.switch_to.window(browser_obj.window_handles[0])

    def is_displayed_xpath(self, xpath):
        """
        This method is used to check element is displayed or not
        Args:
            xpath (string): The xpath of the element to check dispalyed or not

        Returns:
            True: if element displayed
            False:if not displayed
        """
        elements = self.find_by_xpath(xpath)
        if len(elements) >= 1:
            return elements[0].is_displayed()
        return False

    def login_sso_applications(self, url, timeout=3):
        """
        This method allows to login sso applications.
        This method stops loading of URL in between and to execute scripts, if needed to login to the sso applications.
        Args:
            url: The url of the web page to be opened.
            timeout: Timeout for page load. Defaults to 3 seconds

        Returns:
            0 if successful
            ProtetoException if fails
        """
        if url is not None and isinstance(url, str):
            try:
                sleep(2)
                self.set_page_load_timeout(timeout=timeout)
                self.get_browser().get(url)
            except Exception as timeout_exception:
                Log.warn("Page Load Timeout: {}".format(timeout_exception))
                self.set_page_load_timeout()
            return 0
        else:
            raise ProtetoException("Need to provide valid URL address (String)")

    def set_page_load_timeout(self, timeout=300):
        """
        This method increases the page load timeout.
        Args:
            timeout (int) (optional): Page Load Timeout Value in seconds. Defaults to 300 seconds

        Returns:
            None
        """
        Log.debug("Setting page load timeout to {} seconds".format(timeout))
        self.get_browser().set_page_load_timeout(timeout)
