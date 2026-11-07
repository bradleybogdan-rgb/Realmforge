# Realmforge simulation development: gameplay-first acceptance contract

**Purpose:** reach a playable, believable, low-overhead kingdom simulation, not maximize simulation complexity or chase perfect AI. These are proposed engineering gates for experimental branches; they do not change the mod's intended design.

## Every experiment must answer five questions

1. **What player-visible consequence does this behavior produce?** Example: a war changes a claim owner, a garrison's strength, local security, diplomacy, map information, a player choice, or available resources.
2. **What gameplay action can the player take in response?** Direct action, diplomatic interaction, economic support, military deployment, or strategically meaningful observation. A hidden detail can still matter if it materially changes the world.
3. **What is the simplest implementation that produces that consequence?** Prefer existing systems and explicit decisions over additional hidden bookkeeping.
4. **What real NeoForge evidence would prove failure or improvement?** Identify events, states, budgets, and a minimum observation window before launching.
5. **What is the rollback condition?** Preserve known-good baselines, isolate changes, and reject regressions in meaningful conquest, economy, troop behavior, or server cost.

## Probe families

| Family | Evidence captured | Why a player cares | Stop condition |
| --- | --- | --- | --- |
| War/peace churn | Pair, objective, war end/restart, roster recruitment/demobilization, treasury, holdings | Wars should produce believable consequences rather than waste troops | Repeated same-pair no-objective peace followed by renewed war without meaningful changed circumstances |
| Economic recovery | Treasury, income, upkeep, viable construction, affordable demobilization, rejected decisions | Kingdoms must recover, decline, or make tradeoffs players can exploit or support | Prolonged inactivity **with** an affordable, legal, beneficial option that AI repeatedly ignores |
| Territorial agency | Claim additions/losses, successful attacks, failed target selection, objective reachability | Borders and military choices must visibly matter | Available conquerable target repeatedly ignored or selected without executable campaign |
| Military agency | Orders, positions, target proximity, company roster, combat outcome, siege/hold ownership | Armies should move and fight for reasons the player can see | Units remain stuck or repeat nonproductive orders despite safe alternatives |
| Diplomacy | Relations, treaties, peace terms, action costs, subsequent war decisions | Alliances and hostility should change available strategies | Repeated expensive actions that cannot change the target's response |
| Performance | Cycle wall time, CPU, event volume, snapshot size, physical server behavior | Simulation must not harm playable Minecraft | Runtime or memory regression against known-good build, measured on comparable hardware |

Do **not** flag every kingdom that loses territory or stays poor as deadlocked. Real decline is acceptable. The bug is inability to pursue viable alternatives, irrational repeated spending, contradictory orders, or failure to translate strategic decisions into gameplay consequences.

## Iteration protocol

1. Preserve the last known playable baseline and pin the exact source SHA.
2. Reproduce a specific problem using the shortest real-game window that captures it, preferably a forced fixture for a deterministic code path.
3. Add a probe that captures the *reason* for the decision, not just the symptom. Use the original Java recorder; the Python monitor only reads the recorder and controls CI.
4. Patch the smallest coherent source branch. Run static audit, focused real NeoForge regression, then an adaptive run. Keep independent hypotheses on separate branches.
5. Compare to a pinned baseline using comparable starting conditions; a shared numeric seed alone does **not** guarantee identical eight-kingdom starting politics.
6. If the new build improves the intended behavior without introducing unacceptable regressions, integrate into a **candidate integration branch**, not `main`.
7. Only after the candidate survives full-horizon multi-seed validation, player-facing scenario checks, and performance review, present it to the user as a **proposed new baseline**. Do not merge `main` without approval.

## Exit criteria for a baseline candidate

- No known reproducible hard deadlocks where viable strategic choices exist.
- Wars, conquests, losses, economic changes, and diplomacy create observable or consequential changes in gameplay.
- Player kingdoms have appropriate interaction parity with NPC kingdom systems where supported.
- AI can make mistakes and suffer setbacks; it must not repeatedly burn resources in logically impossible loops.
- Long-horizon tests show varied believable outcomes rather than identical scripted successes; record failure cases and variance.
- No significant server performance or save-state regressions relative to the previous playable baseline.
- Existing enjoyable gameplay and troop/claim systems are preserved unless evidence justifies changing them.

**Stop iterating when these criteria are met well enough for a playable baseline.** Further refinement belongs in later feature work, not an endless optimization loop.
