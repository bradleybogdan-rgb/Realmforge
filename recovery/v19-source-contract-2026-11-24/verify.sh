#!/usr/bin/env bash
set -euo pipefail
root="$(cd "$(dirname "$0")/../.." && pwd)"
out="$(mktemp -d)"
trap 'rm -rf "$out"' EXIT
stub="$root/recovery/v19-source-contract-2026-11-24/stubs"
javac --release 21 -d "$out" \
  "$root/src/main/java/com/bannerclaim/ascendancy/dragonborn/DragonLightningV19Visual.java" \
  "$root/src/main/java/com/bannerclaim/ascendancy/dragonborn/DragonStormGroundAudioV19.java" \
  "$root/recovery/2026-11-dragonborn/by-patch/Realmforge-V19-Thunder-Lightning-Patch/developer_source/DragonLightningV19Tests.java" \
  $(find "$stub" -name '*.java' -print)
java -cp "$out" com.bannerclaim.ascendancy.dragonborn.DragonLightningV19Tests
