# Realmforge 1.6.3 — Before-code-change feasibility and contradiction tests

**Decision: CONDITIONAL / NOT APPROVED AS-IS.** The proposed coordinated recovery policy substantially improves economic and wartime outcomes in isolated source-linked models, but **a protected fortified capital still becomes permanently insolvent**, and territorial contraction is more aggressive than we should accept without real-game safety checks. Do not claim that the economic-deadlock guarantee is proven.

## Provenance and scope

- Baseline: `Realmforge_1.6.2_Stabilization_Source_2026-11-06.zip`, SHA-256 `8e0cdfc2877648d63b1825a4e86b9b2a382f6f71ac54a609a38fa24dc5175cf3`.
- Compiler/runtime: OpenJDK 21.0.12, Java 21.
- `CoherenceSequenceProbe.java` compiles with six **unchanged production Java classes** from that source: `HoldingInfrastructure`, `NpcKingdomStability`, `InfrastructureBalanceProjection`, `InfrastructureAdaptationMath`, `EconomicRecoveryPolicy`, `KingdomBudgetPolicy`. It also uses the previous economic fixture helper (`RecoveryScenarioTest.java`). No mod source was changed.
- Actual, verified production rules include: Farm/Market Tier I = +10 gross and 4 upkeep; Barracks/Fort Tier I = 4 upkeep; building cost = 200 emeralds + 5 Growth Points; `NpcKingdomStability.administration` currently caps cost at 60% of income; `KingdomBudgetPolicy.replace(threatened=true,...)` skips most recurring-solvency checks; `NpcKingdomManager` currently passes `underAttack || atWar` as the infrastructure investment's threatened flag; emergency demolition reverses its net change via `-projectedInfrastructureNet`.
- **Modeled, not yet implemented:** capital income (+6/+8/+10), admin cap 40%, protective recovery priority, 12-cycle wartime budget forecast, 40-cycle peacetime reversal buffer, financial demobilization, conditional territorial contraction and hypothetical safe building removal. A 10-soldier regiment was priced at 50 emeralds (source soldier cost 5); modeled upkeep uses the source's unmodified basic company-count/soldier-count formula, but does **not** simulate actual regiment combat, movements, veterans, garrison assignments or siege dynamics.
- Experimental war phases: economic cycles 30–55, 82–104 and 170–188, with a small number of explicit local threat windows and campaign starts. These are scenario inputs, not wars declared by the production AI. The baseline comparison also uses a deliberately aggressive project-selection schedule to stress real source budget gates; it is **not** a replay of the full `NpcKingdomManager` or a reproduction of the November 6 RAR.
- Production player parity, real-world claims, restricted demolition, loaded chunks, treaty diplomacy, trade route accounting, edicts, tiered infrastructure in randomized cases, and save/load were **not** executed. Random fixtures contain only Tier I buildings, although separate high-tier-capital fixtures were tested.

## Targeted 120-cycle results

| Scenario | Baseline decision simulation | Trial coordinated +6/cycle, 40% admin model | Finding |
|---|---|---|---|
| Bankrupt capital, zero money, Barracks + Fort | Final cash 0, net **−8** | Cash **776**, net **+8**; rebuilt Farm; one funded 10-soldier regiment | A viable self-funded recovery path exists *if* infrastructure can be removed safely. |
| Three holdings, zero money, early productive and military mix | Cash 0, net **−21** | Cash **438**, net **+10**; five demolitions, one field stand-down, no territory lost | Can recover by shedding costs and building productive capacity. |
| Wealthy capital, one company, Farm/Market/Fort, three scripted wars | Cash **0**, net **−16**, two rapid reversed swaps by cycle 120 | Cash **1,424**, net **+14**, no rapid reversed swaps by cycle 120 | Coordinated budgeting and better recovery avoids the tested wartime spiral. |
| Eight empty holdings, zero money | Cash 0, net **−21** | Cash **107**, net **+5**, **six noncapital holdings surrendered** | A capital stipend cannot overcome unfinanceable territory overhead without contraction or an alternative mechanism. |
| Mature capital with three Tier III nonproductive buildings | Cash 0, net **−141** | Cash **768**, net **+8**, after permitted demolitions | The pure finances can recover if all those buildings are removable. |
| Mature capital with Tier III Barracks/Fort designated non-removable | Cash 0, net **−141** | **FAILED: cash 0, net −88** despite removal of the third building | **A hard protected-fortification deadlock remains** without lawful dismantling, resizing, or operating-cost suspension. |

At 300 cycles, the scripted war portfolio that ended baseline at cash 0/net −16 finishes the coordinated trial at **cash 2,448/net +6**, with 3 total modeled field hires, 2 safe stand-downs, and no *rapid* infrastructure reversals. This does not prove tactics or war decisions would be similarly good.

