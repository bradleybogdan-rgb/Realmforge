# Realmforge 1.6.3 Recovery B — five 1,000-cycle real-Minecraft simulations

**Status:** all five runs completed, all five GitHub Actions matrix jobs succeeded, but **NOT a universal deadlock-proof signoff**.

- Source SHA: `f413e768aeb687d4984e3e6e1a3833575e612769` (recovery Variant B; 1.6.3 experimental; NOT `main`).
- Harness: `testing/recovery-163-five-seeds`; Actions run [42315721401](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/42315721401).
- NeoForge dedicated Minecraft 1.21.1 server, real `NpcKingdomManager` fast-forward, 8 NPC kingdoms per seed, 1,000 strategic cycles per seed, complete server trace/kingdom snapshots. Distinct world seeds `424242`, `901191`, `713317`, `119933`, `583579`.
- These are actual server simulations, not an algebraic economic-only model. The five runs do **not** by themselves validate every rare late-game, player-owned or siege-locked state.

## Kingdom survival and economics

| Seed | Final kingdoms with zero emeralds | Kingdoms that touched zero | Longest continuous zero-cash streak | Richest final kingdom treasury |
|---|---:|---:|---:|---:|
| 424242 | 0/8 | 2 | 2 cycles | 11,808 |
| 901191 | 0/8 | 1 | 1 cycle | 12,703 |
| 713317 | 0/8 | 3 | 1 cycle | 440 |
| 119933 | 0/8 | 2 | **84 cycles** | **339,356** |
| 583579 | 0/8 | 2 | 2 cycles | 13,645 |
| **Total** | **0/40** | **10/40** | **84** | **339,356** |

All 40 final treasuries are positive. This is a substantial improvement over the five-of-eight bankrupt kingdoms in the previous November 6, 14:10 baseline. However, financial end-state alone is insufficient for the guaranteed-recovery claim.

### Specific findings to investigate

1. **Grukmar, seed 119933:** zero treasury for **84 consecutive cycles**, 249–332, during overwhelming military pressure. Its history repeatedly logs `ECONOMY Bankruptcy demobilization; projected income 0, upkeep 12; recruitment cooldown engaged`. It then loses four holdings at cycles 332–333 and returns to positive income (`+15/-4`); it ends with **977** treasury and `+23/-20` recent income/upkeep. This is a verified comeback, **not a terminal deadlock**, though wartime insolvency persisted much longer than ideal.
2. **Risk of future deficits:** four kingdoms finish with a negative latest simple revenue-minus-upkeep figure despite positive treasury: seed 424242 Aeloria **−16**, Ashenreach **−1**, Grukmar **−3**; seed 713317 Saharim **−1**, final treasury **102**. The `KINGDOM_CHANGE` timeline indicates none remained at zero at the end. Additional duration/recovery tests and all-charge budget forecasts are warranted.
3. **Potential runaway surplus:** seed 119933 Greenwarden ends with **339,356 emeralds** and recent income/upkeep `+4,078/−2,736` (1,342 recurring surplus); Khazrad ends with **41,404**, latest `+5,285/−3,185`. Their large holding footprints must be distinguished from a true income-accounting exploit. Do not rush into a global balance nerf without checking holdings, expenditure and conquest context.
4. **Peace feasibility:** Variant C (SHA `23b4fc31e086e93038187baadab4ff8cbf7dfb35`) changes `operationalOffensiveFeasible`: an absent/stale operational review no longer counts as positive evidence an offensive remains feasible. This is a targeted anti-stalemate correction. It is **not part of Variant B results**; compare matched seeds on C before promotion.

## Independent adversarial capital fixture

A separate actual-NeoForge **1,000-cycle** fixture run [42316906379](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/42316906379) completed successfully against the same Variant B code, seed 777777, with deliberately distressed starts. In its ending snapshot, **Khazrad** has 1,578 emeralds, recent `+320/-290`; **Ashenreach** 10,377, recent `+69/-55`; **Grukmar** 462, recent `+50/-49`, after **56 initial zero-treasury cycles**. The earlier 200-cycle fixture [42316179437](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/42316179437) independently confirmed Khazrad's actual Tier-III Fort III→II→I plus claim shrink and productive investment at cycles 112/156. The 1,000-cycle outcome shows recovery, not proof that every player-sensitive claim can legally be unwound.

## Next iteration launched

- **Variant C five-seed 1,000-cycle suite** triggered on [run 42319769870](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/42319769870), same five fixed world seeds, pinned source SHA `23b4fc31e086e93038187baadab4ff8cbf7dfb35`. Pending evidence; **do not report C as passed until all matrix jobs and traces are verified**.
- Durable historical evidence promotion for all five complete B traces triggered in [run 42319757584](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/42319757584) using exact baseline source SHA, expected private prerelease tag `archive-realmforge-163b-5x1000-20261106`. Pending completion; the GitHub Actions original artifacts are still accessible for 30 days.
- Full kingdom end-state CSV was generated from JSONL histories and snapshots: `Realmforge_163B_5x1000_kingdom_outcomes.csv`. Examine both **terminal solvency** and **positive-return action utilization**, offensive/peace state, long zero-cash streaks, persistent budget drift, claim/fort physical integrity, and save/reload across variants.

**Release recommendation:** No promotion of 1.6.3 to `main` yet. Resolve long-war insolvency, ensure no uncontrolled portfolio oscillations, inspect dramatic wealth divergence, and wait for Variant C and adversarial ownership/siege cases.