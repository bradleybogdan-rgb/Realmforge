# 1,000-cycle strategic simulation: findings and implementation status

**Source snapshot of this ZIP:** November 3, 2026 (Territory and Fortifications Preview).
**Simulation input:** `2026-11-04_04-54-31_86efed79.rar` (analyzed later).
**Analysis:** `Battlefield_Deep_Dive_1000_Cycles.md` (copied verbatim from the analysis report); tactical snapshots for cycles 369 and 375 are also included.

## Critical version boundary

**No changes arising from the 1,000-cycle simulation have been verified as implemented in this source ZIP.** The underlying source ZIP predates the simulation. Including this report and figures does **not** apply its proposed fixes to the Java gameplay logic. This directory is preserved engineering evidence for a future implementation round, not evidence of a passing simulation or a fixed version.

## Key findings (observed, not implemented fixes)

- 1,001 distinct states (cycles 0–1,000), 9 wars, 10 holding captures. No new war after cycle 374; no holding capture after 376.
- Surviving field regiments had no recorded position changes after cycle 529. At cycle 1,000, 21 regiments / 187 field soldiers remained; 101 garrison soldiers.
- Three wars had no observed attacker deployment or offensive/muster/relief snapshots, indicating a possible declaration-to-campaign planning gap.
- Seven of eight kingdoms ended in exactly balanced income and upkeep; the economic system appears susceptible to investment deadlock.
- Relief and local garrison strength matter more than national totals; underdefended holdings were captured during active conflicts.
- No active wars, sieges, trade routes, or treaties were visible in the final strategic snapshot.

## Proposed investigation and changes — pending

1. Require an executable operational plan with reachable holding targets and available troops prior to initiating war (respecting personality/risk tolerance).
2. Investigate relief orders, arrival timing, and local garrison strength around besieged holdings.
3. Introduce a funded economic recovery path for zero-net kingdoms without restoring passive chunk income.
4. Audit late-game strategic mission generation, war/route/treaty selection, and prolonged inactivity.
5. Expand recorder fields: war episode ID, explicit target holding, committed troops, estimated arrival, relief traffic, and blocked dispatch reasons.

See the detailed report for evidence and caveats. Plan validation and implementation require a **newer full source snapshot and fresh test runs**.

## Absent artifacts

The analyzed original .rar simulation input, interactive HTML replay, and full raw CSV data package are **not included** in this ZIP because they were not available in the retrievable library source artifacts for this packaging pass. The report provides the quantitative findings and original method caveats.
