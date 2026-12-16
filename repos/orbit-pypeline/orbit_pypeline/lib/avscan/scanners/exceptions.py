
class AVScanError(Exception):
    """Exception raised when AV Scan process gets an Error

    Attributes:
        build_record_id -- the build record Id of the Build
        status -- status of AV Scan
        message -- explanation of the error
    """

    def __init__(self, build_record_id, status='Failed', message="AV Scan has failed!"):
        self.build_record_id = build_record_id
        self.status = status
        self.message = message
        super().__init__(self.message)