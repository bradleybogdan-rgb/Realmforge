# 2026-11-27 — Extracted Dragon companion order audit

**Status:** Test-only increment on draft PR #125. No production runtime changes.

## Coverage

- Extract the current production `DragonGameplayV21.owned`, `order`, and `issueSelected` methods and the `DragonPackets.CompanionAction` enum from the repository source.
- Compile those exact source fragments with OpenJDK 21 against synthetic Minecraft/companion API stubs.
- Exercise the `HUNT_NEUTRAL` -> guard mapping, owner and range gates, missing/dead entity rejection, server-level gating, anchor, saved `staying` state, feedback, and unrelated FOLLOW/STAY/HUNT/MOUNT/FLY paths.
- Add the audit to the existing Guard contract workflow.

## Local validation

- **PASS:** The extracted-method fixture compiled and ran with Java 21: **26 assertions**.
- **PASS:** The audit script itself ran against a checkout-shaped fixture populated with the fetched method fragments and enum: **26 assertions**.
- This is a synthetic API harness, not a full production-source compile, NeoForge build, save round-trip, packet test, or in-world behavior test.

## Source identity

- `DragonGameplayV21.java`: `e02596f785669918001aa1c9ccb67d2c09b90a7a`
- `DragonPackets.java`: `1b7dfb0b06fd6937004d688a8def0039e666a80f`

## Compatibility / rollback

Audit-only. No NBT, save, packet, registry, protocol, or gameplay changes. Remove the added audit step/file and this record to roll back.

