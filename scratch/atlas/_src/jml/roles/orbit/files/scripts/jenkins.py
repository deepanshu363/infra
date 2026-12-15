from .constants import JENKINS_URL, JENKINS_SYSCONFIG, TARGET_CONFIG_FOLDER
from .payload import options
from .proxies import no_proxy
from .util import copyFiles, replaceInFile, lockPermissionsOnFiles
import subprocess
import requests
import time


def fixJavaOptions():
  """Updates the JAVA_OPTIONS from those required
  for building the machine to those required to run it
  """
  replaceInFile(
    JENKINS_SYSCONFIG,
    {
      '-Dhudson.security.csrf.GlobalCrumbIssuerConfiguration.DISABLE_CSRF_PROTECTION=true': ''
    },
    ''
  )
  replaceInFile(
    JENKINS_SYSCONFIG,
    {
      '-Dhudson.TcpSlaveAgentListener.hostName=.*?\\s': '-Dhudson.TcpSlaveAgentListener.hostName={} '.format(options.ip_address)
    },
    '',
    True
  )
  if options.secrets.JCASC_RELOAD_TOKEN is not None:
    replaceInFile(
      JENKINS_SYSCONFIG,
      {
        '-Dcasc.reload.token=JCASC_RELOAD_TOKEN': '-Dcasc.reload.token={}'.format(options.secrets.JCASC_RELOAD_TOKEN)
      },
      ''
    )


def configureHeapSize():
  """Sets the JVM heap size to half of the VM's memory:
  small = n2-standard-2 (8GB),
  medium = n2-standard-4 (16GB),
  large = n2-standard-8 (32GB)
  """
  HEAP_SIZES = {
    "small": "3g",
    "medium": "8g",
    "large": "16g"
  }
  heap = HEAP_SIZES[options.vm_size]
  print('Setting the JVM heap size to {}...'.format(heap))
  replaceInFile(
    JENKINS_SYSCONFIG,
    {
      '-Xms\\d+g': '-Xms{}'.format(heap),
      '-Xmx\\d+g': '-Xmx{}'.format(heap)
    },
    '',
    True
  )


def restartJenkins():
  """Restarts the Jenkins service and
  waits for the application instance to become ready
  or reloads the JCASC configuration from disk
  without restarting the Jenkins service
  """
  if options.action == 'RECONFIGURE':
    print('Reloading JCASC...')
    url = JENKINS_URL
    if options.product_name != None:
      url += "product/" + options.product_name.replace(' ', '_').lower() +'/'
    url += 'reload-configuration-as-code/?casc-reload-token=' + options.secrets.JCASC_RELOAD_TOKEN
    response = requests.post(url, proxies=no_proxy())
    response.raise_for_status()
    print('JCASC has been reloaded!')
  else:
    print('Reloading services...')
    process = subprocess.run(["systemctl", "daemon-reload"])
    if process.returncode != 0:
      raise RuntimeError(
        'Failed to reload services. ' +
        'Systemctl process exited with code "{}"'.format(
          process.returncode
        )
      )
    print('Restarting Jenkins...')
    process = subprocess.run(["systemctl", "restart", "jenkins"])
    if process.returncode != 0:
      raise RuntimeError(
        'Failed to restart Jenkins. ' +
        'Systemctl process exited with code "{}"'.format(
          process.returncode
        )
      )
    waitForJenkins()


def waitForJenkins():
  """Waits for the Jenkins application instance to become ready
  """
  retries = 30
  print('Waiting for Jenkins to finish initialising...')
  url = JENKINS_URL
  if options.product_name != None:
    url += "product/" + options.product_name.replace(' ', '_').lower() +'/'
  while retries > 0:
    time.sleep(20)
    r = requests.get(url, proxies=no_proxy())
    if r.status_code >= 404:
      print('Jenkins returned status {}'.format(r.status_code))
    elif 'Please wait while Jenkins is getting ready to work' in r.text:
      print('Jenkins is still getting ready to work')
    else:
      print('Jenkins is ready')
      return
    retries -= 1
    print('Jenkins is not ready. {} retries left...'.format(retries))
  raise TimeoutError('Timed out while waiting for Jenkins to start')


def getJenkinsUrl():
  """Returns appropriate Jenkins URL for given environment
  """
  if options.orbit_environment == 'dev':
    return 'https://jenkins-dev.orbit.corp.entsec.com'
  elif options.orbit_environment == 'qa':
    return 'https://jenkins-qa.orbit.corp.entsec.com'
  elif options.orbit_environment == 'prod':
    return 'https://jenkins.orbit.corp.entsec.com'
  else:
    raise ValueError('Invalid Orbit environment ' + options.orbit_environment)


def setJenkinsProductPrefix(suffix):
  """Set Jenkins URL --prefix for a product
  """
  to_replace = "JENKINS_PREFIX=.*?\""
  replacement = "JENKINS_PREFIX={}\"".format(suffix)
  replaceInFile(JENKINS_SYSCONFIG, {to_replace : replacement}, "", True)


def setJenkinsUrl(suffix, fileName):
  """Updates the URL for Jenkins
  """
  url = getJenkinsUrl() + suffix
  replaceInFile(TARGET_CONFIG_FOLDER + "/jcasc/" + fileName, {"JENKINS_URL_PLACEHOLDER" : url})


def configureUrlAndUrlPrefix():
  """Updates the URL for Jenkins and adds the prefix for a product
  """
  suffix = ""
  if options.product_name is not None:
    suffix = "/product/" + options.product_name.replace(' ', '_').lower() + "/"
    setJenkinsProductPrefix(suffix)
  setJenkinsUrl(suffix, "jenkins.yaml")
