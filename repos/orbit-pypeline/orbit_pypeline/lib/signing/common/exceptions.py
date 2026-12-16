from requests import RequestException

class SigningError(RequestException):
    """Exception raised for errors in communicating with Signing Server.

    Attributes:
        message -- explanation of the error
        status_code -- the status code returned from Signing API call
        resp_content -- response of the failed signing call
    """

    def __init__(self, message: str, status_code=None, resp_content=None, *args: object) -> None:
        self.status_code = status_code
        self.message = message
        self.response = resp_content
        super().__init__(f"{self.message} - {self.status_code} - {self.response}", *args)