# Conquest Phase 1 — iterative real-Minecraft evidence log

**Status:** not accepted; `main` remains unchanged at K3 strategic baseline.

## Iteration 1 — Full NeoForge 360-cycle runs (built source `de21dfc4c01cdc27e7a08714e60e1a0839b88ed8`)

All builds and audits passed, the CI runner verified exact K3-matched initial fingerprints, finished the full 360 cycles in a genuine NeoForge server, produced a real outcome scorecard and clean shutdown.

| Seed | Run | Conquests by old ledger | Holding construction | Infrastructure investment | War declarations |
| --- | --- | ---: | ---: | ---: | ---: |
| 713317 | [42349965615](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/42349965615) | 0 | 23 | 103 | 11 |
| 583579 | [42350226483](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/42350226483) | 4 | 16 | 75 | 24 |

The original `OUTCOME_SCORECARD` counts `CONQUEST Captured` / annexation, **not** sack or raze, so a low old conquest count is **not** evidence of no successful siege. Recover actual outcome choices from `EVENT_TIMELINE.jsonl` and money movement from `TREASURY_LEDGER.jsonl`.

### Observed resolution evidence

| Seed | Unprefixed visible history: ANNEX | SACK | RAZE | LIBERATE | No-building-damage sacks | Real sack treasury transfers |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| 713317 | 0 | 22 | 9 | 0 | 16 | 806 emeralds, 22 debit/credit pairs |
| 583579 | 4 | 40 | 8 | 0 | 33 | 1,414 emeralds, 42 debit/credit pairs |

The second seed's history count (40 `CONQUEST SACK` decisions) and treasury ledger (42 valid debit/credit pairs) are not identical; do **not** paper over the discrepancy. The standard recorder filtered the new `CONQUEST_OUTCOME_*` phases in iteration 1, so these numbers are preliminary and use different event streams. The next iteration adds full standard-level outcome logging.

**Critical reproducible decision loop:** Grukmar sacked Boulderspruce Highwatch **14 times** in seed 713317; Aeloria sacked Barrowredrock Fort **34 times** in seed 583579, many every 6–7 cycles and most after there was no infrastructure left to damage. The AI repeatedly extracted part of the *national* treasury from a barren local hold. Six-cycle cooldown alone was insufficient. This is **not accepted gameplay** under the no-decision-loop standard.

**Positive invariant:** The first two runs' `CONQUEST_SACK_DEBIT` and `CONQUEST_SACK_CREDIT` sums were exactly equal and opposite, and `TREASURY_RECONCILIATION.json` reported zero unexplained balances in all eight kingdoms. The loot is being *transferred*, not minted.

**No forced option quota:** The low annex count is a diagnostic to explain, not a target to force upward artificially. Evaluate actual post-conquest net costs, defensive risks, military staging benefits and future payoffs before changing annex weighting.

## Iteration 2 — Standard telemetry and claim integrity (pinned SHA `30b16c93848dbe42e0c9592af275f41b30ca8ff4`)

- Record `CONQUEST_OUTCOME_EVALUATION` and `CONQUEST_OUTCOME_APPLIED` in standard simulation logs, with identity, scores, reasons, cycle, defender holding delta and actual attacker/defender treasury deltas.
- Verify actual matching NPC saved claim before sacking. Refuse fake/ghost holdings.
- Reset old sack memory after real claim transfer.
- Dedicated [real 360-cycle seed 713317](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/42350531211) requested; **do not claim results before artifact inspection**.

## Iteration 3 — Causal anti-farming fix (pinned SHA `0e1d68be93e0f254a923def006c032178511df77`)

- **Real local production is now required to extract the owner kingdom's treasury in a sack.** An empty former holding cannot transfer cash simply because another part of the kingdom is wealthy. Other real infrastructure can still be damaged once.
- Raze remains a feasible strategic denial choice even for an empty enemy claim; there is no outcome quota.
- Sacking cannot downgrade a fortification to a level that invalidates the existing claimed footprint.
- New pure-Java regression assertions reproduce the 34x empty-hold exploit scenario and claim-footprint safety.
- Dedicated [real 360-cycle seed 583579](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/42351135193) requested; **results remain unproven until uploaded artifacts are inspected**.

## Next evidence gate

