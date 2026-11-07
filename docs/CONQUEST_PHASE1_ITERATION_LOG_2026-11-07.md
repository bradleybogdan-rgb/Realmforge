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
