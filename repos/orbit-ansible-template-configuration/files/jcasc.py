from .radar import getJenkinsConfiguration, getDockerImages, getArtifactoryInstance
from .util import replaceInFiles
from .constants import TARGET_CONFIG_FOLDER
from .jenkins import setJenkinsUrl
import os
import glob
from jinja2 import Environment, FileSystemLoader


def map_image(image):
  """Maps the docker image from the format returned by Radar
  to what is required to compile the Jinja template

  Parameters:
  image (dict): A single image object to map
  """
  return {
    "image": image['Image'],
    "label": image['Labels'],
    "node": image['NodeKey'],
    "bits": '64' if image['Is64Bit'] else '32'
  }


def compileDockerConfiguration(environment, product_name):
  """Compiles the docker configuration templates

  Parameters:
  environment (str): The orbit environment
  product_name (str): The orbit product name
  """
  file_loader = FileSystemLoader(f'{TARGET_CONFIG_FOLDER}/jcasc')
  env = Environment(loader=file_loader, trim_blocks=True, lstrip_blocks=True)
  images = getDockerImages(environment, product_name)
  images = map(map_image, images)
  template = env.get_template('kubernetes.j2')
  output = template.render(templates=images)
  with open(f"{TARGET_CONFIG_FOLDER}/jcasc/kubernetes.yaml", "w") as f:
    f.write(output)


def configureJenkins(environment, product_name):
  """Configures Jenkins instance

  Parameters:
  environment (str): The orbit environment
  product_name (str): The orbit product name
  """
  print('Retrieving jcasc values from Radar...')
  jcasc_tokens = getJenkinsConfiguration(environment)
  print('Retrieved: ' + str(jcasc_tokens))
  print('Configuring the docker environment')
  compileDockerConfiguration(environment, product_name)
  if product_name is not None:
    setJenkinsUrl(
      environment,
      "/product/" + product_name.replace(' ', '_').lower() + "/",
      "kubernetes.yaml"
    )
  print('Configuring Artifactory instances...')
  compileArtifactoryConfiguration(environment)
  print('Replacing jcasc values...')
  replaceInFiles(
    '{}/jcasc/*.yaml'.format(TARGET_CONFIG_FOLDER),
    jcasc_tokens
  )
  print('Deleting jinja templates...')
  for filename in glob.glob(TARGET_CONFIG_FOLDER + '/jcasc/*.j2'):
    os.remove(filename)


def compileArtifactoryConfiguration(environment):
  """Compiles the docker configuration templates

  Parameters:
  environment (str): The orbit environment
  """
  file_loader = FileSystemLoader(f'{TARGET_CONFIG_FOLDER}/jcasc')
  env = Environment(loader=file_loader, trim_blocks=True, lstrip_blocks=True)
  instances = getArtifactoryInstance(environment)
  template = env.get_template(f'artifactory.j2')
  output = template.render(instances=instances)
  with open(f'{TARGET_CONFIG_FOLDER}/jcasc/artifactory.yaml', 'w') as f:
    f.write(output)
