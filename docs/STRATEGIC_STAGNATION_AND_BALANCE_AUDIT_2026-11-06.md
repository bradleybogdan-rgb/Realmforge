# Realmforge — Strategic Stagnation and Cross-System Balance Audit

**Audit date:** 2026-11-06  
**Target:** Minecraft 1.21.1 / NeoForge; source from the November 3 Territory and Fortifications Preview, with the November 6 Adaptive Infrastructure and Roster Parity patch already applied.  
**Historical evidence:** November 4, 2026, 1,000-cycle battlefield deep-dive; the user-supplied *Pasted text.txt* reporting the later separate JAR-only Strategic Recovery 1 effort.  
**Status:** Source patch and standalone verification; **NOT** a compiled mod release or completed Minecraft simulation.

## Findings, verified against this source

| Risk from prior 1,000-cycle results | Current-source finding | Change / disposition |
|---|---|---|
| 7/8 kingdoms' income equaled upkeep; coffers froze, development blocked | Real: break-even kingdoms with less than the standard reserve plus a first productive build can never accumulate development capital. The available rescue often waited for treasury **zero**. | Persist a 12-peaceful-economic-cycle deadlock counter. Pause discretionary edicts/Great Works and peacetime new regiments while recovering; make a **narrow** paid positive-net infrastructure investment possible with at least 20 emeralds left. Allow safe costly nonproductive infrastructure demolition if running a deficit, and one rear-regiment demobilization with the existing 72,000-tick cooldown. Do not mint treasury, troops, growth, or income. |
| An apparently viable kingdom deferred investment | Real contributing mechanism: infrastructure decision scoring counted building income and maintenance but omitted effects on sovereign administration and garrison upkeep. The 3.1-versus-9.8 result alone does **not** prove an erroneous specific investment. | Estimate whole-kingdom recurring surplus before and after a candidate building, including those two indirect costs. Productive 200-emerald starter projects get bounded prioritization only after the 12-cycle deadlock. Existing strategic score gates retained. |
| Founding dried up | Real: marginal holding income was always zero; a positive-return economic founding case was consequently impossible. Other military/territorial founding cases could still pass. | Distinguish an **empty** holding (zero immediate income) from a **funded planned** frontier. Evaluate a full, paid two-Tier-II-business package including construction, infrastructure, growth delay, extra garrison, administrative costs and payback horizon. The buildings are **not** created automatically; normal planner must build them. Preserve placement, growth, funding and military safeguards. |
| Three wars had no observed offensive deployment | Current source already has `launchableOpeningCampaign` checks for ordinary border offensives. | No blanket warfare rewrites. This is not proof that alliance intervention, campaign reassignment, later interruptions, or all map geometries work; retest actual declaration-to-deployment continuity. |
| All surviving regiments eventually stopped moving | The old simulation observed stationary regiments on `TERRITORY` orders after cycle 529, in peacetime. This is not independently evidence of broken routing. | No movement or battlefield engine changes. Retest movement specifically **during active objectives**, not peaceful idle regiments. |
| No active trade routes | Real bottleneck: original fixed 10-upkeep/kingdom and payback filter made gross-5-to-20 routes unattractive or loss-making. Separate setup/continuation cash checks could terminate paid routes unnecessarily. | Scale upkeep to 3–10 based on actual gross; require 100-emerald setup per side to repay within 60 cycles, with existing treasury reserve, diplomatic eligibility and distance requirements; retain paid routes with less than 150 cash when viable. Forecast trade income using same variable upkeep and tariffs. No free route creation or subsidy. |
| Garrison growth erodes investment capital | Peaceful recruit helper could spend from positive but tiny recurring surplus, encouraging grow/trim oscillation. | Peaceful guard purchases now require at least enough recurring surplus for a unit; emergencies remain on the existing guarded separate policy. Nonpositive-net peacetime regiment replenishment protects capital for the first productive building. |
| Financial indicators disagree | Confirmed: administrative/infrastructure expenses missing in parts of public standings, Chronicle, cycle trend measurements, peace outlook and enemy weakness scores. Garrison downsizing forecast inadvertently algebraically reverted to old upkeep. | Standardize on `netEconomicUpkeep` plus applicable edicts and foreign liabilities; capture **pre-downsize** base expense before calculating forecast. Great Work recurring upkeep remains accounted for in the budget, and bankruptcy targeting includes fixed infrastructure/administration obligations. |
| NPC cannot replace obsolete infrastructure | Already addressed in the preceding November 6 Adaptive Infrastructure patch. | Preserve safe paid replacement, rechartering, no-refund demolition. New valuation now includes saved administration and soldier-support costs. |
| NPC/player regiment–garrison parity missing | Present in the preceding patch: holding workshop, saved roster stationing/transfer and nearby player/NPC field-company transfers. | Kept intact; the current audit is about strategic AI rather than a rewrite of troop transfer or siege combat. |

