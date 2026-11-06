# Realmforge 1.6.3 — Multi-variant deadlock exploration and proposed recovery contract

**Date:** 2026-11-06. **Status:** EXPERIMENTAL PRE-UPDATE TESTS ONLY. The source of Realmforge 1.6.2 was **not modified**. This audit establishes one candidate that is deadlock-free under **explicit safe-world assumptions**, but **does not prove universal in-game recovery**. One class of physically/ownership-protected claims still blocks complete solvency and requires a deliberate design and real-world implementation test.

## Source, test method, and limitations

Baseline source: `Realmforge_1.6.2_Stabilization_Source_2026-11-06.zip`, SHA-256 `8e0cdfc2877648d63b1825a4e86b9b2a382f6f71ac54a609a38fa24dc5175cf3` (verify with local `sha256sum`). OpenJDK 21.0.12.1. The test harness compiles six unmodified production classes: `HoldingInfrastructure`, `NpcKingdomStability`, `InfrastructureBalanceProjection`, `InfrastructureAdaptationMath`, `EconomicRecoveryPolicy`, and `KingdomBudgetPolicy`. The prototype recomputes national income, building upkeep, administration, soldiers/garrisons, holding overhead, and natural Growth Point accumulation using these classes and 1.6.2 formulas. It models *trial* portfolio, capital allowance, footprint-shrink, territorial reduction and recovery-priority rules, but **does not execute the production `NpcKingdomManager`, actual world mutations, NeoForge runtime, wars, trade, foreign upkeep, edicts, claims, player parity, or save/load**. The separate previous `CoherenceSequenceProbe` uses a **scripted war schedule** and its own policy assumptions.

The `random()` stress generator deliberately creates **abnormally distressed** kingdoms: 1–12 holdings, about 75% with no starting emeralds, random Tier-I/II/III infrastructure, 0–3 field companies, up to 100 stationed garrison soldiers per holding, and sometimes very large capital footprints. These are adversarial fixtures, not representative of naturally generated 1.6.2 worlds. The default randomized runs assume every holding is fully NPC-controlled, not currently besieged, and eligible for an atomic, safe downgrade/relinquishment. A second test deliberately removes that assumption.

**Definition of financial terminal state** for the experiment: treasury 0 and recurring net at or below 0 at the end of the observation window. This does not detect every possible future loop. We also inspect whether an eligible positive-return Farm project remains unused, the frequency of productive construction, and territorial losses. Treasury growth alone is not proof of balanced gameplay.

## Variants compared: 1,500 independently seeded cases × 600 cycles

| Experimental variant | Terminal 0-cash / nonpositive-net | Cases with productive construction | Holdings relinquished | Assessment |
|---|---:|---:|---:|---|
| Correct demolition delta only; no income floor | **1,480 / 1,500** | 14 | 0 | Rejected: stripped capital has no restart income |
| Correct delta + capital +6; no shrink/contraction | **1,446 / 1,500** | 43 | 0 | Rejected: protected Fort and extra holdings still trap realms |
| Force-delete protected Fort without resizing claim | **1,263 / 1,500** | 65 | 0 | **Unsafe**: creates unsupported physical footprints |
| Waive Fort maintenance without removing benefits | **1,263 / 1,500** | 64 | 0 | **Economically exploitable**: preserved functional fort at zero upkeep |
| Safe tier-by-tier Fort downgrade + claim shrink; no contraction | **1,261 / 1,500** | 149 | 0 | Correct Fort fix, but can't shed holding overhead |
| Safe Fort shrink + last-resort holding contraction, 60% admin cap | **1 / 1,500** | 501 | 6,942 | Nearly solvent but one nonlinear portfolio trap, low reconstruction rate |
| Same with administration cap reduced to 40% | **0 / 1,500** | 1,487 | 4,759 | Solvent but modifies the entire economy, undesirable as first fix |
| Same but capital income +8, 60% admin | **1 / 1,500** | 155 | 5,685 | More income alone doesn't resolve the structural decision trap |
| **Preferred: +6, existing 60% admin, bounded two-action lookahead, funded two-Farm bridge, safe Fort shrink, last-resort contraction** | **0 / 1,500** | **1,477** | **6,951** | Best *targeted* decision correction; severe contraction remains a risk |

**Preferred policy (1,000 additional seeds × 1,000 cycles)**: **zero cash=0/1,000; nonpositive net=0/1,000; minimum net +7; 986/1,000 built productive infrastructure; 655 two-project productive investments; 843/1,000 relinquished at least one holding, 4,721 holdings in aggregate; 0 end-state Farm opportunities with positive projected return, sufficient cash and growth that were ignored.** These are intentionally financially distressed starting states. The 843 contractions and 4,721 losses are a **major integration/balance warning** and require a real, multi-kingdom simulation before enabling automatic relinquishment.

