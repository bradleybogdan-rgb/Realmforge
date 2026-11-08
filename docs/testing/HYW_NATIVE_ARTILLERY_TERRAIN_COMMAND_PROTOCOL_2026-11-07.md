# Native HYW siege-weapon command and demolition protocol

**Experimental** · Realmforge draft PR #22 · November 7, 2026

## Verified from the loaded official HYW 0.7.1r-fix1 NeoForge runtime

The actual `hundred_years_war:cannon` implements HYW `SiegeMode` and `PositionAttackable`. The native public class API exposes `setSiegeModeEnabled(boolean)`, `isSiegeModeEnabled()`, `setPositionTarget(Vec3)`, `hasPositionTarget()`, `canFireAtPosition(Vec3)` and `performPositionAttack(Vec3,float)`. **Do not substitute `performPositionAttack()` for player-style command orders when evaluating the AI**; it could bypass permissions, ammo, crew checks or targeting behavior.

The native HYW `springald` has `setTargetPosition(BlockPos)` but does **not** expose `SiegeMode` and `PositionAttackable` in the same class API. Do not assume all weapons can demolish blocks. Native `hundred_years_war:nest_of_bees` is specifically intended as an anti-personnel battery, per user gameplay clarification.

## Correct experimental sequence (actual user F4 + V behavior)

1. Spawn a real compatible HYW cannon, not a fake projectile or a vanilla `/summon` replacement.
2. Assign and verify the native `hundred_years_war:siege_engineer` mounts using production `RegimentArtilleryCrew.assign`.
3. Toggle siege/infrastructure damage mode **ON**, as the V control in F4 does; assert `isSiegeModeEnabled() == true`.
4. **Only after enabling mode**, issue a fresh area-targeting command through HYW's native `setPositionTarget`; assert `hasPositionTarget() == true`.
5. Observe a native HYW projectile event and a non-air to air change in the stone target wall **without scripted destruction during the experiment**.
6. Run actual BannerAI / BannerPath infantry across the resulting opening and verify individual UUIDs cross. Large formations must have congestion metrics, not only an average virtual center.

Manual GameTest block removal is permitted for **separate navigation-control tests only**, never credited as native cannon demolition. A projectile spawn by itself is not proof of block damage; conversely a block diff from manual / explosion of unrelated origin cannot count as a cannon hit.

## NPC kingdom artillery policy (always-on)

The production `NpcKingdomManager` now automatically enables native `setSiegeModeEnabled(true)` for **NPC kingdom-controlled HYW artillery capable of terrain destruction**. It runs when companies first physicalize, when battlezone companies deploy, for active physical NPC companies (including when their order resets the mode), and for NPC garrisons. The optional native HYW API is discovered reflectively; incompatible/artillery-only anti-personnel entity types are left untouched.

- NPC artillery that supports native HYW destruction mode: **enabled and reasserted** rather than requiring an F4 V toggle per attack.
- Nest of Bees: anti-personnel only; **not** automatically treated as a breaching gun.
- Player-owned artillery and ordinary player regiments: **unchanged**. Their F4 controls still work.
- Siege mode enables a weapon capability; it does **not** override Realmforge's protected-claim explosion filtering. Protected terrain outside an authorized active siege remains subject to existing claim rules.
- A position-attack order is still necessary for a cannon to fire at the selected wall. Enabling the mode is not an automatic fire/target order.

The abstract Siege Lab now recognizes `"controller": "npc_kingdom"` in a regiment group and automatically enables its simulated terrain-damage capability when `siege_damage` is positive. `"controller": "player"` keeps explicit `block_damage_enabled` control. The next native HYW GameTest verifies automatic mode enable, recovery after a reset, and player/non-breaching weapon separation.

## Siege rule isolation / restoration

- Only a player-declared active siege may authorize claim explosions and siege weapon terrain damage; outside, the claim remains protected. Do not globally toggle blast protection off to make the tests pass.
- Breaks in an unbreached chunk are permitted only by authorized siege weapons; the one-chunk red banner breach grants controlled digging/building and bridging permissions. The 3×3 KOTH radius does NOT grant editing rights to 3×3 chunks.
- Every edited block, block entity, container inventory and claim block must restore cleanly on siege completion or interruption, including restart/unloaded chunks.
- To measure mechanics, run the cannon test in an isolated disposable GameTest world before integrating into a real protected claim; a clear distinction between physics success and authorization success is required.

## Regression matrix

| Weapon / behavior | Personnel targeting | Area target | Terrain damage |
|---|---|---|---|
| Native HYW cannon | Separate combat control | Native area command expected | Siege mode explicitly enabled; live wall-break still under test |
| Springald | Native entity targeting | Native `setTargetPosition(BlockPos)` available | Not assumed |
| Nest of Bees | Yes; anti-personnel use | Depends on native targeting | No terrain breach in strategic proxy |
| Other HYW artillery | To inspect per real entity | To inspect per real entity | No guessed capability; must verify |

The Siege Lab abstract mock now requires explicit `block_damage_enabled: true` on the regiment and a positive `siege_damage` profile for its simulated wall-demolition budget to count. These are **proxy tactical settings**, not magic injection of the real F4 key into Minecraft.

## Test status

- [GameTest run 42432465187](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/42432465187): 7/7 tests passed with real HYW loaded; native infantry walked through real wall gap.
- [GameTest run 42432817595](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/42432817595): 8/8 passed, including real HYW springald/siege engineer native seating and introspection.
- [GameTest run 42433269102](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/42433269102): 9/9 required tests passed including actual HYW cannon siege-mode toggle (V equivalent), mounted crew and fresh targeted-area order.
- [GameTest run 42433322977](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/42433322977): **10/10 passed**, real crewed HYW cannon targeted a stone wall and **removed 8 of its 42 blocks without any test-scripted demolition**. This establishes native terrain destruction in the isolated world.
- [GameTest run 42433689187](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/42433689187): **11/11 required tests passed.** The native cannon created a verified foot-and-head clearance at tick 16 (without scripted mid-test terrain removal). The test stopped bombardment, spawned a native `hundred_years_war:warrior` and issued a real BannerAI movement order. That soldier physically crossed the cannon-created gap and reached its destination 49 ticks after the breach.
- **Important scope:** the verified cannon-to-warrior sequence ran on a disposable, unclaimed, small headless fixture with one warrior, not a full NPC siege with multiple regiments. Claim protection, F4 menu UI, 3×3 KOTH, connected chunk capture, coordinated multi-soldier assault, combat resistance and full world/container restoration remain separate validation gates.

- [GameTest run 42434608530](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/42434608530): **12/12 required tests passed**. Verified automatic NPC HYW cannon destruction mode, reassertion after a reset, player-owned cannon and Nest of Bees unaffected. A real HYW warrior also crossed a native cannon-created opening in the same run. The cannon-to-warrior test was improved to target the actual opening column and re-aim against remaining obstructions rather than assuming a single explosion always creates a doorway.
