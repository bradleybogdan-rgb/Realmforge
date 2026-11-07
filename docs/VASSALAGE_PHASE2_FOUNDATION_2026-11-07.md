# Realmforge Stage 2 — Vassalage foundation

**Source branch:** `development/realmforge-vassalage-phase2-foundation` (forked from experimental Stage 1 Annex/Sack/Raze). **K3 `main` is untouched.**

This is the first tested development increment of the vassalage phase. It is **not** a complete system of loyalty, independence, tribute negotiation, or player UI.

## Feudal victory is distinct from land annexation

- Normal noncapital holdings continue to offer the three existing choices: **ANNEX / SACK / RAZE**.
- An NPC capital **cannot** be targeted while the owner holds any other real NPC territory.
- If the target kingdom retains **only its capital**, a legitimate ongoing war may target that capital, provided the attacking kingdom is independent and the defender is not already a subject.
- Successful siege of the final capital has **one resolution: VASSALIZE**. The original saved claim and holding stay with the defeated kingdom. The defeated kingdom survives with its original UUID, name, culture, treasury, surviving regiments, custom soldier equipment, AI, and economic systems.
- The new liege is stored as a persistent UUID relationship, not an alias or ownership substitution. The defeated capital's garrison has genuinely been defeated; no free replacement troops appear.
- If a defeated one-hold kingdom already had direct subjects, their obligations are succeeded by the winning kingdom, preserving a flat **one-tier** vassal hierarchy. No subordinate kingdom becomes a nested overlord.

## Economic and political responsibilities

- Real tribute once each NPC economic cycle: initial rate **15% of a subject's positive recurring surplus**, not of inventory and not a fabricated tax base.
- The transfer is bounded by the subject's **real available treasury after a safety reserve**, and the liege's 1,000,000-emerald ceiling. Paid balances are debited and credited identically. Negative-profit or insolvent realms pay **nothing**.
- Each actual payment and unpaid due is traceable through `VASSAL_TRIBUTE_SETTLEMENT` and `VASSAL_TRIBUTE_DEBIT/CREDIT`. Unpaid portions are diagnostics, not phantom debt minted into a balance.
- The defeated kingdom's foreign wars are ended on submission to stop immediate automatic reconquest/retaliation loops; ordinary peacetime recovery and independent economic operation continue.
- A subject cannot initiate independent offensive wars through the normal NPC campaign declaration gate, nor declare a normal war on its own liege. Independence wars are a **later** explicit mechanic.
- **Protection:** An overlord can enter an external war to defend a subject, using existing diplomatic declaration rules without bypassing truces or fabricating regiments. Actual companies and military expenses still flow through existing AI.
- If a saved liege UUID cannot be resolved, the realm is made independent rather than permanently trapped.

## Known exclusions — do not claim completion

- No dynamic loyalty/obedience/rebellion, negotiated concessions, player overlord/user interface, dynamic tribute rates, or vassal military summons/transfers yet.
- Player kingdom treasury parity and native post-siege choice UI are not certified. Minecraft's older player-claim level `liege` mechanic is distinct from the new **kingdom-to-kingdom** feudal hierarchy; they must not be falsely identified as equivalent.
- Stage 1 player annex/sack/raze transaction parity is still pending on that experimental branch. The user's explicit request advances NPC Stage 2 now without merging an unfinished baseline.
- Real Minecraft tests must check capital siege gates **and** actual feudal outcomes. Passing Gradle audits alone does not certify physical siege, saved claimant, player UI or runtime economies.

## Validation plan

1. Unit audit (Gradle `auditVassalagePolicy`): final-capital eligibility, no nested hierarchy, strict positive-surplus transfer, treasury reserve/ceiling.
2. Existing Gradle `check` must pass; zero conquest regression failures.
3. Real 130-cycle test fixture `vassalage_last_capital.json`: two neighbouring independent realms, only capitals, explicit war, real victorious field regiments, productive defender capital. Demand at least one successful `VASSALIZATION_APPLIED` event and subsequent `VASSAL_TRIBUTE_SETTLEMENT` traces, with unchanged NPC claim owner and conserved treasury.
4. Real 65-cycle control `vassalage_capital_protected.json`: defender owns a second claim; no capital vassalization while the second remains. A later final-capital event is legal if the second is conquered.
5. Longer sandbox scenarios for subject insolvency, succession of subjects, defensive assistance and non-repeating submission.
6. Only once the foundation is validated, move to loyalty, rebellion, feudal requests, and player interaction.

