import type {
  DoctrineTemplate,
  GarrisonTemplate,
  TroopFormationClass,
  UnitSlotLoadout,
} from '../types/ledger';

export type GearSourceMod = 'hyw' | 'siege' | 'vanilla' | 'modded';

export interface GearOption {
  id: string; // Minecraft/Mod registry ID or custom modded ID
  name: string;
  source: GearSourceMod;
  category:
    | 'melee'
    | 'polearm'
    | 'ranged'
    | 'blackpowder'
    | 'siege'
    | 'shield'
    | 'banner'
    | 'armor'
    | 'helmet'
    | 'mount';
  costPerMan: number;
  upkeepPerMan: number;
  power: number;
  armor: number;
  siegeDefense: number;
  note: string;
  color: string;
  visualKind: string;
}

export const REGIMENT_CLASS_CAPS: Record<TroopFormationClass, number> = {
  PIKE: 30,
  SHIELD: 30,
  INFANTRY: 30,
  ARCHER: 24,
  GUNNER: 24,
  CAVALRY: 16,
  ARTILLERY: 12,
};

export const UNIT_WEAPONS: GearOption[] = [
  // Hundred Years War Weapons
  { id: 'hyw:english_billhook', name: 'English Billhook', source: 'hyw', category: 'polearm', costPerMan: 14, upkeepPerMan: 1.5, power: 16, armor: 0, siegeDefense: 7, note: 'HYW polearm · hooks cavalry & breaches mail', color: '#A5B0BC', visualKind: 'halberd' },
  { id: 'hyw:french_pollaxe', name: 'Knight’s Pollaxe', source: 'hyw', category: 'polearm', costPerMan: 18, upkeepPerMan: 1.9, power: 20, armor: 0, siegeDefense: 7, note: 'HYW armor-crushing foot-knight polearm', color: '#B7C1CC', visualKind: 'halberd' },
  { id: 'hyw:iron_pike', name: '16ft Flemish Pike', source: 'hyw', category: 'polearm', costPerMan: 12, upkeepPerMan: 1.4, power: 15, armor: 0, siegeDefense: 6, note: 'HYW anti-cavalry phalanx reach', color: '#9BA8B5', visualKind: 'pike' },
  { id: 'hyw:arming_sword', name: 'HYW Arming Sword', source: 'hyw', category: 'melee', costPerMan: 13, upkeepPerMan: 1.3, power: 14, armor: 0, siegeDefense: 4, note: 'Classic knightly one-handed blade', color: '#CFD7DF', visualKind: 'arming_sword' },
  { id: 'hyw:longsword', name: 'Two-Handed Longsword', source: 'hyw', category: 'melee', costPerMan: 20, upkeepPerMan: 2.0, power: 20, armor: 0, siegeDefense: 4, note: 'Half-swording shock blade (2-handed)', color: '#DCE3EA', visualKind: 'greatsword' },
  { id: 'hyw:warhammer', name: 'Bec de Corbin Warhammer', source: 'hyw', category: 'melee', costPerMan: 16, upkeepPerMan: 1.7, power: 18, armor: 0, siegeDefense: 5, note: 'Punches through plate armor', color: '#838C96', visualKind: 'warhammer' },
  { id: 'hyw:cavalry_lance', name: 'Gendarme Cavalry Lance', source: 'hyw', category: 'polearm', costPerMan: 19, upkeepPerMan: 2.0, power: 22, armor: 0, siegeDefense: 1, note: 'Heavy mounted chevauchée charge', color: '#BFA270', visualKind: 'lance' },
  { id: 'hyw:yew_longbow', name: 'English Yew Longbow', source: 'hyw', category: 'ranged', costPerMan: 15, upkeepPerMan: 1.5, power: 18, armor: 0, siegeDefense: 8, note: 'HYW Agincourt bodkin volleys', color: '#9F6D3D', visualKind: 'longbow' },
  { id: 'hyw:genoese_crossbow', name: 'Genoese Windlass Crossbow', source: 'hyw', category: 'ranged', costPerMan: 18, upkeepPerMan: 1.8, power: 19, armor: 0, siegeDefense: 10, note: 'Heavy armor-piercing rampart & pavise fire', color: '#7D5B3E', visualKind: 'crossbow' },
  { id: 'hyw:handgonne', name: 'Early Handgonne / Culverin', source: 'hyw', category: 'blackpowder', costPerMan: 23, upkeepPerMan: 2.4, power: 22, armor: 0, siegeDefense: 9, note: 'Late-HYW blackpowder shock & cohesion hit', color: '#5D656E', visualKind: 'arquebus' },

  // Medieval Siege Weapons
  { id: 'siegeweapons:ballista_crew', name: 'Heavy Field Ballista', source: 'siege', category: 'siege', costPerMan: 30, upkeepPerMan: 3.1, power: 28, armor: 0, siegeDefense: 13, note: 'Siege bolt thrower — lethal on walls or field', color: '#9C7346', visualKind: 'crossbow' },
  { id: 'siegeweapons:trebuchet_crew', name: 'Counterweight Trebuchet', source: 'siege', category: 'siege', costPerMan: 40, upkeepPerMan: 4.2, power: 36, armor: 0, siegeDefense: 10, note: 'Long-range wall-smashing stone thrower', color: '#8A633C', visualKind: 'culverin' },
  { id: 'siegeweapons:mangonel_crew', name: 'Torsion Mangonel / Catapult', source: 'siege', category: 'siege', costPerMan: 34, upkeepPerMan: 3.5, power: 31, armor: 0, siegeDefense: 11, note: 'Arcing anti-formation & wall stones', color: '#7E5A36', visualKind: 'culverin' },
  { id: 'siegeweapons:bombard_crew', name: 'Bronze Siege Bombard', source: 'siege', category: 'siege', costPerMan: 42, upkeepPerMan: 4.4, power: 38, armor: 0, siegeDefense: 12, note: 'Late-HYW siege cannon for breaching keeps', color: '#B5894C', visualKind: 'culverin' },
  { id: 'siegeweapons:battering_ram', name: 'Covered Battering Ram', source: 'siege', category: 'siege', costPerMan: 28, upkeepPerMan: 2.6, power: 26, armor: 6, siegeDefense: 4, note: 'Roofed gatehouse breach crew', color: '#6E4F34', visualKind: 'warhammer' },

  // Standard Vanilla Minecraft Weapons
  { id: 'minecraft:iron_sword', name: 'Iron Sword (Vanilla)', source: 'vanilla', category: 'melee', costPerMan: 10, upkeepPerMan: 1.0, power: 12, armor: 0, siegeDefense: 3, note: 'Standard vanilla melee blade', color: '#C8D0D8', visualKind: 'arming_sword' },
  { id: 'minecraft:diamond_sword', name: 'Diamond Sword (Vanilla)', source: 'vanilla', category: 'melee', costPerMan: 24, upkeepPerMan: 2.0, power: 21, armor: 0, siegeDefense: 5, note: 'High-tier vanilla sword', color: '#5CC9D6', visualKind: 'arming_sword' },
  { id: 'minecraft:netherite_sword', name: 'Netherite Sword (Vanilla)', source: 'vanilla', category: 'melee', costPerMan: 36, upkeepPerMan: 3.0, power: 27, armor: 0, siegeDefense: 6, note: 'Top-tier vanilla elite weapon', color: '#574E52', visualKind: 'greatsword' },
  { id: 'minecraft:iron_axe', name: 'Iron Axe (Vanilla)', source: 'vanilla', category: 'melee', costPerMan: 11, upkeepPerMan: 1.1, power: 14, armor: 0, siegeDefense: 4, note: 'Disables shields cleanly', color: '#B6BFC8', visualKind: 'battleaxe' },
  { id: 'minecraft:diamond_axe', name: 'Diamond Axe (Vanilla)', source: 'vanilla', category: 'melee', costPerMan: 25, upkeepPerMan: 2.1, power: 22, armor: 0, siegeDefense: 5, note: 'Heavy shield-breaker', color: '#5CC9D6', visualKind: 'battleaxe' },
  { id: 'minecraft:netherite_axe', name: 'Netherite Axe (Vanilla)', source: 'vanilla', category: 'melee', costPerMan: 38, upkeepPerMan: 3.2, power: 28, armor: 0, siegeDefense: 6, note: 'Elite shield-cleaving vanilla axe', color: '#574E52', visualKind: 'battleaxe' },
  { id: 'minecraft:bow', name: 'Bow (Vanilla)', source: 'vanilla', category: 'ranged', costPerMan: 10, upkeepPerMan: 1.1, power: 13, armor: 0, siegeDefense: 6, note: 'Standard vanilla ranged bow', color: '#936B42', visualKind: 'longbow' },
  { id: 'minecraft:crossbow', name: 'Crossbow (Vanilla)', source: 'vanilla', category: 'ranged', costPerMan: 14, upkeepPerMan: 1.4, power: 16, armor: 0, siegeDefense: 8, note: 'Vanilla loaded-bolt crossbow', color: '#7D5C3E', visualKind: 'crossbow' },
  { id: 'minecraft:trident', name: 'Trident (Vanilla)', source: 'vanilla', category: 'polearm', costPerMan: 26, upkeepPerMan: 2.2, power: 22, armor: 0, siegeDefense: 7, note: 'Melee + thrown polearm', color: '#53B4A4', visualKind: 'pike' },
  { id: 'minecraft:mace', name: 'Heavy Mace (Vanilla 1.21)', source: 'vanilla', category: 'melee', costPerMan: 30, upkeepPerMan: 2.6, power: 25, armor: 0, siegeDefense: 6, note: 'High-impact 1.21 smash weapon', color: '#7A838E', visualKind: 'warhammer' },
];

