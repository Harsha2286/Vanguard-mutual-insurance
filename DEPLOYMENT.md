# Cloud Deployment Guide — Vanguard Mutual Insurance

This guide details how to deploy the entire **Vanguard Mutual Insurance** microservices backend to an **AWS Free Tier** account using **Docker** and **Terraform (Infrastructure as Code)**.

---

## Architecture Overview

```mermaid
flowchart TD
    Internet(["Internet Traffic"]) -->|Port 8080 & 9000| IGW["AWS Internet Gateway"]
    IGW --> SG["Security Group\n• 22 (SSH)\n• 8080 (Gateway)\n• 9000 (Eureka)"]
    
    subgraph "AWS Free Tier (EC2 t2.micro / t3.micro)"
        SG --> Docker["Docker Engine + Docker Compose\n(with 2GB Swap Memory)"]
        
        subgraph "Docker Bridge Network: vanguard-net"
            Docker --> DB["PostgreSQL 16 (:5432)"]
            Docker --> Eureka["Eureka Server (:9000)"]
            Docker --> GW["API Gateway (:8080)"]
            Docker --> Auth["Auth Service (:8081)"]
            Docker --> Policy["Policy Service (:8082)"]
            Docker --> Claim["Claim Service (:8083)"]
            Docker --> Settlement["Settlement Service (:8084)"]
        end
    end
```

---

## AWS Free Tier Eligibility & Cost Protection

| Resource | AWS Free Tier Allowance | Vanguard Usage | Cost |
| :--- | :--- | :--- | :---: |
| **Compute** | 750 hours/month of `t2.micro` or `t3.micro` | 1 single `t2.micro` running Docker | **\$0.00** |
| **Storage** | 30 GB of GP2/GP3 EBS volume | 30 GB GP3 encrypted root disk | **\$0.00** |
| **Memory Optimization** | 1 GB physical RAM on `t2.micro` | **2 GB Swap Space** configured automatically | **\$0.00** |
| **Data Transfer** | 100 GB/month outbound | Minimal API payload traffic | **\$0.00** |

