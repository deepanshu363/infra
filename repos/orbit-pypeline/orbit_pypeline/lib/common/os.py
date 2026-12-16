import platform 

def is_posix():
    return platform.system().lower() != 'windows'