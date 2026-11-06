# Realmforge — source migration and identity compatibility

Date: 2026-11-06  
Upstream snapshot: `BannerClaims_Territory_and_Fortifications_Preview_Source.zip` (2026-11-03).  
Target repository: <https://github.com/bradleybogdan-rgb/Realmforge> (private).  
Minecraft: 1.21.1. NeoForge: 21.1.248 as configured in `gradle.properties`.

## What changed

- Visible mod name (`mod_name`) changed from `Banner Claim` to **Realmforge**.
- Mod JAR basename changed from `bannerclaim` to **realmforge** (Gradle `base.archivesName`).
- Branding labels in the English localization and user-facing Java strings were updated.
- The existing technical identity is **deliberately unchanged**: mod ID `bannerclaim`; `com.bannerclaim` Java package; resource namespace `bannerclaim`; original SavedData names, item IDs, commands, and network identifiers.
- Added `.gitignore` and a one-time GitHub upload helper.

## Why the mod ID was not changed

A NeoForge mod ID and its registry namespaces are a persistent part of saved worlds, existing item/block IDs, dependencies, and data packs. Changing `bannerclaim` to `realmforge` everywhere as a cosmetic rename could break existing worlds. A full ID migration is a separate, planned compatibility project with explicit remapping and real-world testing. **Do not change the internal ID as part of a cosmetic rebrand.**

## Migration status and testing

This is a **source preview**, not a verified compiled release. It includes the changes in the latest retrievable cumulative November 3 territory/fortifications preview. There may be newer local user edits that are not present in the archived source. Verify against your most recent local working tree before publishing to players or installing over a world. Back up worlds before testing. Use Java 21 and `gradlew.bat clean build` on Windows.

## Initial GitHub upload

On a Windows machine with Git installed and GitHub authentication configured:

1. Extract this source ZIP.
2. Open PowerShell in the extracted root directory.
3. Run `powershell -ExecutionPolicy Bypass -File .\scripts\upload_to_github.ps1`.
4. Open <https://github.com/bradleybogdan-rgb/Realmforge> and verify that `src/main/java`, `src/main/resources`, `build.gradle`, and `gradle.properties` are present.

The upload script clones the repository first, copies all source files into its working tree, commits them, and pushes the `main` branch. It does not store GitHub credentials. The GitHub account authorization happens through your installed Git credential manager or browser.

## Subsequent updates

GitHub `main` becomes the canonical source only **after** the initial upload is completed and verified. Changes developed through the ChatGPT GitHub connection can be read, reviewed, committed, and pushed to that repository when requested. Local edits made outside ChatGPT are **not automatically synchronized**: commit and push them using Git/GitHub Desktop. ChatGPT does not monitor files or commit changes in the background.
