#!/usr/bin/env python3
"""Compile and execute extracted DragonGameplayV21 order methods against API stubs."""
from pathlib import Path
import argparse
import subprocess
import tempfile

STUBS = r'''import java.util.UUID;
import java.util.Map;
import java.util.HashMap;
class Component { final String text; Component(String s){text=s;} static Component literal(String s){return new Component(s);} }
class BlockPos { final int x,y,z; BlockPos(int x,int y,int z){this.x=x;this.y=y;this.z=z;} @Override public boolean equals(Object o){return o instanceof BlockPos b&&x==b.x&&y==b.y&&z==b.z;} }
class Level {}
class ServerLevel extends Level { final Map<Integer,Entity> entities=new HashMap<>(); Entity getEntity(int id){return entities.get(id);} }
class Player { final UUID id; Level l; Player(UUID id,Level l){this.id=id;this.l=l;} UUID getUUID(){return id;} Level level(){return l;} }
class ServerPlayer extends Player { int messages; String lastMessage; int saves; boolean staying; ServerPlayer(UUID id,Level l){super(id,l);} void sendSystemMessage(Component c){messages++;lastMessage=c.text;} }
class Entity { int id; boolean alive=true; double distance; BlockPos pos=new BlockPos(1,2,3); Entity(int id){this.id=id;} int getId(){return id;} boolean isAlive(){return alive;} double distanceToSqr(Player p){return distance;} BlockPos blockPosition(){return pos;} }
class DragonWarOrders { String mode="follow"; BlockPos anchor; int commands; String commandAction; void command(DragonCompanion d,String action,BlockPos p,String selected){commands++;commandAction=action;mode=action;anchor=p;} }
class DragonCompanion extends Entity { UUID owner; boolean rfSaddled; boolean targetNeutral; DragonWarOrders orders=new DragonWarOrders(); DragonCompanion(int id,UUID owner){super(id);this.owner=owner;} UUID getOwnerUUID(){return owner;} boolean rfTargetNeutral(){return targetNeutral;} void rfTargetNeutral(boolean b){targetNeutral=b;} }
class DragonResearch { boolean staying; void save(ServerPlayer p){p.saves++;p.staying=staying;} static DragonResearch load(ServerPlayer p){return new DragonResearch();} }
'''
TEST = r'''public class GuardOrderHarness {
 static int checks; static void check(boolean b,String m){checks++;if(!b)throw new AssertionError(m);}
 static ServerPlayer player(ServerLevel l){return new ServerPlayer(UUID.randomUUID(),l);}
 static DragonCompanion dragon(ServerLevel l,ServerPlayer p,int id,double dist){DragonCompanion d=new DragonCompanion(id,p.getUUID());d.distance=dist;l.entities.put(id,d);return d;}
 public static void main(String[] args){
  ServerLevel l=new ServerLevel();ServerPlayer p=player(l);DragonCompanion d=dragon(l,p,7,1024.0);d.pos=new BlockPos(13,42,-5);
  check(DragonGameplayV21.issueSelected(p,d,"HUNT_NEUTRAL"),"neutral intent handled at inclusive 32-block boundary");
  check("guard".equals(d.orders.mode),"neutral intent maps to guard mode");check(d.orders.anchor.equals(d.pos),"guard anchor uses companion current block");check(d.orders.commands==1&&"hold".equals(d.orders.commandAction),"guard resets orders via hold");check(p.saves==1&&p.staying,"guard saves research stay state");check(p.lastMessage.contains("guarding"),"guard-specific feedback");
  ServerLevel l2=new ServerLevel();ServerPlayer p2=player(l2);DragonCompanion d2=dragon(l2,p2,8,1024.01);check(!DragonGameplayV21.order(p2,8,CompanionAction.HUNT_NEUTRAL),"outside squared range rejected");check(d2.orders.commands==0&&p2.saves==0,"range rejection has no mutation");
  ServerLevel l3=new ServerLevel();ServerPlayer p3=player(l3);DragonCompanion d3=dragon(l3,p3,9,2);d3.owner=UUID.randomUUID();check(!DragonGameplayV21.order(p3,9,CompanionAction.HUNT_NEUTRAL),"wrong owner rejected");check(d3.orders.commands==0&&p3.saves==0,"owner rejection has no mutation");
  ServerLevel l4=new ServerLevel();ServerPlayer p4=player(l4);DragonCompanion d4=dragon(l4,p4,10,2);d4.alive=false;check(!DragonGameplayV21.order(p4,10,CompanionAction.HUNT_NEUTRAL),"dead companion rejected");
  ServerLevel l5=new ServerLevel();ServerPlayer p5=player(l5);check(!DragonGameplayV21.order(p5,99,CompanionAction.HUNT_NEUTRAL),"missing id rejected");
  ServerLevel l6=new ServerLevel();ServerPlayer p6=player(l6);DragonCompanion d6=dragon(l6,p6,11,2);p6.l=new Level();check(!DragonGameplayV21.order(p6,11,CompanionAction.HUNT_NEUTRAL),"non-server level rejected");
  ServerLevel l7=new ServerLevel();ServerPlayer p7=player(l7);DragonCompanion d7=dragon(l7,p7,12,2);check(DragonGameplayV21.order(p7,12,CompanionAction.FOLLOW),"follow accepted");check("follow".equals(d7.orders.mode)&&!p7.staying,"follow maps and clears staying");
  ServerLevel l8=new ServerLevel();ServerPlayer p8=player(l8);DragonCompanion d8=dragon(l8,p8,13,2);check(DragonGameplayV21.order(p8,13,CompanionAction.STAY),"stay accepted");check("stay".equals(d8.orders.mode)&&p8.staying,"stay maps and sets staying");
  ServerLevel l9=new ServerLevel();ServerPlayer p9=player(l9);DragonCompanion d9=dragon(l9,p9,14,2);check(DragonGameplayV21.order(p9,14,CompanionAction.HUNT_BOTH),"hunt both accepted");check("hunt".equals(d9.orders.mode),"hunt both maps to hunt");
  ServerLevel l10=new ServerLevel();ServerPlayer p10=player(l10);DragonCompanion d10=dragon(l10,p10,15,2);check(DragonGameplayV21.order(p10,15,CompanionAction.HUNT_ENEMIES),"hunt enemies handled");check(d10.targetNeutral,"hunt enemies toggles target-neutral setting");check(d10.orders.commands==0&&p10.saves==0,"target policy toggle doesn't alter mode/research");
  ServerLevel l11=new ServerLevel();ServerPlayer p11=player(l11);DragonCompanion d11=dragon(l11,p11,16,2);check(DragonGameplayV21.order(p11,16,CompanionAction.MOUNT),"unsaddled mount action consumed");check(p11.lastMessage.contains("saddle")&&d11.orders.commands==0,"mount warning no order mutation");
  ServerLevel l12=new ServerLevel();ServerPlayer p12=player(l12);DragonCompanion d12=dragon(l12,p12,17,2);check(!DragonGameplayV21.order(p12,17,CompanionAction.FLY),"fly unsupported by this order path");check(d12.orders.commands==0&&p12.saves==0,"unsupported action no mutation");
  System.out.println("Guard order extracted-source fixture: "+checks+" assertions passed");
 }
}
'''