**Why the bounded lookahead matters:** with the existing 60% administration cap, the first Farm in a low-income multi-holding realm can have an individual net gain of zero, even though two Farms considered together would have positive national return once administration reaches its footprint ceiling. The prototype can pre-fund both purchases (400 emeralds + reserve, 10 Growth Points), then apply them as one coherent commitment, rather than repeatedly rejecting the first step. A separate two-demolition check allows a pair of individually unfavorable maintenance changes only if their **combined** full national delta is positive. One major coordinated structural plan is executed at a time; current-war personality preference does not independently undo it. This preserves the current administration formula instead of globally cutting it from 60% to 40%.

**Conservatism refinement:** if an existing small surplus can actually finance a positive-return project within 180 cycles, preserve the Fort and its footprint rather than shrinking them just to raise net immediately. In the saved Saharim case, this avoids shrinking a 4×4 claim and permits the first Farm at cycle 111 instead of forcing a shrink for a cycle-39 Farm. In Khazrad, the retained Fort permits a Farm at cycle 112. This is a tradeoff between faster reconstruction and preserving real claimed land. It must be evaluated against active military threats, not blindly applied during sieges.

## Fundamental protected-capital impossibility under existing economics

Using **all 1,890 valid pairs** of two normal buildings, including all Tier-I/II/III charters, plus the minimum required Fort for a single developed capital, and using exact 1.6.2 Tier prices/effects/maintenance and administrative cost:

| Fort requirement | Physical size | Best net with capital +6, two other building categories |
|---|---|---:|
| Tier I | 6×6 | +38/cycle |
| Tier II | 9×9 | +11/cycle |
| Tier III | 12×12 | **−41/cycle** |

The Tier-III case has no feasible self-funded *local* portfolio under these assumptions, even with enough cash to construct any other two buildings. It can be supported by successful external holdings/trade, but **after losing those, it can become structurally unaffordable**. Current production `safeInfrastructureRemoval` explicitly forbids removal while sizeChunks >3; current `ClaimEvents.resizeNpcHolding` and `canResizeHolding` only allow increases, never decreases. Thus fixing the demolition sign is necessary but **cannot** rescue this hard case.

A real recovery step must be atomic: if no local threat and garrison occupancy allows it, shrink the *physical claim* one size tier (12→9→6→3), downgrade FORT (III→II→I→removed), remove dependent bonuses/capacity and recompute income, administration, and upkeep. No funds refunded. Preserve the claim core and real-world blocks; validate saved ownership, player-involved sections, outstanding garrisons, sieges, nearby claims, and layout. Do not simply remove FORT but leave a 12×12 claim. The prototype simulates financial deltas and invariants **only**; it cannot prove a real claim transaction is safe or even implementable.

## Replay from the actual November 6, 14:10 simulation

`Archived1410Replay` loads the eight kingdoms' real saved **terminal** infrastructure portfolios, treasury, garrisons, Growth Points and field company counts from `SNAPSHOT_01003_DUMP.json` in `2026-11-06_14-10-10_98d7cc23.rar`. From there it executes **new hypothetical economic rules only**, with no more war, trade changes or rival activity. Do not describe this as a continuation of the original Minecraft world.

| Previously bankrupt kingdom | Trial cycle with positive cash | Trial first productive Farm | Net at trial cycle 1,000 | Remaining holdings |
|---|---:|---:|---:|---:|
| Saharim | 2 | 111 | +8 | 1 (no shrink) |
| Grukmar | 5 | 224 | +7 | 3 (no relinquishment; one Fort downgrade/shrink) |
| Khazrad | 3 | 112 | +8 | 1 (no shrink) |
| Aeloria | 42 | 261 | +7 | 3 (one noncapital holding relinquished) |
| Ashenreach | 1 | 110 | +8 | 1 |

All five earn positive net and build a Farm in the **frozen economic replay**. All three initially solvent kingdoms remain positive in the replay (with the caveat that the trade/foreign/edict pieces of their live financial position are omitted). Cash accumulated strongly after 1,000 cycles because the counterfactual does **not model normal new spending, wars, expanded recruitment, or claim investments**.

## Explicit negative and external-constraint cases

1. Player-property-protected capital, Tier-III Fort and no treasury, where the model forbids both removing and shrinking the footprint: **still zero cash and −41 net at cycle 1,000**, even after cutting everything else. This test intentionally makes the ownership veto stronger than any verified 1.6.2 world rule.
2. An additional **1,000 × 600-cycle** stress test marked 221 *outlying claims* as hypothetical player-sensitive and non-relinquishable/non-shrinkable. **154/1,000** economies then ended in hard deficits. These failures cannot be dismissed. They prove that a blanket recovery guarantee is impossible if ownership restrictions remove every legal expense-unwind option.
3. During an indefinitely sustained local siege, operations such as fort downgrade, garrison dismissal and claim contraction are intentionally prohibited. In a 240-cycle experiment, a fully besieged capital remains insolvent. This is an **external military constraint**, not a self-inflicted economic-policy deadlock. A temporary 80-cycle siege allowed the trial to recover afterward.

