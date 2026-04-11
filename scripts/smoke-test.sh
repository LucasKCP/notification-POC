#!/usr/bin/env bash

set -euo pipefail

BACKEND_URL="${BACKEND_URL:-http://localhost:8080}"
FRONTEND_URL="${FRONTEND_URL:-http://localhost:8081}"
MAX_ATTEMPTS="${MAX_ATTEMPTS:-30}"
SLEEP_SECONDS="${SLEEP_SECONDS:-5}"

wait_for_url() {
  local url="$1"
  local name="$2"

  for attempt in $(seq 1 "${MAX_ATTEMPTS}"); do
    if curl --fail --silent --show-error "$url" >/tmp/smoke-response.txt 2>/tmp/smoke-error.txt; then
      echo "$name is ready at $url"
      return 0
    fi

    echo "Waiting for $name ($attempt/${MAX_ATTEMPTS})"
    sleep "${SLEEP_SECONDS}"
  done

  echo "Timed out waiting for $name at $url"
  cat /tmp/smoke-error.txt || true
  return 1
}

wait_for_url "${BACKEND_URL}/actuator/health/readiness" "backend readiness endpoint"
wait_for_url "${FRONTEND_URL}/healthz" "frontend health endpoint"

frontend_html="$(curl --fail --silent --show-error "${FRONTEND_URL}")"
echo "$frontend_html" | grep -q "Notification" || {
  echo "Frontend root did not contain the expected application markup"
  exit 1
}

login_response="$(curl --fail --silent --show-error \
  -H 'Content-Type: application/json' \
  -d '{"username":"admin","password":"admin123"}' \
  "${BACKEND_URL}/api/auth/login")"

echo "$login_response" | grep -q '"token"' || {
  echo "Login smoke test failed"
  exit 1
}

echo "Smoke test passed"
