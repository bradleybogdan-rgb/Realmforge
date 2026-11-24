#!/usr/bin/env bash
set -euo pipefail
root="$(cd "$(dirname "$0")/../.." && pwd)"
out="$(mktemp -d)"
trap 'rm -rf "$out"' EXIT
javac --release 21 -d "$out" \
  "$root/src/main/java/com/bannerclaim/ascendancy/ability/DragonWingPhysics.java" \
  "$root/src/audit/java/com/bannerclaim/DragonWingPhysicsAudit.java"
java -cp "$out" com.bannerclaim.DragonWingPhysicsAudit