## Randomized 1,000-cycle stress model

For **1,000 deterministically generated starting states** per capital setting, run 1,000 modeled cycles each, with 1–8 holdings, 0–599 starting emeralds, 0–3 Tier I structures/holding, no hostile physical restrictions, an assumed ability to relinquish unoccupied noncapital holdings, and a simplified economic decision policy.

| Capital floor (test only) | States ending zero cash | States ending net ≤ 0 | States relinquishing ≥ 1 holding | Total holdings relinquished | States with at least two Farm/Barracks swaps |
|---|---:|---:|---:|---:|---:|
| +6 | **0/1,000** | **0/1,000** | **540** | **1,313** | **97** |
| +8 | **0/1,000** | **0/1,000** | **425** | **910** | **248** |
| +10 | **0/1,000** | **0/1,000** | **333** | **635** | **367** |

**Interpretation:** A simple coordinated system **can** avoid the modeled financial terminal states, but the needed contraction rate is substantial in deliberately distressed worlds, and more income can encourage repeated (sometimes campaign-driven) military infrastructure transitions. The swap count is a conservative warning indicator, not proof that every switch is wasteful: the modeled war schedule includes genuine renewed threats. These results are *not* evidence that the production NPC AI has been fixed.

## New source-level blocker discovered

- `NpcKingdomManager.safeInfrastructureRemoval` denies removing a Fort when the holding is larger than 3×3, and prevents removal of infrastructure if occupied garrison capacity would be violated.
- `ClaimEvents.resizeNpcHolding` only accepts sizes 4–12, and `canResizeHolding` rejects `nextSize <= target.sizeChunks`. **The existing claim resize path cannot shrink an oversized capital** as part of financial retreat. Its safety cannot be assumed.
- The protected-capital negative fixture correctly stayed bankrupt at −88 after 120 cycles despite a +6 capital payment. That defeats any assertion that a surviving capital automatically always recovers.

## Revised implementation plan **before** touching the game source

1. **Fix correctness first:** remove the wrong demolition negation and test full national net before/after with administration, trade, edicts and garrison capacity. Avoid using an approximate independent budget for actions.
2. **Single financial priority, not a new large AI stack:** retain the existing strategy, but require all optional infrastructure, recruitment, garrison, and military purchases to pass one 12-cycle whole-kingdom forecast. A *concrete* campaign can accept a temporary funded deficit; a generic `atWar=true` cannot waive the budget check. Track deliberate wartime commitments to avoid flip-flops after every review.
3. **Recovery floor:** trial +6 capital income, available to both player and NPC capitals, not 6 per holding. Evaluate also +8 to see if +6 forces too much contraction. Do not roll it into infrastructure gross revenue/admin calculation. Adjust the administrative low-income cap only after verifying actual net effects; the 40% test variant changes the empire economy materially.
4. **Safe final unwind:** while not under active local attack, stop optional spending, demobilize idle regiments and safe garrisons, cancel optional commitments, remove the *actual* net-costliest nonproductive infrastructure, and fund a Farm or Market. For protected fortifications and garrison capacity, choose and test **either** supported downgrade/unwind operations **or** a minimal dormant maintenance state that also disables benefits. Avoid free defenses. If neither is legal, record the reason and do not claim universal recovery.
5. **Territorial contraction only as a genuine last resort**, not a blind automatic response: compare full after-minus-before budget, check existing NPC claim ownership, active siege, garrisons, player claims, villages, military objectives and border consequences. Do not erase structures or invent refunds. The high rate in stress fixtures means this needs dedicated balance validation before integration.
6. **Antioscillation** via demonstrated value: a new project must justify its full cost and projected operating effects; wartime spending requires a real need; postwar reversal requires its own payoff and stability period. Genuine immediate defense can override, but record the exception. Then test many war/peace cycles so repeated changes are not mistaken for intelligent adaptation.
7. **Regression gate:** no irreversible 0-cash capitals if physically safe to recover; explicit blocked-state reporting when enemy action prevents recovery; no maintenance/benefit leakage; no income double-counting; player parity; serializable save/load; multi-seed 1,000+ cycle real/headless production-code simulations; measure not just terminal wealth but conquests, troop transfers, diplomacy, retreats and performance.

### Status

**This is a pre-update test and proposal, not a new mod release.** The test harness's three million-plus transaction assertions and deterministic seeded runs validate the **prototype mechanics under its assumptions only**. Full Minecraft compilation of proposed modifications, in-world runtime, and 1,000-cycle production-code tests have not occurred.