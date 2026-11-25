# 2026-11-25 — Unified Dragon companion Guard dispatch correction

**Status:** Draft source recovery. Static exact-source integration review found a no-op path; corrected on an isolated branch. Full NeoForge compilation and in-world testing remain unverified.
**Baseline main:** `7de51e2e0a073f23601d73dec61147abe87dec72`.
**Affected file:** `src/main/java/com/bannerclaim/UnifiedWheelServer.java`.
**Original main blob:** `b70d106fa8d2d3a962ced71fe980d2aacac20adb`.
**No save or protocol changes.**

## Defect and correction

The unified wheel's Guard action for a DragonCompanion was accepted by `UnifiedWheelServer.handle`, but only wrote `rf_wheel_order=guard` to persistent entity data. Current `DragonGameplayV21` / `DragonWarOrders` do not consume that marker. This left the wheel's Guard order without the active companion-order path.

The branch now dispatches `HUNT_NEUTRAL` through `DragonGameplayV21.issueSelected` after the existing server-side entity-distance and owner checks. The existing authoritative handler maps that action to the active guard mode/anchor, and the tick path processes guard through `DragonGameplayV21.specialTick`. Both individual and selected-dragon wheel intents use the same server branch.

## Validation and limits

- **PASS (exact source contract port):** Independently reviewed the fetched main handler, DragonGameplayV21 order/tick, DragonWarOrders tick, DragonPackets handler and UnifiedWheelActions caller. The replacement removes the stale marker write and reaches the existing authoritative order path.
- **PENDING:** committed Python audit from full checkout, Java/NeoForge build, actual packet/GUI path, dedicated-server and in-world behavior. Hosted runnerless failures are not compilation verdicts.
- Compatibility: no new payload, protocol, NBT key, registry, entity, SavedData or world migration. Existing `unit_guard` command remains the same client intent.
- Rollback: revert the single production change and remove the audit, workflow and this record. No save cleanup required.

## Provenance

The original v25.4 quick-wheel archive in `recovery/2026-11-v254-command-wheel/authored/` remains untouched. The recovered five-command wheel remains incomplete for Follow and original companion outer-ring actions; this correction only fixes current Guard dispatch.
