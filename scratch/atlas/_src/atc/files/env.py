import os
from types import SimpleNamespace

def parseEnv():
  args = {}

  # Type of operation to perform
  if 'RECONFIGURE' not in os.environ:
    args['reconfigure'] = False
  else:
    args['reconfigure'] = os.environ['RECONFIGURE'].lower()
    if args['reconfigure'] not in ['true', 'false']:
      raise ValueError(
        'RECONFIGURE must be one of "true" or "false"!'
      )
    elif args['reconfigure'] == 'true':
      args['reconfigure'] = True
    else:
      args['reconfigure'] = False

  # Reload token for jenkins-configuration-as-code
  if 'JCASC_RELOAD_TOKEN' not in os.environ:
    args['jcasc_reload_token'] = None
  else:
    args['jcasc_reload_token'] = os.environ['JCASC_RELOAD_TOKEN']

  # Orbit environment
  if 'ORBIT_ENVIRONMENT' not in os.environ:
    args['orbit_environment'] = 'dev'
  else:
    args['orbit_environment'] = os.environ['ORBIT_ENVIRONMENT'].lower()
    if args['orbit_environment'] not in ['dev', 'qa', 'prod']:
      raise ValueError(
        'ORBIT_ENVIRONMENT must be one of "dev", "qa" or "prod"!'
      )

  # Virtual machine sizing
  if 'VM_SIZE' not in os.environ:
    args['vm_size'] = 'small'
  else:
    args['vm_size'] = os.environ['VM_SIZE'].lower()
    if args['vm_size'] not in ['small', 'medium', 'large']:
      raise ValueError(
        'VM_SIZE must be one of "small", "medium" or "large"!'
      )

  # Orbit product
  if 'PRODUCT_NAME' not in os.environ:
    args['product_name'] = None
  else:
    args['product_name'] = os.environ['PRODUCT_NAME']

  # Virtual Machine IP Address
  if 'IP_ADDRESS' not in os.environ:
    args['ip_address'] = None
  else:
    args['ip_address'] = os.environ['IP_ADDRESS']

  # Whether to create jobs
  args['skip_jobs'] = 'SKIP_JOBS' in os.environ

  # Whether to expand disk
  args['extend_disk'] = 'EXTEND_DISK' in os.environ

  # Decryption password
  if 'ADMIN_PASS' not in os.environ:
    raise ValueError(
      'Failed to read environment variable ADMIN_PASS'
    )
  else:
    args['admin_pass'] = os.environ['ADMIN_PASS']

  # Radar authentication token
  if 'RADAR_TOKEN' not in os.environ:
    raise ValueError(
      'Failed to read environment variable RADAR_TOKEN'
    )
  else:
    args['radar_token'] = os.environ['RADAR_TOKEN']

  # Back as an object
  return SimpleNamespace(**args)
