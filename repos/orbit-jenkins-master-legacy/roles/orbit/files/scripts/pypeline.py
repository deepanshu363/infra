import subprocess
import os
import shutil
from .radar import getConfigurationValue

def installPypeline():
    version = getConfigurationValue("ORBIT_PYPELINE_VERSION")
    print("Installing orbit pypeline version " + version)
    os.environ["ORBIT_PYPELINE_VERSION"] = version
    os.environ["NETRC"] = '/var/jenkins_config/netrc'
    process = subprocess.run(['/usr/local/orbit/pypeline/orbit', 'version'])
    if process.returncode != 0:
        raise RuntimeError(
            'Installing orbit pypeline failed. ' +
            'Process exited with code "{}"'.format(
                process.returncode
            )
        )
    #Clean up
    shutil.rmtree('/tmp/.orbit')
