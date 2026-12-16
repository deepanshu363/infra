from orbit_pypeline.lib.common import command
from orbit_pypeline.lib.radar.common import request


def get_value(key):
    return request.get('buildconfiguration/getvalue?key=' + key, None)


def get_values_for_group(groupName):
    return request.get('buildconfiguration/GetValuesForGroup?group=' + groupName, None)


def get_node_configuration_values(cpus=None, memory=None):
    node_config = get_values_for_group("CDA_NODE_CONFIG")
    ##CPU checks
    if cpus is None:
        cpus = int(node_config["CDA_DEFAULT_CPU"])
    else:
        requested_cpus = int(cpus)
        max_cpu = int(node_config["CDA_MAX_CPU"])
        if requested_cpus > max_cpu or requested_cpus < 1:
            raise ValueError("CPU must be a valid number between 1 and {}".format(max_cpu))
    ##Memory checks
    if memory is None:
        memory = int(node_config["CDA_DEFAULT_MEMORY"])
    else:
        requested_memory = int(memory)
        max_memory = int(node_config["CDA_MAX_MEMORY"])
        if requested_memory > max_memory or requested_memory < 1:
            raise ValueError("Memory must be a valid number between 1 and {}".format(max_memory))

    return cpus,int(memory)*1024
