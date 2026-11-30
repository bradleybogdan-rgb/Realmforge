# 2026-11-30 — Recover bounded RFH1 parser source

**Status:** Isolated pure-Java source recovery. No construction, terrain or world-save runtime path is activated.  
**Baseline main:** \`d57b96235db2b21167a4d517b2594bdfaddb888c\`.  
**Branch:** \`recovery/rfh1-bounded-reader-current-main-2026-11-30\`.

## Intent / requested behavior

Recover the exact bounded RFH1 reader source required by existing V80a Ledger/Holding references. The reader remains Minecraft-independent and does not load or place blocks. The 264-fixture transfer and the construction/terrain runtime remain incomplete; this increment deliberately does not enable them.

## Before and after

- **Before:** \`LedgerV94Ext\` referenced \`ArchitectureLabPlan\`, but main did not contain its source. Main compilation had baseline missing-source diagnostics for the reader and the larger Holding/V94 integration.
- **After (proposed):** the standalone parser source, exact-source contract, and deterministic Java 21 audit are added. The full mod remains blocked by unrelated missing Holding and V94 APIs; this does not claim a JAR.

## Files and systems touched

- \`src/main/java/com/bannerclaim/ArchitectureLabPlan.java\` — bounded reader, recovered from the V80a parser archive.
- \`src/audit/java/com/bannerclaim/ArchitectureLabPlanAudit.java\` — synthetic valid-pack, fuzz, and rejection audit.
- \`tools/audit_architecture_lab_plan_source_contract.py\` — exact source blob and invariant contract.
- \`.github/workflows/rfh1-plan-audit.yml\` — pinned Java 21 isolated workflow.
- This change record.

## Save and network compatibility

No NBT, SavedData, registry, packet, protocol, entity, progression, or migration changes. No terrain writes or block placements. This source only parses bounded RFH1 bytes; the reader is not wired into any new runtime construction path. The full fixture transfer remains missing 240 of 264 assets, and actual construction/terrain restoration remains unverified.

## Tests and results

- OpenJDK 21.0.12.1 exact recovered helper + isolated audit: **368,937 assertions passed**, including 20,000 deterministic valid-pack cases, index mapping, SHA readback, file-path reader, symlink refusal and malformed/bounds rejection.
- \`javac --release 21\` compilation and standalone execution passed locally.
- Hosted exact-source workflow and full source-build baseline comparison remain pending. No source-built JAR or in-world test is claimed.

## Artifact provenance

- RFH1 parser source archive SHA-256: \`5860ca7590c93a5e9f3f117b60d43cdedf2bbb7ce604c839330add0801af639e\`.
- Recovered parser Git blob: \`2192298aed805a8994f5653ba5bd8c5a4aa419af\`.
- Tested audit Git blob: \`65e6ad629418d0c564c18c65caaf71050680e9a6\`.
- Historical V80a source and full fixtures are preserved in recovery records. This is not a transplant of PR #143's runtime construction/terrain stack.

## Rollback / removal

Remove the parser source, audit, source-contract script, dedicated workflow and this record. No save cleanup or migration is required because no world/terrain path is activated.
