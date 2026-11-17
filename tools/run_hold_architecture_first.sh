#!/usr/bin/env bash
# Pure Java 21 prototype; no Gradle dependency downloads or Minecraft world needed.
set -euo pipefail
cd "$(dirname "$0")/.."
mkdir -p build/hold-architecture-first-classes
mapfile -t files < <(python3 - <<'PY'
import re
s=open("build.gradle").read().split("tasks.register('compileHoldLayoutAudit', JavaCompile) {",1)[1].split("classpath = files()",1)[0]
for f in re.findall(r"'(src/[^']+\.java)'",s): print(f)
PY
)
javac --release 21 -encoding UTF-8 -d build/hold-architecture-first-classes "${files[@]}"
java -Xmx2g -cp build/hold-architecture-first-classes com.bannerclaim.HoldArchitectureFirstAudit "${1:-build/reports/realmforge/hold-architecture-first}" "${2:-ARID}" "${3:-1}" "${4:-61}" "${5:-full}"
