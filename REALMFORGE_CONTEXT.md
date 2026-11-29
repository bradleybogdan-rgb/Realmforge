# Realmforge Mod (`bannerclaim`) — Project Context for Design & Planning

Use this document as the authoritative architecture and feature reference when brainstorming new features or writing implementation specs for **Realmforge** (Minecraft **1.21.1**, **NeoForge 21.1.x**, Java 21).

---

## 1. Core Architecture Overview
- **Mod ID / Package:** `bannerclaim` / `com.bannerclaim`
- **Target Platform:** Minecraft 1.21.1, NeoForge 21.1.267, Java 21
- **Key Companion Mods:** Xaero's World Map & Minimap, WebGUI 2 (embedded Chromium ledger), Hundred Years War (troop items/units), Iris/Sodium, C2ME, Farfield.
- **Current Authoritative Build:** `realmforge-v9.3-full-ledger-perf-holds-22cultures.jar`
  - Built on top of the `v9.3` experimental base (`CommandViewV94`, `ClaimOutlineV86`, `MapInputV7`, `XaeroSeedTerrainRenderer`, `SiegeVirtualMap`, `HoldCourtyardFlattenerV94`, `FeudalIndependenceV94`, `PlayerWarFatigueV94`, `PathEngineHybridV94`, `SimPerfOptV94`) plus the `v9.3` overlay (`LedgerV94Ext`, `HoldNamePopupScreen`, `RegimentBlockProtectionV94`, updated `PlayerHoldingConstruction`, `LedgerWebBridge`, `HoldingConstructionMath`, and 3 surgical ASM patches on `ClaimEvents`, `NpcHoldTower`, `PatrolMapClick`).

---

## 2. Major Gameplay Systems & Key Classes

### Kingdoms, Diplomacy & Feudalism
- **`DiplomacyManager`**: Kingdom creation, membership, invitations, alliances, non-aggression pacts, wars, scores, heraldry storage (`HeraldryStudioRecipe`), and HYW relation syncing.
- **`FeudalIndependenceV94`**: Vassalage, overlord tribute, buyout petitions (`petition_buyout`, `accept_buyout`, `reject_buyout`), rebellions (`rebel`), and releasing vassals (`release_vassal`).
- **`PlayerWarFatigueV94`**: Kingdom war weariness (`0–100`; `>= 50` halves siege speed, `>= 75` blocks initiating sieges), injected into Ledger state.
- **`PlayerKingdomIdentity`**: Major & Minor Traditions (permanent buffs/drawbacks chosen at kingdom creation; personalities are NPC-only).
- **`LedgerV94Ext`**: Persists per-kingdom **Culture Style** (`cultureForOwner`) and **8-bit RGB Faction Color** (`#RRGGBB`, synced to nearest Minecraft team color) in `SavedData` (`bannerclaim_player_kingdom_style`).

### Holdings, Claims & 22-Culture Architecture Catalogue
- **`ClaimEvents`**: Authoritative claim registry, border alerts, siege flags/breaches, infrastructure, great works, treasuries, and claim cleanup (managed player constructions are exempted via `PlayerHoldingConstruction.isManaged`).
- **`ClaimOutlineV86`**: Renders claim borders as clean territory outlines on Xaero's World Map (replacing the old square chunk grid).
- **`HoldingFootprintPolicy`**: Tiered claim widths (`BASE = 11`, `MAX = 22`; structure widths `9, 12, 16, 20` chunks; claim widths `11, 14, 18, 22` chunks for T1 Outpost / T2 Fort / T3 Castle / T4 Citadel).
- **`HoldingCatalogue` & `ArchitectureLabPlan`**:
  - **22 Cultures × 4 Tiers × 3 Variants = 264 `.rfhold` fixtures** (`data/bannerclaim/hold_catalogue/` + `catalog.csv` with SHA-256 verification).
  - **22 Cultures:** `ashspire`, `canopyhewn`, `cloudstep`, `crescentvault`, `crownvault`, `crownward`, `crowstep`, `deephewn`, `earthpylon`, `eavecrest`, `granitecoil`, `gravevault`, `hearthring`, `ironbraced`, `luminarch`, `reedbound`, `ridgehall`, `stavecrest`, `sunstep`, `tideward`, `vaultspan`, `veilarch`.
  - **Strict RFH1 Constraint:** Only 7 block-entity types are permitted in `.rfhold` files (`minecraft:banner`, `bed`, `barrel`, `furnace`, `blast_furnace`, `smoker`, `chest`), and every block with `state.hasBlockEntity() == true` MUST have a matching entry in `entities` (otherwise `NpcHoldTower.catalogueTemplate()` throws `Block entity mismatch`).
- **3-Phase Player Hold Construction (`PlayerHoldingConstruction`, `NpcHoldTower`, `HoldingConstructionMath`, `LedgerV94Ext`):**
  1. **Phase 1 — Area Clearing & Terrain Blending (`LedgerV94Ext.preparePlayerSite`):** Surveys untouched terrain via `HoldingTerrain.plan(...)`, applies `HoldingTerrain.apply(...)` (clears trees/foliage, levels footprint, blends outer apron), and locks `site.baseY` + `terrainJournal`.
  2. **Phase 2 — Layer-by-Layer Construction (`NpcHoldTower.reconcileConstruction`):** Builds blocks bottom-up across 16 staggered visual stages matching virtual construction progress (`3 economic cycles`).
  3. **Phase 3 — Guaranteed 100% Completion (`LedgerV94Ext.finishPlayerHold`):** Finishes all remaining solid blocks, attachments, and the centered `WHITE_BANNER` claim core in 512-block ticks so holds never stall unfinished.
