variable "template_name" {
  type    = string
  default = "orbit-jenkins"
}

variable "template_version" {
  type    = string
  default = "0.0.0.0"
}

variable "gcp_credentials_json" {
  type      = string
  sensitive = true
  default   = env("GCP_SERVICE_ACCOUNT_JSON")
}

locals {
  template_name = var.template_name
  template_version = replace(var.template_version, ".", "-")
  image_name = "${local.template_name}-${local.template_version}"
  machine_type = "e2-medium"
  region = "us-central1"
  zone = "us-central1-a"
  network = "svc-orbit-dev-11-purple-localvpc1"
  subnetwork = "svc-orbit-dev-11-subnet-provision-us-central1-01"
  tag_key = "tagKeys/281484344845531"
  tag_value = "tagValues/281480726804098"
}

packer {
  required_plugins {
    googlecompute = {
      version = "= 1.2.6"
      source  = "github.com/hashicorp/googlecompute"
    }
    ansible = {
      version = "= 1.1.6"
      source = "github.com/hashicorp/ansible"
    }
  }
}

source "googlecompute" "orbit-jenkins" {
  project_id = "svc-orbit-dev-11"
  credentials_json = var.gcp_credentials_json
  zone = "${local.zone}"

  source_image_family = "rocky-linux-9"
  source_image_project_id = ["rocky-linux-cloud"]

  ssh_username = "rocky"
  machine_type = "${local.machine_type}"
  disk_size = 40
  disk_type = "pd-balanced"

  network = "${local.network}"
  subnetwork = "${local.subnetwork}"
  use_iap = true
  use_internal_ip = true
  omit_external_ip = true

  image_name        = "${local.image_name}"
  image_description = "Orbit Jenkins Server"
  image_family      = "orbit-jenkins-server"
  image_labels = {
    released = "false"
  }

  metadata = {
    enable-oslogin = "false"
  }

  resource_manager_tags = {
    "${local.tag_key}" = "${local.tag_value}"
  }
}

build {
  sources = ["source.googlecompute.orbit-jenkins"]
  provisioner "ansible" {
    playbook_file = "./playbook.yml"
    user = "rocky"
    use_proxy = true
    ansible_env_vars = [
      "ANSIBLE_HOST_KEY_CHECKING=False",
      "ANSIBLE_SSH_TRANSFER_METHOD=scp",
      "ANSIBLE_SCP_EXTRA_ARGS=-O",
      "ANSIBLE_TIMEOUT=60",
      "ANSIBLE_BECOME_TIMEOUT=60",
      "ANSIBLE_PIPELINING=True",
      "ANSIBLE_SSH_RETRIES=3"
    ]
  }
  post-processor "shell-local" {
    inline = [
      "gcloud compute instance-templates create ${local.image_name} \\",
        "--image=${local.image_name} \\",
        "--machine-type=${local.machine_type} \\",
        "--region=${local.region} \\",
        "--instance-template-region=${local.region} \\",
        "--network=${local.network} \\",
        "--subnet=${local.subnetwork} \\",
        "--resource-manager-tags=${local.tag_key}=${local.tag_value} \\",
        "--labels=name=${local.template_name},version=${local.template_version}"
    ]
  }
}
