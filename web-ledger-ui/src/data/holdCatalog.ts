import {
  CELL_BLOCKS,
  type CatalogPiece,
  type CultureSpec,
  type HoldBlueprint,
  type HoldPreset,
  type HoldTierId,
  type HoldTierSpec,
} from '../types/hold';

export const HOLD_TIERS: Record<HoldTierId, HoldTierSpec> = {
  1: {
    tier: 1,
    name: 'Outpost',
    structureChunks: 9,
    claimChunks: 11,
    gridSize: 18,
    claimMarginCells: 2,
    structureBlocks: 144,
    claimBlocks: 176,
    defaultSlots: 3,
  },
  2: {
    tier: 2,
    name: 'Fort',
    structureChunks: 12,
    claimChunks: 14,
    gridSize: 24,
    claimMarginCells: 2,
    structureBlocks: 192,
    claimBlocks: 224,
    defaultSlots: 3,
  },
  3: {
    tier: 3,
    name: 'Castle',
    structureChunks: 16,
    claimChunks: 18,
    gridSize: 32,
    claimMarginCells: 2,
    structureBlocks: 256,
    claimBlocks: 288,
    defaultSlots: 4,
  },
  4: {
    tier: 4,
    name: 'Citadel',
    structureChunks: 20,
    claimChunks: 22,
    gridSize: 40,
    claimMarginCells: 2,
    structureBlocks: 320,
    claimBlocks: 352,
    defaultSlots: 5,
  },
};

export const CULTURES: CultureSpec[] = [
  { id: 'crownward', name: 'Crownward', motif: 'Highland limestone keeps & steep slate roofs', wallFill: '#47525E', wallStroke: '#8F9AA8', roofTint: '#3B5675', accent: '#C89B54' },
  { id: 'ashspire', name: 'Ashspire', motif: 'Basalt spires & obsidian-trimmed battlements', wallFill: '#34363C', wallStroke: '#737682', roofTint: '#5E2E2B', accent: '#D67B52' },
  { id: 'canopyhewn', name: 'Canopyhewn', motif: 'Timber-framed ramparts & mossy stone plinths', wallFill: '#3E4B3E', wallStroke: '#7A9279', roofTint: '#365842', accent: '#9AB87A' },
  { id: 'cloudstep', name: 'Cloudstep', motif: 'Terraced alpine masonry & pale quartz pinnacles', wallFill: '#545E6A', wallStroke: '#A9B6C4', roofTint: '#4A6E82', accent: '#8CC4D6' },
  { id: 'crescentvault', name: 'Crescentvault', motif: 'Carved sandstone domes & shaded colonnades', wallFill: '#6B5C47', wallStroke: '#BFA782', roofTint: '#8C6843', accent: '#E0B262' },
  { id: 'crownvault', name: 'Crownvault', motif: 'Gilded ashlar arches & vaulted royal bastions', wallFill: '#51545C', wallStroke: '#A5A8B2', roofTint: '#594269', accent: '#D9AE5B' },
  { id: 'crowstep', name: 'Crowstep', motif: 'Stepped gables & dark highland granite walls', wallFill: '#41474F', wallStroke: '#858E99', roofTint: '#3F4B5C', accent: '#B89B6A' },
  { id: 'deephewn', name: 'Deephewn', motif: 'Monolithic deepslate gates & forged bronze bands', wallFill: '#2E343B', wallStroke: '#6D7784', roofTint: '#4A3E36', accent: '#C98A4E' },
  { id: 'earthpylon', name: 'Earthpylon', motif: 'Battered earthen-stone pylons & wide bastions', wallFill: '#594E41', wallStroke: '#9E8D78', roofTint: '#6B5239', accent: '#C79658' },
  { id: 'eavecrest', name: 'Eavecrest', motif: 'Swept timber eaves & tiered pagodas', wallFill: '#4C4A47', wallStroke: '#9A948A', roofTint: '#6E3632', accent: '#D49A56' },
  { id: 'granitecoil', name: 'Granitecoil', motif: 'Concentric granite rings & rounded drum towers', wallFill: '#544E4D', wallStroke: '#9E9492', roofTint: '#5C4440', accent: '#CC8A66' },
  { id: 'gravevault', name: 'Gravevault', motif: 'Gothic buttresses & iron-wrought catacombs', wallFill: '#36353D', wallStroke: '#7B788A', roofTint: '#3F3047', accent: '#A882B8' },
  { id: 'hearthring', name: 'Hearthring', motif: 'Warm timber halls & low drystone ring-walls', wallFill: '#574E44', wallStroke: '#A39482', roofTint: '#7A4E34', accent: '#D6A05C' },
  { id: 'ironbraced', name: 'Ironbraced', motif: 'Riveted ironclad gates & heavy fortress bastions', wallFill: '#3B424A', wallStroke: '#828E9C', roofTint: '#354959', accent: '#B0BAC4' },
  { id: 'luminarch', name: 'Luminarch', motif: 'Sunlit marble colonnades & gilded lantern towers', wallFill: '#5C5B57', wallStroke: '#BDB9AE', roofTint: '#6E5E3E', accent: '#E6C26E' },
  { id: 'reedbound', name: 'Reedbound', motif: 'Marsh-stilt palisades & woven reed roofs', wallFill: '#495244', wallStroke: '#8C9B84', roofTint: '#665E3F', accent: '#B8B06E' },
  { id: 'ridgehall', name: 'Ridgehall', motif: 'Steep-roofed mead halls & timber watchtowers', wallFill: '#4A4946', wallStroke: '#949088', roofTint: '#485A4B', accent: '#C49A5A' },
  { id: 'stavecrest', name: 'Stavecrest', motif: 'Carved dragon-gable staves & dark pine walls', wallFill: '#423E3B', wallStroke: '#8A817A', roofTint: '#3B4D54', accent: '#C99052' },
  { id: 'sunstep', name: 'Sunstep', motif: 'Stepped terracotta pyramids & sun-court plazas', wallFill: '#6B5242', wallStroke: '#C2987C', roofTint: '#8F4D32', accent: '#E0A354' },
  { id: 'tideward', name: 'Tideward', motif: 'Sea-wall breakwaters & weathered prismarine spires', wallFill: '#3B5057', wallStroke: '#7EA4B0', roofTint: '#2E5D66', accent: '#6EC2C7' },
  { id: 'vaultspan', name: 'Vaultspan', motif: 'Ribbed stone viaducts & arched garrison halls', wallFill: '#4D5259', wallStroke: '#969EA8', roofTint: '#4B5A70', accent: '#C8A464' },
  { id: 'veilarch', name: 'Veilarch', motif: 'Slender pointed arches & mist-grey masonry', wallFill: '#434954', wallStroke: '#8C96A8', roofTint: '#454A6B', accent: '#A2AEE0' },
];

