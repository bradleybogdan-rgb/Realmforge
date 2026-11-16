# Realmforge — permanent recovery archive (November 15, 2026)

**Status:** Historical evidence and original source safely archived in GitHub; **not** a complete buildable reconstruction of the v25.4 JAR.

All archives reside under `recovery/` and **are not compiled as the running mod**. Their original bytes are independently verifiable by SHA-256. Source snippets appear as GitHub-browsable files alongside the raw source packages. The latest generated compiled JAR was **not** copied to `src/main` or declared source-equivalent.

| Purpose | GitHub repository relative path | SHA-256 |
| --- | --- | --- |
| Original v25.4 command-wheel source ZIP, original scripts, stubs, compiled patches, GUI PNGs | `recovery/2026-11-v254-command-wheel/original/Realmforge_Command_Wheel_Targets_V25.4_Source.zip` | `97039de040314fc5a934903d2c8b0b74a10a031089daa01292742fc6ebf97124` |
| Developer-authored portion of command-wheel source (six helper Java files, ASM patcher, tests, build scripts, docs) | `recovery/2026-11-v254-command-wheel/original/Realmforge_v25_4_AUTHORED_COMMAND_SOURCE_ONLY.zip` | `45ad351bdbf87adc06bee24cba546686e692ede0752fd6d2e23b2ae47d0bfcfa` |
| **All 885 first-party compiled class files** plus metadata, from the latest Riverstone v25.4 JAR | `recovery/2026-11-v254-command-wheel/binary/Realmforge_v25_4_ALL_OWN_CLASSES_BINARY_REFERENCE.zip` | `b15dca1cd71cb173752c38130f3de77c5a6c2b3c412d63c7672acece28d668d0` |
| Historical Dragonborn patch kits and extracted source (20 original packages, split in two binary-safe parts) | `recovery/2026-11-dragonborn/binary/Realmforge_Dragonborn_V3-V19_ARCHIVED_PATCH_SOURCES.zip.part01` + `.part02` | `1492401391190082268bbe1c4480db6e2d53ad63d84cb6dbb5d2083e45909602` (**reassembled ZIP**) |
| Historical Vampire Pass 09 Gradle project: 418 Java files plus build/text docs (no large textures) | `recovery/2026-11-vampire/binary/Realmforge_Vampire_Pass09_SOURCE_TEXT_ARCHIVE.zip` | `e6dbc4fb8566c6cdb584a8f04ec32961f51f178eb51018ac31340fd507a788e1` |

**Authoritative binary reference (external/test build):** `Realmforge-v25.4-Riverstone-Holds-L1-L4-Castle-Surface-TEST(1).jar`, original size 137,399,786 bytes, SHA-256 `57dd2e2a1ea3c53b31f9ca330f9dff3f482b3cd7f81847620b9dbf2dbe59f82a`. **The entire >100 MiB compiled JAR is not in GitHub**. GitHub retains its first-party class archive, original patch source, version history, hash and recovered Riverstone resources. This deliberately avoids the large binary dependency and Git size limits.

## Recovering the split Dragonborn archive

Linux/macOS/Git Bash:

```bash
cat recovery/2026-11-dragonborn/binary/Realmforge_Dragonborn_V3-V19_ARCHIVED_PATCH_SOURCES.zip.part0{1,2} > Realmforge_Dragonborn_V3-V19_ARCHIVED_PATCH_SOURCES.zip
sha256sum Realmforge_Dragonborn_V3-V19_ARCHIVED_PATCH_SOURCES.zip
```

Windows PowerShell (binary-safe; do not use `Get-Content` text concatenation):

```powershell
$prefix = 'recovery/2026-11-dragonborn/binary/Realmforge_Dragonborn_V3-V19_ARCHIVED_PATCH_SOURCES.zip'
$out = [IO.File]::Create('Realmforge_Dragonborn_V3-V19_ARCHIVED_PATCH_SOURCES.zip')
try {
  foreach ($part in @('part01','part02')) {
    $in = [IO.File]::OpenRead("$prefix.$part")
    try { $in.CopyTo($out) } finally { $in.Dispose() }
  }
} finally { $out.Dispose() }
Get-FileHash 'Realmforge_Dragonborn_V3-V19_ARCHIVED_PATCH_SOURCES.zip' -Algorithm SHA256
```

The two parts are each 1,704,184 bytes and must concatenate in order. The SHA-256 must match the table above before use.

## What is searchable in GitHub

- `recovery/2026-11-v254-command-wheel/authored/`: original source of the six v25.4 command helpers; `PatchV254.java` documents precise old-method hooks, plus original tests/build scripts.
- `recovery/2026-11-dragonborn/by-patch/`: source files and test/patch scripts as they appeared in their exact historical update kits, grouped by kit version. They are *not* all latest implementations; be careful when selecting between versions.
- `recovery/2026-11-vampire/binary/`: zip of the full historical Pass 09 Java source + docs for future revision/diff, **not** the latest complete build.
- `src/main/`: only code considered part of the actual Gradle build. Do not mechanically copy the above archived source into it.

## Additional source still preserved as unmerged GitHub branches

- [PR #24](https://github.com/bradleybogdan-rgb/Realmforge/pull/24): four-cannon company and physical regiment viewer.
- [PR #25](https://github.com/bradleybogdan-rgb/Realmforge/pull/25): wall-corner route recovery, based on #24.
- [PR #41](https://github.com/bradleybogdan-rgb/Realmforge/pull/41): Vampire core polish.
- [PR #42](https://github.com/bradleybogdan-rgb/Realmforge/pull/42): Dragonborn foundation and Codex.
- [PR #44](https://github.com/bradleybogdan-rgb/Realmforge/pull/44): Dragonborn predicted flight / Stonegrip, based on #42.

An unmerged PR is recoverable source **but not production code**. Review and integrate in dependency order, with tests.

## Reconciliation checklist

The checklist below describes the original recovery state. The later [v25.4 source change record](change-records/2026-11-15-v254-source-baseline.md) tracks the source import and verification.

1. Source-backed v25.4 command wheel: 6 authored Java classes recovered, but 15 other top-level classes plus existing-method changes still missing from `src/main`.
2. Source-backed Dragonborn: original V3–V19 patch kits and a compiled-class reference recovered; complete V21 behavior and runtime hooks still need authored source and code review.
3. Vampire and regiment feature branches remain unmerged; source already preserved in GitHub but needs review and integration tests.
4. Riverstone four universal NBT resources already match the test binary byte for byte; all related placement/save tests remain unverified.
5. Only call `main` fully up to date after a Java 21 / NeoForge 1.21.1 build, auditable source-only artifact creation, compatible save tests, and targeted in-game validation of the new commands and powers.
