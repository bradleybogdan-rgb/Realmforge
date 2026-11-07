# Realmforge — Stable Simulation Release Standard

**Status:** engineering target, not a claim that the mod currently satisfies it.  
**Baseline:** November 6 consolidated source (hero audit fix) and its 09:53 simulation.  
**Current candidate:** 1.6.2-stabilization.1. No full Minecraft/NeoForge compilation or live long-run simulation was available in the modification environment.

## Product definition

Realmforge is *good enough to ship* when the game's NPC kingdoms remain recognizable, resource-constrained actors with meaningful economic, military, and diplomatic agency in persistent worlds. An expansionist realm may develop a new holding; a cautious realm may peacefully trade and fortify; a kingdom may suffer real decline or lose territory. The player can alter those outcomes through ownership, proximity, relations, conflict, assistance and the same troop roster logistics. **The objective is believable causal behavior, not guaranteed conquest or perpetual growth.**

## Stable-core rules (do not casually alter)

1. **Every resource is real.** New claims, troops, buildings, treaties and trade are paid for, and income never appears merely because chunks are owned. A construction proposal must account for subsequent maintenance as well as its up-front price.
2. **One budget means one budget.** Holding production, administration, military upkeep, infrastructure, trade, edicts and foreign commitments must use matching actual and projected formulas. Personality affects choice **within feasible actions**, not solvency exceptions.
3. **Strategy must become executable orders.** A war requires an actionable target and deployable armies; conquest targets a specific holding; field engagements do not passively capture neighboring holds.
4. **Individual soldiers are conserved.** Regiment–garrison and regiment–regiment transfers preserve identity, equipment, veterancy and individual roster entries. No transfer may mint free replacements or bypass secure stationing.
5. **Distant simulation remains virtual.** Unloaded physical towers must not block economic AI, but claims, garrisons, raids and terrain edits must honor actual world/blockade checks and never load chunks merely to make decisions.
6. **Progressive agency, not blind escalation.** Geography, economic stress, personality, diplomacy, reserves, and recent military events should shape action. Peace, stable borders, wealth accumulation and defeat are legitimate outcomes. The AI must not repeatedly select objectively impossible or self-destructive actions.
7. **Changes should simplify.** Prefer shared pure math and transparent thresholds over separate ad hoc emergency loops; remove redundant behavior if tests show it creates cycles.

## Release gates — all required before calling the strategic engine stable

| Gate | Acceptance evidence |
|---|---|
| **G0 Compilation** | Java 21 / NeoForge 1.21.1 `gradlew clean build` succeeds. All official Gradle audits pass; zero new critical runtime exceptions in test worlds. |
| **G1 Economy** | Across **at least three distinct seeded 1,000-cycle worlds**, no systemic permanent all-kingdom zero-cash failure. Positive-net development is available from starting conditions. An insolvent kingdom's choices visibly improve its condition or explicitly report why no recoverable option exists. |
| **G2 Development** | In targeted controlled seeds, an eligible funded kingdom can found and finish a new holding, then build productive infrastructure over stages. A peaceful prosperous kingdom can rationally defer expansion; no mandatory conquest count. |
| **G3 No churn** | Zero repeated peacetime loops of buy→demolish→rebuy the same building, dismiss→rehire identical guards, or disband→remobilize the same company within 12 economic cycles absent a real threat. |
| **G4 Diplomacy/war** | No declarations where all candidate campaigns are impossible. At least one seeded multi-holding war exercises marching, field battles, reinforcing companies, explicit siege, relief and outcome resolution. Peace and truces remain possible. |
| **G5 Soldiers/player parity** | On a copied save: manually verify near/far, blocked/unblocked, player/NPC, regiment/regiment, regiment/garrison, veteran+equipment preservation and reload behavior. Count soldiers before and after every action. |
| **G6 Save safety** | Load older 1.6.1 saves; new timestamp fields default safely. No data loss on a save/load round-trip. A pending capital develops virtually without placing distant tower blocks. |
| **G7 Performance** | Benchmark virtual 1,000 cycles with fixed seeds and consistent logging settings; compare server-thread cost, memory, soldier/snapshot counts and disk footprint against the approved baseline. Set hard thresholds using actual measurements; debug snapshot capture is tracked separately from normal play. |
| **G8 Player experience** | Player can see why a holding is blocked, how costs/recovery operate, and what their diplomatic/military action changes; major decisions are understandable from Ledger/Chronicle and have observable world consequences. |

**Ship criteria:** G0–G8, no unresolved critical defects, at least one end-to-end player test and three stable 1,000-cycle seeds. Stop broad AI/architecture changes after the gates pass: only release-blocking bugs, compatibility and measurable improvements should enter the release branch. Maintain the October 29 enjoyable simulation and the November 4 nine-war/17-holding run as *behavior reference*, not mandatory numeric quotas.

## Required engineering protocol for each patch

1. Identify source and simulation evidence and write the plausible causal chain; distinguish observed facts from hypotheses.
2. Inspect every path affected by a change (expenses, income, infrastructure, recruitment, founding, player-facing UI, save serialization and telemetry).
3. Model a normal, underfunded, threatened and mature scenario *before* implementation. Require explicit reason to add new mechanics.
4. Make the smallest coordinated code change; write deterministic tests that fail for the old defect and pass for the correction.
5. Run all existing audits and compile. Compare preserved battlefield/roster paths against the approved baseline. If full Minecraft execution is unavailable, state that clearly.
6. Run focused in-game cases before a 1,000-cycle simulation. In the long simulation, compare **time series, decisions and causal events**, not only final totals.
7. If a fix regresses existing behavior, revert or adjust before moving forward. Only merge the candidate to the stable branch after passing the gates.

## Known open work in 1.6.2 stabilization

- Full NeoForge compile and actual deterministic Minecraft campaign tests are still unverified here.
- Native map/troop panel from the divergent 1.6.0 JAR was not fully imported; existing Ledger interface remains.
- The strategy model can still declare an economically ruined kingdom dormant: there is **no free-cash rescue** for a truly assetless realm, by design. Rebirth, diplomacy aid and player action need scenario testing before deciding whether a separate revival system is warranted.
- No proof yet that real battlefields, hostile sieges, troop transfers or hero recovery behave correctly in live play: previous 09:53 run never exercised them.
