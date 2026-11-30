import React, { useEffect, useMemo, useState } from 'react';
import {
  Check,
  ChevronLeft,
  ChevronRight,
  Compass,
  Flame,
  Hammer,
  Palette,
  RotateCcw,
  Shield,
  Sparkles,
  Swords,
  X,
} from 'lucide-react';
import { ASCENDANCIES } from '../../data/ledgerMockData';
import type { AscendancyRecord } from '../../types/ledger';

type MuralChamber = 'mortal' | 'stone' | 'supernatural';

interface MortalCallingSpec {
  id: string;
  name: string;
  mark: string;
  archetype: string;
  mechanic: string;
  accent: string;
  premise: string;
  weaponAffinity: string;
  builds: Array<{ name: string; focus: string; desc: string }>;
  milestones: Array<{ rank: string; title: string; effect: string }>;
}

interface SkillStoneNode {
  id: string;
  name: string;
  branch: 'martial' | 'craft' | 'shadow' | 'arcane';
  tier: 0 | 1 | 2 | 3;
  x: number; // 0-100 SVG coord
  y: number; // 0-100 SVG coord
  cost: number;
  requires?: string[];
  summary: string;
  effect: string;
}

const MORTAL_CALLINGS: MortalCallingSpec[] = [
  {
    id: 'vanguard',
    name: 'Knight-Errant',
    mark: '⚔',
    archetype: 'Frontline Commander',
    mechanic: 'Banner Morale & Mounted Shock',
    accent: '#C99A4E',
    premise:
      'Lead from the steel vanguard. Every volley endured and line held bolsters nearby friendly regiments and sharpens heavy melee parries.',
    weaponAffinity: 'HYW Longsword, Poleaxe & Lance',
    builds: [
      { name: 'Shieldbreaker', focus: 'Breach', desc: 'Heavy overhead cleaves stagger shielded infantry and crack siege barricades.' },
      { name: 'Banneret', focus: 'Command', desc: 'Your presence slows Cohesion loss for nearby regiments by 25% during field clashes.' },
      { name: 'Cataphract', focus: 'Cavalry', desc: 'Couch lances at full gallop for devastating charge impact and mount endurance.' },
    ],
    milestones: [
      { rank: 'I', title: 'Oath of Iron', effect: '+10% melee parry window & +12% armor durability' },
      { rank: 'II', title: 'Standard Bearer', effect: 'Nearby allied regiments gain +1 combat roll within 24m' },
      { rank: 'III', title: 'Sovereign Breaker', effect: 'Warhorse charge shatters enemy shieldwall stance on contact' },
    ],
  },
  {
    id: 'warden',
    name: 'Ranger-Warden',
    mark: '➴',
    archetype: 'Frontier Marksman',
    mechanic: 'Longshot Sight & Trailcraft',
    accent: '#5AA476',
    premise:
      'Master the wild passes between holds. Track foreign patrols from afar, loose armor-piercing warbow volleys, and scout fogged valleys unseen.',
    weaponAffinity: 'HYW English Longbow & Crossbow',
    builds: [
      { name: 'Longbowman', focus: 'Volley', desc: 'Extended draw power punches through brigandine and plate at long distance.' },
      { name: 'Outrider Scout', focus: 'Recon', desc: 'Reveals enemy convoy paths and garrison readiness at +4 chunks vision range.' },
      { name: 'Snarewarden', focus: 'Ambush', desc: 'Lay caltrops and timber snares that stall pursuing raiders in forest passes.' },
    ],
    milestones: [
      { rank: 'I', title: 'Keen Eye', effect: '+25% arrow velocity & +3 chunks world scouting radius' },
      { rank: 'II', title: 'Bodkin Quiver', effect: 'Fully drawn shots ignore 30% of heavy armor rating' },
      { rank: 'III', title: 'Ghost of the Marches', effect: 'Silent movement in forest/taiga & instant ambush crit on first shot' },
    ],
  },
  {
    id: 'artificer',
    name: 'Siege Artificer',
    mark: '⚙',
    archetype: 'Ordnance & Fortification',
    mechanic: 'Ballistics & Field Engineering',
    accent: '#D17A47',
    premise:
      'Command trebuchets, bombards, and bastion masonry. Tune torsion arms for longer arcs, repair battered gatehouses mid-siege, and craft powder charges.',
    weaponAffinity: 'Siege Weapons (Ballista, Trebuchet, Bombard)',
    builds: [
      { name: 'Master Gunner', focus: 'Bombard', desc: 'Faster reload cadence and tight splash arcs on bombards and mangonels.' },
      { name: 'Sapper', focus: 'Breach', desc: 'Bonus structural damage to enemy ramparts, palisades, and fortified gates.' },
      { name: 'Castellan Engineer', focus: 'Defense', desc: 'Deploy rapid timber mantelets and reinforce hold siege defense ratings.' },
    ],
    milestones: [
      { rank: 'I', title: 'Calibrated Torsion', effect: '-20% reload time on Ballistas, Mangonels & Trebuchets' },
      { rank: 'II', title: 'Sapper’s Keg', effect: '+35% breach damage against fortified gates and stone walls' },
      { rank: 'III', title: 'Grand Foundryman', effect: 'Siege crews under your command take -25% counter-fire losses' },
    ],
  },
  {
    id: 'battlesmith',
    name: 'Guild Battlesmith',
    mark: '⚒',
    archetype: 'Forgemaster & Quartermaster',
    mechanic: 'Tempered Steel & Field Refit',
    accent: '#7D9AB8',
    premise:
      'Forge masterwork arms for crown and regiment alike. Temper weapons for enduring sharpness, reduce unit upkeep, and mend shattered mail on campaign.',
    weaponAffinity: 'Warhammer, Mace & Tempered Plate',
    builds: [
      { name: 'Armorer', focus: 'Tempering', desc: 'Crafted plate & mail gain reinforced seam bonuses against piercing bolts.' },
      { name: 'Quartermaster', focus: 'Logistics', desc: 'Cuts regiment muster & replenishment material costs across owned holds.' },
      { name: 'Runesmith', focus: 'Masterwork', desc: 'Etches alloy inlays onto vanilla and modded blades for lasting resonance.' },
    ],
    milestones: [
      { rank: 'I', title: 'Anvil Discipline', effect: 'Field repair kits restore 40% armor & weapon durability on the march' },
      { rank: 'II', title: 'Crown Armory', effect: '-12% emerald cost when reinforcing regiments at friendly holds' },
      { rank: 'III', title: 'Masterwork Temper', effect: 'Forged weapons & armor roll +15% base durability and impact' },
    ],
  },
  {
    id: 'shadowblade',
    name: 'Veiled Cutthroat',
    mark: '🗡',
    archetype: 'Infiltrator & Envoy',
    mechanic: 'Covert Reach & Precision Strikes',
    accent: '#9C78C4',
    premise:
      'Walk the alleys of rival capitals unseen. Slip past sentries, strike unarmored seams in close duels, and sharpen every covert operation issued from the ledger.',
    weaponAffinity: 'Daggers, Rapier & Light Leather',
    builds: [
      { name: 'Postern Agent', focus: 'Espionage', desc: 'Lowers covert op emerald costs and cuts Notoriety gained from sabotage.' },
      { name: 'Duelist', focus: 'Finesse', desc: 'Swift ripostes and flanking strikes deal bonus damage to isolated targets.' },
      { name: 'Smuggler', focus: 'Contraband', desc: 'Slip high-margin goods across blockaded borders and track rival convoys.' },
    ],
    milestones: [
      { rank: 'I', title: 'Soft Step', effect: 'Reduced mob & sentry detection radius at dusk and night' },
      { rank: 'II', title: 'Whisper Network', effect: '-15% cost on Covert Ops & +2 cycles Intel Reveal duration' },
      { rank: 'III', title: 'Heartseeker', effect: 'Backstabs and post-dodge strikes bypass 40% target armor' },
    ],
  },
  {
    id: 'scholar',
    name: 'Chronicler-Alchemist',
    mark: '✦',
    archetype: 'Tactician & Apothecary',
    mechanic: 'Tonics, Wards & Realm Lore',
    accent: '#4FA8A8',
    premise:
      'Brew battlefield tonics, study ancient codices, and guide your realm’s diplomacy. Keep soldiers standing after grueling marches and unlock deeper ritual knowledge.',
    weaponAffinity: 'Alchemical Flasks, Staff & Grimoire',
    builds: [
      { name: 'Field Surgeon', focus: 'Recovery', desc: 'Accelerates stationed regiment cohesion recovery and clears fatigue.' },
      { name: 'Alchemist', focus: 'Tonics', desc: 'Extended potion duration and throwable fire/smoke flasks for skirmishes.' },
      { name: 'Chancery Envoy', focus: 'Statecraft', desc: 'Amplifies passive treaty goodwill drift and trade charter margins.' },
    ],
    milestones: [
      { rank: 'I', title: 'Distilled Draughts', effect: '+35% duration on brewed potions and restorative salves' },
      { rank: 'II', title: 'Royal Chancery', effect: '+25% faster passive treaty standing drift with foreign realms' },
      { rank: 'III', title: 'Grand Codex', effect: 'Gain +2 bonus Skill Tree Stone points across any discipline' },
    ],
  },
];

