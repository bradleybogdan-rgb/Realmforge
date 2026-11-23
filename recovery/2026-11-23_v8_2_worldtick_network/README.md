# Realmforge v8.2 — world creation tick crash fix

Date: 2026-11-23 · NeoForge 21.1.264 / Minecraft 1.21.1

## Crash confirmed in user's test

The uploaded crash at 16:01:36 occurred **after world creation** on the integrated server's first map snapshots. Stack: `ClaimEvents.onServerTick` → `ClaimEvents.sendMapSnapshot` → `NpcKingdomIdentityPolicy.sendMapSnapshot`.

```
java.lang.NoSuchMethodError: 'void net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(net.minecraft.server.level.ServerPlayer, net.minecraft.network.protocol.common.custom.CustomPacketPayload)'
```

The v6 kingdom identity class had been compiled against incorrect single-payload NeoForge stubs. **The original working `ClaimMapNetwork.sendSnapshot` within Realmforge's existing JAR calls the correct varargs API**, adding a typed empty `CustomPacketPayload[]`.

## Surgical repair

- Input: `realmforge-v8.1-startup-and-identity-ABI-FIX.jar`
- Output: `realmforge-v8.2-world-tick-network-FIX.jar`
- SHA-256: `1672fa6f4d2ab0b2bed9b02246e7579fc673715277421bac0e13bd0e2bd2c3fd`
- Complete executable patch, Java source, linkage-audit source and tests: `realmforge-v8.2-world-tick-FIX-SOURCE-AND-TESTS.zip`, delivered separately in the conversation.

Only `com/bannerclaim/NpcKingdomIdentityPolicy.class` changes; all 2,872 other archive entries retain byte-identical decompressed content. No battlefield, siege, NPC AI, UI, cultural identity logic, packet format, configuration or world persistence changes.

## Checks performed

- JDK internal ASM BasicVerifier verified 16 methods in the changed class.
- Exact `PacketDistributor.sendToPlayer` JVM descriptor matches `ClaimMapNetwork.sendSnapshot`, already used by the game.
- The contained `AuditInternalLinks.java` audits Realmforge-owned bytecode member references; 11,820 references resolved across five critical classes, with normal inherited Minecraft/Java members allowed.
- ZIP CRC verification passed.
- Independent reproduction from provided patch sources yielded identical content for all 2,873 JAR entries (ZIP timestamp metadata may differ).

**Still not actually tested in Minecraft:** wait for the user's next world creation attempt. The last logs show Iris and Sodium proceeded into a running world, so this failure is in Realmforge's identity-sync path. Do not confuse it with earlier Iris crash reports or unrelated Excalibur model/GeckoLib warnings.

## Source caveat

As with v7–v8.1, main does not yet have full user experimental JAR source parity. This is a recovery note and stand-alone correction, **not** a clean full-source Gradle release. A real NeoForge runtime smoke test and further source parity recovery remain required.
