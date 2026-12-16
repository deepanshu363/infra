__copyright__ = "Copyright 2021, McAfee"
__author__ = "balu_thomas@mcafee.com"


class CdaConfig:
    """
    A Class that represents the return value of getConfig API.
    """

    def __init__(self, response):
        """

        Args:
            response (dict): The dict having the content of the response (response.text) that is returned by
             the API Service Class
        """
        config = response['Config']
        if response['Status'].lower() == 'ok':
            self.status = True
        else:
            self.status = False
        self.user_full_name = config['Author']['FullName']
        self.user_name = config['Author']['UserName']
        self.user_domain = config['Author']['DomainName']
        self.user_email = config['Author']['EMail']
        self.config_id = config['ID']
        self.config_name = config['Name']
        self.solution_id = config['cdaSolutionID']
        self.pod_type = config['podType']
        self.created_on = config['createdOn'].replace('/', '')

        self.machines = []
        for machine in config['Machines']:
            self.machines.append(self.Machine(machine))

        self.software_list = []
        for software in config['Softwares']:
            self.software_list.append(self.Software(software))

    class Machine:
        """
        Internal class to represent Machine details of getConfig API response
        """
        def __init__(self, machine_dict):
            self.name = machine_dict['machineName']
            self.display_name = machine_dict['viewMachineName']

    class Software:
        """
        Internal class to represent Software details of getConfig API response
        """
        def __init__(self, software_dict):
            self.name = software_dict['SoftAssign']['SoftwareName']
            self.version = software_dict['SoftAssign']['Version']
            self.promotion_state = software_dict['SoftAssign']['PromoState']
