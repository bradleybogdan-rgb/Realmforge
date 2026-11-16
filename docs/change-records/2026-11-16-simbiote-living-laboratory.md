# Simbiote — The Living Laboratory foundation

**Status:** Source implemented on feature branch; compilation and in-game verification pending
**Date (UTC):** 2026-11-16
**Issue / PR / source commit:** feature/simbiote-living-laboratory-2026-11-16; see GitHub PR and history
**Resulting artifact:** No JAR or SHA-256 produced at writing

## Intent / requested behavior
Simbiote is one consciousness: host and parasite as a mutable body. Not an empire builder, pet class, or Vampire heart tree. Create a distinct anatomical Ledger page and usable physical foundation.

## Before and after
Previously Simbiote was only a stale Calling preview with no runtime. Now players can awaken, toggle carapace and talons, aim a tendon pull at nearby blocks, spread local sensory creep, retract and digest food to recover biomass. The Living Laboratory shows persistent biomass and strain, animated form previews, live actions, five evolutionary directions with twenty-five planned signature skills, and six research concepts explicitly marked unimplemented. No permanent creep edits, hive colony, infection conversion or detached host possession are implemented.

## Files and systems touched
New src/main/java/com/bannerclaim/ascendancy/simbiote/Simbiote.java and SimbioteDesign.java. Modified Ascendancy.java, ClassCatalog.java, progression/Progress.java, command/AscendancyCommands.java, client/WheelModel.java and UnifiedWheelClient.java, LedgerWebBridge.java. New web-ledger/simbiote-ledger.js and .css. Updated web-ledger/index.html, ledger.js and callings.js. No changes to NPC kingdom AI or soldier rosters.

## Save and network compatibility
Optional persistent player NBT RealmforgeSimbiote with safe defaults; existing ascendancy_data.primary uses simbiote, retains bannerclaim namespace. Copy saved data on clone, clear temporary form and creep on respawn, logout and dimension change. No new registries, packets, mixins, permanent blocks or chunk tickets. Web actions resolve the authenticated server player and execute on the server thread. Future paths are non-purchasable to avoid phantom progress.

## Tests and results
JavaScript syntax checked at source-authoring time. Required: Java 21, python tools/fetch_build_dependencies.py, ./gradlew --no-configuration-cache --no-daemon clean build, audits and focused NeoForge 1.21.1 in-world tests for Calling choice, carapace damage, talon strike, tendon raycast, sensory creep expiry, hunger recovery, dimension transfer, clone, wheel and Ledger route. Build and gameplay checks are not yet claimed passed.

## Artifact provenance
Source commit history is preserved in GitHub. No release artifact exists until compiled and checksummed.

## Rollback / removal
Revert the cohesive feature commits and verify all listed integration paths. Existing saves storing simbiote in primary Calling need an explicit safe reset/migration; do not silently destroy saved player data.

## Follow-up safety review

On 2026-11-16 the tick hook was adjusted to skip non-Simbiote players before deserializing Calling state, and clone / cleanup now avoid writing Simbiote data onto unrelated Callings. The branch remains unmerged pending compilation and in-world checks.

## Milestone II — evolutionary skills and neural weaving (2026-11-16)

Extended the same feature branch and draft PR. Added `SimbioteResearch` (server-selected living-creature samples, persistent unique imprints, a three-gate neural-weaving puzzle and one point per stable novel imprint), `SimbioteSkillRules` (first skill in each of five paths with three exclusive purchasable behavioral modifiers), `SimbioteSkillsRuntime` (five active skill implementations and their mode-specific in-world behavior), and `SimbioteTertiaryDesign` (90 distinct, **non-purchasable** tertiary design specifications).

The Ledger now has an active research puzzle, five evolutionary choices gated by two completed imprints, server-authoritative skill/mode purchases, an expanded active-anatomy action list, and a tertiary design inspector. These server-provided states are routed through `LedgerWebBridge` with existing player authentication. The unified ability wheel exposes only implemented purchased skills. No simulated client progress or trust in browser-supplied rewards.

