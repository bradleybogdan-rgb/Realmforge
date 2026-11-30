# Realmforge — Antigravity Implementation Handoff Package

**Target Platform:** Minecraft 1.21.1 · NeoForge · Embedded Web Ledger (`assets/bannerclaim/web-ledger`)  
**Companion Mod Ecosystem:** Hundred Years War (`hyw:*`), Medieval Siege Weapons (`siegeweapons:*`), Vanilla 1.21 (`minecraft:*`), Xaero's World Map, plus arbitrary modded `modid:item_id` gear registry hooks.

This repository is the finalized, interactive React + TypeScript + Tailwind reference specification for the Realmforge Web Ledger and its underlying gameplay systems. Every screen, data structure, calculation, and AI rule documented below is already prototyped and verified in `src/`.

## How to Load This Handoff into Antigravity

Include this workspace (or copy `ANTIGRAVITY_HANDOFF.md`, the `handoff/` folder, and `src/`) alongside your main Realmforge NeoForge repository, then paste **`handoff/ANTIGRAVITY_PROMPT.md`** into Antigravity.

| Handoff File | Purpose |
| :--- | :--- |
| **`handoff/ANTIGRAVITY_PROMPT.md`** | Ready-to-paste master kickoff prompt for Antigravity with all non-negotiable rules. |
| **`handoff/API_AND_STATE_CONTRACT.md`** | Exact REST/WebSocket routes, `LedgerSnapshot` schema, cycle-tick formulas, and NeoForge persistence map. |
| **`handoff/IMPLEMENTATION_CHECKLIST.md`** | 7-phase step-by-step build plan with acceptance tests for every system. |
| **`ANTIGRAVITY_HANDOFF.md`** *(this file)* | Complete feature, layout, and gameplay specification across all 8 Ledger tabs. |
| **`src/`** | Verified React + TypeScript + Tailwind UI implementation (`npm run build` outputs static bundle to `dist/`). |

---

## 1. Visual Shell & Layout Standards

- **Two-Cluster Top Navigation (`60px`):**
  - **Kingdom Cluster:** `Realm` (`Overview`, `Your Holdings`, `Villages`), `Economy` (`Treasury`, `Trade Convoys`, `Pooled Markets`), `Military` (`Battalions`, `Regiments`, `Muster`, `War & Sieges`), `Diplomacy` (`Foreign Realms`, `World Standings`).
  - **Personal Journey Cluster:** `Faith` (isolated gothic dark theme), `Ascendancies` (interactive 3-chamber mural hall), `Renown` (regional heatmap + deed titles), `Chronicle` (live multi-term search + map jumps).
- **Dual Ledger Theme (`src/components/ledger/themeTokens.ts`):** `Refined Vellum` (parchment) and `Grand Strategy Slate` (deep slate), while `Faith` and `Ascendancies` keep dedicated gothic dark atmospheres.
- **Customizable Quick Information Bar (`40px`):** Displays Kingdom Heraldry Shield + Kingdom Name, user-pinned metric chips (`+` popover to add/remove), `+1 Cycle` (prototype ticker), and `Xaero Map` full-world overlay.
- **Above-the-Fold Discipline (No Vertical Scroll Bloat):**
  - **Your Holdings (`RealmTab.tsx`):** Compact Hold Hero + side-by-side 2-column split (`Hold Garrison` on left 5 cols, `Hold Infrastructure & Build Trees` on right 7 cols).
  - **Battalions (`MilitaryTab.tsx`):** Compact Battalion Hero with contextual readiness/cohesion/straggler alerts + prominent 3-panel switcher (`Orders & Regiments`, `Virtual Battlefield`, `Specializations`) with `Select Regiments on Mini-Map` pinned on the right.
  - **Diplomacy (`DiplomacyTab.tsx`):** Compact Foreign Realm Hero + organic Standing Factors strip + side-by-side 2-column split (`Decree Workbench` on left 7 cols, clickable `Known Territories` + `AI Personality & Doctrine` on right 5 cols).

---

## 2. Kingdom Heraldry, Holdings & Customize Hold

- **Single Kingdom Heraldry (`HoldHeraldry` in `src/types/ledger.ts`):**
  - Defined once per Kingdom (`pattern`, `primary`, `secondary`, `charge`, `chargeColor`) and rendered via `HeraldryShield.tsx`.
  - Owned holdings inherit their parent Kingdom's heraldry (no per-hold heraldry overrides).
  - Displayed beside the player's kingdom name in `Realm → Overview`, `Your Holdings`, Quick Info Bar, and for every foreign kingdom in `Diplomacy → Foreign Realms` and `World Standings`.