export const UNIT_OFFHANDS: GearOption[] = [
  { id: 'none', name: 'None (Two-Handed Grip)', source: 'vanilla', category: 'shield', costPerMan: 0, upkeepPerMan: 0, power: 0, armor: 0, siegeDefense: 0, note: 'For longbows, pollaxes, pikes, siege crews', color: '#555E68', visualKind: 'none' },
  { id: 'minecraft:shield', name: 'Shield (Vanilla · Kingdom Banner)', source: 'vanilla', category: 'shield', costPerMan: 8, upkeepPerMan: 0.5, power: 1, armor: 9, siegeDefense: 5, note: 'Vanilla shield patterned with kingdom banner', color: '#C4964C', visualKind: 'heater_shield' },
  { id: 'hyw:heater_shield', name: 'HYW Heraldic Heater Shield', source: 'hyw', category: 'shield', costPerMan: 10, upkeepPerMan: 0.6, power: 1, armor: 10, siegeDefense: 6, note: 'Bears kingdom heraldry in melee', color: '#C4964C', visualKind: 'heater_shield' },
  { id: 'hyw:buckler', name: 'Iron Buckler', source: 'hyw', category: 'shield', costPerMan: 6, upkeepPerMan: 0.3, power: 2, armor: 5, siegeDefense: 2, note: 'Light archer & flanker parry', color: '#8D98A4', visualKind: 'buckler' },
  { id: 'hyw:pavise_shield', name: 'Genoese Deployable Pavise', source: 'hyw', category: 'shield', costPerMan: 12, upkeepPerMan: 0.8, power: 0, armor: 13, siegeDefense: 9, note: 'Full-body arrow cover for crossbowmen & gunners', color: '#8B6843', visualKind: 'pavise' },
  { id: 'hyw:tower_shield', name: 'Siege Tower Shield', source: 'hyw', category: 'shield', costPerMan: 15, upkeepPerMan: 1.0, power: 0, armor: 16, siegeDefense: 10, note: 'Heavy gatehouse & wall-breach wall', color: '#9DA7B2', visualKind: 'tower_shield' },
  { id: 'hyw:kingdom_banner', name: 'Kingdom Heraldry Standard', source: 'hyw', category: 'banner', costPerMan: 20, upkeepPerMan: 1.2, power: 8, armor: 2, siegeDefense: 6, note: 'Standard Bearer · boosts regiment cohesion', color: '#E8C268', visualKind: 'banner' },
  { id: 'hyw:warhorn', name: 'Marshal Warhorn / Powder Flask', source: 'hyw', category: 'banner', costPerMan: 12, upkeepPerMan: 0.6, power: 6, armor: 0, siegeDefense: 3, note: 'Rally & volley cadence boost', color: '#C79B52', visualKind: 'warhorn' },
];

