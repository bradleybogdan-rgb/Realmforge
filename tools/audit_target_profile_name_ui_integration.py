#!/usr/bin/env python3
"""Source contract + isolated Java 21 harness for codepoint-safe profile-name UI integration."""
from pathlib import Path
import hashlib, subprocess, tempfile

ROOT = Path(__file__).resolve().parents[1]
CLIENT = ROOT / "src/main/java/com/bannerclaim/V254TargetsClient.java"
SCREEN = ROOT / "src/main/java/com/bannerclaim/V254TargetsScreen.java"
HELPER = ROOT / "src/main/java/com/bannerclaim/TargetProfileNameInput.java"
AUDIT = ROOT / "src/audit/java/com/bannerclaim/TargetProfileNameInputAudit.java"
BUILD = ROOT / "build.gradle"
WORKFLOW = ROOT / ".github/workflows/source-build-and-traceability.yml"
RECORD = ROOT / "docs/change-records/2026-11-30-v254-profile-name-ui-integration.md"
checks = 0

def require(label: str, ok: bool) -> None:
    global checks
    checks += 1
    if not ok:
        raise AssertionError(label)

def blob_sha(path: Path) -> str:
    data = path.read_bytes()
    return hashlib.sha1(b"blob " + str(len(data)).encode() + b"\\0" + data).hexdigest()

def extract(source: str, marker: str) -> str:
    start = source.find(marker)
    if start < 0:
        raise AssertionError("missing method/block marker: " + marker)
    opening = source.find("{", start)
    if opening < 0:
        raise AssertionError("missing opening brace: " + marker)
    depth = 0
    for i in range(opening, len(source)):
        if source[i] == "{":
            depth += 1
        elif source[i] == "}":
            depth -= 1
            if depth == 0:
                return source[start:i+1]
    raise AssertionError("unterminated block: " + marker)

client = CLIENT.read_text(encoding="utf-8")
screen = SCREEN.read_text(encoding="utf-8")
helper = HELPER.read_text(encoding="utf-8")
audit = AUDIT.read_text(encoding="utf-8")
build = BUILD.read_text(encoding="utf-8")
workflow = WORKFLOW.read_text(encoding="utf-8")
record = RECORD.read_text(encoding="utf-8")

require("helper identity", blob_sha(HELPER) == "d71fb52ad2db790a3f6488f64c003c7832a3061a")
require("audit identity", blob_sha(AUDIT) == "f4a0d469571e1616c28b9d99e07eba30f0ab2d0d")
require("client loaded-name helper", "TargetProfileNameInput varName = new TargetProfileNameInput();" in client)
require("client load sanitation", "varName.set(var4.isEmpty() ? \\"Custom \\" + (var3 + 1) : var4);" in client)
require("client load normalized value", "new V254TargetsClient.Profile(varName.value())" in client)
require("old UTF-16 truncation removed", "var4.substring(0, Math.min(var4.length(), 30))" not in client)
require("client config keys retained", all(k in client for k in [\\"profile.\\", \\"count\\", \\"lastIndex\\"]))
require("screen input field", "private final TargetProfileNameInput nameInput=new TargetProfileNameInput();" in screen)
rename = extract(screen, "private void renamed(){")
new_profile = extract(screen, "private void newProfile(boolean copy){")
mouse = extract(screen, "@Override public boolean mouseClicked")
typed = extract(screen, "public boolean charTyped(char ch,int mods)")
pressed = extract(screen, "public boolean keyPressed(int key,int scan,int mods)")
require("rename commits bounded helper", "nameInput.commit().trim()" in rename)
require("rename uses codepoint normalizer", "TargetProfileStore.normalizedName(text)" in rename)
require("rename syncs display", "typedName=editing.name" in rename)
require("rename persists through existing client path", "V254TargetsClient.save()" in rename)
require("new profile initializes helper", "nameInput.set(next.name)" in new_profile and "typedName=nameInput.value()" in new_profile)
require("rename click initializes helper", "nameInput.set(editing.name)" in mouse and "typedName=nameInput.value()" in mouse)
require("typed characters use helper", "nameInput.append(ch)" in typed and "typedName=nameInput.value()" in typed)
require("old direct character length gate removed", "typedName.length()<30" not in typed)
require("backspace uses whole-codepoint helper", "nameInput.backspace()" in pressed and "typedName=nameInput.value()" in pressed)
require("enter commits", "key==257||key==335)renamed()" in pressed)
require("escape commits incomplete pair only", "typedName=nameInput.commit();typing=false" in pressed)
require("old UTF-16 backspace removed", "typedName.substring(0,typedName.length()-1)" not in pressed)
require("apply path retained", "V254TargetsClient.apply(target,3+i)" in screen)
require("existing isolated audit task retained", "auditTargetProfileNameInput" in build and "tasks.named('check')" in build)
require("integration contract wired", "audit_target_profile_name_ui_integration.py" in workflow)
require("record rollback section", "## Rollback / removal" in record)