const SKILL_STONE_NODES: SkillStoneNode[] = [
  // Center Keystone
  {
    id: 'core-origin',
    name: 'First Oathstone',
    branch: 'martial',
    tier: 0,
    x: 50,
    y: 50,
    cost: 0,
    summary: 'The carved heart of the Ascendancy Monolith.',
    effect: 'Anchors both your Mortal Calling and your Supernatural Ascendancy.',
  },
  // Top-Left: Martial Pillar
  {
    id: 'm-1',
    name: 'Iron Stance',
    branch: 'martial',
    tier: 1,
    x: 36,
    y: 38,
    cost: 1,
    requires: ['core-origin'],
    summary: 'Steadfast footwork under heavy blows.',
    effect: '+10% Knockback Resistance · +8% Melee Damage',
  },
  {
    id: 'm-2',
    name: 'Vanguard Cadence',
    branch: 'martial',
    tier: 2,
    x: 24,
    y: 26,
    cost: 1,
    requires: ['m-1'],
    summary: 'Drilled endurance on long campaigns.',
    effect: '+15% Stamina Recovery · -10% Shield Block Drain',
  },
  {
    id: 'm-3',
    name: 'Warlord’s Crest',
    branch: 'martial',
    tier: 3,
    x: 15,
    y: 16,
    cost: 2,
    requires: ['m-2'],
    summary: 'Capstone of mortal battlefield mastery.',
    effect: '+12% Heavy Strike Crit · Nearby Battalion Regiments +1 Combat Roll',
  },

  // Bottom-Left: Craft & Stewardship Pillar
  {
    id: 'c-1',
    name: 'Masons’ Measure',
    branch: 'craft',
    tier: 1,
    x: 36,
    y: 62,
    cost: 1,
    requires: ['core-origin'],
    summary: 'Disciplined logistics and siegecraft.',
    effect: '+15% Mining & Repair Speed · +10% Siege Reload Cadence',
  },
  {
    id: 'c-2',
    name: 'Guild Temper',
    branch: 'craft',
    tier: 2,
    x: 24,
    y: 74,
    cost: 1,
    requires: ['c-1'],
    summary: 'Superior metallurgy for personal & troop kits.',
    effect: '+20% Armor & Weapon Durability · -8% Reinforce Cost',
  },
  {
    id: 'c-3',
    name: 'Sovereign Steward',
    branch: 'craft',
    tier: 3,
    x: 15,
    y: 84,
    cost: 2,
    requires: ['c-2'],
    summary: 'Capstone of civic & military infrastructure.',
    effect: '+10% Hold Infrastructure Output · +10% Convoy Payout',
  },

  // Top-Right: Arcane & Supernatural Resonance Pillar
  {
    id: 'a-1',
    name: 'Veil Attunement',
    branch: 'arcane',
    tier: 1,
    x: 64,
    y: 38,
    cost: 1,
    requires: ['core-origin'],
    summary: 'Open your blood and spirit to otherworldly power.',
    effect: '+15% Calling Resource Reserve · +10% Piety Gain',
  },
  {
    id: 'a-2',
    name: 'Eldritch Conduit',
    branch: 'arcane',
    tier: 2,
    x: 76,
    y: 26,
    cost: 1,
    requires: ['a-1'],
    summary: 'Channel supernatural abilities with less strain.',
    effect: '-15% Ascendancy Ability Cost · +15% Night Vision Clarity',
  },
  {
    id: 'a-3',
    name: 'Crown of Ascension',
    branch: 'arcane',
    tier: 3,
    x: 85,
    y: 16,
    cost: 2,
    requires: ['a-2'],
    summary: 'Capstone amplifying your bound Supernatural Calling.',
    effect: '+20% Supernatural Calling Potency · Unlocks Apex Mantle Glow',
  },

  // Bottom-Right: Shadow & Survival Pillar
  {
    id: 's-1',
    name: 'Nightstep',
    branch: 'shadow',
    tier: 1,
    x: 64,
    y: 62,
    cost: 1,
    requires: ['core-origin'],
    summary: 'Move swiftly across contested frontiers.',
    effect: '+8% Movement Speed · -20% Fall Damage',
  },
  {
    id: 's-2',
    name: 'Silent Watch',
    branch: 'shadow',
    tier: 2,
    x: 76,
    y: 74,
    cost: 1,
    requires: ['s-1'],
    summary: 'Read ambushes and slip enemy patrols.',
    effect: '+25% Sneak Speed · +3 Chunks Scout Sight Radius',
  },
  {
    id: 's-3',
    name: 'Reaper’s Mark',
    branch: 'shadow',
    tier: 3,
    x: 85,
    y: 84,
    cost: 2,
    requires: ['s-2'],
    summary: 'Capstone of lethal precision and evasion.',
    effect: '+25% First-Strike Ambush Damage · -15% Covert Ops Cost',
  },
];

const BRANCH_COLOR: Record<SkillStoneNode['branch'], { label: string; color: string }> = {
  martial: { label: 'Martial Prowess', color: '#D6A14D' },
  craft: { label: 'Craft & Siege', color: '#6DA6C9' },
  arcane: { label: 'Supernatural Resonance', color: '#D46696' },
  shadow: { label: 'Shadow & Frontier', color: '#9D7FD9' },
};

