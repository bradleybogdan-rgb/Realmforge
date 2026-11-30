# 2026-11-30 — Recover bounded RFH1 parser source

**Status:** Merged as PR #157, merge commit \`a0cc7819ff3b6b917566c4d6ded08086284a29c8\`. Pure-Java source recovery; no construction, terrain or world-save runtime path is activated.  
**Baseline main:** \`d57b96235db2b21167a4d517b2594bdfaddb888c\`.  
**Recovery branch:** \`recovery/rfh1-bounded-reader-current-main-2026-11-30\`.

## Intent / requested behavior

Recover the bounded RFH1 reader source required by existing V80a Ledger/Holding references. The reader remains Minecraft-independent and does not load or place blocks. The 264-fixture transfer and the construction/terrain runtime remain incomplete; this increment deliberately does not enable them.

## Before and after

- **Before:** \`LedgerV94Ext\` referenced \`ArchitectureLabPlan\`, but main did not contain its source. Main compilation had baseline missing-source diagnostics for the reader and the larger Holding/V94 integration.
- **After (main):** the standalone parser source, exact-source contract, and deterministic Java 21 audit are merged. The full mod remains blocked by unrelated missing Holding and V94 APIs; this does not claim a JAR.

## Files and systems touched

- \`src/main/java/com/bannerclaim/ArchitectureLabPlan.java\` — bounded reader.
- \`src/audit/java/com/bannerclaim/ArchitectureLabPlanAudit.java\` — synthetic valid-pack, fuzz, and rejection audit.
- \`tools/audit_architecture_lab_plan_source_contract.py\` — exact source blob and invariant contract.
- \`.github/workflows/rfh1-plan-audit.yml\` — pinned Java 21 isolated workflow.
- This change record.

## Save and network compatibility

No NBT, SavedData, registry, packet, protocol, entity, progression, or migration changes. No terrain writes or block placements. This source only parses bounded RFH1 bytes; the reader is not wired into any new runtime construction path. The full fixture transfer remains missing 240 of 264 assets, and actual construction/terrain restoration remains unverified.

## Tests and results

- Local OpenJDK 21.0.12.1 audit copy: **368,937 assertions passed**, including 20,000 deterministic valid-pack cases, index mapping, SHA readback, file-path reader, symlink refusal and malformed/bounds rejection.
- Local audit copy includes an unused helper method absent from the exact PR audit blob; it does not participate in test execution. The exact branch audit is separately pinned.
- Hosted exact-source workflow [#46454380722](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/46454380722): **passed**. Source contract, Java 21 compilation, and exact-branch audit all passed.
- The first hosted audit attempt [#46454119824](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/46454119824) caught a missing try-with-resources parenthesis; it was corrected before the passing run.
- Full mod source-build run [#46454381076](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/46454381076) failed at compileJava on the existing Holding/V94 dependency gap. Baseline [#46451368056](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/46451368056): 44 diagnostics / 16 normalized unique errors. PR run: 42 diagnostics / 14 unique errors, **zero PR-only errors**, and the two missing \`ArchitectureLabPlan\` references were resolved.
- No source-built JAR or in-world test is claimed. Main's full source build remains blocked.

## Artifact provenance

- RFH1 parser archive reference SHA-256: \`5860ca7590c93a5e9f3f117b60d43cdedf2bbb7ce604c839330add0801af639e\`, matching the corrected parser file.
- Corrected parser Git blob: \`2192298aed805a8994f5653ba5bd8c5a4aa419af\`.
- Audit Git blob: \`bebdb2936e42d90dab7de3b0775b46d4acc2d36b\`.
- Historical V80a source and full fixtures are preserved in recovery records. This is not a transplant of PR #143's runtime construction/terrain stack.

## Rollback / removal

Revert merge commit \`a0cc7819ff3b6b917566c4d6ded08086284a29c8\` (or remove the parser source, audit, source-contract script and workflow in a documented revert). No save cleanup or migration is required because no world/terrain path is activated.
