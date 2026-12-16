__copyright__ = "Copyright 2020, McAfee"
__author__ = "Abhi_SRam@McAfee.com"

from utils.logger import Log
from utils.proteto_exception import ProtetoException
from utils.excel_operation import ExcelOperation

from filecmp import cmp
from os import walk, stat, path
from re import search


class CompareFiles:
    """
    A Class that will host all File comparing operations
    """
    @staticmethod
    def compare_files(file1, file2, shallow=False):
        """
        Function to compare two files by contents or by file stats.
        Args:
            file1 (str): Full path of Input file1
            file2 (str): Full path of Input file2
            shallow: If set to true, it only compares values of os.stats()

        Returns:
            A boolean indicating if the files compared are identical or not.
        """
        Log.info("-- compare_files() --")
        try:
            status = cmp(file1, file2, shallow)
            return status
        except Exception as err:
            return ProtetoException("Error while reading the file. " + str(err))

    @staticmethod
    def compare_files_by_size(file1, file2):
        """
        Function to compare two files by contents or by file stats.
        Args:
            file1 (str): Full path of Input file1
            file2 (str): Full path of Input file2

        Returns:
            A boolean indicating if the files compared are identical in size or not.
        """
        Log.info("-- compare_files_by_size() --")
        try:
            if stat(file1).st_size == stat(file2).st_size:
                return True
            else:
                return False
        except Exception as err:
            return ProtetoException("Error while reading the file. " + str(err))

    @staticmethod
    def get_list_of_files(directory, exceptions):
        """
        Function to compare two files by contents or by file stats.
        Args:
            directory (str): Full path of Input directory
            exceptions (str):  File types to be skipped

        Returns:
            A list of files and folders under the given directory.
        """
        Log.info("-- get_list_of_files() --")
        file_list = []
        try:
            for r, d, f in walk(directory):
                for file in f:
                    if exceptions is not None:
                        exp_status = False
                        for exp in exceptions:
                            if search(exp, file):
                                exp_status = True
                        if not exp_status:
                            file_list.append(path.join(r, file))
                    else:
                        file_list.append(path.join(r, file))
            Log.info(file_list)
            return file_list
        except Exception as err:
            return ProtetoException("Error while reading the file. " + str(err))

    @staticmethod
    def compare_directories(dir1, dir2, exp1=None, exp2=None):
        """
        Function to compare two directories by comparing each files by file size.
        Args:
            dir1 (str): Full path of Input directory1
            dir2 (str): Full path of Input directory2
            exp1 (str): exception of files in dir1 that need not be matched
            exp2 (str): exception of files in dir2 that need not be matched

        Returns:
            A boolean indicating if the directories compared are identical or not. Also creates a xls file
            which describes the details of comparison. The xls file will be present under under Log directory
        """
        Log.info("-- compare_directories() --")
        check_file = []
        flag = True

        file1_list = CompareFiles.get_list_of_files(dir1, exp1)
        file2_list = CompareFiles.get_list_of_files(dir2, exp2)

        for file1, file2 in zip(file1_list, file2_list):
            status = CompareFiles.compare_files_by_size(file1, file2)
            if not status:
                flag = False
            check_file.append([file1, file2, status])

        xls_path = path.join(Log.get_log_path(), "compare_directories_output.xls")
        column_names = ["Directory Path 1", "Directory Path 2", "Is identical"]
        ExcelOperation.write_excel(check_file, xls_path, column_names)

        return flag