export const UNIT_ARMORS: GearOption[] = [
  // Hundred Years War Armors
  { id: 'hyw:gambeson', name: 'HYW Quilted Gambeson', source: 'hyw', category: 'armor', costPerMan: 7, upkeepPerMan: 0.4, power: 0, armor: 7, siegeDefense: 2, note: 'Padded archer & levy doublet', color: '#6E5A47', visualKind: 'gambeson' },
  { id: 'hyw:mail_surcoat', name: 'Mail Hauberk & Heraldic Surcoat', source: 'hyw', category: 'armor', costPerMan: 15, upkeepPerMan: 1.0, power: 2, armor: 16, siegeDefense: 5, note: 'HYW chainmail worn under kingdom tabard', color: '#8D96A0', visualKind: 'chainmail' },
  { id: 'hyw:brigandine', name: 'HYW Coat-of-Plates / Brigandine', source: 'hyw', category: 'armor', costPerMan: 20, upkeepPerMan: 1.4, power: 3, armor: 22, siegeDefense: 7, note: 'Riveted steel plates over linen', color: '#606B77', visualKind: 'brigandine' },
  { id: 'hyw:transitional_plate', name: 'Transitional Half-Plate', source: 'hyw', category: 'armor', costPerMan: 27, upkeepPerMan: 1.9, power: 5, armor: 28, siegeDefense: 9, note: '14th-century man-at-arms plate', color: '#A5B0BC', visualKind: 'half_plate' },
  { id: 'hyw:agincourt_plate', name: 'Full Agincourt / Gothic Plate', source: 'hyw', category: 'armor', costPerMan: 38, upkeepPerMan: 2.8, power: 8, armor: 36, siegeDefense: 12, note: 'Top-tier HYW knightly harness', color: '#CFD8E2', visualKind: 'full_plate' },

  // Vanilla Minecraft Armors
  { id: 'minecraft:leather_chestplate', name: 'Leather Armor (Vanilla)', source: 'vanilla', category: 'armor', costPerMan: 6, upkeepPerMan: 0.4, power: 0, armor: 6, siegeDefense: 2, note: 'Light dyed vanilla armor', color: '#8C5A3B', visualKind: 'leather' },
  { id: 'minecraft:chainmail_chestplate', name: 'Chainmail Armor (Vanilla)', source: 'vanilla', category: 'armor', costPerMan: 13, upkeepPerMan: 0.9, power: 1, armor: 14, siegeDefense: 4, note: 'Standard vanilla chainmail', color: '#919AA3', visualKind: 'chainmail' },
  { id: 'minecraft:iron_chestplate', name: 'Iron Armor (Vanilla)', source: 'vanilla', category: 'armor', costPerMan: 18, upkeepPerMan: 1.2, power: 2, armor: 19, siegeDefense: 6, note: 'Reliable vanilla iron harness', color: '#C6CDD4', visualKind: 'half_plate' },
  { id: 'minecraft:diamond_chestplate', name: 'Diamond Armor (Vanilla)', source: 'vanilla', category: 'armor', costPerMan: 34, upkeepPerMan: 2.5, power: 6, armor: 33, siegeDefense: 10, note: 'High-defense vanilla diamond kit', color: '#4FBBC8', visualKind: 'full_plate' },
  { id: 'minecraft:netherite_chestplate', name: 'Netherite Armor (Vanilla)', source: 'vanilla', category: 'armor', costPerMan: 46, upkeepPerMan: 3.6, power: 9, armor: 42, siegeDefense: 14, note: 'Knockback-resistant elite vanilla armor', color: '#534A4E', visualKind: 'full_plate' },
];

