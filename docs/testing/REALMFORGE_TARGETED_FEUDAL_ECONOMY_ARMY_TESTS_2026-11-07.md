# Realmforge — Feudal, treasury and military targeted real-server tests (2026-11-07)

**Scope:** Real NeoForge 1.21.1 dedicated-server strategic simulations, not Python-only model runs.
**Gameplay source pinned in every new run:** `b4e3673d38da11d1901bf7e05c306b911588b65e`.
**Isolation:** New `testing/realmforge-20261107-*` branches; no merge or release, stable K3 `main` untouched. The CI harness validates the exact gameplay SHA and captures actual server event timelines, performance, treasury reconciliation and saved kingdom graph.

## Verified outcomes

| Question | Real run | Observation |
| --- | --- | --- |
| Two kingdoms target the same final capital | [120-cycle contention](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/42403312478) | **Passed**, four total successful capital submissions; Saharim submitted Khazrad in cycle 5, and no subject submitted twice. All capital-transfer flags false. The direct two-conqueror *same-tick* collision was **not** forced; absence of duplicate outcomes is not proof that race was exercised. Four negotiated independence events occurred later; the final saved graph had no subjects. No event-level feudal warnings or treasury reconciliation differences. |
| Overlord protects a vassal | [65-cycle protection](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/42403314748) | **Passed**, three `VASSAL_PROTECTION_CALL` events, all with `joinedWar=true`. Khazrad defended Saharim against Eastfold on the first strategic cycle. Subject UUID graph valid; no treasury reconciliation discrepancies. |
| Vassal protects overlord | Same protection run | **Feature gap:** Grukmar initially remained in peacetime while its overlord Greenwarden was at war with Aeloria. Inspection of `NpcKingdomManager.vassalProtectionCycle` (roughly lines 2805–2838 of pinned source) confirms the implemented call goes **liege → subject** only. An obligation in the reverse direction is not currently explicitly implemented; do not confuse this with the working liege protection. |
| Poorly developed 32-hold kingdoms recover after bankruptcy | [160-cycle bare 256-holding stress](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/42403317086) | **Simulation passed, economic recovery failed**. Every one of eight 5,000-emerald treasuries reached zero by cycle 42 (first at cycle 9) and remained at zero through cycle 160. There were 12 demobilizations, one infrastructure investment, zero unexplained treasury deltas, and no recorded recovery. This artificial fixture places 32 empty holdings per kingdom; it does *not* show ordinary emerging kingdoms always fail. |

The large-holding fixture is structurally unproductive: `rawHoldingIncome` counts actual infrastructure output plus six baseline civilian income, whereas `administrativeUpkeep` scales with claimed holdings. Negative net income at cycle 1 was recorded in actual kingdom decision histories. Thus this is principally a **structural-deficit and bankruptcy-behaviour risk**, not evidence of emeralds being lost or created outside the ledger.

## Additional controlled runs

- [60-cycle 24-company military load](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/42403319764) — **PASSED**. 96 productive holdings, 2 wars, 24 initial companies, 527.47 s wall, 230.53 s measured server-thread CPU, 148.19 s virtual movement, 57.65 s strategic orders, 28.24 s military assist/withdrawal; 25 territorial conquests, 237 mobilizations.
- [60-cycle 16-company matched military control](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/42403598212) — **PASSED**, same gameplay SHA, seed, holdings, funding and wars; 417.26 s wall, 113.59 s server-thread CPU, 63.48 s movement, 26.75 s strategic orders, 11.72 s assist/withdrawal; 22 conquests, 167 mobilizations. Starting 50% more companies correlated with +26.4% wall time and roughly 2x CPU time, but divergent downstream AI mobilizations/conquests limit direct scaling inference.
- [80-cycle productive zero-treasury control](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/42403871871) — **PASSED**. Eight kingdoms each began at exactly zero money with 12 actual developed holdings. All eight had positive treasury by cycle 80 (245–10,611 emeralds), with no unexplained treasury transactions. Earliest positive recoveries appeared at cycle 1, with the last at cycle 46. This explicitly demonstrates that the economic engine CAN recover from zero when recurring production is viable; the 32-bare-hold insolvency is a structural negative-surplus problem rather than a universal zero-balance deadlock.

### Feudal scorecard warning audit

The productive-recovery run's legacy `OUTCOME_SCORECARD.json` generated **63 event-integrity warnings**, despite the real saved UUID feudal graph passing with **zero persistent-state warnings**, conserved tribute and balanced treasury. Examining the exact event chronology established that Mournhollow negotiated lawful independence from Ashenreach, was re-submitted, negotiated independence again and was then vassalized by Aeloria. The legacy scorecard treated all repeat submissions as illegal and compared *earlier* tribute against the *last* observed overlord. This creates false positives (roughly two repeat-submission flags plus 61 historical wrong-liege flags), not proof of an in-game double-submission bug.

The event-order-aware diagnostic fix and synthetic unit regression tests are isolated on `testing/realmforge-20261107-feudal-event-order-v1`; the [identical pinned 80-cycle real-server replay](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/42405091606) must explicitly assert `feudal_integrity_warnings == 0` while preserving tribute-mismatch checks. **Replay verification was pending when this documentation entry was written.** These changes only affect CI instrumentation, not gameplay.

All tests also emitted a single nonfatal flat-world test-harness startup log message: `No key layers in MapLike[{}]`. This should not be summarized as "zero server log errors", though no gameplay crash or treasury discrepancy occurred.

## Future experiments / design candidates (not implemented)

1. Add a CI-only deterministic **two armies resolving the same capital in one virtual tick** collision fixture and verify only one lawful subject/liege outcome and no repeated treasury debit. The present probabilistic contested-capital scenario did not force such a collision.
2. Decide whether to introduce **subject-to-liege defensive obligations**. If implemented, use existing lawful diplomacy with finite cooldowns, mutual-war and truce checks, and **zero minted soldiers, money or territorial transfers**; do not propagate offensive wars by default.
3. Develop non-minting **bankruptcy adaptation**, e.g. safe expense reductions, realistic infrastructure-dependent recovery and controlled frontier consolidation. Validate against naturally generated overextended kingdoms rather than only CI-manufactured 32 empty claims.
4. Keep **matched real-server military profiler pairs** to distinguish company-count cost from economic conditions and actual fighting. Avoid equating success flags or raw wall time from unmatched source SHAs with performance conclusions.

**Limitations:** Headless CI does not verify client LOD, map, UI, pathfinding visuals or mouse-driven conquest. Test fixtures can be harsher or more convenient than organically developed kingdoms. All observed metrics above refer to downloaded server artifacts, not imagined game events.

_This document is intentionally on a development branch; no Notion write, stable-main edit, gameplay update, deployment or release was performed._
