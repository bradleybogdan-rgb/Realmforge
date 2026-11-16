# 2026-11-15 — Five-command v25.4 quick wheel source integration

**Status:** Authored on stacked recovery branch. Java 21 contract and layout tests passed; **not** a complete or verified original v25.4 UnifiedWheel implementation.
**Date (UTC):** 2026-11-16 (initiated Nov 15 America/Edmonton)
**Issue / PR / source commit:** The source integration branch descends from PR #50 and integrates PR #48's original five-slice helpers; see GitHub PR for exact commit.
**Resulting artifact:** No verified playable JAR; no binary release.

## Intent / requested behavior

Recover the original five main v25.4 commands (Guard, Stay, Follow, Hunt, Targets) into the current source-backed player Commander, without losing existing formations, battalions and editor functionality. Consolidate previously recovered PR #48 helper code and PR #50 target-policy client into a single source tree.

## Before and after

Before: only the older Commander main menu was available in the source; the original five-sector command layout and world patrol-start marker lived in separate draft PR #48. Now Commander main offers "Quick Commands" opening a distinct five-button radial page. Guard maps to the existing server-validated hold + defensive orders; Stay maps to hold + hold-behavior; Hunt maps to offensive behavior + attack mode. Targets cycles the existing local built-in or saved custom profiles, opening their editor at the end of the cycle. Follow is displayed but **disabled**, because a continuous-follow virtual/physical patrol order has not been reconstructed. ESC returns to the original Commander menu. This intentionally does not recreate the exact 2048px slice textures or the original companion command-wheel implementation.

## Files and systems touched

- New \`V254WheelContract.java\`: source-backed main commands, safety-state and server-order translations.
- New \`V254QuickWheelScreen.java\`: five button radial view of the approved actions.
- New \`V254WheelContractAudit.java\`: standalone 27-assertion audit on Java 21.
- Modified \`RegimentWheelScreen.java\`: additional entry into Quick Commands, preserves all former options.
- Modified \`RegimentLabClient.java\`: merges original PR #48's non-destructive route marker and line method visibility with PR #50 selectedIds.
- Imported unchanged original PR #48 helpers: \`V251WheelLayout\`, \`V25WheelText\`, \`V254PatrolMarker\`, \`V251WheelLayoutAudit\` and associated dated change record.
- Modified \`build.gradle\` registers both layout and new contract audits as normal \`check\` dependencies.
- Original patch archive \`recovery/2026-11-v254-command-wheel/authored/\` remains unmodified.

## Save and network compatibility

No new packet IDs or data keys are introduced here. Player-regiment actions use existing \`RegimentCommandPayload\`, validated by \`RegimentCommandBridge\` and \`PatrolManager\` from PR #49. Target cycling uses local \`V254TargetsClient\` from PR #50 and owner-checked server actions. No new world data migration or entity registry changes; PR #49's packet length and target-NBT changes still require compatible client/server builds and world backups. This shell is **not** wired to companions or Dragonborn AI, which remain missing from buildable main.

## Tests and results

- \`javac --release 21\` and \`java com.bannerclaim.V254WheelContractAudit\`: **27 assertions passed** (five choices/order, 72-degree layout, command translations, disabled unsafe Follow, Targets cycling).
- \`javac --release 21\` and \`java com.bannerclaim.V251WheelLayoutAudit\`: **23 assertions passed**, independently verifying recovered original 5-sector/8-submenu math.
- Full NeoForge 1.21.1 Gradle build and client GUI launch: **not verified**; prior GitHub Actions runs failed before runners were assigned. No claims of gameplay, texture, shader, world save or multiplayer correctness.
- Important follow-up: command sequencing, menu button hitboxes, configured keyboard gesture, continuous Follow AI, original textures and entity-companion command-wheel are not verified or implemented.

## Artifact provenance

Parent source: PR #50 branch commit \`29521a929727a8a0b88a78ec19a30b41641c4eaf\`. Integrated source evidence: PR #48 branch commit \`2b7c4c6deb3e654f38d3ed5d5ac0a2a592982bac\`. Java 21 local test output recorded above. Original v25.4 Riverstone test JAR SHA-256 \`57dd2e2a1ea3c53b31f9ca330f9dff3f482b3cd7f81847620b9dbf2dbe59f82a\`. No verified JAR was produced.

## Rollback / removal

Revert the integration PR's changes to quick-wheel source, menu entry and audit, plus original PR #48 imported assets/helpers if later abandoned; do not remove the source-backed target policy/client dependencies of PR #49/#50 without their own migration plan. If later replacing this shell with the actual recovered UnifiedWheelScreen, preserve old Commander access and ensure all selected regiment commands resolve. Saved player-target policies remain valid after removal.
