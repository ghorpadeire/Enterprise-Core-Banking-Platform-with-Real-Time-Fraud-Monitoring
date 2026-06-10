#!/bin/bash

# ==============================================================================
# Enterprise Core Banking Platform - Production Deployment Script
# ==============================================================================
# This script automates the creation of SSL certificates and starting the
# multi-container Docker Compose application on the VPS.
# ==============================================================================

set -euo pipefail

# Configuration
COMPOSE_FILE="docker-compose.prod.yml"

echo "=== Starting Containerized Production Deployment ==="

# 1. Check if .env file exists
if [ ! -f .env ]; then
    echo "ERROR: .env file not found!"
    echo "Please copy .env.example to .env and configure your secrets before running this script."
    echo "Example command: cp .env.example .env && nano .env"
    exit 1
fi

# 2. Source the domain and email from .env
# We parse the file manually to support environments where we run in bash directly
DOMAIN=$(grep -E "^DOMAIN_NAME=" .env | cut -d'=' -f2)
EMAIL=$(grep -E "^LETSENCRYPT_EMAIL=" .env | cut -d'=' -f2)

if [ -z "$DOMAIN" ] || [ -z "$EMAIL" ] || [ "$DOMAIN" == "your-domain.com" ]; then
    echo "ERROR: DOMAIN_NAME or LETSENCRYPT_EMAIL not set properly in .env."
    exit 1
fi

echo "Deploying for Domain: $DOMAIN"
echo "Notifications Email: $EMAIL"

# 3. Check for Docker & Docker Compose
if ! command -v docker &> /dev/null; then
    echo "ERROR: Docker is not installed on this VPS."
    echo "Please install Docker first (e.g. apt install docker.io -y)."
    exit 1
fi

if ! docker compose version &> /dev/null; then
    echo "ERROR: Docker Compose is not installed or not available as 'docker compose'."
    echo "Please install docker-compose-plugin."
    exit 1
fi

# 4. Update Nginx Configuration with actual Domain Name
echo "Updating Nginx configuration with domain: $DOMAIN..."
sed -i "s/your-domain.com/$DOMAIN/g" nginx.conf

# 5. Bootstrap SSL (Solving Nginx SSL 'chicken & egg' problem)
CERT_DIR="/var/lib/docker/volumes/${PWD##*/}_cert_data/_data" # Default local volume directory
# If directories don't exist yet, we can create them using Docker temporary mounts to avoid permissions issues.
echo "Checking SSL certificates..."

# Run a temporary helper container to check if certificate files already exist in the named volume
if docker run --rm -v "${PWD##*/}_cert_data:/certs" alpine test -f "/certs/live/$DOMAIN/fullchain.pem"; then
    echo "SSL Certificate already exists. Skipping certificate request."
else
    echo "SSL Certificate not found. Requesting a new certificate..."
    
    echo "Creating dummy certificates so Nginx container can start initially..."
    # Create mock path using temporary container
    docker run --rm -v "${PWD##*/}_cert_data:/certs" alpine sh -c "
        mkdir -p /certs/live/$DOMAIN
        apk add --no-cache openssl
        openssl req -x509 -nodes -newkey rsa:2048 -days 1 \
            -keyout /certs/live/$DOMAIN/privkey.pem \
            -out /certs/live/$DOMAIN/fullchain.pem \
            -subj '/CN=localhost'
    "

    echo "Starting Nginx to handle ACME challenge..."
    docker compose -f $COMPOSE_FILE up -d nginx

    echo "Deleting dummy certificates..."
    docker run --rm -v "${PWD##*/}_cert_data:/certs" alpine sh -c "
        rm -rf /certs/live/$DOMAIN/*
    "

    echo "Requesting real certificate from Let's Encrypt..."
    # Request real certificates
    docker compose -f $COMPOSE_FILE run --rm --entrypoint \
        "certbot certonly --webroot -w /var/www/certbot \
        --email $EMAIL \
        -d $DOMAIN \
        --rsa-key-size 4096 \
        --agree-tos \
        --non-interactive" certbot

    echo "Stopping Nginx to reload configurations..."
    docker compose -f $COMPOSE_FILE down nginx
fi

# 6. Build and start all services
echo "Building and starting all containers in the background..."
docker compose -f $COMPOSE_FILE build
docker compose -f $COMPOSE_FILE up -d

echo "=== Deployment Completed Successfully ==="
echo "You can check service status using: docker compose -f $COMPOSE_FILE ps"
echo "You can check logs using: docker compose -f $COMPOSE_FILE logs -f"
