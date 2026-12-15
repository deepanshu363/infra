terraform {
  required_version = ">= 1.5.0"
  required_providers {
    google = {
      source  = "hashicorp/google"
      version = "~> 6.0"
    }
  }
}

provider "google" {
  project = var.gcp_project_id
  region  = var.gcp_region
  # Credentials are read from $GOOGLE_APPLICATION_CREDENTIALS.
}

module "gke" {
  source                = "../../modules/gke"
  project_id            = var.gcp_project_id
  region                = var.gcp_region
  cluster_name          = var.gcp_cluster_name
  network               = var.gcp_vpc_network_name
  subnetwork            = var.gcp_subnet_name
  service_account_email = var.gcp_service_account
  node_labels = {
    nodeType = "linux-amd64"
    env      = "dev"
  }
}

output "kubeconfig_command" {
  value = module.gke.kubeconfig_command
}
