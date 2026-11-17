# Architect's Table — first procedural designer bridge

- Date: November 16, 2026 (local)
- Baseline: v25.4, main 4e8a3c69f311a0887e7dde5fe55ba98377af48bd
- Status: source-only experimental integration; compile and in-game verification pending.

## Intent

Add a standalone player workstation to Realmforge, without altering kingdoms, holdings, deeds, claims or settlement logic. Right-click the table to open the separately installed RPG Prefab Houses 2.1.0 procedural designer. The provider retains its own generation, UI, costs, catalogue requirements, preview, placement, validation and construction lifecycle. The table does not create a new placement channel or bypass any provider checks.

## Implementation

Registry ID `bannerclaim:architect_table`; registered block and block item, creative tab, English translations, original vanilla-textured geometric drafting table model, shaped crafting recipe and loot table. Provider detection and reflective client hook `com.rpgprefabhouses.client.ClientHooks.openCatalogue()` are isolated in ArchitectTableClient; absent or incompatible provider reports an actionable message.

No provider code, assets, jar or dependencies are bundled. An external mod must be installed on both client and server. The hook is not a documented stable API; confirm author-supported interoperability before distribution. Native Realmforge customization GUI and construction backend are follow-up scope; existing provider catalogue rules are untouched.

## Verification and test checklist

Inspected public signatures and bytecode of supplied RPG Prefab Houses 2.1.0 JAR, including the catalogue hook and placement service. Existing placement service posts NeoForge placement events; full claim protection compatibility is not yet verified. JSON resources generated and parsed. Not compiled or tested in Minecraft in this session.

- Run `gradlew build` on Java 21.
- Run client and dedicated server with provider absent: table exists and gives useful status; no client-only classloading crash.
- Install provider 2.1.0 on both sides: open the catalogue with right click, customize, inspect floors, preview and cancel.
- Test survival catalogue and resource requirements; no free placement from merely opening table.
- Verify denied placement in protected territory and world border, and provider construction completion and cancellation.
- Break table and confirm single item drop; craft in survival.

## Rollback

Revert this commit to remove the feature (back up saves containing the table before removal). No changes to existing hold templates, claims, saved-data schema or placement mechanics.
