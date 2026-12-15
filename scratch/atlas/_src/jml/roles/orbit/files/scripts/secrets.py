# This script is used during the provisioning of a VM from a template
# to configure the VM for an environment (DEV, QA or PROD) by
# updating the placeholders in the JCASC YAML files with secret
# data and copying all the files to the required locations
# so that they can be read by Jenkins at start up.

from .constants import SOURCE_CONFIG_FOLDER, TARGET_CONFIG_FOLDER
from .payload import options
from .ssh_keys import generate_keys
from .util import copyFiles, replaceInFiles, lockPermissionsOnFiles

def configureSecrets():
  print('Copying configuration...')
  copyFiles(
    '{}/jcasc/*.*'.format(SOURCE_CONFIG_FOLDER),
    '{}/jcasc/'.format(TARGET_CONFIG_FOLDER)
  )
  print('Copying job definitions...')
  copyFiles(
    '{}/jobs/*.*'.format(SOURCE_CONFIG_FOLDER),
    '{}/jobs/'.format(TARGET_CONFIG_FOLDER)
  )
  print('Copying netrc file...')
  copyFiles(
    '{}/netrc'.format(SOURCE_CONFIG_FOLDER),
    '{}/netrc'.format(TARGET_CONFIG_FOLDER)
  )
  print('Replacing secrets in netrc file...')
  replaceInFiles(
    '{}/netrc'.format(TARGET_CONFIG_FOLDER),
    options.secrets
  )
  print('Updating permissions on netrc file...')
  lockPermissionsOnFiles('{}/netrc'.format(TARGET_CONFIG_FOLDER))
  print('Replacing secrets in configuration...')
  replaceInFiles(
    '{}/jcasc/*.*'.format(TARGET_CONFIG_FOLDER),
    options.secrets
  )
  print('Generating orbit node ssh key pair...')
  private_key, public_key = generate_keys()
  replaceInFiles(
    '{}/jcasc/*.*'.format(TARGET_CONFIG_FOLDER),
    {
      "ORBIT_NODE_SSH_PLACEHOLDER": private_key,
      "ORBIT_NODE_PUBLIC_SSH_PLACEHOLDER": public_key,
    }
  )
