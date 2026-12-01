#!/usr/bin/env bash
# Instala Docker, Compose, Buildx, git y psql en Amazon Linux 2023 (EC2 de los servicios Java).
set -euo pipefail
sudo dnf install -y docker git jq postgresql16
sudo systemctl enable --now docker
sudo usermod -aG docker ec2-user
ARCH=$(uname -m)
sudo mkdir -p /usr/local/lib/docker/cli-plugins
sudo curl -fsSL "https://github.com/docker/compose/releases/download/v2.39.4/docker-compose-linux-${ARCH}" -o /usr/local/lib/docker/cli-plugins/docker-compose
BX=$([ "$ARCH" = x86_64 ] && echo amd64 || echo arm64)
sudo curl -fsSL "https://github.com/docker/buildx/releases/download/v0.29.1/buildx-v0.29.1.linux-${BX}" -o /usr/local/lib/docker/cli-plugins/docker-buildx
sudo chmod +x /usr/local/lib/docker/cli-plugins/docker-compose /usr/local/lib/docker/cli-plugins/docker-buildx
sudo mkdir -p /var/log/mesatech && sudo chmod 777 /var/log/mesatech
sudo docker compose version && sudo docker buildx version && psql --version
echo "Listo. Ejecute: exit  y vuelva a entrar con  sudo su - ec2-user"
