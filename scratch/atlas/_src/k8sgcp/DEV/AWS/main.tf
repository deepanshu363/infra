terraform {
  required_version = ">= 1.5.0"
  required_providers {
    aws = {
      source  = "hashicorp/aws"
      version = "~> 5.0"
    }
    tls = {
      source  = "hashicorp/tls"
      version = "~> 4.0"
    }
  }
}

provider "aws" {
  region = var.aws_region
  # Credentials are read from $AWS_ACCESS_KEY_ID / $AWS_SECRET_ACCESS_KEY / $AWS_SESSION_TOKEN.
}

module "eks" {
  source                = "../../modules/eks"
  region                = var.aws_region
  cluster_name          = var.aws_cluster_name
  vpc_id                = var.aws_vpc_id
  subnet_ids            = var.aws_subnet_ids
  kubernetes_version    = var.kubernetes_version
  node_instance_type    = var.aws_node_instance_type
  node_desired_capacity = var.aws_node_desired_capacity
  node_min_size         = var.aws_node_min_size
  node_max_size         = var.aws_node_max_size
  node_volume_size      = var.aws_node_volume_size
  node_labels = {
    nodeType = "linux-arm64"
    env      = "dev"
  }
}

output "kubeconfig_command" {
  value = module.eks.kubeconfig_command
}

output "oidc_provider_arn" {
  value = module.eks.oidc_provider_arn
}
