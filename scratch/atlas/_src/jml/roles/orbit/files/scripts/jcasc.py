from .constants import TARGET_CONFIG_FOLDER
from .jenkins import setJenkinsUrl
from .radar import getConfigurationValue, getJenkinsConfiguration, getDockerImages, getArtifactoryInstance
from .payload import options
from .util import replaceInFiles
from jinja2 import Environment, FileSystemLoader
import glob
import os


EKS_NODE_KEYS = {"arm-rh", "arm-al", "linux-arm64"}
GKE_NODE_KEYS = {"centos", "rhel", "linux-amd64"}


def _classify(nodekey):
  """Decide which managed cluster a DockerImage row targets, based on its
  NodeKey. Returns (cluster_name, k8s_node_selector_value).

  Unknown NodeKey values fall through to GKE (amd64) with a warning — that's
  the safer default since GKE is the larger, always-on cluster and most
  legacy NodeKey values map to amd64 OS variants.
  """
  if nodekey in EKS_NODE_KEYS:
    return "eks", "linux-arm64"
  if nodekey in GKE_NODE_KEYS:
    return "gke", "linux-amd64"
  print(f"WARN: unknown NodeKey {nodekey!r} — routing to GKE (amd64) by default.")
  return "gke", "linux-amd64"


def map_image(image):
  """Maps the docker image from the format returned by Radar
  to what is required to compile the Jinja template

  Parameters:
  image (dict): A single image object to map
  """
  if image["Image"] == 'orbit-slave/pypeline:latest':
    version = getConfigurationValue("ORBIT_PYPELINE_VERSION")
    print(f'Overriding the pypeline docker image to tag {version}')
    image["Image"] = f'orbit-slave/pypeline:{version}'
  cluster, selector = _classify(image['NodeKey'])
  return {
    "image": image['Image'],
    "label": image['Labels'],
    # GKE / EKS node pools in orbit-terraform/k8s-clusters.
    "node": selector,
    # 'cluster' is the new field that kubernetes.j2 partitions on
    "cluster": cluster,
  }


def compileDockerConfiguration():
  """Compiles the docker configuration templates
  """
  file_loader = FileSystemLoader(f'{TARGET_CONFIG_FOLDER}/jcasc')
  env = Environment(loader=file_loader, trim_blocks=True, lstrip_blocks=True)
  images = getDockerImages()
  images = list(map(lambda i: map_image(i), images))
  template = env.get_template('kubernetes.j2')
  output = template.render(templates=images)
  with open(f"{TARGET_CONFIG_FOLDER}/jcasc/kubernetes.yaml", "w") as f:
    f.write(output)


def configureJenkins():
  """Configures Jenkins instance
  """
  print('Retrieving jcasc values from Radar...')
  jcasc_tokens = getJenkinsConfiguration()
  print('Retrieved: ' + str(jcasc_tokens))
  print('Configuring the docker environment...')
  compileDockerConfiguration()
  print('Configuring zuul...')
  size = options.vm_size.upper()
  replaceInFiles(
    '{}/jcasc/zuul.yaml'.format(TARGET_CONFIG_FOLDER),
    {
      "CONCURRENCY": jcasc_tokens.get(f'ZUUL_CONCURRENCY_{size}', "0"),
      "RATE": jcasc_tokens.get(f'ZUUL_RATE_{size}', "0"),
      "LOAD": jcasc_tokens.get(f'ZUUL_LOAD_{size}', "0"),
      "BURST": jcasc_tokens.get(f'ZUUL_BURST_{size}', "0"),
      "MEMORY": jcasc_tokens.get(f'ZUUL_MEMORY_{size}', "0"),
      "LOG": jcasc_tokens.get('ZUUL_LOG', "false"),
    }
  )
  if options.product_name is not None:
    setJenkinsUrl(
      "/product/" + options.product_name.replace(' ', '_').lower() + "/",
      "kubernetes.yaml"
    )
    print('Configuring AWS Secrets...')
    replaceInFiles(
      '{}/jcasc/aws-secrets.yaml'.format(TARGET_CONFIG_FOLDER),
      {"PRODUCT_ID": str(options.product_id), "ENVIRONMENT": options.orbit_environment}
    )
  print('Configuring Artifactory instances...')
  compileArtifactoryConfiguration()
  print('Replacing jcasc values...')
  replaceInFiles(
    '{}/jcasc/*.yaml'.format(TARGET_CONFIG_FOLDER),
    jcasc_tokens
  )
  print('Deleting jinja templates...')
  for filename in glob.glob(TARGET_CONFIG_FOLDER + '/jcasc/*.j2'):
    os.remove(filename)


def compileArtifactoryConfiguration():
  """Compiles the docker configuration templates
  """
  file_loader = FileSystemLoader(f'{TARGET_CONFIG_FOLDER}/jcasc')
  env = Environment(loader=file_loader, trim_blocks=True, lstrip_blocks=True)
  instances = getArtifactoryInstance()
  template = env.get_template(f'artifactory.j2')
  output = template.render(instances=instances)
  with open(f'{TARGET_CONFIG_FOLDER}/jcasc/artifactory.yaml', 'w') as f:
    f.write(output)
