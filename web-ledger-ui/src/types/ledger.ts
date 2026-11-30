import type { HoldTierId } from './hold';

export type LedgerTopTab =
  | 'realm'
  | 'economy'
  | 'military'
  | 'diplomacy'
  | 'faith'
  | 'ascendancies'
  | 'renown'
  | 'chronicle';

export type RealmSubTab = 'overview' | 'holdings' | 'villages';
export type EconomySubTab = 'treasury' | 'convoys' | 'markets';
export type MilitarySubTab = 'battalions' | 'regiments' | 'muster' | 'war';
export type DiplomacySubTab = 'realms' | 'standings';

export type LedgerThemeMode = 'vellum' | 'slate';

export type KingdomDirectiveId =
  | 'manual'
  | 'disperse'
  | 'frontier_defense'
  | 'trade_escort'
  | 'border_offensive';

export type BattalionSpecializationId =
  | 'Line'
  | 'Ranger'
  | 'Strike'
  | 'Scout'
  | 'Stealth'
  | 'Artillery'
  | 'Sentinel'
  | 'Raider'
  | 'Support';

export type TroopFormationClass =
  | 'INFANTRY'
  | 'SHIELD'
  | 'PIKE'
  | 'ARCHER'
  | 'GUNNER'
  | 'CAVALRY'
  | 'ARTILLERY';

export type RibbonMetricId =
  | 'treasury'
  | 'holds'
  | 'villages'
  | 'regiments'
  | 'battalions'
  | 'disorganized'
  | 'convoys'
  | 'wars'
  | 'vassals'
  | 'renown'
  | 'notoriety'
  | 'faith';

export type InfraCategoryId =
  | 'FARMS'
  | 'MARKET'
  | 'WORKSHOP'
  | 'BARRACKS'
  | 'FORT'
  | 'ADMIN'
  | 'INTELLIGENCE';

export interface InfraCharterSpec {
  id: string;
  name: string;
  summary: string;
  perLevelEffect: string;
}

export interface InfraCategoryTree {
  category: InfraCategoryId;
  name: string;
  foundationName: string;
  foundationEffect: string;
  buildCost: number;
  maxLevel: number;
  accent: string;
  charters: [InfraCharterSpec, InfraCharterSpec, InfraCharterSpec];
}

export interface HoldInfrastructure {
  id: string;
  category: InfraCategoryId;
  name: string;
  charterId?: string;
  charterName?: string;
  level: number;
  maxLevel: number;
  effect: string;
  upgradeCost: number;
  investedCost: number;
}

export interface HoldHeraldry {
  pattern: 'per_pale' | 'chevron' | 'per_fess' | 'cross' | 'quartered';
  primary: string;
  secondary: string;
  charge: 'crown' | 'oak' | 'anchor' | 'tower' | 'sword' | 'sun' | 'crescent' | 'axe';
  chargeColor: string;
}

export interface HoldingRecord {
  id: string;
  name: string;
  isCapital: boolean;
  tier: HoldTierId;
  culture: string;
  coords: { x: number; z: number };
  biomeLabel: string;
  grossIncome: number;
  upkeep: number;
  garrisonStrength: number;
  garrisonCap: number;
  garrisonTemplateId?: string;
  development: number;
  blockaded: boolean;
  hasCustomBlueprint: boolean;
  underConstruction?: { project: string; progressPct: number; cyclesLeft: number };
  infrastructure: HoldInfrastructure[];
}

export type BiomeSpecialtyId =
  | 'grain'
  | 'timber'
  | 'stone'
  | 'iron'
  | 'textiles'
  | 'luxury';

export interface VillageRecord {
  id: string;
  name: string;
  coords: { x: number; z: number };
  biomeName: string;
  specialty: BiomeSpecialtyId;
  specialtyLabel: string;
  localStanding: number; // -100 to +100
  influencePct: number; // 0 to 100
  distanceFromNearestHold: number; // blocks
  nearestHoldName: string;
  status: 'within_influence' | 'contested' | 'independent';
  supportsCharter: boolean;
}

