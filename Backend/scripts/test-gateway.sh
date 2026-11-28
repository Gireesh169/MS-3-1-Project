#!/usr/bin/env bash
set -uo pipefail

BASE_URL="${GATEWAY_URL:-http://localhost:8090}"
TEST_USER="testuser_$(date +%s)"
TEST_EMAIL="${TEST_USER}@example.com"
TEST_PASS="Passw0rd123!"
TEST_ROLE="USER"

PASS_COUNT=0
FAIL_COUNT=0

check_status() {
  local label="$1"
  local expected="$2"
  local actual="$3"
  local body="${4:-}"

  if [[ "$actual" == "$expected" ]]; then
    echo "PASS | $label | HTTP $actual"
    PASS_COUNT=$((PASS_COUNT + 1))
  else
    echo "FAIL | $label | Expected HTTP $expected, got HTTP $actual"
    if [[ -n "$body" ]]; then
      echo "       Response: $body"
    fi
    FAIL_COUNT=$((FAIL_COUNT + 1))
  fi
}

http_call() {
  local method="$1"
  local path="$2"
  local data="${3:-}"
  local token="${4:-}"

  local tmp_body
  tmp_body="$(mktemp)"
  local -a curl_args=(-sS -o "$tmp_body" -w "%{http_code}" -X "$method" "${BASE_URL}${path}")

  if [[ -n "$data" ]]; then
    curl_args+=(-H "Content-Type: application/json" -d "$data")
  fi
  if [[ -n "$token" ]]; then
    curl_args+=(-H "Authorization: Bearer $token")
  fi

  local status
  status="$(curl "${curl_args[@]}" || echo "000")"
  local body
  body="$(cat "$tmp_body")"
  rm -f "$tmp_body"

  LAST_STATUS="$status"
  LAST_BODY="$body"
}

echo "Testing ScholarSphere API Gateway at: $BASE_URL"
echo "Test user: $TEST_USER"
echo "------------------------------------------------------------"

# 1. Gateway Actuator Health
http_call "GET" "/actuator/health"
check_status "GET /actuator/health (public)" "200" "$LAST_STATUS" "$LAST_BODY"

# 2. Register user using SignUpRequest fields (username, email, password, role)
REGISTER_PAYLOAD="{\"username\":\"${TEST_USER}\",\"email\":\"${TEST_EMAIL}\",\"password\":\"${TEST_PASS}\",\"role\":\"${TEST_ROLE}\"}"
http_call "POST" "/api/auth/register" "$REGISTER_PAYLOAD"
check_status "POST /api/auth/register" "200" "$LAST_STATUS" "$LAST_BODY"

# 3. Login with bad credentials -> expect 401 JSON
BAD_LOGIN_PAYLOAD="{\"username\":\"${TEST_USER}\",\"password\":\"WrongPassword123\"}"
http_call "POST" "/api/auth/login" "$BAD_LOGIN_PAYLOAD"
check_status "POST /api/auth/login (bad credentials)" "401" "$LAST_STATUS" "$LAST_BODY"

# 4. Login with valid LoginInRequest fields (username, password) and extract JWT
LOGIN_PAYLOAD="{\"username\":\"${TEST_USER}\",\"password\":\"${TEST_PASS}\"}"
http_call "POST" "/api/auth/login" "$LOGIN_PAYLOAD"
check_status "POST /api/auth/login (valid credentials)" "200" "$LAST_STATUS" "$LAST_BODY"

TOKEN="$(printf '%s' "$LAST_BODY" | tr -d '\r\n"' )"
if [[ "$TOKEN" =~ ^[A-Za-z0-9_-]+\.[A-Za-z0-9_-]+\.[A-Za-z0-9_-]+$ ]]; then
  echo "PASS | Extracted JWT token"
  PASS_COUNT=$((PASS_COUNT + 1))
else
  echo "FAIL | Could not extract valid JWT token from login response: $LAST_BODY"
  FAIL_COUNT=$((FAIL_COUNT + 1))
  echo "------------------------------------------------------------"
  echo "Summary: $PASS_COUNT passed, $FAIL_COUNT failed"
  exit 1
fi

# 5. Protected route without token -> expect 401
http_call "GET" "/content"
check_status "GET /content (no token)" "401" "$LAST_STATUS" "$LAST_BODY"

# 6. GET /content with JWT -> expect 200
http_call "GET" "/content" "" "$TOKEN"
check_status "GET /content (with JWT)" "200" "$LAST_STATUS" "$LAST_BODY"

# 7. GET /usage/stats/my-stats with JWT -> expect 200
http_call "GET" "/usage/stats/my-stats" "" "$TOKEN"
check_status "GET /usage/stats/my-stats (with JWT)" "200" "$LAST_STATUS" "$LAST_BODY"

# 8. Subscribe user first so GET /access/subscription/<username> returns 200
SUB_PAYLOAD="{\"username\":\"${TEST_USER}\",\"planType\":\"FREE\"}"
http_call "POST" "/access/subscribe" "$SUB_PAYLOAD" "$TOKEN"
check_status "POST /access/subscribe (with JWT)" "200" "$LAST_STATUS" "$LAST_BODY"

# 9. GET /access/subscription/<username> with JWT -> expect 200
http_call "GET" "/access/subscription/${TEST_USER}" "" "$TOKEN"
check_status "GET /access/subscription/${TEST_USER} (with JWT)" "200" "$LAST_STATUS" "$LAST_BODY"

echo "------------------------------------------------------------"
echo "Summary: $PASS_COUNT passed, $FAIL_COUNT failed"
[[ "$FAIL_COUNT" -eq 0 ]]
