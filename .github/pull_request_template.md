## What was requested and what changed?

Describe the actual before/after gameplay, UI, assets or server behavior. Explicitly distinguish source-backed implementation from an externally patched JAR.

## Reversible change record

Link the new `docs/change-records/YYYY-MM-DD-short-name.md`. List every affected source file, resource, command/packet, save key, ledger integration and dependency. Record any unmodified behavior that must remain.

## Validation

- [ ] Authored gameplay source is committed under `src/main/` rather than only a compiled JAR or `recovery/` archive.
- [ ] Build/audits complete using Java 21 and NeoForge 1.21.1, or the PR is clearly blocked.
- [ ] Tested against prior save/registration/packet compatibility where relevant.
- [ ] Tested in-game if the feature requires actual player interaction.
- [ ] Attach commit SHA, JAR SHA-256, and test evidence.
- [ ] No unreviewed overwrite of newer source or historical original patches.
- [ ] Rollback/removal instructions are explicit.

## Review / merge decision

State what remains unverified. Never advertise an externally patched binary as a build produced by `main`. Do not merge a gameplay feature into `main` while its code is missing or known uncompilable.
