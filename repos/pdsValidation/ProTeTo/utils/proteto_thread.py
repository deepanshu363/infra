__copyright__ = "Copyright 2020, McAfee"
__author__ = "balu_thomas@mcafee.com"

from threading import Thread
from datetime import datetime
from typing import Any

from utils.proteto_exception import ProtetoException


class ProtetoThread(Thread):
    """
    A class that Overrides Python's default Thread Class. This class is modified to return the return value from
    the functions called in Thread. This class also has a function that can be used to kill itself.
    """

    def __init__(self, target=None, name=None, args=(), kwargs=None, daemon=None):
        """
        Args:
            target (function): Callable object to be invoked by the run() method. Defaults to None, meaning nothing
                is called.
            name (string): Thread name. By default, a unique name is constructed of the form "Thread-N" where N is
                a small decimal number.
            args (tuple or array): Argument tuple for the target invocation. Defaults to ().
            kwargs (dict): Dictionary of keyword arguments for the target invocation. Defaults to {}.
            daemon (boolean): Whether to run the thread as a daemon or not
        """
        self._tstate_lock = None
        self.__return = None
        Thread.__init__(self, None, target, name, args, kwargs, daemon=daemon)

    def run(self):
        """
        Method representing the thread's activity. Overrides Thread class run function to support return value of
        function being called.

        Returns:
             None

        """
        if self._target is not None:
            self.__return = self._target(*self._args, **self._kwargs)

    def join(self, timeout=None) -> Any:
        """
        Overrides Thread class join function. This functions wait for thread to be completed and returns the return
        value from the function that got executed through the thread.
        Args:
            timeout (float): Time until which this function should wait for the thread to end.

        Returns:
             Return value from the function called through the thread.

        """
        Thread.join(self, timeout)
        return self.__return

    def kill(self):
        """
        A function to kill the thread.

        Returns:
            0 on success.
            ProtetoException on error

        """
        start_time = datetime.now()
        try:
            while True:
                self._tstate_lock.release()
                self._tstate_lock = None
                self._stop()
                if not self.is_alive():
                    return 0
                if (datetime.now() - start_time).total_seconds() > 300:
                    return ProtetoException("Timeout while trying to kill the thread")
        except Exception as err:
            return ProtetoException("Exception while trying to kill the thread. {}".format(err))
