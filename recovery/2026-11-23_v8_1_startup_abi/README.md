# Realmforge v8.1 — Startup linkage repair

**Date:** 2026-11-23  
**Status:** Experimental binary correction; isolated ABI tests passed; Minecraft runtime launch not verified.

## Crash report diagnosis

The user supplied two pairs of crash reports, both with a Realmforge ModLoadingCrashException during RegisterPayloadHandlersEvent. NpcIdentitySyncPayload.<clinit> throws:

    NoSuchMethodError: StreamCodec.of(java.util.function.BiConsumer, java.util.function.Function)

The v6 kingdom-identity payload was compiled against incorrect Minecraft 1.21.1 API stubs, and the v7/v8 binary patches preserved that mismatch. The logs also show Iris/Sodium failing to retrieve the Iris mod from ModList; this could be secondary to the Realmforge FML failure, but must be checked in a real Minecraft boot.

## Fixed artifact

- Base: realmforge-v8-battlefield-authority-EXPERIMENTAL.jar
- Output: realmforge-v8.1-startup-and-identity-ABI-FIX.jar
- SHA-256: 9d26af349c6cf488e7d147e43e137cb7de91db67f539889910fa788cb231ec38
- Source patch + ABI mock tests: realmforge-v8.1-startup-fix-SOURCE-AND-TESTS.zip (provided to the user in conversation)

Exactly two class entries changed, NpcIdentitySyncPayload.class and NpcKingdomIdentityPolicy.class. All 2,871 other archive entries remain identical.

### NPC identity payload linkage (10 corrections)

- StreamCodec.of(BiConsumer,Function) and lambda bootstraps changed to the actual StreamCodec.of(StreamEncoder,StreamDecoder) API.
- PayloadRegistrar registration now accepts IPayloadHandler and IPayloadContext; enqueueWork returns CompletableFuture and playToClient returns PayloadRegistrar.
- The RegistryFriendlyByteBuf.writeVarInt, writeInt, and two writeUtf calls now use the actual FriendlyByteBuf-returning descriptors, discarding those returns.

### NPC kingdom identity-save linkage (4 corrections)

- ListTag.add(Object) returns boolean; CompoundTag.put(String,Tag) returns Tag.
- BannerClaim.LOGGER is org.slf4j.Logger; the warn call is invokeinterface.

These extra mismatches could otherwise break packet transmission and NPC kingdom identity saving after startup.

## Verification performed

- ASM BasicVerifier: 28 methods passed across two modified classes.
- Isolated Minecraft 1.21.1/NeoForge ABI test: packet static initializer, two-entry encode/decode roundtrip, packet handler registration and client dispatch passed.
- ZIP CRC and exact entry manifest comparison passed.
- Independent rebuild from patch sources reproduced all 2,873 JAR entry payloads identically.
- Minecraft in-game boot was NOT performed; the Iris/Sodium failure must be retested if still present.

## Limitations

This is a surgical binary repair of the exact v8 experimental build, not a clean Gradle source-parity release. GitHub main still does not represent all the user's experimental JAR changes. Recover these corrected signatures into future complete source, but do not overwrite unrelated gameplay work.