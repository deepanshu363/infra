import requests
import json

from .constants import SECRETS_FOLDER, RADAR_PORT


def getUrl(environment, endpoint):
  """Returns a radar URL for the endpoint in the specified environment

  Parameters:
  environment (str): The radar environment
  endpoint (str): The endpoint to append to the URL

  Returns:
  str: The radar URL for the requested environment and endpoint
  """
  if environment == 'dev':
    return 'https://radar-dev.orbit.corp.entsec.com:' + str(RADAR_PORT) + '/v1/api/' + endpoint
  elif environment == 'qa':
    return 'https://radar-qa.orbit.corp.entsec.com:' + str(RADAR_PORT) + '/v1/api/' + endpoint
  elif environment == 'prod':
    return 'https://radar.orbit.corp.entsec.com:' + str(RADAR_PORT) + '/v1/api/' + endpoint
  else:
    raise ValueError('Invalid radar environment ' + environment)


def getToken(environment):
  """Returns an authentication token for radar

  Parameters:
  environment (str): The radar environment for which to retrieve the token

  Returns:
  str: The authentication token for the requested radar environment
  """
  with open(SECRETS_FOLDER + '/' + environment + '.json', 'r') as f:
    return json.load(f)['ORBIT_RADAR_CRED_PLACEHOLDER']


def makeGetRequest(url, token):
  """Makes a GET request to radar and returns the JSON of the response

  Parameters:
  url (str): The radar URL to send the GET request to
  token (str): The authentication token

  Returns:
  str: The JSON of the response from radar
  """
  headers = {'authorization': 'Bearer ' + token}
  r = requests.get(url, headers=headers)
  r.raise_for_status()
  return r.json()


def makePostRequest(url, token):
  """Makes a POST request to radar and returns the response code

  Parameters:
  url (str): The radar URL to send the POST request to
  token (str): The authentication token

  Returns:
  str: The response code from radar
  """
  headers = {'authorization': 'Bearer ' + token}
  r = requests.post(url, headers=headers)
  r.raise_for_status()
  return r.status_code


def getUsersInProduct(environment, product):
  """Returns the list of users assigned to a product in radar

  Parameters:
  environment (str): The radar environment
  product (str): The orbit product name

  Returns:
  str: The list of users assigned to a product in radar
  """
  token = getToken(environment)
  print('Resolving product name to product id...')
  url = getUrl(environment, 'product/getProductByShortName?shortName=' + product)
  response = makeGetRequest(url, token)
  print('Retrieving user records for product...')
  url = getUrl(environment, 'Membership/UsersInProduct?productId=' + str(response['ProductID']))
  response = makeGetRequest(url, token)
  ldapUsers = filter(lambda x: x['type'] == 'LDAP', response)
  buildSystemLogins = map(lambda x: x['buildSystemLogin'].strip(), ldapUsers)
  return set(buildSystemLogins)


def createJobsForProduct(environment, product):
  """Creates jobs associated with a product in radar

  Parameters:
  environment (str) : The radar environment
  product (str) : The orbit product name

  Returns:
  str: The response code from radar
  """

  token = getToken(environment)
  print('Resolving product name to product id')
  url = getUrl(environment, 'product/getProductByShortName?shortName=' + product)
  response = makeGetRequest(url, token)
  print('Creating jobs for product...')
  url = getUrl(environment, '/product/createJobsForProduct?productId=' + str(response['ProductID']))
  response = makePostRequest(url, token)
  return response

def getJenkinsConfiguration(environment):
  """Returns the list of jenkins configuration values for group JENKINS_CONFIG

  Parameters:
  environment (str): The radar environment

  Returns:
  str: Key value pairs with the jenkins configuration
  """
  return getConfigurationValues(environment, 'JENKINS_CONFIG')

def getConfigurationValues(environment, group):
  """Returns the list of configuration values for a group

  Parameters:
  environment (str): The radar environment
  group (str): The group name

  Returns:
  str: Key value pairs with the jenkins configuration
  """
  token = getToken(environment)
  print(f'Retrieving values for group {group}...')
  url = getUrl(environment, f'buildConfiguration/GetValuesForGroup?group={group}')
  response = makeGetRequest(url, token)
  return response


def getDockerImages(environment, product):
  """Returns the list of docker images for the product in radar

  Parameters:
  environment (str): The radar environment
  product (str): The orbit product name

  Returns:
  str: The list of docker images for the product in radar
  """
  token = getToken(environment)
  print('Retrieving docker images for product...')

  url = getUrl(
    environment,
    'dockerImage/images?productName=' + (product if product != None else 'Orbit')
  )
  return makeGetRequest(url, token)

def getUsersByGroup(environment, group):
  """Returns a list of users assigned to a group in Radar

  Parameters:
  environment (str): The radar environment
  group (str): The group name

  Returns:
  str: The list of users assigned to a group in Radar
  """
  token = getToken(environment)
  print('Retrieving group users...')
  url = getUrl(environment, 'membership/group?name=' + group)
  response = makeGetRequest(url, token)
  users = response['users']
  ldapUsers = filter(lambda x: x['type'] == 'LDAP', users)
  buildSystemLogins = map(lambda x: x['buildSystemLogin'].strip(), ldapUsers)
  return set(buildSystemLogins)

def getArtifactoryInstance(environment):
  """Returns the list of active Artifactory instances in radar

  Parameters:
  environment (str): The radar environment

  Returns:
  str: The list of Artifactory instances in radar
  """
  token = getToken(environment)
  print('Retrieving Artifactory instances...')

  url = getUrl(
    environment,
    'ArtifactoryInstance/getAll'
  )
  return makeGetRequest(url, token)