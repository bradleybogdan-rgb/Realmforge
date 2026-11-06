# Realmforge — November 6, 2026 (09:53) 1,000-cycle simulation review

**Archive:** `2026-11-06_09-53-55_0a82c485.rar`  
**Build:** reported by user as the latest consolidated, hero-audit-fixed Realmforge build (source basis `Realmforge_Consolidated_Recovery_Hero_Audit_Fix_2026-11-06.zip`); the simulation archive itself does not independently identify the running JAR's cryptographic hash.  
**Method:** decoded complete 37,886-record `EVENT_TIMELINE.jsonl`, inspected `PERFORMANCE_REPORT.json` and representative serialized kingdom snapshots (initial, selected middle intervals, and final). Compared with earlier November 4 and November 6 simulations and inspected corresponding current Java code. Whole-snapshot NBT parsing was sampled; do not mistake this for independent verification of every soldier NBT entry at every cycle.

## Executive verdict

Economic bootstrap **partly fixed**: all eight kingdoms invest; pending physical towers do not prevent virtual development. However, only 2/8 retain any money and none founds territory or enters combat. There are exactly **8 holdings** from start to finish, **zero wars**, **zero captures**, **zero battles** and **zero treaties**. Combined treasury falls from **4,000** to **475** emeralds by around cycle 458, then stays flat through cycle 1,000. Six kingdoms have zero treasury. One regiment of 10 appears briefly (Khazrad, cycles 398–458), then disbands. Final garrison soldiers: **7**, all Khazrad. Final Growth Points total: **21,509**, unused.

Previous adaptive build (08:16): zero infrastructure development for five pending capitals, just two build events overall, zero treasury by cycle 121. Current build has **20 successful building purchases, one replacement, and one trade route lasting cycles 87–421**. This is real progress, not yet the successful war/diplomacy simulation from November 4.

## Timeline milestones

| Cycle | What happens |
|---:|---|
| 0 | Eight kingdoms, eight capitals (three initially marked pending), 500 emeralds apiece, no buildings or soldiers |
| 3 | Saharim builds a Workshop (net **−4/cycle**); Khazrad a Market (+2); Aeloria Farms (+1); Ashenreach Barracks (−4) |
| 12–15 | All kingdoms obtain at least one infrastructure building; four more productive investments are made; Saharim and Ashenreach add Farms |
| 23–29 | Territorial pressure repeatedly drives selected bilateral relations down by 15 per cycle, reaching −100 without an army |
| 33 | Ashenreach becomes bankrupt, despite its farm investment |
| 41 | Saharim becomes bankrupt after its Workshop + Farms portfolio generates net −2/cycle |
| 87 | Eastfold and Khazrad open the single trade route, each paying 100 to establish it; 3/cycle reported upkeep |
| 88–91 | Khazrad hires 10 garrison troops; from cycle 118, recurring financial downsizing/re-recruitment begins |
| 122–142 | Mournhollow builds a Workshop then Market; Aeloria Barracks; Greenwarden Barracks; Eastfold Fort then Market |
| 181–236 | Grukmar buys Roads then Farms; Khazrad buys Roads then Farms; both fill their three slots |
| 197–210 | Aeloria, Greenwarden and Grukmar become bankrupt, despite completed infrastructure |
| 341 | Eastfold replaces its Market with Intelligence, paying 200; recorded **netIncomeDelta −6** and tradePercent −3 despite a positive decision score 4.4 |
| 398 | Khazrad hires a 10-soldier field regiment for 50, the only observed field-regiment creation |
| 421 | Eastfold becomes bankrupt; its longstanding trade route with Khazrad closes because it is no longer viable |
| 458 | Khazrad disbands its only field regiment, receives 45-emerald refund; final active field strength becomes zero |
| 500–1,000 | Six states at treasury zero; Khazrad 379 and Mournhollow 96; no net treasury movement, new holdings, soldiers, combat or diplomacy |

