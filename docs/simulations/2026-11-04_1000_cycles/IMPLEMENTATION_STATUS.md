# 1,000-cycle strategic simulation: findings and implementation status

**Source snapshot of the prepared ZIP:** November 3, 2026 (Territory and Fortifications Preview).  
**Simulation input:** `2026-11-04_04-54-31_86efed79.rar` (analyzed later).  
**Analysis:** [Battlefield_Deep_Dive_1000_Cycles.md](Battlefield_Deep_Dive_1000_Cycles.md). Two tactical PNG snapshots are part of the local full-source ZIP, but **not yet pushed to GitHub**.

## Critical version boundary

**No changes arising from the 1,000-cycle simulation have been verified as implemented in this code snapshot.** The underlying source ZIP predates the simulation. Including analysis documentation does **not** apply proposed fixes to the Java gameplay logic.

## Key findings (observed, not fixed)

- 1,001 distinct states (cycles 0–1,000), 9 wars, 10 holding captures. No new war after cycle 374; no holding capture after 376.
- Surviving field regiments had no recorded position changes after cycle 529. At cycle 1,000, 21 regiments / 187 field soldiers remained; 101 garrison soldiers.
- Three wars had no observed attacker deployment or offensive/muster/relief snapshots.
- Seven of eight kingdoms ended in exactly balanced income and upkeep, suggesting investment deadlock.
- Relief and local garrison strength mattered more than national totals.
- No active wars, sieges, trade routes, or treaties were visible in the final strategic snapshot.

## Proposed investigation — pending implementation

1. Require an executable operational plan with reachable holding targets and deployable troops before initiating war (respecting personality/risk tolerance).
2. Investigate relief orders and arrival timing near besieged holdings.
3. Introduce a funded recovery path for zero-net economies without passive chunk income.
4. Audit late-game mission generation and prolonged inactivity.
5. Expand recorder fields to explain committed troops, ETA and blocked dispatches.

**Important:** The repository currently contains documentation only. The entire 620-file source ZIP has not yet been uploaded to GitHub; use the bundled `scripts/upload_to_github.ps1` to complete the initial source import.
