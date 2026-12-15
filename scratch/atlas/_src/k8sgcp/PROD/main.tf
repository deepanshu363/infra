#===============================================================================
# vSphere Provider
#===============================================================================
terraform {
required_providers {
    vsphere = {
      source  = "hashicorp/vsphere"
      version = "1.14.0"
    }
  }
}


provider "vsphere" {
  vsphere_server = var.vsphere_vcenter
  user           = var.vsphere_user
  password       = var.vsphere_password

  allow_unverified_ssl = var.vsphere_unverified_ssl
}
provider "aws" {
  region = "us-west-2"
}
#===============================================================================
# vSphere Data
#===============================================================================

data "vsphere_datacenter" "dc" {
  name = var.vsphere_datacenter
}

data "vsphere_compute_cluster" "cluster_centos" {
  name          = var.vsphere_cluster_centos
  datacenter_id = data.vsphere_datacenter.dc.id
}

data "vsphere_compute_cluster" "cluster_rhel" {
  name          = var.vsphere_cluster_rhel
  datacenter_id = data.vsphere_datacenter.dc.id
}

data "vsphere_datastore" "datastore" {
  name          = var.vm_datastore
  datacenter_id = data.vsphere_datacenter.dc.id
}

data "vsphere_network" "network" {
  name          = var.vm_network
  datacenter_id = data.vsphere_datacenter.dc.id
}

data "vsphere_virtual_machine" "template_centos" {
  name          = var.centos7_vm_template
  datacenter_id = data.vsphere_datacenter.dc.id
}

data "vsphere_virtual_machine" "template_rhel" {
  name          = var.rhel8_vm_template
  datacenter_id = data.vsphere_datacenter.dc.id
}

#===============================================================================
# vSphere Resources
#===============================================================================

resource "local_file" "ansible_env_remove" {
  count = var.action == "remove_worker" ? 1 : 0
  content = templatefile( "../templates/pds_ansible_env.tpl", {
    master_ip = vsphere_virtual_machine.master.default_ip_address
  })
  filename ="ansible/cluster/env_variables"

  depends_on=[vsphere_virtual_machine.master]

}

resource "null_resource" "hosts_added_nodes" {
  triggers = {
    always_run = timestamp()
  }
  provisioner "local-exec" {
      command = "rm -rf hosts-nodes-added && echo '[kubernetes_worker_nodes]' >> hosts-nodes-added"
      on_failure = continue
  }

  depends_on=[vsphere_virtual_machine.master]

}
#This file will be having the newly added nodes in AWS.
resource "null_resource" "hosts_added_nodes-aws" {
  triggers = {
    always_run = timestamp()
  }
  provisioner "local-exec" {
      command = "rm -rf hosts-nodes-added-aws && echo '[kubernetes_worker_aws_nodes]' >> hosts-nodes-added-aws"
      on_failure = continue
  }

  depends_on=[vsphere_virtual_machine.master]

}

#########################################################
# Resource Master
##########################################################
resource "vsphere_virtual_machine" "master" {

  firmware = data.vsphere_virtual_machine.template_centos.firmware
  name             = var.vm_name_master
  folder           = var.vm_folder
  resource_pool_id = data.vsphere_compute_cluster.cluster_centos.resource_pool_id
  datastore_id     = data.vsphere_datastore.datastore.id

  sync_time_with_host = true

  num_cpus = var.vm_cpu
  memory   = var.vm_ram
  guest_id = "centos8_64Guest"
  scsi_type = data.vsphere_virtual_machine.template_centos.scsi_type

  network_interface {
    network_id   = data.vsphere_network.network.id
    adapter_type = data.vsphere_virtual_machine.template_centos.network_interface_types[0]
  }

  disk {
    label            = "${var.vm_name_master}.vmdk"
    size             = data.vsphere_virtual_machine.template_centos.disks.0.size
    eagerly_scrub    = data.vsphere_virtual_machine.template_centos.disks.0.eagerly_scrub
    thin_provisioned = data.vsphere_virtual_machine.template_centos.disks.0.thin_provisioned
  }

################################################################
# Initiate the clone
#################################################################
  clone {
    template_uuid = data.vsphere_virtual_machine.template_centos.id
    linked_clone  = var.vm_linked_clone
  }
}