- **Hold Tiers & 2D Hold Customizer (`Customize Hold` — `HoldCustomizerStudio.tsx`, `src/data/holdCatalog.ts`):**
  - Tiers 1–4 (`Outpost`, `Keep`, `Citadel`, `Grand Bastion`) scale footprint grid (`8×8m` schematic bays), infrastructure slots, and garrison caps.
  - Players paint walls, roads, gatehouses, towers, keeps, and charter plots in 2D and export compact NBT blueprints for worldgen/construction.
- **Branching Infrastructure Build Trees (`INFRASTRUCTURE_TREES` in `src/data/ledgerMockData.ts`):**
  - 7 categories (`FARMS`, `MARKET`, `WORKSHOP`, `BARRACKS`, `FORT`, `ADMIN`, `INTELLIGENCE`), each starting as a **Lv. 1 Foundation** and branching permanently into 1 of **3 specialized Charters at Lv. 2** (21 total charters).
  - Any built slot can be deconstructed for **50% emerald salvage** to free the slot and swap branches.
  - **12-Chunk Blockade Lockout:** Enemy regiments within 12 chunks of a hold block mustering, regiment replenishment, garrison reinforcement, and infrastructure upgrades.

---

## 3. Customize Regiment & Customize Garrison (`UnitCustomizerStudio.tsx`, `src/data/unitGearCatalog.ts`)

- **Immersive Naming:** `Customize Hold`, `Customize Regiment`, `Customize Garrison`.
- **Gear Catalog (`src/data/unitGearCatalog.ts`):**
  - Includes **Hundred Years War (`hyw:*`)** weapons/armor/mounts, **Medieval Siege Weapons (`siegeweapons:*` — Ballista, Trebuchet, Mangonel, Bombard, Battering Ram)**, and **Vanilla Minecraft 1.21 (`minecraft:*` — Mace, Crossbow, Netherite, Shield, Horse, etc.)**.
  - Filterable by source pack (`All` / `HYW` / `Siege` / `Vanilla`), plus an editable custom `modid:item_id` input on every gear slot (`weapon`, `offhand`, `armor`, `helmet`, `mount`) for any modded item in the pack.
- **Regiment Templates (`DoctrineTemplate`):** Exact soldier counts per role slot (e.g., Captain, Pikemen, Longbowmen, Siege Crew), live SVG armored soldier preview bearing Kingdom Heraldry, and live computed `musterCost`, `upkeepPerCycle`, and `combatPower`. Saved templates appear immediately in `Military → Muster`.
- **Garrison Templates (`GarrisonTemplate`):** Percentage composition (summing to 100%) for a hold's **Permanent Hold Watch**, computing `+Siege Defense %` and `+6 Watch` emerald cost. Assigned directly inside `Your Holdings → Hold Garrison`.

---

## 4. Unified Cohesion, Proximal Battalions & AI Battalion Doctrine

- **Individual & Battalion Cohesion Rules (`src/App.tsx`, `src/components/ledger/MilitaryTab.tsx`):**
  - Every regiment tracks `cohesion` (`0–100`) and `disorganizedStacks` (each stack = `-2` combat rolls).
  - **Gradual Cohesion Bands:**
    - `80–100%` (**Steady**): Full combat rolls, siege-capable.
    - `60–79%` (**Tested**): `-1` combat roll, siege-capable.
    - `30–59%` (**Shaken**): `-2` combat rolls, **Siege Locked** (cannot initiate sieges).
    - `0–29%` (**Disorganized**): `-4` combat rolls, **Siege Locked**, gains Disorganized stacks.
  - **Battalion Combined Cohesion:** Strength-weighted average of all member regiments. Individual disorganized regiments (even at `0%`) can still participate in a siege *if* grouped inside a battalion whose **Combined Cohesion ≥ 60%** (though those battered regiments still take their individual roll penalties).
  - **Recovery:** Regiments/battalions must **fall back and station at a friendly hold** to recover cohesion (`+12%/cycle`) and clear `Disorganized` stacks (`-1/cycle`).
- **Proximal Formation Assembly & Locked Selection:**
  - Forming/updating a battalion requires member regiments to physically muster within proximity; distant regiments trigger the **Mustering Into Formation (Waiting on Stragglers)** alert and halt united marches until assembled (`Rally Stragglers` / physical convergence).
  - Once formed, a battalion moves and selects as a single unified command until explicitly **Disbanded**.
