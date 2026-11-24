#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
OUT="$(mktemp -d)"
trap 'rm -rf "$OUT"' EXIT
javac --release 21 -d "$OUT" \
  "$ROOT/src/main/java/com/bannerclaim/RegimentTargetPolicy.java" \
  "$ROOT/src/audit/java/com/bannerclaim/RegimentTargetPolicyAudit.java" \
  "$ROOT/src/main/java/com/bannerclaim/RegimentTargetOrderGate.java" \
  "$ROOT/src/audit/java/com/bannerclaim/RegimentTargetOrderGateAudit.java"
java -cp "$OUT" com.bannerclaim.RegimentTargetPolicyAudit
java -cp "$OUT" com.bannerclaim.RegimentTargetOrderGateAudit