#===============================================================================
# vSphere Resources
#===============================================================================
#########################################################
# Resource Worker CentOS
##########################################################
resource "vsphere_virtual_machine" "worker_centos" {
  count            = var.centos7_worker_count
  firmware = data.vsphere_virtual_machine.template_centos.firmware
  name             = "${var.vm_name_worker_centos}-${count.index}"
  folder           = var.vm_folder
  resource_pool_id = data.vsphere_compute_cluster.cluster_centos.resource_pool_id
  datastore_id     = data.vsphere_datastore.datastore.id

  sync_time_with_host = true

  num_cpus = var.vm_cpu
  memory   = var.vm_ram
  guest_id = "centos8_64Guest"
  scsi_type = data.vsphere_virtual_machine.template_centos.scsi_type

  network_interface {
    network_id   = data.vsphere_network.network.id
    adapter_type = data.vsphere_virtual_machine.template_centos.network_interface_types[0]
  }

  disk {
    label            = "${var.vm_name_worker_centos}.vmdk"
    size             = var.vm_hard_disk_size
    eagerly_scrub    = data.vsphere_virtual_machine.template_centos.disks.0.eagerly_scrub
    thin_provisioned = data.vsphere_virtual_machine.template_centos.disks.0.thin_provisioned
  }


################################################################
# Initiate the clone
#################################################################
  clone {
    template_uuid = data.vsphere_virtual_machine.template_centos.id
    linked_clone  = var.vm_linked_clone
  }
  provisioner "local-exec" {
    when    = destroy
    command = "sed -i.bak 's/remove_nodes:/&\\n- ${self.name}/' ansible/cluster/env_variables"
    on_failure = continue
  }
  provisioner "local-exec" {
    when    = create
    command = "echo '${self.name} ansible_host=${self.default_ip_address}' >> hosts-nodes-added"
    on_failure = continue
  }
  depends_on=[vsphere_virtual_machine.master]
}





#===============================================================================
# vSphere Resources
#===============================================================================
#########################################################
# Resource Worker RedHat
##########################################################
resource "vsphere_virtual_machine" "worker_rhel" {
  count            = var.rhel8_worker_count
  firmware = data.vsphere_virtual_machine.template_rhel.firmware
  name             = "${var.vm_name_worker_rhel}-${count.index}"
  folder           = var.vm_folder
  resource_pool_id = data.vsphere_compute_cluster.cluster_rhel.resource_pool_id
  datastore_id     = data.vsphere_datastore.datastore.id

  sync_time_with_host = true

  num_cpus = var.vm_cpu
  memory   = var.vm_ram
  guest_id = "rhel8_64Guest"
  scsi_type = data.vsphere_virtual_machine.template_rhel.scsi_type

  network_interface {
    network_id   = data.vsphere_network.network.id
    adapter_type = data.vsphere_virtual_machine.template_rhel.network_interface_types[0]
  }

  disk {
    label            = "${var.vm_name_worker_rhel}.vmdk"
    size             = var.vm_hard_disk_size
    eagerly_scrub    = data.vsphere_virtual_machine.template_rhel.disks.0.eagerly_scrub
    thin_provisioned = data.vsphere_virtual_machine.template_rhel.disks.0.thin_provisioned
  }


################################################################
# Initiate the clone
#################################################################
  clone {
    template_uuid = data.vsphere_virtual_machine.template_rhel.id
    linked_clone  = var.vm_linked_clone
  }
  provisioner "local-exec" {
    when    = destroy
    command = "sed -i.bak 's/remove_nodes:/&\\n- ${self.name}/' ansible/cluster/env_variables"
    on_failure = continue
  }
provisioner "local-exec" {
    when    = destroy
    command = "ansible-playbook -i \"${self.default_ip_address},\" -b -u root -e \"ansible_ssh_pass=$ROOT_PASSWORD ansible_become_pass=$ROOT_PASSWORD\" -v ansible/cluster/unsubscribe-rhel.yml"
    on_failure = continue
  }
  provisioner "local-exec" {
    when    = create
    command = "echo '${self.name} ansible_host=${self.default_ip_address}' >> hosts-nodes-added"
    on_failure = continue
  }
  depends_on=[vsphere_virtual_machine.master]
}

#Initate the clone of AWS RHEL ARM instance
resource "aws_instance" "rhel_arm_instance" {
  ami                         = var.ami_id_rhel
  instance_type               = var.instance_type
  key_name                    = var.key_name
  vpc_security_group_ids      = var.security_group_ids
  subnet_id                   = var.subnet_id
  count = var.rhelarm_worker_count
  # EBS Volume
   root_block_device {
    volume_size = var.ec2_volume # <-- Set the desired size (in GB)
    volume_type = "gp3"          
    delete_on_termination = true
  }
  tags = {
    Name = "${var.ec2_name_worker_rhel}-${count.index}"
    PDS_Service = "orbit-k8s"
    PDS_Environment = var.cluster_env
    PDS_ResourcePrefix = "PROD"
    PDS_Name =  "${var.ec2_name_worker_rhel}-${count.index}"
    PDS_User_CostCenter = "53188"
    PDS_User_BusinessGroup = "Enterprise Shared Services"
    PDS_User_BusinessUnit = "Enterprise Products"
    PDS_ProductName = "NoName"
    PDS_User_Email = "NoEmail"
  }
  provisioner "local-exec" {
    when    = destroy
    command = "sed -i.bak 's/remove_nodes:/&\\n- ${self.private_dns}/' ansible/cluster/env_variables"
    on_failure = continue
  }
  provisioner "local-exec" {
    when    = create
    command = "echo '${self.tags["Name"]} ansible_host=${self.private_ip}' >> hosts-nodes-added-aws"
    on_failure = continue
  }
  provisioner "local-exec" { 
    when    = create
    command = "aws ec2 wait instance-status-ok --instance-ids ${self.id}" 
  }
  depends_on=[vsphere_virtual_machine.master]
}

