# Dragonborn wing physics source recovery — 2026-11-18
Base: main 179cca93460b302b3c3c75209fa947dcc1fb7e8f.
Historical source: feature/dragonborn-wyrmheart-v01.
- src/main/java/com/bannerclaim/ascendancy/ability/DragonWingPhysics.java: 305102f01588aec0b9a944e73e8797b73282fc76
- src/audit/java/com/bannerclaim/DragonWingPhysicsAudit.java: 04faa1cb928cd822467af055060a9d88f0adb8bd

Both recovered blobs were verified identical after writing. Prior recovery run on 2026-11-18 reported exact-source Java 21 compilation and 935 passing assertions; not independently rerun in this iteration. Reproduce from repository root with:
```sh
out=$(mktemp -d)
javac --release 21 -d "$out" src/main/java/com/bannerclaim/ascendancy/ability/DragonWingPhysics.java src/audit/java/com/bannerclaim/DragonWingPhysicsAudit.java
java -cp "$out" com.bannerclaim.DragonWingPhysicsAudit
rm -rf "$out"
```
No runtime hooks, packet registrations, saved data, Gradle configuration or existing class behavior changed. This preserves historical deterministic physics only, not v25.4 flight parity. Full NeoForge build and live deployment/landing behavior remain unverified; CI run 44304902000 previously failed without job steps. Keep draft until appropriate validation. Avoid merging duplicate historical copies in stacked PR #53. Rollback: revert the three isolated commits in reverse order; no migration necessary.