/**
 * Calibrated to 8×8-block bays (half-chunk resolution):
 * - All tiers have even grid sizes (18, 24, 32, 40)
 * - Primary gates, keeps, halls, and plazas use even widths so they dead-center cleanly on every tier!
 */
export const CATALOG_PIECES: CatalogPiece[] = [
  // DEFENSES
  {
    id: 'watch_tower',
    name: 'Watch Tower',
    shortLabel: 'Tower',
    category: 'defenses',
    width: 1, // 8×8m
    height: 1,
    rotatable: false,
    canReplaceWall: true,
    colorFill: '#3B4856',
    colorBorder: '#8FA2B8',
    colorText: '#ECF2F8',
    pattern: 'tower',
    description: '8×8m curtain or corner watchtower. Snaps cleanly onto wall lines.',
  },
  {
    id: 'bastion_tower',
    name: 'Bastion Tower',
    shortLabel: 'Bastion',
    category: 'defenses',
    width: 2, // 16×16m
    height: 2,
    rotatable: false,
    canReplaceWall: true,
    colorFill: '#354352',
    colorBorder: '#97ACC4',
    colorText: '#ECF2F8',
    pattern: 'tower',
    description: 'Heavy 16×16m corner drum or square bastion.',
  },
  {
    id: 'main_gatehouse',
    name: 'Grand Gatehouse',
    shortLabel: 'Main Gate',
    category: 'defenses',
    width: 4, // 32×16m — even width centers cleanly on all tiers!
    height: 2,
    rotatable: true,
    canReplaceWall: true,
    colorFill: '#574632',
    colorBorder: '#D4A863',
    colorText: '#FFF3DC',
    pattern: 'gate',
    description: '32×16m twin-towered royal gatehouse. Centers cleanly on all hold walls.',
  },
  {
    id: 'compact_gatehouse',
    name: 'Outpost Gatehouse',
    shortLabel: 'Gate',
    category: 'defenses',
    width: 2, // 16×8m — even width centers cleanly on all tiers!
    height: 1,
    rotatable: true,
    canReplaceWall: true,
    colorFill: '#5A4732',
    colorBorder: '#CFA25D',
    colorText: '#FFF2DA',
    pattern: 'gate',
    description: '16×8m fortified gatehouse ideal for outposts, forts, and inner baileys.',
  },
  {
    id: 'postern_gate',
    name: 'Postern Gate',
    shortLabel: 'Postern',
    category: 'defenses',
    width: 1, // 8×8m
    height: 1,
    rotatable: true,
    canReplaceWall: true,
    colorFill: '#52412E',
    colorBorder: '#C29653',
    colorText: '#FCEFD6',
    pattern: 'gate',
    description: '8×8m sally port or side passage integrated into a curtain wall.',
  },
  {
    id: 'citadel_works',
    name: 'Citadel Works',
    shortLabel: 'Citadel Works',
    category: 'defenses',
    width: 3, // 24×24m
    height: 3,
    rotatable: false,
    canReplaceWall: true,
    colorFill: '#3B424D',
    colorBorder: '#9EA8B8',
    colorText: '#EDF0F5',
    infraCategory: 'FORT',
    charters: ['Citadel Works', 'Border Outworks', 'Siege Stores'],
    pattern: 'tower',
    description: '24×24m fortification works boosting defense radius and siege resilience.',
  },
  {
    id: 'border_outworks',
    name: 'Barbican Outworks',
    shortLabel: 'Barbican',
    category: 'defenses',
    width: 4, // 32×8m
    height: 1,
    rotatable: true,
    canReplaceWall: true,
    colorFill: '#3F4752',
    colorBorder: '#94A1B2',
    colorText: '#EAF0F6',
    infraCategory: 'FORT',
    pattern: 'tower',
    description: '32×8m outer barbican breastwork guarding approaches.',
  },
  {
    id: 'siege_stores',
    name: 'Siege Stores',
    shortLabel: 'Siege Stores',
    category: 'defenses',
    width: 3, // 24×16m
    height: 2,
    rotatable: true,
    canReplaceWall: false,
    colorFill: '#49423B',
    colorBorder: '#A89782',
    colorText: '#F5EFE6',
    infraCategory: 'FORT',
    pattern: 'building',
    description: '24×16m reinforced ammunition and ration magazine.',
  },

  // KEEPS & CORE (All even widths for exact centering!)
  {
    id: 'outpost_keep',
    name: 'Outpost Watchkeep',
    shortLabel: 'Watchkeep',
    category: 'keeps',
    width: 2, // 16×16m
    height: 2,
    rotatable: true,
    canReplaceWall: false,
    colorFill: '#4F3C2B',
    colorBorder: '#D9AE62',
    colorText: '#FFF4DF',
    pattern: 'keep',
    description: '16×16m fortified tower keep suited for Tier 1 Outposts.',
  },
  {
    id: 'fort_keep',
    name: 'Fortified Keep',
    shortLabel: 'Fort Keep',
    category: 'keeps',
    width: 4, // 32×32m
    height: 4,
    rotatable: true,
    canReplaceWall: false,
    colorFill: '#563F2B',
    colorBorder: '#E0B466',
    colorText: '#FFF6E5',
    pattern: 'keep',
    description: '32×32m central stone donjon suited for Tier 2 Forts.',
  },
  {
    id: 'castle_keep',
    name: 'Great Castle Keep',
    shortLabel: 'Castle Keep',
    category: 'keeps',
    width: 6, // 48×48m
    height: 6,
    rotatable: true,
    canReplaceWall: false,
    colorFill: '#5D432C',
    colorBorder: '#E8BC6E',
    colorText: '#FFF8EB',
    pattern: 'keep',
    description: '48×48m Tier 3 keep with throne hall, battlements, and inner court.',
  },
  {
    id: 'citadel_keep',
    name: 'Grand Citadel Keep',
    shortLabel: 'Citadel Keep',
    category: 'keeps',
    width: 8, // 64×48m
    height: 6,
    rotatable: true,
    canReplaceWall: false,
    colorFill: '#63462C',
    colorBorder: '#F0C678',
    colorText: '#FFF9EE',
    pattern: 'keep',
    description: '64×48m monumental Tier 4 royal palace-keep.',
  },
  {
    id: 'great_hall',
    name: 'Great Hall',
    shortLabel: 'Great Hall',
    category: 'keeps',
    width: 4, // 32×24m
    height: 3,
    rotatable: true,
    canReplaceWall: false,
    colorFill: '#544032',
    colorBorder: '#CFA263',
    colorText: '#FDF2E1',
    pattern: 'keep',
    description: '32×24m ceremonial feast hall and council chamber.',
  },
  {
    id: 'freebuild_zone',
    name: 'Freebuild Estate',
    shortLabel: 'Freebuild',
    category: 'keeps',
    width: 4, // 32×32m (2×2 chunks)
    height: 4,
    rotatable: false,
    canReplaceWall: false,
    colorFill: '#1B332C',
    colorBorder: '#52A88B',
    colorText: '#D2F5E8',
    pattern: 'freebuild',
    description: '32×32m protected empty plot—never overwritten by hold upgrades.',
  },
  {
    id: 'freebuild_small',
    name: 'Freebuild House Plot',
    shortLabel: 'House Plot',
    category: 'keeps',
    width: 2, // 16×16m (1×1 chunk)
    height: 2,
    rotatable: false,
    canReplaceWall: false,
    colorFill: '#1B332C',
    colorBorder: '#4BA083',
    colorText: '#D2F5E8',
    pattern: 'freebuild',
    description: '16×16m single-chunk reserved plot for custom homes or prefabs.',
  },

  // INFRASTRUCTURE (Direct parity with HoldingInfrastructure.Category)
  {
    id: 'infra_farms',
    name: 'Farms & Granaries',
    shortLabel: 'Farms',
    category: 'infrastructure',
    width: 4, // 32×24m
    height: 3,
    rotatable: true,
    canReplaceWall: false,
    colorFill: '#334729',
    colorBorder: '#84AD68',
    colorText: '#E8F5DF',
    infraCategory: 'FARMS',
    charters: ['Granaries', 'Export Estates', 'Tenant Farms'],
    pattern: 'garden',
    description: '32×24m agriculture complex (Granaries, Export Estates, Tenant Farms).',
  },
  {
    id: 'infra_market',
    name: 'Market Square',
    shortLabel: 'Market',
    category: 'infrastructure',
    width: 4, // 32×24m
    height: 3,
    rotatable: true,
    canReplaceWall: false,
    colorFill: '#4C3D28',
    colorBorder: '#CCA05B',
    colorText: '#FCF1DE',
    infraCategory: 'MARKET',
    charters: ['Merchant Exchange', 'Municipal Bazaar', 'Caravanserai'],
    pattern: 'market',
    description: '32×24m commerce hub & Pooled Village Market.',
  },
  {
    id: 'infra_workshop',
    name: 'Workshop & Armory',
    shortLabel: 'Workshop',
    category: 'infrastructure',
    width: 3, // 24×16m
    height: 2,
    rotatable: true,
    canReplaceWall: false,
    colorFill: '#4A3933',
    colorBorder: '#BD8670',
    colorText: '#FAEDE8',
    infraCategory: 'WORKSHOP',
    charters: ['Armories', 'Artisan Guilds', 'Siege Foundry'],
    pattern: 'building',
    description: '24×16m smithy, guildhall, or siege foundry.',
  },
  {
    id: 'infra_barracks',
    name: 'Barracks & Muster',
    shortLabel: 'Barracks',
    category: 'infrastructure',
    width: 4, // 32×24m
    height: 3,
    rotatable: true,
    canReplaceWall: false,
    colorFill: '#4F3033',
    colorBorder: '#C76D76',
    colorText: '#FCE8EA',
    infraCategory: 'BARRACKS',
    charters: ['Muster Grounds', 'Garrison Quarters', 'Officer Academy'],
    pattern: 'barracks',
    description: '32×24m military quarters and troop muster hall.',
  },
  {
    id: 'infra_admin',
    name: 'Admin Chancery',
    shortLabel: 'Chancery',
    category: 'infrastructure',
    width: 3, // 24×16m
    height: 2,
    rotatable: true,
    canReplaceWall: false,
    colorFill: '#2E3F54',
    colorBorder: '#75A2D1',
    colorText: '#E6F1FC',
    infraCategory: 'ADMIN',
    charters: ['Royal Chancery', 'Treasury Offices', 'Civic Administration'],
    pattern: 'building',
    description: '24×16m administration hall—expands village influence radius.',
  },
  {
    id: 'infra_intel',
    name: 'Intelligence Office',
    shortLabel: 'Intel Office',
    category: 'infrastructure',
    width: 2, // 16×16m
    height: 2,
    rotatable: true,
    canReplaceWall: false,
    colorFill: '#3B334F',
    colorBorder: '#9D88CC',
    colorText: '#EFEAFA',
    infraCategory: 'INTELLIGENCE',
    charters: ['Spy Network', 'Counterintelligence Office', 'Informant Network'],
    pattern: 'building',
    description: '16×16m covert operations and counter-espionage lodge.',
  },

  // COURTYARD FEATURES & ESTATES
  {
    id: 'royal_gardens',
    name: 'Royal Gardens',
    shortLabel: 'Gardens',
    category: 'features',
    width: 4, // 32×24m
    height: 3,
    rotatable: true,
    canReplaceWall: false,
    colorFill: '#234232',
    colorBorder: '#63AD84',
    colorText: '#DDF7E8',
    pattern: 'garden',
    description: '32×24m walled hedge walks, flower beds, and stone benches.',
  },
  {
    id: 'courtyard_fountain',
    name: 'Fountain Plaza',
    shortLabel: 'Fountain',
    category: 'features',
    width: 2, // 16×16m — centers cleanly on main road!
    height: 2,
    rotatable: false,
    canReplaceWall: false,
    colorFill: '#21404F',
    colorBorder: '#61B0D1',
    colorText: '#DCF3FC',
    pattern: 'water',
    description: '16×16m carved stone fountain square.',
  },
  {
    id: 'courtyard_well',
    name: 'Courtyard Well',
    shortLabel: 'Well',
    category: 'features',
    width: 1, // 8×8m
    height: 1,
    rotatable: false,
    canReplaceWall: false,
    colorFill: '#223D4A',
    colorBorder: '#5CA5C4',
    colorText: '#DCF3FC',
    pattern: 'water',
    description: '8×8m stone well or ornamental garden tree.',
  },
  {
    id: 'chapel_shrine',
    name: 'Chapel / Shrine',
    shortLabel: 'Chapel',
    category: 'features',
    width: 3, // 24×16m
    height: 2,
    rotatable: true,
    canReplaceWall: false,
    colorFill: '#3C3A52',
    colorBorder: '#A39FD4',
    colorText: '#EEEDFA',
    pattern: 'building',
    description: '24×16m sanctuary chapel or cultural shrine.',
  },
  {
    id: 'stables_wagons',
    name: 'Stables & Wagon Yard',
    shortLabel: 'Stables',
    category: 'features',
    width: 4, // 32×16m
    height: 2,
    rotatable: true,
    canReplaceWall: false,
    colorFill: '#4B3E2E',
    colorBorder: '#B3936B',
    colorText: '#F7EFE4',
    pattern: 'building',
    description: '32×16m draft horse stables and armored trade wagon yard.',
  },
  {
    id: 'training_yard',
    name: 'Training Yard',
    shortLabel: 'Training Yard',
    category: 'features',
    width: 4, // 32×24m
    height: 3,
    rotatable: true,
    canReplaceWall: false,
    colorFill: '#473634',
    colorBorder: '#BA7E77',
    colorText: '#FAECEB',
    pattern: 'barracks',
    description: '32×24m archery butts, sparring ring, and parade ground.',
  },
  {
    id: 'tavern_inn',
    name: 'Tavern / Inn',
    shortLabel: 'Tavern',
    category: 'features',
    width: 3, // 24×16m
    height: 2,
    rotatable: true,
    canReplaceWall: false,
    colorFill: '#4F3D31',
    colorBorder: '#C79673',
    colorText: '#FAF0E8',
    pattern: 'building',
    description: '24×16m courtyard inn for travelers, merchants, and garrison.',
  },
  {
    id: 'orchard',
    name: 'Orchard & Vineyard',
    shortLabel: 'Orchard',
    category: 'features',
    width: 3, // 24×24m
    height: 3,
    rotatable: false,
    canReplaceWall: false,
    colorFill: '#2A452C',
    colorBorder: '#72B076',
    colorText: '#E2F7E3',
    pattern: 'garden',
    description: '24×24m walled fruit grove and terraced vines.',
  },
  {
    id: 'townhouse',
    name: 'Townhouse Row',
    shortLabel: 'Townhouse',
    category: 'features',
    width: 3, // 24×8m
    height: 1,
    rotatable: true,
    canReplaceWall: false,
    colorFill: '#3F434C',
    colorBorder: '#8D95A6',
    colorText: '#EDF0F5',
    pattern: 'building',
    description: '24×8m artisan rowhouses lining inner lanes.',
  },
  {
    id: 'cottage',
    name: 'Cottage',
    shortLabel: 'Cottage',
    category: 'features',
    width: 2, // 16×8m
    height: 1,
    rotatable: true,
    canReplaceWall: false,
    colorFill: '#43464E',
    colorBorder: '#8E94A3',
    colorText: '#ECEFF5',
    pattern: 'building',
    description: '16×8m domestic cottage or guard cottage.',
  },
  {
    id: 'monument_plaza',
    name: 'Monument Plaza',
    shortLabel: 'Monument',
    category: 'features',
    width: 2, // 16×16m
    height: 2,
    rotatable: false,
    canReplaceWall: false,
    colorFill: '#46453C',
    colorBorder: '#C7BD8D',
    colorText: '#F7F5E8',
    pattern: 'water',
    description: '16×16m paved heraldic square.',
  },
];

