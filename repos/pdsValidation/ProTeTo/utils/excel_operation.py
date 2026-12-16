__copyright__ = "Copyright 2020, McAfee"
__author__ = "balu_thomas@mcafee.com"

from utils.logger import Log
from utils.proteto_exception import ProtetoException

from pandas import read_excel, DataFrame, ExcelWriter


class ExcelOperation:
    """
    A Class that will host all Excel File operations
    """
    @staticmethod
    def read_excel(excel_file, no_header=False):
        """
        Function to read a Excel file and return the data as a dict.
        Args:
            excel_file (string or file handler): Input csv file path or file handler
            no_header (boolean):  Flag to mention if the csv has header or not, by default we consider csv with header

        Returns:
            A list of dict, where each row is the member dict and column name as key
            ProtetoException if reading Excel File fails
        """
        Log.info("-- read_excel() --")
        try:
            if no_header:
                data_frame = read_excel(excel_file, index_col=False, header=None)
                col_size = len(data_frame.columns)
                row = ['column_' + str(i) for i in range(1, col_size+1)]
                data_frame.columns = row
            else:
                data_frame = read_excel(excel_file, index_col=False)
            data_frame.dropna()
            return data_frame.to_dict('records')
        except Exception as err:
            return ProtetoException("Error while reading excel file. " + str(err))

    @staticmethod
    def write_excel(input_data, file_path, columns=(), header=True, index=False, sheet_name="Sheet1", mode=None):
        """
        Function to convert the input dictionary to Pandas DataFrame and then save it as an Excel File.
        Args:
            input_data (dict or list): The data that needs to be saved as excel file
            file_path (string): The path to which the excel file needs to be saved.
            columns (list): The list of column names for the Excel. Defaults to *empty tuple*
            header (boolean): Whether or not not the excel file has header. Defaults to *True*
            index (list): The index for the rows to be created. Defaults to *False*
            sheet_name (str): The Sheet name which user want write or append
            mode (char): 'a': append mode
        Returns:
            0 for Success
            ProtetoException for Failure
        """

        Log.info("-- write_excel() --")
        try:
            if type(input_data) == list:
                data_frame = ExcelOperation.list_to_data_frame(input_data, columns=columns, index=index)
            elif type(input_data) == dict:
                data_frame = ExcelOperation.dict_to_data_frame(input_data, columns=columns, index=index)
            else:
                return ProtetoException("Data is neither a list nor a dictionary")

            if isinstance(data_frame, ProtetoException):
                return data_frame
            if not index:
                if mode == 'a':
                    with ExcelWriter(file_path, mode='a') as writer:
                        data_frame.to_excel(writer,  header=header, index=False, sheet_name=sheet_name)
                else:
                    data_frame.to_excel(file_path, header=header, index=False, sheet_name=sheet_name)
            else:
                if mode == 'a':
                    with ExcelWriter(file_path, mode='a') as writer:
                        data_frame.to_excel(writer, header=header, sheet_name=sheet_name)
                else:
                    data_frame.to_excel(file_path, header=header, sheet_name=sheet_name)
            return 0
        except Exception as err:
            return ProtetoException("Exception while saving the excel file. {}".format(err))

    @staticmethod
    def dict_to_data_frame(input_dict, columns, index):
        """
        A helper function that can be used to convert a dictionary to a Pandas DataFrame.
        Args:
            input_dict (dict): The input dictionary that needs to be converted in to a DataFrame
            columns (list): The list of column names for the DataFrame.
            index (lists): The index that needs to be added to each rows.

        Returns:
            DataFrame for Success
            ProtetoException for Failure
        """
        Log.info("-- dict_to_data_frame() --")
        try:
            if index:
                data_frame = DataFrame(list(input_dict.values()), columns=columns, index=index)
            else:
                data_frame = DataFrame(list(input_dict.values()), columns=columns)
            return data_frame
        except Exception as err:
            return ProtetoException("Exception while converting dict to DataFrame. {}".format(err))

    @staticmethod
    def list_to_data_frame(input_list, columns, index):
        """
        A helper function that can be used to convert a list to a Pandas DataFrame.
        Args:
            input_list (list): The input list that needs to be converted in to a DataFrame
            columns (list): The list of column names for the DataFrame.
            index (lists): The index that needs to be added to each rows.

        Returns:
            DataFrame for Success
            ProtetoException for Failure
        """
        Log.info("-- list_to_data_frame() --")
        try:
            if index:
                data_frame = DataFrame(input_list, columns=columns, index=index)
            else:
                data_frame = DataFrame(input_list, columns=columns)
            return data_frame
        except Exception as err:
            return ProtetoException("Exception while converting list to DataFrame. {}".format(err))
