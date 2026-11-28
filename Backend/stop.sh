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

echo "Stopping ScholarSphere backend containers (preserving persistent volumes)..."
"${COMPOSE_CMD[@]}" "${ENV_FILE_ARGS[@]}" down "$@"
echo "All ScholarSphere backend containers stopped safely."
