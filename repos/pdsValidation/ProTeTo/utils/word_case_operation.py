__copyright__ = "Copyright 2020, McAfee"
__author__ = "balu_thomas@mcafee.com"


class WordCaseOperation:
    """
    A class that can be used to perform any kind of operation related to cases of a input string
    """

    @staticmethod
    def camel_to_snake(in_string):
        """
        A function to convert a camel case string to snake case
        Args:
            in_string (string): The input camel cased string to be converted to snake case

        Returns:
            A string in snake case format.
        """
        return ''.join(['_' + i.lower() if i.isupper()
                        else i for i in in_string]).lstrip('_')
