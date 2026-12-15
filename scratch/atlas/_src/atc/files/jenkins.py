from .constants import JENKINS_URL, JENKINS_SYSCONFIG, TARGET_CONFIG_FOLDER
from .util import copyFiles, replaceInFile, lockPermissionsOnFiles
from .secrets import deleteDecryptedSecrets
import subprocess
import requests
import time


def fixJavaOptions(ip_address, jcasc_reload_token, product_name, environment):
  """Updates the JAVA_OPTIONS from those required
  for building the machine to those required to run it
  """
  print('Updating JAVA_OPTIONS...')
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
      '-Dhudson.TcpSlaveAgentListener.hostName=None': '-Dhudson.TcpSlaveAgentListener.hostName={}'.format(ip_address)
    },
    ''
  )
  if jcasc_reload_token is not None:
    replaceInFile(
      JENKINS_SYSCONFIG,
      {
        '-Dcasc.reload.token=JCASC_RELOAD_TOKEN': '-Dcasc.reload.token={}'.format(jcasc_reload_token)
      },
      ''
    )

  if product_name is not None:
    replaceInFile(
      JENKINS_SYSCONFIG,
      {
        '-Dappdynamics.agent.tierName=TIER_NAME': '-Dappdynamics.agent.tierName={}'.format('Jenkins_' + environment + '_server')
      },
      ''
    )
    replaceInFile(
      JENKINS_SYSCONFIG,
      {
        '-Dappdynamics.agent.nodeName=NODE_NAME': '-Dappdynamics.agent.nodeName={}'.format(product_name.replace(' ', '_'))
      },
      ''
    )


def restartJenkins(product_name, reconfigure, jcasc_reload_token):
  """Restarts the Jenkins service and
  waits for the application instance to become ready
  or reloads the JCASC configuration from disk
  without restarting the Jenkins service
  """
  if reconfigure:
    print('Reloading JCASC...')
    url = JENKINS_URL
    if product_name != None:
      url += "product/" + product_name.replace(' ', '_').lower() +'/'
    url += 'reload-configuration-as-code/?casc-reload-token=' + jcasc_reload_token
    response = requests.post(url)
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
    waitForJenkins(product_name)


def waitForJenkins(product_name):
  """Waits for the Jenkins application instance to become ready
  """
  retries = 30
  print('Waiting for Jenkins to finish initialising...')
  url = JENKINS_URL
  if product_name != None:
    url += "product/" + product_name.replace(' ', '_').lower() +'/'
  while retries > 0:
    time.sleep(20)
    r = requests.get(url)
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


def getJenkinsURL(environment):
  """Returns appropriate Jenkins URL for given environment
  """
  if environment == 'dev':
    return 'https://jenkins-dev.orbit.corp.entsec.com'
  elif environment == 'qa':
    return 'https://jenkins-qa.orbit.corp.entsec.com'
  elif environment == 'prod':
    return 'https://jenkins.orbit.corp.entsec.com'
  else:
    raise ValueError('Invalid Orbit environment ' + environment)


def setJenkinsProductPrefix(suffix):
  """Set Jenkins URL --prefix for a product
  """
  to_replace = "JENKINS_PREFIX=.*?\""
  replacement = "JENKINS_PREFIX={}\"".format(suffix)
  replaceInFile(JENKINS_SYSCONFIG, {to_replace : replacement}, "", True)


def setJenkinsUrl(environment, suffix, fileName):
  """Updates the URL for Jenkins
  """
  url = getJenkinsURL(environment) + suffix
  replaceInFile(TARGET_CONFIG_FOLDER + "/jcasc/" + fileName, {"JENKINS_URL_PLACEHOLDER" : url})


def configureUrlAndUrlPrefix(environment, product_name):
  """Updates the URL for Jenkins and adds the prefix for a product
  """
  suffix = ""
  if product_name is not None:
    suffix = "/product/" + product_name.replace(' ', '_').lower() + "/"
    setJenkinsProductPrefix(suffix)
  setJenkinsUrl(environment, suffix, "jenkins.yaml")


def cleanup():
  """Final cleanup. Should be called last during configuration
  """
  lockPermissionsOnFiles(TARGET_CONFIG_FOLDER + '/**/*')
  deleteDecryptedSecrets()
