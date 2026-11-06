# Realmforge

Minecraft **1.21.1 NeoForge** mod, formerly known as **Banner Claims**.

**Migration status (November 6, 2026): Initial GitHub source upload is still pending.** This is a bootstrap page for the private repository; the full source has been prepared in the companion `Realmforge_NeoForge_1.21.1_Full_Source.zip` file supplied in the ChatGPT conversation.

The renamed source was prepared from the November 3, 2026 `BannerClaims_Territory_and_Fortifications_Preview_Source.zip` cumulative preview. Full Gradle compilation and in-game testing have not been verified.

## Compatibility

The in-game display name and JAR basename are now **Realmforge**. The internal NeoForge mod ID remains `bannerclaim`, preserving existing Minecraft world registry identifiers, assets, data, and command names. Do not change the internal ID to `realmforge` without an explicit save migration.

## Initial upload

Download and extract the prepared ZIP on your Windows machine, open PowerShell at the extracted project root, and run:

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\upload_to_github.ps1
```

This requires [Git for Windows](https://git-scm.com/downloads/win) and GitHub authentication. The script clones this repository, imports the source, commits, and pushes to `main`; it does not store GitHub credentials.

After migration, the repository should contain `src/main/java`, `src/main/resources`, `build.gradle`, `gradle.properties`, and `REALMFORGE_MIGRATION.md`.

Future source updates can be committed through the connected GitHub integration when requested. Local file changes require committing and pushing from Git or GitHub Desktop; there is no automatic background synchronization.