**Acceptance rule:** simulated kingdom success/failure and distribution are not forced. We require correctness, economic conservation, sustained decision-making, plausible treaties, no holding/roster duplication, and no permanent dead-ends.

## Real Minecraft verification — first foundation gate

The initial production implementation at SHA `6e297c3b3bc7343363bb8b0b57341dfa4ca9c5ee` built successfully with all existing Gradle audits and the new `auditVassalagePolicy`. All accepted tests used a real Minecraft 1.21.1 NeoForge dedicated server and the same verified CI-only Scenario Lab; no gameplay-mode stubs were substituted.

| Test | GitHub Actions run | Actual verified outcome |
| --- | --- | --- |
| Final independent capital defeated | [42365216475](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/42365216475) | **PASS 130/130 cycles**, one `VASSALIZATION_APPLIED` at virtual cycle 23; Khazrad continued with its original capital, UUID, treasury, and own economy as a subordinate of Saharim. 107 settled tribute evaluations, 322 real emeralds paid, 0 unexplained treasury deltas |
| Protected capital while multiple holdings exist | [42365666903](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/42365666903) | **PASS 65/65 cycles**. Khazrad started with **two real holdings**, lost the noncapital holding in an actual annex at cycle 4, and became Saharim's vassal only **after** it had a sole capital. Two other previously independent last-capital realms were also vassalized later. All actual treasuries reconciled |
| Positive-net, preset direct subject | [42365547575](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/42365547575) | **PASS 35/35 cycles**, 34 real tribute payments totaling 186 emeralds from Khazrad to Saharim, 0 phantom balances |
| War on a subject triggers liege defense | [42365743433](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/42365743433) | **PASS 25/25 cycles**, one genuine `VASSAL_PROTECTION_CALL` where Saharim joined war on Grukmar to protect Khazrad in cycle 1, plus 39 actual tribute emeralds transferred; no minted troops or treasury errors |

The failed first protected-capital CI attempt [42365363894](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/42365363894) was a **fixture error**, not a gameplay test failure: it requested a 30-soldier garrison where the actual real claim allowed fewer. The test was corrected to 10 soldiers, followed by the successful full 65-cycle run. Retain this failed-attempt provenance.

### V2 refinement discovered from actual snapshots

The source snapshot after the first vassalization revealed that a defeated subject could later list its own overlord as an ordinary political opportunity target, even though normal war initiation was legally blocked. This was not observed to create a war, but it polluted strategic intent and could waste AI evaluations. SHA `4effb58a2236db5ea603a89495f0131e50cde546` now excludes both subject offensive opportunities and a liege's own subjects from normal offensive political consideration.

A [90-cycle real-world V2 retest](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/42365909294) uses the same final-capital fixture. **Do not call the V2 fix validated until the build, server trace and final saved-state `opportunityTarget` are inspected.**

### Remaining Stage 2 follow-up

- Repeat over multiple seeds, including insolvency, weak overlords, inheritance of prior subjects, save/reload and hostile third parties.
- Verify ordinary legal sieges on real clients, and player/NPC feudal economic parity through a shared server-authoritative action plus intuitive native UI / Ledger surfaces.
- Begin Stage 3 loyalty, political demands, independence negotiation, rebellion only after Stage 2 core rules are stable enough to inherit. Do not force every kingdom to acquire a vassal or pay positive tribute.

### V2 test interpretation (same configuration, different emergent war history)

