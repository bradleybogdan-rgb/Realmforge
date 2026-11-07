# Realmforge five-run verified comparison — November 7, 2026

**Evidence status:** 5/5 real NeoForge runs verified as complete, 360/360 economic cycles each, 64,800 movement steps each, 363 snapshots each, 8 initial kingdoms each, and clean server shutdown. All three paired starts have equal recomputed initial-state fingerprints. The preserved artifacts include `test-result.json`, native `PERFORMANCE_REPORT.json`, `OUTCOME_SCORECARD.json`, `INITIAL_STATE_FINGERPRINT.json`, and `EVENT_TIMELINE.jsonl`. This is a report about actual archived Minecraft runs, not synthetic simulation.

| Run | GitHub Actions | Wars | Conquests | Holds constructed | Infrastructure investments | Latest claimed holdings* | Ending emeralds, total | Occupation detachment reviews |
|---|---|---:|---:|---:|---:|---:|---:|---:|
| Candidate 02 / 583579 | [42342572162](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/42342572162) | 30 | 49 | 13 | 65 | 42 | 2,424 | 54 |
| Candidate 02 / 713317 | [42342566202](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/42342566202) | 6 | 11 | 31 | 140 | 45 | 8,277 | 13 |
| Candidate 02 / 713317 repeat | [42342615356](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/42342615356) | 7 | 22 | 21 | 107 | 38 | 5,769 | 28 |
| K3 / 583579 | [42342574573](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/42342574573) | 19 | 29 | 9 | 49 | 30 | 3,080 | 31 |
| K3 / 713317 | [42342569159](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/42342569159) | 39 | 87 | 22 | 105 | 54 | 1,894 | 95 |

*Latest claimed holdings = sum of `OUTCOME_SCORECARD.json` per-kingdom `latest_claimed_holdings` fields. This field should be independently verified against direct territory snapshots before treating it as the definitive unique-world territory count.

## Matched-start differences

- At seed **583579**, K3 versus Candidate 02: conquests **−20**, war declarations **−11**, infrastructure investments **−16**, latest claimed holdings **−12**, ending treasury **+656** emeralds.
- At seed **713317**, K3 versus Candidate 02: conquests **+76**, war declarations **+33**, infrastructure investments **−35**, latest claimed holdings **+9**, ending treasury **−6,383** emeralds.
- Repeating the **exact Candidate 02 source at seed 713317**, with the same authentic eight-kingdom starting-state fingerprint, changed conquests **11 → 22**, construction completions **31 → 21**, and treasury **8,277 → 5,769**. Non-deterministic play materially affects final outcomes.

## Engineering findings

1. **The no-expansion/no-war freeze is not present in these five 360-cycle observations.** There were genuine conquest and construction events. This does not establish 1,000-cycle stability or prove every kingdom remains viable.
2. **There is no supported overall winner.** K3 shows both much lower and much higher conquest across the two seeds; its military activity also varies strongly, while infrastructure investments decreased in both matched starts. Do not interpret conquest count alone as a positive gameplay change.
3. **Occupation garrison work is exercised, but the key protection signal is absent.** Original `OCCUPATION_DETACHMENT` evaluations appear in all five traces (54, 13, 28, 31 and 95 respectively). Yet the outcome probe records zero `RECENT_OCCUPATION_GARRISON_PROTECTED` *target uplift* reviews in all five. This does not mean no soldiers were stationed. It warrants tracing occupied holdings' roster and target levels across the capture cycle and after the three-cycle occupation window.
4. The probe flags **zero suspected same-target re-declaration churn** using its strict repeat/follow-up heuristic; this is not proof of no other inefficiency. One K3 run ended with one empty treasury; other runs had zero.
5. The change from Candidate 02 gameplay commit `e33c5e4a330ccc6fc68f1bdfcab3be3ec74f60c5` to K3 `b6ce325aba8cb4039ba0e3684b1fbc66627ae832` is seven commits, affecting `NpcKingdomManager.java`, `NpcKingdomStability.java`, and a stability audit. The focus is occupation-garrison hysteresis and restoring normal rear-holding reviews after temporary occupation.

**Next verification:** targeted per-holding soldier/target series at conquest +3 to +12 cycles, repeated independent matched seeds, then 1,000-cycle survival, save/reload and player-visible scenarios. No gameplay changes or merges into `main` are justified by these results alone.
