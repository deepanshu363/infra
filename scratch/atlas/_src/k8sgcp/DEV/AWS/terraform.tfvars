#AWS Configurations

# Kubernetes version
kubernetes_version = "1.36"

# Region
aws_region = "us-west-2"

# Cluster name
aws_cluster_name = "orbit-dev-cluster-aws"

# VPC Id
aws_vpc_id = "vpc-0c51329b7f579ce24"

# Subnet Ids
aws_subnet_ids = [
  "subnet-05aca50857b945649",
  "subnet-08eb8cdaeff96958b"
]

# Instance type
aws_node_instance_type = "t4g.medium"

# Desired Capacity
aws_node_desired_capacity = 3

# Minimum node size
aws_node_min_size = 1

# Maximum node size
aws_node_max_size = 4

# Node Disk size
aws_node_volume_size = 100