> [!IMPORTANT]
> A standard `t2.micro` instance has 1 GB of physical RAM. Running 6 Java microservices on 1 GB of RAM can cause Out-Of-Memory (OOM) errors. Our Terraform initialization script ([`user-data.sh`](file:///c:/Users/Harsha%20vardhan/Downloads/vanguard-mutual-insurance/vanguard-mutual-insurance/terraform/user-data.sh)) automatically creates a **2 GB Swap file** on the free 30 GB EBS disk and configures SerialGC (`-XX:+UseSerialGC`) on all containers, allowing all 6 services + PostgreSQL to run smoothly.

---

## Prerequisites

1. **AWS Free Tier Account**: Sign up at [aws.amazon.com/free](https://aws.amazon.com/free/).
2. **AWS CLI Installed**: Install from [aws.amazon.com/cli](https://aws.amazon.com/cli/).
3. **Terraform CLI Installed**: Install from [developer.hashicorp.com/terraform](https://developer.hashicorp.com/terraform).
4. **Git**: Installed locally.

---

## Step 1: Configure AWS Credentials

In your terminal or PowerShell, run:

```bash
aws configure
```

Enter your AWS credentials:
- **AWS Access Key ID**: `YOUR_ACCESS_KEY`
- **AWS Secret Access Key**: `YOUR_SECRET_KEY`
- **Default region name**: `us-east-1` (or your preferred region)
- **Default output format**: `json`

*(Optional)* Create an SSH key pair in the AWS Console under **EC2 > Key Pairs**, or via CLI:
```bash
aws ec2 create-key-pair --key-name vanguard-key --query "KeyMaterial" --output text > vanguard-key.pem
chmod 400 vanguard-key.pem  # On Linux/macOS
```

---

## Step 2: Deploy with Terraform (IaC)

1. Open your terminal and navigate to the [`terraform`](file:///c:/Users/Harsha%20vardhan/Downloads/vanguard-mutual-insurance/vanguard-mutual-insurance/terraform) folder:
   ```bash
   cd terraform
   ```

2. Initialize Terraform to download the AWS provider:
   ```bash
   terraform init
   ```

3. Copy the example variables file:
   ```bash
   cp terraform.tfvars.example terraform.tfvars
   ```
   *(Edit `terraform.tfvars` if you want to set your `key_name` or change `aws_region`).*

4. Preview the infrastructure plan:
   ```bash
   terraform plan
   ```

5. Provision the infrastructure:
   ```bash
   terraform apply -auto-approve
   ```

---

## Step 3: Review Live Deployment Outputs

Once Terraform finishes, it outputs your live server IP and URLs:

```text
Apply complete! Resources: 2 added, 0 changed, 0 destroyed.

Outputs:

deployment_url        = "http://3.85.120.45:8080"
eureka_dashboard_url  = "http://3.85.120.45:9000"
gateway_stats_url     = "http://3.85.120.45:8080/gateway/stats"
instance_public_ip    = "3.85.120.45"
ssh_connection_command = "ssh -i <your-key.pem> ubuntu@3.85.120.45"
```

---

## Step 4: Accessing the Live Services

### 1. Eureka Registry Dashboard
Open in your browser:
```text
http://<YOUR_EC2_PUBLIC_IP>:9000
```
You will see all microservices registered: `API-GATEWAY`, `AUTH-SERVICE`, `POLICY-SERVICE`, `CLAIM-SERVICE`, `SETTLEMENT-SERVICE`.

### 2. Live API Testing via API Gateway (`:8080`)
Use curl or [`requests.http`](file:///c:/Users/Harsha%20vardhan/Downloads/vanguard-mutual-insurance/vanguard-mutual-insurance/requests.http) pointing to your EC2 public IP:

#### A. User Registration & Login (Obtain JWT)
```bash
# Register Admin
curl -X POST http://<YOUR_EC2_PUBLIC_IP>:8080/auth/register \
  -H "Content-Type: application/json" \
  -d '{"username":"admin_user","password":"Password123!","role":"ADMIN"}'

# Login
curl -X POST http://<YOUR_EC2_PUBLIC_IP>:8080/auth/login \
  -H "Content-Type: application/json" \
  -d '{"username":"admin_user","password":"Password123!"}'
```

#### B. Create Policy ($25,000 Coverage)
```bash
curl -X POST http://<YOUR_EC2_PUBLIC_IP>:8080/policies \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer <TOKEN>" \
  -d '{"userId":1,"coverageAmount":25000.0,"policyStatus":"ACTIVE"}'
```

#### C. Submit Claim ($5,000)
```bash
curl -X POST http://<YOUR_EC2_PUBLIC_IP>:8080/claims \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer <TOKEN>" \
  -d '{"policyId":1,"claimAmount":5000.0}'
```

#### D. Approve Claim & Trigger Settlement
```bash
curl -X POST http://<YOUR_EC2_PUBLIC_IP>:8080/claims/1/approve \
  -H "Authorization: Bearer <TOKEN>"
```

#### E. Execute Payout
```bash
curl -X POST http://<YOUR_EC2_PUBLIC_IP>:8080/settlements/1/pay \
  -H "Authorization: Bearer <TOKEN>"
```

---

## Step 5: Local Docker Verification (Alternative / Testing)

You can also run the full containerized stack locally on your machine before pushing to AWS:

```powershell
# Build and start all 7 containers (Postgres + 6 microservices)
docker compose up -d --build

# Inspect running containers
docker compose ps

# Check logs
docker compose logs -f api-gateway

# Stop all containers
docker compose down
```

---

## Step 6: Free Tier Teardown (Clean Up)

When you are done testing and want to destroy all AWS resources so you incur zero charges:

```bash
cd terraform
terraform destroy -auto-approve
```
All EC2 instances, EBS volumes, and security groups will be deleted immediately.
