#AWS Variables

variable "ami_id_rhel" {
  description = "The AMI ID for RHEL Instance"
}
variable "ami_id_al" {
  description = "The AMI ID for the Amazon Linux Instance"
}

variable "instance_type" {
  description = "EC2 Instance type"
}

variable "key_name" {
  description = "The name of the key pair to use"
}

variable "security_group_ids" {
  description = "Security group IDs for the instance"
}

variable "subnet_id" {
  description = "Subnet ID where instances will be launched"
}

variable "rhelarm_worker_count" {
  description = "Number of RHEL EC2 instance worker node"
}

variable "alarm_worker_count" {
  description = "Number of Amazon Linux EC2 instance worker node"
}

variable "ec2_name_worker_al" {
  description = "Amazon Linux EC2 name"
}

variable "ec2_name_worker_rhel" {
  description = "Rhel Linux EC2 name"
}

variable "ec2_volume" {
  description = "EC2 Volume"
}

#====================#
# vCenter connection #
#====================#

variable "vsphere_user" {
  description = "vSphere user name"
}

variable "vsphere_password" {
  description = "vSphere password"
}

variable "vsphere_vcenter" {
  description = "vCenter server FQDN or IP"
}

variable "vm_user" {
  description = "VM user name"
}

variable "vm_password" {
  description = "VM password"
}

variable "vsphere_unverified_ssl" {
  description = "Is the vCenter using a self signed certificate (true/false)"
}

variable "vsphere_datacenter" {
  description = "vSphere datacenter"
}

variable "vsphere_cluster_centos" {
  description = "vSphere cluster for CentOS"
  default     = ""
}

variable "vsphere_cluster_rhel" {
  description = "vSphere cluster for RedHat"
  default     = ""
}

#=========================#
# vSphere virtual machine #
#=========================#

variable "vm_datastore" {
  description = "Datastore used for the vSphere virtual machines"
}

variable "vm_network" {
  description = "Network used for the vSphere virtual machines"
}

variable "centos7_vm_template" {
  description = "Centos7 Template used to create the vSphere virtual machines"
}

variable "rhel8_vm_template" {
  description = "RedHat8 Template used to create the vSphere virtual machines"
}

variable "vm_linked_clone" {
  description = "Use linked clone to create the vSphere virtual machine from the template (true/false). If you would like to use the linked clone feature, your template need to have one and only one snapshot"
  default = "false"
}

variable "vm_cpu" {
  description = "Number of vCPU for the vSphere virtual machines"
}

variable "vm_ram" {
  description = "Amount of RAM for the vSphere virtual machines (example: 2048)"
}


variable "vm_hard_disk_size" {
  description = "AThe hard disk size in GB (example: 500)"
}

variable "vm_name_master" {
  description = "The name of the master vSphere virtual machines and the hostname of the machine"
}

variable "vm_name_worker_centos" {
  description = "The name of the CentOS worker vSphere virtual machines and the hostname of the machine"
}

variable "vm_name_worker_rhel" {
  description = "The name of the RedHat worker vSphere virtual machines and the hostname of the machine"
}

variable "vm_folder" {
  description = "The name of the vSphere virtual machine folder"
}

variable "centos7_worker_count" {
  description = "How many centos7 workers to provision"
}

variable "rhel8_worker_count" {
  description = "How many rhel8 workers to provision"
}

variable "action" {
  description = "Which action have to be done on the cluster (create, add_worker or remove_worker)"
  default     = "create"
}

variable "cluster_env" {
  description = "The environment of the cluster"
}
