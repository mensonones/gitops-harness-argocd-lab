terraform {
  required_version = ">= 1.4.0"
}
variable "replicas" {
  type = number
  default = 1
}
resource "terraform_data" "lab" {
  input = { replicas = var.replicas }
}
output "desired" {
  value = terraform_data.lab.output
}
