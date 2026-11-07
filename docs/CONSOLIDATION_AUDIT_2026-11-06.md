# Realmforge — November 6 consolidated recovery release

**Status:** experimental **full source**, not a compiled JAR or tested Minecraft server build.
**Target:** Minecraft 1.21.1, NeoForge 21.1.248, Java 21.
**Release label:** `1.6.1-consolidated.1` (internal mod ID remains `bannerclaim` for world-save compatibility).

## Provenance and choice of baseline

The source tree started from `Realmforge_Strategic_Recovery_Audit_Source_2026-11-06.zip`, itself based on Adaptive Infrastructure & Roster Parity and the November 3 Territory/Fortifications source. It was compared to the supplied `bannerclaim-1.6.0-heroes-and-command.2-recovery.1.jar` (compiled code) and the November 6 1,000-cycle simulation results. The JAR was a separate lineage, not a drop-in replacement for newer source. **No files from the old JAR have been copied into the mod as uneditable class binaries.** Where useful, the behavior has been reconstructed in Java and re-wired.

| Feature or issue | Consolidation decision | What to verify |
|---|---|---|
| Adaptive infrastructure replacement, rechartering, emergency demolition | Preserve newer source | No free refunds, no demolition loops, investment matches finances |
| Player stationing/garrison and direct nearby regiment roster transfers | Preserve newer source | Individual soldier IDs, editable equipment and veterancy survive each transfer |
| NPC regiment consolidation, garrison redistribution, soldier parity | Preserve newer source | Real roster transfers; no duplicate or missing soldiers |
| Moving battlefield, withdrawal/recovery, explicit siege, tactical regiments | Preserve newer source, matching SHA256 | War and siege behavior unaffected by merge |
| Claimed but pending NPC capital prevented from virtual economic development | **Fix**: permit economic development and income for claimed capitals while their tower placement is pending; keep physical construction and entity spawning gated | All eight starting capitals can develop remotely without loading chunks |
| Peacetime regiment consumes starter investment before income | **Fix**: reserve real productive-building capital unless regiment upkeep is sustainable | Zero-income starts develop Farms/Market before bankrupting themselves |
| Last remaining unaffordable company cannot stand down | **Fix** peaceful sustained-stagnation recovery may demobilize to zero when safe; maintain demob cooldown | Bankrupt kingdoms stop draining upkeep and do not immediately remobilize |
| JAR-only strategic-coherence army and garrison hysteresis | **Restore** bounded, per-kingdom/holding target smoothing, with immediate threat/solvency exceptions | No recruit/demob churn or garrison expansion oscillation |
| JAR-only treaty fallback | **Restore** separate Non-Aggression evaluation after an alliance fails capacity/standing | Diplomacy can make a real peace pact without inventing alliance slots |
| JAR kingdom analytics | **Restore** bounded 1,024-cycle saved history and event counters at original `bannerclaim_analytics` key | Reload history; compare financial rows to debugger telemetry |
| JAR hero wounds and recovery | **Restore** original 1.6 outcome table, saved hero metadata, healing queue at original `bannerclaim_hero_recovery` key, player/NPC physical and virtual casualty hooks, secure delayed return | Injured heroes return after 3/6 (+3 for old wound) economic cycles; deaths never return; no troop duplication |
| JAR advanced named-hero progression | **Restore** capped level/health/damage advances and optional skills; replace previous exponential 2^heroGrowth multiplier | Hero strength grows meaningfully without exponential runaway |
| JAR-only `StrategicRecoveryPolicy` | **Do not duplicate**. Existing `EconomicRecoveryPolicy` plus source-backed treasury/forecast recovery is more comprehensive and persists counters | Twelve peaceful stalled reviews, bounded reserve exception, no free income |
| JAR-only infrastructure bonus scoring | **Do not replace** current `projectedInfrastructureNet` which includes production, actual administration, guard upkeep and maintenance | Building decisions match real recurring budget |
| JAR-only native `MapRegimentCard`, `TroopPanelScreen`, `TroopPanelPayload` | **Not restored as native UI.** Existing embedded Ledger has equivalent essential regiment/garrison transfer functions, but not identical Xaero map-side controls. These would require UI and network integration tests. | Optional later UI-parity update; no claim that native panel was merged |

## Critical deadlock eliminated in code

In the November 6 adaptive-build simulation, **five of eight starting NPC capitals** had `claimed=true` and `pending=true` for the entire run. The newer source used `!pending` in infrastructure review and recurring-income calculation, so five kingdoms could never create productive buildings while their distant chunks were unloaded. `KingdomBootstrapPolicy.canDevelopVirtualHolding(claimed,pendingTower,underSiege)` now explicitly distinguishes *registered virtual economic ownership* from *physical tower placement*. It is called from infrastructure review, projected upgrades, income and consolidation. Physical garrison/siege operations still retain their chunk/physical gates. This aims to fix the simulation-vs-gameworld dependency without introducing artificial chunkloading.

