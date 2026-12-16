from lib.cda.portal.config import staging_url
fetch_guids = True
free_lease = True
sleep_time = 3
mock_free_lease = False

# Stress Test Trigger Type (only one needs to be set to True)
all_mixed = False
only_osx = False
only_linux = False
only_win = True

# Leases max limit for VM Type
osx_lease_max_limit = 50
linux_lease_max_limit = 30
# Vars for lease details comparison
windows_config_id = 28934
linux_config_id = 35239
osx_config_id = 35238
config_name = ["Orbit Base Config", "Orbit Base Config - Linux", "Orbit Base Config - OSX"]

# vars for stress test script creation
jenkins_urls = ['https://jenkins-qa.orbit.corp.mcafee.com/product/muni-test1',
                'https://jenkins-qa.orbit.corp.mcafee.com/product/test-mayank']
windows_machine_labels = ['w2k8-latest-orbit', 'w10-echelon-orbit', 'w10-latest-orbit', 'w10-orbit',
                          'w2k12-latest-orbit', 'w2k16-orbit', 'w2k8-orbit', 'w2k16-bfa-orbit', 'w2k16-latest-orbit',
                          'w2k8-gs-orbit', 'w2k8-mar-orbit', 'w2k8-movemp-orbit']
linux_machine_labels = ['linux-centos6x64-orbit-cm', 'linux-centos7x64-orbit-image-builder']
osx_machine_labels = ['osx10p11-mar-orbit', 'osx10p13-x10-orbit', 'osx10p14-x10-infra-orbit', 'osx10p14-x10-orbit',
                      'osx10p9-ma-orbit', 'osx10p14-x10-ens-orbit', 'osx10p145-ma-orbit', 'osx10p15-x10-orbit']
node_count = 1

# Use this for auto trigger script to trigger multiple stress tests in a loop
nodes_count_list = [1, 2, 3, 4, 5]

# CDA Environment URL to be used for creating leases
cda_environment = "staging"
cda_environment_url = staging_url