def extract_block(source: str, marker: str) -> str:
    start = source.find(marker)
    if start < 0:
        raise AssertionError(f"missing source marker: {marker}")
    opening = source.find("{", start)
    if opening < 0:
        raise AssertionError(f"missing opening brace: {marker}")
    depth = 0
    for i in range(opening, len(source)):
        if source[i] == "{":
            depth += 1
        elif source[i] == "}":
            depth -= 1
            if depth == 0:
                return source[start:i+1]
    raise AssertionError(f"unbalanced source block: {marker}")

def run(root: Path) -> None:
    gameplay = (root / "src/main/java/com/bannerclaim/ascendancy/dragonborn/DragonGameplayV21.java").read_text(encoding="utf-8")
    packets = (root / "src/main/java/com/bannerclaim/ascendancy/dragonborn/DragonPackets.java").read_text(encoding="utf-8")
    owned = extract_block(gameplay, "static boolean owned(DragonCompanion")
    order = extract_block(gameplay, "public static boolean order(ServerPlayer")
    issue = extract_block(gameplay, "public static boolean issueSelected(ServerPlayer")
    enum = extract_block(packets, "enum CompanionAction")
    if "HUNT_NEUTRAL" not in enum:
        raise AssertionError("CompanionAction enum lacks HUNT_NEUTRAL")
    java = STUBS + "\n" + enum + "\nclass DragonGameplayV21 {\n" + owned + "\n" + order + "\n" + issue + "\n}\n" + TEST
    with tempfile.TemporaryDirectory(prefix="realmforge-guard-order-") as tmp:
        tmp = Path(tmp)
        source = tmp / "GuardOrderHarness.java"
        source.write_text(java, encoding="utf-8")
        subprocess.run(["javac", "--release", "21", "-d", str(tmp), str(source)], check=True)
        subprocess.run(["java", "-cp", str(tmp), "GuardOrderHarness"], check=True)

def main() -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("--root", type=Path, default=Path(__file__).resolve().parents[1])
    args = ap.parse_args()
    run(args.root)
    return 0

if __name__ == "__main__":
    raise SystemExit(main())
