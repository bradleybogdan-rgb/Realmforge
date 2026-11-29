#!/usr/bin/env python3
"""Static contract audit for the V19 per-area storm electrocution sound path."""
from pathlib import Path
import re
import sys

ROOT = Path(__file__).resolve().parents[1]
RULES = ROOT / "src/main/java/com/bannerclaim/ascendancy/dragonborn/DragonStormGroundAudioRules.java"
AUDIO = ROOT / "src/main/java/com/bannerclaim/ascendancy/dragonborn/DragonStormGroundAudioV19.java"
BUILD = ROOT / "build.gradle"
WORKFLOW = ROOT / ".github/workflows/source-build-and-traceability.yml"
CHECKS = [
    (RULES, r"COOLDOWN_TICKS\\s*=\\s*55L", "55-tick constant"),
    (RULES, r"tick\\s*<\\s*lastTick", "clock rollback resets"),
    (RULES, r"Long\\.MAX_VALUE\\s*-\\s*COOLDOWN_TICKS", "overflow guard"),
    (RULES, r"Math\\.floor\\(x\\).*Math\\.floor\\(z\\)", "floor-based chunk mapping"),
    (AUDIO, r"new WeakHashMap<ServerLevel, Map<Long, Long>>", "weak level tracking"),
    (AUDIO, r"var2\\s*==\\s*Kind\\.STORM", "storm-only guard"),
    (AUDIO, r"DragonStormGroundAudioRules\\.chunkKey\\(var1\\.x, var1\\.z\\)", "shared chunk-key helper"),
    (AUDIO, r"DragonStormGroundAudioRules\\.shouldPlay\\(var3, var12\\)", "shared debounce helper"),
    (AUDIO, r"var11\\.size\\(\\)\\s*>\\s*256", "bounded per-level map"),
    (AUDIO, r"GROUND_ELECTROCUTE.*SoundSource\\.HOSTILE.*1\\.65F.*0\\.9F", "positional hostile electrocution sound"),
    (AUDIO, r"Kind\\.STORM\\s*\\?\\s*0\\s*:\\s*6", "storm-only particle suppression"),
    (BUILD, r"auditDragonStormGroundAudioRulesAudit", "Gradle check audit wiring"),
    (WORKFLOW, r"audit_dragonstorm_ground_audio_v19\\.py", "hosted source-contract wiring"),
]

def self_test() -> None:
    for _, pattern, _ in CHECKS:
        re.compile(pattern)
    fixture = "COOLDOWN_TICKS = 55L; tick < lastTick; Long.MAX_VALUE - COOLDOWN_TICKS; Math.floor(x) Math.floor(z)"
    assert all(re.search(pattern, fixture, re.DOTALL) for _, pattern, _ in CHECKS[:4])
    print(f"PASS: audit self-test; {len(CHECKS)} regexes compiled")

def main() -> int:
    if "--self-test" in sys.argv:
        self_test()
        return 0
    counter = 0
    for path, pattern, label in CHECKS:
        text = path.read_text(encoding="utf-8")
        counter += 1
        if not re.search(pattern, text, re.DOTALL):
            raise AssertionError(f"Contract failed: {label}")
    print(f"PASS: V19 storm-ground audio source contract {counter}/{counter}")
    return 0

if __name__ == "__main__":
    raise SystemExit(main())
