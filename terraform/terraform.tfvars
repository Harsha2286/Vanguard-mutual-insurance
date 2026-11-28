# ==============================================================================
# Vanguard Mutual Insurance - AWS Free Tier Terraform Variables
# Copy this file to terraform.tfvars and fill in your details:
#   cp terraform.tfvars.example terraform.tfvars
# ==============================================================================

# AWS Region (e.g., us-east-1, us-east-2, us-west-2, eu-west-1)
aws_region = "ap-south-1"

# Free tier instance type: t2.micro (or t3.micro in regions where t2.micro is unavailable)
instance_type = "t2.micro"

# Optional: Name of your existing AWS SSH Key Pair (created in EC2 > Key Pairs)
# key_name = "my-aws-key"

# Public Git repository to clone and build automatically on boot
# git_repo_url = "https://github.com/your-username/vanguard-mutual-insurance.git"

# Permitted IP range for accessing the deployment (default 0.0.0.0/0 allows public testing)
allowed_cidr_blocks = ["0.0.0.0/0"]
