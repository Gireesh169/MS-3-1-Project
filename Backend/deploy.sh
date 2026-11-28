#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
cd "$SCRIPT_DIR"

if docker compose version >/dev/null 2>&1; then
  COMPOSE_CMD=(docker compose)
elif command -v docker-compose >/dev/null 2>&1; then
  COMPOSE_CMD=(docker-compose)
else
  echo "Error: Docker Compose is not installed." >&2
  exit 1
fi

if [[ ! -f ".env" ]]; then
  echo "Error: '.env' file not found in $SCRIPT_DIR." >&2
  echo "Create it first: cp .env.example .env (and set secure POSTGRES_PASSWORD and JWT_SECRET)." >&2
  exit 1
fi

echo "Starting ScholarSphere backend services..."
"${COMPOSE_CMD[@]}" --env-file .env up -d --build "$@"

echo ""
echo "Current container status:"
"${COMPOSE_CMD[@]}" --env-file .env ps
GATEWAY_PORT="$(grep -E '^API_GATEWAY_PORT=' .env | tail -n1 | cut -d '=' -f2- | tr -d '"' | tr -d "'" || true)"
GATEWAY_PORT="${GATEWAY_PORT:-8090}"
echo ""
echo "API Gateway endpoint: http://localhost:${GATEWAY_PORT}"