Gameplay restrictions: hostile-only invasive effects, single evolutionary path, no world edits from abilities, non-teleporting Slipform, persistent purchases and cooldowns, no player infection, no remote invulnerability or ownership bypass. Existing Calling behavior remains isolated.

**Scope still outstanding:** the other 20 Ascendancy skills and their 60 behavioral modes; all 450 tertiary gameplay implementations (90 documented designs are not live); other five research minigames; real organism models, animations and bespoke sounds; full balancing and in-game tests. Keep this PR in draft until a Java 21 NeoForge build and the repository audits pass. Static source checks are not a substitute for compilation.

## Milestone III — second biological skill batch (2026-11-16)

Two authored server-backed skills per exclusive Ascendancy are now present: Chimera (Fleshshift, Bonecraft); Skinthief (Borrowed Skin, Scentcraft); Virophage (Infectious Touch, Parasitic Seed); The Extruded (Lurking Limb, Sinew Harpoon); and The Unbound (Slipform, Split Self — **temporary sensory fragment precursor, not detachable player possession**). Each of the five new skills has three mechanically distinct alternative modes. Skill purchases remain path-gated and require the first skill before the second, with the existing shared server-owned point economy. Wheel choices and direct commands resolve through the same authorized server-side cast path. The Living Laboratory now selects each implemented skill separately and filters its three modifiers rather than displaying all modes on one page. Foundation abilities and non-Simbiote Callings remain unchanged.

The new skills operate within normal movement physics, use bounded hostile-creature targeting, and avoid permanent block edits, colonies, or player infection. Tether/scent/seed/split state is stored in the existing per-player optional `RealmforgeSimbiote` tag and cleared on respawn, logout, and dimension changes; purchased skill nodes persist via existing `ascendancy_data.unlocked`. No registry/mixin/network protocol change. This is still a **draft/unbuilt** development branch: real Java 21 NeoForge compilation and in-game testing are required before merge. The existing 90 tertiary concepts cover the first five skills only; no tertiaries are implemented in gameplay. The other 15 signature skills are still pending.

## Milestone IV — interactive Morphogenesis (2026-11-16)

Added `SimbioteMorphogenesis` as a second playable, server-validated Living Laboratory minigame. The player selects frame, tendon and membrane modules to meet specimen-specific load-bearing, locomotion, strain and special compatibility constraints. Five distinct specimen categories have multiple valid designs; an exhaustive 4×4×4 solver audit is included in `tools/verify_simbiote_morphogenesis.py`. Only completed Neural Weaving specimens can begin Morphogenesis; a successful new body plan is permanently archived and can grant its one-time skill point with `Progress.awardOnce` (no repeat farming). Completing at least one Morphogenesis experiment is now a prerequisite for the second signature skill of the selected Ascendancy. The Ledger exposes interactive module selection, calculated metrics, constraints, a test function and the server-validated archive action.

The experiment currently archives biological understanding and unlocks advanced skill integration; it does **not** physically equip a new 3D mesh or spawn new structures. All research remains server-side; the user cannot forge a completed sample or reward through browser inputs. Requires a real Java 21 NeoForge compile, audits and gameplay validation before this draft branch can be merged to `main`.

## Milestone IV — third-generation anatomical skills (2026-11-16)

Added five new class skills and 15 different server-backed behaviors: Chimera/Tendon Engine (Ceiling Winch, Impact Brace, Recoil Stride); Skinthief/Mimic Anatomy (Arachnid Grip, Gill Weave, Predator Gait); Virophage/Cellular Rewriting (Motor Seizure, Counterreflex, Neural Beacon); The Extruded/Bone Bloom (Rib Cage, Spine Cone, Thorn Ring); The Unbound/Empty Husk (Husk Shell, Shed Decoy, Umbilical Anchor).

Each third-tier skill requires its path's second owned skill plus two distinct archived Morphogenesis body plans, and a skill point. Modes remain mutually exclusive for each skill. Mimic Anatomy additionally requires the corresponding studied/engineered tissue category. All effects use server-owned biomass, strain, recovery timers, hostile-only creature targeting, and ordinary player/creature physics; zero world edits, no detached invulnerable player entities, and no player infection. Third-tier shields and motor rewiring are bounded and cleared by the usual logout, dimension change and respawn lifecycle.

