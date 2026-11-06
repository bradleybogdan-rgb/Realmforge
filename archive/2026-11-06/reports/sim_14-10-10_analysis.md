# Realmforge — November 6, 2026, 14:10, 1,000-cycle review

**Input:** `2026-11-06_14-10-10_98d7cc23.rar` (37 MB RAR5). **Study:** entire 77,493-entry event timeline, eight kingdoms' saved states at startup, selected intermediate snapshots, and the final serialized state, plus comparison to the delivered 1.6.2 stabilization source. The archive contains 1,003 snapshots, but not every snapshot was individually decoded for this review. Counts below deduplicate mirrored/categorized history entries.

## Outcome

- 1,000 strategic cycles complete; 180,000 virtual movement steps; no simulation termination error.
- Eight kingdoms start with 500 emeralds each (4,000 total). **Final combined treasury is 1,361**.
- **Five of eight** kingdoms finish on zero emeralds, and remain continuously at zero from the following cycles onward: Khazrad **235**, Ashenreach **267**, Aeloria **306**, Saharim **464**, and Grukmar **730**.
- Holdings grow from **8 to 17**. There are **nine construction starts, all nine completed** (first completed at cycle 44, last at cycle 1,000).
- **60 separate war declarations** (first cycle 66, last 723) and **53 recorded holding captures** (first cycle 157, last 707). Captures concentrate on seven holdings; 45 of 53 involve Ancientredoubt (17), Stormwardcanyon (15), or Garrisoncliff (13).
- At cycle 1,000, **five field regiments / 42 soldiers** and **59 garrison soldiers** remain, concentrated in financially surviving kingdoms (plus Khazrad's eight garrison soldiers).

| Kingdom | Final treasury | Final holdings | Final field soldiers | Final garrison soldiers | First cycle with zero treasury |
|---|---:|---:|---:|---:|---:|
| Saharim | 0 | 1 | 0 | 0 | 464 |
| Greenwarden | 455 | 2 | 20 | 17 | — |
| Eastfold | 447 | 3 | 10 | 24 | — |
| Grukmar | 0 | 3 | 0 | 0 | 730 |
| Khazrad | 0 | 1 | 0 | 8 | 235 |
| Aeloria | 0 | 4 | 0 | 0 | 306 |
| Mournhollow | 459 | 2 | 12 | 10 | — |
| Ashenreach | 0 | 1 | 0 | 0 | 267 |

The three financially surviving kingdoms report late-cycle operating surpluses in their ledger histories: Greenwarden +10 (67 income / 57 upkeep), Eastfold +6 after the newest investment (86 / 80), Mournhollow +19 (74 / 55).

## Critical verified source bug: emergency demolition inverts its forecast

In the 1.6.2 `NpcKingdomManager.java`, `projectedInfrastructureNet(state,k,t,old,null)` returns **future net revenue minus current net revenue**. A positive number is a saving from demolition. However, `trimUnsustainableInfrastructure` currently uses:

```java
int delta=-projectedInfrastructureNet(state,k,t,b,null);
```

That minus sign reverses the evaluation. The JVM test using the actual `InfrastructureBalanceProjection` and `InfrastructureAdaptationMath` classes reproduced:

| Demolition | True recurring-surplus delta | Passed as “savings” | Emergency predicate |
|---|---:|---:|---|
| Tier-I Farm, +10 revenue and -4 maintenance | -6 | +6 | Accepts removal |
| Tier-I Barracks, zero revenue and -4 maintenance | +4 | -4 | Rejects removal |

This produces the exact opposite of rational austerity. The simulation contains striking real examples:
- **Ashenreach**, cycles **253–254**: emergency demolition of Farms and Market. Final capital holds only Barracks; treasury 0 from cycle 267 onward.
- **Khazrad**, cycle **211**: demolition of Market, soon after replacing productive Farms with Fort at cycle 197. Treasury 0 from cycle 235 onward.
- **Aeloria**, cycle **299**: demolition of Municipal Bazaar II, after replacing productive Farms with Fort at cycle 169. Treasury 0 from cycle 306 onward.
- **Saharim**, cycle **448**: demolition of Market after replacing Farms with Barracks at cycle 433. Treasury 0 from cycle 464 onward.
- **Grukmar**, cycle **720**: demolition of Municipal Bazaar II following repeated Farm/Barracks switching. Treasury 0 from cycle 730 onward.

**Immediate fix:** change to `int delta=projectedInfrastructureNet(...)`; add regression tests confirming productive buildings are not sacrificed merely because their gross maintenance is positive, and that deleting an unnecessary Barracks yields positive savings.

## Related coordination problems

1. **War exceptions can undermine long-term solvency.** A holding infrastructure replacement uses `underAttack || atWar` to relax the `KingdomBudgetPolicy.replace` financial guard; ordinary distant wars can therefore justify swapping profitable Farms for military buildings. Logged replacement examples include Saharim's Farms → Barracks at cycle 433 (net -8), Khazrad's Farms → Fort at 197 (net -10), Aeloria's Farms → Fort at 169 (net -12), and Grukmar's Farms → Barracks at 423/602/690 (net -10 each). These are real military/economic tradeoffs, but the broad wartime exception can make them self-defeating. Narrow exceptions to imminent local defense, enforce a defensive spending ceiling, and require real strategic need.
2. **Oscillating infrastructure.** Grukmar alternates its capital between Farms and Barracks at cycles 580, 602, 661, and 690, repeatedly paying 200 emeralds and sacrificing growth/cashflow. The existing 20-cycle rebuild cooldown does not prevent re-rotation once it expires. Use longer commitment/hysteresis and compare long-term value against the costs of switching.
3. **Insolvency deadlock and reporting.** Once treasury is 0 and recurrent expenses exceed income, the economic cycle returns early after demolition/demobilization. If those steps do not restore surplus, no funded project can proceed. `demobilize` is repeatedly invoked even when no field regiments remain; Grukmar logs projected income 0/upkeep 6 despite a reported national budget of 40 income/61 obligations because the message uses the *residual military sub-budget*, not the complete national budget. Improve diagnosis and avoid repeating unproductive austerity actions.
4. **Large holding portfolios can become structurally unprofitable.** At the time of the supplied screenshot, Grukmar owns three holdings with 40 income, 61 recurring expenses, including 23 administration. An added +12 capital payment would still leave a -9/cycle deficit, so capital income is not a complete substitute for correcting financial decisions.
5. **War/capture churn.** 45/53 captures affect the same three holdings. Some repeatedly change hands within a handful of cycles. Investigate post-capture consolidation and protection before interpreting high capture counts as healthy territorial dynamism.

## Recommendation and validation order

1. **Fix the emergency demolition sign first;** test the exact Farm/Barracks example and full maintenance/administration/trade deltas.
2. **Constrain war spending** and require justified local threat for emergency nonproductive replacement; audit the sovereign financial forecast after purchase.
3. **Repair the recovery loop** so it can exit permanent zero treasury and has credible initial productive investment without unlimited grants. Evaluate modest capital income after correcting the bug, rather than using a blanket subsidy to mask it.
4. **Prevent repeated Farm/Barracks switching** by durable commitment and transparent cost/benefit valuation.
5. **Review military and capture churn** once economies can sustain fighting; do not rewrite the battlefield system based on economic exhaustion.

**Testing standard:** rerun a controlled seed or comparable world, then multiple 1,000-cycle seeds; track successful founding, net budget by category, demolition net delta before/after, war spending, troop transfers, territorial ownership changes, treasury recovery, and performance. Source-level tests do not establish Minecraft behavior. No mod files have been altered in this review.