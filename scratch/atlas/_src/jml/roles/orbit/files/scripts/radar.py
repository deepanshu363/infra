import requests
import json

from .payload import options
from .proxies import no_proxy

def getUrl(endpoint):
  """Returns a radar URL for the endpoint

  Parameters:
  endpoint (str): The endpoint to append to the URL

  Returns:
  str: The radar URL for the requested environment and endpoint
  """
  if options.orbit_environment == 'dev':
    return 'https://radar-dev.orbit.corp.entsec.com/api/' + endpoint
  elif options.orbit_environment == 'qa':
    return 'https://radar-qa.orbit.corp.entsec.com/api/' + endpoint
  elif options.orbit_environment == 'prod':
    return 'https://radar.orbit.corp.entsec.com/api/' + endpoint
  else:
    raise ValueError('Invalid radar environment ' + options.orbit_environment)



def makeGetRequest(url):
  """Makes a GET request to radar and returns the JSON of the response

  Parameters:
  url (str): The radar URL to send the GET request to

  Returns:
  str: The JSON of the response from radar
  """
  headers = {'authorization': 'Bearer ' + options.secrets.RADAR_TOKEN}
  r = requests.get(url, headers=headers, proxies=no_proxy())
  r.raise_for_status()
  return r.json()


def makePostRequest(url, payload):
  """Makes a POST request to radar and returns the response code

  Parameters:
  url (str): The radar URL to send the POST request to
  payload (object): The payload to include in the request

  Returns:
  str: The response code from radar
  """
  headers = {'authorization': 'Bearer ' + options.secrets.RADAR_TOKEN}
  r = requests.post(url, json=payload, headers=headers, proxies=no_proxy())
  r.raise_for_status()
  return r.status_code


def getUsersInProduct():
  """Returns the list of users assigned to a product in radar
  Returns:
  str: The list of users assigned to a product in radar
  """
  print('Retrieving user records for product...')
  url = getUrl('Membership/UsersInProduct?productId=' + str(options.product_id))
  response = makeGetRequest(url)
  ldapUsers = filter(lambda x: x['type'] == 'LDAP', response)
  buildSystemLogins = map(lambda x: x['buildSystemLogin'].strip(), ldapUsers)
  return set(buildSystemLogins)


def createJobsForProduct():
  """Creates jobs associated with a product in radar

  Parameters:
  product (int) : The orbit product id

  Returns:
  str: The response code from radar
  """

  print('Creating jobs for product...')
  url = getUrl('product/createJobsForProduct')
  response = makePostRequest(url, { "ProductId": options.product_id })
  return response

def getJenkinsConfiguration():
  """Returns the list of jenkins configuration values for group JENKINS_CONFIG

  Returns:
  str: Key value pairs with the jenkins configuration
  """
  return getConfigurationValues('JENKINS_CONFIG')

def getConfigurationValues(group):
  """Returns the list of configuration values for a group

  Parameters:
  group (str): The group name

  Returns:
  str: Key value pairs with the jenkins configuration
  """
  print(f'Retrieving values for group {group}...')
  url = getUrl(f'buildConfiguration/GetValuesForGroup?group={group}')
  response = makeGetRequest(url)
  return response

def getConfigurationValue(value):
  """Returns a configuration value

  Parameters:
  value (str): The value key

  Returns:
  str: The Jenkins configuration value
  """
  print(f'Retrieving value for key {value}...')
  url = getUrl(f'buildConfiguration/GetValue?key={value}')
  response = makeGetRequest(url)
  return response

def getDockerImages():
  """Returns the list of docker images for the product in radar

  Returns:
  str: The list of docker images for the product in radar
  """
  print('Retrieving docker images for product...')

  url = getUrl(
    'dockerImage/images?productName=' + (options.product_name if options.product_name != None else 'Orbit')
  )
  return makeGetRequest(url)

def getUsersByGroup(group):
  """Returns a list of users assigned to a group in Radar

  Parameters:
  group (str): The group name

  Returns:
  str: The list of users assigned to a group in Radar
  """
  print('Retrieving group users...')
  url = getUrl('membership/group?name=' + group)
  response = makeGetRequest(url)
  users = response['users']
  ldapUsers = filter(lambda x: x['type'] == 'LDAP', users)
  buildSystemLogins = map(lambda x: x['buildSystemLogin'].strip(), ldapUsers)
  return set(buildSystemLogins)

def getArtifactoryInstance():
  """Returns the list of active Artifactory instances in radar

  Returns:
  str: The list of Artifactory instances in radar
  """
  print('Retrieving Artifactory instances...')

  url = getUrl('ArtifactoryInstance/getAll')
  return makeGetRequest(url)
