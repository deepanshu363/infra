from .constants import TARGET_CONFIG_FOLDER, JENKINS_SYSCONFIG
from .util import replaceInFiles, copyFiles


def configureLimits(vm_size):
  """Configures JCASC and JVM limits
  for the system based on the size of it's VM

  Parameters:
  vm_size (str): "small", "medium" or "large"
  """
  JCASC_LIMIT_TOKENS = {
    "small": {
      "DOCKER_SYSTEM_CAPACITY": "20",
      "DOCKER_CONTAINER_CAPACITY": "20"
    },
    "medium": {
      "DOCKER_SYSTEM_CAPACITY": "40",
      "DOCKER_CONTAINER_CAPACITY": "40"
    },
    "large": {
      "DOCKER_SYSTEM_CAPACITY": "60",
      "DOCKER_CONTAINER_CAPACITY": "60"
    }
  }
  print('Replacing tokens in JCASC configuration...')
  replaceInFiles(
    '{}/jcasc/*.yaml'.format(TARGET_CONFIG_FOLDER),
    JCASC_LIMIT_TOKENS[vm_size]
  )
  JVM_LIMIT_TOKENS = {
    "small": {
      "-Xms\\d+g": "-Xms2g",
      "-Xmx\\d+g": "-Xmx2g"
    },
    "medium": {
      "-Xms\\d+g": "-Xms3g",
      "-Xmx\\d+g": "-Xmx3g"
    },
    "large": {
      "-Xms\\d+g": "-Xms6g",
      "-Xmx\\d+g": "-Xmx6g"
    }
  }
  print('Replacing tokens in JVM configuration...')
  replaceInFiles(
    JENKINS_SYSCONFIG,
    JVM_LIMIT_TOKENS[vm_size],
    '',
    True
  )
