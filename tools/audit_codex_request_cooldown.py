#!/usr/bin/env python3
"""Compile the exact pure-Java cooldown rules/audit and check Codex integration."""
from pathlib import Path
import subprocess
import tempfile
ROOT = Path(__file__).resolve().parents[1]
NETWORK = ROOT / "src/main/java/com/bannerclaim/ascendancy/dragonborn/DragonCodexNetwork.java"
RULES = ROOT / "src/main/java/com/bannerclaim/ascendancy/dragonborn/DragonCodexRequestCooldownRules.java"
AUDIT = ROOT / "src/audit/java/com/bannerclaim/ascendancy/dragonborn/DragonCodexRequestCooldownAudit.java"
def main():
    source = NETWORK.read_text(encoding="utf-8")
    expected = "DragonCodexRequestCooldownRules.isCoolingDown(now, previous, REQUEST_COOLDOWN_TICKS)"
    assert expected in source, "Codex request path does not use rewind-safe cooldown rules"
    assert "if (now - previous < REQUEST_COOLDOWN_TICKS) return;" not in source, "unsafe raw tick subtraction remains"
    with tempfile.TemporaryDirectory(prefix="codex-cooldown-audit-") as temp:
        out = Path(temp)
        subprocess.run(["javac", "--release", "21", "-d", str(out), str(RULES), str(AUDIT)], check=True)
        subprocess.run(["java", "-cp", str(out), "com.bannerclaim.ascendancy.dragonborn.DragonCodexRequestCooldownAudit"], check=True)
    print("Codex cooldown integration: exact source predicate and Java 21 audit passed")
if __name__ == "__main__":
    main()
