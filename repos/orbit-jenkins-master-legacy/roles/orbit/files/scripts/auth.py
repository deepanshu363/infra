from .radar import getUsersInProduct, getUsersByGroup
from .constants import TARGET_CONFIG_FOLDER
from .payload import options
import os


def configureAuthMatrix():
  """Retrieves the list of authorised users
  from radar and updates the JCASC configuration
  """
  if options.product_name is None:
    print('No product to configure authorization matrix ...')
    return
  print('Setting up authorisation matrix...')
  users = getUsersInProduct()
  writeConfiguration(users, "product_user", 2)
  admins = getUsersByGroup("ROOT")
  writeConfiguration(admins, "admin", 1)


def writeConfiguration(users, permission, patchTimes):
  """Updates the JCASC configuration with
  a list of authorised users

  Parameters:
  users (list): The list of authorised users
  """
  if len(users) == 0:
    print('No user records found...')
    return
  print('Patching authorisation file with user records...')
  filename = TARGET_CONFIG_FOLDER + '/jcasc/authorization.yaml'
  lines = []
  timesPatched = 0
  with open(filename, 'r') as f:
    line = f.readline()
    while line:
      lines.append(line)
      if '- name: "' + permission + '"' in line:
        timesPatched += 1
        indent = line[:line.index('- name')]
        lines.append(indent + '  entries:\n')
        for user in users:
          lines.append(indent + '    - user: ' + user + '\n')
      line = f.readline()
  if timesPatched != patchTimes:
    raise RuntimeError('Failed to patch authorization file with user records')
  with open(filename, 'w') as f:
    f.writelines(lines)


def deleteAuthMatrix():
  """Deletes the JCASC authorisation file
  """
  print('Deleting the authorisation matrix...')
  os.remove(TARGET_CONFIG_FOLDER + '/jcasc/authorization.yaml')
