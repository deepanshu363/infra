__copyright__ = "Copyright 2021, McAfee"
__author__ = "balu_thomas@mcafee.com"


class CdaMachines:
    """
    A Class that represents the return value of getCDAMachines API.
    """

    def __init__(self, response):
        """

        Args:
            response (dict): The dict having the content of the response (response.text) that is returned by
             the API Service Class
        """
        response = response['Content']
        self.machines = []
        for machine in response:
            self.machines.append(self.Machine(machine))

    class Machine:
        """
        Class that represents a Machine available in CDA
        """

        def __init__(self, machine_dict):
            """

            Args:
                machine_dict (dict): The dict with all details of the machine from the response of getCDAMachines API.
            """
            self.name = machine_dict['Name']
            self.role = machine_dict['Role']
            self.display_name = machine_dict['DisplayName']
            self.bitness = machine_dict['Bitness']
            self.os_type = machine_dict['OSType']
            self.os_family = machine_dict['OSFamily']
            self.language = machine_dict['OSLanguage']
