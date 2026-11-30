# Copy-Paste Kickoff Prompt for Antigravity

> Copy everything below the line and paste it into Antigravity with this workspace (or the `handoff/` + `src/` folders) attached alongside your main **Realmforge (Minecraft 1.21.1 · NeoForge)** repository.

---

You are integrating the finalized **Realmforge Web Ledger & Grand Strategy Specification** into the main **Realmforge** Minecraft 1.21.1 NeoForge mod repository.

### Source-of-Truth Reference Files Attached
1. `ANTIGRAVITY_HANDOFF.md` — Complete architectural & UX specification for all 8 Ledger tabs, heraldry, customizers, cohesion, AI doctrines, diplomacy, and Ascendancies.
2. `handoff/API_AND_STATE_CONTRACT.md` — Exact JSON state payloads, REST/WebSocket bridge routes, cycle-tick equations, item ID mappings, and SavedData / AttachmentType schemas.
3. `handoff/IMPLEMENTATION_CHECKLIST.md` — 7-phase implementation plan and verification checklist.
4. `src/` (React + TypeScript + Tailwind reference prototype) — Exact UI layout, state transitions, and visual design tokens to port into the mod's embedded web-ledger frontend (`assets/bannerclaim/web-ledger` or the mod's existing web-ledger asset directory).

### Non-Negotiable Design & Gameplay Rules
1. **Inspect First, Never Break Existing Mod Code:** Map the existing NeoForge package structure, web-ledger HTTP/WS server, `SavedData` classes, entity/regiment managers, and companion mod hooks (`hyw:*`, `siegeweapons:*`, `minecraft:*`, Xaero's World Map) before writing code. Preserve existing worlds and migrations safely.
2. **Heraldry Rule:** One heraldry banner per **Kingdom** (`HoldHeraldry`). Holdings inherit their parent Kingdom's heraldry; never render per-hold heraldry overrides. Show the player's Kingdom heraldry beside their kingdom name in `Realm → Overview`, `Your Holdings`, and the Quick Info Bar.
3. **Immersive Customizer Naming & Modded Gear:**
   - Name the three studios **`Customize Hold`**, **`Customize Regiment`**, and **`Customize Garrison`** (never "Lab").
   - Populate Regiment & Garrison loadout selectors with **Hundred Years War (`hyw:*`)**, **Medieval Siege Weapons (`siegeweapons:*`)**, **Vanilla 1.21 (`minecraft:*`)**, plus live registry lookup / custom `modid:item_id` entry for any modded item installed in the pack.
4. **No Vertical Scroll Bloat (Above-the-Fold Layouts):**
   - `Your Holdings`: side-by-side **Hold Garrison** (left) and **Hold Infrastructure** (right).
   - `Battalions`: compact Battalion Hero with contextual straggler/cohesion/siege alerts + 3-panel switcher (`Orders & Regiments` / `Virtual Battlefield` / `Specializations`) + `Select Regiments on Mini-Map`.
   - `Diplomacy`: compact Foreign Realm Hero + live **Standing Factors** strip + side-by-side **Decree Workbench** (left) and clickable **Known Territories** + **AI Personality & Doctrine** (right).
5. **Unified Cohesion & Proximal Battalions (Player + AI):**
   - Gradual cohesion bands: `80–100%` Steady (`0` roll penalty), `60–79%` Tested (`-1`), `30–59%` Shaken (`-2`, Siege Locked), `0–29%` Disorganized (`-4`, Siege Locked).
   - Battalion Combined Cohesion is strength-weighted across member regiments; an individual `0%` regiment can participate in a siege only inside a battalion whose Combined Cohesion is `≥ 60%` (while still taking its own roll penalty).
   - Regiments must fall back and station at a friendly hold to recover cohesion (`+12%/cycle`) and clear `Disorganized` stacks (`-1/cycle`).
   - Battalions wait for physically distant stragglers to converge before marching as a united formation, stay locked as a single command until explicitly Disbanded, and AI kingdoms follow the exact same battalion assembly and cohesion-recovery doctrine.
6. **Organic Diplomacy & Diplomatic Gift Guardrails (Airtight Mechanics Only):**
   - Every decree and covert op must hook into real server mechanics (zero fake metrics).
   - **Diplomatic Gift:** Disabled at War; **3-cycle per-realm cooldown**; **diminishing returns (`+15 → +10 → +5`)** capped at **`+30` Gift Goodwill**, decaying **`−3/cycle`**.
   - **Organic Standing Drivers:** Completed trade convoys (`+3/delivery`, cap `+25`), shared active war enemy (`+20` / `+2/cycle` drift while shared), ongoing war subsidies (`120 ◈/cycle` to AI treasury, `+3/cycle` up to `+25`, decays `−2/cycle` when stopped), passive treaty drift (`+1/cyc` NAP, `+2/cyc` Trade Charter, `+3/cyc` Ally/Vassal), and natural cooling (`+2/cyc` toward `0` when below `0` and not at War/Embargoed/Marque).
7. **Interactive 3-Chamber Ascendancies Mural:**
   - The main `Ascendancies` page MUST be the interactive 3-chamber horizontal animated stone mural (`src/components/ledger/AscendanciesMuralTab.tsx`): **Center** carved Skill Tree Stone (4 rune branches, spend/refund/reset skill points), **Left** Hall of Mortal Callings (6 classes), **Right** Hall of Supernatural Callings (8 supernatural transformations with builds, questlines, and mantles). Persist bound callings and unlocked rune IDs in a NeoForge player `AttachmentType`.

### Execution Workflow
Work through `handoff/IMPLEMENTATION_CHECKLIST.md` **one phase at a time (Phases 1 → 7)**:
- For each phase, inspect existing mod classes first, implement the Java/NeoForge backend + Web Ledger frontend wiring, run Gradle compile/tests (`./gradlew build` or `./gradlew compileJava`) and frontend `npm run build` / `npm run lint`, and confirm every acceptance check before advancing to the next phase.
- Replace the prototype's mock state (`src/data/ledgerMockData.ts`) with live reads/mutations against the mod's embedded HTTP/WS API defined in `handoff/API_AND_STATE_CONTRACT.md`, while keeping the prototype's exact TypeScript types (`src/types/ledger.ts`) as the shared wire contract.