The Living Laboratory now renders the third skill in each of five exclusive paths and its three modes as real purchases, while 10 remaining signature skills and all tertiary runtime nodes are still locked. The wheel contains the new five skill IDs but never grants unowned skills. Expanded `verify_simbiote_progression.py` checks counts, cast registration, unlock gates and lifecycle cleanup. **This is source-level work on an unmerged draft branch; compilation and in-world behavior are not yet confirmed.**

## Milestone IV tertiary design expansion and source checks (2026-11-16)

Authored 90 additional unique six-node tertiary families for all fifteen third-generation modes. The Living Laboratory now offers inspectable proposed tertiary descriptions for the first and third skills of each Ascendancy: 30 modifier families × 6 tertiary designs = **180 specifically authored but non-functional / non-purchasable** tertiary nodes. They are represented as design data only and do not grant phantom abilities, modify saves, or affect other Callings. Fifteen second-skill modifier families (90 tertiaries) still require individual authored descriptions; the total architectural target remains 75 modifier families / 450 tertiary effects.

Progression source audit was updated to 15 runtime skills / 45 selectable behavioral modes / 180 tertiary designs. Static source review is not evidence of Java compilation. The GitHub Actions PR runner is still failing before running any steps; branch remains draft, and no built JAR is available from this iteration.

## Milestone V — fourth-generation organs and Mutation Stabilization (2026-11-16)

Fourth evolutionary skill authored and implemented for all five paths, with three distinct in-world behavior modes each: Chimera **Adaptive Organs** (Echo Lung, Thermal Mantle, Emergency Molt); Skinthief **False Flesh** (Lure Husk, False Footfalls, Scent Masque); Virophage **Contagion** (Relay Strain, Spore Burst, Antibody Harvest); The Extruded **Creepweave** (Nerve Mat, Trip Tissue, Rooted Guard); and The Unbound **Inhabit** (Sensory Link, Motor Suggestion, Rejection Reflex).

**Inhabit is not yet full creature possession**: it establishes a limited server-owned sensory/motor link to eligible hostile mobs. The player remains in their original vulnerable body, without camera transfer, and path steering uses the mob's normal navigation. The other techniques use limited-range physics, short-lived sensory tissue and hostile-only biological interaction. No permanent creep territories, irreversible world edits, forced chunk loads, player infection, or alternate player identity mechanics.

Added third server-authoritative Ledger research minigame **Mutation Stabilization**. It balances a bone/tendon/nerve configuration across three species-specific load phases (rest, pursuit, impact), checking minimum support/mobility/control and maximum strain. A specimen must already have a completed Morphogenesis blueprint. Every distinct specimen can grant at most one point via `Progress.awardOnce("sim_stability_"+sample,1)`. This fourth skill tier requires ownership of the third skill, three distinct Morphogenesis body plans, at least one completed Mutation Stabilization, and a skill point. Existing nodes retain their old keys.

The Ledger displays three linked laboratory panels, reads actual server state, and exposes no client-authoritative unlocks. Added 90 individually authored, **non-purchasable** tertiary design directions for the 15 fourth-tier modes. Total now **20 runtime signature skills / 60 behavior modes**, **270 detailed tertiary designs**, **zero tertiary gameplay implementations**. The 5 final ultimate skills, 15 second-skill tertiary families and all 450 tertiary runtimes remain outstanding. Expand and run source consistency and stabilization-solvability audits before merging.

**Verification warning:** Source integration/static algorithm/JS checks are not a Java 21 NeoForge build. GitHub Actions has been failing before a runner is assigned, and no new compiled JAR exists; PR #62 remains draft.

## Milestone VI — five ultimate skills, full 450-node catalog, all six labs (2026-11-16)

