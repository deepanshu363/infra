variable "region" {
  description = "AWS region for the cluster."
  type        = string
}

variable "cluster_name" {
  description = "Name of the EKS cluster."
  type        = string
}

variable "vpc_id" {
  description = "ID of the VPC the cluster lives in."
  type        = string
}

variable "subnet_ids" {
  description = "Subnet IDs for both the control plane and the node group."
  type        = list(string)
}

variable "kubernetes_version" {
  description = "EKS Kubernetes minor version (e.g. \"1.32\"). Must be a version currently supported by EKS."
  type        = string
}

variable "node_instance_type" {
  description = "EC2 instance type for worker nodes."
  type        = string
  default     = "t4g.medium"
}

variable "node_desired_capacity" {
  description = "Desired number of worker nodes."
  type        = number
  default     = 3
}

variable "node_min_size" {
  description = "Minimum number of worker nodes."
  type        = number
  default     = 1
}

variable "node_max_size" {
  description = "Maximum number of worker nodes."
  type        = number
  default     = 4
}

variable "node_volume_size" {
  description = "Root EBS volume size for worker nodes (GiB)."
  type        = number
  default     = 100
}

variable "ami_type" {
  description = "EKS-managed AMI type. Match this to var.node_instance_type architecture."
  type        = string
  default     = "AL2023_ARM_64_STANDARD"
}

variable "node_labels" {
  description = "Kubernetes labels applied to every node in the group. Replaces the old ansible/jenkins/label-nodes.yml."
  type        = map(string)
  default     = {}
}
