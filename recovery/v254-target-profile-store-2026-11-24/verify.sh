#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
OUT="$(mktemp -d)"
trap 'rm -rf "$OUT"' EXIT
javac --release 21 -encoding UTF-8 -d "$OUT" \
  "$ROOT/src/main/java/com/bannerclaim/TargetProfileStore.java" \
  "$ROOT/src/audit/java/com/bannerclaim/TargetProfileStoreAudit.java"
java -cp "$OUT" com.bannerclaim.TargetProfileStoreAudit
