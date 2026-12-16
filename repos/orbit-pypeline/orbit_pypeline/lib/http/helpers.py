from orbit_pypeline.lib.common.proxy_exceptions import no_proxy
import base64
import json
import logging
import os
import requests
import sys


logger = logging.getLogger('orbit-pypeline')


def add_credentials(data):
    token = os.getenv('REQUEST_TOKEN', None)
    if token is not None:
        data['headers']['Authorization'] = f'Bearer {token}'
    else:
        username = os.getenv('REQUEST_USERNAME', None)
        password = os.getenv('REQUEST_PASSWORD', None)
        if username is not None and password is not None:
            credentials = f"{username}:{password}"
            encoded_credentials = base64.b64encode(credentials.encode('utf-8')).decode('utf-8')
            data['headers']['Authorization'] = f'Basic {encoded_credentials}'


def parse_dict(data, key):
    value = data.get(key, {})
    if not isinstance(value, dict):
        logger.error(f"Invalid format for {key}. Expected dictionary, got {str(value)}.")
        sys.exit(4)
    else:
        for subkey in value:
            value[subkey] = str(value[subkey])
        return value


def parse_request_options(request_file):
    with open(request_file, 'r', encoding='utf-8') as file:
        data = json.load(file)
        if 'url' not in data or not isinstance(data['url'], str) or data['url'].strip() == "":
            logger.error("No url specified in the request file.")
            sys.exit(4)
        if 'error' in data:
            del data['error']
        data['headers'] = parse_dict(data, 'headers')
        data['params'] = parse_dict(data, 'params')
        data['json'] = data.get('json', None)
        data['data'] = data.get('data', None)
        add_credentials(data)
        logger.debug(f'HTTP request options: {json.dumps(data)}')
        return data


def execute_request(request):
    if request['data'] is not None:
        request['data'] = request['data'].encode('utf8')
    return requests.request(
        method=request['method'],
        url=request['url'],
        headers=request['headers'],
        params=request['params'],
        json=request['json'],
        data=request['data'],
        proxies=no_proxy(),
        allow_redirects=True,
    )


def write_response(response, response_file):
    if response.status_code >= 400:
        logger.error(
            f'Server responded with HTTP status {response.status_code} ' +
            f"and body '{response.text}'."
        )
    with open(response_file, 'w') as file:
        payload = {
            'status': response.status_code,
        }
        type = response.headers.get('content-type')
        if type is not None and type.startswith('application/json'):
            payload['body'] = response.json()
        else:
            payload['body'] = response.text
        json.dump(payload, file)
