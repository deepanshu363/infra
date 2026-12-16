env = None


def getenv():
    """
    Returns the global environment value, if available
    """
    global env
    if env is None:
        raise ValueError('Attempted to get environment value, but it is not set')
    return env


def setenv(e):
    """
    Sets the global environment value, if not set already
    """
    global env
    if env is not None:
        raise ValueError('Attempted to set environment value, but it is already set')
    env = e


def add_argument(parser):
    """
    Adds the environment argument option to a parser.
    Implemented in common module for reusability.
    """
    parser.add_argument(
        '-E',
        '--environment',
        choices=['dev', 'qa', 'prd', 'prod'],
        required=True,
        help='The environment in which to execute the commands'
    )

