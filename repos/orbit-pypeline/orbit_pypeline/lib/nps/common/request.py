import requests
import logging
from orbit_pypeline.lib.common import auth, config, proxy_exceptions


logger = logging.getLogger('orbit-pypeline')

def get_headers():
    user, password = auth.get_credentials_from_environment('CDA_USERNAME','CDA_PASSWORD')
    return {
        'apiUsername': user,
        'apiToken': password,
    }


def cda_url(endpoint):
    base_url = config.get_value('CDA_URL')
    return f'{base_url}/{endpoint}'


def post(endpoint, payload):
    url = cda_url(endpoint)
    headers = get_headers()
    response = requests.post(
        url,
        headers = headers,
        json=payload,
        proxies=proxy_exceptions.no_proxy()
    )
    if not response.ok:
        logger.debug(response.text)
    response.raise_for_status()
    return response.json()


def get(endpoint, params):
    url = cda_url(endpoint)
    headers = get_headers()
    response = requests.get(
        url,
        headers = headers,
        params=params,
        proxies=proxy_exceptions.no_proxy()
    )
    if not response.ok:
        logger.debug(response.text)
    response.raise_for_status()
    return response.json()
