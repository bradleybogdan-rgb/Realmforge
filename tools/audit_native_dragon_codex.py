#!/usr/bin/env python3
"""Source-contract audit for the read-only native multiplayer Dragonborn Codex."""
from pathlib import Path
import re, sys
ROOT=Path(__file__).resolve().parents[1]
NETWORK=ROOT/"src/main/java/com/bannerclaim/ascendancy/dragonborn/DragonCodexNetwork.java"
SCREEN=ROOT/"src/main/java/com/bannerclaim/ascendancy/dragonborn/DragonCodexScreen.java"
PROGRESS=ROOT/"src/main/java/com/bannerclaim/ascendancy/network/ProgressSync.java"
CLAIM_MAP=ROOT/"src/main/java/com/bannerclaim/ClaimMapNetwork.java"
COMMAND=ROOT/"src/main/java/com/bannerclaim/ascendancy/command/AscendancyCommands.java"
DRAGON=ROOT/"src/main/java/com/bannerclaim/ascendancy/dragonborn/Dragonborn.java"
def checks():
    network=NETWORK.read_text(encoding="utf-8")
    screen=SCREEN.read_text(encoding="utf-8")
    progress=PROGRESS.read_text(encoding="utf-8")
    claim_map=CLAIM_MAP.read_text(encoding="utf-8")
    command=COMMAND.read_text(encoding="utf-8")
    dragon=DRAGON.read_text(encoding="utf-8")
    tests=[
        ("request packet is registered server-bound", "playToServer(Request.TYPE" in network),
        ("snapshot packet is registered client-bound", "playToClient(Snapshot.TYPE" in network),
        ("request handler enqueues server work", "context.enqueueWork" in network),
        ("server verifies primary calling", "Dragonborn.CLASS.equals(progress.primary)" in network),
        ("server rejects dead players", "!player.isAlive()" in network),
        ("server rejects spectators", "player.isSpectator()" in network),
        ("snapshot uses current server View", "Dragonborn.view(player, progress)" in network),
        ("snapshot includes desk and research arrays", all(s in network for s in ["deskDimension","evidence","modulation","refinements","merit"])),
        ("fixed five-entry arrays", "for (int i = 0; i < 5; i++) buf.writeVarInt" in network),
        ("bounded prophecy decoder", "count > 5" in network),
        ("bounded strings", "readUtf(256)" in network and "writeUtf(text, 256)" in network),
        ("bounded text truncation preserves Unicode codepoints and pair boundaries", "value.codePointAt(end)" in network and "Character.charCount(codePoint)" in network and "value.substring(0, end)" in network),
        ("bounded text caps UTF-16 writeUtf units without splitting pairs", "end + chars > max" in network and "end < value.length()" in network and "Character.charCount(codePoint)" in network),
        ("payload copies arrays", all(s in network for s in ["evidence.clone()", "modulation.clone()", "refinements.clone()", "merit.clone()"])),
        ("request packet codec has no state fields", "StreamCodec.of((buf, value) -> {}, buf -> new Request())" in network),
        ("inbound array decoder is fixed-length and clamped", "int[] result = new int[5]" in network and "result[i] = clamp(buf.readVarInt(), 0, max)" in network),
        ("constructor bounds all four research arrays", all(s in network for s in ["evidence = bounded(evidence, 7)", "modulation = bounded(modulation, 3)", "refinements = bounded(refinements, 0x3FFFF)", "merit = bounded(merit, 12)"]))),
        ("cooldown keyed by player UUID", "LAST_REQUEST.getOrDefault(player.getUUID()" in network and "LAST_REQUEST.put(player.getUUID(), now)" in network),
        ("server sends only validated authoritative view", "Progress progress = Progress.load(player)" in network and "PacketDistributor.sendToPlayer(player, Snapshot.from(Dragonborn.view(player, progress)))" in network and "!player.isAlive()" in network and "player.isSpectator()" in network),
        ("snapshot constructor clamps scalar values", "chapter = clamp(chapter, 0, 4)" in network and "stage = clamp(stage, 0, 3)" in network),
        ("snapshot text bounded before encode", "boundedText(primary, 64)" in network and "boundedText(deskDimension, 128)" in network),
        ("refresh cooldown is bounded", "REQUEST_COOLDOWN_TICKS = 10" in network and "requestSnapshot(player)" in network),
        ("refresh cooldown clears on logout", "PlayerLoggedOutEvent" in network),
        ("client opens or refreshes screen", "new DragonCodexScreen(payload)" in network and "screen.update(payload)" in network),
        ("refresh request sends no state mutation", "PacketDistributor.sendToServer(new Request())" in network),
        ("screen uses chapter source metadata", "DragonCodex.CHAPTERS.get(selected)" in screen),
        ("screen opens on current server chapter", "snapshot.chapter()" in screen),
        ("screen is read-only", not re.search(r"sendCommand|\.manage\(|\.seal\(|\.unlock\(",screen)),
        ("screen refresh only uses request", "DragonCodexNetwork.request()" in screen),
        ("screen selection is bounded", "Math.clamp(snapshot.chapter(), 0, DragonCodex.CHAPTERS.size() - 1)" in screen),
        ("mouse selection only chooses fully visible rows", "my < bottom" in screen and "top + row * rowStep + rowHeight <= bottom" in screen),
        ("keyboard selection is limited to fully visible chapters", "Math.min(visibleChapterCount() - 1, selected + 1)" in screen),
        ("adaptive rows fit all five chapters at minimum panel height", "rowStep = Math.max(22, Math.min(34, (bottom - top) / DragonCodex.CHAPTERS.size()))" in screen and "rowHeight = Math.min(28, rowStep - 2)" in screen),
        ("bounds clamp existing selection after resize", "selected = Math.min(selected, visibleChapterCount() - 1)" in screen),
        ("visible-row count uses same adaptive render predicate", "top + i * rowStep + rowHeight > bottom" in screen and "break;" in screen),
        ("DragonPackets is registered through the ascendancy registrar", "DragonPackets.register(registrar)" in progress),
        ("DragonPackets is not duplicated in ClaimMapNetwork registrar", "DragonPackets.register(registrar)" not in claim_map),
        ("payload registration called", "DragonCodexNetwork.register(registrar)" in progress),
        ("shared payload protocol bumped to 12", 'event.registrar("12")' in progress and 'event.registrar("11")' not in progress),
        ("command falls back to native snapshot", "DragonCodexNetwork.send(p)" in command),
        ("desk interaction falls back to native snapshot", "DragonCodexNetwork.send(p)" in dragon),
        ("native fallback retains WebGUI attempt", "ClaimEvents.openDragonCodex(p)" in dragon and "ClaimEvents.openDragonCodex(p)" in command),
    ]
    return tests
def self_test():
    synthetic='public static void sample(){String s="}"; /* { */ if(true){ } }'
    depth=0
    for ch in synthetic:
        if ch=="{": depth+=1
        elif ch=="}": depth-=1
    assert depth==0
    items = checks()
    names = [name for name, _ in items]
    assert len(items) == 42, f"expected 42 source-contract predicates, found {len(items)}"
    assert len(set(names)) == len(names), "duplicate source-contract predicate names"
    assert all(name and isinstance(ok, bool) for name, ok in items), "invalid predicate shape"
    print(f"PASS audit self-test; {len(items)} source-contract predicates loaded")
def main():
    if "--self-test" in sys.argv: self_test(); return 0
    failed=[]
    for name,ok in checks():
        print(("PASS " if ok else "FAIL ")+name)
        if not ok: failed.append(name)
    print(f"{len(checks())-len(failed)}/{len(checks())} source-contract checks passed")
    return 1 if failed else 0
if __name__=="__main__": raise SystemExit(main())
