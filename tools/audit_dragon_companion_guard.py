#!/usr/bin/env python3
"""Source-contract audit for the unified Dragon companion Guard order."""
from pathlib import Path
import sys

ROOT = Path(__file__).resolve().parents[1]
SERVER = ROOT / "src/main/java/com/bannerclaim/UnifiedWheelServer.java"
GAMEPLAY = ROOT / "src/main/java/com/bannerclaim/ascendancy/dragonborn/DragonGameplayV21.java"
ORDERS = ROOT / "src/main/java/com/bannerclaim/ascendancy/dragonborn/DragonWarOrders.java"
PACKETS = ROOT / "src/main/java/com/bannerclaim/ascendancy/dragonborn/DragonPackets.java"
ACTIONS = ROOT / "src/main/java/com/bannerclaim/UnifiedWheelActions.java"

def block_after(source, marker):
    start = source.find(marker)
    if start < 0:
        return None
    opening = source.find("{", start)
    if opening < 0:
        return None
    depth = 0
    for i in range(opening, len(source)):
        if source[i] == "{":
            depth += 1
        elif source[i] == "}":
            depth -= 1
            if depth == 0:
                return source[start:i+1]
    return None

def checks(server, gameplay, orders, packets, actions):
    handle = block_after(server, "public static boolean handle(ServerPlayer")
    guard = block_after(server, 'else if (var2.equals("unit_guard"))')
    order = block_after(gameplay, "public static boolean order(ServerPlayer")
    special = block_after(gameplay, "public static boolean specialTick(")
    issue_selected = block_after(gameplay, "public static boolean issueSelected(ServerPlayer")
    war_tick = block_after(orders, "boolean tick(DragonCompanion")
    packet_handler = block_after(packets, "registrar.playToServer(Order.TYPE")
    action_enum = block_after(packets, "enum CompanionAction")
    client = block_after(actions, "public static void command(Entity")
    client_compact = "".join(client.split()) if client else ""
    return [
        ("server command handler exists", handle is not None),
        ("guard dispatch block exists", guard is not None),
        ("guard calls the authoritative HUNT_NEUTRAL order", 'DragonGameplayV21.issueSelected(var0, var10, "HUNT_NEUTRAL")' in guard),
        ("guard no longer writes an unconsumed rf_wheel_order marker", "rf_wheel_order" not in guard),
        ("guard reports a rejected order to the player", guard is not None and 'if (!DragonGameplayV21.issueSelected(var0, var10, "HUNT_NEUTRAL"))' in guard and "Guard order failed: dragon must be alive and within 32 blocks." in guard),
        ("guard rejection is consumed after feedback", guard is not None and guard.rfind("return true;") > guard.find("Guard order failed:")),
        ("authoritative Dragon order retains 32-block range", order is not None and "var3.distanceToSqr(var0) > 1024.0" in order),
        ("guard dispatch remains inside the dragon ownership gate", handle is not None and handle.find("var10.belongsTo(var0.getUUID())") < handle.find(guard or "ZZZ")),
        ("entity range gate precedes dispatch", handle is not None and "var3.distanceToSqr(var0) > 16384.0" in handle and handle.find("var3.distanceToSqr(var0) > 16384.0") < handle.find(guard or "ZZZ")),
        ("authoritative order accepts HUNT_NEUTRAL", order is not None and "CompanionAction.HUNT_NEUTRAL" in order),
        ("guard order assigns the guard mode and anchor", order is not None and 'var12 = var9 ? "follow" : (var2 == CompanionAction.STAY ? "stay" : (var2 == CompanionAction.HUNT_NEUTRAL ? "guard" : "hunt"))' in order and "var3.orders.anchor = var3.blockPosition()" in order),
        ("guard mode is handled by specialTick", special is not None and '"guard".equals(var3)' in special),
        ("special order path is invoked before legacy tick", war_tick is not None and "DragonGameplayV21.specialTick(this, var1, var2)" in war_tick),
        ("Order payload handler routes to companionOrder", packet_handler is not None and "Dragonborn.companionOrder(player,payload.entity,payload.action)" in packet_handler),
        ("specific companion wheel emits unit_guard intent", client is not None and 'var1.equals("guard")' in client and 'send(var7.getUUID(),"unit_guard",playerPos())' in client_compact),
        ("selected-dragon wheel emits unit_guard intent", client is not None and 'sendSelected("unit_guard",playerPos())' in client_compact),
        ("issueSelected wrapper converts the action to CompanionAction", issue_selected is not None and "CompanionAction.valueOf(var2)" in issue_selected and "order(var0, var1.getId()" in issue_selected),
        ("CompanionAction enum includes HUNT_NEUTRAL", action_enum is not None and "HUNT_NEUTRAL" in action_enum),
    ]

