# Larger architectural holding footprints

## Intent / requested behavior
NPC and player holdings should reserve sufficient land for the 22-culture catalogue. Founding 9x9; visuals at 9/12/16/20; max 20x20. Keep incremental paid claim expansion and Defensive Works prerequisites. Claim size grants no recurring income.

## Before and after
Previously claims founded at 3x3, advanced to 6/9/12, with a 12 maximum. New holdings start at 9x9 and use the four larger milestones. Legacy saved territories retain their prior widths, template progression, and military rank up to the former cap. Both NPC and player expansion permissions use common fort gates of 9/12/16/20. Modern military ranks at milestones are 3/6/9/12, retaining previous fortification and deployment scaling. Intermediate paid expansions can share a military rank. Pricing and growth costs use the normalized rank, not the raw modern width. Current player project placement remains the old outpost builder, and new NPC geometry likewise remains legacy assets until the catalogue is integrated. The actual physical generator has not been replaced. Existing siege stage counts remain claim-width-based, preserving the current corner-to-core geometry and virtual/physical parity; larger claims can take longer to capture pending battlefield/siege work.

## Files and systems touched
HoldingFootprintPolicy, HoldingInfrastructure, NPC manager, NpcHoldTower tier selection, ClaimEvents claim sizes and expansion, player construction founding, conquest downgrade guard, strategic math compatibility and pure audits. Income formula unchanged: existing infrastructure production, capital allowance and trade. Administrative and growth-development calculations use actual building tiers; natural growth no longer grants a per-width bonus. Projected infrastructure and conquest budgets use the same development basis. Fort removal may not invalidate a protected footprint; automatic shrink does not strip protection from an already placed holding. Existing worldgen, strategic siting, architecture lab, BF1 and network packets otherwise unchanged.

## Save and network compatibility
Two backwards-compatible legacyFootprint NBT markers in territory and claim data; absent markers retain legacy rank, pricing and previously saved width. No automatic existing claim expansion or migration. New managed NPC and player projects use 9x9; older in-progress player projects preserve stored width. Claim border/clearance and overlap checks still apply. No wire changes; test map displays, save/reload, conquest, player and NPC expansions before merging.

## Tests and results
Java 21 standalone HoldingFootprintPolicyAudit passed 442 checks, including all 264 catalogue bounding boxes with a 16-block margin when centered in the claim. This does not prove core-relative alignment or actual terrain suitability. Existing tests updated for new cap and no phantom income. Standalone strategic math audit passed; the extended seven-width NPC siege-stage audit passed against the unchanged stage class in the owner's compiled V8.0b.2 JAR (including 16 and 20, adjacency and core finish). Both the footprint and siege audits are now included in Gradle check. Full updated NeoForge build, live player/NPC upgrades and placement are not verified yet. Prior V8.0b.2 operator build passed at 47642638c9987d7c60134efb377ef7d04468d34e; it does not validate this new revision.

## Artifact provenance
Architecture branch base 47642638c9987d7c60134efb377ef7d04468d34e. No new JAR; full source can be built with pinned dependencies. Standalone policy and audit hashes verified before commit. Prior architecture fixtures remain external.

## Rollback / removal
Revert this change before using a real save if runtime testing fails. Returning to older software after saving width >12 may truncate NPC saved geometry, so use a new disposable test world and keep a backup. No automatic downgrade or migration. Do not merge runtime changes until build and game validation pass.