# Compile and run the actual extracted rename/typing/backspace/commit methods against a
# small screen stub. This is not a NeoForge Screen compile or rendering test.
HARNESS = r\\"\\"\\"package com.bannerclaim;
class ScreenBase { boolean charTyped(char ch,int mods){return false;} boolean keyPressed(int key,int scan,int mods){return false;} }
class Minecraft { static final Minecraft INSTANCE=new Minecraft(); static Minecraft getInstance(){return INSTANCE;} void setScreen(Object screen){} }
class Profile { String name; Profile(String n){name=n;} }
class V254TargetsClient { static int saves; static void save(){saves++;} }
class TargetProfileStore { static String normalizedName(String value){String s=value.trim();int n=s.codePointCount(0,s.length());return n<=30?s:s.substring(0,s.offsetByCodePoints(0,30));} }
public final class TargetProfileNameUiHarness extends ScreenBase {
  final TargetProfileNameInput nameInput=new TargetProfileNameInput(); String typedName=""; boolean typing; Profile editing;
  void renamed(){ if(editing==null)return; String text=nameInput.commit().trim(); if(!text.isEmpty())editing.name=TargetProfileStore.normalizedName(text); typedName=editing.name; typing=false; V254TargetsClient.save(); }
  METHOD_RENAMED
  METHOD_TYPED
  METHOD_PRESSED
  static int assertions; static void check(boolean ok,String s){assertions++;if(!ok)throw new AssertionError(s);}
  public static void main(String[] args){
    TargetProfileNameUiHarness h=new TargetProfileNameUiHarness();h.typing=true;h.nameInput.set("A");
    check(h.charTyped('B',0),"ASCII append");check(h.typedName.equals("AB"),"display after append");
    check(h.charTyped('\\uD83D',0),"hold high surrogate");check(h.typedName.equals("AB"),"pending pair hidden");
    check(h.charTyped('\\uDE09',0),"complete pair");check(h.typedName.equals("AB\\uD83D\\uDE09"),"pair display");
    check(h.keyPressed(259,0,0),"backspace handled");check(h.typedName.equals("AB"),"pair backspace as one");
    check(!h.charTyped('\\n',0),"control rejected");check(h.typedName.equals("AB"),"control does not alter display");
    h.editing=new Profile("old");h.nameInput.set("draft");h.typing=true;check(h.charTyped('!',0),"append before enter");
    check(h.keyPressed(257,0,0),"enter handled");check(h.editing.name.equals("draft!"),"enter normalizes and commits");
    check(!h.typing&&V254TargetsClient.saves==1,"enter exits and saves");
    h.nameInput.set("xy");h.typing=true;check(h.charTyped('\\uD83D',0),"escape pending high");
    check(h.keyPressed(256,0,0),"escape handled");check(h.typedName.equals("xy")&&!h.typing,"escape discards incomplete pair");
    check(V254TargetsClient.saves==1,"escape does not save");
    h.nameInput.set("abc");h.typing=true;check(h.keyPressed(259,0,0),"backspace empty edit handled");check(h.typedName.equals("ab"),"backspace updates display");
    h.typing=false;check(!h.charTyped('z',0),"non-edit typing falls through");check(h.keyPressed(256,0,0),"outside edit Escape handled");
    System.out.println("Target-profile UI integration harness PASS: "+assertions+" assertions");
  }
}
\\"\\"\\" 
HARNESS = HARNESS.replace("METHOD_RENAMED", rename).replace("METHOD_TYPED", typed).replace("METHOD_PRESSED", pressed)
with tempfile.TemporaryDirectory(prefix="realmforge-profile-ui-") as tmp:
    temp = Path(tmp)
    java_file = temp / "TargetProfileNameUiHarness.java"
    java_file.write_text(HARNESS, encoding="utf-8")
    cmd = ["javac", "--release", "21", "-d", tmp, str(HELPER), str(java_file)]
    result = subprocess.run(cmd, capture_output=True, text=True)
    if result.returncode:
        raise AssertionError("javac failed:\\n" + result.stdout + result.stderr)
    run = subprocess.run(["java", "-cp", tmp, "com.bannerclaim.TargetProfileNameUiHarness"], capture_output=True, text=True)
    if run.returncode:
        raise AssertionError("UI harness failed:\\n" + run.stdout + run.stderr)
    print(run.stdout.strip())
print(f"TargetProfileName UI source contract PASS: {checks} checks")