The five final signature skills now have real server-side cast, tick, damage/strike and resource handlers: **Apex Mutation** (Juggernaut/Hunter/Aerial); **Perfect Impostor** (Facsimile/Mirrored Prey/Stolen Instinct); **Host Assimilation** (Devour/Nerve Crown/Adapted Immunity); **Monstrous Emergence** (Colossus/Living Aegis/Rootspine); **Reconstitution** (single-use Rebirth Cocoon/Scatter/Somatic Recall). Each final skill costs a point, requires the fourth skill in its exclusive path, four Morphogenesis archives and two Mutation Stabilization completions. Apex abilities consume biomass during sustained use and have long server-enforced cooldowns. Somatic Recall is a physical momentum pull, not a collision-skipping teleport; no alternate player identity, world block edits, player infection or force-loaded chunks were added. Skinthief appearance simulation is camouflage/AI behavior, not yet custom-model parity. Inhabit remains limited neural influence, not full physical possession.

All 15 second-skill modifier families and the 15 final-ultimate families received six individually authored tertiary directions each. The full catalog is now **25 skill definitions, 75 selectable behavioral modes and 450 individually described tertiary designs**; the catalog checks exact coverage, no duplicates and purchase separation. Crucially **no tertiary effects are yet implemented or purchasable**. Do not describe the 450 as shipped gameplay upgrades.

The final three interactive research activities are now backed by server-owned, persistent progression: **Mimicry Calibration** (real player sprint/crouch/leap/swim actions over four consecutive beats, monitored by the server tick), **Parasitic Invasion** (four fictional immune barriers, three probe-integrity attempts and biomass cost; no real entity infection), and **Host Reconstruction** (six intervention limited-resource puzzle balancing tissue, mobility and coherence; grounded injured host receives real healing on a successful unique trial). Each experiment grants at most one Ascendancy point per specimen through `Progress.awardOnce`. New Ledger panels, static asset whitelist, command routes and gameplay snapshots were added with no client authority to complete or award rewards. Ledger apex silhouette now responds to server-sent ultimate form and duration. Three existing research minigames remain unchanged.

Audits: updated `verify_simbiote_progression.py` from 20/60/270 to 25/75/450, added `verify_simbiote_final.py` for exact family coverage, gameplay routing and Host Reconstruction solvability, plus syntax checks for both Lab JavaScript files. **Still outstanding before calling the mod complete:** Java 21 NeoForge compilation, all Gradle audits, actual in-game regressions, unique gameplay for 450 tertiaries, bespoke dynamic 3D player models, mature original audio/VFX and multiplayer performance/compatibility testing. The CI runner continues failing before execution; PR stays draft and `main` must not be modified until those checks are proven.

## Milestone VI polish and progression crosslinks (2026-11-16)

The final five Ascendancies now send **identity-specific, capped in-world audio/particle cues** through `SimbioteApexFX`: heavy Chimera impacts, Skinthief mirage, Virophage spore signals, Extruded external growth, and Unbound reconstitution. The web Ledger also displays the server-owned active ultimate skill/mode and countdown, with morphology-specific CSS silhouette overlays. These are actual implemented VFX/SFX cues and Web Ledger effects; they are **not** a substitute for bespoke player 3D meshes, skeletal morphing animations, or custom original sound libraries. The motion-reduced accessibility rule remains active.

The final-skills' purchase policy also crosslinks the new laboratory disciplines. Along with their shared tier requirements, **Perfect Impostor** requires one completed Mimicry Calibration, **Host Assimilation** requires one completed Parasitic Invasion culture, and **Reconstitution** requires one completed Host Reconstruction. These requirements check server-authoritative, once-only achievement flags, not client UI state. The Living Laboratory displays the exact server denial reason until the requirement is met.

Performance: idle player Mimicry heartbeat now checks for an active specimen NBT entry before deserializing the Calling progress tree. Static catalogs are checked for 25×3×6 exact tertiary coverage; all 450 descriptions are inspectable but remain explicitly **non-purchasable until individually coded and audited**.

This change record preserves the historical prior milestone counts for traceability; the *current* branch state is the later milestone VI state. Do not treat earlier "remaining" counts as current after this append.