Other observed failures: the November 6 run recorded zero new holdings, zero wars, and all eight treasuries fell from 4,000 emeralds combined to zero by cycle 121. The corresponding fixes in this release include the previous strategic recovery policies plus the additional bootstrap recruitment guard, and the last-company safe austerity path. These changes are source-level fixes **not proof** of improved simulation outcomes.

## Save and gameplay safety

- Old `bannerclaim` internal name, registries and most saved data keys are untouched. New fields are optional when loading old saves.
- Restored analytics and hero-recovery use their original JAR saved-data IDs. Returning NPC heroes check original kingdom UUID; returning player heroes need a completed, secure owned holding and capacity to form a one-soldier company. The actual original scroll NBT, editable UnitSpec, and soldier UUID are preserved for player heroes.
- Returning survivors are not ordinary recruitment; no reserve, treasury, garrison, or unrelated troop count is minted. A hero who rolls death is permanently lost. Survivors unable to return securely remain in the saved queue until conditions allow.
- The peacetime recruitment guard is bypassed in **real war/emergency** recruitment. It is not intended to make NPC realms permanently pacifist.
- Hero wounds can alter combat/movement: damaged arm lowers melee damage, a lost eye disables Sharpshooter, and a crippled leg slows regiment travel. Name and injury metadata persist across reloads.
- No passive income, free emergency construction, or arbitrary campaign-start bypass was added.

## Regression evidence

All of the following ran successfully against this source tree on November 6, 2026:

- `StrategicRecoveryAudit`: **263** standalone pure-Java policy assertions.
- `ConsolidationBootstrapAudit`: **12** pure-Java assertions.
- `StrategicCoherenceAudit`: **22** pure-Java assertions (including treaty fallback).
- `HeroInjuriesAudit`: **17** pure-Java assertions.
- `tools/audit_adaptive_restructure_transfer.py`: **12** source integration assertions.
- `tools/audit_phase164_integration.py`: **48** source integration assertions.
- `tools/audit_strategic_recovery_integration.py`: **30** source integration assertions.
- `tools/audit_consolidation_merge.py`: **44** source integration/preservation checks (10 protected baseline SHA256s).

**Total: 448 checks**, mixing deterministic policy assertions with *static source-wiring checks*; they are not 448 Minecraft gameplay tests. A `javac` source parse pass was also attempted; type resolution requires absent Minecraft/NeoForge libraries. A full `./gradlew --offline build` failed before compilation because `services.gradle.org` could not be resolved to fetch Gradle 9.2.1. The JAR's native map/troop UI has not been merged. **No in-game world run or automated 1,000-cycle Minecraft simulation was completed.**

## Reproducible tests

In extracted source with Java 21:

```powershell
.\gradlew.bat clean build
python tools/audit_consolidation_merge.py
python tools/audit_strategic_recovery_integration.py
python tools/audit_adaptive_restructure_transfer.py
python tools/audit_phase164_integration.py
```

If Gradle succeeds, install **only the newly built** `build/libs/realmforge-*.jar` in a backed-up Minecraft test world; do not install the old `bannerclaim-1.6.0*` JAR alongside it. Run a new 1,000-cycle simulation, retaining full-state and decision logs. Compare at cycles **0, 10, 25, 50, 100, 200, 400, 600, 1,000**: number of pending capitals and productive buildings, total treasury/net income/upkeep, demobilization events and cooldowns, roster soldier IDs, holdings founded, attempted vs successful wars, trade routes, garrisons and active regiments, hero recovery queue size, decisions rejected and their exact reasons. Confirm no 12-cycle recruit-demobilize loop and no repeated build/demolish pair. The November 4 and November 6 simulations are separate historical baselines and their build provenance should be recorded.

### Known limitations / highest-risk areas

1. Full NeoForge compilation and in-world behavior remain **unverified**. Especially inspect the restored hero and analytics adapters with Java 21 and Minecraft runtime APIs.
2. The JAR's independent native troop panel and Xaero map regiment card were not re-created; the newer Ledger workshop remains the supported UI.
3. Player and NPC injured-hero return currently creates a one-soldier stationed/virtual company. Check company caps, ownership and UI display; a future specialized recovery interface may be preferable.
4. Virtual economic development for pending capitals must never imply remote spawning or physical construction in unloaded chunks. Monitor loaded-chunk safety.
5. No claim of perfect bytecode parity with the supplied compiled JAR; the merge uses selective behavior restoration, maintaining the newer source as source of truth.
