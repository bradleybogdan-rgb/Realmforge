REALMFORGE RIVERSTONE HOLDS L1-L4: SMALL REBUILD PATCH

1. Extract this ZIP to a new folder.
2. Copy your original Realmforge v25.4 TEST-VERIFYFIX JAR (the one you originally uploaded to ChatGPT), OR the previous Riverstone L1-L3 TEST JAR, into that SAME folder.
3. If a previous FAILED attempt left a file named Realmforge-v25.4-Riverstone-Holds-L1-L4-Castle-Surface-TEST.jar in this folder, DELETE that incomplete COPY first (but do NOT delete your original source JAR).
4. Double-click Apply-Riverstone-L1-L4.cmd.
5. After it reports SUCCESS, use the new Realmforge-v25.4-Riverstone-Holds-L1-L4-Castle-Surface-TEST.jar file in your Minecraft mods folder. Remove the old version so you don't have two Realmforge JARs.
6. Backup your world first and test in a separate world. This hasn't been in-game tested.

The script copies your source JAR, replaces exactly 34 internal resources and verifies every replacement. It leaves the source JAR unchanged. It recognizes only exact known hashes of the original or previous L1-L3 test JAR, to avoid patching the wrong mod version.

When Windows asks whether to run the .cmd file, it is a local script for updating your copy of the JAR. You can inspect the .cmd and .ps1 source before running it.

FIX: This patch explicitly loads System.IO.Compression before System.IO.Compression.FileSystem, which resolves ZipArchiveMode on Windows PowerShell 5.1.
