#AWS Configurations

# Amazon Linux AMI ID
ami_id_al="ami-0d1230ece36a5235a"

#Rhel Arm linux AMI ID
ami_id_rhel="ami-01e1d14750fb9f5e3"

#Instance Type
instance_type ="t4g.xlarge"

#SSH Key Name
key_name = "OrbitEc2ProdPEM"

#Subnet ID
subnet_id = "subnet-045ea739e1678c732   "

#Clean Lab Security ID
security_group_ids = ["sg-08edde465409ea280","sg-014cdf8b7e1d94569"]

#Number of RHEL worker node
rhelarm_worker_count = 1
#Number of Amazon Linux worker node
alarm_worker_count = 1
# The name of the virtual machine of al workers #
ec2_name_worker_al = "prod-k8s-worker-al-aws"
# The name of the virtual machine of rhel workers #
ec2_name_worker_rhel = "prod-k8s-worker-rhel-aws"

#The EBS Size in GB
ec2_volume = 50

#===============================================================================
# VMware vSphere configuration
#===============================================================================

# vCenter IP or FQDN #
vsphere_vcenter = "interop-vc01.beaeng.mfeeng.org"

# Skip the verification of the vCenter SSL certificate (true/false) #
vsphere_unverified_ssl = "true"

# vSphere datacenter name where the infrastructure will be deployed #
vsphere_datacenter = "INTEROP"

# vSphere cluster name where the infrastructure of CentOS will be deployed #
vsphere_cluster_centos = "DNV-K8-Cluster-Prod"

# vSphere cluster name where the infrastructure of RedHat will be deployed #
vsphere_cluster_rhel = "DNV-RedHat"

#===============================================================================
# Virtual machine parameters
#===============================================================================

# The name of the virtual machine #
vm_name_master = "prod-k8s-master"

# The name of the virtual machine of centos workers #
vm_name_worker_centos = "prod-k8s-worker-centos"

# The name of the virtual machine of rhel workers #
vm_name_worker_rhel = "prod-k8s-worker-rhel"

# The name of the vm folder #
vm_folder = "Orbit-k8s-clusters/PROD"

# The datastore name used to store the files of the virtual machine #
vm_datastore = "LVSTintri10"

# The vSphere network name used by the virtual machine #
vm_network = "VLAN3700"

# The vSphere template the CentOS virtual machine is based on #
centos7_vm_template = "PDSTemplates/centos/CENTOS-9-1.2.0.19"

# The vSphere template the RedHat virtual machine is based on #
rhel8_vm_template = "PDSTemplates/redhat/REDHAT-RHEL8-1.2.1.34"

# Use linked clone (true/false)
vm_linked_clone = "false"

# The number of vCPU allocated to the virtual machine #
vm_cpu = "12"

# The amount of RAM allocated to the virtual machine #
vm_ram = "32768"

# The hard disk size in GB #
vm_hard_disk_size = "500"

# The amount of centos workers to provision #
centos7_worker_count = 7

# The amount of rhel workers to provision #
rhel8_worker_count = 2

# The environment of the cluster
cluster_env = "prod"
