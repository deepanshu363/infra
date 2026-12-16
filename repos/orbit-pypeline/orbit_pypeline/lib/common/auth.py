import os

def get_credentials_from_environment(username_variable, password_variable):

    username = os.getenv(username_variable)
    if username is None:
        raise ValueError(
            f'No username found in environment variable {username_variable}. '+
            'Cannot authenticate.'
        )
    password = os.getenv(password_variable)
    if password is None:
        raise ValueError(
            f'No password found in environment variable {password_variable}. '+
            'Cannot authenticate.'
        )

    return username,password
