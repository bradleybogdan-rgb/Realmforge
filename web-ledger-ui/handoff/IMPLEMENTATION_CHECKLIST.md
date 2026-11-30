# Realmforge — Antigravity 7-Phase Integration Checklist

Work through these phases sequentially inside the main **Realmforge (Minecraft 1.21.1 · NeoForge)** repository. Verify Gradle build + Web Ledger build at the end of every phase.

---

## Phase 1: Embedded Web Ledger Shell & Live API Bridge
- [ ] Audit existing Web Ledger server & static asset path in the NeoForge mod (e.g., `assets/bannerclaim/web-ledger`).
- [ ] Port the finalized React/TS/Tailwind frontend from this prototype's `src/` into the mod's web-ledger source folder (ensuring relative asset base `./` in Vite config).
- [ ] Implement `GET /api/ledger/snapshot` and `WS /api/ledger/stream` returning the exact `src/types/ledger.ts` JSON shape.
- [ ] Preserve both ledger themes (`Refined Vellum` / `Grand Strategy Slate`), the gothic dark isolation for `Faith` & `Ascendancies`, the customizable Quick Info Bar, and the `Xaero Map` overlay.
- **Verification:** Open Web Ledger in-game or via local browser against a running NeoForge dev server; confirm live kingdom state loads with zero mock fallback errors.

## Phase 2: Kingdom Heraldry, `Customize Hold` & Branching Infrastructure
- [ ] Store a single `HoldHeraldry` per Kingdom in `KingdomSavedData`; inherit it across all owned holdings and banners (remove any legacy per-hold heraldry overrides).
- [ ] Wire `Customize Hold` (`HoldCustomizerStudio.tsx`) save/load to `HoldBlueprintSavedData` (`8×8m` tier-scaled grid + NBT export).
- [ ] Implement the 7 branching Infrastructure Build Trees (Lv. 1 Foundation → permanent Lv. 2 Charter choice across 3 branches → Lv. 3+ upgrades) and **50% emerald salvage** deconstruction.
- [ ] Enforce the **12-Chunk Blockade Lockout** server-side on mustering, replenishment, garrison reinforcement, and infrastructure builds/upgrades whenever hostile regiments occupy within 12 chunks.
- [ ] Verify side-by-side `Hold Garrison` + `Hold Infrastructure` layout fits without vertical scroll bloat.
- **Verification:** Build a Lv. 1 Farm, specialize it at Lv. 2, deconstruct for 50% refund, place an enemy regiment within 12 chunks and verify lockout, and change Kingdom heraldry to see it update everywhere.

## Phase 3: `Customize Regiment` & `Customize Garrison` (HYW, Siege, Vanilla & Modded Gear)
- [ ] Expose `GET /api/catalog/gear` backed by NeoForge's `BuiltInRegistries.ITEM` so `hyw:*`, `siegeweapons:*`, `minecraft:*`, and any third-party `modid:item_id` items resolve safely with graceful fallback if an optional mod is absent.
- [ ] Wire `Customize Regiment` (`DoctrineTemplate`) and `Customize Garrison` (`GarrisonTemplate`) CRUD endpoints to `UnitTemplateSavedData`.
- [ ] Apply saved `UnitSlotLoadout` gear (weapon, offhand, armor, helmet, mount/siege engine) directly when spawning regiment entities or Hold Watch garrison guards.
- [ ] Show newly saved Regiment Templates immediately inside `Military → Muster` and Garrison Templates inside `Your Holdings → Hold Garrison`.
- **Verification:** Create a custom regiment mixing HYW Pikemen, English Longbowmen, and a `siegeweapons:ballista` crew; muster it in-world and confirm entities spawn with the configured gear and Kingdom heraldry.