def self_test():
    fake_server = '''public static boolean handle(ServerPlayer var0){ if (var3 == null || var3.distanceToSqr(var0) > 16384.0) return true; else if (var10 instanceof DragonCompanion) { if (!var10.belongsTo(var0.getUUID())) return true; else if (var2.equals("unit_guard")) { if (!DragonGameplayV21.issueSelected(var0, var10, "HUNT_NEUTRAL")) { var0.sendSystemMessage(Component.literal("Guard order failed: dragon must be alive and within 32 blocks.")); } return true; } } }'''
    fake_gameplay = '''public static boolean order(ServerPlayer var0, int var1, CompanionAction var2){ if (var3 == null || var3.distanceToSqr(var0) > 1024.0) return false; if (var2 == CompanionAction.HUNT_NEUTRAL) { boolean var9 = false; String var12 = var9 ? "follow" : (var2 == CompanionAction.STAY ? "stay" : (var2 == CompanionAction.HUNT_NEUTRAL ? "guard" : "hunt")); var3.orders.anchor = var3.blockPosition(); } } public static boolean specialTick(){ if ("guard".equals(var3)) return true; } public static boolean issueSelected(ServerPlayer var0, DragonCompanion var1, String var2){ return order(var0, var1.getId(),CompanionAction.valueOf(var2)); }'''
    fake_orders = '''boolean tick(DragonCompanion var1, ServerLevel var2){ return DragonGameplayV21.specialTick(this, var1, var2) ? true : rf$oldTick(var1, var2); }'''
    fake_packets = '''registrar.playToServer(Order.TYPE,Order.CODEC,(payload,context)->context.enqueueWork(()->{if(context.player() instanceof ServerPlayer player) Dragonborn.companionOrder(player,payload.entity,payload.action);})); enum CompanionAction { HUNT_NEUTRAL; }'''
    fake_actions = '''public static void command(Entity var0, String var1, boolean var2){ if(var0 instanceof DragonCompanion var7){if(var1.equals("guard")) send(var7.getUUID(), "unit_guard", playerPos());} else if(var2 && var0 == null && RegimentLabClient.hasSelectedDragon()){switch(var1){case "guard":sendSelected("unit_guard", playerPos());break;}} }'''
    items = checks(fake_server, fake_gameplay, fake_orders, fake_packets, fake_actions)
    failed = [name for name, ok in items if not ok]
    for name, ok in items:
        print(("PASS " if ok else "FAIL ") + name)
    assert len(items) == 18 and not failed, failed
    print("PASS audit self-test fixture (18/18 predicates)")

def main():
    if "--self-test" in sys.argv:
        self_test()
        return 0
    sources = [SERVER, GAMEPLAY, ORDERS, PACKETS, ACTIONS]
    if any(not p.is_file() for p in sources):
        print("FAIL missing required source files")
        return 2
    items = checks(*(p.read_text(encoding="utf-8") for p in sources))
    failed = []
    for name, ok in items:
        print(("PASS " if ok else "FAIL ") + name)
        if not ok:
            failed.append(name)
    print(f"{len(items)-len(failed)}/{len(items)} source-contract predicates passed")
    return 1 if failed else 0

if __name__ == "__main__":
    raise SystemExit(main())
