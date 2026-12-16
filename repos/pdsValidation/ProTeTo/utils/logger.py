from logging.handlers import RotatingFileHandler
import os
import datetime
import re
import logging
import sys
from inspect import stack


class Log(object):
    """
    A Singleton Class that can be used for logging purpose.
    """
    class __Log:
        """
        Internal Private Class of ProTeTo Logger. This should not be used directly anywhere else.
        """
        def __init__(self, config=None):
            """

            Args:
                config (dict): A dictionary with configurations to setup th logger.
                    E.g. {log_path: <path where the log should be saved>,
                          log_level: <the maximum log level to be used in the log, like INFO, DEBUG etc.>}
                    When log path is not given we use the user's home directory by default
                    When log level is not given we use DEBUG level by default.
            """
            log_format = '%(asctime)s -- %(threadName)s -- %(levelname)s -- %(message)s'

            if config is not None and 'log_path' in config:
                log_path = config['log_path']
            else:
                cwd = os.path.expanduser("~")
                log_path = os.path.join(cwd, 'proteto', 'logs')
                if not os.path.exists(log_path):
                    os.makedirs(log_path)

            current_time = datetime.datetime.now()
            current_time = re.sub(r'[^\w]+', '_', str(current_time))
            log_path = os.path.join(log_path, current_time)
            self.log_path = log_path
            os.makedirs(log_path)
            log_path = os.path.join(log_path, current_time + ".log")

            if config is not None and 'log_level' in config:
                log_level = config['log_level']
                if log_level.lower() == 'debug':
                    log_level = logging.DEBUG
                elif log_level.lower() == 'warning' or log_level.lower() == 'warn':
                    log_level = logging.WARNING
                elif log_level.lower() == 'info':
                    log_level = logging.INFO
                elif log_level.lower() == 'error':
                    log_level = logging.ERROR
                elif log_level.lower() == 'critical':
                    log_level = logging.CRITICAL
            else:
                log_level = logging.DEBUG
            file_handler = RotatingFileHandler(filename=log_path, mode='a', maxBytes=100000000,
                                               backupCount=100, encoding='utf-8')
            file_handler.setLevel(log_level)
            file_handler.setFormatter(logging.Formatter(log_format))
            stdout_handler = logging.StreamHandler(sys.stdout)
            stdout_handler.setFormatter(logging.Formatter(log_format))
            stdout_handler.setLevel(log_level)
            logger_obj = logging.getLogger('__name__')
            logger_obj.handlers = []
            logger_obj.addHandler(file_handler)
            logger_obj.addHandler(stdout_handler)
            logger_obj.setLevel(log_level)
            self.logger = logger_obj
            self.info("Log Path: " + log_path)

        def info(self, msg):
            self.logger.info(" " + self.get_file_info() + " " + msg)

        def error(self, msg):
            self.logger.error(self.get_file_info() + " " + msg)

        def warn(self, msg):
            self.logger.warning(" " + self.get_file_info() + " " + msg)

        def critical(self, msg):
            self.logger.critical(self.get_file_info() + " " + msg)

        def debug(self, msg):
            self.logger.debug(self.get_file_info() + " " + msg)

        def fatal(self, msg):
            self.logger.fatal(self.get_file_info() + " " + msg)

        def get_log_path(self):
            return self.log_path

        @staticmethod
        def get_file_info():
            """
            Internal helper function that returns the file and line number from which the log is called.
            Returns:
                A String with file name and line number.
            """
            try:
                file_name = str(stack()[3][1])
                if '\\' in file_name:
                    file_name = file_name.split("\\")[-1]
                else:
                    file_name = file_name.split('/')[-1]
                file_info_string = " " + file_name + " " + str(stack()[3][2]) + " "
                return '{:-^35}'.format(file_info_string)
            except Exception as e:
                print(str(e))
                try:
                    file_name = str(stack()[2][1])
                    if '\\' in file_name:
                        file_name = file_name.split("\\")[-1]
                    else:
                        file_name = file_name.split('/')[-1]
                    file_info_string = " " + file_name + " " + str(stack()[2][2]) + " "
                    return '{:-^35}'.format(file_info_string)
                except Exception as e:
                    raise Exception("log file info failed ", str(e))

    __instance = None

    def __init__(self):
        raise Exception("Not the right way to use the logger module")

    @staticmethod
    def info(msg):
        """
        Function to log Info Level messages
        Args:
            msg (string or object): The message to be logged.

        Returns:
            None
        """
        if not Log.__instance:
            Log.__instance = Log.__Log()
        Log.__instance.info(str(msg))

    @staticmethod
    def error(msg):
        """
        Function to log Error Level messages
        Args:
            msg (string): The message to be logged.

        Returns:
            None
        """
        if not Log.__instance:
            Log.__instance = Log.__Log()
        Log.__instance.error(str(msg))

    @staticmethod
    def warn(msg):
        """
        Function to log Warn Level messages
        Args:
            msg (string): The message to be logged.

        Returns:
            None
        """
        if not Log.__instance:
            Log.__instance = Log.__Log()
        Log.__instance.warn(str(msg))

    @staticmethod
    def critical(msg):
        """
        Function to log Critical Level messages
        Args:
            msg (string): The message to be logged.

        Returns:
            None
        """
        if not Log.__instance:
            Log.__instance = Log.__Log()
        Log.__instance.critical(str(msg))

    @staticmethod
    def debug(msg):
        """
        Function to log Debug Level messages
        Args:
            msg (string): The message to be logged.

        Returns:
            None
        """
        if not Log.__instance:
            Log.__instance = Log.__Log()
        Log.__instance.debug(str(msg))

    @staticmethod
    def fatal(msg):
        """
        Function to log Fatal Level messages
        Args:
            msg (string): The message to be logged.

        Returns:
            None
        """
        if not Log.__instance:
            Log.__instance = Log.__Log()
        Log.__instance.fatal(str(msg))

    @staticmethod
    def step(msg):
        """
        Function to log beautified Step messages
        Args:
            msg (string): The message to be logged.

        Returns:
            None
        """
        if not Log.__instance:
            Log.__instance = Log.__Log()
        Log.__instance.info('\n' + '-'*200 + '\n' + ' '*80 + str(msg) + '\n' + '-'*200)

    @staticmethod
    def get_log_path():
        """
        A function that will return the path of the log file
        Returns:
            A string which represents the log path

        Raises:
            Exception
        """
        if not Log.__instance:
            raise Exception("Log instance not created yet.")
        return Log.__instance.get_log_path()

    @staticmethod
    def set_config(config):
        """
        A function which can be used to set the setup like log path and log level of the logger. This cannot be used
        after the log instance is already set.
        Args:
            config (dict): A dict with log setup details

        Returns:
            None
        """
        if Log.__instance is not None:
            raise Exception("Cannot change the config now")
        Log.__instance = Log.__Log(config)