export const UNIT_HELMETS: GearOption[] = [
  // Hundred Years War Helmets
  { id: 'hyw:padded_coif', name: 'Archer’s Coif / Chaperon Hood', source: 'hyw', category: 'helmet', costPerMan: 2, upkeepPerMan: 0.1, power: 0, armor: 2, siegeDefense: 1, note: 'Clear field of view for bowmen', color: '#5A4A3B', visualKind: 'hood' },
  { id: 'hyw:kettle_hat', name: 'HYW Iron Kettle Hat', source: 'hyw', category: 'helmet', costPerMan: 5, upkeepPerMan: 0.3, power: 0, armor: 6, siegeDefense: 4, note: 'Brimmed helmet deflecting overhead arrows', color: '#8A949E', visualKind: 'kettle' },
  { id: 'hyw:hounskull_bascinet', name: 'Hounskull Bascinet', source: 'hyw', category: 'helmet', costPerMan: 12, upkeepPerMan: 0.7, power: 2, armor: 13, siegeDefense: 5, note: 'Iconic Hundred Years War knight visor', color: '#B4BEC8', visualKind: 'great_helm' },
  { id: 'hyw:visored_sallet', name: 'Late-HYW Visored Sallet', source: 'hyw', category: 'helmet', costPerMan: 10, upkeepPerMan: 0.6, power: 1, armor: 11, siegeDefense: 5, note: 'Sleek 15th-century French/English helm', color: '#A2ACB6', visualKind: 'sallet' },
  { id: 'hyw:barbute', name: 'Italian Barbute', source: 'hyw', category: 'helmet', costPerMan: 9, upkeepPerMan: 0.5, power: 1, armor: 10, siegeDefense: 5, note: 'Mercenary & Genoese steel helm', color: '#9BA6B2', visualKind: 'barbute' },
  { id: 'hyw:plumed_bascinet', name: 'Plumed Captain’s Bascinet', source: 'hyw', category: 'helmet', costPerMan: 15, upkeepPerMan: 0.9, power: 4, armor: 13, siegeDefense: 5, note: 'Heraldic crest for captains & bannerets', color: '#D4B06A', visualKind: 'burgonet' },

  // Vanilla Minecraft Helmets
  { id: 'minecraft:leather_helmet', name: 'Leather Cap (Vanilla)', source: 'vanilla', category: 'helmet', costPerMan: 2, upkeepPerMan: 0.1, power: 0, armor: 2, siegeDefense: 1, note: 'Vanilla light headgear', color: '#8C5A3B', visualKind: 'hood' },
  { id: 'minecraft:chainmail_helmet', name: 'Chainmail Helmet (Vanilla)', source: 'vanilla', category: 'helmet', costPerMan: 5, upkeepPerMan: 0.3, power: 0, armor: 5, siegeDefense: 2, note: 'Vanilla mail coif', color: '#919AA3', visualKind: 'barbute' },
  { id: 'minecraft:iron_helmet', name: 'Iron Helmet (Vanilla)', source: 'vanilla', category: 'helmet', costPerMan: 7, upkeepPerMan: 0.4, power: 1, armor: 8, siegeDefense: 3, note: 'Standard vanilla iron helm', color: '#C6CDD4', visualKind: 'sallet' },
  { id: 'minecraft:diamond_helmet', name: 'Diamond Helmet (Vanilla)', source: 'vanilla', category: 'helmet', costPerMan: 15, upkeepPerMan: 1.0, power: 2, armor: 14, siegeDefense: 5, note: 'High-protection vanilla helm', color: '#4FBBC8', visualKind: 'great_helm' },
  { id: 'minecraft:netherite_helmet', name: 'Netherite Helmet (Vanilla)', source: 'vanilla', category: 'helmet', costPerMan: 22, upkeepPerMan: 1.5, power: 3, armor: 18, siegeDefense: 7, note: 'Elite vanilla helm', color: '#534A4E', visualKind: 'great_helm' },
];