export const CATALOG_BY_ID: Record<string, CatalogPiece> = Object.fromEntries(
  CATALOG_PIECES.map((p) => [p.id, p]),
);

function buildRectWalls(x1: number, z1: number, x2: number, z2: number, omit: Set<string> = new Set()): string[] {
  const out: string[] = [];
  for (let x = x1; x <= x2; x++) {
    const top = `${x},${z1}`;
    const bot = `${x},${z2}`;
    if (!omit.has(top)) out.push(top);
    if (z2 !== z1 && !omit.has(bot)) out.push(bot);
  }
  for (let z = z1 + 1; z < z2; z++) {
    const left = `${x1},${z}`;
    const right = `${x2},${z}`;
    if (!omit.has(left)) out.push(left);
    if (x2 !== x1 && !omit.has(right)) out.push(right);
  }
  return out;
}

function buildStraightRoad(x1: number, z1: number, x2: number, z2: number): string[] {
  const out: string[] = [];
  const dx = Math.sign(x2 - x1);
  const dz = Math.sign(z2 - z1);
  let x = x1;
  let z = z1;
  out.push(`${x},${z}`);
  while (x !== x2 || z !== z2) {
    if (x !== x2) x += dx;
    else if (z !== z2) z += dz;
    out.push(`${x},${z}`);
  }
  return out;
}

