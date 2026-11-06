# Realmforge pinned-source proof: 20 actual Minecraft cycles on `main`

**Status:** PASS, 2026-11-06  
**GitHub Actions:** [Run 42308673747](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/42308673747)  
**Exact gameplay source checkout:** `16eaa11f39c536c02d7da3680b4febf2c3b222df` on `main`, independently verified by the downloaded artifact's `source-commit.txt`.  
**Test-request branch revision:** `99949150079c08cd091115b14f43dbff985297b5` on `testing/remote-sim-lab`.  
**Build method:** The CI job checks out the exact main source into a separate target directory, injects RCON-only test controls into that temporary working copy, compiles it, launches a real Minecraft 1.21.1 / NeoForge dedicated server, and runs the unmodified kingdom strategic fast-forward functions. **No source files on `main` are edited or committed.**

## Confirmed findings from uploaded GitHub Actions artifact

| Measurement | Result |
| --- | --- |
| Real NeoForge server loads with Realmforge | PASS |
| Eight AI kingdoms initialized with real starting holdings | PASS |
| Existing `NpcKingdomManager` accelerated strategic cycles | **20 of 20** — `COMPLETED` |
| Real virtual regiment movement steps | **3,600** |
| Full JSON kingdom snapshots | **23** |
| Final kingdoms | **8** |
| Structured game timeline events | **1,643** (including post-run report flush) |
| State/history changes | **803** |
| Regiment changes | **18** |
| Decision evaluations examined | **1,977** |
| Treasury transactions | **129** |
| Actual accelerated simulation wall time | **19.950 seconds** |
| Measured server-thread CPU in run | **2,597.55 ms** |
| Entire test subprocess (server boot, sim, shutdown) | **73.219 seconds** |
| Clean shutdown | PASS, exit code 0 |
| Runner CPU capacity | **2 logical CPUs visible** |

### Selected profiling totals

Virtual movement 365.4 ms; economic cycle 403.8 ms; economic-debugger snapshot 143.5 ms; military-and-warfare 368.8 ms. These may be nested/overlapping and should **not** be summed as unrelated costs. This is a single short-run measurement; it does not establish multicore speedups, TPS, or gameplay stability after 1,000 cycles.

## Evidence and limitations

- Run artifact `realmforge-pinned-commit-simulation-42308673747` (ID `13548021483`): [download on GitHub](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/42308673747/artifacts/13548021483). Includes original server logs, build log, `source-commit.txt`, mod JAR checksum, complete `KingdomSimulationDebugger` timeline and 23 snapshots.
- The first version of `test-result.json` mislabels the **test-request branch SHA** as `git_sha`; the actual source checkout is correctly established by `source-commit.txt` and checkout logs. This manifest field was fixed in later testing workflow revisions. Do not confuse the two.
- The selected `main` revision is still the previously imported older November 3 source snapshot, not a verified copy of the latest working build from the separate development conversation.
- To test future development commits, update `ci/realmforge/test_request.json` on `testing/remote-sim-lab` with the exact desired source SHA and cycle count. That triggers a run against that revision, without changing gameplay source in `main`.
- This proves the remote server can run real strategy logic. It does **not** yet constitute a 1,000-cycle regression, deterministic repeated-seed parity test, or a multicore benchmark.

## Source-provenance fix confirmed by independent rerun

[Run 42309227517](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/42309227517) also **PASSED**. I downloaded its artifact and verified the following exact fields in `test-result.json` against `source-commit.txt` and `PERFORMANCE_REPORT.json`:

- **Gameplay source commit:** `16eaa11f39c536c02d7da3680b4febf2c3b222df` (matches `source-commit.txt`).
- **Testing harness revision:** `2a8074d02ab537e0e8f8183e2749245f14168ead`.
- **Completed strategic cycles:** 20/20; **virtual movement:** 3,600 steps; **final kingdoms:** 8; **full snapshots:** 23.
- **Accelerated gameplay duration:** 19.966 seconds; **server shutdown:** clean, exit 0.
- **Artifact:** [`realmforge-pinned-commit-simulation-42309227517`](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/42309227517/artifacts/13547578104).

This corrects the earlier ambiguous `git_sha` reporting. Both source and CI harness revisions are now explicit in verified results. This does **not** demonstrate a multicore speedup or represent the most recent separate-chat build.