export interface MarketCommodity {
  id: string;
  name: string;
  specialty: BiomeSpecialtyId;
  specialtyLabel: string;
  stock: number;
  maxStock: number;
  unitPrice: number;
  domesticRestockPerCycle: number;
  convoyRestockPerTrip: number;
  supplyOriginSummary: string;
}

export type ConvoyStatus =
  | 'outbound'
  | 'rerouting'
  | 'loading'
  | 'returning'
  | 'docked';

export interface ConvoyWaypoint {
  id: string;
  label: string;
  coords: string;
  kind: 'road' | 'detour' | 'xaero_pin';
}

export interface TradeConvoy {
  id: string;
  name: string;
  originHoldId: string;
  originName: string;
  destinationName: string;
  destinationRealm: string;
  coords: { x: number; z: number };
  cargoOut: string;
  cargoReturn: string;
  estimatedProfit: number;
  progressPct: number;
  status: ConvoyStatus;
  threatAware: boolean;
  avoidRealmIds: string[];
  threatWarning?: string;
  escortRegimentIds: string[]; // 0-3 regiments (Left, Right, Rear)
  waypoints: ConvoyWaypoint[];
}

export type RegimentStatus = 'garrison' | 'patrol' | 'escort' | 'campaign' | 'idle';

export interface RegimentRecord {
  id: string;
  name: string;
  doctrine: string;
  troopClass: TroopFormationClass;
  strength: number;
  maxStrength: number;
  cohesion: number; // 0-100 (RegimentCohesion)
  disorganizedStacks: number; // each stack = -2 combat rolls
  inCombat: boolean;
  atFriendlyHoldId?: string;
  upkeepPerCycle: number;
  stationedAt: string;
  coords: { x: number; z: number };
  status: RegimentStatus;
  assignedConvoyId?: string;
  battalionId?: string;
  combatPower: number;
  sightChunks: number;
  veteranRank: string;
}

export type UnitFormationShape =
  | 'LINE'
  | 'SHIELD_WALL'
  | 'WEDGE'
  | 'SQUARE'
  | 'SKIRMISH'
  | 'COLUMN';

export type BattalionFormationPreset =
  | 'combined_arms'
  | 'battle_line'
  | 'wedge'
  | 'hollow_square'
  | 'march_column'
  | 'envelopment'
  | 'custom';

export interface BattalionRegimentPlacement {
  regimentId: string;
  x: number; // meters relative to battalion center (-46 to +46)
  y: number; // meters relative to battalion center (-32 to +32, negative = front)
  facingDeg: number; // 0 = front, 90 = right, -90 = left, 180 = rear
  widthMeters: number; // frontage width in meters (8 to 26)
  formation: UnitFormationShape;
}

export interface BattalionRecord {
  id: string;
  slot: number; // 1-6
  name: string;
  specialization: BattalionSpecializationId;
  autoCommand: boolean; // follows Kingdom Military Directive vs player-pinned
  regimentIds: string[];
  formationPreset: BattalionFormationPreset;
  placements: BattalionRegimentPlacement[];
  locationLabel: string;
  coords: { x: number; z: number };
  order: 'Garrison' | 'Frontier Patrol' | 'Campaign' | 'Form Up' | 'Hold Position';
}

export interface UnitSlotLoadout {
  id: string;
  roleName: string;
  count: number; // exact soldiers for regiments; % share (sums to 100) for garrisons
  weapon: string;
  offhand: string;
  armor: string;
  helmet: string;
  mount: string;
}

export interface DoctrineTemplate {
  id: string;
  name: string;
  troopClass: TroopFormationClass;
  soldiers: number;
  cost: number;
  upkeep: number;
  combatPower?: number;
  summary: string;
  slots: string[];
  unitSlots?: UnitSlotLoadout[];
}

export interface GarrisonTemplate {
  id: string;
  name: string;
  summary: string;
  siegeDefenseBonus: number;
  reinforceCostPer6: number;
  upkeepPer10: number;
  unitSlots: UnitSlotLoadout[];
}

export type RelationStatus =
  | 'ALLY'
  | 'DEFENSIVE_ALLY'
  | 'TRADE'
  | 'NAP'
  | 'NEUTRAL'
  | 'COLD'
  | 'WAR'
  | 'VASSAL';

