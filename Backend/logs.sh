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

if [[ -f ".env" ]]; then
  ENV_FILE_ARGS=(--env-file .env)
else
  ENV_FILE_ARGS=(--env-file .env.example)
fi

# Pass an optional service name (e.g., ./logs.sh api-gateway) or omit for all services
"${COMPOSE_CMD[@]}" "${ENV_FILE_ARGS[@]}" logs -f --tail=200 "$@"