[Run 42365909294](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/42365909294) **PASSED 90/90 real Minecraft cycles**, built exact source `4effb58a2236db5ea603a89495f0131e50cde546`, clean shutdown, all treasury ledgers reconciled and no suspected same-target war churn. However, the run had **no vassalizations**, so it cannot by itself prove that the subject/liege political-target correction works during actual subordination. The source-independent scenario identity matched the earlier 130-cycle experiment, but the RNG and campaign history differed. Treat the absence of a vassal as ordinary stochastic simulation variability, not proof of an implementation failure or a successful V2 feature regression.

A tighter [80-cycle last-capital test](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/42366423345) was requested with a fully depleted, undeveloped defending one-hold capital and nearby funded attackers to **induce an actual last-capital siege under the V2 source**. This is a separate, targeted starting configuration; do not conflate its outcome distribution with random Quickstart.


### V4 controlled regression and event recorder audit

The previously failing `auditNpcEdicts` test was a stale fixture: it asked the shared conquest gate to authorize a holding owned by the attacking kingdom. The corrected regression now registers three **genuine claimed enemy holdings**, tests independent objectives, rejects attacking one's own hold, rejects an enemy capital while outer holdings survive, allows a last independent capital, and rejects an already subordinate capital. Source fix: [`eb116d0`](https://github.com/bradleybogdan-rgb/Realmforge/commit/eb116d0f19d676a6db15b957b31b043310431562).

All three V4 real NeoForge CI runs passed against exactly that gameplay SHA:

| Control | Run | Observed actual server events |
| --- | --- | --- |
| Fast last-capital scenario, 80 cycles | [42368166269](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/42368166269) | 2 genuine `VASSALIZATION_APPLIED`, including Khazrad at cycle 1; 81 logged `VASSAL_TRIBUTE_SETTLEMENT` reviews; both original capitals remain with subject owners; ledger discrepancies 0 |
| Preconfigured hostile subject, 20 cycles | [42368162355](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/42368162355) | 20 tribute settlements, 137 **real** emeralds transferred (and exactly debited), zero war declarations and no recorded ordinary political opportunity against the liege; ledger discrepancies 0 |
| Extended capital and tribute, 180 cycles | [42368278550](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/42368278550) | 2 genuine feudal submissions, 309 logged tribute reviews; Khazrad paid 105, Ashenreach paid 246; 34 more emeralds were *unpaid obligations*, not minted; treasury discrepancies 0 |

**A telemetry defect was identified from these real traces:** the same 180-cycle run showed the subject's saved `lastTributeCycleAt` advancing each cycle while only 309 settlement *events* were logged. The generic `KingdomSimulationDebugger.decision` deduplicated identical repeated details, even for a real payment/settlement. Thus omitted events were *missing records*, not proven missing real payments. Fix [`dc1151c`](https://github.com/bradleybogdan-rgb/Realmforge/commit/dc1151cd4249c63c980babc92fed090f54dd0bea) makes `VASSAL_TRIBUTE_SETTLEMENT`, `VASSAL_PROTECTION_CALL`, and `VASSALIZATION_APPLIED` bypass evaluation deduplication while leaving ordinary repeated AI deliberation deduplication intact. A 180-cycle pinned-source regression requiring at least 178 recorded settlements was launched as [42369060949](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/42369060949). **Inspect completion and the official game artifact before marking it validated.**

**Future-feature ideas (not implemented or approved scope):** explicit negotiated feudal obligations and subject loyalty; realistic calls for help that assign *existing* roster-preserving military companies; overlord financial relief/subsidy decisions for insolvent subjects instead of phantom tribute debt; player-readable conquest/surrender terms explaining income, troop and territorial consequences. Preserve the current working Stage 2 foundation while designing these separately.


### Hourly lab pass 1: verified V5 and two independent 80-cycle worlds

**Actual NeoForge server artifacts inspected (not inferred from green workflow status):**

