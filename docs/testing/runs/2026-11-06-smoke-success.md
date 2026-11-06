# Realmforge Remote Smoke Lab — first PASS

**Date:** 2026-11-06  
**Source:** November 3 Realmforge/Banner Claims preview; does not claim to be the latest working development build.  
**Test branch:** `testing/remote-sim-lab`  
**GitHub Actions run:** [42304778436](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/42304778436)  
**Exact tested commit:** `567ef34a8a7bbae24ac0c91e35e7d7bf068f3cc5`  
**Status:** **PASS** — remote Gradle build, actual NeoForge server boot, Realmforge command check, clean shutdown. **Not** a simulation/performance benchmark.

## Verifiable results

- **Gradle build with audits:** PASS; 38 actionable tasks; Java 21, Minecraft 1.21.1, NeoForge 21.1.248. Build took 2m15s on this fresh runner.
- **Built JAR:** `build/libs/realmforge-1.5.0-exp248.15-mob-flight-fix.1-lod-angles-voxy.1.jar` — 5,637,845 bytes, SHA-256 `a06724f43f3520af0408aa385bd8a99e8b00e7c8a1cc7c4c78f6294eee5150c0`.
- **Realmforge actually loaded:** Server log: `Realmforge loaded (mod ID: bannerclaim)`.
- **Minecraft actually started:** Dedicated server log: `Done (2.168s)! For help, type "help"` on the disposable flat test world.
- **Mod administration command verified:** Local-only authenticated RCON `npckingdom status` returned `[NPC Kingdoms] NPC simulation: enabled; kingdoms: 0`.
- **Clean server stop:** RCON sent `stop`; Minecraft logged saving all dimensions and stopping; runServer process exited `0`, without forced termination.
- **Smoke-run subprocess duration:** 56.109 seconds, including Gradle runServer startup and clean stop. This is **not** a representative gameplay TPS measurement.
- **Runner environment:** Hosted Linux, 2 logical CPUs visible. No multicore comparison performed.
- **Strategic cycles executed:** 0. No AI decision correctness or 1,000-cycle regression claims.
- **Runtime issue noted:** Nonfatal recipe parsing error `bannerclaim:heraldic_pattern` (unknown item registry key) occurs in this old source. Check latest source before filing or fixing as an active bug.

## Evidence

The [Actions run](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/42304778436) uploaded artifact `realmforge-smoke-42304778436-1` (30-day retention) containing:

- `ci-results/gradle-build.log`
- `ci-results/built-jars.sha256`
- `ci-results/headless-smoke.json`
- `ci-results/manifest.json`
- `ci-results/server-console.log`
- `run/logs/latest.log`

Artifact ID `13545068881`. **No gameplay source files were changed by the testing branch.** The source-of-truth development branch `main` was not overwritten. The architecture next step is to add a server-driven, test-only **strategic cycle controller** and version-pinned test requests so that the same real Minecraft simulation can be executed from this testing chat against the latest selected source revision.

Prior run [42303894824](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/42303894824) proved boot but failed the shutdown check; see [initial evidence](./2026-11-06-initial-smoke.md).
