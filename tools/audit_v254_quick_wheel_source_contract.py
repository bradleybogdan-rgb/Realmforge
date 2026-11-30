#!/usr/bin/env python3
"""Source contract for the recovered v25.4 five-command Commander quick wheel."""
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
CONTRACT = ROOT / "src/main/java/com/bannerclaim/V254WheelContract.java"
SCREEN = ROOT / "src/main/java/com/bannerclaim/V254QuickWheelScreen.java"
COMMANDER = ROOT / "src/main/java/com/bannerclaim/RegimentWheelScreen.java"
BRIDGE = ROOT / "src/main/java/com/bannerclaim/RegimentCommandBridge.java"

checks = 0
def require(ok, label):
    global checks
    checks += 1
    if not ok:
        raise AssertionError(label)
    print("PASS " + label)

contract = CONTRACT.read_text(encoding="utf-8")
screen = SCREEN.read_text(encoding="utf-8")
commander = COMMANDER.read_text(encoding="utf-8")
bridge = BRIDGE.read_text(encoding="utf-8")

require('new Choice("guard", "Guard", List.of("hold", "behavior_defensive"), false, true)' in contract, "guard translation")
require('new Choice("stay", "Stay", List.of("hold", "behavior_hold"), false, true)' in contract, "stay translation")
require('new Choice("follow", "Follow (pending)", List.of(), false, false)' in contract, "follow explicitly gated")
require('new Choice("hunt", "Hunt", List.of("behavior_offensive", "attack"), false, true)' in contract, "hunt translation")
require('new Choice("targets", "Targets", List.of(), true, true)' in contract, "targets cycle contract")
require('V254WheelContract.main()' in screen and 'V254WheelContract.angleDegrees(i)' in screen, "screen uses five-sector contract")
require('button.active=choice.enabled() && RegimentLabClient.selectedRegimentCount()>0;' in screen, "selection/choice gating")
require('V254TargetsClient.next(null)' in screen, "targets action stays client-side")
require('RegimentLabClient.order(command)' in screen, "existing commander order transport")
require('new RegimentWheelScreen()' in screen and 'ESC: Commander' in screen, "close returns to Commander")
require('isPauseScreen(){return false;}' in screen, "quick screen does not pause world")
require('{"Quick Commands","v254_quick_wheel"}' in commander, "Commander entry")
require('action.equals("v254_quick_wheel")' in commander and 'new V254QuickWheelScreen()' in commander, "Commander opens quick screen")
require('regimentOwnedBy(player,order.company())' in bridge, "existing owner gate")
require('"behavior_hold"' in bridge and '"behavior_defensive"' in bridge and '"behavior_offensive"' in bridge and '"attack"' in bridge and '"hold"' in bridge, "existing server order allowlist")
require('PatrolManager.commanderAttackMode' in bridge, "attack mode remains server-authoritative")
require('PacketDistributor' not in screen and 'SavedData' not in screen and 'CompoundTag' not in screen, "screen introduces no save or packet schema")
require('PacketDistributor' not in contract and 'SavedData' not in contract and 'CompoundTag' not in contract, "contract introduces no save or packet schema")
print(f"V254 quick-wheel source contract passed: {checks} assertions")
