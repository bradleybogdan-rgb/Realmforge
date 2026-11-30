#!/usr/bin/env python3
"""Static contract audit for persisted owner-follow dispatch in the current UnifiedWheel."""
from pathlib import Path
import sys

ROOT = Path(__file__).resolve().parents[1]
PM = ROOT / "src/main/java/com/bannerclaim/PatrolManager.java"
BRIDGE = ROOT / "src/main/java/com/bannerclaim/RegimentCommandBridge.java"
WHEEL = ROOT / "src/main/java/com/bannerclaim/UnifiedWheelServer.java"

def block_after(source, marker):
    start = source.find(marker)
    if start < 0:
        return None
    opening = source.find("{", start)
    if opening < 0:
        return None
    depth = 0
    quote = None
    escaped = False
    line_comment = False
    block_comment = False
    for i in range(opening, len(source)):
        ch = source[i]
        nxt = source[i+1] if i+1 < len(source) else ""
        if line_comment:
            if ch == "\n": line_comment = False
            continue
        if block_comment:
            if ch == "*" and nxt == "/":
                block_comment = False
                continue
            continue
        if quote:
            if escaped: escaped = False
            elif ch == "\\": escaped = True
            elif ch == quote: quote = None
            continue
        if ch == "/" and nxt == "/": line_comment = True; continue
        if ch == "/" and nxt == "*": block_comment = True; continue
        if ch in ('"', "'"): quote = ch; continue
        if ch == "{": depth += 1
        elif ch == "}":
            depth -= 1
            if depth == 0: return source[start:i+1]
    return None

def contract(pm, bridge, wheel):
    follow = block_after(pm, "static boolean commanderFollowOwner(ServerPlayer player,UUID regiment)")
    maintain = block_after(pm, "private static void maintainOwnerFollow(MinecraftServer server,State saved,Patrol p)")
    begin = block_after(pm, "private static void beginPatrolRoute")
    apply = block_after(pm, "private static boolean applyRouteCommand")
    cancel = block_after(pm, "static void cancelCommanderRoute")
    attack = block_after(pm, "static void commanderAttackMode")
    tick = block_after(pm, "static void onTick(ServerTickEvent.Post event)")
    bridge_body = block_after(bridge, "static void command(ServerPlayer player,RegimentCommandPayload order)")
    wheel_body = block_after(wheel, "public static boolean handle(ServerPlayer var0, RegimentCommandPayload var1)")
    follow_dispatch = block_after(wheel_body or "", 'var8.equals("follow")')
    tick_wheel = block_after(wheel, "public static void tick(Post var0)")
    return [
        ("saved follow field", "boolean followOwner;" in pm),
        ("legacy-save default read", 'p.followOwner=t.getBoolean("rfFollowOwner");' in pm),
        ("optional true-only write", 'if(p.followOwner)t.putBoolean("rfFollowOwner",true);' in pm),
        ("owner-only initiation", follow is not None and "player.getUUID().equals(p.owner)" in follow),
        ("same-dimension initiation", follow is not None and "p.dimension.equals(player.serverLevel().dimension().location().toString())" in follow),
        ("combat blocks initiation", follow is not None and "inCombat(player.server,saved,p)" in follow),
        ("follow flag set", follow is not None and "p.followOwner=true" in follow),
        ("server-derived owner", maintain is not None and "server.getPlayerList().getPlayer(p.owner)" in maintain),
        ("dimension and border validation", maintain is not None and "p.dimension.equals(" in maintain and "getWorldBorder().isWithinBounds(destination)" in maintain),
        ("policy helper governs movement", maintain is not None and "RegimentFollowRules.decide(" in maintain),
        ("no teleport/chunk-ticket movement", maintain is not None and all(x not in maintain for x in ("teleportTo(","forceChunk","addRegionTicket","getChunk("))),
        ("scheduled on strategic cadence", tick is not None and "if(server.overworld().getGameTime()%40!=0)return;" in tick and "maintainOwnerFollow(server,s,p)" in tick),
        ("manual begin-route cancels follow", begin is not None and "p.followOwner=false" in begin),
        ("loop-close cancels follow", apply is not None and "p.followOwner=false" in apply and "p.patrolLoop=true" in apply),
        ("queue cancels follow", apply is not None and "p.followOwner=false" in apply and "p.patrolRoute.add(destination)" in apply),
        ("hold/route cancellation", cancel is not None and "p.followOwner=false" in cancel),
        ("attack order cancels follow", attack is not None and "if(attacking && p.followOwner)cancelCommanderRoute(player,p.id)" in attack),
        ("encamp cancels follow", "p.followOwner=false;\n                p.order=Order.ENCAMP;" in pm),
        ("server action whitelist", bridge_body is not None and '"follow_owner"' in bridge_body),
        ("server dispatch invokes saved follow", bridge_body is not None and "PatrolManager.commanderFollowOwner" in bridge_body),
        ("server ownership/range validation precedes dispatch", bridge_body is not None and "PatrolManager.regimentOwnedBy(player,order.company())" in bridge_body and "mob.distanceToSqr(player)>256*256" in bridge_body),
        ("wheel follow action routed to server follow", follow_dispatch is not None and '"follow_owner"' in follow_dispatch and "RegimentCommandBridge.command" in follow_dispatch),
        ("follow no longer enters transient map", follow_dispatch is not None and "REGIMENTS.put" not in follow_dispatch and "REGIMENTS.remove" in follow_dispatch),
        ("hunt cancels follow route", wheel_body is not None and "PatrolManager.cancelCommanderRoute(var0,var1.company())" in wheel_body),
        ("transient follow tick removed", tick_wheel is not None and 'var15.mode.equals("follow")' not in tick_wheel),
    ]

