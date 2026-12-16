__copyright__ = "Copyright 2021, McAfee"
__author__ = "abhi_sram@mcafee.com"

from utils.logger import Log
from utils.proteto_exception import ProtetoException

from requests.adapters import HTTPAdapter
from time import sleep
import requests


class SplunkOperation:
    """
    A Class that will host functions related to splunk
    """

    __SPLUNK_SERVER = "https://ede-splsearch01.ede.bea.lab"
    __SPLUNK_PORT = 8088
    __SPLUNK_TIMEOUT = 100

    @staticmethod
    def push_raw_data_to_splunk(raw_data, splunk_token, splunk_server=None, splunk_port=None):
        """
        Function that sends data in raw format to splunk
        Args:
            raw_data (dict): Data that needs to be uploaded to splunk
            splunk_token (string): splunk token for an index
            splunk_server (string): *optional* splunk web server address,
             defaults to https://ede-splsearch01.ede.bea.lab
            splunk_port (integer): *optional* port at which splunk is listening, defaults to 8088

        Returns:
            0 if data upload to splunk is successful
            ProtetoException if sending data to splunk fails
        """
        Log.info("-- push_raw_data_to_splunk() --")
        return SplunkOperation.__push_data(raw_data, 'raw', splunk_token, splunk_server, splunk_port)

    @staticmethod
    def push_event_data_to_splunk(event_data, splunk_token, splunk_server=None, splunk_port=None):
        """
        Function that sends data as events to splunk
        Args:
            event_data (dict): Data that needs to be uploaded to splunk
            splunk_token (string):  splunk token for an index
            splunk_server (string): *optional* splunk web server address,
             defaults to https://ede-splsearch01.ede.bea.lab
            splunk_port (integer): *optional* port at which splunk is listening, defaults to 8088

        Returns:
            0 if pushing to splunk is successful
            ProtetoException if sending to splunk fails
        """
        Log.info("-- push_event_data_to_splunk() --")
        return SplunkOperation.__push_data(event_data, 'event', splunk_token, splunk_server, splunk_port)

    @staticmethod
    def __push_data(data, data_type, splunk_token, splunk_server, splunk_port):
        """
        Internal helper function that communicates with the specified or default Splunk server and pushes the data.
        Args:
            data (dict): The data to be pushed to Splunk
            data_type (string): The type of data to be pushed to Splunk. Valid values are 'event', 'raw'
            splunk_token (string):  Splunk token for an index
            splunk_server (string): Splunk web server address
            splunk_port (integer): Port at which splunk is listening

        Returns:
            0 for success
            ProtetoException in case of any error
        """

        Log.info("-- __push_data() --")

        try:
            if splunk_server is None:
                splunk_server = SplunkOperation.__SPLUNK_SERVER
            if splunk_port is None:
                splunk_port = SplunkOperation.__SPLUNK_PORT

            sleep(0.2)
            url = "%s:%d/services/collector/event" % (splunk_server, splunk_port)
            header = {"Authorization": "Splunk " + splunk_token}
            with requests.Session() as session:
                splunk_adapter = HTTPAdapter(max_retries=1)
                session.mount(splunk_server, splunk_adapter)
                Log.info("Payload to Splunk: {}".format(data))
                proxy_dict = {'http': None, 'https': None}
                if data_type == 'event':
                    response = session.post(url, json={'event': data}, headers=header, verify=False,
                                            timeout=SplunkOperation.__SPLUNK_TIMEOUT, proxies=proxy_dict)
                elif data_type == 'raw':
                    response = session.post(url, data=data, headers=header, verify=False,
                                            timeout=SplunkOperation.__SPLUNK_TIMEOUT, proxies=proxy_dict)
                if response.status_code != 200:
                    Log.error("Failed to send the data to splunk")
                    raise ProtetoException('response code is not 200')
                else:
                    Log.info("Data upload was successful")
                Log.info("Splunk Response: {}".format(response.json()))

                return 0

        except requests.exceptions.ProxyError as err:
            return ProtetoException("Proxy not configured! Failed to POST data to Splunk. {}".format(err))
        except Exception as err:
            return ProtetoException("Error: {}".format(err))
