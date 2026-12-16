import os
import json
from types import SimpleNamespace

def parse():
  with open('payload.json', 'r') as f:
    args = json.load(f)

  # Orbit environment
  if args['orbit_environment'] not in ['dev', 'qa', 'prod']:
    raise ValueError(
      'ORBIT_ENVIRONMENT must be one of "dev", "qa" or "prod"!'
    )

  # Virtual machine sizing
  if args['vm_size'] not in ['small', 'medium', 'large']:
    raise ValueError(
      'VM_SIZE must be one of "small", "medium" or "large"!'
    )

  # Whether to create jobs
  args['skip_jobs'] = args['action'] in ['RENAME', 'RECONFIGURE']

  # Whether to expand disk
  args['extend_disk'] = args['action'] in ['PROVISION']

  # Back as an object
  return SimpleNamespace(**args)

options = parse()
options.secrets = SimpleNamespace(**options.secrets)
