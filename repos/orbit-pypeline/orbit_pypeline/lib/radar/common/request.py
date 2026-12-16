import requests
import logging
from orbit_pypeline.lib.radar.common.url import geturl
from orbit_pypeline.lib.radar.common.auth import authenticate
from orbit_pypeline.lib.common.proxy_exceptions import no_proxy


def get(url, payload, silent=False):
    token = authenticate()
    logger = logging.getLogger('orbit-pypeline')
    logger.debug('Making Radar GET request to ' + url)
    response = requests.get(
        geturl(url),
        headers = {'Authorization': 'Bearer ' + token},
        params=payload,
        proxies=no_proxy()
    )
    if not silent and not response.ok:
        print(response.text)
    response.raise_for_status()
    return response.json()


def post(url, payload, params=None):
    token = authenticate()
    logger = logging.getLogger('orbit-pypeline')
    logger.debug('Making Radar POST request to ' + url)
    response = requests.post(
        geturl(url),
        headers = {'Authorization': 'Bearer ' + token},
        json=payload,
        params=params,
        proxies=no_proxy()
    )
    if not response.ok:
        print(response.text)
    response.raise_for_status()
    if response.text and response.text != 'OK':
        return response.json()
    else:
        return 'OK'