## Guardrails and compatibility

- Internal mod ID, world-saved data names, and command namespace remain `bannerclaim`. The visible brand remains Realmforge.
- Saved `economicStagnationCycles` defaults to zero in legacy worlds, saturates at twelve, and resets on peace/affordability/positive-net transitions. Existing saves are not intentionally migrated or reset.
- Every founding and infrastructure project still spends its **real emerald and growth costs**. New settlements start empty. The projected two-business frontier is a *financial justification*, not a construction order or instantaneous benefit.
- First productive investment exception requires 12 safe stalled economic cycles, positive actual recurring marginal net, project cost up to 880 emeralds, and enough treasury to pay the entire price plus at least 20 remainder.
- Trade still requires an eligible nonhostile partner, distance, treasury and reserves, positive net on both sides and an actual bilateral 100-emerald opening cost. Small-route margins are intentionally modest.
- One demobilized NPC regiment is an actual removal; its soldiers **do not** secretly transfer into a holding (unlike the separately available zero-loss roster transfer mechanic). The historical limited demobilization refund is preserved, not increased. We cannot prove the ideal balance without a full simulation.
- There is no change to `BattlefieldMath`, `NpcSiegeStages`, `PatrolManager`, the core player garrison workshop, or terrain/pathfinding files.

## Verification performed here

- Java 21 parsing: **288 Java files parsed** without syntax error (not dependency resolution / type-checking against NeoForge).
- Standalone pure Java `StrategicRecoveryAudit`: **263 assertions** passed; includes twelve-cycle transitions, paid investment floors, small/large trade routes, funded frontier math, administration/guard savings, positive-net garrison recruitment and siege exception.
- Source integration: **30 strategic recovery checks**, **48 Phase 16.4 wiring checks**, and **12 earlier adaptive-infrastructure/roster-transfer checks** passed.
- `node --check` for embedded Ledger passed. `test_admin_web_dispatch.js`: **18 operations passed**.
- Pre-existing test discrepancies: `tools/ledger-web-smoke-test.js` (stale *Open Scroll Inventory* expectation), `tools/audit_phase15_player_holdings.py` (garrison-cap assumption), and `tools/audit_phase16_2_source.py` (outdated fixed-source assertions) also fail on the **unchanged November 3-derived baseline**. Do not count them as introduced regressions, but they should be updated separately.
- **Not performed:** full Gradle/NeoForge compilation, class linking against Minecraft dependencies, Minecraft launch, load/save cycle in game, or any 1,000-cycle NPC simulation. Such behavior is still unverified.

### Run the standalone checks from the extracted source root

```powershell
python tools/audit_strategic_recovery_integration.py
python tools/audit_phase164_integration.py
python tools/audit_adaptive_restructure_transfer.py
javac -d audit-classes src/main/java/com/bannerclaim/EconomicRecoveryPolicy.java src/main/java/com/bannerclaim/TradeRouteEconomics.java src/main/java/com/bannerclaim/ProductiveFrontierMath.java src/main/java/com/bannerclaim/InfrastructureBalanceProjection.java src/main/java/com/bannerclaim/NpcKingdomStability.java src/audit/java/com/bannerclaim/StrategicRecoveryAudit.java
java -cp audit-classes com.bannerclaim.StrategicRecoveryAudit
.\gradlew.bat clean build
```

