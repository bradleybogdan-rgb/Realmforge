#!/usr/bin/env python3
"""Static contract audit for the Dragonborn wing-input packet path."""
from pathlib import Path
import re
import sys

ROOT = Path(__file__).resolve().parents[1]
CLIENT = ROOT / "src/main/java/com/bannerclaim/ascendancy/dragonborn/DragonVisuals.java"
PACKETS = ROOT / "src/main/java/com/bannerclaim/ascendancy/dragonborn/DragonPackets.java"
DRAGONBORN = ROOT / "src/main/java/com/bannerclaim/ascendancy/dragonborn/Dragonborn.java"
POWERS = ROOT / "src/main/java/com/bannerclaim/ascendancy/dragonborn/DragonPowers.java"

def checks_from(client, packets, dragonborn, powers):
    return [
        ("client heartbeat is throttled to every second tick", "mc.player.tickCount % 2 != 0" in client),
        ("client sends only for transformed form or mounted companion", "!(mc.player.getVehicle() instanceof DragonCompanion) && (pose == null || pose.state.form() == 0)" in client),
        ("forward and sideways input are suppressed while a screen is open", "mc.screen == null ? direction(mc.options.keyUp.isDown(), mc.options.keyDown.isDown()) : 0" in client and "mc.screen == null ? direction(mc.options.keyLeft.isDown(), mc.options.keyRight.isDown()) : 0" in client),
        ("jump input is suppressed while a screen is open", "mc.screen == null && mc.options.keyJump.isDown()" in client),
        ("client sends the Ride payload", bool(re.search(r"new DragonPackets\.Ride\(\(byte\) forward, \(byte\) sideways, mc\.options\.keySprint\.isDown\(\),\s*mc\.screen == null && mc\.options\.keyJump\.isDown\(\)\)", client))),
        ("Ride payload exposes four ordered fields", "record Ride(byte forward, byte sideways, boolean sprint, boolean jump)" in packets),
        ("Ride codec serializes forward, sideways, sprint, jump", "buf.writeByte(v.forward); buf.writeByte(v.sideways); buf.writeBoolean(v.sprint); buf.writeBoolean(v.jump)" in packets),
        ("Ride codec decodes same four-field order", "buf -> new Ride(buf.readByte(), buf.readByte(), buf.readBoolean(), buf.readBoolean())" in packets),
        ("Ride server handler uses the work queue", "registrar.playToServer(Ride.TYPE, Ride.CODEC, (payload, context) -> context.enqueueWork(() ->" in packets),
        ("mounted control clamps both axes", "mount.input(p, Math.clamp(payload.forward, -1, 1), Math.clamp(payload.sideways, -1, 1), payload.sprint)" in packets),
        ("unmounted jump state routes to wingInput", "else Dragonborn.wingInput(p, payload.jump);" in packets),
        ("wingInput rejects missing activity, untransformed and passenger states", "if (a == null || a.form == 0 || player.isPassenger()) return;" in dragonborn),
        ("wingInput records held state and timestamp", "a.wingInput = held;" in dragonborn and "a.wingInputAt = now(player);" in dragonborn),
        ("wing movement requires reserve and a fresh held-input window", "a.lift > 0 && a.wingInput && a.wingInputAt + 7 > time && !p.isInWater() && !p.isFallFlying()" in powers and "!p.isPassenger() && a.rushEnd <= time && a.gripEnd <= time" in powers),
        ("reserve is consumed", "a.lift--;" in powers),
        ("movement cap and sink vary by dragon form", "double speed = a.form == 2 ? .93 : .67;" in powers and "double sink = a.form == 2 ? -.075 : -.14;" in powers),
        ("motion and fall-distance reset are applied", "motion(p, horizontal.add(0, Math.max(velocity.y, sink), 0));" in powers and "p.fallDistance = 0;" in powers),
    ]

def self_test():
    client = """mc.player.tickCount % 2 != 0
!(mc.player.getVehicle() instanceof DragonCompanion) && (pose == null || pose.state.form() == 0)
mc.screen == null ? direction(mc.options.keyUp.isDown(), mc.options.keyDown.isDown()) : 0
mc.screen == null ? direction(mc.options.keyLeft.isDown(), mc.options.keyRight.isDown()) : 0
mc.screen == null && mc.options.keyJump.isDown()
new DragonPackets.Ride((byte) forward, (byte) sideways, mc.options.keySprint.isDown(),
                mc.screen == null && mc.options.keyJump.isDown())"""
    packets = """record Ride(byte forward, byte sideways, boolean sprint, boolean jump)
buf.writeByte(v.forward); buf.writeByte(v.sideways); buf.writeBoolean(v.sprint); buf.writeBoolean(v.jump)
buf -> new Ride(buf.readByte(), buf.readByte(), buf.readBoolean(), buf.readBoolean())
registrar.playToServer(Ride.TYPE, Ride.CODEC, (payload, context) -> context.enqueueWork(() ->
mount.input(p, Math.clamp(payload.forward, -1, 1), Math.clamp(payload.sideways, -1, 1), payload.sprint)
else Dragonborn.wingInput(p, payload.jump);"""
    dragonborn = """if (a == null || a.form == 0 || player.isPassenger()) return;
a.wingInput = held;
a.wingInputAt = now(player);"""
    powers = """a.lift > 0 && a.wingInput && a.wingInputAt + 7 > time && !p.isInWater() && !p.isFallFlying()
!p.isPassenger() && a.rushEnd <= time && a.gripEnd <= time
a.lift--;
double speed = a.form == 2 ? .93 : .67;
double sink = a.form == 2 ? -.075 : -.14;
motion(p, horizontal.add(0, Math.max(velocity.y, sink), 0));
p.fallDistance = 0;"""
    results = checks_from(client, packets, dragonborn, powers)
    assert all(ok for _, ok in results), [name for name, ok in results if not ok]
    negative = checks_from(client, packets.replace("Math.clamp(payload.forward, -1, 1)", "payload.forward"), dragonborn, powers)
    assert not negative[9][1], "negative fixture must detect unclamped axis"
    negative = checks_from(client.replace("mc.screen == null && mc.options.keyJump.isDown()", "mc.options.keyJump.isDown()"), packets, dragonborn, powers)
    assert not negative[3][1], "negative fixture must detect ungated jump"
    negative = checks_from(client, packets, dragonborn, powers.replace("a.lift--;", ""))
    assert not negative[14][1], "negative fixture must detect missing reserve consumption"
    print(f"Wing-input contract self-test PASS: {len(results)} positive checks + 3 negative fixtures")

def main():
    if "--self-test" in sys.argv:
        self_test()
        return
    results = checks_from(CLIENT.read_text(), PACKETS.read_text(), DRAGONBORN.read_text(), POWERS.read_text())
    for name, ok in results:
        print(("PASS" if ok else "FAIL") + ": " + name)
    if not all(ok for _, ok in results):
        raise SystemExit(1)
    print(f"Dragonborn wing-input source contract PASS: {len(results)} checks")

if __name__ == "__main__":
    main()
