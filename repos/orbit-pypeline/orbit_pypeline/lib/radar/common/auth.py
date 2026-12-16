import requests
import os
import logging
from orbit_pypeline.lib.radar.common import url


logger = logging.getLogger('orbit-pypeline')


def read_token(token_file):
    if token_file is None:
        return None
    try:
        with open(token_file, 'r') as f:
            token = f.readline()
        logger.debug('Loaded authentication token from RADAR_TOKEN_FILE')
        return token
    except Exception as e:
        logger.warning('Failed to read token from RADAR_TOKEN file')
        return None


def write_token(token_file, token):
    if token_file is not None:
        try:
            with open(token_file, 'w') as f:
                f.write(token)
        except:
            logger.warning('Failed to write token to RADAR_TOKEN file')
            pass


def authenticate():
    token = os.getenv('RADAR_TOKEN')
    if token is not None:
        logger.debug('Loaded authentication token from RADAR_TOKEN env var')
        return token
    token_file = os.getenv('RADAR_TOKEN_FILE')
    token = read_token(token_file)
    if token is not None:
        return token
    username = os.getenv('RADAR_USERNAME')
    if username is None:
        raise ValueError(
            'No username found in RADAR_USERNAME and no token found in RADAR_TOKEN environment variable. ' +
            'Cannot authenticate.'
        )
    password = os.getenv('RADAR_PASSWORD')
    if password is None:
        raise ValueError(
            'No password found in RADAR_PASSWORD and no token found in RADAR_TOKEN environment variable. ' +
            'Cannot authenticate.'
        )
    account = os.getenv('RADAR_ACCOUNT', 'USER')
    if account == 'USER':
        logger.debug('Using user authentication...')
        endpoint = 'membership/authenticate'
    elif account == 'SERVICE':
        logger.debug('Using service account authentication...')
        endpoint = 'membership/authenticateservice'
    else:
        raise ValueError(
            'Unsupported value for RADAR_ACCOUNT environment variable. ' +
            'Must be one of USER or SERVICE, but found {}.'.format(account)
        )
    response = requests.post(url.geturl(endpoint), json={ 'username': username, 'password': password })
    response.raise_for_status()
    token = response.json()['Token']
    write_token(token_file, token)
    logger.info('Successfully authenticated using username and password')
    return token
