__copyright__ = "Copyright 2020, McAfee"
__author__ = "balu_thomas@mcafee.com"

from utils.logger import Log
from utils.proteto_exception import ProtetoException

from pandas import read_csv


class CsvOperation:
    """
    A Class that will host all CSV File operations
    """
    @staticmethod
    def read_csv(csv_file, no_header=False):
        """
        Function to read a CSV file and return the data as a dict.
        Args:
            csv_file (string or file handler): Input CSV file path or file handler
            no_header (boolean):  Flag to mention if the csv has header or not, by default we consider csv with header

        Returns:
            A list of dict, where each row is the member dict and column name as key on pass
            ProtetoException if reading CSV File fails
        """
        Log.info("-- read_csv() --")
        try:
            if no_header:
                data_frame = read_csv(csv_file, index_col=False, header=None)
                col_size = len(data_frame.columns)
                row = ['column_' + str(i) for i in range(1, col_size+1)]
                data_frame.columns = row
            else:
                data_frame = read_csv(csv_file, index_col=False)
            data_frame.dropna()
            return data_frame.to_dict('records')
        except Exception as err:
            return ProtetoException("Error while reading csv file. " + str(err))
