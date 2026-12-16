__copyright__ = "Copyright 2021, McAfee"
__author__ = "balu_thomas@mcafee.com"


class PodMachinesInfo:
    """
    A Class that represents the details of POD's machines
    """

    def __init__(self, machine_list):
        """

        Args:
            machine_list (list): The list having the details of the machines
        """
        self.machines = []
        for machine in machine_list:
            self.machines.append(self.Machine(machine))

    class Machine:
        """
        Class that represents a Machine available in CDA
        """

        def __init__(self, machine_dict):
            """

            Args:
                machine_dict (dict): The dict required details of the machine of a POD
            """
            self.ip = machine_dict['IP']
            self.name = machine_dict['Machine_Name']
            self.os_type = machine_dict['OS_Type']
            self.eportal_name = machine_dict['EPortal_name']
            self.os_family = machine_dict['OS_Family']
            self.role = machine_dict['Role']