def self_test():
    pm = '''boolean followOwner; p.followOwner=t.getBoolean("rfFollowOwner"); if(p.followOwner)t.putBoolean("rfFollowOwner",true); static boolean commanderFollowOwner(ServerPlayer player,UUID regiment){ if(player.getUUID().equals(p.owner)&&p.dimension.equals(player.serverLevel().dimension().location().toString())&&inCombat(player.server,saved,p))p.followOwner=true;} private static void maintainOwnerFollow(MinecraftServer server,State saved,Patrol p){ServerPlayer owner=server.getPlayerList().getPlayer(p.owner); if(p.dimension.equals(owner.serverLevel().dimension().location().toString())&&owner.serverLevel().getWorldBorder().isWithinBounds(destination))RegimentFollowRules.decide(p); } private static void beginPatrolRoute(MinecraftServer server,Patrol p,BlockPos destination,boolean attackMove){p.followOwner=false;} private static boolean applyRouteCommand(MinecraftServer server,Patrol p,String action,BlockPos destination){p.followOwner=false;p.patrolLoop=true;p.followOwner=false;p.patrolRoute.add(destination);} static void cancelCommanderRoute(ServerPlayer player,UUID regiment){p.followOwner=false;} static void commanderAttackMode(ServerPlayer player,UUID regiment,boolean attacking){if(attacking && p.followOwner)cancelCommanderRoute(player,p.id);} static void onTick(ServerTickEvent.Post event){if(server.overworld().getGameTime()%40!=0)return;maintainOwnerFollow(server,s,p);} p.followOwner=false; p.order=Order.ENCAMP;'''
    bridge = '''static void command(ServerPlayer player,RegimentCommandPayload order){ if(!Set.of("follow_owner").contains(action))return; if(!PatrolManager.regimentOwnedBy(player,order.company()))return; for(Mob mob:members){if(mob.distanceToSqr(player)>256*256)return;} if(BannerAI.routed(key))return; if(action.equals("follow_owner"))PatrolManager.commanderFollowOwner(player,order.company()); }'''
    wheel = '''public static boolean handle(ServerPlayer var0, RegimentCommandPayload var1){String var8=var2.substring(3);if(var8.equals("follow")){RegimentCommandBridge.command(var0,new RegimentCommandPayload(var1.company(),"follow_owner",var1.destination()));REGIMENTS.remove(var1.company());return true;} if(var8.equals("hunt")){PatrolManager.cancelCommanderRoute(var0,var1.company());} } public static void tick(Post var0){if(var15.mode.equals("hunt")){}}'''
    results=contract(pm,bridge,wheel)
    assert all(results), "self-test source contract failed: "+repr(results)
    assert block_after("void x(){ if(true){return;} }","void x()") is not None
    print("owner-follow source audit self-test passed: "+str(len(results)+1)+" assertions")

def main():
    if "--self-test" in sys.argv:
        self_test()
        return
    pm=PM.read_text(encoding="utf-8")
    bridge=BRIDGE.read_text(encoding="utf-8")
    wheel=WHEEL.read_text(encoding="utf-8")
    results=contract(pm,bridge,wheel)
    failures=[name for name,okay in results if not okay]
    for name,okay in results: print(("PASS" if okay else "FAIL")+": "+name)
    if failures: raise SystemExit("Owner-follow contract failed: "+", ".join(failures))
    print("owner-follow source contract passed: "+str(len(results))+" predicates")

if __name__=="__main__":
    main()
