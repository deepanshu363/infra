import requests
import requests_ntlm
from .proxies import no_proxy, use_proxy


def generateToken(service, url, username, password, attribute_name):
    print('Generating token for {}'.format(service))
    data = {'username': username, 'password': password}
    response = requests.post(url, data=data, proxies=no_proxy())
    response.raise_for_status()
    return response.json()[attribute_name]


def generateServiceAccountCreds(env, service, product, url, tokenUrl, token_attribute_name, password_attribute_name, domain_attribute_name, username, password):
    print('Generating service account for {}'.format(service))
    service_username = '{}_{}_Orbit'.format(env,product)
    service_password = ''
    if tokenUrl:
        token = generateToken(service, tokenUrl, username, password, token_attribute_name)
        headers = {'Authorization': 'Bearer ' + token}
        response = requests.post(url.format(service_username), headers=headers, proxies=no_proxy())
        response.raise_for_status()
    else:
        session = requests.Session()
        session.auth = requests_ntlm.HttpNtlmAuth(username, password)
        params = {
            'userName': service_username,
            'userEmail': 'N/A'
        }
        response = session.post(url, params=params, proxies=use_proxy())
        response.raise_for_status()

    if domain_attribute_name:
        service_username = response.json()[domain_attribute_name] + '\\\\' + service_username
    service_password = response.json()[password_attribute_name]
    
    return service_username, service_password