#Initate the clone of AWS Amazon Linux instance
resource "aws_instance" "al_arm_instance" {
  ami                         = var.ami_id_al
  instance_type               = var.instance_type
  key_name                    = var.key_name
  vpc_security_group_ids      = var.security_group_ids
  subnet_id                   = var.subnet_id
  count = var.alarm_worker_count
  # EBS Volume
   root_block_device {
    volume_size = var.ec2_volume # <-- Set the desired size (in GB)
    volume_type = "gp3"          
    delete_on_termination = true
  }

  tags = {
    Name = "${var.ec2_name_worker_al}-${count.index}"
    PDS_Service = "orbit-k8s"
    PDS_Environment = var.cluster_env
    PDS_ResourcePrefix = "PROD"
    PDS_Name =  "${var.ec2_name_worker_al}-${count.index}"
    PDS_User_CostCenter = "53188"
    PDS_User_BusinessGroup = "Enterprise Shared Services"
    PDS_User_BusinessUnit = "Enterprise Products"
    PDS_ProductName = "NoName"
    PDS_User_Email = "NoEmail"

  }
  provisioner "local-exec" {
    when    = destroy
    command = "sed -i.bak 's/remove_nodes:/&\\n- ${self.private_dns}/' ansible/cluster/env_variables"
    on_failure = continue
  }
  provisioner "local-exec" {
    when    = create
    command = "echo '${self.tags["Name"]} ansible_host=${self.private_ip}' >> hosts-nodes-added-aws"
    on_failure = continue
  }
  provisioner "local-exec" { 
    when    = create
    command = "aws ec2 wait instance-status-ok --instance-ids ${self.id}" 
  }
  depends_on=[vsphere_virtual_machine.master]
}

resource "local_file" "ansible_hosts" {
  content = templatefile( "../templates/gen_hosts.tpl", {
    master_ip = vsphere_virtual_machine.master.default_ip_address
    worker_centos_ips = vsphere_virtual_machine.worker_centos.*.default_ip_address
    worker_rhel_ips = vsphere_virtual_machine.worker_rhel.*.default_ip_address
    env = var.cluster_env
  })
  filename = "config/hosts"

  depends_on=[vsphere_virtual_machine.worker_centos, vsphere_virtual_machine.worker_rhel]
}

resource "local_file" "ansible_hosts_aws" {
  content = templatefile( "../templates/gen_hosts_aws.tpl", {
    worker_alarm_ips = aws_instance.al_arm_instance[*].private_ip
    worker_rhelarm_ips = aws_instance.rhel_arm_instance[*].private_ip
    env = var.cluster_env
  })
  filename = "config/hosts_aws"

  depends_on=[aws_instance.al_arm_instance, aws_instance.rhel_arm_instance]
}


resource "local_file" "pds_ansible_env" {
  count = var.action == "remove_worker" ? 0 : 1
  content = templatefile( "../templates/pds_ansible_env.tpl", {
    master_ip = vsphere_virtual_machine.master.default_ip_address
  })
  filename =  "ansible/cluster/env_variables"

  depends_on=[vsphere_virtual_machine.worker_centos, vsphere_virtual_machine.worker_rhel]

}

resource "local_file" "jenkins_ansible_env" {
  count = var.action == "remove_worker" ? 0 : 1
  content = templatefile( "../templates/jenkins_ansible_env.tpl", {
    master_ip = vsphere_virtual_machine.master.default_ip_address,
    centos_nodes = vsphere_virtual_machine.worker_centos.*.name
    rhel_nodes = vsphere_virtual_machine.worker_rhel.*.name
    rhel_arm_nodes = aws_instance.rhel_arm_instance[*].private_dns
    al_arm_nodes = aws_instance.al_arm_instance[*].private_dns
  })
  filename =  "ansible/jenkins/env_variables"

  depends_on=[vsphere_virtual_machine.worker_centos, vsphere_virtual_machine.worker_rhel, aws_instance.al_arm_instance, aws_instance.rhel_arm_instance]

}

output "master_ip" {
  value = vsphere_virtual_machine.master.default_ip_address
}

output "worker_centos_ips" {
  value = vsphere_virtual_machine.worker_centos.*.default_ip_address
}

output "worker_rhel_ips" {
  value = vsphere_virtual_machine.worker_rhel.*.default_ip_address
}

output "worker_rhel_arm_ips" {
  value = aws_instance.rhel_arm_instance[*].private_ip
}

output "worker_al_arm_ips" {
  value = aws_instance.al_arm_instance[*].private_ip
}
