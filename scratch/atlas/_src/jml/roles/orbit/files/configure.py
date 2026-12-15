#!/usr/bin/env python3

# This script is used during the provisioning of a VM from a template
# to configure the VM for an environment (DEV, QA or PROD) and
# a specific product.

from scripts.auth import configureAuthMatrix, deleteAuthMatrix
from scripts.jcasc import configureJenkins
from scripts.jenkins import restartJenkins, fixJavaOptions, configureHeapSize, configureUrlAndUrlPrefix
from scripts.jobs import configureJobs
from scripts.ops_agent import configureOpsAgentMetricsPath
from scripts.pypeline import installPypeline
from scripts.secrets import configureSecrets

# Main program logic
configureSecrets()
fixJavaOptions()
configureHeapSize()
configureAuthMatrix()
configureUrlAndUrlPrefix()
configureOpsAgentMetricsPath()
configureJenkins()
restartJenkins()
configureJobs()
installPypeline()
deleteAuthMatrix()
print('Done!')
