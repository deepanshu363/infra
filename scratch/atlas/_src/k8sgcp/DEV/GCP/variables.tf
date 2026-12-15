variable "gcp_project_id" {
  description = "The GCP project ID where the cluster will be created."
  type        = string
}

variable "gcp_region" {
  description = "The GCP region for the GKE cluster (regional control plane)."
  type        = string
}

variable "gcp_cluster_name" {
  description = "The name of the GKE cluster."
  type        = string
}

variable "gcp_service_account" {
  description = "Account ID (left of @) of the pre-existing GCP service account used by node VMs."
  type        = string
}

variable "gcp_vpc_network_name" {
  description = "VPC network name the cluster attaches to."
  type        = string
}

variable "gcp_subnet_name" {
  description = "Subnetwork name for cluster nodes."
  type        = string
}