export const AscendanciesMuralTab: React.FC<{
  onNotify: (msg: string) => void;
}> = ({ onNotify }) => {
  const [chamber, setChamber] = useState<MuralChamber>('stone');

  // Player's active Mortal Calling (left hall) & Supernatural Calling (right hall)
  const [activeMortalId, setActiveMortalId] = useState<string>(MORTAL_CALLINGS[0].id);
  const [inspectedMortalId, setInspectedMortalId] = useState<string>(MORTAL_CALLINGS[0].id);

  const [activeSuperId, setActiveSuperId] = useState<string>(ASCENDANCIES[0].id);
  const [inspectedSuperId, setInspectedSuperId] = useState<string | null>(null);
  const [selectedLookIdx, setSelectedLookIdx] = useState<number>(0);
  const [brokenImgIds, setBrokenImgIds] = useState<Record<string, boolean>>({});

  // Skill Tree Stone progression
  const TOTAL_SKILL_POINTS = 9;
  const [unlockedNodeIds, setUnlockedNodeIds] = useState<string[]>([
    'core-origin',
    'm-1',
    'a-1',
    's-1',
  ]);
  const [selectedNodeId, setSelectedNodeId] = useState<string>('core-origin');

  // Keyboard arrow navigation between the 3 mural chambers
  useEffect(() => {
    const onKeyDown = (e: KeyboardEvent) => {
      if (
        e.target instanceof HTMLInputElement ||
        e.target instanceof HTMLTextAreaElement ||
        e.target instanceof HTMLSelectElement
      ) {
        return;
      }
      if (e.key === 'ArrowLeft') {
        setChamber((prev) => (prev === 'supernatural' ? 'stone' : 'mortal'));
      } else if (e.key === 'ArrowRight') {
        setChamber((prev) => (prev === 'mortal' ? 'stone' : 'supernatural'));
      }
    };
    window.addEventListener('keydown', onKeyDown);
    return () => window.removeEventListener('keydown', onKeyDown);
  }, []);

  const spentPoints = useMemo(
    () =>
      SKILL_STONE_NODES.filter((n) => unlockedNodeIds.includes(n.id)).reduce(
        (sum, n) => sum + n.cost,
        0,
      ),
    [unlockedNodeIds],
  );
  const availablePoints = Math.max(0, TOTAL_SKILL_POINTS - spentPoints);

  const selectedNode =
    SKILL_STONE_NODES.find((n) => n.id === selectedNodeId) || SKILL_STONE_NODES[0];
  const activeMortal =
    MORTAL_CALLINGS.find((c) => c.id === activeMortalId) || MORTAL_CALLINGS[0];
  const inspectedMortal =
    MORTAL_CALLINGS.find((c) => c.id === inspectedMortalId) || MORTAL_CALLINGS[0];
  const activeSuper: AscendancyRecord =
    ASCENDANCIES.find((a) => a.id === activeSuperId) || ASCENDANCIES[0];
  const inspectedSuper: AscendancyRecord | null = inspectedSuperId
    ? ASCENDANCIES.find((a) => a.id === inspectedSuperId) || null
    : null;

  const canUnlockNode = (node: SkillStoneNode) => {
    if (unlockedNodeIds.includes(node.id)) return false;
    if (availablePoints < node.cost) return false;
    if (!node.requires || node.requires.length === 0) return true;
    return node.requires.every((req) => unlockedNodeIds.includes(req));
  };

  const handleToggleNode = (node: SkillStoneNode) => {
    setSelectedNodeId(node.id);
    if (node.id === 'core-origin') return;
    if (unlockedNodeIds.includes(node.id)) {
      // Only allow refunding if no other unlocked node depends on it
      const hasDependent = SKILL_STONE_NODES.some(
        (other) =>
          unlockedNodeIds.includes(other.id) &&
          other.requires?.includes(node.id),
      );
      if (hasDependent) {
        onNotify(`Refund outer tier nodes before unbinding ${node.name}`);
        return;
      }
      setUnlockedNodeIds((prev) => prev.filter((id) => id !== node.id));
      onNotify(`Refunded ${node.name} (+${node.cost} Skill ${node.cost === 1 ? 'Point' : 'Points'})`);
      return;
    }
    if (!canUnlockNode(node)) {
      const missingReq = node.requires?.some((r) => !unlockedNodeIds.includes(r));
      onNotify(
        missingReq
          ? `Unlock the preceding stone rune before ${node.name}`
          : `Requires ${node.cost} Skill Points`,
      );
      return;
    }
    setUnlockedNodeIds((prev) => [...prev, node.id]);
    onNotify(`Inscribed ${node.name} into the Ascendancy Stone`);
  };

  const handleResetStone = () => {
    setUnlockedNodeIds(['core-origin']);
    setSelectedNodeId('core-origin');
    onNotify('Ascendancy Stone runes cleared — all Skill Points refunded');
  };

  // Horizontal slide translation for the 3-chamber continuous mural
  const trackTransform =
    chamber === 'mortal'
      ? 'translate3d(0%, 0, 0)'
      : chamber === 'stone'
        ? 'translate3d(-33.333333%, 0, 0)'
        : 'translate3d(-66.666667%, 0, 0)';

  return (
    <div className="flex-1 flex flex-col min-h-0 bg-[#0B090E] text-[#EDE3EE] overflow-hidden select-none">
      {/* TOP SANCTUM NAVIGATION HEADER */}
      <div className="px-5 py-2.5 shrink-0 flex flex-wrap items-center justify-between gap-3 border-b border-[#2D2234] bg-[#120D16]">
        <div className="flex items-center gap-3 min-w-0">
          <Flame className="w-4 h-4 text-[#D46696] shrink-0" />
          <div className="min-w-0">
            <h2 className="font-[var(--font-display)] text-base font-semibold text-[#F8EEF7] leading-tight">
              Sanctum of Ascendancies &amp; Callings
            </h2>
            <div className="text-[11px] text-[#9F8DA8] flex flex-wrap items-center gap-1.5">
              <span>Mortal Class: <strong className="text-[#E6C27A]">{activeMortal.name}</strong></span>
              <span aria-hidden="true">·</span>
              <span>Supernatural: <strong style={{ color: activeSuper.accent }}>{activeSuper.name}</strong></span>
              <span aria-hidden="true">·</span>
              <span className="font-mono tabular-nums text-[#E8C66D]">{availablePoints} Skill Pts Unspent</span>
            </div>
          </div>
        </div>

        {/* 3-Chamber Mural Switcher */}
        <div className="flex items-center gap-1 p-1 rounded-lg bg-[#0A070D] border border-[#2C2034]">
          <button
            type="button"
            onClick={() => setChamber('mortal')}
            className={`px-3 py-1.5 text-xs font-semibold rounded-md flex items-center gap-1.5 whitespace-nowrap transition-colors ${
              chamber === 'mortal'
                ? 'bg-[#C4964C] text-[#141008]'
                : 'text-[#CBBCD0] hover:text-white hover:bg-white/5'
            }`}
          >
            <ChevronLeft className="w-3.5 h-3.5" />
            Hall of Mortal Callings
          </button>

          <button
            type="button"
            onClick={() => setChamber('stone')}
            className={`px-3.5 py-1.5 text-xs font-semibold rounded-md flex items-center gap-1.5 whitespace-nowrap transition-colors ${
              chamber === 'stone'
                ? 'bg-[#352541] text-[#FFF4FF] border border-[#C4964C]/60'
                : 'text-[#CBBCD0] hover:text-white hover:bg-white/5'
            }`}
          >
            <Sparkles className="w-3.5 h-3.5 text-[#E8C66D]" />
            Skill Tree Stone
          </button>

          <button
            type="button"
            onClick={() => setChamber('supernatural')}
            className={`px-3 py-1.5 text-xs font-semibold rounded-md flex items-center gap-1.5 whitespace-nowrap transition-colors ${
              chamber === 'supernatural'
                ? 'bg-[#8E3C62] text-[#FFF3FA]'
                : 'text-[#CBBCD0] hover:text-white hover:bg-white/5'
            }`}
          >
            Hall of Supernatural Callings
            <ChevronRight className="w-3.5 h-3.5" />
          </button>
        </div>
      </div>

      {/* CONTINUOUS 3-CHAMBER ANIMATED MURAL VIEWPORT */}
      <div className="flex-1 relative min-h-0 overflow-hidden">
        {/* Continuous Architectural Stone Mural Track (300% wide) */}
        <div
          className="h-full w-[300%] flex transition-transform duration-700"
          style={{
            transform: trackTransform,
            transitionTimingFunction: 'cubic-bezier(0.16, 1, 0.3, 1)',
          }}
        >
          {/* ================================================================
              LEFT CHAMBER: HALL OF MORTAL CALLINGS (CLASSES & MARTIAL PATHS)
             ================================================================ */}
          <section
            aria-label="Hall of Mortal Callings"
            className="w-1/3 h-full relative flex flex-col overflow-hidden"
            style={{
              background:
                'radial-gradient(ellipse at 35% 15%, rgba(196,150,76,0.16), transparent 58%), linear-gradient(180deg, #161214 0%, #0D0B0F 100%)',
            }}
          >
            {/* Carved Architectural Stone Relief Header */}
            <div className="px-6 pt-4 pb-2 flex items-center justify-between gap-4 shrink-0">
              <div>
                <div className="text-[11px] font-medium text-[#C9A468]">
                  West Wing · Mortal Disciplines &amp; Classes
                </div>
                <h3 className="font-[var(--font-display)] text-lg font-semibold text-[#F7EFE2]">
                  Hall of Mortal Callings ({MORTAL_CALLINGS.length})
                </h3>
              </div>

              <button
                type="button"
                onClick={() => setChamber('stone')}
                className="px-3.5 py-2 rounded-md border border-[#C4964C]/45 bg-[#1D1719]/90 hover:bg-[#2A2022] text-xs font-semibold text-[#F2D9A2] flex items-center gap-1.5 whitespace-nowrap shrink-0 transition-colors"
              >
                Return to Skill Tree Stone
                <ChevronRight className="w-4 h-4 text-[#C4964C]" />
              </button>
            </div>

            {/* Side-by-Side: 6 Carved Class Alcoves (Left 7 cols) + Active Class Relief Dossier (Right 5 cols) */}
            <div className="flex-1 min-h-0 px-6 pb-5 pt-2 grid grid-cols-1 lg:grid-cols-12 gap-4 overflow-y-auto">
              {/* 6 Stone Archway Alcoves */}
              <div className="lg:col-span-7 grid grid-cols-1 sm:grid-cols-2 xl:grid-cols-3 gap-3 content-start">
                {MORTAL_CALLINGS.map((mc) => {
                  const isActive = mc.id === activeMortal.id;
                  const isInspected = mc.id === inspectedMortal.id;
                  return (
                    <button
                      key={mc.id}
                      type="button"
                      onClick={() => setInspectedMortalId(mc.id)}
                      className={`group relative rounded-t-[44px] rounded-b-lg p-4 text-left border transition-all flex flex-col justify-between min-h-[188px] ${
                        isInspected
                          ? 'bg-[#211A1E] border-[#C4964C] shadow-lg'
                          : 'bg-[#151115]/90 border-[#2E252A] hover:border-[#6E563B]'
                      }`}
                    >
                      {/* Carved Arch Interior Accent */}
                      <div
                        className="absolute inset-x-3 top-2 h-14 rounded-t-[36px] pointer-events-none opacity-25"
                        style={{
                          background: `radial-gradient(ellipse at 50% 0%, ${mc.accent}, transparent 75%)`,
                        }}
                      />

                      <div className="relative flex flex-col items-center text-center pt-1">
                        <div
                          className="w-11 h-11 rounded-full border flex items-center justify-center text-xl mb-2"
                          style={{
                            borderColor: `${mc.accent}88`,
                            backgroundColor: `${mc.accent}1A`,
                            color: mc.accent,
                          }}
                        >
                          {mc.mark}
                        </div>
                        <div className="font-[var(--font-display)] text-sm font-semibold text-[#F7EFE2]">
                          {mc.name}
                        </div>
                        <div className="text-[11px] text-[#B5A59A] mt-0.5">{mc.archetype}</div>
                      </div>

                      <div className="relative pt-2.5 mt-3 border-t border-white/10 flex items-center justify-between text-[11px]">
                        <span className="truncate text-[#9E8E85]">{mc.mechanic}</span>
                        {isActive && (
                          <span className="font-semibold text-[#52C48A] shrink-0 ml-1.5 flex items-center gap-0.5">
                            <Check className="w-3 h-3" />
                            Sworn
                          </span>
                        )}
                      </div>
                    </button>
                  );
                })}
              </div>

              {/* Right Inspected Mortal Calling Shrine */}
              <div className="lg:col-span-5 rounded-lg border border-[#3A2E31] bg-[#161216]/95 p-4 flex flex-col justify-between gap-3">
                <div className="space-y-3">
                  <div className="flex items-start justify-between gap-3">
                    <div className="flex items-center gap-3">
                      <div
                        className="w-11 h-11 rounded-lg border flex items-center justify-center text-2xl shrink-0"
                        style={{
                          borderColor: `${inspectedMortal.accent}80`,
                          backgroundColor: `${inspectedMortal.accent}1E`,
                          color: inspectedMortal.accent,
                        }}
                      >
                        {inspectedMortal.mark}
                      </div>
                      <div>
                        <div className="text-[11px] text-[#C9A468] font-medium">
                          {inspectedMortal.archetype} · {inspectedMortal.mechanic}
                        </div>
                        <h4 className="font-[var(--font-display)] text-xl font-semibold text-[#F7EFE2]">
                          {inspectedMortal.name}
                        </h4>
                      </div>
                    </div>

                    <button
                      type="button"
                      disabled={activeMortal.id === inspectedMortal.id}
                      onClick={() => {
                        setActiveMortalId(inspectedMortal.id);
                        onNotify(`Bound Mortal Calling: ${inspectedMortal.name}`);
                      }}
                      className={`px-3 py-1.5 text-xs font-semibold rounded-md whitespace-nowrap shrink-0 transition-colors ${
                        activeMortal.id === inspectedMortal.id
                          ? 'bg-[#2E8555]/25 text-[#67D49A] border border-[#2E8555]/50 cursor-default'
                          : 'bg-[#C4964C] text-[#141008] hover:bg-[#D6AA5E]'
                      }`}
                    >
                      {activeMortal.id === inspectedMortal.id ? 'Active Class' : 'Swear Calling'}
                    </button>
                  </div>

                  <p className="text-xs text-[#CEC0B7] leading-relaxed">
                    {inspectedMortal.premise}
                  </p>

                  <div className="text-[11px] text-[#A89990]">
                    Preferred Arms:{' '}
                    <span className="text-[#EFE3D3] font-medium">
                      {inspectedMortal.weaponAffinity}
                    </span>
                  </div>

                  {/* 3 Class Build Disciplines */}
                  <div className="space-y-1.5 pt-2 border-t border-white/10">
                    <div className="text-[11px] font-semibold text-[#E8C66D] flex items-center gap-1.5">
                      <Swords className="w-3.5 h-3.5" />
                      Class Disciplines
                    </div>
                    <div className="grid grid-cols-1 gap-1.5">
                      {inspectedMortal.builds.map((b) => (
                        <div
                          key={b.name}
                          className="rounded-md bg-[#0E0B0F] border border-[#2B2227] px-3 py-2"
                        >
                          <div className="flex items-center justify-between text-xs">
                            <span className="font-semibold text-[#F5EAE0]">{b.name}</span>
                            <span style={{ color: inspectedMortal.accent }} className="text-[11px] font-medium">
                              {b.focus}
                            </span>
                          </div>
                          <p className="text-[11px] text-[#AA9B93] mt-0.5">{b.desc}</p>
                        </div>
                      ))}
                    </div>
                  </div>

                  {/* Class Milestones */}
                  <div className="space-y-1.5 pt-2 border-t border-white/10">
                    <div className="text-[11px] font-semibold text-[#C9A468] flex items-center gap-1.5">
                      <Shield className="w-3.5 h-3.5" />
                      Rank Milestones
                    </div>
                    <div className="space-y-1">
                      {inspectedMortal.milestones.map((m) => (
                        <div key={m.title} className="text-[11px] flex items-baseline gap-2">
                          <span className="font-mono font-bold text-[#C4964C] w-5 shrink-0">
                            {m.rank}.
                          </span>
                          <span className="font-semibold text-[#F0E4D8] shrink-0">{m.title}:</span>
                          <span className="text-[#AA9B93]">{m.effect}</span>
                        </div>
                      ))}
                    </div>
                  </div>
                </div>
              </div>
            </div>
          </section>

          {/* ================================================================
              CENTER CHAMBER: THE SKILL TREE STONE (CARVED MONOLITH SANCTUM)
             ================================================================ */}
          <section
            aria-label="Ascendancy Skill Tree Stone"
            className="w-1/3 h-full relative flex flex-col overflow-hidden"
            style={{
              background:
                'radial-gradient(ellipse at 50% 45%, rgba(196,150,76,0.14), rgba(134,59,91,0.08) 45%, #0B090E 80%)',
            }}
          >
            {/* Main Center Stage: Left Portal | Center Interactive Carved Stone | Right Portal + Inspector */}
            <div className="flex-1 min-h-0 px-5 py-4 grid grid-cols-1 xl:grid-cols-12 gap-4 items-stretch overflow-y-auto">
              {/* LEFT SIDE: ACTIVE CALLINGS & WEST HALL ARCHWAY */}
              <div className="xl:col-span-3 flex flex-col justify-between gap-3">
                {/* Active Mortal Calling Binding Card */}
                <div className="rounded-lg border border-[#3B2E28] bg-[#151114]/95 p-3.5 space-y-2.5">
                  <div className="text-[11px] font-medium text-[#C9A468]">
                    Bound Mortal Calling
                  </div>
                  <div className="flex items-center gap-2.5">
                    <div
                      className="w-10 h-10 rounded-md border flex items-center justify-center text-xl shrink-0"
                      style={{
                        borderColor: `${activeMortal.accent}80`,
                        backgroundColor: `${activeMortal.accent}1A`,
                        color: activeMortal.accent,
                      }}
                    >
                      {activeMortal.mark}
                    </div>
                    <div className="min-w-0">
                      <div className="font-[var(--font-display)] text-sm font-semibold text-[#F8EFE4] truncate">
                        {activeMortal.name}
                      </div>
                      <div className="text-[11px] text-[#A8988F] truncate">
                        {activeMortal.archetype}
                      </div>
                    </div>
                  </div>
                  <p className="text-[11px] text-[#BFB0A8] leading-snug">
                    {activeMortal.milestones[0].effect}
                  </p>
                  <button
                    type="button"
                    onClick={() => setChamber('mortal')}
                    className="w-full py-2 px-3 rounded-md border border-[#C4964C]/50 bg-[#211A16] hover:bg-[#2C221B] text-xs font-semibold text-[#F4D99E] flex items-center justify-between transition-colors"
                  >
                    <span className="flex items-center gap-1.5">
                      <ChevronLeft className="w-4 h-4 text-[#C4964C]" />
                      Walk West · Mortal Hall
                    </span>
                    <span className="font-mono text-[10px] text-[#C4964C]">6 Classes</span>
                  </button>
                </div>

                {/* Active Supernatural Calling Binding Card */}
                <div className="rounded-lg border border-[#3B2336] bg-[#160F18]/95 p-3.5 space-y-2.5">
                  <div className="text-[11px] font-medium text-[#D687B0]">
                    Bound Supernatural Calling
                  </div>
                  <div className="flex items-center gap-2.5">
                    <div
                      className="w-10 h-10 rounded-md border flex items-center justify-center text-xl shrink-0"
                      style={{
                        borderColor: `${activeSuper.accent}80`,
                        backgroundColor: `${activeSuper.accent}20`,
                        color: activeSuper.accent,
                      }}
                    >
                      {activeSuper.mark}
                    </div>
                    <div className="min-w-0">
                      <div className="font-[var(--font-display)] text-sm font-semibold text-[#F8EEF7] truncate">
                        {activeSuper.name}
                      </div>
                      <div className="text-[11px] text-[#A68FA9] truncate">
                        {activeSuper.role} · {activeSuper.mechanic}
                      </div>
                    </div>
                  </div>
                  <p className="text-[11px] text-[#C4B0C6] leading-snug line-clamp-2">
                    {activeSuper.premise}
                  </p>
                  <button
                    type="button"
                    onClick={() => setChamber('supernatural')}
                    className="w-full py-2 px-3 rounded-md border border-[#B5547E]/55 bg-[#241320] hover:bg-[#311A2C] text-xs font-semibold text-[#F9D6E9] flex items-center justify-between transition-colors"
                  >
                    <span>Walk East · Supernatural Hall</span>
                    <span className="flex items-center gap-1 font-mono text-[10px] text-[#E68BB6]">
                      8 Paths
                      <ChevronRight className="w-4 h-4" />
                    </span>
                  </button>
                </div>

                {/* Keyboard / Mural Navigation Hint */}
                <div className="rounded-lg border border-[#271E2E] bg-[#100C14]/80 px-3.5 py-2.5 text-[11px] text-[#9A89A3] space-y-1">
                  <div className="font-semibold text-[#DDD0E3]">Mural Navigation</div>
                  <p>
                    Use the archway buttons or <span className="font-mono text-[#E8C66D]">←</span> /{' '}
                    <span className="font-mono text-[#E8C66D]">→</span> keys to pan between Mortal Callings, this Skill Stone, and Supernatural Callings.
                  </p>
                </div>
              </div>

              {/* CENTER: INTERACTIVE CARVED SKILL TREE STONE MONOLITH */}
              <div className="xl:col-span-6 rounded-xl border border-[#3A2D42] bg-[#120E16]/95 relative flex flex-col overflow-hidden min-h-[420px]">
                <div className="px-4 py-2.5 border-b border-[#2A1F31] flex items-center justify-between gap-2 bg-[#16101B]/90">
                  <div className="flex items-center gap-2 text-xs">
                    <Sparkles className="w-4 h-4 text-[#E8C66D]" />
                    <span className="font-[var(--font-display)] font-semibold text-[#F8EEF7]">
                      The Ascendancy Skill Stone
                    </span>
                    <span className="text-[#8E7C96]" aria-hidden="true">·</span>
                    <span className="font-mono tabular-nums text-[#E8C66D]">
                      {availablePoints} / {TOTAL_SKILL_POINTS} pts available
                    </span>
                  </div>
                  <button
                    type="button"
                    onClick={handleResetStone}
                    className="px-2 py-1 rounded text-[11px] text-[#BCAAC4] hover:text-white hover:bg-white/5 flex items-center gap-1 transition-colors"
                  >
                    <RotateCcw className="w-3 h-3" />
                    Reset Stone
                  </button>
                </div>

                {/* Interactive SVG Carved Monolith & Rune Constellation */}
                <div className="flex-1 relative flex items-center justify-center p-3">
                  {/* Left & Right Quick Mural Pan Arrows anchored to the Stone Chamber walls */}
                  <button
                    type="button"
                    onClick={() => setChamber('mortal')}
                    title="Pan Left to Hall of Mortal Callings"
                    className="absolute left-2.5 top-1/2 -translate-y-1/2 z-10 w-9 h-20 rounded-md border border-[#C4964C]/40 bg-[#141016]/85 hover:bg-[#261D17] hover:border-[#C4964C] text-[#E6C27A] flex flex-col items-center justify-center gap-1 transition-colors"
                  >
                    <ChevronLeft className="w-5 h-5" />
                    <span className="text-[9px] font-semibold writing-mode-vertical">Mortal</span>
                  </button>

                  <button
                    type="button"
                    onClick={() => setChamber('supernatural')}
                    title="Pan Right to Hall of Supernatural Callings"
                    className="absolute right-2.5 top-1/2 -translate-y-1/2 z-10 w-9 h-20 rounded-md border border-[#B5547E]/45 bg-[#141016]/85 hover:bg-[#291522] hover:border-[#D46696] text-[#F2A6C9] flex flex-col items-center justify-center gap-1 transition-colors"
                  >
                    <ChevronRight className="w-5 h-5" />
                    <span className="text-[9px] font-semibold">Arcane</span>
                  </button>

                  <svg
                    viewBox="0 0 100 100"
                    className="w-full h-full max-h-[450px] max-w-[490px]"
                    role="img"
                    aria-label="Interactive Ascendancy Skill Tree Stone"
                  >
                    <defs>
                      <linearGradient id="monolithStone" x1="0%" y1="0%" x2="0%" y2="100%">
                        <stop offset="0%" stopColor="#26202C" />
                        <stop offset="50%" stopColor="#1B1621" />
                        <stop offset="100%" stopColor="#120E17" />
                      </linearGradient>
                      <radialGradient id="stoneAura" cx="50%" cy="50%" r="50%">
                        <stop offset="0%" stopColor="#C4964C" stopOpacity="0.22" />
                        <stop offset="55%" stopColor="#8E3C62" stopOpacity="0.08" />
                        <stop offset="100%" stopColor="#0B090E" stopOpacity="0" />
                      </radialGradient>
                    </defs>

                    {/* Background Ambient Aura */}
                    <circle cx="50" cy="50" r="48" fill="url(#stoneAura)" />

                    {/* Carved Standing Stone Monolith Silhouette */}
                    <path
                      d="M 24 94 L 16 74 L 14 26 L 34 7 L 66 7 L 86 26 L 84 74 L 76 94 Z"
                      fill="url(#monolithStone)"
                      stroke="#463852"
                      strokeWidth="0.9"
                    />
                    <path
                      d="M 28 90 L 21 72 L 19 29 L 36 12 L 64 12 L 81 29 L 79 72 L 72 90 Z"
                      fill="none"
                      stroke="#34283D"
                      strokeWidth="0.45"
                      strokeDasharray="1.8 1.4"
                    />

                    {/* Engraved Concentric Astrolabe Rings */}
                    <circle cx="50" cy="50" r="17" fill="none" stroke="#362A40" strokeWidth="0.4" />
                    <circle cx="50" cy="50" r="32" fill="none" stroke="#2D2236" strokeWidth="0.35" strokeDasharray="1.2 1.8" />

                    {/* Branch Labels Carved Into Corners of the Stone */}
                    <text x="23" y="10" textAnchor="middle" fill="#D6A14D" fontSize="2.4" fontWeight="600" opacity="0.85">
                      MARTIAL
                    </text>
                    <text x="77" y="10" textAnchor="middle" fill="#D46696" fontSize="2.4" fontWeight="600" opacity="0.85">
                      SUPERNATURAL
                    </text>
                    <text x="23" y="96.5" textAnchor="middle" fill="#6DA6C9" fontSize="2.4" fontWeight="600" opacity="0.85">
                      CRAFT &amp; SIEGE
                    </text>
                    <text x="77" y="96.5" textAnchor="middle" fill="#9D7FD9" fontSize="2.4" fontWeight="600" opacity="0.85">
                      SHADOW
                    </text>

                    {/* Rune Connection Lines */}
                    {SKILL_STONE_NODES.map((node) =>
                      (node.requires || []).map((reqId) => {
                        const parent = SKILL_STONE_NODES.find((p) => p.id === reqId);
                        if (!parent) return null;
                        const bothUnlocked =
                          unlockedNodeIds.includes(node.id) && unlockedNodeIds.includes(parent.id);
                        const branchCol = BRANCH_COLOR[node.branch].color;
                        return (
                          <line
                            key={`${reqId}-${node.id}`}
                            x1={parent.x}
                            y1={parent.y}
                            x2={node.x}
                            y2={node.y}
                            stroke={bothUnlocked ? branchCol : '#3B2E45'}
                            strokeWidth={bothUnlocked ? '1.05' : '0.6'}
                            strokeOpacity={bothUnlocked ? '0.95' : '0.65'}
                          />
                        );
                      }),
                    )}

                    {/* Interactive Skill Nodes */}
                    {SKILL_STONE_NODES.map((node) => {
                      const unlocked = unlockedNodeIds.includes(node.id);
                      const available = canUnlockNode(node);
                      const selected = selectedNode.id === node.id;
                      const branchCol =
                        node.tier === 0 ? '#E8C66D' : BRANCH_COLOR[node.branch].color;
                      const radius = node.tier === 0 ? 5.6 : node.tier === 3 ? 4.3 : 3.6;

                      return (
                        <g
                          key={node.id}
                          transform={`translate(${node.x}, ${node.y})`}
                          onClick={() => handleToggleNode(node)}
                          onMouseEnter={() => setSelectedNodeId(node.id)}
                          className="cursor-pointer"
                        >
                          {selected && (
                            <circle
                              r={radius + 2.1}
                              fill="none"
                              stroke="#F7EFE0"
                              strokeWidth="0.55"
                              strokeDasharray="1.4 0.9"
                            />
                          )}
                          {available && !unlocked && (
                            <circle
                              r={radius + 1.4}
                              fill="none"
                              stroke={branchCol}
                              strokeWidth="0.5"
                              strokeOpacity="0.7"
                            />
                          )}
                          <circle
                            r={radius}
                            fill={unlocked ? branchCol : '#17121D'}
                            stroke={unlocked ? '#FFF7E8' : available ? branchCol : '#4B3C57'}
                            strokeWidth={unlocked ? '0.7' : '0.55'}
                          />
                          {node.tier === 0 ? (
                            <text
                              y="1.6"
                              textAnchor="middle"
                              fill="#140E16"
                              fontSize="4.2"
                              fontWeight="700"
                            >
                              ✦
                            </text>
                          ) : (
                            <text
                              y="1.15"
                              textAnchor="middle"
                              fill={unlocked ? '#140E16' : available ? branchCol : '#7A6985'}
                              fontSize="2.7"
                              fontWeight="700"
                            >
                              {unlocked ? '✓' : node.cost}
                            </text>
                          )}
                          <text
                            y={radius + 3.5}
                            textAnchor="middle"
                            fill={unlocked || selected ? '#F8EEF7' : '#9B89A6'}
                            fontSize="2.35"
                            fontWeight={unlocked || selected ? '700' : '500'}
                          >
                            {node.name}
                          </text>
                        </g>
                      );
                    })}
                  </svg>
                </div>
              </div>

              {/* RIGHT SIDE: SELECTED RUNE INSPECTOR & ACTIVE BONUSES */}
              <div className="xl:col-span-3 flex flex-col justify-between gap-3">
                {/* Selected Stone Node Inspector */}
                <div className="rounded-lg border border-[#352740] bg-[#16101B]/95 p-4 space-y-3">
                  <div>
                    <div
                      className="text-[11px] font-semibold"
                      style={{
                        color:
                          selectedNode.tier === 0
                            ? '#E8C66D'
                            : BRANCH_COLOR[selectedNode.branch].color,
                      }}
                    >
                      {selectedNode.tier === 0
                        ? 'Monolith Keystone'
                        : `${BRANCH_COLOR[selectedNode.branch].label} · Tier ${selectedNode.tier}`}
                    </div>
                    <h4 className="font-[var(--font-display)] text-lg font-semibold text-[#F8EEF7] mt-0.5">
                      {selectedNode.name}
                    </h4>
                    <p className="text-xs text-[#C1AFC6] mt-1">{selectedNode.summary}</p>
                  </div>

                  <div className="rounded-md bg-[#0E0A12] border border-[#2B1F34] p-3">
                    <div className="text-[10px] font-semibold text-[#A490AE]">Inscribed Effect</div>
                    <div className="text-xs font-medium text-[#67D49A] mt-0.5">
                      {selectedNode.effect}
                    </div>
                  </div>

                  {selectedNode.tier > 0 && (
                    <button
                      type="button"
                      onClick={() => handleToggleNode(selectedNode)}
                      className={`w-full py-2 px-3 rounded-md text-xs font-semibold transition-colors ${
                        unlockedNodeIds.includes(selectedNode.id)
                          ? 'bg-[#291C32] text-[#E6D6EB] border border-[#4D375C] hover:bg-[#362442]'
                          : canUnlockNode(selectedNode)
                            ? 'bg-[#C4964C] text-[#141008] hover:bg-[#D6AA5E]'
                            : 'bg-[#1D1623] text-[#7D6C87] cursor-not-allowed'
                      }`}
                    >
                      {unlockedNodeIds.includes(selectedNode.id)
                        ? `Unbind Rune (+${selectedNode.cost} pt)`
                        : `Inscribe Rune (${selectedNode.cost} ${selectedNode.cost === 1 ? 'pt' : 'pts'})`}
                    </button>
                  )}
                </div>

                {/* Active Inscribed Runes Ledger */}
                <div className="flex-1 rounded-lg border border-[#2C2035] bg-[#130E18]/90 p-3.5 space-y-2 overflow-y-auto">
                  <div className="flex items-center justify-between text-xs">
                    <span className="font-semibold text-[#EFE2F2] flex items-center gap-1.5">
                      <Hammer className="w-3.5 h-3.5 text-[#C4964C]" />
                      Active Stone Bonuses
                    </span>
                    <span className="font-mono text-[11px] text-[#E8C66D]">
                      {unlockedNodeIds.length - 1} Active
                    </span>
                  </div>
                  <div className="space-y-1.5">
                    {SKILL_STONE_NODES.filter(
                      (n) => n.tier > 0 && unlockedNodeIds.includes(n.id),
                    ).map((n) => (
                      <button
                        key={n.id}
                        type="button"
                        onClick={() => setSelectedNodeId(n.id)}
                        className="w-full text-left rounded bg-[#0D0911] border border-[#251B2E] hover:border-[#C4964C]/60 px-2.5 py-1.5 transition-colors"
                      >
                        <div className="text-[11px] font-semibold text-[#F4E8F5]">{n.name}</div>
                        <div className="text-[10px] text-[#9E8BA6]">{n.effect}</div>
                      </button>
                    ))}
                  </div>
                </div>
              </div>
            </div>
          </section>

          {/* ================================================================
              RIGHT CHAMBER: HALL OF SUPERNATURAL CALLINGS (ALL 8 ASCENDANCIES)
             ================================================================ */}
          <section
            aria-label="Hall of Supernatural Callings"
            className="w-1/3 h-full relative flex flex-col overflow-hidden"
            style={{
              background:
                'radial-gradient(ellipse at 65% 15%, rgba(181,84,126,0.18), transparent 58%), linear-gradient(180deg, #160D17 0%, #0B070E 100%)',
            }}
          >
            {/* Header with Return West to Skill Tree Stone */}
            <div className="px-6 pt-4 pb-2 flex items-center justify-between gap-4 shrink-0">
              <button
                type="button"
                onClick={() => setChamber('stone')}
                className="px-3.5 py-2 rounded-md border border-[#B5547E]/50 bg-[#1F121D]/90 hover:bg-[#2E1A2A] text-xs font-semibold text-[#F6CDE0] flex items-center gap-1.5 whitespace-nowrap shrink-0 transition-colors"
              >
                <ChevronLeft className="w-4 h-4 text-[#D687B0]" />
                Return to Skill Tree Stone
              </button>

              <div className="text-right">
                <div className="text-[11px] font-medium text-[#D687B0]">
                  East Wing · Supernatural Transformations
                </div>
                <h3 className="font-[var(--font-display)] text-lg font-semibold text-[#F8EEF7]">
                  Hall of Supernatural Callings ({ASCENDANCIES.length})
                </h3>
              </div>
            </div>

            {/* 8 Illuminated Fresco Alcoves (or Expanded Shrine Overlay when one is opened) */}
            <div className="flex-1 min-h-0 px-6 pb-5 pt-2 overflow-y-auto">
              {!inspectedSuper ? (
                <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-3.5">
                  {ASCENDANCIES.map((asc) => {
                    const isAwakened = asc.id === activeSuper.id;
                    const imgFailed = brokenImgIds[asc.id];
                    return (
                      <button
                        key={asc.id}
                        type="button"
                        onClick={() => {
                          setInspectedSuperId(asc.id);
                          setSelectedLookIdx(0);
                        }}
                        className={`group rounded-t-[48px] rounded-b-lg overflow-hidden border text-left transition-all flex flex-col ${
                          isAwakened
                            ? 'border-[#E8C66D] bg-[#211322] shadow-lg'
                            : 'border-[#332238] bg-[#140E17] hover:border-[#9E5278]'
                        }`}
                      >
                        {/* Fresco Portrait Arch */}
                        <div className="relative h-36 w-full overflow-hidden bg-[#1A111F]">
                          {!imgFailed ? (
                            <img
                              src={asc.img}
                              alt={asc.name}
                              referrerPolicy="no-referrer"
                              onError={() =>
                                setBrokenImgIds((prev) => ({ ...prev, [asc.id]: true }))
                              }
                              className="w-full h-full object-cover group-hover:scale-105 transition-transform duration-500"
                            />
                          ) : (
                            <div
                              className="w-full h-full flex items-center justify-center text-4xl"
                              style={{
                                background: `radial-gradient(circle at 50% 45%, ${asc.accent}35, #120B16 80%)`,
                                color: asc.accent,
                              }}
                            >
                              {asc.mark}
                            </div>
                          )}
                          <div className="absolute inset-0 bg-gradient-to-t from-[#140E17] via-transparent to-black/25" />
                          <span
                            className="absolute top-3 left-3 w-7 h-7 rounded-full bg-black/65 border border-white/15 flex items-center justify-center text-sm"
                            style={{ color: asc.accent }}
                          >
                            {asc.mark}
                          </span>
                          {isAwakened && (
                            <span className="absolute top-3 right-3 text-[10px] font-semibold px-2 py-0.5 rounded bg-[#C4964C] text-[#141008]">
                              Bound
                            </span>
                          )}
                        </div>

                        {/* Alcove Plinth Info */}
                        <div className="p-3.5 flex-1 flex flex-col justify-between gap-2">
                          <div>
                            <div className="font-[var(--font-display)] text-sm font-semibold text-[#F8EEF7] flex items-center justify-between gap-1">
                              <span>{asc.name}</span>
                              <span className="text-[11px] font-sans font-normal" style={{ color: asc.accent }}>
                                {asc.role}
                              </span>
                            </div>
                            <p className="text-[11px] text-[#B39EB8] mt-1 line-clamp-2 leading-snug">
                              {asc.premise}
                            </p>
                          </div>
                          <div className="pt-2 border-t border-white/10 flex items-center justify-between text-[10px] text-[#9E88A4]">
                            <span className="truncate">{asc.mechanic}</span>
                            <span className="font-semibold text-[#E8C66D] shrink-0">Inspect →</span>
                          </div>
                        </div>
                      </button>
                    );
                  })}
                </div>
              ) : (
                /* EXPANDED SUPERNATURAL CALLING SHRINE (BUILDS, QUESTLINE & MANTLES SIDE BY SIDE) */
                <div className="space-y-3.5 max-w-6xl mx-auto">
                  {/* Top Hero Bar */}
                  <div className="rounded-lg border border-[#3B2842] bg-[#17101C] p-4 flex flex-wrap items-center justify-between gap-4">
                    <div className="flex items-center gap-3.5 min-w-0">
                      <div className="w-16 h-16 rounded-lg overflow-hidden border border-[#4A3352] shrink-0 bg-[#110B14] flex items-center justify-center">
                        {!brokenImgIds[inspectedSuper.id] ? (
                          <img
                            src={inspectedSuper.img}
                            alt={inspectedSuper.name}
                            referrerPolicy="no-referrer"
                            onError={() =>
                              setBrokenImgIds((prev) => ({ ...prev, [inspectedSuper.id]: true }))
                            }
                            className="w-full h-full object-cover"
                          />
                        ) : (
                          <span className="text-2xl" style={{ color: inspectedSuper.accent }}>
                            {inspectedSuper.mark}
                          </span>
                        )}
                      </div>
                      <div className="min-w-0">
                        <div className="text-[11px] text-[#C5A57E] flex flex-wrap items-center gap-1.5">
                          <span>{inspectedSuper.role}</span>
                          <span aria-hidden="true">·</span>
                          <span>{inspectedSuper.mechanic}</span>
                          {inspectedSuper.moduleHint && (
                            <>
                              <span aria-hidden="true">·</span>
                              <span className="font-mono text-[#B89FBE]">{inspectedSuper.moduleHint}</span>
                            </>
                          )}
                        </div>
                        <h4 className="font-[var(--font-display)] text-2xl font-semibold text-[#F8EEF7] flex items-center gap-2">
                          <span style={{ color: inspectedSuper.accent }}>{inspectedSuper.mark}</span>
                          {inspectedSuper.name}
                        </h4>
                        <p className="text-xs text-[#C7B3C9] mt-0.5 max-w-2xl">
                          {inspectedSuper.premise}
                        </p>
                      </div>
                    </div>

                    <div className="flex items-center gap-2 shrink-0">
                      <button
                        type="button"
                        onClick={() => setInspectedSuperId(null)}
                        className="px-3 py-1.5 text-xs rounded-md border border-[#3E2C46] bg-[#201627] hover:bg-[#2C1E35] text-[#DDD0E2] flex items-center gap-1.5"
                      >
                        <X className="w-3.5 h-3.5" />
                        All 8 Alcoves
                      </button>
                      <button
                        type="button"
                        disabled={activeSuper.id === inspectedSuper.id}
                        onClick={() => {
                          setActiveSuperId(inspectedSuper.id);
                          onNotify(`Awakened Supernatural Calling: ${inspectedSuper.name}`);
                        }}
                        className="px-3.5 py-1.5 text-xs font-semibold rounded-md text-white transition-colors disabled:opacity-65"
                        style={{ backgroundColor: inspectedSuper.accent }}
                      >
                        {activeSuper.id === inspectedSuper.id
                          ? 'Bound Calling'
                          : `Awaken ${inspectedSuper.name}`}
                      </button>
                    </div>
                  </div>

                  {/* 3-Column Above-the-Fold Grid: Build Paths | Questline | Unlockable Mantles */}
                  <div className="grid grid-cols-1 lg:grid-cols-12 gap-3.5">
                    {/* Build Paths */}
                    <div className="lg:col-span-4 rounded-lg border border-[#302136] bg-[#140E18] p-4 space-y-2.5">
                      <div className="text-xs font-semibold text-[#F8EEF7] flex items-center gap-1.5">
                        <Swords className="w-3.5 h-3.5" style={{ color: inspectedSuper.accent }} />
                        Build Paths &amp; Disciplines
                      </div>
                      <div className="space-y-2">
                        {inspectedSuper.builds.map((b) => (
                          <div
                            key={b.name}
                            className="rounded-md bg-[#0E0911] border border-[#271C2D] p-3"
                          >
                            <div className="flex items-center justify-between gap-2 text-xs">
                              <span className="font-semibold text-[#F6ECF5]">{b.name}</span>
                              <span className="text-[11px] font-medium" style={{ color: inspectedSuper.accent }}>
                                {b.focus}
                              </span>
                            </div>
                            <p className="text-[11px] text-[#B5A0B8] mt-1 leading-snug">{b.desc}</p>
                          </div>
                        ))}
                      </div>
                    </div>

                    {/* Questline */}
                    <div className="lg:col-span-4 rounded-lg border border-[#302136] bg-[#140E18] p-4 space-y-2.5">
                      <div className="text-xs font-semibold text-[#F8EEF7] flex items-center gap-1.5">
                        <Compass className="w-3.5 h-3.5 text-[#E8C66D]" />
                        Ascendancy Questline
                      </div>
                      <div className="space-y-2">
                        {inspectedSuper.quests.map((q, idx) => (
                          <div
                            key={q.title}
                            className="rounded-md bg-[#0E0911] border border-[#271C2D] p-3 flex items-start gap-2.5"
                          >
                            <span
                              className="w-5 h-5 rounded-full flex items-center justify-center text-[10px] font-mono font-bold shrink-0 mt-0.5"
                              style={{
                                backgroundColor: `${inspectedSuper.accent}24`,
                                color: inspectedSuper.accent,
                              }}
                            >
                              {idx + 1}
                            </span>
                            <div className="min-w-0 flex-1">
                              <div className="text-xs font-semibold text-[#F6ECF5]">{q.title}</div>
                              <p className="text-[11px] text-[#B5A0B8] mt-0.5 leading-snug">{q.objective}</p>
                              <div className="text-[10px] text-[#E8C66D] mt-1 font-medium">
                                Reward: {q.reward}
                              </div>
                            </div>
                          </div>
                        ))}
                      </div>
                    </div>

                    {/* Unlockable Mantles */}
                    <div className="lg:col-span-4 rounded-lg border border-[#302136] bg-[#140E18] p-4 space-y-2.5">
                      <div className="text-xs font-semibold text-[#F8EEF7] flex items-center gap-1.5">
                        <Palette className="w-3.5 h-3.5 text-[#D18AB2]" />
                        Unlockable Mantles &amp; Looks
                      </div>
                      <div className="space-y-2">
                        {inspectedSuper.looks.map((look, idx) => {
                          const chosen = idx === selectedLookIdx;
                          return (
                            <button
                              key={look.name}
                              type="button"
                              onClick={() => setSelectedLookIdx(idx)}
                              className={`w-full text-left rounded-md p-3 border transition-colors flex items-center gap-3 ${
                                chosen
                                  ? 'bg-[#211527] border-[#C4964C]/75'
                                  : 'bg-[#0E0911] border-[#271C2D] hover:border-[#4D3656]'
                              }`}
                            >
                              <div
                                className="w-9 h-9 rounded-md border border-white/20 flex items-center justify-center text-sm shrink-0"
                                style={{ backgroundColor: look.swatch, color: '#140E16' }}
                              >
                                {look.mark}
                              </div>
                              <div className="min-w-0">
                                <div className="text-xs font-semibold text-[#F6ECF5]">{look.name}</div>
                                <div className="text-[11px] text-[#B5A0B8] mt-0.5">{look.desc}</div>
                              </div>
                            </button>
                          );
                        })}
                      </div>
                    </div>
                  </div>
                </div>
              )}
            </div>
          </section>
        </div>
      </div>
    </div>
  );
};
