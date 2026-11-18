# Dragon Breathcraft rules recovery — 2026-11-18

Base: `179cca93460b302b3c3c75209fa947dcc1fb7e8f`. Historical source: `feature/dragonborn-wyrmheart-v01`.

- `src/main/java/com/bannerclaim/ascendancy/ability/DragonBreathRules.java`: original blob `84891dfb30eb3abb96ed2c4c5d0fc979abd9c82f`.
- `src/audit/java/com/bannerclaim/DragonBreathRulesAudit.java`: original blob `c734ce4249f56ca0a5c88b4537eebed063cdc884`.

Both branch blobs were checked against the historical blobs after writing. Earlier 2026-11-18 recovery report recorded Java 21 compilation and 23 passing assertions; this run has not independently rerun that test. Reproduce from repository root: `javac --release 21 -d audit-out src/main/java/com/bannerclaim/ascendancy/ability/DragonBreathRules.java src/audit/java/com/bannerclaim/DragonBreathRulesAudit.java` then `java -cp audit-out com.bannerclaim.DragonBreathRulesAudit`. No Gradle wiring or runtime consumers changed; no save format, packet registration or gameplay changes. This is historical foundation only, not v25.4 breath parity. Full build and CI pending. Rollback: revert the isolated recovery commits in reverse order if integrated. Do not merge overlapping historical copies from stacked branches without reconciliation.
