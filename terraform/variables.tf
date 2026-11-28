variable "aws_region" {
  description = "AWS region for deployment (e.g. us-east-1, us-west-2, eu-west-1)"
  type        = string
  default     = "us-east-1"
}

variable "instance_type" {
  description = "AWS Free Tier eligible EC2 instance type (t2.micro in most regions, or t3.micro)"
  type        = string
  default     = "t2.micro"
}

variable "key_name" {
  description = "Name of an existing AWS Key Pair for SSH access (optional)"
  type        = string
  default     = ""
}

variable "allowed_cidr_blocks" {
  description = "CIDR block permitted to access the application and SSH"
  type        = list(string)
  default     = ["0.0.0.0/0"]
}

variable "project_name" {
  description = "Project resource name prefix"
  type        = string
  default     = "vanguard-mutual"
}

variable "git_repo_url" {
  description = "Git repository URL containing the Vanguard project source"
  type        = string
  default     = ""
}
