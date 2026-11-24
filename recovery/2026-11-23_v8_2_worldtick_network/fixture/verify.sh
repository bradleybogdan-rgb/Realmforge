#!/usr/bin/env bash
set -euo pipefail
fixture_root="$(cd "$(dirname "$0")" && pwd)"
archive_root="$(cd "$fixture_root/.." && pwd)"
work="$(mktemp -d)"
trap 'rm -rf "$work"' EXIT
exports=(
  --add-exports java.base/jdk.internal.org.objectweb.asm=ALL-UNNAMED
  --add-exports java.base/jdk.internal.org.objectweb.asm.tree=ALL-UNNAMED
  --add-exports java.base/jdk.internal.org.objectweb.asm.tree.analysis=ALL-UNNAMED
)
mkdir -p "$work/src/net/minecraft/server/level" "$work/src/net/minecraft/network/protocol/common/custom" "$work/src/net/neoforged/neoforge/network" "$work/src/com/bannerclaim" "$work/patcher" "$work/fixture" "$work/patched/com/bannerclaim" "$work/negativepatched/com/bannerclaim"
cat > "$work/src/net/minecraft/server/level/ServerPlayer.java" <<'JAVA'
package net.minecraft.server.level; public final class ServerPlayer {}
JAVA
cat > "$work/src/net/minecraft/network/protocol/common/custom/CustomPacketPayload.java" <<'JAVA'
package net.minecraft.network.protocol.common.custom; public interface CustomPacketPayload {}
JAVA
cat > "$work/src/net/neoforged/neoforge/network/PacketDistributor.java" <<'JAVA'
package net.neoforged.neoforge.network;
import net.minecraft.server.level.ServerPlayer; import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
public final class PacketDistributor { public static int legacyCalls,varargsCalls,extrasLength;
 public static void sendToPlayer(ServerPlayer p,CustomPacketPayload payload){legacyCalls++;throw new AssertionError("legacy overload executed");}
 public static void sendToPlayer(ServerPlayer p,CustomPacketPayload payload,CustomPacketPayload... extras){varargsCalls++;extrasLength=extras.length;}
}
JAVA
cat > "$work/src/com/bannerclaim/NpcKingdomIdentityPolicy.java" <<'JAVA'
package com.bannerclaim;
import net.minecraft.server.level.ServerPlayer; import net.minecraft.network.protocol.common.custom.CustomPacketPayload; import net.neoforged.neoforge.network.PacketDistributor;
public final class NpcKingdomIdentityPolicy { public static void sendMapSnapshot(ServerPlayer p,CustomPacketPayload payload){PacketDistributor.sendToPlayer(p,payload);} }
JAVA
cat > "$work/src/com/bannerclaim/FixtureCheck.java" <<'JAVA'
package com.bannerclaim;
import net.minecraft.server.level.ServerPlayer; import net.minecraft.network.protocol.common.custom.CustomPacketPayload; import net.neoforged.neoforge.network.PacketDistributor;
public final class FixtureCheck { public static void main(String[] args){NpcKingdomIdentityPolicy.sendMapSnapshot(new ServerPlayer(),new CustomPacketPayload(){}); if(PacketDistributor.legacyCalls!=0)throw new AssertionError("legacy call executed"); if(PacketDistributor.varargsCalls!=1)throw new AssertionError("varargs call count: "+PacketDistributor.varargsCalls); if(PacketDistributor.extrasLength!=0)throw new AssertionError("expected empty extras"); System.out.println("PASS fixture runtime: patched descriptor invoked with empty payload array");} }
JAVA
cat > "$work/src/com/bannerclaim/NoMatchTarget.java" <<'JAVA'
package com.bannerclaim; import net.minecraft.server.level.ServerPlayer; import net.minecraft.network.protocol.common.custom.CustomPacketPayload; public final class NoMatchTarget { public static void sendMapSnapshot(ServerPlayer p,CustomPacketPayload payload){} }
JAVA
cat > "$work/src/com/bannerclaim/DuplicateTarget.java" <<'JAVA'
package com.bannerclaim; import net.minecraft.server.level.ServerPlayer; import net.minecraft.network.protocol.common.custom.CustomPacketPayload; import net.neoforged.neoforge.network.PacketDistributor; public final class DuplicateTarget { public static void sendMapSnapshot(ServerPlayer p,CustomPacketPayload payload){PacketDistributor.sendToPlayer(p,payload);PacketDistributor.sendToPlayer(p,payload);} }
JAVA
javac "\${exports[@]}" -d "$work/patcher" "$archive_root/FixV82MapIdentitySend.java"
javac -d "$work/fixture" $(find "$work/src" -name '*.java' -print)
java "\${exports[@]}" -cp "$work/patcher" FixV82MapIdentitySend "$work/fixture/com/bannerclaim/NpcKingdomIdentityPolicy.class" "$work/patched/com/bannerclaim/NpcKingdomIdentityPolicy.class"
java -cp "$work/patched:$work/fixture" com.bannerclaim.FixtureCheck
if java "\${exports[@]}" -cp "$work/patcher" FixV82MapIdentitySend "$work/fixture/com/bannerclaim/NoMatchTarget.class" "$work/negativepatched/com/bannerclaim/NoMatchTarget.class" > "$work/no-match.log" 2>&1; then echo "FAIL: no-match fixture unexpectedly patched"; exit 1; fi
grep -q 'Expected 1 sendToPlayer repair, found 0' "$work/no-match.log"
if java "\${exports[@]}" -cp "$work/patcher" FixV82MapIdentitySend "$work/fixture/com/bannerclaim/DuplicateTarget.class" "$work/negativepatched/com/bannerclaim/DuplicateTarget.class" > "$work/duplicate.log" 2>&1; then echo "FAIL: duplicate fixture unexpectedly patched"; exit 1; fi
grep -q 'Expected 1 sendToPlayer repair, found 2' "$work/duplicate.log"
echo "PASS negative fixture rejects zero and duplicate patch sites"
