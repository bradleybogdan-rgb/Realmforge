# Realmforge Remote Simulation Lab — test-workspace contract

**Status:** Design and agreed workflow only. Not yet an installed or validated test runner.  
**Recorded:** 2026-11-06  
**Scope:** Minecraft 1.21.1 / NeoForge / Java 21; private Realmforge repository.

## Ownership and handoff

- **Realmforge development conversation:** Makes gameplay and engineering changes; compiles/reviews, then commits the exact source/build revision to GitHub. Each tested revision needs a stable commit SHA; a filename alone is not proof of provenance.
- **Realmforge testing conversation:** Uses that same GitHub commit SHA to request, inspect and compare reproducible strategic and real-Minecraft-server test runs. It reports findings and produces reproducible regression cases for development.
- **GitHub:** Shared authoritative handoff and permanent home for source, CI scripts, test definitions, and small/selected test reports. Build artifacts and detailed run outputs are stored as time-limited GitHub Actions artifacts and can be promoted to durable versioned reports when needed.
- **Human workstation:** Not required for cloud-run tests once setup is complete. It may later provide hardware-specific benchmarks; cloud runner hardware does not predict the user's exact local performance.

## Two independent test targets

1. **Offline strategic simulation** — runs production-equivalent kingdom/economy/diplomacy/virtual-regiment logic through a test-friendly interface without launching Minecraft. Good for AI behavior, consistency, seeded regression and calculation throughput. Must not use a reimplemented set of *different* gameplay rules.
2. **Headless NeoForge server** — boots an actual dedicated Minecraft server with the exact tested Realmforge mod and necessary dependencies, creates or loads test world, executes automated setup and scripted cycles, logs profiler/tick data, shuts down cleanly. Required to substantiate actual server TPS, entity/physical regiment costs, concurrency safety and real runtime behavior. A server boot alone is **not** a complete 1,000-cycle simulation; the automation must drive and verify scenarios.

## Proposed on-demand execution from the testing conversation

- A request specifies commit SHA, runner scenario, kingdom count, cycles, seed, worker configurations and logging level.
- **No always-on job:** Implement a GitHub Actions workflow triggered only by deliberate test requests. Under currently available GitHub connector capabilities, a documented *test-request branch + push* trigger can be used to request a run; do not assume direct workflow-dispatch API access.
- Workflow checks out the exact requested SHA (not a moving `main`), installs Java 21 and dependencies, builds the mod, runs audits, runs the selected simulator/server scenario under timeout, and uploads JSON, CSV, logs and performance results.
- The testing conversation looks up the resulting workflow run and artifacts using GitHub integration, analyzes the outputs, and reports a comparison. A chat cannot autonomously deliver a later follow-up without a separate scheduling/notification mechanism.
- Do not automatically run expensive simulations after every ordinary source push until the user explicitly requests that cadence.

## Standard outputs

- `manifest.json`: source commit SHA, mod version/build hash, Minecraft/NeoForge/Java versions, dependencies, runner CPU/RAM, test script version, timestamp, seed, scenario, worker count, logging mode, outcome.
- `summary.json`: pass/fail with reason, total wall time, per-cycle wall time and compute time, throughput, average and p50/p95/p99 server tick time where applicable, queue depth/wait, worker CPU utilization, GC activity and memory.
- `state_snapshots/` or compact CSV: kingdom treasuries, income/upkeep, holdings/ownership, garrisons, regiments/positions/orders, war episodes, battlefield/casualty outcomes and diplomatic state.
- `events.jsonl`, crash logs and profiler traces: explanations for decisions, blocked actions and thread failures; include versioned schema.
- Optional interactive battlefield replay for inspection. Separate temporary CI artifact storage from durable pinned-release/commit reports.

## Initial acceptance requirements

1. The exact same source revision, fixed seeds and scenario must be reproducible.
2. Run **1, 2 and 4-worker** trials and report real parallel CPU use rather than assuming threads equal cores.
3. Repeat runs and distinguish strategy calculation speed from whole-server tick/throughput; avoid comparing unlike hardware.
4. Assert invariants: treasury conservation, single ownership of every regiment and holding, no double casualties/duplicate actions, no unsafe off-thread world access, deterministic conflict reconciliation, correct saves and restart behavior.
5. Include empty and loaded physical-world cases; strategy-only tests do not substitute for loaded chunks, entities and networked clients.
6. Treat unexpected stalls, timeouts, missing outputs, worker starvation and major p99 tick regressions as failures, not speed-ups.
7. Preserve an archived sequential baseline and any accepted playable long-cycle snapshot. No automatic gameplay rewrites from a failed test.

## Existing foundations / current blockers

- Existing `build.gradle` defines server (`--nogui`) and `gameTestServer` run configurations and numerous audit tasks.
- At time of inspection there was **no `.github/workflows/` directory** and no verified end-to-end hosted simulator.
- The default-branch source snapshot still needs pairing/verification with the latest working build from the development conversation.
- A proper headless scenario driver, environment provisioning (including EULA handling as appropriate), controlled shutdown, artifact collection and on-demand GitHub Actions workflow remain to implement and test.

**Interpretation:** This document specifies the target testing workflow. It does **not** assert that ChatGPT can currently run a remote Minecraft server or that any multicore optimization has been validated.