- [V5 feudal telemetry 180 cycles, run 42369060949](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/42369060949), gameplay SHA `dc1151cd4249c63c980babc92fed090f54dd0bea`: **PASS**; 2 real capital submissions (Saharim subjugated Khazrad on cycle 1, Mournhollow subjugated Ashenreach on cycle 121); **238 exact settlement records** (Khazrad 179, Ashenreach 59, one per eligible subsequent cycle), 216 emeralds paid and 34 due-but-unpaid, treasury drift **0 across all eight kingdoms**. Every capital remained with its subject (`capitalTransferred=false`). The V5 logger deduplication fix is validated in the real trace.
- [Funded 12-holding border cluster, 80 cycles, run 42369243078](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/42369243078), same gameplay SHA: **PASS but severe performance regression under load**. 17 conquests, 193 mobilizations, 290 infrastructure investments, 9 war declarations, zero treasury drift. Simulation took **572.85 seconds** at **0.140 cycles/second**, versus the simpler 80-cycle run's 80.14 seconds and 0.998 cycles/second (different scenarios, not controlled A/B). Hot paths: `VIRTUAL_MOVEMENT` **84.35 seconds** across 14,400 steps; `MILITARY_STRATEGIC_ORDERS` **26.37 seconds**, `MILITARY_ASSIST_WITHDRAW` **15.97 seconds**, `ECONOMIC_CYCLE` **10.23 seconds**. Do not claim performance is fine because CI is green; investigate per-kingdom military scanning, spatial lookups and company growth before optimization. No vassalage event expected because no realm reached final-capital surrender.
- [Poor-frontier conquest, 80 cycles, run 42369246497](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/42369246497), same gameplay SHA: **PASS**; 3 real final-capital submissions (Khazrad over Saharim cycle 25, Aeloria over Mournhollow cycle 56, Eastfold over Greenwarden cycle 78); 81 tribute settlements, 29 emeralds paid, 4 due-but-unpaid, 0 treasury drift; 1 ordinary conquest, 5 war declarations, 3 strategic peaces. Simulation took **80.14 seconds**, **0.998 cycles/second**.

**Additional integration warning worth isolating:** all three real server logs contain repeated `[Realmforge] HYW relation synchronization unavailable: java.lang.ClassNotFoundException: ydmsama.hundred_years_war.main.utils.RelationSystem`. Occurrences: 200 in V5, 1,284 in the border cluster, 102 in poor-frontier. Investigate whether this is a missing optional HYW compatibility class in the test environment, a genuine broken integration in-game, or avoidable repeated reflective probes. Do **not** blindly remove synchronization or suppress exceptions without determining intended behavior. This may account for some overhead, but no causal profiling yet proves it explains the border slowdown.

**Potential future feature ideas (unapproved):** realm-specific military logistics visualization (company count, actual troops, movement scans and CPU budget per kingdom); an AI after-action narrative explaining *why* a kingdom annexed, sacked, razed or accepted surrender; a feudal ledger showing actual paid tribute vs forgiven/protected-reserve obligations, with cycle-by-cycle accounting. Distinguish these from fixes required for existing systems.


### Hourly lab pass 2: 256-hold cap stress and missing item registry

[Real NeoForge 256-holding cap stress, 50 cycles, run 42370884859](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/42370884859), gameplay SHA `dc1151cd4249c63c980babc92fed090f54dd0bea`: **completed** all 50 cycles in 65.441 seconds (0.764 cycles/s). Verified fixture: 8 kingdoms each with 32 real holdings, 256 total; all retained 32 holdings at end; 0 conquests, 0 war declarations, 7 mobilizations, 11 demobilizations, 2 infrastructure investments, 1 strategic peace. Measured `VIRTUAL_MOVEMENT` 4.025s over 9,000 steps; `MILITARY_STRATEGIC_ORDERS` 3.318s; `ECONOMIC_CYCLE` 2.622s. **All eight treasuries dropped from 5,000 to 0**, despite successful CI. This is an *economic-sustainability warning*, not proof of a bug: the synthetic 32-holding scenario has minimal infrastructure and intentionally little income. Investigate whether upkeep/treasury reserves scale appropriately with holdings and whether AI can recover. Do not conflate this with the 12-holding funded border test, which had far more warfare.

