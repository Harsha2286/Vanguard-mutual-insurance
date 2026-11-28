output "instance_id" {
  description = "The ID of the EC2 instance"
  value       = aws_instance.vanguard_ec2.id
}

output "instance_public_ip" {
  description = "Public IP address of the deployed Vanguard instance"
  value       = aws_instance.vanguard_ec2.public_ip
}

output "deployment_url" {
  description = "Working, accessible deployment URL via API Gateway"
  value       = "http://${aws_instance.vanguard_ec2.public_ip}:8080"
}

output "eureka_dashboard_url" {
  description = "Netflix Eureka Service Discovery Web Dashboard"
  value       = "http://${aws_instance.vanguard_ec2.public_ip}:9000"
}

output "gateway_stats_url" {
  description = "Real-time Gateway Load Balancer Observability URL"
  value       = "http://${aws_instance.vanguard_ec2.public_ip}:8080/gateway/stats"
}

output "ssh_connection_command" {
  description = "SSH Command to connect to the EC2 server (if key_name was provided)"
  value       = var.key_name != "" ? "ssh -i <your-key.pem> ubuntu@${aws_instance.vanguard_ec2.public_ip}" : "SSH Key not configured in variables"
}