The final Gradle command is the **required** compiler/build validation on a machine with dependencies. Do not install the *source ZIP* itself in `mods`; build the JAR first.

## New 1,000-cycle experiment: measure actions, not just the endpoints

1. Back up the world and save the exact mod JAR/version and seed. Use a new test world or a copied previous test save. Keep only one `bannerclaim`/Realmforge JAR. Record the baseline from the original 1,000-cycle report: **9** war episodes, **10** captures, **8→17** holdings, last war **374**, last capture **376**, last regiment motion **529**, **7/8** break-even kingdoms, **0** routes at cycle 1000.
2. Run 1000 strategic cycles with full decision event recording. Sample cycles 0, 100, 250, 400, 600, 800 and 1000; archive the per-cycle kingdom and patrol state as well as structured decisions.
3. Group `ECONOMIC_STAGNATION_RECOVERY` by kingdom, noting consecutive cycles, reserve, treasury, net and trigger. Track actual `INFRASTRUCTURE_INVESTMENT`, `INFRASTRUCTURE_EMERGENCY_DEMOLITION`, `ECONOMY DEMOBILIZATION`, `GARRISON_PORTFOLIO`, `GARRISON_RECRUITMENT_BUDGET`, and any rebuilds of the just-demolished category. Look for repeated demolish/rebuild or demob/remobilize loops.
4. For every `EXPANSION_INVESTMENT` rejection, record cash, total planned project cost, growth progress, forecast net, proximity constraints and strategic opportunity. **An increase in holdings is not enough**: separate genuine new founding from captured holdings, and distinguish a founded empty outpost from developed profitable infrastructure.
5. For every war declaration, locate `WAR_DECLARATION_READINESS`, opening campaign `CAMPAIGN_ELIGIBILITY`, assigned attacker, target holding and first movement or muster event. Verify that a declared offensive produces an actionable deployment before peace.
6. Track virtual trade route openings, closures, expenses, route duration and setup amortization. Flag repeated opening and closure on consecutive cycles, or tariff combinations with net-negative sides. Verify the Ledger/admin budget matches the actual treasury delta over full cycles, including separate diplomatic-cycle payouts and construction spends.
7. Compare outcomes for varied kingdom personalities and map layouts, not only the old initial seed. Useful success criteria: formerly stagnant kingdoms **take funded development actions**, treasury still reflects costs, some territories become genuinely productive, wars with feasible goals lead to campaigns, and no runaway expansion or fabricated income occurs.

## Remaining risks requiring in-game evidence

- **Bankrupt with zero revenue and no dismantlable assets:** Controlled austerity cannot conjure funding. Such a kingdom may remain strategically dormant; this is not automatically a bug.
- **Undesirable economic reconstructions:** A kingdom could still cycle between a demolished building and an attractive later candidate if personality priorities reverse as conditions change. Existing reserve/score logic dampens this, but no new per-building redevelopment cooldown is added.
- **Economic prospecting vs execution:** The planned profitable frontier is not an atomic multi-cycle construction commitment. A different personality priority or war may interrupt its buildings, leaving an empty higher-upkeep holding. Repeated tests should quantify this before adding more policy complexity.
- **Diplomacy vs warfare:** Some nonstandard declarations and ally involvements may still lack executable troop assignment; the ordinary border-war feasibility check does not cover every conceivable entry path.
- **Trade pricing:** Variable maintenance intentionally changes economic balance; route frequency and cash growth must be checked to avoid excessive compounding.
- **Financial reporting:** Some legacy diagnostics have approximate or context-specific values; these changes fix the primary observed inconsistent paths, not every historical textual message.
- **A compiled JAR is not automatically the latest editable source:** The prior November 5 `1.6.0` JAR-only recovery work and this November 3-derived source patch are divergent lineages. This ZIP includes a source-level recreation and expanded audit, **not** a claim of byte-for-byte parity with that compiled JAR.
