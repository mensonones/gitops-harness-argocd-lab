package lab.deployment
import rego.v1
deny contains "Production requires approval" if {
  input.environment == "prod"
  not input.approved
}
deny contains "Use an immutable digest" if {
  not contains(input.image, "@sha256:")
}