- **`HoldCourtyardFlattenerV94` & `DistantHoldProxyV94`**: Courtyard flattening and distant hold LOD proxies.

### Regiments, Warfare, Sieges & Map Controls
- **`PatrolManager` & `NpcKingdomManager`**: Virtual + physical player regiments and NPC field companies, economic cycles, fast-forward simulation, and military spatial indexing.
- **`RegimentSpawnSuppression`**: Suppresses natural mob spawning (`NATURAL`, `CHUNK_GENERATION`) within **8 chunks** of any active deployed regiment.
- **`RegimentBlockProtectionV94`**: Prevents non-creative enemy players from breaking or placing blocks within **8 chunks (128 blocks)** of any hostile player or NPC regiment. **Exemption:** Players can always break/place inside their own kingdom's hold claim area unless that hold is currently under siege.
- **`SiegeVirtualMap`, `SiegeKothGeometry`, `PlayerSiegeV92`/`V93`, `SiegeBreachDismantlerV94`, `CapitalRaidPolicyV94`**: Virtualized sieges, King-of-the-Hill siege geometry, breach dismantling, and capital raids.
- **`PathEngineHybridV94`, `CoarseTrailPlannerV94`, `RegimentCombatAIV94`, `RegimentEngineeringV94`, `RegimentSlopeSpeedV94`, `RegimentTacticalMobilityV94`**: Hybrid regiment pathfinding, tactical mobility, slope handling, and combat AI.
- **`CommandViewV94` (+ 4 mixins)**: Top-down RTS command camera view.
- **`MapInputV7`, `MapPopupUIHelperV94`, `MapTooltipV10`, `MapRouteV84`, `MapStateV85`, `PatrolMapClick`, `HoldNamePopupScreen`**: Xaero World Map drag-select, right-click hold info popups, route rendering, and Hold Name modal (returns directly to Xaero's World Map on confirm).
- **`XaeroSeedTerrainRenderer` (+ 3 mixins)**: Distant seed-based terrain rendering on Xaero's World Map.

---

## 3. Embedded WebGUI 2 Ledger (`assets/bannerclaim/web-ledger/`)
- **Backend (`LedgerWebBridge.java` + `LedgerV94Ext.java`):**
  - Local loopback HTTP server (`127.0.0.1:<port>`) with session token auth.
  - Static assets cached in memory (`STATIC_CACHE`), `Cache-Control: public, max-age=3600, immutable` (except `index.html` and `/api/*` which remain `no-store`), gzip compression for assets `>= 512 KB` (`atlas-flow-data.js`).
  - Serves `/culture-art/<culture>.png` isometric previews for all 22 cultures.
  - `foreignRelations` cached with a 5-second TTL to avoid repeated $O(N^2)$ pair scans.
- **Frontend (`index.html`, `ledger.js`, `ledger.css`, `heraldry-studio.js`):**
  - **Lazy-loaded modules (`ensureModule`):** Initial open loads only core Ledger (`ledger.js`, `ledger.css`, `faith`, `callings`, `ledger-experience`). Heavy modules (`atlas-flow-data.js` [9.7 MB], `atlas-effects.js`, `bloodweb-v2`, `heraldry-studio`, `moon-ledger`, `lich-ledger`, `dragon-codex`) load on demand only when opened.
  - **3-Step Kingdom Creation Wizard:**
    - Step 1: Kingdom Name, 8-bit RGB Color Picker, Culture Style dropdown (with description & isometric preview image for all 22 cultures).
    - Step 2: Major & Minor Traditions (locked permanently once established).
    - Step 3: Kingdom Heraldry (Heraldry Studio) & Finalize.
  - **My Kingdom Tab:** Royal Identity card with Hold Style description & preview image, `Open Heraldry Studio`, collapsible dropdowns underneath for `Edit kingdom name & color` (same RGB picker), read-only `Traditions`, and `Members & invitations`.
  - **Holdings Tab:** `Establish a Holding` and `Construction` panels always visible; founding cost shown on button; button disabled if insufficient emeralds + in-ledger refusal alert popup (`ledgerAlert`); confirmation popups (`ledgerConfirm`) disabled across the Ledger; subtabs locked in position (`overflow-y: scroll; scrollbar-gutter: stable; flex: 1 1 0`).
  - **Heraldry Studio (`heraldry-studio.js`):** `paint()` coalesced via `requestAnimationFrame` for smooth slider/drag performance.

---

## 4. Guidelines for New Design Specs (AI Studio → Antigravity)
When designing new features in Google AI Studio for Antigravity to implement:
1. **Specify target layer:** Server gameplay (`com.bannerclaim`), Xaero/Client UI, Web Ledger (`ledger.js`/`ledger.css`/`LedgerWebBridge`), or `.rfhold` catalogue.
2. **Respect performance rules:** No per-tick full-world scans, no forced chunk loads for virtual systems, keep heavy Ledger modules lazy-loaded, and cache static assets/expensive queries.
3. **Output format:** End each design session with a concise **Implementation Spec** listing exact behaviors, edge cases, UI placement, and acceptance criteria so Antigravity can implement it directly.
