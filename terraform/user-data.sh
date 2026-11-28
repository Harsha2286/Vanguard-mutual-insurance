#!/bin/bash
set -euxo pipefail

# Log all output to /var/log/user-data.log
exec > >(tee /var/log/user-data.log|logger -t user-data -s 2>/dev/console) 2>&1

echo "=========================================================="
echo " Starting Vanguard Mutual Insurance EC2 Initialization"
echo "=========================================================="

# 1. Configure 2GB Swap Memory (Crucial for AWS Free Tier t2.micro / 1GB RAM)
if [ ! -f /swapfile ]; then
    echo "Configuring 2GB Swap Memory..."
    fallocate -l 2G /swapfile || dd if=/dev/zero of=/swapfile bs=1M count=2048
    chmod 600 /swapfile
    mkswap /swapfile
    swapon /swapfile
    echo '/swapfile none swap sw 0 0' >> /etc/fstab
    sysctl vm.swappiness=10
    echo 'vm.swappiness=10' >> /etc/sysctl.conf
    echo "Swap configured successfully:"
    free -h
fi

# 2. Update packages and install Docker + Docker Compose + Git + Curl
echo "Installing Docker and dependencies..."
apt-get update -y
apt-get install -y ca-certificates curl gnupg lsb-release git

install -m 0755 -d /etc/apt/keyrings
curl -fsSL https://download.docker.com/linux/ubuntu/gpg -o /etc/apt/keyrings/docker.asc
chmod a+r /etc/apt/keyrings/docker.asc

echo \
  "deb [arch=$(dpkg --print-architecture) signed-by=/etc/apt/keyrings/docker.asc] https://download.docker.com/linux/ubuntu \
  $(. /etc/os-release && echo "$VERSION_CODENAME") stable" | \
  tee /etc/apt/sources.list.d/docker.list > /dev/null

apt-get update -y
apt-get install -y docker-ce docker-ce-cli containerd.io docker-buildx-plugin docker-compose-plugin

systemctl enable docker
systemctl start docker
usermod -aG docker ubuntu

# 3. Create Application Directory
APP_DIR="/opt/vanguard-mutual"
mkdir -p "$APP_DIR"
cd "$APP_DIR"

GIT_REPO="${git_repo_url}"

if [ -n "$GIT_REPO" ] && [ "$GIT_REPO" != "" ]; then
    echo "Cloning repository from $GIT_REPO..."
    git clone "$GIT_REPO" .
else
    echo "No Git repository specified. Generating embedded Docker Compose deployment..."
fi

# 4. If docker-compose.yml exists, start the services
if [ -f "docker-compose.yml" ]; then
    echo "Starting Vanguard Mutual Insurance via Docker Compose..."
    docker compose up -d --build
    echo "Vanguard Mutual Insurance microservices launched successfully!"
fi

echo "=========================================================="
echo " Vanguard Mutual Cloud Deployment Completed Successfully!"
echo "=========================================================="
