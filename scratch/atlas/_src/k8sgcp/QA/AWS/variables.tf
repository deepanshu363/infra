variable "aws_region" {
  description = "Target AWS region for the EKS deployment."
  type        = string
}

variable "aws_cluster_name" {
  description = "Name of the EKS cluster."
  type        = string
}

variable "aws_vpc_id" {
  description = "ID of the VPC where the EKS cluster is associated."
  type        = string
}

variable "kubernetes_version" {
  description = "EKS Kubernetes minor version (e.g. \"1.32\"). Must currently be supported by EKS."
  type        = string
}

variable "aws_subnet_ids" {
  description = "Explicit subnet IDs for the control plane and node group."
  type        = list(string)
}

variable "aws_node_instance_type" {
  description = "EC2 instance type for the node group."
  type        = string
}

variable "aws_node_desired_capacity" {
  description = "Desired number of worker nodes."
  type        = number
}

variable "aws_node_min_size" {
  description = "Minimum number of worker nodes."
  type        = number
}

variable "aws_node_max_size" {
  description = "Maximum number of worker nodes."
  type        = number
}

variable "aws_node_volume_size" {
  description = "Root EBS volume size for worker nodes (GiB)."
  type        = number
}