export const UNIT_MOUNTS: GearOption[] = [
  { id: 'foot', name: 'On Foot', source: 'vanilla', category: 'mount', costPerMan: 0, upkeepPerMan: 0, power: 0, armor: 0, siegeDefense: 2, note: 'Dismounted infantry / wall garrison', color: '#5E6670', visualKind: 'foot' },
  { id: 'hyw:courser', name: 'Hobelar / Fast Courser', source: 'hyw', category: 'mount', costPerMan: 16, upkeepPerMan: 1.5, power: 8, armor: 3, siegeDefense: 0, note: 'Fast chevauchée raiding horse', color: '#8E6240', visualKind: 'courser' },
  { id: 'hyw:barded_destrier', name: 'Barded Destrier (Heraldic Caparison)', source: 'hyw', category: 'mount', costPerMan: 28, upkeepPerMan: 2.5, power: 14, armor: 10, siegeDefense: 0, note: 'Heavy HYW knightly warhorse', color: '#5A4336', visualKind: 'destrier' },
  { id: 'minecraft:diamond_horse_armor', name: 'Horse + Diamond Barding (Vanilla)', source: 'vanilla', category: 'mount', costPerMan: 34, upkeepPerMan: 2.8, power: 14, armor: 14, siegeDefense: 0, note: 'Vanilla horse with diamond armor', color: '#4FBBC8', visualKind: 'destrier' },
];

export function findGear(list: GearOption[], id: string): GearOption {
  const exact = list.find((g) => g.id === id);
  if (exact) return exact;

  // Support any custom modded item registry ID (e.g., "simplyswords:claymore" or "epicpaladins:steel_plate")
  if (id && id.includes(':')) {
    const [, rawName] = id.split(':');
    const cleanName = (rawName || id)
      .split('_')
      .map((w) => (w ? w[0].toUpperCase() + w.slice(1) : ''))
      .join(' ');
    const fallback = list[0];
    return {
      ...fallback,
      id,
      name: `${cleanName} (${id})`,
      source: 'modded',
      costPerMan: Math.max(14, fallback.costPerMan + 6),
      upkeepPerMan: Math.max(1.2, fallback.upkeepPerMan + 0.5),
      power: Math.max(16, fallback.power + 4),
      armor: fallback.category === 'armor' ? 24 : fallback.category === 'helmet' ? 11 : fallback.armor,
      siegeDefense: Math.max(5, fallback.siegeDefense + 2),
      note: `Custom modded item registry ID: ${id}`,
      color: '#9F8AC7',
    };
  }
  return list[0];
}

