__copyright__ = "Copyright 2020, McAfee"
__author__ = "shravan_bommu@mcafee.com"

from urllib.parse import urljoin


class UrlStringHandling:
    """
    Class that will expose functions related to urls
    """

    @staticmethod
    def url_join(str1, str2):
        """
        Function to join urls
        Args:
            str1 (string): The first part of the url
            str2 (string): The part which has to be joined to the first part.

        Returns:
            A url string which is formed by joining second argument to the first one.
        """
        return urljoin(str1, str2)