- **Virtual Battlefield & Specializations:**
  - Freeform drag-and-drop `BattalionFormationCanvas` (relative `x`/`y` meters, facing, frontage width, 6 unit stances, 6 presets) + `BattalionMapPickerModal` + 9 Battalion Specializations (`Line`, `Ranger`, `Strike`, `Scout`, `Stealth`, `Artillery`, `Sentinel`, `Raider`, `Support`).
- **AI Kingdom Battalion Doctrine:**
  - AI kingdoms assemble proximal battalions during mustering, rotate disorganized regiments back to friendly holds to recover, and reorganize battalions to maintain `Combined Cohesion ≥ 60%` before launching sieges.

---

## 5. Economy, Villages & Trade Convoys (`EconomyTab.tsx`)

- **Auto-Deposited Net Taxes:** Holding gross income minus holding upkeep and standing regiment/battalion upkeep deposits automatically each cycle.
- **512m Village Influence Rings:** Villages within 512m of an owned hold supply biome specialties (`grain`, `timber`, `stone`, `iron`, `textiles`, `luxury`) to the **Pooled Market** and scale local standing.
- **Armored Trade Convoys:** Physical trotting wagons with `0–3` flank escort regiments (Left, Right, Rear), custom detour waypoints, threat-aware avoidance of hostile realms, and `+25%` payout / `+30%` restock with Trade Charter partners.

---

## 6. Diplomacy, Airtight Covert Ops, Organic Relations & AI Personalities (`DiplomacyTab.tsx`)

- **5 Distinct AI Personalities (`KINGDOM_PERSONALITIES`) + Asymmetric Traditions (`PRIMARY_TRADITIONS`, `SECONDARY_TRADITIONS`):**
  - `Mercantile Hegemon`, `Iron Raider`, `Fortress Isolationist`, `Shadow Schemer`, `Feudal Suzerain` — each with visible strengths, trade-offs, favored decrees, and counterplay advice.
- **Airtight Decrees (Zero Dead/Fake Metrics, Full AI Support):**
  - **Treaties & Trade:** `Defensive Alliance` (auto war-join + relief battalion), `Sign Trade Charter` (+25% payout, +30% restock, lifts embargo), `Non-Aggression & Border Truce` (10-cycle hard lock), `Fund War Subsidies` (120 ◈/cyc straight into AI treasury for mustering), `Send Diplomatic Gift`, `Negotiate Hold Exchange` (peaceful frontier hold transfer at ≥+30 standing & ≥1.4× value), `Revoke Active Treaty` (2-cycle notice avoiding betrayal Notoriety).
  - **War & Pressure:** `Declare War` / `Seek Peace Treaty`, `Trade Embargo` (boolean flag `!isEmbargoed` barring convoys & Pooled Markets across player + vassals), `Issue Letter of Marque` (authorizes Raider/field battalions to plunder 60% of rival convoy cargo without declaring War or triggering Defensive Allies), `Order 12-Chunk Blockade` (War only), `Press Feudal Vassalization` (requires ≥60% War Fatigue during War).
  - **Covert Ops (Revamped to Real Mechanics Only):**
    1. `Infiltrate & Track Convoys` (150 ◈): Reveals enemy Watch garrison & live convoy positions on Xaero Map for 6 cycles.
    2. `Sow Mutiny in Field Regiments` (240 ◈): `-25%` Cohesion & `+1 Disorganized` stack on enemy field regiments near target hold.
    3. `Open the Postern Gate` (280 ◈): `-25%` Watch Garrison & strips Fort Siege Defense for 2 cycles at target hold.
    4. `Sabotage Hold Infrastructure` (260 ◈): Disables top Infrastructure Charter for 3 cycles & stalls active construction.
    5. `Subvert Border Villages` (250 ◈): Drops enemy village influence/standing around target hold's 512m ring.
- **Organic Relation Mechanics & Gift Guardrails:**
  - **Diplomatic Gift Guardrails:** Blocked while at War; **3-cycle per-realm cooldown**; **diminishing returns** (`+15 → +10 → +5`) capped at **`+30` Gift Goodwill**, decaying **`−3/cycle`**.
  - **Completed Trade Convoys:** `+3` standing per completed delivery (capped at **`+25` Trade Goodwill**).
  - **Shared Enemy ("Enemy of My Enemy"):** `+20` standing bonus while both kingdoms are at war with a common third kingdom.
  - **Ongoing War Subsidies:** `+3/cycle` goodwill while active (capped at **`+25` Subsidy Goodwill**), decaying `−2/cycle` once ended.
  - **Passive Treaty Drift & Cooling:** Active Truce `+1/cyc`, Trade Charter `+2/cyc`, Defensive Alliance / Vassal `+3/cyc`; negative standing naturally cools `+2/cyc` toward `0` when not at War, Embargoed, or under Letter of Marque.