export function formatSlotLine(slot: UnitSlotLoadout, isGarrison = false): string {
  const w = findGear(UNIT_WEAPONS, slot.weapon).name;
  const a = findGear(UNIT_ARMORS, slot.armor).name;
  const o = findGear(UNIT_OFFHANDS, slot.offhand);
  const offStr = o.id !== 'none' ? ` + ${o.name}` : '';
  return isGarrison
    ? `${slot.count}% ${slot.roleName} (${w}${offStr} · ${a})`
    : `${slot.count}× ${slot.roleName} (${w}${offStr} · ${a})`;
}

export function computeRegimentMetrics(
  troopClass: TroopFormationClass,
  unitSlots: UnitSlotLoadout[],
) {
  const cap = REGIMENT_CLASS_CAPS[troopClass];
  let soldiers = 0;
  let totalCost = 80;
  let totalUpkeep = 8;
  let totalPower = 0;
  let weightedArmor = 0;

  for (const s of unitSlots) {
    const cnt = Math.max(0, s.count);
    if (cnt === 0) continue;
    const w = findGear(UNIT_WEAPONS, s.weapon);
    const o = findGear(UNIT_OFFHANDS, s.offhand);
    const a = findGear(UNIT_ARMORS, s.armor);
    const h = findGear(UNIT_HELMETS, s.helmet);
    const m = findGear(UNIT_MOUNTS, s.mount);

    soldiers += cnt;
    const manCost = 6 + w.costPerMan + o.costPerMan + a.costPerMan + h.costPerMan + m.costPerMan;
    const manUpkeep = 0.5 + w.upkeepPerMan + o.upkeepPerMan + a.upkeepPerMan + h.upkeepPerMan + m.upkeepPerMan;
    const manPower = w.power + o.power + a.power + h.power + m.power;
    const manArmor = o.armor + a.armor + h.armor + m.armor;

    totalCost += cnt * manCost;
    totalUpkeep += cnt * manUpkeep;
    totalPower += cnt * manPower;
    weightedArmor += cnt * manArmor;
  }

  return {
    soldiers,
    cap,
    cost: Math.round(totalCost / 10) * 10,
    upkeep: Math.max(15, Math.round(totalUpkeep)),
    combatPower: Math.round(totalPower),
    avgArmor: soldiers > 0 ? Math.round(weightedArmor / soldiers) : 0,
    slots: unitSlots.filter((s) => s.count > 0).map((s) => formatSlotLine(s, false)),
  };
}

export function computeGarrisonMetrics(unitSlots: UnitSlotLoadout[]) {
  const totalPct = unitSlots.reduce((sum, s) => sum + Math.max(0, s.count), 0);
  const norm = Math.max(1, totalPct);

  let weightedCost = 0;
  let weightedUpkeep = 0;
  let weightedDefense = 0;
  let weightedArmor = 0;

  for (const s of unitSlots) {
    const share = Math.max(0, s.count) / norm;
    const w = findGear(UNIT_WEAPONS, s.weapon);
    const o = findGear(UNIT_OFFHANDS, s.offhand);
    const a = findGear(UNIT_ARMORS, s.armor);
    const h = findGear(UNIT_HELMETS, s.helmet);

    weightedCost += share * (14 + (w.costPerMan + o.costPerMan + a.costPerMan + h.costPerMan) * 0.55);
    weightedUpkeep += share * (0.35 + (w.upkeepPerMan + o.upkeepPerMan + a.upkeepPerMan + h.upkeepPerMan) * 0.45);
    weightedDefense += share * (w.siegeDefense + o.siegeDefense + a.siegeDefense + h.siegeDefense);
    weightedArmor += share * (o.armor + a.armor + h.armor);
  }

  return {
    totalPct,
    siegeDefenseBonus: Math.round(weightedDefense * 1.4),
    reinforceCostPer6: Math.max(90, Math.round((weightedCost * 6) / 10) * 10),
    upkeepPer10: Math.max(8, Math.round(weightedUpkeep * 10)),
    avgArmor: Math.round(weightedArmor),
  };
}

