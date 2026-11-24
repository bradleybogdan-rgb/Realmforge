#!/usr/bin/env python3
"""Static source-contract audit for Dragonborn's registered NeoForge payloads."""
from __future__ import annotations

from pathlib import Path
import re

ROOT = Path(__file__).resolve().parents[1]


def read(relative: str) -> str:
    path = ROOT / relative
    if not path.is_file():
        raise SystemExit(f"FAIL: missing source file: {relative}")
    return path.read_text(encoding="utf-8")


def require(condition: bool, message: str) -> None:
    if not condition:
        raise SystemExit("FAIL: " + message)


def require_match(source: str, pattern: str, message: str) -> None:
    require(re.search(pattern, source, re.S) is not None, message)


network = read("src/main/java/com/bannerclaim/ClaimMapNetwork.java")
packets = read("src/main/java/com/bannerclaim/ascendancy/dragonborn/DragonPackets.java")
banner = read("src/main/java/com/bannerclaim/BannerClaim.java")
visuals = read("src/main/java/com/bannerclaim/ascendancy/dragonborn/DragonVisuals.java")
dragonborn = read("src/main/java/com/bannerclaim/ascendancy/dragonborn/Dragonborn.java")
powers = read("src/main/java/com/bannerclaim/ascendancy/dragonborn/DragonPowers.java")
screens = read("src/main/java/com/bannerclaim/ascendancy/dragonborn/DragonSurvivalCompanionScreens.java")
wheel = read("src/main/java/com/bannerclaim/ascendancy/dragonborn/DragonOrderWheel.java")
gameplay = read("src/main/java/com/bannerclaim/ascendancy/dragonborn/DragonGameplayV21.java")
companion = read("src/main/java/com/bannerclaim/ascendancy/dragonborn/DragonCompanion.java")
bridge = read("src/main/java/com/bannerclaim/ascendancy/dragonborn/DragonSurvivalBridge.java")

# The one mod-bus registration entrypoint must register the Dragonborn payload family once.
calls: list[str] = []
for path in (ROOT / "src/main/java").rglob("*.java"):
    source = path.read_text(encoding="utf-8")
    if re.search(r"\bDragonPackets\s*\.\s*register\s*\(", source):
        calls.append(path.relative_to(ROOT).as_posix())
expected = ["src/main/java/com/bannerclaim/ClaimMapNetwork.java"]
require(sorted(calls) == expected, f"expected one DragonPackets.register call in ClaimMapNetwork, found {calls}")
require(network.count("DragonPackets.register(registrar);") == 1,
        "ClaimMapNetwork must invoke DragonPackets.register exactly once")
require('event.registrar("12")' in network,
        "the existing payload protocol version must remain 12 for unchanged codecs")
require("modEventBus.addListener(ClaimMapNetwork::register);" in banner,
        "BannerClaim must keep the payload registrar on the mod event bus")

# Every already-declared Dragonborn play payload must be registered exactly once.
registrations = {
    "OpenMenu": r"registrar\.playToClient\(\s*OpenMenu\.TYPE\s*,\s*OpenMenu\.CODEC",
    "SaveAppearance": r"registrar\.playToServer\(\s*SaveAppearance\.TYPE\s*,\s*SaveAppearance\.CODEC",
    "TrainingRank": r"registrar\.playToServer\(\s*TrainingRank\.TYPE\s*,\s*TrainingRank\.CODEC",
    "Order": r"registrar\.playToServer\(\s*Order\.TYPE\s*,\s*Order\.CODEC",
    "Visual": r"registrar\.playToClient\(\s*Visual\.TYPE\s*,\s*Visual\.CODEC",
    "Ride": r"registrar\.playToServer\(\s*Ride\.TYPE\s*,\s*Ride\.CODEC",
}
for name, pattern in registrations.items():
    count = len(re.findall(pattern, packets))
    require(count == 1, f"{name} payload must have one registrar handler; found {count}")

# The six resource IDs must be distinct within the recovered payload family.
payload_ids = re.findall(
    r'ResourceLocation\.fromNamespaceAndPath\(\s*"bannerclaim"\s*,\s*"([^"]+)"\s*\)',
    packets,
)
require(len(payload_ids) == 6 and len(set(payload_ids)) == 6,
        f"expected six distinct Dragonborn payload IDs, found {payload_ids}")

# Client ride/jump input -> server handler -> player wing state.
require("new DragonPackets.Ride(" in visuals, "client greater-form/ride input must send Ride")
require("else Dragonborn.wingInput(p, payload.jump);" in packets,
        "non-mounted Ride input must reach Dragonborn.wingInput")
require("static void wingInput(ServerPlayer player, boolean held)" in dragonborn,
        "Dragonborn wing input receiver is missing")
require("a.wingInput" in powers, "DragonPowers must consume the received wing input")
require_match(packets,
              r"Math\.clamp\(payload\.forward,\s*-1,\s*1\),\s*"
              r"Math\.clamp\(payload\.sideways,\s*-1,\s*1\)",
              "server must clamp untrusted mount axes to [-1,1]")
