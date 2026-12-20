#!/usr/bin/env bash
set -euo pipefail
base="${1:-http://localhost:8080}"
expected_receipt="${2:-false}"
expected_version="${3:-v1}"
export EXPECTED_RECEIPT="$expected_receipt" EXPECTED_VERSION="$expected_version"
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
curl --max-time 15 -fsS "$base/actuator/health/readiness" > "$tmp/health.json"
curl --max-time 15 -fsS "$base/api/version" > "$tmp/version.json"
curl --max-time 15 -fsS "$base/api/quote?amount=100" > "$tmp/quote.json"
python3 - "$tmp" <<'CHECK'
import json, os, sys
from decimal import Decimal
from pathlib import Path
p=Path(sys.argv[1])
def read(name): return json.loads((p/f"{name}.json").read_text(),parse_float=Decimal)
health, version, quote = read("health"), read("version"), read("quote")
expected=os.environ["EXPECTED_RECEIPT"]
assert expected in ("true","false"), "expected receipt: true or false"
assert health.get("status")=="UP", health
assert version.get("version")==os.environ["EXPECTED_VERSION"], version
assert Decimal(str(quote["amount"]))==Decimal("100"), quote
assert Decimal(str(quote["fee"]))==Decimal("2.50"), quote
assert quote["receiptEnabled"] is (expected=="true"), quote
print("PASS: readiness UP; version, amount, fee and receipt match.")
CHECK
status=$(curl --max-time 15 -sS -o /dev/null -w '%{http_code}' "$base/api/quote?amount=0")
test "$status" = 400
echo "PASS: invalid amount rejected (HTTP 400)"
