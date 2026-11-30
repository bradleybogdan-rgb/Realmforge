# Realmforge — Web Ledger API, State & Simulation Contract

This document defines the exact wire payloads, endpoints, cycle-tick formulas, and NeoForge persistence targets matching `src/types/ledger.ts` and `src/App.tsx`.

---

## 1. Web Ledger Bridge Architecture

- **Frontend Build Output:** Run `npm run build` (`vite build`) in this prototype to emit the static bundle (`dist/`). Configure `base: './'` in `vite.config.ts` if serving from a subpath inside the embedded mod HTTP server (e.g., `/ledger/`).
- **Transport:**
  - `GET /api/ledger/snapshot` — Returns full hydrated state (`LedgerSnapshot`) for the authenticated player's session token.
  - `WS /api/ledger/stream` — Pushes incremental state deltas (cycle ticks, convoy movements, cohesion/siege alerts, chronicle entries, covert intel updates) to open browser/CEF clients.
  - `POST /api/ledger/...` — Mutating commands (all validated server-side against player role, treasury, cooldowns, and 12-chunk blockade rules).

### Canonical `LedgerSnapshot` Payload (Maps 1:1 to `src/types/ledger.ts`)
```json
{
  "day": 49,
  "kingdom": "KingdomRecord (name, heraldry, treasury, directive, majorTraditionId, minorTraditionId, ...)",
  "members": "KingdomMember[]",
  "holdings": "HoldingRecord[]",
  "villages": "VillageRecord[]",
  "marketStock": "MarketCommodity[]",
  "convoys": "TradeConvoy[]",
  "battalions": "BattalionRecord[]",
  "regiments": "RegimentRecord[]",
  "regimentTemplates": "DoctrineTemplate[]",
  "garrisonTemplates": "GarrisonTemplate[]",
  "realms": "ForeignRealm[]",
  "personalProfile": "PersonalProfile",
  "ascendancyState": {
    "skillPointsAvailable": 6,
    "unlockedRuneIds": ["core_heart"],
    "boundMortalCallingId": "vanguard",
    "boundSupernaturalCallingId": "vampire",
    "selectedSupernaturalMantle": "Blood Regent"
  },
  "chronicle": "ChronicleEntry[]"
}
```

---

## 2. REST Command Endpoints

### Realm, Heraldry & Holdings
- `POST /api/realm/heraldry` — Updates the Kingdom's single `HoldHeraldry` (`pattern`, `primary`, `secondary`, `charge`, `chargeColor`). Automatically propagates to all owned holdings & banners.
- `POST /api/holds/{holdId}/blueprint` — Saves `Customize Hold` 2D grid schematic (`HoldTierId`, `culture`, placed `8×8m` pieces) into `HoldBlueprintSavedData`.
- `POST /api/holds/{holdId}/infra/build` — Builds Lv. 1 Foundation (`category: InfraCategoryId`). Blocked if hold is `blockaded` (enemy regiment within 12 chunks) or slots full (`HOLD_TIERS[tier].defaultSlots`).
- `POST /api/holds/{holdId}/infra/{infraId}/charter` — Permanent Lv. 2 branch choice (`charterId` from the 3 charters of that category). Blocked if `blockaded`.
- `POST /api/holds/{holdId}/infra/{infraId}/upgrade` — Upgrades Lv. 2+ up to `maxLevel`. Blocked if `blockaded`.
- `DELETE /api/holds/{holdId}/infra/{infraId}` — Deconstructs infrastructure and refunds `floor(investedCost * 0.50)` emeralds to kingdom treasury.
- `POST /api/holds/{holdId}/garrison/template` — Assigns `garrisonTemplateId` to the hold's Permanent Hold Watch.
- `POST /api/holds/{holdId}/garrison/reinforce` — Adds `+6` Watch soldiers up to `garrisonCap` for `template.reinforceCostPer6`. Blocked if `blockaded`.
- `POST /api/holds/{holdId}/garrison/muster-regiment` — Detaches Watch troops into a new field regiment.

### Regiment & Garrison Customizers (`Customize Regiment` / `Customize Garrison`)
- `GET /api/catalog/gear` — Returns combined gear catalog: `hyw:*` (Hundred Years War), `siegeweapons:*` (Medieval Siege Weapons), `minecraft:*` (Vanilla 1.21), plus server-registered modded weapons/armor/mounts.
- `POST /api/templates/regiment` / `DELETE /api/templates/regiment/{id}` — Creates/updates/deletes a `DoctrineTemplate` (`unitSlots: UnitSlotLoadout[]` with exact soldier counts, `weapon`, `offhand`, `armor`, `helmet`, `mount` accepting any `modid:item_id`).
- `POST /api/templates/garrison` / `DELETE /api/templates/garrison/{id}` — Creates/updates/deletes a `GarrisonTemplate` (`unitSlots` percentage shares summing to `100`, computing `siegeDefenseBonus` and `reinforceCostPer6`).

