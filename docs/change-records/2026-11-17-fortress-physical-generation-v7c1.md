# V7C.1 physical fortress infrastructure

## Scope
First experimental real vanilla-block-state renderer for the V7B.3 spatial reservations and V7B.4 cultural palettes, in a separate test branch. Existing physical NPC hold generation, tier IDs, claims, saves and construction hotfix remain untouched. No live placement command, automatic kingdom use or world mutation. Outputs are deliberately unfinished flat-site prototypes; not production castle schematics.

## Implemented
- Rasterized three-wide wall bands with diagonal supercover, tower decks, five-wide gate passages, connected roadway surfaces, differentiated functional yard surfaces and flat foundations.
- Real directional vanilla stair blocks on three-wide rising support cells. Structural stringers connect stacked stair flights that previously had diagonal-only disconnected treads.
- Physical battlement blocks and supported crown volumes using region materials and cultural tower profile. Optional roofed gates/towers require at least two opposing supported piers, connecting beams and collision-safe roof occupancy. Incompatible optional canopies are omitted. Existing tower deck shapes are still those of the spatial planner.
- Structural attachment scan from foundation; bounded interior pier/side-stringer repair. Side stringers can consume surplus interior clearance but must preserve every anchor, flight and connected remaining center. No edits to road, gate or unrelated footprint reserved paths.
- Independent 3D reachable-center reconstruction from actual support/air occupancy and explicit stair slopes. All original required anchors preserved; surplus interior centers may be removed when actual structural supports require space.
- Ground-level flood checks with precisely five-wide simulated gate closures verify closed exterior boundary and inner gate separation. Gates in exported schematics are physically open, not operable gameplay doors.
- Sponge schematic v2 NBT export (Minecraft DataVersion 3955), vanilla states only, no entities or block entities. Read-back validation of all 8 exported files independently confirmed dimensions, palette range and ground attachment. Import into Minecraft not tested.

## Verification
Exact source blobs compiled and run locally using Java 21: planner 3b35c22158aa5528499b21e33f3f52ccea3e09de, audit 9a424304afd235a6f9f6bd424eb3098e03e18509. 32 generated meshes (16 valid tier/type combinations, two samples each) passed 3,511,342 assertions. 1,049,820 solid blocks, all face-connected to the foundation; 350,905 required support positions, 1,052,715 original air reservations checked (only explicit route-revalidated stringer edits exempted); 261,075 remaining connected navigation centers; 162 flights, 1,944 directional stair blocks, 72 added side stringers, 0 additional interior piers required, 34 gates, 34 sealed-ground-boundary checks, 35,317 battlement blocks, 143 roofed towers and 29 roofed gates. Also ran configurable L4 Rohan HYBRID/MILITARY/COLD export seed 2026 successfully. Eight sample .schem outputs: two per tier. Independent Python NBT readback and six-neighbor labeling verified all eight. No real Minecraft collision or regiment pathfinding certification.

## Commands
- `gradlew auditHoldPhysical`: standalone audit.
- `gradlew exportHoldPhysical`: exports validated samples in build/reports/realmforge/hold-physical.
- `gradlew exportHoldDesign -PholdCulture=rohan -PholdTier=4 -PholdSeed=2026 -PholdType=HYBRID -PholdPurpose=MILITARY -PholdRegion=COLD`: one configurable schematic in build/reports/realmforge/hold-physical-custom. Actual effective layout seed is printed.

## Limitations and next work
V7B.3 fixed STOREY=4 keeps wall-deck elevation at +4 for all tiers. Towers/canopies add height but castle-scale curtain walls require tier-scaled heights and longer or switchback stair geometry. Building masses emit supported floor scaffolds and gallery connectors, not complete enclosed/furnished architecture. Roof crown volumes are coarse block geometry, not artist-quality roofing; need full block shape refinement. Gate passages open; physical doors, siege integration, terrain grading, real site biome sampling during generation, material registry validation during real export import, full NeoForge/Gradle compilation and in-game pathfinding/placement remain outstanding. Standalone block model is conservative occupancy, not actual entity collision shapes. No main merge or NPC deployment until real tests. Schematic import is for empty disposable superflat sites; do not paste over existing builds. Prior culture geometry and layout grammar remain unchanged. Next: tier-scaled defensive elevations, substantial enclosed architecture with retained required routes, then real runtime placement testing with ownership checks.
