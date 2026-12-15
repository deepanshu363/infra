from .constants import OPS_AGENT_CONFIG
from .payload import options
from .util import replaceInFile
import subprocess


def configureOpsAgentMetricsPath():
  """Updates the Ops Agent's Prometheus scrape path for a product.
  Jenkins' own URL prefix moves /prometheus under /product/<name>/
  once JENKINS_PREFIX is set, so the agent's static scrape target
  has to move with it or it scrapes a 404 and silently collects nothing.
  """
  if options.product_name is None:
    print('No product to configure Ops Agent metrics path...')
    return
  print('Updating Ops Agent metrics path...')
  suffix = "/product/" + options.product_name.replace(' ', '_').lower() + "/"
  replaceInFile(
    OPS_AGENT_CONFIG,
    {'metrics_path: /prometheus': 'metrics_path: {}prometheus/'.format(suffix)},
    ''
  )
  restartOpsAgent()


def restartOpsAgent():
  """Restarts the Google Cloud Ops Agent service
  """
  print('Restarting Ops Agent...')
  process = subprocess.run(["systemctl", "restart", "google-cloud-ops-agent"])
  if process.returncode != 0:
    raise RuntimeError(
      'Failed to restart Ops Agent. ' +
      'Systemctl process exited with code "{}"'.format(
        process.returncode
      )
    )