### Military, Battalions & Cohesion
- `POST /api/military/directive` — Sets `KingdomDirectiveId` (`manual`, `disperse`, `frontier_defense`, `trade_escort`, `border_offensive`).
- `POST /api/military/muster` — Musters a regiment from a `DoctrineTemplate` at a non-blockaded owned hold.
- `POST /api/military/regiments/{id}/replenish` — Restores casualties when stationed at a non-blockaded friendly hold.
- `POST /api/military/battalions` — Creates battalion slot (max 6).
- `POST /api/military/battalions/{id}/spec` — Sets `BattalionSpecializationId` (`Line`, `Ranger`, `Strike`, `Scout`, `Stealth`, `Artillery`, `Sentinel`, `Raider`, `Support`).
- `POST /api/military/battalions/{id}/members` — Adds/removes regiments; triggers proximity check (`> 96m` or different hold flags stragglers & halts united march until rallied).
- `POST /api/military/battalions/{id}/formation` — Saves `formationPreset` + `placements: BattalionRegimentPlacement[]` (`x`, `y`, `facingDeg`, `widthMeters`, `formation`).
- `POST /api/military/battalions/{id}/order` — Issues battalion order (`Garrison`, `Frontier Patrol`, `Campaign`, `Form Up`, `Hold Position`, `Rally Stragglers`, `Disband`).

### Economy & Trade Convoys
- `POST /api/economy/convoys/dispatch` — Dispatches armored wagon (`250 ◈`), `originHoldId`, `destRealmId`, `escortRegimentIds` (`0–3` flank escorts: Left, Right, Rear), and auto-populates `avoidRealmIds` for `WAR` realms.
- `POST /api/economy/convoys/{id}/escorts` — Attaches/detaches up to 3 escort regiments.
- `POST /api/economy/convoys/{id}/waypoints` — Adds/removes/reorders custom detour waypoints or toggles `threatAware`.
- `POST /api/economy/market/buy` — Buys `qty` of a Pooled Market commodity (supplied by 512m village rings + completed convoys).

### Diplomacy & Covert Operations
- `POST /api/diplomacy/{realmId}/decree` — Executes one of:
  - `alliance` | `trade_charter` | `nap` | `subsidy` | `gift` | `hold_exchange` | `revoke_treaty`
  - `declare_war` | `peace` | `embargo` | `letter_of_marque` | `blockade` | `vassalize`
  - `covert` with `op: 'intelligence' | 'mutiny' | 'open_gate' | 'sabotage' | 'unrest'` and `targetHoldName`.

### Personal Journey (Faith, Ascendancies Mural, Renown)
- `POST /api/personal/faith/pledge` — Switches active patron (`activeFaithId`).
- `POST /api/personal/ascendancy/rune` — Unlocks or refunds a Skill Stone node (`nodeId`, `action: 'unlock' | 'refund' | 'reset'`) validating `requires` prerequisites and `skillPointsAvailable`.
- `POST /api/personal/ascendancy/calling` — Swears a Mortal Calling (`vanguard`, `warden`, `artificer`, `battlesmith`, `cutthroat`, `alchemist`) or binds a Supernatural Calling (`vampire`, `lycanthrope`, `lich`, `dragonborn`, `simbiote`, `dreamwalker`, `seraph`, `ashen`) and active mantle.
- `POST /api/personal/title` — Equips a Deed-Qualified Title (`activeTitle`).

---

## 3. Exact Server Cycle-Tick Equations (Source of Truth)

Implement these exact formulas in your NeoForge realm cycle ticker (matching `handleAdvanceCycle` and `handleExecuteDecree` in `src/App.tsx`):

### A. Diplomatic Gift Guardrails
- **Cost:** `300 ◈`
- **Hard Blocks:**
  - Forbidden if `realm.relation === 'WAR'`.
  - Forbidden if `realm.giftCooldownCycles > 0` (`3` cycles cooldown after each gift).
  - Forbidden if `realm.giftGoodwill >= 30` (hard cap).
- **Diminishing Returns Tier:**
  - If `giftGoodwill < 15` → base gain `+15`
  - Else if `giftGoodwill < 25` → base gain `+10`
  - Else → base gain `+5`
  - Actual gain = `min(baseGain, 30 - giftGoodwill)`
- **Result:** `score = clamp(score + actualGain, -100, 100)`, `giftGoodwill += actualGain`, `giftCooldownCycles = 3`.
- **Per-Cycle Decay:** `giftCooldownCycles = max(0, giftCooldownCycles - 1)`; `giftDecay = min(giftGoodwill, 3)`; `giftGoodwill -= giftDecay`; `score -= giftDecay`.

