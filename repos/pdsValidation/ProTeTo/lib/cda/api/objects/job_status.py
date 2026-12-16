__copyright__ = "Copyright 2021, McAfee"
__author__ = "balu_thomas@mcafee.com"


class JobStatus:
    """
    A Class that represents the return value of getJobStatus API.
    """

    def __init__(self, response):
        """

        Args:
            response (dict): The dict having the content of the response (response.text) that is returned by
             the API Service Class
        """
        response = response['Content']
        self.guid = response['JobGuid']
        self.status = response['Job_Status']
        self.added_time = response['Job_Added']
        self.started_time = response['Job_Started']
        self.completed_time = response['Job_Completed']
        self.expiry_time = response['Lease_Expires']
        self.pod_number = response['Pod_Number']
        self.config_id = response['Config_ID']
        self.config_name = response['Config_Name']
        self.comments = response['Comments']
        self.pod_config = response['Pod_Config']
        if self.pod_config and 'machines' in self.pod_config:
            self.machines = response['Pod_Config']['machines']
        else:
            self.machines = None