export const INITIAL_DOCTRINE_TEMPLATES: DoctrineTemplate[] = (() => {
  const specs: Array<{
    id: string;
    name: string;
    troopClass: TroopFormationClass;
    summary: string;
    unitSlots: UnitSlotLoadout[];
  }> = [
    {
      id: 'doc-pike',
      name: 'Imperial Pike & Shot',
      troopClass: 'PIKE',
      summary: '30-man Hundred Years War polearm & shot line — billhooks, Flemish pikes, and early handgonners.',
      unitSlots: [
        { id: 'ps-1', roleName: 'Knight Captain', count: 1, weapon: 'hyw:french_pollaxe', offhand: 'none', armor: 'hyw:agincourt_plate', helmet: 'hyw:plumed_bascinet', mount: 'foot' },
        { id: 'ps-2', roleName: 'Standard Bearer', count: 1, weapon: 'hyw:arming_sword', offhand: 'hyw:kingdom_banner', armor: 'hyw:transitional_plate', helmet: 'hyw:visored_sallet', mount: 'foot' },
        { id: 'ps-3', roleName: 'Flemish Pikemen & Billmen', count: 18, weapon: 'hyw:english_billhook', offhand: 'none', armor: 'hyw:brigandine', helmet: 'hyw:kettle_hat', mount: 'foot' },
        { id: 'ps-4', roleName: 'Handgonners', count: 10, weapon: 'hyw:handgonne', offhand: 'hyw:pavise_shield', armor: 'hyw:gambeson', helmet: 'hyw:kettle_hat', mount: 'foot' },
      ],
    },
    {
      id: 'doc-hussar',
      name: 'Vanguard Hussars',
      troopClass: 'CAVALRY',
      summary: '16-rider HYW chevauchée company — barded knight lancers paired with fast mounted hobelars.',
      unitSlots: [
        { id: 'vh-1', roleName: 'Knight Banneret', count: 1, weapon: 'hyw:cavalry_lance', offhand: 'hyw:heater_shield', armor: 'hyw:agincourt_plate', helmet: 'hyw:plumed_bascinet', mount: 'hyw:barded_destrier' },
        { id: 'vh-2', roleName: 'Gendarme Lancers', count: 10, weapon: 'hyw:cavalry_lance', offhand: 'hyw:heater_shield', armor: 'hyw:transitional_plate', helmet: 'hyw:hounskull_bascinet', mount: 'hyw:barded_destrier' },
        { id: 'vh-3', roleName: 'Mounted Hobelars', count: 5, weapon: 'hyw:genoese_crossbow', offhand: 'none', armor: 'hyw:mail_surcoat', helmet: 'hyw:kettle_hat', mount: 'hyw:courser' },
      ],
    },
    {
      id: 'doc-longbow',
      name: 'Longbow Company',
      troopClass: 'ARCHER',
      summary: '24-man English yew longbow retinue screened by pavise & billhook guards.',
      unitSlots: [
        { id: 'lb-1', roleName: 'Master Bowman', count: 1, weapon: 'hyw:yew_longbow', offhand: 'hyw:warhorn', armor: 'hyw:brigandine', helmet: 'hyw:visored_sallet', mount: 'foot' },
        { id: 'lb-2', roleName: 'Yeoman Longbowmen', count: 17, weapon: 'hyw:yew_longbow', offhand: 'hyw:buckler', armor: 'hyw:gambeson', helmet: 'hyw:padded_coif', mount: 'foot' },
        { id: 'lb-3', roleName: 'Pavise Billhook Guard', count: 6, weapon: 'hyw:english_billhook', offhand: 'hyw:pavise_shield', armor: 'hyw:mail_surcoat', helmet: 'hyw:kettle_hat', mount: 'foot' },
      ],
    },
    {
      id: 'doc-artillery',
      name: 'Siege Artillery Corps',
      troopClass: 'ARTILLERY',
      summary: '12-man Siege Weapons battery — Bronze Bombards, Trebuchets, and Ballistas guarded by pavise crossbows.',
      unitSlots: [
        { id: 'sa-1', roleName: 'Master Siege Engineer', count: 1, weapon: 'hyw:arming_sword', offhand: 'hyw:warhorn', armor: 'hyw:brigandine', helmet: 'hyw:plumed_bascinet', mount: 'foot' },
        { id: 'sa-2', roleName: 'Siege Bombard & Trebuchet Crew', count: 6, weapon: 'siegeweapons:bombard_crew', offhand: 'none', armor: 'minecraft:leather_chestplate', helmet: 'hyw:kettle_hat', mount: 'foot' },
        { id: 'sa-3', roleName: 'Genoese Pavise Crossbows', count: 3, weapon: 'hyw:genoese_crossbow', offhand: 'hyw:pavise_shield', armor: 'hyw:mail_surcoat', helmet: 'hyw:barbute', mount: 'foot' },
        { id: 'sa-4', roleName: 'Battery Shieldwall Guard', count: 2, weapon: 'hyw:french_pollaxe', offhand: 'hyw:tower_shield', armor: 'hyw:transitional_plate', helmet: 'hyw:hounskull_bascinet', mount: 'foot' },
      ],
    },
  ];

  return specs.map((spec) => {
    const m = computeRegimentMetrics(spec.troopClass, spec.unitSlots);
    return {
      id: spec.id,
      name: spec.name,
      troopClass: spec.troopClass,
      soldiers: m.soldiers,
      cost: m.cost,
      upkeep: m.upkeep,
      combatPower: m.combatPower,
      summary: spec.summary,
      slots: m.slots,
      unitSlots: spec.unitSlots,
    };
  });
})();