**Confirmed unrelated production asset defect from real server `run/logs/latest.log`:** `RecipeManager` reports `Parsing error loading recipe bannerclaim:heraldic_pattern` caused by `Unknown registry key ... bannerclaim:heraldic_pattern`. The recipe and item model/texture exist, but `LedgerItems.ITEMS` never registered the result item. Smallest fix on isolated draft development branch: register `HERALDIC_PATTERN` in `LedgerItems` ([4f7fe31](https://github.com/bradleybogdan-rgb/Realmforge/commit/4f7fe3177413942d54d3166b81d9c2b47e1d7600)), add it to the creative tab ([d542dc9](https://github.com/bradleybogdan-rgb/Realmforge/commit/d542dc920426ab118628df1a73a725e38036a264)), and give it a display name ([d1e65a2](https://github.com/bradleybogdan-rgb/Realmforge/commit/d1e65a2c9c3790b753e28c3ffb166228ead964ea)). Launched a pinned-source **60-cycle** real server regression [test branch](https://github.com/bradleybogdan-rgb/Realmforge/tree/testing/realmforge-eight-hour-heraldic-recipe-v1); **verify recipe parsing warning is absent in its server log**, not just green CI status, before declaring fix validated. No change to K3 main.

**New feature idea (not implemented):** kingdom solvency diagnostics showing why 32-hold empires exhaust treasuries (per-hold tax production, upkeep, recruitment, reserves and recovery projections), distinguishing intentionally undeveloped empires from economy bugs. This would also improve automated AI benchmarks.


### Hourly lab pass 3: validated Heraldic Pattern and wartime compatibility control

**Actual official server artifact inspected** for [60-cycle Heraldic Pattern regression, run 42374736569](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/42374736569), source SHA `b148ac8e6f4024043eeddc12e74fc4ae85a8e1b9`. The real `run/logs/latest.log` has **zero** `heraldic_pattern` errors and **zero** `Parsing error loading recipe` messages; previous pre-fix runs had a recipe parse failure for `bannerclaim:heraldic_pattern`. The test built and ran the full 60 strategic cycles (10,800 movement steps), **78.337 seconds**, 0.766 cycles/second, 7,420 timeline events, 875 treasury mutations, 0 conquests, 7 mobilizations, 11 demobilizations, 2 infrastructure investments. The 8x32-holding synthetic world still finished with every kingdom at zero treasury. The headless server confirms registry/recipe loading, **not** creative-tab visibility or recipe crafting interaction in a client; client validation remains outstanding.

The same test log had **zero** HYW `RelationSystem` warnings, but also **zero war declarations**, so this is not evidence the optional HYW relation synchronization problem is resolved. A different real-server [100-cycle wartime poor-frontier control, run 42379282878](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/42379282878) was queued, pinned to the exact same gameplay SHA `b148ac8e6f4024043eeddc12e74fc4ae85a8e1b9`. This repeats the earlier war-producing poor-frontier fixture with a longer horizon; inspect its war events, HYW warnings, capital/tribute outcomes and treasury conservation. **Do not mark this new run passed until artifacts are checked.**

**Additional data-quality warning:** the 60-cycle server log emitted `Unable to read property: facing with value: up for blockstate: {Name:"minecraft:smoker",Properties:{facing:"up",lit:"false"}}`. A vanilla smoker is horizontally oriented, so this appears to be a malformed structure blockstate in an asset or generated placement; the server recovered, but the affected schematic/asset has not been located or corrected. Investigate its NBT source and blockstate orientation before editing binary schematics. Other log noise includes Xaero development refmap warnings and an `No key layers in MapLike[{}]` startup message; their runtime impact is not established.

**Future improvement idea (unapproved):** add automated *asset validation* before CI simulations: enumerate all mod recipes and ensure output item IDs exist, validate blockstate property/value combinations in packaged NBT structures, and fail tests for new actionable recipe/structure parsing errors. This is more reliable than discovering invalid assets incidentally in long-running AI simulations.


### Hourly lab pass 4: verified wartime compatibility, insolvent tribute, dual-attacker race

**Completed real NeoForge artifact:** [100-cycle poor-frontier wartime control, run 42379282878](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/42379282878), pinned source `b148ac8e6f4024043eeddc12e74fc4ae85a8e1b9`, deterministic seed 424242. Verified 100/100 cycles, 18,000 virtual movement steps, 100.012 simulation seconds (1.000 cycles/s), 10,875 event timeline rows, 1,232 treasury mutations, 8 kingdoms, clean shutdown. **Two actual war declarations**, one conquest, two peaces and **one genuine final-capital vassalization** at virtual cycle 25: Khazrad became liege of Saharim; the event records `capitalTransferred:false`. There were 75 `VASSAL_TRIBUTE_SETTLEMENT` reviews, one per subsequent economic cycle, and **zero** treasury reconciliation discrepancies for all eight realms.

The trace shows a valuable economic edge case: the defeated Saharim had only ~6 emeralds positive surplus for many cycles, so integer-rounded 15% tribute was zero. When its surplus later rose to 8, the 1-emerald due was *withheld while the treasury remained below the 150-emerald safety reserve*; after the reserve was met, 1-emerald real transfers occurred with exact matching liege credit and subject debit. This is **correct bounded-tribute behavior**, not a missed-payment bug. Future user-facing diplomacy UI should clearly distinguish a rounded-zero due, a reserve-protected due, and an actual paid amount.

**HYW integration result:** the actual wartime server `latest.log` contained **zero** `ClassNotFound`, `Hundred Years' War` or HYW relation-sync warnings and zero `[ERROR]` entries, despite two war declarations. This means the warning is **not reproducible in this exact fixture/source**, not that the earlier 1,284-warning heavy-border incident is universally fixed. The earlier border test had much higher war/mobilization activity; that remains the stronger reproducer. No optional compatibility code changed this pass. The prior malformed smoker-blockstate warning was also absent in this run; this does not clear the binary asset problem.

**New independent test launched:** [120-cycle two-aggressor race](https://github.com/bradleybogdan-rgb/Realmforge/tree/testing/realmforge-eight-hour-two-attackers-v1), pinned to the same source SHA. Scenario `two_vs_one.json` starts Saharim and Eastfold at war against Khazrad, with distinct real armies, garrisons and multiple holdings. Review its eventual event trace for mutually exclusive capital submissions, correct persistent UUID liege, no double collection, no illegal independent subject wars, no roster minting and exact treasury reconciliation. This tests an interaction *not* covered by the one-aggressor controls; do not call it successful before the run finishes and the artifact is inspected.

**Future idea (not implemented):** introduce a machine-checked feudal event invariant report in CI: each `VASSALIZATION_APPLIED` must identify exactly one current liege, preserve capital ownership and have one tribute review per subsequent eligible cycle; pair ledger debits and credits, and distinguish unpaid reserve-protected obligations from debts. Keep these assertions scenario-aware rather than requiring random AI to always conquer.


### Hourly lab pass 5: dual-aggressor result and outcome-probe data quality

The completed [120-cycle real NeoForge two-aggressor run 42384699268](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/42384699268) used pinned gameplay SHA `b148ac8e6f4024043eeddc12e74fc4ae85a8e1b9` and seed 424242. Its actual server event trace and treasury ledger were inspected, not just its green workflow result: 120/120 cycles, 21,600 movement steps, 119.96 simulation seconds, 14,472 JSONL timeline rows, 1,465 treasury transactions, three recorded war declarations, three peaces, **three actual RAZE outcomes**, and **one actual capital vassalization**. At cycle 24 **Eastfold vassalized Khazrad**, retaining Khazrad's capital (`capitalTransferred:false`). The trace then recorded **96 tribute settlement reviews, one per cycle 25–120**, all for `Khazrad → Eastfold`. All had zero due/paid/unpaid; **do not misstate these as 96 transfers or proof of treasury transfer conservation in this specific scenario**. The prior nonzero-payment runs remain the relevant financial-conservation evidence. The two attackers did **not** both submit the same defender, so this run demonstrates a valid single winner but **does not exercise the contested simultaneous-submission race**. It is not proof that the race is impossible.

**Confirmed CI reporting defect, not a gameplay conquest failure:** `OUTCOME_SCORECARD.json` claimed `conquests:0`, even though the same server event trace contains three `CONQUEST_OUTCOME_APPLIED` RAZE events and one `VASSALIZATION_APPLIED`. `outcome_probe.py` only counted `CONQUEST Captured ...` history strings as `conquests`; its original definition can remain narrowly scoped to territorial capture, but the missing raze/vassal metrics misled analysis. Isolated CI-lab branch [`testing/realmforge-eight-hour-feudal-scorecard-v1`](https://github.com/bradleybogdan-rgb/Realmforge/tree/testing/realmforge-eight-hour-feudal-scorecard-v1) now explicitly counts **capital_vassalizations, razed_holdings, tribute_settlement_reviews, tribute_emeralds_paid, tribute_emeralds_unpaid** from actual `DECISION_EVALUATION` events, and adds a unit test checking that identical repeated settlements count individually. The workflow now runs outcome-probe unit tests before the expensive NeoForge build. A **different-seed 100-cycle** real server control has been requested with the same exact gameplay SHA; review its CI unit-test result and scorecard before considering this instrumentation fix verified. No gameplay logic or stable main was changed in this pass.

**Future design thought (not approved or implemented):** make a dedicated, independently asserted *Feudal Integrity Report* from server snapshots plus timeline and ledger: distinguish capture vs raze vs capital submission, assert no duplicate overlord UUID, verify capital ownership remains with the subject, count zero-due reviews separately from actual paid transfers, and require a specifically constructed scenario to force the two-aggressor race rather than interpreting its absence as success.


### Hourly lab pass 6: independent scorecard and feudal consistency diagnostics

[100-cycle two-aggressor real NeoForge run 42389532672](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/42389532672) passed on pinned gameplay SHA `b148ac8e6f4024043eeddc12e74fc4ae85a8e1b9`, seed 20261107. Downloaded the actual server artifact and read `EVENT_TIMELINE.jsonl`, `OUTCOME_SCORECARD.json`, `SCENARIO_APPLIED.json`, and `PERFORMANCE_REPORT.json`: 100/100 cycles, 18,000 movement steps, 99.94 seconds, 10,834 event rows, 1,251 treasury transactions, 4 war declarations, 4 strategic peaces, **2 RAZE outcomes**, **2 genuine capital submissions**, **49 tribute reviews**, **27 emeralds paid**, and **1 unpaid**. The events show **Khazrad submitted Eastfold at cycle 75, then Saharim at cycle 76**; both capitals were retained (`capitalTransferred:false`). This is *not* a duplicate submission of one subject: two different subjects were submitted to the same liege. The corrected outcome scorecard accurately reports all of these, including nonzero tribute. It does not prove two simultaneous conquerors can never race.

**New targeted audit work:** on isolated [feudal integrity testing branch](https://github.com/bradleybogdan-rgb/Realmforge/tree/testing/realmforge-eight-hour-feudal-integrity-v1), extended the actual-event scorecard with `feudal_integrity_warnings`: repeated submission of the *same* subject, subject becoming its own liege, capital transferred despite submission semantics, negative paid/unpaid, mismatch between recorded subject debit and liege credit versus `paid`, and tribute addressed to a different liege after an observed submission. Added unit tests for clean balanced events and deliberately corrupted sequences. This is **diagnostic, not a substitute for inspecting saved NBT, UUID chains, or real ledger reconciliation**. Preexisting subjects without a submission event are not automatically classified as errors. [80-cycle poor-frontier regression 42394512150](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/42394512150) is launched with pinned gameplay SHA and a different seed; inspect the CI unit tests and actual scorecard before calling the new checks verified.

**Potential future extension (not implemented):** assert the feudal graph using stable UUIDs and snapshots at each cycle, reconcile each treasury ledger transaction with tribute events, and explicitly stage competing capital submissions at the same virtual tick. Do not make a generic workflow pass mean those invariants were exercised.
