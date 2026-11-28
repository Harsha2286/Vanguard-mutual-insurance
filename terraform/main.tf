terraform {
  required_version = ">= 1.3.0"
  required_providers {
    aws = {
      source  = "hashicorp/aws"
      version = "~> 5.0"
    }
  }
}

provider "aws" {
  region = var.aws_region
}

# 1. Lookup Latest Ubuntu 24.04 LTS AMI (Free Tier Eligible)
data "aws_ami" "ubuntu" {
  most_recent = true
  owners      = ["099720109477"] # Canonical Official AWS Account ID

  filter {
    name   = "name"
    values = ["ubuntu/images/hvm-ssd-gp3/ubuntu-noble-24.04-amd64-server-*"]
  }

  filter {
    name   = "virtualization-type"
    values = ["hvm"]
  }
}

# 2. Lookup Default VPC & Subnets
data "aws_vpc" "default" {
  default = true
}

# 3. Security Group with Microservice & Gateway Ports
resource "aws_security_group" "vanguard_sg" {
  name        = "${var.project_name}-security-group"
  description = "Security group for Vanguard Mutual Insurance Cloud Deployment"
  vpc_id      = data.aws_vpc.default.id

  # SSH Management
  ingress {
    description = "SSH Access"
    from_port   = 22
    to_port     = 22
    protocol    = "tcp"
    cidr_blocks = var.allowed_cidr_blocks
  }

  # Standard HTTP
  ingress {
    description = "HTTP Public Access"
    from_port   = 80
    to_port     = 80
    protocol    = "tcp"
    cidr_blocks = var.allowed_cidr_blocks
  }

  # API Gateway (Main Application URL)
  ingress {
    description = "Vanguard API Gateway Routing"
    from_port   = 8080
    to_port     = 8080
    protocol    = "tcp"
    cidr_blocks = var.allowed_cidr_blocks
  }

  # Eureka Server (Service Discovery Dashboard)
  ingress {
    description = "Netflix Eureka Service Registry Dashboard"
    from_port   = 9000
    to_port     = 9000
    protocol    = "tcp"
    cidr_blocks = var.allowed_cidr_blocks
  }

  # Outbound Internet Access (Docker pulls, OS updates)
  egress {
    description = "Allow all outbound traffic"
    from_port   = 0
    to_port     = 0
    protocol    = "-1"
    cidr_blocks = ["0.0.0.0/0"]
  }

  tags = {
    Name        = "${var.project_name}-sg"
    Environment = "production"
    ManagedBy   = "terraform"
  }
}

# 4. AWS Free Tier EC2 Instance
resource "aws_instance" "vanguard_ec2" {
  ami                         = data.aws_ami.ubuntu.id
  instance_type               = var.instance_type
  key_name                    = var.key_name != "" ? var.key_name : null
  vpc_security_group_ids      = [aws_security_group.vanguard_sg.id]
  associate_public_ip_address = true

  # 30 GB gp3 Root Volume (100% Free Tier Eligible on AWS)
  root_block_device {
    volume_size           = 30
    volume_type           = "gp3"
    delete_on_termination = true
    encrypted             = true
    tags = {
      Name = "${var.project_name}-root-ebs"
    }
  }

  # Initialization script to configure Swap, Docker, and start microservices
  user_data = templatefile("${path.module}/user-data.sh", {
    git_repo_url = var.git_repo_url
  })

  tags = {
    Name        = "${var.project_name}-ec2"
    Environment = "production"
    Application = "Vanguard-Mutual-Insurance"
    ManagedBy   = "terraform"
  }
}