## Treasury series

| Cycle | Combined treasury |
|---:|---:|
| 0 | 4,000 |
| 3 | 3,200 |
| 12 | 2,355 |
| 25 | 1,998 |
| 50 | 2,169 |
| 75 | 2,394 |
| 100 | 2,430 |
| 125 | 2,235 |
| 150 | 1,356 |
| 200 | 748 |
| 250 | 550 |
| 300 | 800 |
| 350 | 796 |
| 400 | 688 |
| 421 | 578 |
| 458 | 475 |
| 500 | 475 |
| 600 | 475 |
| 750 | 475 |
| 1000 | 475 |

The combined balance temporarily rebounds between cycles 20–121 because a few market/farm/trade economies earn positive net income. Subsequent spending on nonproductive infrastructure consumes this improvement.

## Kingdom outcome details

| Kingdom | First zero treasury | Final emeralds | Final infrastructure (Tier I) | Garrison | Capital still pending |
|---|---:|---:|---|---:|---:|
| Aeloria | 197 | 0 | FARMS I, BARRACKS I | 0 | 0 |
| Ashenreach | 33 | 0 | FARMS I, BARRACKS I | 0 | 1 |
| Eastfold | 421 | 0 | FARMS I, FORT I, INTELLIGENCE I | 0 | 0 |
| Greenwarden | 206 | 0 | FARMS I, BARRACKS I | 0 | 0 |
| Grukmar | 210 | 0 | FARMS I, MARKET I, ROADS I | 0 | 1 |
| Khazrad | Never | 379 | FARMS I, MARKET I, ROADS I | 7 | 0 |
| Mournhollow | Never | 96 | FARMS I, MARKET I, WORKSHOP I | 0 | 1 |
| Saharim | 41 | 0 | FARMS I, WORKSHOP I | 0 | 0 |

All final buildings are Tier I. None specialized to Tier II, so the higher-tier emergency demolition code cannot activate. The capital pending flags persist for **Grukmar, Mournhollow and Ashenreach**, but all three have successfully constructed virtual infrastructure despite this. This demonstrates the key virtual-economy fix functioning, while physical construction remains incomplete.

## Root-cause analysis — trace to source

### CRITICAL 1 — Infrastructure construction ignores budget sustainability before crisis

`NpcKingdomManager.java` `reviewInfrastructure` around lines **7158–7335** allows a prospective building with nonpositive `netRevenue` unless `net < -15` or recovery mode is active. Personality preferences can make the candidate score positive despite adding negative recurring cash flow. Specifically:

- Saharim builds a Workshop with **netIncomeDelta −4** on cycle 3, before any income-generating building, then runs out by cycle 41.
- Ashenreach builds Barracks with **−4** and becomes bankrupt cycle 33.
- Several other kingdoms repeat the pattern after first obtaining Farms/Market. The first eight investments consume 1,600 emeralds; negative-return military/utility buildings can still outrank genuine solvency.
- The simulation’s `INFRASTRUCTURE_INVESTMENT` history contains **20 builds and one replacement**; no Tier II or III completion.

**Design fix:** Require a funded, solvent post-purchase horizon for ordinary nonproductive infrastructure in peacetime. Preserve meaningful militarist exceptions only for real threats/war and dedicated funded reserves. Introduce portfolio planning that values the sustained *combination* of revenue buildings, rather than greedily rewarding one-shot scores.

### CRITICAL 2 — Bankruptcy is permanent for Tier-I portfolios

`InfrastructureAdaptationMath.shouldEmergencyDemolish` explicitly requires **`tier >= 2` and net savings ≥9**. A Tier-I Workshop, Barracks, Road or Fort adds about **4** upkeep, so it is categorically ineligible for austerity demolition. In `NpcKingdomManager.simulateDecision` around **7978–8010**, a zero-cash kingdom with expenses greater than income enters the insolvency branch and **returns before infrastructure review**. No one can purchase a new building with zero emeralds and the held infrastructure never changes.