---

## 7. Personal Journey: Faith, Interactive Ascendancies Mural Hall, Renown & Chronicle

- **Interactive Ascendancies Mural Hall (`src/components/ledger/AscendanciesMuralTab.tsx`):**
  - Continuous 3-chamber horizontal animated stone mural (`translate3d` smooth pan via archway buttons, top switcher, or `←`/`→` arrow keys):
    - **Center Chamber — The Ascendancy Skill Stone:** Interactive carved monolith SVG with 4 radial rune branches (`Martial Prowess`, `Craft & Siege`, `Supernatural Resonance`, `Shadow & Frontier`), live Skill Point spending/refunding, active rune bonus list, and bound Mortal + Supernatural Calling anchors.
    - **West Chamber — Hall of Mortal Callings:** 6 medieval/fantasy classes (`Knight-Errant`, `Ranger-Warden`, `Siege Artificer`, `Guild Battlesmith`, `Veiled Cutthroat`, `Chronicler-Alchemist`) with HYW/Siege/Vanilla weapon affinities, 3 disciplines, and 3 rank milestones.
    - **East Chamber — Hall of Supernatural Callings:** All 8 supernatural transformations (`Vampire`, `Lycanthrope`, `Lich`, `Dragonborn`, `Simbiote`, `Dreamwalker`, `Seraph`, `Ashen`) rendered as illuminated fresco alcoves with repo art (`calling-art/*.jpg` + fallback), full Build Paths, 3-step Questlines, and Unlockable Mantles.
- **Faith (`FaithTab` in `PactsAndChronicle.tsx`):** 8 living patrons with `0–100` Piety progression, patron/intervention art, and 4 threshold boons (`15 / 40 / 70 / 100`).
- **Renown (`RenownTab.tsx`):** Fame vs. Notoriety bar, interactive SVG World Renown Heatmap (`Overview` / `Fame` / `Infamy`), regional deeds, and cosmetic Deed-Qualified Titles.
- **Chronicle (`ChronicleTab`):** Live instant multi-term search with highlighted matches, quick keyword filters, and Xaero Map coordinate jumps.

---

## 8. Key Source Files & NeoForge Sync Map

| Prototype Module | Responsibility | Recommended NeoForge Server Backing |
| :--- | :--- | :--- |
| `src/types/ledger.ts` | Canonical JSON state schema for all ledger payloads | DTO / JSON serializer for embedded Web Ledger HTTP + WS bridge |
| `src/data/holdCatalog.ts` | Hold tiers, 8×8m pieces, starter hold schematics | `HoldBlueprintSavedData` (chunk-packed NBT) |
| `src/data/unitGearCatalog.ts` | HYW (`hyw:*`), Siege (`siegeweapons:*`), Vanilla (`minecraft:*`) gear catalog | Server item registry scan + datapack JSON override |
| `src/components/HoldCustomizerStudio.tsx` | 2D `Customize Hold` blueprint editor | `POST /api/holds/{id}/blueprint` |
| `src/components/UnitCustomizerStudio.tsx` | `Customize Regiment` & `Customize Garrison` studios | `POST /api/templates/regiment`, `POST /api/templates/garrison` |
| `src/components/ledger/RealmTab.tsx` | Overview, Holdings (side-by-side Garrison + Infra), Villages | `KingdomSavedData`, `VillageInfluenceManager` |
| `src/components/ledger/MilitaryTab.tsx` | Battalions (3-panel switcher), Regiments, Muster, War | `BattalionManager`, `RegimentCohesionEngine`, `AiArmyController` |
| `src/components/ledger/DiplomacyTab.tsx` | Foreign Realms, Decrees, Covert Ops, Organic Relations | `DiplomacySavedData`, `AiDiplomacyTick`, `CovertOpExecutor` |
| `src/components/ledger/AscendanciesMuralTab.tsx` | 3-Chamber Ascendancies Mural, Skill Stone & Callings | Player `AttachmentType` (`AscendancyState`: bound callings + rune IDs) |
| `src/components/ledger/XaeroWorldMapModal.tsx` | World tactical map pins, convoys, holds, armies | Xaero waypoint bridge + live entity/hold coordinate feed |
