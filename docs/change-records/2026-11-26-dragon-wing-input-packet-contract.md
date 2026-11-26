# 2026-11-26 — Dragonborn wing-input packet-chain contract

**Status:** Draft, verification-only source audit. No production gameplay or protocol code changed.
**Base main:** 98e7da42db2e3927da7cddbb7df87aa57e14ffb0
**Branch:** recovery/dragon-wing-input-contract-2026-11-26

## Exact source provenance

Fetched current-main source blobs:
- DragonVisuals.java: d8bc819d51ced001b72c8300c9c51099c7ba01c6
- DragonPackets.java: 1b7dfb0b06fd6937004d688a8def0039e666a80f
- Dragonborn.java: bc63257f7613893ba0ad836691f1e6621293babb
- DragonPowers.java: 4c9fa93b10c960de586995351d3a3349729bc905

## Scope

Static contract coverage for the active player wing-input chain:
- Client heartbeat, form/vehicle gate, and screen suppression.
- Ride payload field order and encode/decode symmetry.
- Server work-queue dispatch, mount-axis clamping, and unmounted jump routing.
- Server wingInput authorization/state/timestamp.
- Seven-tick freshness, reserve consumption, movement exclusions, form-specific speed/sink, and fall-distance reset.

## Validation

- **PASS:** 17/17 independent exact-source checks against the four fetched main blobs.
- **Added:** Python contract audit with positive self-test fixtures and three negative fixtures (unclamped axis, ungated jump, missing reserve consumption).
- **NOT VERIFIED:** The committed Python script's execution from a complete checkout, hosted Actions execution, full Gradle/NeoForge compile, dedicated-server or real-player input testing. GitHub Actions jobs remain blocked before runner steps (steps:null); this is not a compilation verdict.

## Compatibility

Verification-only. No save, NBT, registry, packet format, protocol, or gameplay changes.

## Rollback

Remove this audit script, its workflow, and this change record.
