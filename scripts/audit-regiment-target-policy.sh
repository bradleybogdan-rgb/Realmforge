#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
out="$(mktemp -d)"
trap 'rm -rf "$out"' EXIT
javac --release 21 -d "$out" \
  src/main/java/com/bannerclaim/RegimentTargetPolicy.java \
  src/audit/java/com/bannerclaim/RegimentTargetPolicyAudit.java
java -cp "$out" com.bannerclaim.RegimentTargetPolicyAudit
