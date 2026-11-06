# Realmforge CI evidence — initial headless server smoke

**Captured:** 2026-11-06  
**Branch:** `testing/remote-sim-lab`  
**Run:** [GitHub Actions #42303894824](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/42303894824)  
**Commit tested:** `867c9c3f32113cc0eccee688e78862e2a2dbe35f`  
**Source baseline:** November 3 territory-and-fortifications preview, not confirmed latest development branch.

## First run findings

- **Build: PASS.** Gradle 9.2.1 / Java 21; `./gradlew --no-daemon --stacktrace build` succeeded (38 actionable tasks; 2m12s).
- **Artifact: produced and verified.** `realmforge-1.5.0-exp248.15-mob-flight-fix.1-lod-angles-voxy.1.jar`; 5,637,845 bytes; SHA-256 `a06724f43f3520af0408aa385bd8a99e8b00e7c8a1cc7c4c78f6294eee5150c0`.
- **Actual Minecraft 1.21.1 / NeoForge 21.1.248 server: BOOTED.** The server log shows `Realmforge loaded (mod ID: bannerclaim)` and `Done (1.973s)! For help, type "help"`.
- **Automated clean shutdown: FAILED.** Input `stop` sent through Gradle's stdin did not shut the server down. After the grace period the runner terminated it (process exit 143). The GitHub Actions run accordingly has the overall result **failure**. This is a test-harness issue and does not contradict the verified server boot.
- **Runtime warning:** Recipe `bannerclaim:heraldic_pattern` could not load (unknown item registry key). The server continued to boot. This finding concerns the **older test source**, so check whether it is already fixed before changing current gameplay.
- **Strategic cycles: 0.** No kingdom performance or multicore comparison was executed or claimed.
- **Runner:** Ubuntu hosted Linux, 2 logical CPU cores visible. In-game boot-ready message measures server initialization stage only, not full Gradle startup or workload TPS.

## Evidence and follow-up

The run stored logs, `headless-smoke.json`, built-JAR checksums and `manifest.json` as artifact `realmforge-smoke-42303894824-1` (GitHub artifact retention 30 days): [run artifacts](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/42303894824).

**Fix applied:** A subsequent commit `567ef34a8a7bbae24ac0c91e35e7d7bf068f3cc5` replaces Gradle-stdin shutdown with ephemeral local RCON, checks the real `npckingdom status` command, and attempts a clean shutdown. This subsequent run must be evaluated independently.

**No source/gameplay implementation was changed by this test infrastructure branch.**