Outcome: **4,898** insolvency-history events across six kingdoms, persistent Tier-I negative-net portfolios, no corrective action through cycle 1,000.

**Design fix:** Allow one guarded, no-refund **Tier-I** austerity demolition when it reduces a real peacetime deficit and preserves occupied defenses/structural requirements. Handle structural maintenance before the early bankruptcy return; re-run the balanced budget afterward. Prevent immediate repurchase of the harmful building via a per-holding/category cooldown plus a post-build cashflow check.

### CRITICAL 3 — Expansion is evaluated as an all-at-once 1,860-emerald project

`NpcKingdomManager.expansionInvestment` around **5140–5233** calculates **100 founding + 2×(200 Tier I + 680 Tier II) = 1,860** upfront for a new holding, even though the actual founding action only pays an initial portion and future infrastructure can be built over time. Its `ProductiveFrontierMath.justified` test requires that entire project to be bankrolled before permitting a productive founding. The 2,999 logged expansion checks found **zero worthwhile**; **1,742** rejected on financing/runway and **1,257** rejected for failing the full project/payback test. No kingdom had even 600 emeralds in this run. Additional immediate projected upkeep of roughly **46–47** is significant, but the root issue is the mismatch between full Tier-II project cost and early available resources.

**Design fix:** Evaluate phased settlement financing with an honest initial-funding test, real immediate upkeep and a positive viable follow-on build schedule. Do not grant free buildings, make founding universally profitable or remove the capital protection. Test that a funded but young kingdom can expand without being required to hold 1,860 emeralds on the founding date.

### HIGH 4 — Replacement can destroy a revenue-generating trade portfolio

On cycle 341, Eastfold pays **200** to replace Market with Intelligence. The event itself says **netIncomeDelta −6**, **tradePercent −3**, `personalityDelta=27`, and yet the planner accepts **score 4.4**. The current `projectedInfrastructureNet` includes holding income, administrative expense, garrison maintenance and upkeep, but not the future trade-route income effect of lost trade infrastructure; it uses only a coarse `tradePercent × partners × 0.42` score proxy. Eastfold later reaches zero treasury; the Eastfold–Khazrad trade route closes at cycle 421.

**Design fix:** Include the exact marginal trade-route cashflow and viability when assessing a replacement; veto worsening net in ordinary peacetime austerity, preserve charter/personality differentiation for *solvent* kingdoms, and add explicit cashflow acceptance tests for each removal.

### HIGH 5 — Garrison portfolio oscillation persists

Khazrad grows its garrison **0 → 3 → 6 → 9 → 10** over cycles 88–91, cuts from **10 → 7** at cycles 118, 143, 168 and 193, then recruits back to **10** at cycles 123, 148, 173 and 198. There is an additional 10→7 cut at cycle 237, with final seven soldiers. No garrison-to-regiment transfers occurred (`GARRISON_PORTFOLIO.rosterTransfers` summed to 0). The combination of financial stress and recruitment targets creates a timed spending loop despite restored strategic-coherence hysteresis.

**Design fix:** Add a stable per-holding downsizing recovery window, cost-aware cooldown and a projected-sustainable-income check before re-recruitment; always allow actual threatened-holding defense to override the peacetime wait.

### HIGH 6 — Bankruptcy produces diplomatic hostility without executable war

`NpcKingdomManager.evaluateExpansionPressure` around **5237–5315** treats **treasury <100** as confinement, increases expansionPressure until 90, and then imposes bilateral hostility **−15 per cycle** regardless of whether a mobile army can exist. In the simulation, Saharim and Ashenreach start diplomatic antagonism at cycle 23 despite having **0** companies; both reach −100 by cycle 29. There are **534 war readiness evaluations** (cycles 0–458); **none ready**, with missing relations thresholds or zero army a frequent blocker. The war system’s requirement for an actionable target is sensible; this grievance mechanic needs to respect operational reality.

