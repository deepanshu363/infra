__copyright__ = "Copyright 2020, McAfee"
__author__ = "Mayank_Mishra@McAfee.com"

from pathlib import Path
from utils.proteto_exception import ProtetoException


class DirectoryUtils:
    """
    Class for having important util functions
    """

    @staticmethod
    def get_parent_directory(file_abs_path=__file__, levels=1):
        """
        Function to fetch root parent directory or parent directory for a file/script
        Args:
            file_abs_path (string):
            levels (int):

        Returns:

        """
        if levels is None:
            return Path(__file__).parents[1]
        else:
            if file_abs_path is not None:
                return Path(file_abs_path).parents[levels]
            else:
                raise ProtetoException("Please provide valid absolute file path")
