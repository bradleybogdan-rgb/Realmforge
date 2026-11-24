#!/usr/bin/env python3
"""Static source-contract audit for Dragonborn's registered NeoForge payloads."""
from __future__ import annotations

from pathlib import Path
import re
import sys

ROOT = Path(__file__).resolve().parents[1]


def read(relative: str) -> str:
    path = ROOT / relative
    if not path.is_file():
        raise SystemExit(f"FAIL: missing source file: {relative}")
    return path.read_text(encoding="utf-8")


def require(condition: bool, message: str) -> None:
    if not condition:
        raise SystemExit("FAIL: " + message)


network = read("src/main/java/com/bannerclaim/ClaimMapNetwork.java")
packets = read("src/main/java/com/bannerclaim/ascendancy/dragonborn/DragonPackets.java")
banner = read("src/main/java/com/bannerclaim/BannerClaim.java")
visuals = read("src/main/java/com/bannerclaim/ascendancy/dragonborn/DragonVisuals.java")
dragonborn = read("src/main/java/com/bannerclaim/ascendancy/dragonborn/Dragonborn.java")
powers = read("src/main/java/com/bannerclaim/ascendancy/dragonborn/DragonPowers.java")
screens = read("src/main/java/com/bannerclaim/ascendancy/dragonborn/DragonSurvivalCompanionScreens.java")
wheel = read("src/main/java/com/bannerclaim/ascendancy/dragonborn/DragonOrderWheel.java")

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

# Exercise the existing call chain: client ride/jump input -> server handler -> player wing state.
require("new DragonPackets.Ride(" in visuals, "client greater-form/ride input must send Ride")
require("else Dragonborn.wingInput(p, payload.jump);" in packets,
        "non-mounted Ride input must reach Dragonborn.wingInput")
require("static void wingInput(ServerPlayer player, boolean held)" in dragonborn,
        "Dragonborn wing input receiver is missing")
require("a.wingInput" in powers, "DragonPowers must consume the received wing input")

# Companion editor/training/order senders must match the registered packet family.
require("new DragonPackets.SaveAppearance" in screens, "appearance screen sender is missing")
require("new DragonPackets.TrainingRank" in screens, "training screen sender is missing")
require("new Order(" in wheel, "companion order wheel sender is missing")

print("PASS: Dragonborn payload contract — 6 handlers, one registration entrypoint, ride/wing receiver, companion editor/training/orders.")