export type KingdomPersonalityId =
  | 'mercantile_hegemon'
  | 'iron_raider'
  | 'fortress_isolationist'
  | 'shadow_schemer'
  | 'feudal_suzerain';

export interface KingdomPersonalitySpec {
  id: KingdomPersonalityId;
  name: string;
  tagline: string;
  aiDecrees: string[];
  counterplay: string;
  accent: string;
}

export interface TraditionRecord {
  id: string;
  tier: 'primary' | 'secondary';
  name: string;
  playstyle: string;
  buffs: string[];
  debuffs: string[];
}

export interface ForeignRealm {
  id: string;
  name: string;
  color: string;
  heraldry: HoldHeraldry;
  culture: string;
  personalityId: KingdomPersonalityId;
  majorTraditionId: string;
  minorTraditionId: string;
  relation: RelationStatus;
  score: number;
  giftCooldownCycles?: number; // 0 = ready; 3 cycles after sending a gift
  giftGoodwill?: number; // 0-30 capped goodwill from gifts, decays -3/cycle
  tradeGoodwill?: number; // 0-25 capped goodwill from completed trade convoys (+3/delivery)
  subsidyGoodwill?: number; // 0-25 capped goodwill from ongoing war subsidies (+3/cycle)
  atWarWith?: string[]; // realm IDs this kingdom is currently at war with (for Shared Enemy bonus)
  troops: number;
  holdingsCount: number;
  treasury: number;
  netIncome: number;
  warFatigue: number; // 0-100
  capitalName: string;
  capitalUnderSiege?: boolean;
  embargoed?: boolean;
  marqueActive?: boolean;
  subsidized?: boolean;
  intelRevealed?: boolean;
  blockaded?: boolean;
  allies: string[];
  standings: string[];
  territories: Array<{
    id: string;
    name: string;
    tier: number;
    coords: string;
    garrison: number;
    isCapital?: boolean;
  }>;
}

export interface ChronicleEntry {
  id: string;
  day: number;
  category: 'war' | 'trade' | 'diplomacy' | 'realm' | 'personal';
  title: string;
  detail: string;
  tags: string[];
  location?: { label: string; x: number; z: number };
}

export interface KingdomMember {
  id: string;
  name: string;
  role: 'Sovereign' | 'Marshal' | 'Steward' | 'Vassal Lord';
  online: boolean;
}

export interface FaithRecord {
  id: string;
  name: string;
  type: string;
  patron: string;
  sigil: string;
  accent: string;
  doctrine: string;
  lore: string;
  favor: string;
  omen: string;
  boons: Array<{ threshold: number; scope: string; title: string; detail: string }>;
  patronImg: string;
  interventionImg: string;
}

export interface AscendancyRecord {
  id: string;
  name: string;
  mark: string;
  role: string;
  mechanic: string;
  premise: string;
  accent: string;
  img: string;
  moduleHint?: string;
  builds: Array<{ name: string; focus: string; desc: string }>;
  quests: Array<{ title: string; objective: string; reward: string }>;
  looks: Array<{ name: string; desc: string; swatch: string; mark: string }>;
}

export interface RegionalRecognition {
  id: string;
  region: string;
  realmName: string;
  renown: number;
  notoriety: number;
  tier: string;
  title: string;
  perception: string;
  mapX: number; // 0-100 SVG coordinate
  mapY: number; // 0-100 SVG coordinate
  worldCoords: { x: number; z: number };
  notableDeeds: string[];
}

export interface DeedTitleRecord {
  id: string;
  name: string;
  category: 'heroic' | 'criminal' | 'slayer';
  criterion: string;
  rank: number;
  maxRank: number;
  progress: number;
  nextThreshold: number;
  nextRankName?: string;
  description: string;
}

export interface PersonalProfile {
  renown: number;
  fame: number;
  notoriety: number;
  activeTitle: string;
  activeFaithId: string;
  faithPiety: number;
  regionalRenown: RegionalRecognition[];
  deedTitles: DeedTitleRecord[];
}
