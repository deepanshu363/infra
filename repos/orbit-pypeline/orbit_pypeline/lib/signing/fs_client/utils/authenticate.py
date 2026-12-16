import logging
from orbit_pypeline.lib.common import auth, requests
from orbit_pypeline.lib.signing.fs_client.utils import url

logger = logging.getLogger('orbit-pypeline')

token = None

def get_token(server):
    global token
    if token is None:
        api_url = url.geturl(server, 'token')
        username, password = auth.get_credentials_from_environment('SIGNING_SERVER_USER', 'SIGNING_SERVER_PASS')
        response = requests.post(api_url, data={ 'username': username, 'password': password })
        response.raise_for_status()
        token = response.json()['access_token']
    return { 'Authorization': 'Bearer ' + token }