require_match(visuals,
              r"if\s*\(!\(mc\.player\.getVehicle\(\)\s+instanceof DragonCompanion\)\s*"
              r"&&\s*\(pose\s*==\s*null\s*\|\|\s*pose\.state\.form\(\)\s*==\s*0\)\)\s*return;",
              "client must send Ride only while mounted or in a greater form")

# Companion ownership and range checks must remain server-authoritative.
require_match(dragonborn,
              r"static DragonCompanion dragon\(ServerPlayer p,\s*DragonResearch s\)\s*\{"
              r"[\s\S]*?dragon\.belongsTo\(p\.getUUID\(\)\)",
              "player companion lookup must verify owner UUID")
for method, next_method in [
    ("static void saveAppearance(", "static void trainCompanion("),
    ("static void trainCompanion(", "static void companionOrder("),
]:
    start = dragonborn.find(method)
    end = dragonborn.find(next_method, start + len(method))
    require(start >= 0 and end > start, f"could not isolate {method} handler")
    body = dragonborn[start:end]
    require("dragon.getId()!=packet.entity()" in body
            and "dragon.getUUID().equals(packet.dragon())" in body,
            f"{method} must validate both companion entity ID and UUID")
require("if (!DragonGameplayV21.order(player, entityId, action))" in dragonborn,
        "companion order must pass through the owner-checked v21 policy")
require_match(gameplay,
              r"var3 == null \|\| !owned\(var3, var0\) \|\| !var3\.isAlive\(\) "
              r"\|\| var3\.distanceToSqr\(var0\) > 1024\.0",
              "companion orders must enforce owner, alive state and 32-block range")
require_match(gameplay,
              r"private static boolean owned\(DragonCompanion var0, Player var1\)\s*\{"
              r"\s*return var0\.getOwnerUUID\(\) != null && "
              r"var0\.getOwnerUUID\(\)\.equals\(var1\.getUUID\(\)\);",
              "v21 ownership policy must compare the companion owner UUID")
require_match(companion,
              r"void input\(ServerPlayer rider,[\s\S]*?"
              r"rider\.getVehicle\(\) == this && this\.belongsTo\(rider\.getUUID\(\)\) "
              r"&& this\.stage\(\) == 3",
              "mount movement must require the actual owner riding a stage-3 companion")

# Player wing input is short-lived and cannot grant flight to passengers or other forms.
require_match(dragonborn,
              r"static void wingInput\(ServerPlayer player,\s*boolean held\)\s*\{"
              r"\s*Activity a = ACTIVE\.get\(player\.getUUID\(\)\);"
              r"\s*if \(a == null \|\| a\.form == 0 \|\| player\.isPassenger\(\)\) return;"
              r"\s*a\.wingInput = held;\s*a\.wingInputAt = now\(player\);",
              "wing input must require an active greater form, reject passengers and timestamp input")
require_match(powers,
              r"a\.wingInputAt \+ 7 > time && !p\.isInWater\(\) && !p\.isFallFlying\(\)"
              r"[\s\S]*?!p\.isPassenger\(\) && a\.rushEnd <= time && a\.gripEnd <= time",
              "wing lift must require fresh input and safe movement state")

# Companion editor payloads must preserve species/model validation before saving appearance.
require("new DragonPackets.SaveAppearance" in screens, "appearance screen sender is missing")
require("new DragonPackets.TrainingRank" in screens, "training screen sender is missing")
require("new Order(" in wheel, "companion order wheel sender is missing")
require_match(bridge,
              r"getBodiesForSpecies\(dragon\.registryAccess\(\),species\)\.stream\(\)"
              r"[\s\S]*?filter\(b->key\(b\)\.equals\(id\)&&!b\.value\(\)\.noDragonModelRendering\(\)\)",
              "appearance body must belong to the companion species and be renderable")
require("body.value().model().equals(preset.getModel())" in bridge,
        "appearance skin preset must match the selected body model")

# Codec boundary regression checks: the newly registered handlers must retain their bounded readers.
require_match(packets,
              r"private static CompoundTag readCompound\(RegistryFriendlyByteBuf buf\)\s*\{"
              r"\s*if\(buf\.readNbt\(NbtAccounter\.create\(65536\)\) instanceof CompoundTag tag\) return tag;"
              r"\s*throw new io\.netty\.handler\.codec\.DecoderException",
              "compound payloads must use a bounded NBT accounter and reject non-compound values")
require_match(packets,
              r"record OpenMenu[\s\S]*?buf\.writeNbt\(value\.ranks\)[\s\S]*?readCompound\(buf\)",
              "OpenMenu ranks must use the bounded compound decoder")
require_match(packets,
              r"record SaveAppearance[\s\S]*?buf\.writeUtf\(value\.body,256\)[\s\S]*?buf\.writeNbt\(value\.skin\)[\s\S]*?buf\.readUtf\(256\)[\s\S]*?readCompound\(buf\)",
              "appearance body text and skin must remain bounded by codec readers")
require_match(packets,
              r"record TrainingRank[\s\S]*?buf\.writeUtf\(value\.ability,256\)[\s\S]*?buf\.readUtf\(256\)",
              "training ability text must retain its bounded codec")

print("PASS: Dragonborn packet contract — 6 unique handlers/IDs, one registration entrypoint, "
      "owner/range validation, bounded mount input, fresh wing-input safety, appearance validation and bounded codec inputs.")
