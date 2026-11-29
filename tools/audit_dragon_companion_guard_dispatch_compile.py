#!/usr/bin/env python3
"""Compile the extracted unified-wheel Guard dispatch block against a tiny API fixture."""
from pathlib import Path
import subprocess
import tempfile

ROOT = Path(__file__).resolve().parents[1]
SOURCE = ROOT / "src/main/java/com/bannerclaim/UnifiedWheelServer.java"

def extract_block(source: str, marker: str) -> str:
    start = source.find(marker)
    if start < 0:
        raise AssertionError(f"missing source marker: {marker}")
    brace = source.find("{", start)
    if brace < 0:
        raise AssertionError("missing opening brace")
    depth = 0
    for i in range(brace, len(source)):
        if source[i] == "{":
            depth += 1
        elif source[i] == "}":
            depth -= 1
            if depth == 0:
                return source[start:i + 1]
    raise AssertionError("unbalanced source block")

STUBS = r'''import java.util.UUID;
class Component { final String text; Component(String text){this.text=text;} static Component literal(String text){return new Component(text);} }
class ServerPlayer { final UUID id; int messages; String lastMessage; ServerPlayer(UUID id){this.id=id;} UUID getUUID(){return id;} void sendSystemMessage(Component c){messages++;lastMessage=c.text;} }
class DragonCompanion { final UUID id; DragonCompanion(UUID id){this.id=id;} }
class DragonGameplayV21 {
  static int calls; static UUID player, dragon; static String action, mode; static int anchor; static boolean accepted=true;
  static boolean issueSelected(ServerPlayer p, DragonCompanion d, String a){
    calls++; player=p.getUUID(); dragon=d.id; action=a;
    mode=a.equals("HUNT_NEUTRAL")?"guard":"other"; anchor=42; return accepted;
  }
}
'''

TEST = r'''public final class GuardDispatchCompileHarness {
  static int checks; static void check(boolean b,String m){checks++;if(!b)throw new AssertionError(m);}
  static boolean guard(ServerPlayer var0, DragonCompanion var10, String var2) {
    if (var2.equals("unit_guard")) { BODY }
    return false;
  }
  public static void main(String[] args){
    ServerPlayer p=new ServerPlayer(java.util.UUID.randomUUID()); DragonCompanion d=new DragonCompanion(java.util.UUID.randomUUID());
    check(guard(p,d,"unit_guard"),"Guard intent handled");
    check(DragonGameplayV21.calls==1,"one dispatch");
    check(DragonGameplayV21.player.equals(p.getUUID()),"player forwarded");
    check(DragonGameplayV21.dragon.equals(d.id),"dragon forwarded");
    check("HUNT_NEUTRAL".equals(DragonGameplayV21.action),"authoritative action");
    check("guard".equals(DragonGameplayV21.mode),"guard mode mapping fixture");
    check(DragonGameplayV21.anchor==42,"anchor fixture");
    check(p.messages==0,"successful Guard dispatch has no failure message");
    DragonGameplayV21.accepted=false;
    check(guard(p,d,"unit_guard"),"failed Guard order remains consumed");
    check(DragonGameplayV21.calls==2,"second dispatch attempted");
    check(p.messages==1,"failed order reports one message");
    check(p.lastMessage.contains("32 blocks"),"failure message explains authoritative range");
    check(!guard(p,d,"unit_follow"),"non-Guard intent not consumed");
    check(DragonGameplayV21.calls==2,"non-Guard intent does not dispatch");
    check(p.messages==1,"non-Guard intent does not add feedback");
    System.out.println("Guard dispatch compile fixture passed: "+checks+" assertions");
  }
}
'''

def main() -> int:
    source = SOURCE.read_text(encoding="utf-8")
    branch = extract_block(source, 'else if (var2.equals("unit_guard"))')
    opening = branch.find("{")
    body = branch[opening + 1 : -1].strip()
    compact = "".join(body.split())
    expected = 'if(!DragonGameplayV21.issueSelected(var0,var10,"HUNT_NEUTRAL")){var0.sendSystemMessage(Component.literal("Guardorderfailed:dragonmustbealiveandwithin32blocks."));}returntrue;'
    if compact != expected:
        raise AssertionError(f"unexpected Guard branch body: {compact}")
    with tempfile.TemporaryDirectory(prefix="realmforge-guard-compile-") as tmp:
        tmp = Path(tmp)
        java = tmp / "GuardDispatchCompileHarness.java"
        java.write_text(STUBS + TEST.replace("BODY", body) + "\n", encoding="utf-8")
        subprocess.run(["javac", "--release", "21", "-d", str(tmp), str(java)], check=True)
        subprocess.run(["java", "-cp", str(tmp), "GuardDispatchCompileHarness"], check=True)
    return 0

if __name__ == "__main__":
    raise SystemExit(main())
