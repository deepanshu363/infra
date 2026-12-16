#!/usr/bin/env python3

# This script is used during the provisioning of a VM from a template
# to configure the VM for an environment (DEV, QA or PROD) and
# a specific product.

from scripts.auth import configureAuthMatrix, deleteAuthMatrix
from scripts.disk import extendDisk
from scripts.jcasc import configureJenkins
from scripts.jenkins import restartJenkins, fixJavaOptions, configureUrlAndUrlPrefix
from scripts.jobs import configureJobs
from scripts.pypeline import installPypeline
from scripts.secrets import configureSecrets

# Main program logic
extendDisk()
configureSecrets()
fixJavaOptions()
configureAuthMatrix()
configureUrlAndUrlPrefix()
configureJenkins()
restartJenkins()
configureJobs()
installPypeline()
deleteAuthMatrix()
print('Done!')
