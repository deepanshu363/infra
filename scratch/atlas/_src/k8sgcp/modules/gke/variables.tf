variable "project_id" {
  description = "GCP project ID where the cluster lives."
  type        = string
}

variable "region" {
  description = "GCP region for the cluster (regional control plane)."
  type        = string
}

variable "cluster_name" {
  description = "Name of the GKE cluster."
  type        = string
}

variable "network" {
  description = "VPC network name the cluster attaches to."
  type        = string
}

variable "subnetwork" {
  description = "Subnetwork name for nodes."
  type        = string
}

variable "service_account_email" {
  description = "Account ID (left of @) of a pre-existing GCP service account used by node VMs. The module looks it up via data.google_service_account."
  type        = string
}

variable "node_labels" {
  description = "Kubernetes node labels applied to every node in the pool. Replaces the old ansible/jenkins/label-nodes.yml."
  type        = map(string)
  default     = {}
}

variable "node_machine_type" {
  description = "GCE machine type for worker nodes."
  type        = string
  default     = "e2-standard-2"
}

variable "min_nodes" {
  description = "Minimum nodes in the autoscaled pool."
  type        = number
  default     = 1
}

variable "max_nodes" {
  description = "Maximum nodes in the autoscaled pool."
  type        = number
  default     = 3
}

variable "release_channel" {
  description = "GKE release channel: RAPID, REGULAR, STABLE, or UNSPECIFIED."
  type        = string
  default     = "REGULAR"
}
