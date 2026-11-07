# Realmforge 2026-11-06 — Adaptive infrastructure and roster transfer parity

**Source baseline:** cleaned November 3 Territory and Fortifications Preview, including existing battlefield and holding mechanics. This patch does **not** claim to recover the unlocated post-November-4 source version or fix every finding from the 1,000-cycle analysis.

## Source findings

- NPC `reviewInfrastructure` only evaluated `build`, `specialize` and `upgrade`. A holding with all three slots occupied could not remove an unsuitable investment, even if its economic strategy changed.
- Player managed-holding garrison stationing, recruitment, and soldier transfers were already implemented through `PatrolManager`, `PlayerHoldingConstruction` and the embedded web Ledger. Existing individual soldiers retain IDs, `UnitSpec`, scroll items and veterancy.
- NPC garrison redistribution and nearby regiment-to-garrison consolidation already existed. A direct NPC field-regiment-to-field-regiment balancing action was missing.
- The native Legacy Garrison configuration menu is not the same as the managed-holding workshop. The **embedded web Ledger**, War Council → Hold Garrisons, is the managed-garrison workshop path.

## Implemented

1. **NPC redevelopment of full infrastructure sites.** When all slots are occupied, the economic planner can compare paid demolition plus a replacement building with normal upgrades. It scores the lost as well as gained income, growth, trade, fortification, deployment and personality preferences, with an investment hysteresis. There is no refund, free income or soldier creation. The existing treasury reserve and growth-point requirements are still mandatory.
2. **NPC rechartering.** A Level II/III building may be fully demolished and rebuilt with a different Level II charter when financially justified, paying both build and specialization costs (currently 880 emeralds + 17 growth points) and forfeiting any old Level III improvement. No change is made if the new capacity cannot fit the three-slot limit.
3. **Emergency NPC austerity.** If treasury is empty and recurring spending exceeds receipts, the planner can dismantle **one** expensive, genuinely loss-making Level II/III site per NPC kingdom per economic cycle before military insolvency processing. No refund is created. It will not knowingly invalidate an expanded fortification footprint or remove occupied garrison capacity; wartime fortifications/barracks are excluded.
4. **Player field-regiment transfers.** The embedded Ledger's War Council → Hold Garrisons lists idle, same-dimension regiment pairs within **32 blocks**. Server-authoritative transfer requires both owned regiments, no movement/combat, and no hostile field troops within the existing 12-chunk military blockade radius. Transfers are limited to available destination slots, exclude the donor hero slot and preserve scrolls, customized `UnitSpec`, soldier IDs and individual veterancy. No station or holding is required for field-to-field transfers.
5. **NPC field-regiment transfers.** Nearby **virtual** idle NPC regiments can consolidate surviving roster members into depleted friendly regiments in small bounded batches. Donors retain a minimum viable roster; active engagements, musters, deployments and remote transfers are excluded. All individual soldier details move, rather than cloning or paid replacement.
6. **No changes to the battle dice engine, active battlefield mechanics, siege targeting, or normal garrison transfer routines.** Existing player holding-to-regiment transfers remain accessible in the embedded Ledger.

## Recorded events to check in the next simulation

- `INFRASTRUCTURE_INVESTMENT` with `action=replace` or `action=recharter`, including `demolished`, `spent` and comparative score.
- `INFRASTRUCTURE_EMERGENCY_DEMOLITION` with the exact net maintenance savings and no-refund flag.
- `MILITARY REGIMENT REBALANCE` when idle depleted companies are close enough to share survivors.
- Existing `MILITARY GARRISON TRANSFER`, `MILITARY CONSOLIDATION`, and `GARRISON_PORTFOLIO` records remain available.

For a comparable 1,000-cycle run: **back up the world**, install the newly built JAR without the earlier Banner Claims / Realmforge JAR, and in the embedded Ledger open **Administration → Debugging & Simulation Runs**, enter `1000`, and choose **Run Fast-forward**. Keep the original November 4 1,000-cycle results as the comparison baseline. Compare infrastructure replacements, company counts, troop conservation, war declarations, campaigns actually launched, founding, conquests, and the financial position of all kingdoms. The 2026-11-04 report remains a baseline, **not a passing test** of this patch.

## Validation performed in this environment

- Java 21 source syntax parser: all 258 main Java source files parse successfully. This is **not** the NeoForge compiler.
- `Phase164InfrastructureAudit` passed; `InfrastructureAdaptationAudit` passed its 3-slot, rebuilding, rechartering, recovery scoring and no-churn assertions.
- `audit_phase164_integration.py` passed 48 source connections; new `audit_adaptive_restructure_transfer.py` passed 12 source-routing assertions.
- `node --check` passed on embedded Ledger JavaScript.
- **Not run:** NeoForge full compilation, Minecraft runtime/in-game testing, 1,000-cycle NPC simulation. The Gradle wrapper's required distribution could not be fetched because `services.gradle.org` was unreachable from this environment.
- **Known pre-existing legacy audit failures:** `audit_phase15_player_holdings.py` expects a fixed 5-level garrison cap, whereas the baseline source now scales that cap with infrastructure. `ledger-web-smoke-test.js` expects a retired physical scroll workflow. Both failures were reproduced on the unmodified November 3 source and therefore do not establish a regression from this patch.

## Known limits to assess during testing

- Demolition cannot mint money: a kingdom with **zero treasury and zero productive income** may still lack capital for a replacement even after removing a high-cost building. Fully cashless economic recovery or credit requires a separately designed funding system.
- NPC company transfers only happen when virtual/idle; physically deployed regiments are left alone for consistency and safety.
- The embedded web Ledger is the managed-garrison and field-transfer interface; the native legacy garrison menu is unchanged.
- The code remains on the verified November 3 source lineage. Any features exclusive to a later, unrecovered JAR are **not asserted** to be included.