### B. Organic Standing Modifiers (Per Cycle)
1. **Completed Trade Convoys:** Each convoy reaching `100%` delivery to `realm` (when `relation !== 'WAR'` and `!embargoed`) grants `min(25 - tradeGoodwill, 3)` to `tradeGoodwill` and `score`, plus deposits `estimatedProfit` emeralds and restocks Pooled Markets.
2. **Ongoing War Subsidies:** While `subsidized && relation !== 'WAR'`, transfers `120 ◈` from player treasury to `realm.treasury` and grants `min(25 - subsidyGoodwill, 3)` to `subsidyGoodwill` and `score`. When inactive, `subsidyGoodwill` decays by `min(subsidyGoodwill, 2)` per cycle.
3. **Shared Active War Enemy:** If `realm.relation !== 'WAR'` and `realm.atWarWith` intersects the player's active `WAR` realms, grants `+20` standing affinity (in cycle tick: `+2/cycle` while `score < 85`).
4. **Passive Treaty Drift:** `ALLY` / `DEFENSIVE_ALLY` / `VASSAL` `+3/cycle`; `TRADE` `+2/cycle`; `NAP` `+1/cycle`.
5. **Natural Cooling:** If `score < 0` and `relation !== 'WAR'` and `!embargoed` and `!marqueActive`, drifts `+min(2, -score)` toward `0`.

### C. Unified Cohesion & Siege Eligibility
- **Cohesion Bands (Per Regiment):**
  - `80–100`: Steady (`0` roll penalty, siege eligible)
  - `60–79`: Tested (`-1` roll penalty, siege eligible)
  - `30–59`: Shaken (`-2` roll penalty, **Siege Locked**)
  - `0–29`: Disorganized (`-4` roll penalty, **Siege Locked**)
  - Each `disorganizedStacks` adds an additional `-2` roll penalty.
- **Battalion Combined Cohesion:**
  $$\text{CombinedCohesion} = \frac{\sum_{r \in B} (r.\text{cohesion} \times \max(1, r.\text{strength}))}{\sum_{r \in B} \max(1, r.\text{strength})}$$
- **Siege Gate:** A battalion can launch/sustain a siege iff `CombinedCohesion >= 60` (allowing a `0%` regiment inside a strong battalion to join while taking its own penalties).
- **Friendly Hold Recovery (Per Cycle):** For any regiment with `atFriendlyHoldId != null` and `!inCombat`:
  - `cohesion = min(100, cohesion + 12)`
  - `disorganizedStacks = max(0, disorganizedStacks - 1)`

### D. Airtight Covert Op Effects
| Op ID | Cost | Notoriety | Exact Server Effect |
| :--- | :---: | :---: | :--- |
| `intelligence` | `150 ◈` | `+5` | Sets `intelRevealed = true` for `6` cycles; pushes enemy Watch counts & live convoy coords to Xaero Map. |
| `mutiny` | `240 ◈` | `+15` | Applies `-25` cohesion & `+1` `disorganizedStacks` to enemy field regiments near target hold. |
| `open_gate` | `280 ◈` | `+15` | Reduces target hold Watch garrison by `25%` (min `6`) & strips Fort Siege Defense bonus for `2` cycles. |
| `sabotage` | `260 ◈` | `+15` | Disables target hold's highest-level Infrastructure Charter for `3` cycles & pauses active build timer. |
| `unrest` | `250 ◈` | `+15` | Drops village standing within `512m` of target hold by `-25` & reduces enemy Pooled Market restock. |

---

## 4. Recommended NeoForge Persistence Targets

| Domain | NeoForge Mechanism | Stored Fields |
| :--- | :--- | :--- |
| Kingdoms, Heraldry, Holdings, Infra | `KingdomSavedData` (`SavedData`) | `HoldHeraldry`, holdings, `HoldInfrastructure[]`, 12-chunk blockade flags, `HoldBlueprintSavedData` |
| Templates (`Customize Regiment` / `Garrison`) | `UnitTemplateSavedData` (`SavedData`) | `DoctrineTemplate[]`, `GarrisonTemplate[]` with `modid:item_id` strings |
| Battalions & Regiments | `MilitarySavedData` (`SavedData`) | `BattalionRecord[]`, `RegimentRecord[]`, cohesion, `disorganizedStacks`, relative formation placements |
| Diplomacy & AI States | `DiplomacySavedData` (`SavedData`) | `ForeignRealm[]`, `giftCooldownCycles`, `giftGoodwill`, `tradeGoodwill`, `subsidyGoodwill`, `atWarWith`, active treaties/embargo/marque/subsidy flags, covert timers |
| Economy & Convoys | `TradeSavedData` (`SavedData`) | `TradeConvoy[]`, escort links, waypoints, `MarketCommodity[]`, 512m village influence links |
| Player Ascendancies, Faith & Renown | `AttachmentType<PlayerJourneyData>` (NeoForge Data Attachment) | `boundMortalCallingId`, `boundSupernaturalCallingId`, `unlockedRuneIds`, `skillPoints`, `activeFaithId`, `faithPiety`, `regionalRenown`, `deedTitles`, `activeTitle` |
