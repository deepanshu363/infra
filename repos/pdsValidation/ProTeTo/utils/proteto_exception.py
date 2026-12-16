__copyright__ = "Copyright 2020, McAfee"
__author__ = "balu_thomas@mcafee.com"

from utils.logger import Log


class ProtetoException(Exception):
    """
    A class that overrides base Exception class of Python. This class can be used while returning error from
    one function. The class will automatically log the error message.
    TODO Need to check how we can save stacktrace if required.
    """
    def __init__(self, exception):
        """

        Args:
            exception (string or Exception): The error message or Exception that needs to returned
        """
        if isinstance(exception, str):
            Log.error(exception)
        else:
            Log.error(str(exception))
