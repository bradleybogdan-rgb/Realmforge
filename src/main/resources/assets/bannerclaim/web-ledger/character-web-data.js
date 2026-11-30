'use strict';

// Aptitude and Mastery design concepts for the client-side planner.
const characterWebDesign = {
  "branches": [
    [
      "Combat",
      "martial",
      [
        [
          "Guard Drill",
          "See the direction of the last hit absorbed by your shield."
        ],
        [
          "Measured Strike",
          "A fully charged sword hit after a block wears the blade less."
        ],
        [
          "Draw Check",
          "A held bow shows a cue when it reaches full draw."
        ],
        [
          "Counterstep",
          "A melee block briefly quickens your sidestep when you lower the shield."
        ],
        [
          "Weapon Swap",
          "Switching between a melee weapon and ranged weapon briefly steadies your aim."
        ],
        [
          "Fetch the Fletching",
          "You can pick embedded arrows out of your own shield outside combat."
        ],
        [
          "Shield Catch",
          "A well-timed block of a melee hit briefly slows the attacker. Has a cooldown."
        ],
        [
          "Follow Through",
          "An axe hit on a freshly lowered shield interrupts the target's next sprint."
        ],
        [
          "Light Footwork",
          "With two light armor pieces, landing a sprint hit reduces your next sprint's hunger cost."
        ],
        [
          "Rested Shot",
          "Crouching before a bow draw briefly narrows shot spread."
        ],
        [
          "Duelist's Read",
          "After blocking the same melee attacker twice, get a timing cue for a short counter window."
        ],
        [
          "Guard Break",
          "A fully charged axe strike that breaks a block briefly exposes the target to your next sword hit."
        ],
        [
          "Walking Draw",
          "Bow movement slows you less while walking backward with light armor."
        ],
        [
          "Pinning Shot",
          "A fully drawn arrow that hits a sprinting foe briefly slows them. Has a target cooldown."
        ],
        [
          "Riposte",
          "Your first fully charged sword hit after a timely block briefly staggers the attacker."
        ],
        [
          "Second Guard",
          "A sword hit after a shield block reduces the shield wear from your next successful block."
        ],
        [
          "Crossbow Drill",
          "Reloading a crossbow while standing on solid ground is faster after a clean dodge."
        ],
        [
          "Recover the Line",
          "Breaking line of sight after a landed bow hit speeds the next draw slightly."
        ],
        [
          "Narrow Guard",
          "A last-moment block stops shield-piercing knockback and primes Riposte. Your shield covers a narrower angle."
        ],
        [
          "Marksman's Brace",
          "A fully drawn shot from a stationary crouch pushes a target farther. Moving draws take longer."
        ]
      ]
    ],
    [
      "Warfare",
      "martial",
      [
        [
          "Siege Survey",
          "Inspect allied defenses to see recent damage and repairs."
        ],
        [
          "Gate Drill",
          "An allied gate you operate shows how many friendly players are in its swing area."
        ],
        [
          "Field Signals",
          "Mark an enemy approach with a banner ping visible to your nearby squad."
        ],
        [
          "Braced Barricade",
          "Barricades you repair stay intact through one additional impact during a siege."
        ],
        [
          "Stockpile Check",
          "Your siege supply chest lists spare tools, repair materials and ammunition."
        ],
        [
          "Signal Relay",
          "A squadmate at an allied banner can forward your approach marker once."
        ],
        [
          "Sapper's Eye",
          "Inspect damage to authorized fortifications to reveal a recent impact point."
        ],
        [
          "Repair Crew",
          "Alternating repairs with another defender reduces your next repair's tool wear."
        ],
        [
          "Sortie Marker",
          "Set a rally point outside a friendly gate that expires after the squad leaves it."
        ],
        [
          "Clear the Breach",
          "Mark a damaged passage that nearby allies can see through smoke."
        ],
        [
          "Counterbattery",
          "A real impact against your defenses can leave a coarse bearing to the shot's origin."
        ],
        [
          "Reserve Stores",
          "Assign a sealed repair cache to a defensive position with a visible restock threshold."
        ],
        [
          "Hold the Crossing",
          "Plant a squad banner to mark safe approaches around a drawbridge or ford."
        ],
        [
          "Breach Ward",
          "A prepared barrier cushions the first hostile impact against it during an active siege."
        ],
        [
          "Range Log",
          "Record impact positions your crew has sighted from a fixed firing position."
        ],
        [
          "Fall Back",
          "Route defenders to the next allied banner when a gate is breached."
        ],
        [
          "Ammunition Train",
          "Share a loading manifest with crew members when assigned siege stores run low."
        ],
        [
          "Sapper Team",
          "Mark one exposed siege feature so authorized allies can see which tools damage it."
        ],
        [
          "Emplaced Battery",
          "A spotter can mark confirmed impacts for your crew while you operate a fixed launcher. Relocating the launcher clears the marks."
        ],
        [
          "Last Redoubt",
          "A designated fallback banner enables one fast group repair from stocked supplies. It consumes the local repair reserve."
        ]
      ]
    ],
    [
      "Leadership",
      "civic",
      [
        [
          "Crew Roster",
          "Show an opt-in roster of available allies around your banner."
        ],
        [
          "Clear Orders",
          "Give your squad a named task that appears beside its current objective."
        ],
        [
          "Work Detail",
          "Assign a task to a volunteer with a materials checklist."
        ],
        [
          "Rally Call",
          "A squadmate who acknowledges a rally marker can see the banner's direction."
        ],
        [
          "Shift Change",
          "Hand off a crew objective without clearing its completed steps."
        ],
        [
          "Muster Board",
          "Display which roles are filled for a planned expedition or civic job."
        ],
        [
          "Relief Crew",
          "A substitute can claim an active task and inherit its supply notes."
        ],
        [
          "Formation Mark",
          "Show consenting allies where to stand around an assigned position."
        ],
        [
          "Tool Crib",
          "Mark loaned tools and show whom to return them to."
        ],
        [
          "Crew Brief",
          "Attach a short map note to a shared objective."
        ],
        [
          "Anchor Point",
          "A squad allowed to rally on you sees a warning when the group gets stretched out."
        ],
        [
          "Watch Rotation",
          "An assigned relief watch gets a local alert when the current watch leaves."
        ],
        [
          "Shared Burden",
          "Distribute supply requests among volunteers and close duplicates when one is filled."
        ],
        [
          "Crew Ledger",
          "Record completed civic work against the specific participating crew."
        ],
        [
          "Rally Standard",
          "Under a planted banner, coordinated shield blocks reduce shield wear once per volley."
        ],
        [
          "Emergency Muster",
          "Responders who opt into an urgent muster see the nearest safe rally site."
        ],
        [
          "Delegated Command",
          "Let a named deputy update one active objective while you are away."
        ],
        [
          "Charter Crew",
          "A completed public project records named contributors in the Chronicle."
        ],
        [
          "Hold the Standard",
          "A planted banner extends your active orders and rally cues. Its placement is visible to opposing siege scouts."
        ],
        [
          "Working Council",
          "Two deputies can advance different parts of a charter project. Major changes require both deputies to agree."
        ]
      ]
    ],
    [
      "Diplomacy",
      "civic",
      [
        [
          "Local Custom",
          "See the local protocol before opening a formal negotiation."
        ],
        [
          "Introductions",
          "Learn which NPC can speak for a settlement on your chosen topic."
        ],
        [
          "Common Ground",
          "See one shared interest when an envoy agrees to discuss terms."
        ],
        [
          "Letter of Passage",
          "Write a defined transit request that a settlement can review."
        ],
        [
          "Good Standing",
          "See the local actions that contributed to a faction's current opinion of you."
        ],
        [
          "Neutral Venue",
          "Propose a known meeting point outside either party's garrison."
        ],
        [
          "Safe Visit",
          "A signed transit agreement visibly marks the approved route and expiry."
        ],
        [
          "Restitution",
          "Propose a specific material repair for a recent grievance and track its delivery."
        ],
        [
          "Witness Record",
          "A willing witness can attach a signed account to a negotiation."
        ],
        [
          "Counteroffer",
          "See the previous draft alongside the terms an envoy sends back."
        ],
        [
          "Border Charter",
          "Include reciprocal passage terms in the same agreement."
        ],
        [
          "Local Sponsor",
          "A consenting local backer can vouch for one proposal, with their name recorded."
        ],
        [
          "Quiet Mediation",
          "Open a private mediation session with both parties' consent."
        ],
        [
          "Public Hearing",
          "Attach testimony from multiple consenting speakers to one disputed clause."
        ],
        [
          "Open Embassy",
          "An accepted embassy can host formal negotiations with distant allies."
        ],
        [
          "Conditional Truce",
          "Propose a ceasefire with clear trigger, duration and boundary clauses."
        ],
        [
          "Arbitration",
          "Both parties can appoint a neutral witness to certify whether a condition was fulfilled."
        ],
        [
          "Chronicle Witness",
          "A signed, fulfilled treaty adds an agreed summary to the Chronicle."
        ],
        [
          "Bound Envoy",
          "A signed compact grants approved access and a direct channel to its signatories. Breaching the compact suspends both."
        ],
        [
          "Open Treaty",
          "Publish a successful treaty to strengthen its local legitimacy. Its clauses become visible to rival factions."
        ]
      ]
    ],
    [
      "Trade",
      "civic",
      [
        [
          "Price Book",
          "Save recent quoted market prices in a ledger at a stall."
        ],
        [
          "Shopkeeping",
          "Mark one stall to summarize turnover for the goods you stock."
        ],
        [
          "Cargo List",
          "Attach a manifest to a shipment and reconcile the delivered count."
        ],
        [
          "Appraise Lot",
          "Inspect wear and enchantments before accepting a bulk equipment listing."
        ],
        [
          "Standing Order",
          "Post a recurring purchase request with a budget and expiry."
        ],
        [
          "Waybill",
          "Mark a shipment with a destination and see whether it was signed for."
        ],
        [
          "Trusted Broker",
          "A completed order lets the same buyer renew its terms from the ledger."
        ],
        [
          "Supply Contract",
          "Offer a staged delivery so each accepted batch can be paid for separately."
        ],
        [
          "Caravan Cache",
          "Reserve one signed container for replacement supplies along a trade route."
        ],
        [
          "Fair Weight",
          "See which stacks will be rejected before submitting a delivery."
        ],
        [
          "Local Network",
          "Shops you have traded with can signal shortages for goods you sell."
        ],
        [
          "Escrow Clerk",
          "Both sides can deposit goods for an exchange that completes when terms match."
        ],
        [
          "Route Ledger",
          "Compare realized shipment yields after costs and delays."
        ],
        [
          "Backhaul",
          "Offer unused return cargo space to a consenting trading partner."
        ],
        [
          "Market Maker",
          "Leave separate buy and sell offers with firm price bounds and a shared capital reserve."
        ],
        [
          "Priority Freight",
          "Reserve space for a time-sensitive shipment paid for from a freight budget."
        ],
        [
          "Insured Cargo",
          "Post a deposit-backed loss clause both traders must accept before departure."
        ],
        [
          "Bonded Stores",
          "Add a shared, auditable warehouse to a trade agreement."
        ],
        [
          "Wholesale Charter",
          "Set up recurring bulk purchases at agreed terms. Your deposit stays tied up until delivery or expiry."
        ],
        [
          "Caravan Charter",
          "Sponsor one caravan route for improved consignment capacity. Its operating costs rise when runs leave partly empty."
        ]
      ]
    ],
    [
      "Crafting",
      "craft",
      [
        [
          "Bench Notes",
          "Pin one crafting recipe and show what is missing from your carried materials."
        ],
        [
          "Edge Care",
          "A grindstone inspection estimates uses remaining before your tool breaks."
        ],
        [
          "Pattern Book",
          "Save the material list from a set of building blocks you have made."
        ],
        [
          "Field Repair",
          "A fresh repair at an anvil grants a brief buffer against tool wear."
        ],
        [
          "Material Study",
          "An anvil preview shows the repair efficiency of the material you supply."
        ],
        [
          "Stone Pattern",
          "A stonecutter shows which pieces can be cut from the selected block."
        ],
        [
          "Smith's Mark",
          "Mark your own gear and track its maker and first issue in the item tooltip."
        ],
        [
          "Refit",
          "Once per item, reduce the XP surcharge for renaming and repairing a tool in one operation."
        ],
        [
          "Matching Batch",
          "Queue a supported pattern at a bench and see the exact total of blocks required."
        ],
        [
          "Scaffolder",
          "Scaffolding placed beside your marked project spends less placement exhaustion."
        ],
        [
          "Tempered Tool",
          "A repaired tool loses less durability during repeated use on its marked material type."
        ],
        [
          "Salvager",
          "Strip an unenchanted worn tool for a capped fraction of its original inputs."
        ],
        [
          "Mason's Gauge",
          "Check aligned elevations and facing across a row of cut stone."
        ],
        [
          "Stock Template",
          "Generate a supply checklist from planned repairs at an allied workshop."
        ],
        [
          "Anvil Rhythm",
          "Combining matching materials on consecutive repairs reduces the second repair's XP cost."
        ],
        [
          "Spare Head",
          "Carry one prepared replacement for a marked tool to restore partial durability at a bench."
        ],
        [
          "Material Standard",
          "Assign one same-material set for a wear bonus when used at its marked workshop."
        ],
        [
          "Batch Ledger",
          "A marked furnace bank shows which furnaces still need fuel or material for a repeat run."
        ],
        [
          "Maker's Temper",
          "One personally maintained tool wears much slower at its chosen task. Off-task work wears it faster."
        ],
        [
          "Foundry Run",
          "After a full smelting batch, your next matching batch retains the bank's remaining heat. Changing materials clears the retained heat."
        ]
      ]
    ],
    [
      "Engineering",
      "craft",
      [
        [
          "Circuit Notes",
          "Read the signal strength of a targeted redstone line with a probe tool."
        ],
        [
          "Pulse Check",
          "Tag a redstone component to record its last transition."
        ],
        [
          "Machine Labels",
          "Name input and output containers on your own machine."
        ],
        [
          "Diagnostic Lamp",
          "Configure a nearby indicator to warn when a tagged input goes empty."
        ],
        [
          "Motion Check",
          "Preview the travel direction of a piston when inspecting its face."
        ],
        [
          "Loading Gate",
          "A marked supply hopper warns its operator before accepting an unexpected item."
        ],
        [
          "Circuit Breaker",
          "An installed manual cutoff protects one authorized circuit when you service it."
        ],
        [
          "Service Access",
          "Tag the blocks you must reach to maintain an assembly."
        ],
        [
          "Buffer Stock",
          "Show the available reserve beside a marked machine's input."
        ],
        [
          "Parts Order",
          "Generate a restock list from a machine's configured spare bin."
        ],
        [
          "Feedback Loop",
          "A monitored circuit that stalls can signal its cutoff location to the operator."
        ],
        [
          "Redstone Overlay",
          "Trace recent pulses on nearby components you tagged with your probe."
        ],
        [
          "Fast Changeover",
          "Save two filter configurations and switch them at an authorized machine."
        ],
        [
          "Workshop Feeder",
          "Prioritize matching inputs for a single registered production line."
        ],
        [
          "Hot Restart",
          "A serviced line resumes from its staged input after a manual shutdown."
        ],
        [
          "Fail Closed",
          "An instrumented door shuts safely on power loss if its reserve actuator is stocked."
        ],
        [
          "Stock Governor",
          "A marked line signals to stop when a configured output threshold is reached."
        ],
        [
          "Maintenance Window",
          "A manually serviced machine keeps its work order ready for its next operator."
        ],
        [
          "Manual Override",
          "Restart a stalled line promptly from a control station. Its automatic restart stays disabled while override is fitted."
        ],
        [
          "Dedicated Line",
          "A commissioned line wastes fewer inputs on repeated runs. Reassigning its recipe requires a new calibration."
        ]
      ]
    ],
    [
      "Magic",
      "arcane",
      [
        [
          "Brewing Notes",
          "A brewing stand you inspect lists known potion steps for the item in hand."
        ],
        [
          "Reagent Care",
          "Fresh potion reagents in a marked satchel are sorted by their next brewing use."
        ],
        [
          "Enchanter's Read",
          "See the book and shelf conditions affecting an enchantment offer."
        ],
        [
          "Bottle Keeper",
          "After drinking a potion, put its empty bottle directly into an open satchel slot."
        ],
        [
          "Focus Breathing",
          "After a period of standing still, your next drink is slightly quicker."
        ],
        [
          "Spell Research",
          "Record discovered potion effects and supported spell schools in a journal."
        ],
        [
          "Field Alchemy",
          "A potion you drink after swapping away from a weapon interrupts movement less."
        ],
        [
          "Antidote Kit",
          "Once per rest, drinking milk can clear poison while retaining one designated potion effect."
        ],
        [
          "Reagent Ledger",
          "Preview the full ingredient cost of a pinned brew or supported spell inscription before committing materials."
        ],
        [
          "Rune Reader",
          "A marked enchanted item in your kit shows the condition that triggers its effect."
        ],
        [
          "Brew Reserve",
          "Label one potion slot as a reserve so your quick-use binding can prioritize it."
        ],
        [
          "Catalyst Recovery",
          "A successful, manually tended brew has a small chance to return some brewing fuel."
        ],
        [
          "Formulary",
          "Highlight compatible follow-up reagents for a brew in progress, or known follow-ups for your last supported spell school."
        ],
        [
          "Reagent Reserve",
          "Reserve a limited supply in your satchel for a pinned brew or supported inscription."
        ],
        [
          "Battle Tonic",
          "Drawing your weapon just after drinking a speed potion briefly steadies weapon handling."
        ],
        [
          "Antidote Reserve",
          "A prepared antidote slot is highlighted when you receive poison or Wither."
        ],
        [
          "Ritual Practice",
          "Ritual progress briefly persists when you step away from a prepared station."
        ],
        [
          "Focused Study",
          "Tag a prepared school or brewing family for more readable timing cues at its workstation."
        ],
        [
          "Battle Brewer",
          "Drink potions faster while wielding a weapon. Duration effects from potions you drink wear off sooner."
        ],
        [
          "Stable Infusion",
          "Your brews have stronger duration when made at your attuned stand. Changing recipes requires reattunement."
        ]
      ]
    ],
    [
      "Exploration",
      "wild",
      [
        [
          "Map Margin",
          "Add your own landmarks to a carried map when surveying nearby ground."
        ],
        [
          "Cairn Trail",
          "Place a directional note that can be read by travel partners."
        ],
        [
          "Soundings",
          "Use a fishing rod from a boat to get a rough reading of water depth."
        ],
        [
          "Route Sketch",
          "Record junctions and elevation changes along a journey with a map in hand."
        ],
        [
          "Trail Camp",
          "Mark a visited camp on a compass while in the same dimension."
        ],
        [
          "Ford Finder",
          "Tag a river crossing with measured depth and its safest approach."
        ],
        [
          "Cave Courier",
          "Recall the most recent cairn you placed when holding a compass underground."
        ],
        [
          "Sure Descent",
          "A timed crouch on landing reduces short falls on natural terrain."
        ],
        [
          "River Pilot",
          "Get a wake cue for shallow obstacles when rowing at low speed."
        ],
        [
          "Ridge Survey",
          "A completed survey from a high point helps you place map pins at longer range."
        ],
        [
          "Wayfinder",
          "Record and retrace a chain of visited landmarks with a map and compass."
        ],
        [
          "Rope Route",
          "Mark a permitted climb route so allies can find its start from below."
        ],
        [
          "Long Sounding",
          "A boat slowly reveals a narrow band of nearby shoreline on a carried map."
        ],
        [
          "Portal Ledger",
          "Name linked portal pairs you have personally tested and record their coordinates."
        ],
        [
          "Breadcrumb Map",
          "A map sketches the last surveyed junctions before you entered an unexplored cave."
        ],
        [
          "Return Course",
          "Along a recorded surface route, you consume less hunger while walking with your compass out."
        ],
        [
          "River Transit",
          "Link two boat landings on a shared travel map after rowing the route."
        ],
        [
          "High Pass",
          "Mark a completed ridge path with safe descent points for expedition partners."
        ],
        [
          "Surveyor's Bearing",
          "A named waystation guides you back through poor visibility. Your offhand must hold its compass."
        ],
        [
          "Long Haul",
          "Mark a route to pace an expedition's hunger usage. The effect ends when you sprint or deviate from the surveyed route."
        ]
      ]
    ],
    [
      "Survival",
      "wild",
      [
        [
          "Campcraft",
          "An attended campfire warns you just before its next food item finishes cooking."
        ],
        [
          "Thick Boots",
          "Leather boots reduce the short stumble from landing on loose gravel."
        ],
        [
          "Pantry Sense",
          "A food tooltip highlights items you ate recently so you can plan variety."
        ],
        [
          "Warm Bedroll",
          "Your first rest after preparing a camp leaves brief resistance to cold buildup."
        ],
        [
          "Dry Tinder",
          "You can preserve one bundle of tinder from rain inside a sealed pouch."
        ],
        [
          "Trail Rations",
          "After you eat two different meal types, your next walking stretch costs less hunger."
        ],
        [
          "Banked Fire",
          "Keep a tended campfire ready to relight with one less piece of fuel."
        ],
        [
          "Brush Cover",
          "Crouching in natural brush makes nearby prey notice you more slowly."
        ],
        [
          "Pack Meal",
          "At camp, designate a meal stack to use with one quick-use binding."
        ],
        [
          "Seasoned Stomach",
          "A varied meal after a long trek reduces the effects of your next hunger debuff."
        ],
        [
          "Cold Watch",
          "A camp buff briefly lingers when you leave warm shelter in light snowfall."
        ],
        [
          "Quiet Hunter",
          "A crouched approach in natural cover gives a small opening before prey flees."
        ],
        [
          "Camp Cook",
          "A meal heated at your camp grants longer saturation when eaten nearby."
        ],
        [
          "Winter Stores",
          "Packing multiple food types before an expedition improves your first rest's recovery."
        ],
        [
          "Hearth Rest",
          "Rest inside an established camp to clear a portion of exhaustion before travel."
        ],
        [
          "Weather Read",
          "See a local shelter warning before accumulated cold becomes harmful."
        ],
        [
          "Prepared Camp",
          "Pitch a supply cache that shares your rested camp cue with consenting allies."
        ],
        [
          "Meal Plan",
          "Prepare a fixed meal sequence at a camp to extend the benefit of food variety."
        ],
        [
          "Hearthbound",
          "Camp rest greatly improves recovery and reduces cold buildup. Resting away from a prepared hearth gives less recovery."
        ],
        [
          "Hardtack Discipline",
          "Prepared rations sustain long journeys with reduced hunger drain. Other meals provide less saturation."
        ]
      ]
    ]
  ],
  "masteries": {
    "siege": [
      "Siege Engineer",
      "Create Big Cannons",
      "Range Table uses confirmed impacts to estimate elevation for a marked target and shares it with your gun crew.",
      "Each emplacement needs a calibration shot. Relocating the gun invalidates the table.",
      "Conduct an authorized ranging exercise with a spotter and a live supply line."
    ],
    "savant": [
      "Spell Savant",
      "Iron’s Spells ’n Spellbooks",
      "Thesis discounts the mana cost of spells you cast from one chosen school.",
      "Off-school casts cost more mana while your thesis is active.",
      "Recover a school focus and complete the school’s field trial using an inscribed spellbook."
    ],
    "machinist": [
      "Machinist",
      "Create",
      "Governor stages an input buffer and flags overloads on one commissioned production line.",
      "It reserves part of the line’s stress capacity and requires recalibration after a recipe change.",
      "Commission a working production line and recover it from a controlled overload."
    ],
    "vanguard": [
      "Vanguard",
      "Vanilla combat",
      "Shield Escort lets a close ally behind your raised shield share some projectile cover.",
      "Escort drains shield durability faster and ends when you move away from the ally.",
      "Escort a vulnerable ally to safety through a contested area."
    ],
    "trail": [
      "Trailwarden",
      "Vanilla exploration",
      "Survey Camp extends camp recovery to expedition members over several stops.",
      "Each stop consumes transported supplies and requires a surveyed approach.",
      "Lead an expedition through three mapped waystations and return to its starting point."
    ],
    "smith": [
      "Forgewright",
      "Vanilla crafting",
      "Workshop Temper prepares interchangeable tool heads for faster local refits.",
      "Refits require stocked parts and the workshop that prepared the item.",
      "Forge, issue and repair a matched tool set used on a completed project."
    ],
    "steward": [
      "Guild Steward",
      "Realmforge economy",
      "Supply Charter pays registered crews in stages as verified cargo reaches their destinations.",
      "The charter ties up your deposit until the delivery window closes.",
      "Fund and fulfill a public contract serving two settlements."
    ],
    "envoy": [
      "Oathkeeper",
      "Realmforge diplomacy",
      "Mutual Guarantee publishes binding passage terms between willing settlements.",
      "Calling on a guarantee commits your settlement to the same obligations.",
      "Mediate a disputed border and fulfill the signed agreement."
    ]
  },
  "callings": [
    [
      "vampire",
      "Vampire"
    ],
    [
      "lycanthrope",
      "Lycanthrope"
    ],
    [
      "lich",
      "Lich"
    ],
    [
      "dragonborn",
      "Dragonborn"
    ],
    [
      "simbiote",
      "Simbiote"
    ],
    [
      "netherforged",
      "Netherforged"
    ],
    [
      "voidborn",
      "Voidborn"
    ],
    [
      "planeswalker",
      "Planeswalker"
    ]
  ]
};
