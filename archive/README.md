# Realmforge historical artifact register

This branch is a **separate development archive**. The stable `main` source branch is not changed by adding catalog records here.

## Recording policy

- Preserve **every distinct Realmforge source snapshot, compiled Realmforge JAR, and simulation archive** with its original filename, date, size, SHA-256, and known source/build pairing.
- Store ZIP, JAR, and RAR **binaries as GitHub Release assets**, not as large ordinary Git commits. Link their release tag from the corresponding dated catalog.
- Use a *separate prerelease* for each archive batch. These are historical artifacts, **not approved game releases**.
- Record build verification and simulated-world evidence separately. Never present a source-only ZIP as a compiled JAR, or a simulation analysis as the raw simulation.
- Do not modify `main` or promote an experiment to the stable source without an explicit decision.
- Do not archive third-party mod dependencies or unrelated personal files.
- Do not add player credentials, tokens, secrets, or files with unintended sensitive information.
- **Do not claim a binary is backed up until the GitHub release actually lists the matching uploaded asset.** The catalog may initially say inventoried/pending.
- Keep old artifacts immutable; if rebuilt, give the revision a new filename/tag. Compare hashes to detect identical snapshots.
- If the build-to-simulation match is unverified, say so rather than guessing.

## Current inventory

[2026-11-06 artifacts and build/simulation associations](2026-11-06/ARTIFACTS.md)

**Upload status:** catalogued and SHA-256 verified locally; binary release uploads are pending a transfer using authenticated GitHub CLI. The GitHub connector presently supports Git text/blob writes but not direct release-asset uploads from uploaded files.

## Recommended per-build workflow

After each new build or simulation is supplied in a conversation, record original artifact, exact source revision or SHA if known, environment, result, and checksum. Then upload the artifact and its analysis to a versioned GitHub release, verify the asset is listed, and update this index. A future chat does **not** automatically trigger GitHub uploads without an active task or separate automation.