**Design fix:** Distinguish economic frustration from territorial confinement and retain a real failed-placement signal. Only escalate territorial rivalry toward formal hostility when there is local land contention or a plausible field campaign. Do not force wars merely to generate events.

### SECONDARY 7 — No effective growth-to-economy pathway

The kingdoms finish with **21,509 Growth Points**, but cannot spend them on productive projects without cash. This is an intended two-resource economy becoming an inability to exit insolvency. A no-cost growth-to-emerald exchange would undermine planned trade/resource mechanics. Better to let them avoid economically destructive spending, dismantle truly unsustainable buildings, and save a positive net income toward future investments. Consider a carefully limited growth-funded local labor policy only if existing gameplay systems justify the physical output and costs.

### SECONDARY 8 — Defensive Works and upgrades become side effects of insolvency

All eight holdings remain at their initial physical size, and seven lack the required Defensive Works growth path. `developmentAssessment` often reports they are at their fortification footprint limit. Eastfold, which built a Fort, reports insufficient funds for a further upgrade. This behavior matches the existing physical-claim upgrade gates; the defect is that the economy seldom makes the preconditions possible.

## Mechanics with positive evidence

1. Every kingdom develops a virtual economy; the three still-pending capitals are no longer locked out of infrastructure.
2. Infrastructure is purchased, costed and recorded; one genuine **Market → Intelligence** replacement executes (though poorly selected).
3. A two-sided virtual trade route opens and remains active for hundreds of cycles, with associated real relations improvements.
4. Garrison recruitment and financial downsizing execute and preserve a nonzero roster at the end for Khazrad.
5. A player-independent virtual regiment is recruited and eventually disbanded with an explicit, bounded refund rather than remaining indefinitely insolvent.
6. The simulation engine completes all 1,000 cycles and **180,000 movement steps**. Performance report: **1003.3 seconds wall time**, **147922 ms** server-thread CPU, **79,175** decisions examined; the engine's debugger snapshot profiling has significant measured cost, but this is a debug run and is not a normal player FPS benchmark.

## Mechanics *not tested* here

No wars, battles, sieges, captures, retreats, formation movement in combat, garrison transfers, hero injuries/recovery, or player workshop actions. Zero combat-related events is **not** evidence that the battlefield engine fails or succeeds. Those require a successful economic/campaign run or a targeted test scenario.

## Targeted next tests (before another 1,000 cycles)

1. **60-cycle bootstrap suite:** eight kingdoms × several personalities, including pending capitals and virtual unloaded claims; require at least one *sustainable* positive-net infrastructure path and no unaffordable first nonproductive construction except under valid threats.
2. **100-cycle bankruptcy suite:** bankrupt Tier-I military/utility portfolio; correct safe austerity without refund, no purchase/demolition loop, no injured-garrison/fort destruction.
3. **300-cycle tier-development suite:** new territory financing, positive-net building portfolios and existing market trade cashflow; verify at least one economic case can reach a second holding without free resources.
4. **Garrison oscillation test:** the Khazrad cycle 118–198 case must not recur in peacetime; verify threat override and roster UUID preservation.
5. **War feasibility test:** seed two mature financed realms with multiple holdings and armies to exercise real conquest, explicitly separate from peacetime economy test.
6. **1,000-cycle rerun** once the above pass: compare 8→17 holdings and 9 war episodes from November 4; check sustainable wealth, infrastructure turnover quality, real unit rosters, and map positions at 50-cycle intervals.

### Provenance and cautions

- The simulation's exact running JAR was not bundled into the RAR. Analysis assumes the source package you just built; a different local mod would require re-verifying the source diagnosis against that exact executable.
- Source bugs were inferred from current editable source and matched to telemetry. I have not modified source in this review.
- Event timeline covers all cycles; serialized kingdom-state sampling confirms terminal holdings, buildings, pending status, garrisons and growth.