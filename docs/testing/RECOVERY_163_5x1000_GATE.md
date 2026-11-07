# Realmforge 1.6.3 real Minecraft five-seed recovery gate

**Request date:** 2026-11-06 (local); **workflow:** [42315721401](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/42315721401).

This is a **real NeoForge dedicated-server** fast-forward experiment using production `NpcKingdomManager` strategic and economy code. The run adds only temporary CI RCON hooks to a disposable source checkout. No game changes on `main`.

- Gameplay candidate: Variant B, `f413e768aeb687d4984e3e6e1a3833575e612769`
- Isolated test branch: `testing/recovery-163-five-seeds`
- Five seeds: `424242`, `901191`, `713317`, `119933`, `583579`
- Eight initial NPC kingdoms in each world; 1,000 accelerated economic/strategic cycles; flat peaceful world with virtual political/military AI active; 180 virtual movement steps each cycle.
- Full source commit, built JAR checksum, snapshots, events and run logs preserved as per-job GitHub Actions artifacts, currently **30-day retention**, pending durable archival.

## Do not confuse runner success with gameplay success

**Structural prerequisites:** all five actual NeoForge jobs complete 1,000 cycles, verify eight kingdoms, snapshots/events, exact gameplay SHA, JAR SHA and clean server shutdown.

**Economic indicators:** treasury+net per kingdom per cycle, last 100-cycle trend, zero-cash streaks, persistent nonpositive net, re-entered/escaped financial distress, constructed productive infrastructure after distress, administration/maintenance charges, survival of lone capitals. A temporary zero-cash wartime defeat is not itself a deadlock.

**Loop indicators:** repeat Farm/Barracks replacement at one holding, demolish-to-rebuild reversals, repeat recruitment/demobilization and garrison hire/fire, relinquish-to-refound cycles, idle self-defeating administrative actions and sustained no-action stagnation despite available options.

**Strategic-health indicators:** founded holdings, captures, war/peace activity, non-trivial movement, player/claim/roster protection. Repeated territorial abandonment purely to achieve a surplus is a regression risk even if technically solvent.

**Adversarial fixtures:** separate real-server forced recovery test must create a bankrupt extended capital with Tier III Fort, overextended bankrupt realm, and zero-cash empty capital, then demonstrate executed legal recovery actions. The first fixture run failed at setup (32-chunk clearance); isolated correction is in `testing/recovery-163-fixture-v2`.

**Approval:** zero self-induced terminal deadlocks across five initial worlds **plus** passing forced-case fixtures, no severe recurring decision loops, no save/claim integrity regressions. Five passing outcomes increase confidence but do not prove all possible states impossible.

**Results:** pending during initial workflow launch. Do not fill results until real artifacts are analyzed.
