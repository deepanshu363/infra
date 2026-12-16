import os.path


def get_command_name(file):
    """
    Parses the command name from the name of a file
    """
    return os.path.basename(file).replace('_', '-')[:-3]