1. Read both full instrumented run artifacts. Check each applied outcome, scores, realistic advantage, treasury deltas, holding deltas, repeated raid location and time.
2. Verify the 14x and 34x depleted-hold loops disappear in iteration 3, not merely disappear from tracing.
3. Recheck *annexation* choices: currently too rare to conclude economic and military tradeoffs are properly captured, but avoid per-type quotas.
4. If no organic liberation arises, create a targeted saved-world scenario exercising historical founder restoration rather than biasing AI to force an artificial event.
5. Test exact same source on multiple different seeds and at longer horizons before promoting to the next **experimental** vassalage phase.


## Iteration 2 observed (360/360 real Minecraft cycles, seed 713317)

[Run 42350531211](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/42350531211) **PASSED** and uploaded detailed STANDARD decision evaluations:

- 64 `CONQUEST_OUTCOME_EVALUATION` traces; 54 `CONQUEST_OUTCOME_APPLIED` transitions: **47 Sack, 6 Raze, 1 Annex, 0 Liberate**. No all-options transaction failures.
- Actual sack treasury transfers are balanced at **2,739 emeralds debit and 2,739 credit**. This is a real economic redistribution, not minted loot.
- `Greenwell Keep` exposed an additional severe bug: Mournhollow, Greenwarden and Ashenreach alternated sacking the **same holding**, overwriting `lastSacker` and bypassing the original per-attacker recovery lockout. Some repeated sacks occurred only **0.3–0.5 economic cycles apart**.
- In 63/64 evaluations the original projected incremental annex net was negative (median approximately -22); annexation was rarely selected because the scoring undervalued funded occupation and strategic forward staging. **Do not enforce a numeric annexation quota**; score real operating runway, local productivity and the new frontline opportunities.
- These were genuine failures of decision quality, despite passing engine and treasury audits.

## Iteration 4: corrected cross-kingdom raid memory and annex value

**Pinned candidate source** `5ee1941289288d390cc2417f838074a4dc110788`.

- Reworked the sack candidate list to remove `SACK` for **any attacker** during a given holding's six-cycle raid-recovery window, rather than comparing only against `lastSacker`. Actual sack mutation rechecks the global clock to prevent stale-decision bypass.
- Reweighted ANNEX only using grounded incremental cashflow, treasury runway, productive income, and a count of real remaining enemy positions materially closer to the new forward holding. Empty isolated captures remain risky when actual costs and nearby opposing forces are high.
- Kept the mandatory feasible ANNEX fallback; retained distinct RAZE and original-founder LIBERATE options. No outcome quota or guaranteed annexation.
- Added pure-Java policy tests for sustainable forward holdings and multi-raider raid exclusion.
- Launched [360-cycle seed 713317](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/42351718344) and [360-cycle seed 583579](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/42351772865) on the **same exact candidate source**.
- **The iteration is not accepted until both full Minecraft artifacts have been examined**, including globally keyed repeated sacks and post-conquest military/economic state.

These tests must not be confused with the original two 360-cycle runs or the earlier K3 baseline; the pinned gameplay source differs intentionally.

## Iteration 3 verified (360/360 real Minecraft cycles, seed 583579)

[Run 42351135193](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/42351135193) **PASSED** with full structured standard telemetry. Pinned source: `0e1d68be93e0f254a923def006c032178511df77`.

- **23 evaluated / 23 applied** outcome decisions: **5 Annex, 10 Sack, 8 Raze**, 0 Liberate and 0 all-options transaction failures.
- Depleted-site treasury exploit was substantially reduced: first-seed v1 recorded 40 visible sacks including 34 of one holding, while this same-seed v3 recorded **10 total sacks**, distributed across more sites. Do not treat two differently evolving worlds as identical histories; compare the concrete repeated-depleted-site mechanism.
- Sack ledger remained balanced at **-609 defender / +609 attacker emeralds**; decision-recorded treasury deltas had no violations and the old same-attacker immediate-resack detector reported zero problems.
- The **cross-attacker loophole remained**: two holdings were sacked by different attacking kingdoms 1.30 and 3.37 cycles after the previous sack, both inside the intended six-cycle recovery period. This is the direct regression target of iteration 4.
- Military/economic simulation remained live. This is not yet an accepted phase and does not prove v4 correct.

