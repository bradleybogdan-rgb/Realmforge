# Dragonborn wing input-guard recovery — 2026-11-21

Source provenance: PR #89, branch recovery/dragonwing-physics-2026-11-18, head 978b6b93da08f00d53994089f8567cd75f83bf95. Historical origin feature/dragonborn-wyrmheart-v01. This branch is intentionally stacked on PR #89, not main. Do not merge the stack twice.

## Exact changes
- src/main/java/com/bannerclaim/ascendancy/ability/DragonWingPhysics.java: reject nonfinite vectors in direct advance() with zero FOLDED, unstabilized output, consistent with advanceDeployed(); require deployed wings before gripping can apply descent braking.
- src/audit/java/com/bannerclaim/DragonWingPhysicsAudit.java: add five assertions covering folded grip, timed folded grip, direct nonfinite input and finite output.

## Validation and risk
Java 21 is available in the local environment, but exact-source checkout and full Gradle/NeoForge compilation were unavailable because github.com DNS resolution failed. New assertions are NOT reported as passing. The previous 935-assertion audit was not rerun. This is an isolated draft until the complete Java 21 audit, Gradle check and NeoForge playtest succeed. In particular, deployed gripping still reports stabilization immediately: this requires explicit landing-protection review before gameplay hookup.

Save compatibility: no serialization, data format, or migration changes. Network compatibility: no packet or protocol changes. Runtime compatibility: modifies only the standalone wing policy, not its integration hooks. Risk: deployed/folded grip policy is now stricter; validate flight and fall-damage behavior in a disposable world.

## Reproduction
```sh
out=$(mktemp -d)
javac --release 21 -d "$out" src/main/java/com/bannerclaim/ascendancy/ability/DragonWingPhysics.java src/audit/java/com/bannerclaim/DragonWingPhysicsAudit.java
java -cp "$out" com.bannerclaim.DragonWingPhysicsAudit
rm -rf "$out"
./gradlew check --no-configuration-cache
```

Rollback: revert the three commits in this branch (core guard, audit, record) without touching the PR #89 historical recovery; no save migration required. Do not merge this draft independently of its ancestor without selecting only its intended changes.