## Phase 4: Unified Cohesion, Proximal Battalions & AI Battalion Doctrine
- [ ] Implement per-regiment `cohesion` (`0–100`) and `disorganizedStacks` (`-2` combat rolls per stack) plus the 4 gradual bands (`Steady`, `Tested`, `Shaken` [Siege Locked], `Disorganized` [Siege Locked]).
- [ ] Implement strength-weighted **Battalion Combined Cohesion** allowing a `0%` regiment to join a siege if its battalion averages `≥ 60%`.
- [ ] Enforce **friendly hold recovery** (`+12%` cohesion & `-1` disorganized stack per cycle only when stationed at a friendly hold out of combat).
- [ ] Enforce **proximal formation assembly** (stragglers must physically converge before united battalion marches; battalions stay locked until explicitly Disbanded).
- [ ] Wire `BattalionFormationCanvas` relative coordinates/facings/stances + 9 Battalion Specializations to real troop formation positioning.
- [ ] Update AI Kingdom army controllers to assemble proximal battalions, rotate disorganized regiments back to friendly holds, and reorganize for `≥ 60%` Combined Cohesion before sieges.
- **Verification:** Drop one regiment to `15%` cohesion, confirm solo siege is blocked, assign it into a healthy battalion averaging `≥ 60%`, confirm siege unlocks, then station it at a friendly hold and verify cycle recovery.

## Phase 5: Economy, 512m Village Influence & Threat-Aware Trade Convoys
- [ ] Auto-deposit net cycle taxes (`grossIncome - holdUpkeep - regimentUpkeep`) every cycle.
- [ ] Wire `512m` Village Influence Rings so villages within range supply biome specialties into the Kingdom's **Pooled Market**.
- [ ] Wire physical Trade Convoys with `0–3` flank escort regiments (Left, Right, Rear), custom detour waypoints, and `avoidRealmIds` threat-aware routing around `WAR` realms.
- **Verification:** Dispatch a convoy with 2 escort regiments, verify escorts hold flank positions, complete a delivery, and confirm emerald payout, Pooled Market restock, and `+3` Trade Goodwill on the destination realm.

## Phase 6: Diplomacy, Airtight Covert Ops, Organic Relations & AI Personalities
- [ ] Wire all 5 AI Kingdom Personalities + Major/Minor Asymmetric Traditions into AI decree selection.
- [ ] Implement every Diplomacy Decree (`Defensive Alliance`, `Trade Charter`, `Non-Aggression Pact`, `War Subsidies`, `Diplomatic Gift`, `Hold Exchange`, `Revoke Treaty`, `Declare War`, `Peace`, `Embargo`, `Letter of Marque`, `Blockade`, `Vassalize`) with real gameplay hooks.
- [ ] Enforce **Diplomatic Gift guardrails**: blocked at War, `3`-cycle per-realm cooldown, `+15 → +10 → +5` diminishing returns capped at `+30` Gift Goodwill, decaying `−3/cycle`.
- [ ] Wire all 5 **Organic Relation Drivers**: completed convoys (`+3`, cap `+25`), shared war enemy (`+20` / `+2/cycle`), ongoing war subsidies (`120 ◈/cyc`, `+3/cycle`, cap `+25`), treaty drift (`+1/+2/+3`), and natural cooling (`+2/cycle` toward `0`).
- [ ] Implement the 5 airtight **Covert Ops** (`intelligence`, `mutiny`, `open_gate`, `sabotage`, `unrest`) against real Watch, cohesion, infrastructure, village, and Xaero Map systems.
- **Verification:** Test Gift cooldown/cap/decay across cycles; verify Shared Enemy and Convoy deliveries increase Standing Factors; execute each Covert Op and verify its real in-world effect.

## Phase 7: Personal Journey — Faith, 3-Chamber Ascendancies Mural, Renown & Chronicle
- [ ] Persist player `AscendancyState` (`unlockedRuneIds`, `skillPoints`, `boundMortalCallingId`, `boundSupernaturalCallingId`, `selectedMantle`) via NeoForge `AttachmentType` (survives death & dimension travel).
- [ ] Mount `AscendanciesMuralTab.tsx` as the main `Ascendancies` page (Center Skill Stone + smooth animated pan Left to Hall of Mortal Callings and Right to Hall of Supernatural Callings + `←`/`→` keyboard support).
- [ ] Bind Skill Stone rune modifiers and Mortal/Supernatural Calling perks to NeoForge player attributes/events (`AttributeModifier`, combat/siege/scouting hooks).
- [ ] Wire `Faith` (0–100 Piety thresholds & 8 patrons), `Renown` (regional Fame/Notoriety heatmap & cosmetic Deed Titles), and live-searchable `Chronicle` with Xaero Map coordinate jumps.
- **Verification:** Spend/refund Skill Stone points, swear a Mortal Calling and bind a Supernatural Calling, relog, and confirm persistence + active in-game stat/perk effects.
