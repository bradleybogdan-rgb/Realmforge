# Realmforge — `auditCompanyHeroes` build fix (2026-11-06)

## Failure reproduced

The unchanged `RegimentHeroesAudit` assertion expected no additional `RandomSource.nextInt` calls after a hero appeared. In the consolidated 1.6.1 code, a hero now has its **own independent level** and receives a skill/health/damage advancement roll after enough victory XP. The random calls are therefore intentional, while the hero identity must remain fixed.

## Corrective change

Only `src/audit/java/com/bannerclaim/RegimentHeroesAudit.java` is changed from the consolidated source. The audit now requires the existing hero's name to remain unchanged, `heroGrowth` and `heroLevel` to advance to 1 and 2 respectively, and randomness to be consumed for the new advancement. It also requires this progression and identity to survive a save/load round trip.

No production Java code, combat balance, hero abilities, economy, troop transfer, or strategic decision logic was changed.

## Verification

- Reproduced the original assertion failure in an isolated Java 21 harness using the real `RegimentVeterancy`, `HeroNames` and `RegimentHeroesAudit` source with minimal NBT/random/kingdom shims.
- Patched audit passed in that harness.
- Full NeoForge Gradle run unavailable in this environment because downloading Gradle 9.2.1 fails DNS resolution.

On Windows: `./gradlew auditCompanyHeroes --console=plain` followed by `./gradlew clean build`.
