# V8.0a architecture lab — 2026-11-19

## Intent / requested behavior
Preserve the offline cultural holding catalogue and test a separate runtime placement lab.

## Before and after
Add opt-in bounded RFH1 placement and read-only clearance checks in a dedicated void dimension; expand catalogue to 264 fixtures across 22 cultures and four tiers.

## Files and systems touched
ArchitectureLab, ArchitectureLabPlan, ArchitectureLabCatalogueAudit, ClaimEvents claim guard, lab dimension, catalogue and lab documentation. No production NPC/player construction, Ledger or packets changed.

## Save and network compatibility
No existing save schema or packet changes. New experimental lab dimension; use disposable worlds. Interrupted placement can leave geometry.

## Tests and results
Original parser 30/30 plus 11 malformed rejects; expanded offline catalogue 264/264, 88/88 groups, 30 preserved digests, 11 malformed and eight corruption checks. Full NeoForge and live-world testing unverified.

## Artifact provenance
Base 179cca93460b302b3c3c75209fa947dcc1fb7e8f. No compiled JAR. External generator and fixture archives not yet completely transferred into Git.

## Rollback / removal
Revert lab changes if necessary. No placement rollback; discard disposable world after failure. Do not remove dimension from an existing save. Do not merge runtime changes before build and live tests pass.

## Original change note (preserved)
Intent: isolate experimental V7G.20 fixture placement from current construction. Adds ArchitectureLab, ArchitectureLabPlan, a void dimension, and a read-only ClaimEvents guard. No changes to NPC, player construction, Ledger, packets or claim creation. Java 21 fixture parser tested on 30 exports and 11 malformed packs; no NeoForge build or game runtime test. No compiled JAR. Test-only dimension, no rollback, discard disposable world after failure. Main remains untouched. Revert this branch if needed; do not merge until compilation and live tests pass. See docs/architecture-lab-v80a.md for operations.
