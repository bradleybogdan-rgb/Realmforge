#!/usr/bin/env python3
"""Verify exact Codex cooldown source provenance, compile, and execute its audit."""
from pathlib import Path
import subprocess
import tempfile

ROOT = Path(__file__).resolve().parents[1]
RULES = ROOT / "src/main/java/com/bannerclaim/ascendancy/dragonborn/DragonCodexRequestCooldownRules.java"
AUDIT = ROOT / "src/audit/java/com/bannerclaim/ascendancy/dragonborn/DragonCodexRequestCooldownAudit.java"
EXPECTED = {
    RULES: "fd596a0d3b53b90cd82978e0b1cab5d6a3de5021",
    AUDIT: "6a202e7380f59dd3c27bfda7aff44a8cd4b6c2e8",
}

def main():
    for path, expected in EXPECTED.items():
        actual = subprocess.run(["git", "hash-object", str(path)], cwd=ROOT, text=True, capture_output=True, check=True).stdout.strip()
        if actual != expected:
            raise AssertionError(f"source provenance mismatch: {path.relative_to(ROOT)} expected {expected}, got {actual}")
        print(f"PASS exact-source blob {path.relative_to(ROOT)} {actual}")
    with tempfile.TemporaryDirectory(prefix="codex-cooldown-audit-") as temp:
        out = Path(temp)
        subprocess.run(["javac", "--release", "21", "-d", str(out), str(RULES), str(AUDIT)], cwd=ROOT, check=True)
        subprocess.run(["java", "-cp", str(out), "com.bannerclaim.ascendancy.dragonborn.DragonCodexRequestCooldownAudit"], cwd=ROOT, check=True)
    print("PASS Codex cooldown exact-source Java 21 audit")

if __name__ == "__main__":
    main()
