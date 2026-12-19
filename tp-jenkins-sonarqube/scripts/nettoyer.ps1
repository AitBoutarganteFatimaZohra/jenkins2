# Arrete et supprime le deploiement des microservices (et SonarQube si -Sonar).
param([switch]$Sonar)
docker compose -f deploy/docker-compose.yml down
if ($Sonar) { docker compose -f sonarqube/sonarqube-compose.yml down }
Write-Host "Nettoyage termine."
