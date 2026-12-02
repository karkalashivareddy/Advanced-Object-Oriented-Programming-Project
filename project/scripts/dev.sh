#!/usr/bin/env bash
# Start the LifeLink local development stack and print helpful endpoints.
set -euo pipefail

SCRIPT_DIR="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)"
DOCKER_DIR="$SCRIPT_DIR/../docker"

if [[ ! -f "$DOCKER_DIR/.env" ]]; then
  cp "$DOCKER_DIR/.env.example" "$DOCKER_DIR/.env"
  echo "Created $DOCKER_DIR/.env from .env.example. Set MongoDB passwords and JWT_SECRET before starting."
  exit 1
fi

cd "$DOCKER_DIR"
for key in MONGO_ROOT_PASSWORD MONGO_APP_PASSWORD JWT_SECRET; do
  value="$(sed -n "s/^${key}=//p" .env | tail -n 1)"
  if [[ -z "$value" || ( "$key" == "JWT_SECRET" && "$value" == replace-with-* ) ]]; then
    echo "Set MONGO_ROOT_PASSWORD, MONGO_APP_PASSWORD, and a real JWT_SECRET in $DOCKER_DIR/.env before starting." >&2
    exit 1
  fi
done

FRONTEND_PORT="$(sed -n 's/^FRONTEND_PORT=//p' .env | tail -n 1)"
BACKEND_PORT="$(sed -n 's/^BACKEND_PORT=//p' .env | tail -n 1)"
MONGO_PORT="$(sed -n 's/^MONGO_PORT=//p' .env | tail -n 1)"
FRONTEND_PORT="${FRONTEND_PORT:-15173}"
BACKEND_PORT="${BACKEND_PORT:-18080}"
MONGO_PORT="${MONGO_PORT:-27019}"

echo "==> Starting LifeLink compose stack..."
docker compose up -d --build
echo

echo "==> Container status"
docker compose ps
echo

echo "==> Useful URLs"
echo "  Frontend SPA      : http://localhost:${FRONTEND_PORT}"
echo "  Frontend health   : http://localhost:${FRONTEND_PORT}/healthz"
echo "  Backend API       : http://localhost:${BACKEND_PORT}"
echo "  Backend health    : http://localhost:${BACKEND_PORT}/actuator/health"
echo "  MongoDB Compass   : mongodb://<root-user>:<root-password>@127.0.0.1:${MONGO_PORT}/lifelink?authSource=admin&directConnection=true"
echo

echo "==> Health / log commands (run from $DOCKER_DIR)"
echo "  docker compose logs -f backend frontend"
echo "  docker compose exec -T mongo mongosh --quiet --eval \"db.hello().isWritablePrimary\""
echo "  docker compose exec -T backend nc -z 127.0.0.1 8080 && echo backend-up"
echo "  docker compose down        # stop services, keep MongoDB and recovery volumes"
