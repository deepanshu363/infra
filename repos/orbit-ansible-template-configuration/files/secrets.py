# This script is used during the provisioning of a VM from a template
# to configure the VM for an environment (DEV, QA or PROD) by
# updating the placeholders in the JCASC YAML files with secret
# encrypted data and copying all the files to the required locations
# so that they can be read by Jenkins at start up.

import glob
import hashlib
import os
import subprocess

from .constants import SECRETS_FOLDER, SOURCE_CONFIG_FOLDER, TARGET_CONFIG_FOLDER
from .util import copyFiles, parseTokens, replaceInFiles
from .credentials import generateServiceAccountCreds
from .radar import getConfigurationValues


def generateSigningServiceToken(username, environment, secret):
    '''
    This function will concatenate the username and secret and return their sha256 digest.
    The resulting token is used for authentication against the signing service.
    '''
    if len(username) == 0 or len(secret) != 32:
        raise RuntimeError('Invalid input lengths while generating token')
    return hashlib.sha256(f"{username}-{environment}-{secret}".encode()).hexdigest()


def decryptSecrets(filename, password):
  """Decrypts symmetrically encrypted files

  Parameters:
  filename (str): The file to decrypt
  password (str): The password to use for decryption
  """
  p1 = subprocess.Popen(
    ['echo', password],
    stdout=subprocess.PIPE
  )
  p2 = subprocess.Popen(
    ['gpg', '--batch', '--yes', '--passphrase-fd', '0', filename],
    stdin=p1.stdout,
    stdout=subprocess.PIPE
  )
  p1.stdout.close()
  p2.communicate(timeout=10)
  if p2.returncode != 0:
    raise RuntimeError(
      'Decryption of secrets failed. ' +
      'GPG process exited with code "{}"'.format(
        p2.returncode
      )
    )


def configureSecrets(environment, product_name, password, radar_token):
  print('Decrypting common secrets...')
  decryptSecrets(
    '{}/common.json.gpg'.format(SECRETS_FOLDER),
    password
  )
  if os.path.exists('{}/provisioner_secrets.json.gpg'.format(SECRETS_FOLDER)) :
    print('Decrypting common provisioner secrets...')
    decryptSecrets(
      '{}/provisioner_secrets.json.gpg'.format(SECRETS_FOLDER),
      password
    )
  if os.path.exists('{}/provisioner_{}_secrets.json.gpg'.format(SECRETS_FOLDER, environment)) :
    print('Decrypting environment specific provisioner secrets...')
    decryptSecrets(
      '{}/provisioner_{}_secrets.json.gpg'.format(SECRETS_FOLDER, environment),
      password
    )
  print('Decrypting environment-specific secrets...')
  decryptSecrets(
    '{}/{}.json.gpg'.format(SECRETS_FOLDER, environment),
    password
  )
  print('Copying common configuration...')
  copyFiles(
    '{}/jcasc/*.*'.format(SOURCE_CONFIG_FOLDER),
    '{}/jcasc'.format(TARGET_CONFIG_FOLDER)
  )
  print('Copying job definitions...')
  copyFiles(
    '{}/jobs/*.*'.format(SOURCE_CONFIG_FOLDER),
    '{}/jobs'.format(TARGET_CONFIG_FOLDER)
  )
  print('Reading tokens for common configuration...')
  common_tokens = parseTokens('{}/common.json'.format(SECRETS_FOLDER))
  print('Replacing tokens in common configuration...')
  replaceInFiles(
    '{}/jcasc/*.*'.format(TARGET_CONFIG_FOLDER),
    common_tokens
  )
  if os.path.exists('{}/provisioner_secrets.json.gpg'.format(SECRETS_FOLDER)) :
    print('Reading tokens for provisioner configuration...')
    provisioner_tokens = parseTokens('{}/provisioner_secrets.json'.format(SECRETS_FOLDER))
    provisioner_tokens['SIGNING_SERVICE_USERNAME'] = product_name
    provisioner_tokens['SIGNING_SERVICE_PASSWORD'] = generateSigningServiceToken(
      product_name,
      environment,
      provisioner_tokens['SIGNING_SERVICE_SECRET']
    )
    if product_name is not None:
      signingServers = getConfigurationValues(environment, 'TRELLIX_SIGNING_SERVERS')
      fastSignApi = 'https://{}'.format(signingServers['FS_WINDOWS_SIGNING_SERVER'])
      fsTokenUrl = fastSignApi + ':4567/token'
      fsUserUrl = fastSignApi + ':4567/retrievecredentials?username={}'
      #Generate FastSign server credentials
      fsUser, fsPassword = generateServiceAccountCreds(
        environment, 
        "FastSign", 
        product_name, 
        fsUserUrl,
        fsTokenUrl,
        'access_token',
        'password',
        None,
        os.environ['FASTSIGN_USERNAME'],
        os.environ['FASTSIGN_PASSWORD']
      )
      provisioner_tokens['TRELLIX_SIGNING_SERVER_USERNAME'] = fsUser
      provisioner_tokens['TRELLIX_SIGNING_SERVER_PASSWORD'] = fsPassword

      cdaConfig = getConfigurationValues(environment, 'CDA_NODE_CONFIG')
      cdaUserUrl = cdaConfig["CDA_URL"] + '/Services/CDA/Users/CreateForOrbit'
      cdaUser, cdaPassword = generateServiceAccountCreds(
        environment, 
        "CDA", 
        product_name,
        cdaUserUrl,
        None,
        None,
        'token',
        'domainName',
        os.environ['CDA_USERNAME'],
        os.environ['CDA_PASSWORD']
      )
      provisioner_tokens['CDA_USERNAME'] = cdaUser
      provisioner_tokens['CDA_PASSWORD'] = cdaPassword

    print('Replacing tokens in common provisioner configuration...')
    replaceInFiles(
      '{}/jcasc/*.*'.format(TARGET_CONFIG_FOLDER),
      provisioner_tokens
    )
  if os.path.exists('{}/provisioner_{}_secrets.json.gpg'.format(SECRETS_FOLDER, environment)) :
    print('Reading tokens for provisioner configuration...')
    provisioner_tokens = parseTokens('{}/provisioner_{}_secrets.json'.format(SECRETS_FOLDER, environment))
    print('Replacing tokens in environment-specific provisioner configuration...')
    replaceInFiles(
      '{}/jcasc/*.*'.format(TARGET_CONFIG_FOLDER),
      provisioner_tokens
    )
  print('Reading tokens for environment-specific configuration...')
  environment_tokens = parseTokens('{}/{}.json'.format(SECRETS_FOLDER, environment))
  print('Replacing tokens in environment-specific configuration...')
  replaceInFiles(
    '{}/jcasc/*.*'.format(TARGET_CONFIG_FOLDER),
    environment_tokens
  )
  print('Replacing radar token in configuration...')
  replaceInFiles(
    '{}/jcasc/*.*'.format(TARGET_CONFIG_FOLDER),
    { "RADAR_TOKEN": radar_token }
  )


def deleteDecryptedSecrets():
  """Deletes decrypted secrets
  """
  for filename in glob.glob(SECRETS_FOLDER + '/*.json'):
    os.remove(filename)