**Ownership design gate (not solved by this harness):** decide and implement an in-world-safe, non-destructive, save-safe claim shrink/migration protocol for NPC territories with player content, OR add a genuinely restricted receivership mode that removes defensive and economic privileges along with any suspended upkeep while preserving player assets. A simple free Fort subsidy is **rejected** because it preserves defense at zero cost. For all paths, keep the player and NPC rules equivalent where applicable. No "universal deadlock-free" claim is permissible until this boundary is handled in an actual world.

## War/oscillation regression (separate source-linked probe)

Re-ran the earlier 300-cycle `CoherenceSequenceProbe` with scripted wars and recruitment spending. Aggressive baseline ended **cash 0/net −16 with two rapid Farm/Barracks reversals**; coordinated experimental trial finished **cash 2,448/net +6 with zero rapid reversals**, three model hires, two orderly stand-downs. This supports the plan to restrict wartime exceptions to concrete objectives and funded runway (12 economic cycles), not any `atWar=true`. It **is not an integration test of actual production war AI**, which remains unchanged.

## Proposed exact 1.6.3 implementation sequence — minimize conflicting systems

1. **Budget truth:** fix `int delta=-projectedInfrastructureNet(...)` to its correctly signed value. Base removal, upgrade, recruitment and war spending on one whole-kingdom before/after forecast that includes trade, edicts, admin, garrisons, foreign expenses, and the capital revenue outside production-income modifiers. Log real deltas and rejected actions.
2. **A modest single capital floor (+6 candidate):** one income source per actual capital, not per holding, shared by player/NPC economy. No inflation of trade route margins or admin base, and no obligation-free unlimited army. Confirm the 6/8 sensitivity in production simulations, not just this model.
3. **One minimal recovery priority:** activate if the true national runway falls below a defensible margin or if a profitable productive project has remained unaffordable too long. Latch recovery until income and cash are demonstrably viable; do not reset recovery merely because net briefly becomes +1. Recovery temporarily vetoes optional war spending and repeats only actions whose before/after national financial result improves.
4. **Preserve before deleting:** cancel optional purchases, stop offensive replenishment, release only idle affordable-to-dismiss companies/garrisons, remove truly harmful nonproductive infrastructure. Protect actual sieges and people. If a small positive net can fund a project, bank the money rather than destroying more assets. Add a bounded 2-action restructuring evaluation only when one-step options are blocked; never allow unbounded search.
5. **Legally downgrade supported Fort claims:** source currently lacks shrink. Implement an atomic, reversible-by-validation (not refunded) decrease of physical footprint with paired FORT downgrade, preserving core, saved claims, players, inventory and current siege/garrison rules. In a failure to validate, refuse mutation and emit a reason. Real physical and cross-mod tests are mandatory.
6. **Use territory relinquishment only as a last resort:** after repeated safe cycles in net≤0 with no legal cost cuts or fundable productive projects, choose an unoccupied noncapital holding only if the **whole national after-state** improves net. Preserve any player rights, avoid sieges, fort conflicts, other claims, active wars and military orders. Explicitly log why territory was lost. Enforce a meaningful later refounding budget so it cannot oscillate.
7. **Avoid two-system reversals:** the economic planner owns the recovery state. Peacetime economy and war logic may make tactical choices, but cannot rebuild a freshly removed cost source until it has a genuine affordable campaign/need and a strong funded forecast. Use source events/tests to monitor Farm↔Barracks, garrison buy↔cut, capture↔retake and claim abandon↔refound loops.
8. **Validation gates before release:** no actual-world test has been run on these proposed changes. Compile NeoForge; test a capital's claim shrinking with real blocks/saves/player rights and garrisons; build replay fixtures for actual saved 14:10 states; verify 12–1000 cycle actions and *actual utilization* of available recovery choices; 3+ independent 1,000-cycle **production-code headless** seeds via the other pipeline; record treasury/income/upkeep/growth/infrastructure and reasons; check multiple wars, siege, player parity, determinism, performance and positive gameplay activity. Only then approve 1.6.3.

**Decision:** Adopt the **bounded coordinated recovery + real Fort/shrink unwind** approach as an experimental implementation specification. Keep administration at its existing 60% rule initially; the 40% alternative is a fallback hypothesis, not approved. Capital +6 is provisional. Do **not** declare universal recovery or ship until the ownership-sensitive scenario is solved and the actual Minecraft/headless simulator passes.