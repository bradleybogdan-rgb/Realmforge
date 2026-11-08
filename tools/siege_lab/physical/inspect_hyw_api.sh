#!/usr/bin/env bash
# Read-only investigation of the optional HYW jar already resolved by Gradle.
# No vendor jar is copied, uploaded or redistributed. Logs contain method names only.
set -euo pipefail
mapfile -t jars < <(find "$HOME/.gradle/caches/modules-2/files-2.1/maven.modrinth/sGwWd97l/ytDfVhfQ" -type f -name '*.jar' 2>/dev/null)
if [[ ${#jars[@]} -eq 0 ]]; then
  echo "HYW runtime jar absent; cannot inspect real artillery API"
  exit 1
fi
jar="${jars[0]}"
echo "=== Native HYW artillery classes and order packets ==="
jar tf "$jar" | grep -Ei '(Siege|Springald|Cannon|Bombard|FireCommand|TargetPosition|BlockBreak|Explosion|Rts|Packet).*\.class$' | head -180 || true
echo "=== Relevant signatures and field names (read-only) ==="
for cls in \
  ydmsama.hundred_years_war.main.entity.entities.siege.SpringaldEntity \
  ydmsama.hundred_years_war.main.entity.entities.siege.EngineerOperatedSiegeEntity \
  ydmsama.hundred_years_war.main.entity.entities.siege.CannonEntity \
  ydmsama.hundred_years_war.main.entity.entities.siege.BombardEntity; do
  echo "--- $cls ---"
  javap -classpath "$jar" -p "$cls" 2>&1 | grep -Ei 'class |interface |fire|shot|shoot|target|attack|engineer|crew|block|damage|terrain|destroy|explosion|public |protected |private ' | head -150 || true
done
echo "=== Potential terrain-damage option / order classes ==="
mapfile -t candidates < <(jar tf "$jar" | grep '\.class$' | grep -Ei '(Siege|Cannon|Bullet|Projectile|RTS|Order|Command|Packet)' | grep -Ei '(Packet|Payload|Cannon|Shell|Projectile|Bullet|Siege)' | head -30)
for c in "${candidates[@]}"; do
  name="${c%.class}"
  name="${name//\//.}"
  echo "--- $name ---"
  javap -classpath "$jar" -p "$name" 2>/dev/null | grep -Ei 'class |block|break|destroy|terrain|target|mode|fire|shoot|position|damage|command|toggle' | head -35 || true
done