function rectCellsSet(x: number, z: number, w: number, h: number): string[] {
  const res: string[] = [];
  for (let dz = 0; dz < h; dz++) {
    for (let dx = 0; dx < w; dx++) {
      res.push(`${x + dx},${z + dz}`);
    }
  }
  return res;
}

export const HOLD_PRESETS: HoldPreset[] = [
  {
    id: 'castle_classic',
    name: 'Crownward Classic Castle',
    tier: 3,
    culture: 'crownward',
    summary: 'Symmetrical 32×32 bay (256m) walled castle with dead-centered 32×16m gatehouse, twin-lane avenue, fountain plaza, 48×48m keep, gardens, barracks, market, and a freebuild estate.',
    build: () => {
      const omit = new Set<string>([
        ...rectCellsSet(0, 0, 2, 2),
        ...rectCellsSet(30, 0, 2, 2),
        ...rectCellsSet(0, 30, 2, 2),
        ...rectCellsSet(30, 30, 2, 2),
        ...rectCellsSet(14, 30, 4, 2), // centered Main Gatehouse (x=14..17 on 0..31!)
        ...rectCellsSet(15, 0, 2, 1), // centered North Gate
      ]);
      const walls = buildRectWalls(0, 0, 31, 31, omit);
      const roads = Array.from(
        new Set([
          ...buildStraightRoad(15, 29, 15, 13),
          ...buildStraightRoad(16, 29, 16, 13),
          ...buildStraightRoad(5, 20, 26, 20),
          ...buildStraightRoad(5, 21, 26, 21),
        ]),
      );
      return {
        version: 2,
        cellSizeBlocks: CELL_BLOCKS,
        holdName: 'Highwatch Keep',
        isCapital: true,
        tier: 3,
        culture: 'crownward',
        walls,
        roads,
        pieces: [
          { uid: 'p-b1', pieceId: 'bastion_tower', x: 0, z: 0, rotation: 0 },
          { uid: 'p-b2', pieceId: 'bastion_tower', x: 30, z: 0, rotation: 0 },
          { uid: 'p-b3', pieceId: 'bastion_tower', x: 0, z: 30, rotation: 0 },
          { uid: 'p-b4', pieceId: 'bastion_tower', x: 30, z: 30, rotation: 0 },
          { uid: 'p-wt1', pieceId: 'watch_tower', x: 0, z: 15, rotation: 0 },
          { uid: 'p-wt2', pieceId: 'watch_tower', x: 31, z: 15, rotation: 0 },
          { uid: 'p-g1', pieceId: 'main_gatehouse', x: 14, z: 30, rotation: 0, customLabel: 'South Gate' },
          { uid: 'p-g2', pieceId: 'compact_gatehouse', x: 15, z: 0, rotation: 0, customLabel: 'North Gate' },
          { uid: 'p-k1', pieceId: 'castle_keep', x: 13, z: 7, rotation: 0 },
          { uid: 'p-f1', pieceId: 'courtyard_fountain', x: 15, z: 19, rotation: 0 },
          { uid: 'p-m1', pieceId: 'infra_market', x: 4, z: 23, rotation: 0, charter: 'Merchant Exchange' },
          { uid: 'p-br1', pieceId: 'infra_barracks', x: 24, z: 23, rotation: 0, charter: 'Garrison Quarters' },
          { uid: 'p-gd1', pieceId: 'royal_gardens', x: 23, z: 8, rotation: 0 },
          { uid: 'p-ch1', pieceId: 'infra_admin', x: 5, z: 8, rotation: 0, charter: 'Civic Administration' },
          { uid: 'p-fb1', pieceId: 'freebuild_zone', x: 4, z: 13, rotation: 0, customLabel: 'Player Estate' },
          { uid: 'p-st1', pieceId: 'stables_wagons', x: 23, z: 14, rotation: 0 },
          { uid: 'p-tv1', pieceId: 'tavern_inn', x: 10, z: 24, rotation: 0 },
          { uid: 'p-ws1', pieceId: 'infra_workshop', x: 19, z: 24, rotation: 0, charter: 'Armories' },
        ],
      };
    },
  },
  {
    id: 'outpost_frontier',
    name: 'Frontier Outpost',
    tier: 1,
    culture: 'ridgehall',
    summary: 'Compact 18×18 bay (144m) walled outpost with centered 16×8m gatehouse, watchkeep, workshop, stables, and freebuild plot.',
    build: () => {
      const omit = new Set<string>([
        '0,0', '17,0', '0,17', '17,17',
        '8,17', '9,17', // dead-centered on 0..17!
      ]);
      return {
        version: 2,
        cellSizeBlocks: CELL_BLOCKS,
        holdName: 'Timberwatch Outpost',
        isCapital: false,
        tier: 1,
        culture: 'ridgehall',
        walls: buildRectWalls(0, 0, 17, 17, omit),
        roads: Array.from(
          new Set([
            ...buildStraightRoad(8, 16, 8, 9),
            ...buildStraightRoad(9, 16, 9, 9),
          ]),
        ),
        pieces: [
          { uid: 'o-t1', pieceId: 'watch_tower', x: 0, z: 0, rotation: 0 },
          { uid: 'o-t2', pieceId: 'watch_tower', x: 17, z: 0, rotation: 0 },
          { uid: 'o-t3', pieceId: 'watch_tower', x: 0, z: 17, rotation: 0 },
          { uid: 'o-t4', pieceId: 'watch_tower', x: 17, z: 17, rotation: 0 },
          { uid: 'o-g1', pieceId: 'compact_gatehouse', x: 8, z: 17, rotation: 0 },
          { uid: 'o-k1', pieceId: 'outpost_keep', x: 8, z: 5, rotation: 0 },
          { uid: 'o-w1', pieceId: 'infra_workshop', x: 2, z: 11, rotation: 0 },
          { uid: 'o-st1', pieceId: 'stables_wagons', x: 12, z: 11, rotation: 0 },
          { uid: 'o-fb1', pieceId: 'freebuild_small', x: 3, z: 4, rotation: 0, customLabel: 'House Plot' },
          { uid: 'o-c1', pieceId: 'cottage', x: 13, z: 4, rotation: 0 },
          { uid: 'o-wl1', pieceId: 'courtyard_fountain', x: 8, z: 10, rotation: 0 },
        ],
      };
    },
  },
  {
    id: 'fort_garrison',
    name: 'Ironbraced Border Fort',
    tier: 2,
    culture: 'ironbraced',
    summary: '24×24 bay (192m) garrison fort with centered gatehouse, 32×32m keep, barracks, training yard, and siege stores.',
    build: () => {
      const omit = new Set<string>([
        ...rectCellsSet(0, 0, 2, 2),
        ...rectCellsSet(22, 0, 2, 2),
        ...rectCellsSet(0, 22, 2, 2),
        ...rectCellsSet(22, 22, 2, 2),
        ...rectCellsSet(10, 22, 4, 2), // centered on 0..23
      ]);
      return {
        version: 2,
        cellSizeBlocks: CELL_BLOCKS,
        holdName: 'Ironpass Fort',
        isCapital: false,
        tier: 2,
        culture: 'ironbraced',
        walls: buildRectWalls(0, 0, 23, 23, omit),
        roads: Array.from(
          new Set([
            ...buildStraightRoad(11, 21, 11, 10),
            ...buildStraightRoad(12, 21, 12, 10),
            ...buildStraightRoad(4, 14, 19, 14),
          ]),
        ),
        pieces: [
          { uid: 'f-b1', pieceId: 'bastion_tower', x: 0, z: 0, rotation: 0 },
          { uid: 'f-b2', pieceId: 'bastion_tower', x: 22, z: 0, rotation: 0 },
          { uid: 'f-b3', pieceId: 'bastion_tower', x: 0, z: 22, rotation: 0 },
          { uid: 'f-b4', pieceId: 'bastion_tower', x: 22, z: 22, rotation: 0 },
          { uid: 'f-g1', pieceId: 'main_gatehouse', x: 10, z: 22, rotation: 0 },
          { uid: 'f-k1', pieceId: 'fort_keep', x: 10, z: 5, rotation: 0 },
          { uid: 'f-br1', pieceId: 'infra_barracks', x: 3, z: 16, rotation: 0, charter: 'Muster Grounds' },
          { uid: 'f-ty1', pieceId: 'training_yard', x: 17, z: 16, rotation: 0 },
          { uid: 'f-ss1', pieceId: 'siege_stores', x: 17, z: 5, rotation: 0 },
          { uid: 'f-ws1', pieceId: 'infra_workshop', x: 4, z: 5, rotation: 0, charter: 'Armories' },
        ],
      };
    },
  },
  {
    id: 'citadel_twin_bailey',
    name: 'Luminarch Twin-Bailey Citadel',
    tier: 4,
    culture: 'luminarch',
    summary: '40×40 bay (320m) concentric citadel with aligned outer and inner gatehouses, 64×48m royal keep, gardens, chapel, caravanserai, and twin freebuild estates.',
    build: () => {
      const omitOuter = new Set<string>([
        ...rectCellsSet(0, 0, 2, 2),
        ...rectCellsSet(38, 0, 2, 2),
        ...rectCellsSet(0, 38, 2, 2),
        ...rectCellsSet(38, 38, 2, 2),
        ...rectCellsSet(18, 38, 4, 2), // dead-centered on 0..39!
        ...rectCellsSet(19, 0, 2, 1),
      ]);
      const omitInner = new Set<string>([
        ...rectCellsSet(18, 22, 4, 2), // centered Inner Gate
        '8,8', '31,8', '8,22', '31,22',
      ]);
      const outerWalls = buildRectWalls(0, 0, 39, 39, omitOuter);
      const innerWalls = buildRectWalls(8, 8, 31, 22, omitInner);
      const roads = Array.from(
        new Set([
          ...buildStraightRoad(19, 37, 19, 17),
          ...buildStraightRoad(20, 37, 20, 17),
          ...buildStraightRoad(5, 29, 34, 29),
          ...buildStraightRoad(5, 30, 34, 30),
        ]),
      );
      return {
        version: 2,
        cellSizeBlocks: CELL_BLOCKS,
        holdName: 'Solstice Citadel',
        isCapital: true,
        tier: 4,
        culture: 'luminarch',
        walls: Array.from(new Set([...outerWalls, ...innerWalls])),
        roads,
        pieces: [
          { uid: 'c-b1', pieceId: 'bastion_tower', x: 0, z: 0, rotation: 0 },
          { uid: 'c-b2', pieceId: 'bastion_tower', x: 38, z: 0, rotation: 0 },
          { uid: 'c-b3', pieceId: 'bastion_tower', x: 0, z: 38, rotation: 0 },
          { uid: 'c-b4', pieceId: 'bastion_tower', x: 38, z: 38, rotation: 0 },
          { uid: 'c-g1', pieceId: 'main_gatehouse', x: 18, z: 38, rotation: 0, customLabel: 'Outer Gate' },
          { uid: 'c-g2', pieceId: 'main_gatehouse', x: 18, z: 22, rotation: 0, customLabel: 'Inner Gate' },
          { uid: 'c-g3', pieceId: 'compact_gatehouse', x: 19, z: 0, rotation: 0, customLabel: 'North Gate' },
          { uid: 'c-t1', pieceId: 'watch_tower', x: 8, z: 8, rotation: 0 },
          { uid: 'c-t2', pieceId: 'watch_tower', x: 31, z: 8, rotation: 0 },
          { uid: 'c-t3', pieceId: 'watch_tower', x: 8, z: 22, rotation: 0 },
          { uid: 'c-t4', pieceId: 'watch_tower', x: 31, z: 22, rotation: 0 },
          { uid: 'c-k1', pieceId: 'citadel_keep', x: 16, z: 11, rotation: 0 },
          { uid: 'c-gd1', pieceId: 'royal_gardens', x: 33, z: 12, rotation: 0 },
          { uid: 'c-ch1', pieceId: 'chapel_shrine', x: 3, z: 12, rotation: 0 },
          { uid: 'c-m1', pieceId: 'infra_market', x: 4, z: 32, rotation: 0, charter: 'Caravanserai' },
          { uid: 'c-br1', pieceId: 'infra_barracks', x: 32, z: 32, rotation: 0, charter: 'Officer Academy' },
          { uid: 'c-ad1', pieceId: 'infra_admin', x: 32, z: 3, rotation: 0, charter: 'Royal Chancery' },
          { uid: 'c-in1', pieceId: 'infra_intel', x: 5, z: 3, rotation: 0, charter: 'Counterintelligence Office' },
          { uid: 'c-fb1', pieceId: 'freebuild_zone', x: 11, z: 32, rotation: 0, customLabel: 'West Estate' },
          { uid: 'c-fb2', pieceId: 'freebuild_zone', x: 25, z: 32, rotation: 0, customLabel: 'East Estate' },
          { uid: 'c-mp1', pieceId: 'monument_plaza', x: 19, z: 25, rotation: 0 },
        ],
      };
    },
  },
  {
    id: 'walls_only_courtyard',
    name: 'Walls-Only Sovereign Courtyard',
    tier: 3,
    culture: 'hearthring',
    summary: 'Symmetrical perimeter wall with centered North & South gatehouses and an open interior ready for custom player builds.',
    build: () => {
      const omit = new Set<string>([
        ...rectCellsSet(0, 0, 2, 2),
        ...rectCellsSet(30, 0, 2, 2),
        ...rectCellsSet(0, 30, 2, 2),
        ...rectCellsSet(30, 30, 2, 2),
        ...rectCellsSet(14, 30, 4, 2),
        ...rectCellsSet(14, 0, 4, 2),
      ]);
      return {
        version: 2,
        cellSizeBlocks: CELL_BLOCKS,
        holdName: 'Hearthgate Sanctuary',
        isCapital: true,
        tier: 3,
        culture: 'hearthring',
        walls: buildRectWalls(0, 0, 31, 31, omit),
        roads: Array.from(
          new Set([
            ...buildStraightRoad(15, 29, 15, 2),
            ...buildStraightRoad(16, 29, 16, 2),
          ]),
        ),
        pieces: [
          { uid: 'w-b1', pieceId: 'bastion_tower', x: 0, z: 0, rotation: 0 },
          { uid: 'w-b2', pieceId: 'bastion_tower', x: 30, z: 0, rotation: 0 },
          { uid: 'w-b3', pieceId: 'bastion_tower', x: 0, z: 30, rotation: 0 },
          { uid: 'w-b4', pieceId: 'bastion_tower', x: 30, z: 30, rotation: 0 },
          { uid: 'w-g1', pieceId: 'main_gatehouse', x: 14, z: 30, rotation: 0, customLabel: 'South Gate' },
          { uid: 'w-g2', pieceId: 'main_gatehouse', x: 14, z: 0, rotation: 0, customLabel: 'North Gate' },
          { uid: 'w-fb1', pieceId: 'freebuild_zone', x: 6, z: 14, rotation: 0, customLabel: 'West Quarter' },
          { uid: 'w-fb2', pieceId: 'freebuild_zone', x: 22, z: 14, rotation: 0, customLabel: 'East Quarter' },
        ],
      };
    },
  },
  {
    id: 'empty_sanctuary',
    name: 'Open Freebuild Canvas',
    tier: 3,
    culture: 'canopyhewn',
    summary: 'Blank 32×32 bay (256m) protected hold footprint—draw custom wall shapes and place buildings from scratch.',
    build: () => ({
      version: 2,
      cellSizeBlocks: CELL_BLOCKS,
      holdName: 'New Sovereign Hold',
      isCapital: true,
      tier: 3,
      culture: 'canopyhewn',
      walls: [],
      roads: [],
      pieces: [],
    }),
  },
];
