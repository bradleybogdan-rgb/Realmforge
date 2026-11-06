# Realmforge 1.6.2 stabilization.1 — Coordinated economy and strategy repair

**Based on** `Realmforge_Consolidated_Recovery_Hero_Audit_Fix_2026-11-06.zip`. This is a full-source development candidate. **Not a compiled mod JAR and not a proven stable 1,000-cycle result.**

## Evidence

November 6 (09:53) simulation: eight capitals, 20 buildings constructed and one economically harmful replacement, but six empty treasuries by cycle 500; no new holdings, wars or battles; 21,509 unspent Growth Points. A profitable trade route lasted cycles 87–421. Khazrad repeatedly hired/dismissed three garrison soldiers roughly every five cycles. On November 4, an earlier build produced nine wars and 17 final holdings, although those results are not controlled same-seed comparisons.

## Coordinated changes and expected consequences

1. **Tier-I productive economic foundation.** Farm and Market each produce **10** base emeralds per economic cycle (previously 5), with the existing **4 maintenance**, 200 purchase price, 5 Growth Points and normal income modifiers unchanged. At 100% income modifier each now yields **+6 instead of +1 net**, moving the isolated payback from 200 to about 34 cycles. All players/NPCs share the same infrastructure effects; no passive chunk income was introduced. Higher tiers, trade and administration are unchanged.
2. **Unified spending gate.** Every NPC peacetime infrastructure candidate is evaluated on actual *post-purchase recurring surplus*. Ordinary expense-only projects require at least **12 current** and **8 retained** net emeralds per cycle (plus a proportional spending limit), and cannot consume the next 200-emerald productive investment buffer. A funded genuine threat/war can justify temporary defensive expense. Personalities may distinguish equally viable options but cannot override insolvency.
3. **Sensible Tier-I austerity.** A redundant Tier-I barracks/workshop/road can now be demolished for **no refund** to end a real recurring deficit, including when bankrupt. The decision includes administration, garrison support and currently active trade. It is forbidden if it removes occupied garrison capacity, the fort sustaining claim footprint, or active essential defense. The demolished category cannot be rebuilt in that holding for **20 cycles**; timestamp survives reloads. This avoids permanent bad portfolios and purchase/demolition churn.
4. **Trade-aware infrastructure replacement.** Compare the actual marginal live-route net revenue after trade modifiers, tariffs, overhead and income changes; do not value destroyed markets by personality alone. Execution rechecks the fiscal impact before charging emeralds. Nonproductive replacement competes against the same safety budget as a fresh build.
5. **Staged frontier founding.** Founding feasibility no longer requires **1,860 emeralds prepaid**. Instead it checks funding for the actual **100-emerald foundation**, **200-emerald first business** and **six-cycle new-holding upkeep buffer** at the reserve floor. The future two-Tier-II-business payback calculation still uses **all 1,860 actual eventual costs**, and the current kingdom must already cover immediate new holding upkeep. After founding, later buildings still need to be paid for normally; claim spacing, dry biomes, growth requirements, security and war gates remain.
6. **Garrison hysteresis.** A peaceful holding waits **12 economic cycles** after losing guards to financial downsizing before purchasing them again; it also needs at least **8 actual emeralds/cycle** budget surplus and protected treasury. An imminent hostile attack may override this. The last-downsize time is persisted for saved worlds; it also guards edict-funded purchases.
7. **Territorial grievance reality check.** Poverty alone no longer creates border hatred. Repeated actual failed site searches, a geographically relevant opponent, at least two field companies, nonnegative operating balance and a funded treasury are required before artificial pressure lowers diplomatic relations. Existing genuine war/diplomacy mechanics are not rewritten.
8. **Less decision-log spam.** Insolvent kingdoms still report their state but produce at most one generic repeated insolvency history entry per 12 economic cycles. Their decisions and debug economy records remain visible.

## Tested in this environment

- Java 21 compiled isolated policy and original pure-Java audits: Phase16.4 infrastructure; infrastructure adaptation; strategic recovery; stabilization.
- Deterministic assertions: 152 stabilization and 263 prior recovery, plus full Phase16.4 and adaptation checks.
- Strategic Recovery source integration script: 30 cross-system checks passed after updating the tests to the staged-foundation semantics.
- Battlefield, siege, garrison roster, Ledger and player transfer source files were byte-for-byte unchanged from the supplied consolidated baseline.
- Compilation of `NpcKingdomManager.java` alone parsed without Java syntax errors but cannot type-check against unavailable Minecraft/NeoForge class dependencies.

**Unverified:** Full Gradle build, actual world simulation, save/load integration, battlefield and player mechanics, actual optimal AI outcomes. Run `gradlew.bat clean build` on Java 21; follow the [release standard](REALMFORGE_RELEASE_STANDARD_2026-11-06.md) for acceptance tests before declaring this update stable.

## Focused next simulation

Run a copied world with 8 starting kingdoms for 120 cycles (first productive sites, solvency), then 300 cycles (staged founding, Tier II investment and army upkeep). Check: `INFRASTRUCTURE_INVESTMENT`, `INFRASTRUCTURE_EMERGENCY_DEMOLITION`, `GARRISON_PORTFOLIO`, `GARRISON_RECRUITMENT_BUDGET`, `EXPANSION_INVESTMENT`, `WAR_DECLARATION_OPERATIONAL_CROSSCHECK`, and treasury totals. Only then run a full 1,000-cycle validation and a seeded mature-world combat test. Do not require wars in a peaceful seed simply to pass a metric.