export const INITIAL_GARRISON_TEMPLATES: GarrisonTemplate[] = (() => {
  const specs: Array<{
    id: string;
    name: string;
    summary: string;
    unitSlots: UnitSlotLoadout[];
  }> = [
    {
      id: 'gar-standard',
      name: 'Standard Hold Watch',
      summary: 'Balanced HYW billmen and Genoese wall crossbowmen — economical all-round hold defense.',
      unitSlots: [
        { id: 'gs-1', roleName: 'Watch Sergeants', count: 10, weapon: 'hyw:arming_sword', offhand: 'hyw:heater_shield', armor: 'hyw:transitional_plate', helmet: 'hyw:visored_sallet', mount: 'foot' },
        { id: 'gs-2', roleName: 'Gatehouse Billmen', count: 50, weapon: 'hyw:english_billhook', offhand: 'none', armor: 'hyw:mail_surcoat', helmet: 'hyw:kettle_hat', mount: 'foot' },
        { id: 'gs-3', roleName: 'Rampart Crossbowmen', count: 40, weapon: 'hyw:genoese_crossbow', offhand: 'hyw:pavise_shield', armor: 'hyw:gambeson', helmet: 'hyw:kettle_hat', mount: 'foot' },
      ],
    },
    {
      id: 'gar-bastion',
      name: 'Heavy Bastion Watch',
      summary: 'Armored HYW men-at-arms, tower-shield gate blockers, and wall ballista crews.',
      unitSlots: [
        { id: 'gb-1', roleName: 'Citadel Foot-Knights', count: 15, weapon: 'hyw:warhammer', offhand: 'hyw:tower_shield', armor: 'hyw:agincourt_plate', helmet: 'hyw:hounskull_bascinet', mount: 'foot' },
        { id: 'gb-2', roleName: 'Gatehouse Shieldwall', count: 40, weapon: 'minecraft:iron_sword', offhand: 'hyw:tower_shield', armor: 'hyw:transitional_plate', helmet: 'hyw:barbute', mount: 'foot' },
        { id: 'gb-3', roleName: 'Wall Ballista & Pavise Crew', count: 45, weapon: 'siegeweapons:ballista_crew', offhand: 'hyw:pavise_shield', armor: 'hyw:brigandine', helmet: 'hyw:kettle_hat', mount: 'foot' },
      ],
    },
    {
      id: 'gar-marksmen',
      name: 'Border Marksmen Watch',
      summary: 'English longbow volleys, wall handgonners, and pike gate watch for frontier keeps.',
      unitSlots: [
        { id: 'gm-1', roleName: 'Gate Pike Watch', count: 35, weapon: 'hyw:iron_pike', offhand: 'none', armor: 'hyw:mail_surcoat', helmet: 'hyw:kettle_hat', mount: 'foot' },
        { id: 'gm-2', roleName: 'Parapet Longbowmen', count: 40, weapon: 'hyw:yew_longbow', offhand: 'none', armor: 'hyw:gambeson', helmet: 'hyw:padded_coif', mount: 'foot' },
        { id: 'gm-3', roleName: 'Bastion Handgonners', count: 25, weapon: 'hyw:handgonne', offhand: 'hyw:pavise_shield', armor: 'hyw:brigandine', helmet: 'hyw:kettle_hat', mount: 'foot' },
      ],
    },
  ];

  return specs.map((spec) => {
    const m = computeGarrisonMetrics(spec.unitSlots);
    return {
      id: spec.id,
      name: spec.name,
      summary: spec.summary,
      siegeDefenseBonus: m.siegeDefenseBonus,
      reinforceCostPer6: m.reinforceCostPer6,
      upkeepPer10: m.upkeepPer10,
      unitSlots: spec.unitSlots,
    };
  });
})();
