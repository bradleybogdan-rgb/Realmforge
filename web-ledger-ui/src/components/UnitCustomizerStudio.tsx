import React, { useMemo, useState } from 'react';
import {
  ArrowLeft,
  Check,
  Copy,
  Minus,
  Plus,
  Shield,
  Sparkles,
  Swords,
  Trash2,
  Users,
} from 'lucide-react';
import {
  computeGarrisonMetrics,
  computeRegimentMetrics,
  findGear,
  REGIMENT_CLASS_CAPS,
  UNIT_ARMORS,
  UNIT_HELMETS,
  UNIT_MOUNTS,
  UNIT_OFFHANDS,
  UNIT_WEAPONS,
  type GearSourceMod,
} from '../data/unitGearCatalog';
import type {
  DoctrineTemplate,
  GarrisonTemplate,
  HoldHeraldry,
  HoldingRecord,
  RegimentRecord,
  TroopFormationClass,
  UnitSlotLoadout,
} from '../types/ledger';
import { HeraldryShield } from './ledger/HeraldryShield';

export interface UnitCustomizerStudioProps {
  initialMode: 'regiment' | 'garrison';
  initialTemplateId?: string;
  targetHold?: HoldingRecord | null;
  targetRegiment?: RegimentRecord | null;
  kingdomName: string;
  kingdomHeraldry: HoldHeraldry;
  holdings: HoldingRecord[];
  regimentTemplates: DoctrineTemplate[];
  garrisonTemplates: GarrisonTemplate[];
  onSaveRegimentTemplate: (template: DoctrineTemplate, refitRegimentId?: string) => void;
  onDeleteRegimentTemplate: (templateId: string) => void;
  onSaveGarrisonTemplate: (template: GarrisonTemplate, assignHoldId?: string) => void;
  onDeleteGarrisonTemplate: (templateId: string) => void;
  onClose: () => void;
}

const TROOP_CLASSES: TroopFormationClass[] = [
  'PIKE',
  'SHIELD',
  'INFANTRY',
  'ARCHER',
  'GUNNER',
  'CAVALRY',
  'ARTILLERY',
];

const SoldierLoadoutPreview: React.FC<{
  slot: UnitSlotLoadout;
  heraldry: HoldHeraldry;
  isGarrison: boolean;
}> = ({ slot, heraldry, isGarrison }) => {
  const weapon = findGear(UNIT_WEAPONS, slot.weapon);
  const offhand = findGear(UNIT_OFFHANDS, slot.offhand);
  const armor = findGear(UNIT_ARMORS, slot.armor);
  const helmet = findGear(UNIT_HELMETS, slot.helmet);
  const mount = findGear(UNIT_MOUNTS, slot.mount);
  const isMounted = !isGarrison && mount.visualKind !== 'foot';

  return (
    <div className="relative rounded-lg border border-[#2A3646] bg-gradient-to-b from-[#16202C] to-[#0E151D] p-4 flex flex-col items-center justify-center overflow-hidden">
      <div className="absolute top-2.5 left-3 text-[10px] uppercase tracking-widest font-semibold text-[#C89B54]">
        {isGarrison ? 'Watch Unit Preview' : 'Unit Loadout Preview'}
      </div>
      {isMounted && (
        <div className="absolute top-2.5 right-3 text-[10px] font-mono px-1.5 py-0.5 rounded bg-[#C89B54]/15 text-[#E5C27A] border border-[#C89B54]/30">
          {mount.name}
        </div>
      )}

      <svg width="168" height="178" viewBox="0 0 168 178" className="mt-3 drop-shadow-[0_6px_12px_rgba(0,0,0,0.45)]">
        {/* Ground / Wall shadow */}
        <ellipse cx="84" cy="162" rx="48" ry="8" fill="rgba(0,0,0,0.45)" />

        {/* Mount silhouette behind rider if mounted */}
        {isMounted && (
          <g opacity="0.92">
            <path
              d="M 40 124 Q 52 104, 88 106 L 116 94 L 130 82 L 136 92 L 122 114 L 124 156 H 114 L 111 130 H 62 L 58 156 H 48 L 50 128 Z"
              fill={mount.color}
              stroke="#221912"
              strokeWidth="1.8"
            />
            {mount.visualKind === 'destrier' && (
              <path
                d="M 54 108 H 114 L 110 128 H 58 Z"
                fill={heraldry.primary}
                stroke="#D4AF6A"
                strokeWidth="1.2"
              />
            )}
          </g>
        )}

        {/* Legs / Greaves */}
        <g transform={isMounted ? 'translate(0, -14)' : ''}>
          <rect x="70" y="114" width="11" height="40" rx="3" fill={armor.color} stroke="#1B222C" strokeWidth="1.5" />
          <rect x="87" y="114" width="11" height="40" rx="3" fill={armor.color} stroke="#1B222C" strokeWidth="1.5" />
          <rect x="68" y="148" width="14" height="8" rx="2" fill="#2A241E" />
          <rect x="86" y="148" width="14" height="8" rx="2" fill="#2A241E" />

          {/* Torso Armor + Kingdom Heraldic Tabard */}
          <path
            d="M 62 66 L 106 66 L 102 118 L 66 118 Z"
            fill={armor.color}
            stroke="#1B222C"
            strokeWidth="1.8"
            strokeLinejoin="round"
          />
          {/* Heraldic surcoat stripe */}
          <path d="M 73 70 H 95 L 93 116 H 75 Z" fill={heraldry.primary} opacity="0.9" />
          <path d="M 84 70 H 95 L 93 116 H 84 Z" fill={heraldry.secondary} opacity="0.85" />
          <rect x="65" y="106" width="38" height="5" fill="#3B2B1E" stroke="#C89B54" strokeWidth="0.9" />

          {/* Pauldrons for medium/heavy armor */}
          {(armor.visualKind === 'brigandine' || armor.visualKind === 'half_plate' || armor.visualKind === 'full_plate') && (
            <>
              <ellipse cx="60" cy="74" rx="10" ry="8" fill={armor.color} stroke="#1B222C" strokeWidth="1.5" />
              <ellipse cx="108" cy="74" rx="10" ry="8" fill={armor.color} stroke="#1B222C" strokeWidth="1.5" />
            </>
          )}

          {/* Arms */}
          <rect x="52" y="74" width="11" height="34" rx="4" fill={armor.color} stroke="#1B222C" strokeWidth="1.5" />
          <rect x="105" y="74" width="11" height="34" rx="4" fill={armor.color} stroke="#1B222C" strokeWidth="1.5" />

          {/* Head + Helmet */}
          <circle cx="84" cy="48" r="14" fill="#D5B392" stroke="#221C16" strokeWidth="1.4" />
          {helmet.visualKind === 'hood' && (
            <path d="M 68 50 C 68 32, 100 32, 100 50 L 96 60 H 72 Z" fill={helmet.color} stroke="#1B222C" strokeWidth="1.5" />
          )}
          {helmet.visualKind === 'kettle' && (
            <>
              <path d="M 69 44 C 70 30, 98 30, 99 44 Z" fill={helmet.color} stroke="#1B222C" strokeWidth="1.5" />
              <ellipse cx="84" cy="44" rx="22" ry="4" fill={helmet.color} stroke="#1B222C" strokeWidth="1.4" />
            </>
          )}
          {(helmet.visualKind === 'sallet' || helmet.visualKind === 'barbute') && (
            <path d="M 69 52 C 69 31, 99 31, 99 52 L 94 59 H 87 V 49 H 81 V 59 H 74 Z" fill={helmet.color} stroke="#1B222C" strokeWidth="1.5" />
          )}
          {helmet.visualKind === 'great_helm' && (
            <g>
              <rect x="70" y="33" width="28" height="28" rx="4" fill={helmet.color} stroke="#1B222C" strokeWidth="1.6" />
              <line x1="74" y1="45" x2="94" y2="45" stroke="#11161C" strokeWidth="2.5" />
              <line x1="84" y1="39" x2="84" y2="56" stroke="#D4AF6A" strokeWidth="1.6" />
            </g>
          )}
          {helmet.visualKind === 'burgonet' && (
            <g>
              <path d="M 70 50 C 70 32, 98 32, 98 50 L 93 56 H 75 Z" fill={helmet.color} stroke="#1B222C" strokeWidth="1.5" />
              <path d="M 84 32 C 92 18, 106 20, 108 34 C 98 31, 91 33, 84 32 Z" fill={heraldry.primary} stroke="#E8C268" strokeWidth="1" />
            </g>
          )}

          {/* MAIN HAND WEAPON */}
          {(weapon.visualKind === 'pike' || weapon.visualKind === 'halberd' || weapon.visualKind === 'lance') && (
            <g>
              <line x1="46" y1="15" x2="54" y2="152" stroke="#6E4E32" strokeWidth="3.2" strokeLinecap="round" />
              {weapon.visualKind === 'pike' && <polygon points="46,8 41,24 51,24" fill={weapon.color} stroke="#1B222C" strokeWidth="1" />}
              {weapon.visualKind === 'halberd' && (
                <path d="M 46 8 L 41 24 H 51 Z M 46 22 C 34 23, 33 37, 47 38 Z M 48 25 L 58 29 L 48 33 Z" fill={weapon.color} stroke="#1B222C" strokeWidth="1" />
              )}
              {weapon.visualKind === 'lance' && <polygon points="45,6 39,40 53,40" fill={heraldry.secondary} stroke="#D4AF6A" strokeWidth="1.1" />}
            </g>
          )}

          {(weapon.visualKind === 'arming_sword' || weapon.visualKind === 'greatsword') && (
            <g>
              <line
                x1="54"
                y1="98"
                x2={weapon.visualKind === 'greatsword' ? '26' : '34'}
                y2={weapon.visualKind === 'greatsword' ? '24' : '46'}
                stroke={weapon.color}
                strokeWidth={weapon.visualKind === 'greatsword' ? '5' : '3.8'}
                strokeLinecap="round"
              />
              <line x1="44" y1="90" x2="62" y2="83" stroke="#D4AF6A" strokeWidth="3" strokeLinecap="round" />
            </g>
          )}

          {(weapon.visualKind === 'battleaxe' || weapon.visualKind === 'warhammer') && (
            <g>
              <line x1="54" y1="102" x2="34" y2="42" stroke="#6E4E32" strokeWidth="3.2" />
              {weapon.visualKind === 'battleaxe' ? (
                <path d="M 35 44 C 22 40, 20 60, 38 62 Z" fill={weapon.color} stroke="#1B222C" strokeWidth="1.1" />
              ) : (
                <rect x="24" y="42" width="18" height="8" rx="1.5" fill={weapon.color} stroke="#1B222C" strokeWidth="1.1" transform="rotate(-18 33 46)" />
              )}
            </g>
          )}

          {weapon.visualKind === 'longbow' && (
            <g>
              <path d="M 48 34 Q 24 78, 48 124" fill="none" stroke={weapon.color} strokeWidth="3.4" strokeLinecap="round" />
              <line x1="48" y1="34" x2="48" y2="124" stroke="#DDD6C8" strokeWidth="1" />
            </g>
          )}

          {(weapon.visualKind === 'crossbow' || weapon.visualKind === 'arquebus' || weapon.visualKind === 'culverin') && (
            <g>
              <rect x="20" y="84" width="42" height={weapon.visualKind === 'culverin' ? '9' : '5'} rx="2" fill={weapon.color} stroke="#1B222C" strokeWidth="1.2" />
              {weapon.visualKind === 'crossbow' && (
                <path d="M 24 72 Q 16 86, 24 100" fill="none" stroke="#B6C0CA" strokeWidth="2.5" />
              )}
              {weapon.visualKind === 'culverin' && (
                <circle cx="34" cy="96" r="8" fill="none" stroke="#8C643C" strokeWidth="2.5" />
              )}
            </g>
          )}

          {/* OFFHAND */}
          {(offhand.visualKind === 'heater_shield' || offhand.visualKind === 'buckler') && (
            <path
              d={
                offhand.visualKind === 'buckler'
                  ? 'M 106 86 A 11 11 0 1 0 128 86 A 11 11 0 1 0 106 86 Z'
                  : 'M 103 76 H 131 V 96 C 131 108 122 116 117 119 C 112 116 103 108 103 96 Z'
              }
              fill={heraldry.primary}
              stroke="#D4AF6A"
              strokeWidth="2"
            />
          )}

          {(offhand.visualKind === 'tower_shield' || offhand.visualKind === 'pavise') && (
            <rect
              x="104"
              y="66"
              width="28"
              height="68"
              rx="4"
              fill={offhand.visualKind === 'pavise' ? '#7E5E3E' : heraldry.primary}
              stroke="#D4AF6A"
              strokeWidth="2"
            />
          )}

          {offhand.visualKind === 'banner' && (
            <g>
              <line x1="118" y1="12" x2="114" y2="152" stroke="#7A5835" strokeWidth="3" />
              <path d="M 118 16 H 154 L 146 34 L 154 52 H 118 Z" fill={heraldry.primary} stroke="#E8C268" strokeWidth="1.5" />
              <rect x="118" y="34" width="28" height="18" fill={heraldry.secondary} opacity="0.85" />
            </g>
          )}

          {offhand.visualKind === 'warhorn' && (
            <path d="M 110 92 Q 126 98, 134 86 L 138 94 Q 126 108, 108 98 Z" fill="#D4AF6A" stroke="#221C14" strokeWidth="1.2" />
          )}
        </g>
      </svg>

      <div className="mt-2 text-center">
        <div className="text-xs font-semibold text-[#F4ECE0]">{slot.roleName}</div>
        <div className="text-[11px] text-[#98A6B8] mt-0.5">
          {weapon.name} · {armor.name}
        </div>
        <div className="text-[10px] font-mono text-[#6F8299] mt-0.5">
          {slot.weapon}
        </div>
      </div>
    </div>
  );
};

export const UnitCustomizerStudio: React.FC<UnitCustomizerStudioProps> = ({
  initialMode,
  initialTemplateId,
  targetHold,
  targetRegiment,
  kingdomName,
  kingdomHeraldry,
  holdings,
  regimentTemplates,
  garrisonTemplates,
  onSaveRegimentTemplate,
  onDeleteRegimentTemplate,
  onSaveGarrisonTemplate,
  onDeleteGarrisonTemplate,
  onClose,
}) => {
  const [mode, setMode] = useState<'regiment' | 'garrison'>(initialMode);
  const [gearSourceFilter, setGearSourceFilter] = useState<'all' | GearSourceMod>('all');
  const [previewHoldId, setPreviewHoldId] = useState<string>(
    targetHold?.id || holdings[0]?.id || '',
  );

  // Active Regiment Draft
  const firstRegTpl =
    regimentTemplates.find((t) => t.id === initialTemplateId) || regimentTemplates[0];
  const [selectedRegTplId, setSelectedRegTplId] = useState<string>(firstRegTpl.id);
  const [regName, setRegName] = useState(firstRegTpl.name);
  const [regSummary, setRegSummary] = useState(firstRegTpl.summary);
  const [regClass, setRegClass] = useState<TroopFormationClass>(firstRegTpl.troopClass);
  const [regSlots, setRegSlots] = useState<UnitSlotLoadout[]>(
    firstRegTpl.unitSlots ? firstRegTpl.unitSlots.map((s) => ({ ...s })) : [],
  );
  const [activeRegSlotId, setActiveRegSlotId] = useState<string>(
    firstRegTpl.unitSlots?.[0]?.id || '',
  );

  // Active Garrison Draft
  const firstGarTpl =
    garrisonTemplates.find((t) => t.id === (targetHold?.garrisonTemplateId || initialTemplateId)) ||
    garrisonTemplates[0];
  const [selectedGarTplId, setSelectedGarTplId] = useState<string>(firstGarTpl.id);
  const [garName, setGarName] = useState(firstGarTpl.name);
  const [garSummary, setGarSummary] = useState(firstGarTpl.summary);
  const [garSlots, setGarSlots] = useState<UnitSlotLoadout[]>(
    firstGarTpl.unitSlots.map((s) => ({ ...s })),
  );
  const [activeGarSlotId, setActiveGarSlotId] = useState<string>(
    firstGarTpl.unitSlots[0]?.id || '',
  );

  const loadRegimentTemplate = (tpl: DoctrineTemplate) => {
    setSelectedRegTplId(tpl.id);
    setRegName(tpl.name);
    setRegSummary(tpl.summary);
    setRegClass(tpl.troopClass);
    const cloned = (tpl.unitSlots || []).map((s) => ({ ...s }));
    setRegSlots(cloned);
    setActiveRegSlotId(cloned[0]?.id || '');
  };

  const loadGarrisonTemplate = (tpl: GarrisonTemplate) => {
    setSelectedGarTplId(tpl.id);
    setGarName(tpl.name);
    setGarSummary(tpl.summary);
    const cloned = tpl.unitSlots.map((s) => ({ ...s }));
    setGarSlots(cloned);
    setActiveGarSlotId(cloned[0]?.id || '');
  };

  const regMetrics = useMemo(
    () => computeRegimentMetrics(regClass, regSlots),
    [regClass, regSlots],
  );

  const garMetrics = useMemo(
    () => computeGarrisonMetrics(garSlots),
    [garSlots],
  );

  const previewHold =
    holdings.find((h) => h.id === previewHoldId) || targetHold || holdings[0] || null;

  const activeSlots = mode === 'regiment' ? regSlots : garSlots;
  const activeSlotId = mode === 'regiment' ? activeRegSlotId : activeGarSlotId;
  const selectedSlot =
    activeSlots.find((s) => s.id === activeSlotId) || activeSlots[0] || null;

  const updateSelectedSlot = (patch: Partial<UnitSlotLoadout>) => {
    if (!selectedSlot) return;
    if (mode === 'regiment') {
      setRegSlots((prev) =>
        prev.map((s) => (s.id === selectedSlot.id ? { ...s, ...patch } : s)),
      );
    } else {
      setGarSlots((prev) =>
        prev.map((s) => (s.id === selectedSlot.id ? { ...s, ...patch } : s)),
      );
    }
  };

  const handleAddUnitSlot = () => {
    const uid = `slot-${Date.now()}`;
    if (mode === 'regiment') {
      const remaining = Math.max(0, regMetrics.cap - regMetrics.soldiers);
      const next: UnitSlotLoadout = {
        id: uid,
        roleName: 'New HYW Men-at-Arms',
        count: Math.min(4, Math.max(1, remaining)),
        weapon: 'hyw:english_billhook',
        offhand: 'none',
        armor: 'hyw:mail_surcoat',
        helmet: 'hyw:kettle_hat',
        mount: regClass === 'CAVALRY' ? 'hyw:courser' : 'foot',
      };
      setRegSlots((prev) => [...prev, next]);
      setActiveRegSlotId(uid);
    } else {
      const remainingPct = Math.max(5, 100 - garMetrics.totalPct);
      const next: UnitSlotLoadout = {
        id: uid,
        roleName: 'Rampart Defenders',
        count: Math.min(20, remainingPct),
        weapon: 'hyw:english_billhook',
        offhand: 'none',
        armor: 'hyw:mail_surcoat',
        helmet: 'hyw:kettle_hat',
        mount: 'foot',
      };
      setGarSlots((prev) => [...prev, next]);
      setActiveGarSlotId(uid);
    }
  };

  const handleRemoveSlot = (slotId: string) => {
    if (activeSlots.length <= 1) return;
    if (mode === 'regiment') {
      const next = regSlots.filter((s) => s.id !== slotId);
      setRegSlots(next);
      if (activeRegSlotId === slotId) setActiveRegSlotId(next[0]?.id || '');
    } else {
      const next = garSlots.filter((s) => s.id !== slotId);
      setGarSlots(next);
      if (activeGarSlotId === slotId) setActiveGarSlotId(next[0]?.id || '');
    }
  };

  const handleCreateNewTemplate = () => {
    const uid = `${mode === 'regiment' ? 'doc' : 'gar'}-${Date.now()}`;
    if (mode === 'regiment') {
      const fresh: DoctrineTemplate = {
        id: uid,
        name: `Custom Regiment #${regimentTemplates.length + 1}`,
        troopClass: 'INFANTRY',
        soldiers: 30,
        cost: 520,
        upkeep: 54,
        summary: 'Custom-equipped standing regiment template.',
        slots: [],
        unitSlots: [
          { id: `${uid}-1`, roleName: 'Knight Captain', count: 1, weapon: 'hyw:arming_sword', offhand: 'hyw:heater_shield', armor: 'hyw:transitional_plate', helmet: 'hyw:plumed_bascinet', mount: 'foot' },
          { id: `${uid}-2`, roleName: 'Standard Bearer', count: 1, weapon: 'hyw:arming_sword', offhand: 'hyw:kingdom_banner', armor: 'hyw:mail_surcoat', helmet: 'hyw:visored_sallet', mount: 'foot' },
          { id: `${uid}-3`, roleName: 'HYW Men-at-Arms', count: 18, weapon: 'hyw:english_billhook', offhand: 'none', armor: 'hyw:brigandine', helmet: 'hyw:kettle_hat', mount: 'foot' },
          { id: `${uid}-4`, roleName: 'Pavise Crossbowmen', count: 10, weapon: 'hyw:genoese_crossbow', offhand: 'hyw:pavise_shield', armor: 'hyw:gambeson', helmet: 'hyw:kettle_hat', mount: 'foot' },
        ],
      };
      const m = computeRegimentMetrics(fresh.troopClass, fresh.unitSlots!);
      const saved = { ...fresh, soldiers: m.soldiers, cost: m.cost, upkeep: m.upkeep, combatPower: m.combatPower, slots: m.slots };
      onSaveRegimentTemplate(saved);
      loadRegimentTemplate(saved);
    } else {
      const fresh: GarrisonTemplate = {
        id: uid,
        name: `Custom Watch #${garrisonTemplates.length + 1}`,
        summary: 'Custom hold watch composition scaled automatically to each hold’s garrison cap.',
        siegeDefenseBonus: 24,
        reinforceCostPer6: 140,
        upkeepPer10: 14,
        unitSlots: [
          { id: `${uid}-1`, roleName: 'Watch Captain & Sergeants', count: 10, weapon: 'hyw:arming_sword', offhand: 'hyw:tower_shield', armor: 'hyw:transitional_plate', helmet: 'hyw:barbute', mount: 'foot' },
          { id: `${uid}-2`, roleName: 'Gatehouse Billmen', count: 50, weapon: 'hyw:english_billhook', offhand: 'none', armor: 'hyw:brigandine', helmet: 'hyw:kettle_hat', mount: 'foot' },
          { id: `${uid}-3`, roleName: 'Wall Crossbowmen', count: 40, weapon: 'hyw:genoese_crossbow', offhand: 'hyw:pavise_shield', armor: 'hyw:gambeson', helmet: 'hyw:kettle_hat', mount: 'foot' },
        ],
      };
      const m = computeGarrisonMetrics(fresh.unitSlots);
      const saved = { ...fresh, ...m };
      onSaveGarrisonTemplate(saved);
      loadGarrisonTemplate(saved);
    }
  };

  const handleDuplicateTemplate = () => {
    const uid = `${mode === 'regiment' ? 'doc' : 'gar'}-${Date.now()}`;
    if (mode === 'regiment') {
      const clonedSlots = regSlots.map((s, idx) => ({ ...s, id: `${uid}-${idx}` }));
      const m = computeRegimentMetrics(regClass, clonedSlots);
      const dup: DoctrineTemplate = {
        id: uid,
        name: `${regName} (Copy)`,
        troopClass: regClass,
        soldiers: m.soldiers,
        cost: m.cost,
        upkeep: m.upkeep,
        combatPower: m.combatPower,
        summary: regSummary,
        slots: m.slots,
        unitSlots: clonedSlots,
      };
      onSaveRegimentTemplate(dup);
      loadRegimentTemplate(dup);
    } else {
      const clonedSlots = garSlots.map((s, idx) => ({ ...s, id: `${uid}-${idx}` }));
      const m = computeGarrisonMetrics(clonedSlots);
      const dup: GarrisonTemplate = {
        id: uid,
        name: `${garName} (Copy)`,
        summary: garSummary,
        siegeDefenseBonus: m.siegeDefenseBonus,
        reinforceCostPer6: m.reinforceCostPer6,
        upkeepPer10: m.upkeepPer10,
        unitSlots: clonedSlots,
      };
      onSaveGarrisonTemplate(dup);
      loadGarrisonTemplate(dup);
    }
  };

  const handleSaveCurrent = (applyToTarget = false) => {
    if (mode === 'regiment') {
      const tpl: DoctrineTemplate = {
        id: selectedRegTplId,
        name: regName.trim() || 'Unnamed Regiment',
        troopClass: regClass,
        soldiers: regMetrics.soldiers,
        cost: regMetrics.cost,
        upkeep: regMetrics.upkeep,
        combatPower: regMetrics.combatPower,
        summary: regSummary.trim() || 'Custom regiment doctrine.',
        slots: regMetrics.slots,
        unitSlots: regSlots,
      };
      onSaveRegimentTemplate(tpl, applyToTarget ? targetRegiment?.id : undefined);
    } else {
      const tpl: GarrisonTemplate = {
        id: selectedGarTplId,
        name: garName.trim() || 'Unnamed Watch Garrison',
        summary: garSummary.trim() || 'Custom hold watch composition.',
        siegeDefenseBonus: garMetrics.siegeDefenseBonus,
        reinforceCostPer6: garMetrics.reinforceCostPer6,
        upkeepPer10: garMetrics.upkeepPer10,
        unitSlots: garSlots,
      };
      onSaveGarrisonTemplate(tpl, applyToTarget ? previewHold?.id : undefined);
    }
  };

  const regOverCap = regMetrics.soldiers > regMetrics.cap;
  const garNot100 = garMetrics.totalPct !== 100;

  return (
    <div className="h-screen w-screen flex flex-col bg-[#0E141B] text-[#E6ECF2] overflow-hidden select-none">
      {/* Top Studio Header */}
      <header className="h-14 shrink-0 px-5 border-b border-[#243040] bg-[#121A24] flex items-center justify-between gap-4">
        <div className="flex items-center gap-3.5 min-w-0">
          <button
            type="button"
            onClick={onClose}
            className="flex items-center gap-1.5 px-2.5 py-1.5 text-xs font-medium rounded-md border border-[#2C3747] bg-[#19222D] text-[#DCE3ED] hover:border-[#C89B54] hover:text-white transition-colors whitespace-nowrap"
          >
            <ArrowLeft className="w-3.5 h-3.5" />
            Back to Ledger
          </button>

          <HeraldryShield heraldry={kingdomHeraldry} size="sm" title={`${kingdomName} Heraldry`} />

          <div className="min-w-0">
            <div className="font-[var(--font-display)] text-base font-semibold tracking-wide text-[#F4ECE0] truncate">
              {mode === 'regiment' ? 'Customize Regiment' : 'Customize Garrison'}
              {mode === 'garrison' && previewHold ? ` · ${previewHold.name}` : ''}
              {mode === 'regiment' && targetRegiment ? ` · ${targetRegiment.name}` : ''}
            </div>
          </div>
        </div>

        {/* Mode Switcher */}
        <div className="flex items-center bg-[#0D131A] p-1 rounded-md border border-[#253142]">
          <button
            type="button"
            onClick={() => setMode('regiment')}
            className={`px-3 py-1 text-xs font-semibold rounded flex items-center gap-1.5 transition-colors ${
              mode === 'regiment'
                ? 'bg-[#C89B54] text-[#141008]'
                : 'text-[#9BA8B8] hover:text-white'
            }`}
          >
            <Swords className="w-3.5 h-3.5" />
            Customize Regiment
          </button>
          <button
            type="button"
            onClick={() => setMode('garrison')}
            className={`px-3 py-1 text-xs font-semibold rounded flex items-center gap-1.5 transition-colors ${
              mode === 'garrison'
                ? 'bg-[#C89B54] text-[#141008]'
                : 'text-[#9BA8B8] hover:text-white'
            }`}
          >
            <Shield className="w-3.5 h-3.5" />
            Customize Garrison
          </button>
        </div>

        {/* Save Actions */}
        <div className="flex items-center gap-2 shrink-0">
          <button
            type="button"
            disabled={mode === 'regiment' ? regOverCap || regMetrics.soldiers === 0 : garNot100}
            onClick={() => handleSaveCurrent(false)}
            className="px-3.5 py-1.5 text-xs font-semibold rounded-md border border-[#36465B] bg-[#1C2634] text-[#E6ECF2] hover:border-[#C89B54] disabled:opacity-40 flex items-center gap-1.5"
          >
            <Check className="w-3.5 h-3.5 text-[#C89B54]" />
            Save Template
          </button>

          {mode === 'garrison' && previewHold && (
            <button
              type="button"
              disabled={garNot100}
              onClick={() => handleSaveCurrent(true)}
              className="px-3.5 py-1.5 text-xs font-semibold rounded-md bg-[#C89B54] text-[#141008] hover:bg-[#D8AD68] disabled:opacity-40 flex items-center gap-1.5"
            >
              <Shield className="w-3.5 h-3.5" />
              Save &amp; Equip {previewHold.name}
            </button>
          )}

          {mode === 'regiment' && targetRegiment && (
            <button
              type="button"
              disabled={regOverCap || regMetrics.soldiers === 0}
              onClick={() => handleSaveCurrent(true)}
              className="px-3.5 py-1.5 text-xs font-semibold rounded-md bg-[#C89B54] text-[#141008] hover:bg-[#D8AD68] disabled:opacity-40 flex items-center gap-1.5"
            >
              <Swords className="w-3.5 h-3.5" />
              Save &amp; Refit Regiment
            </button>
          )}
        </div>
      </header>

      {/* Main 3-Column Studio Body */}
      <div className="flex-1 flex min-h-0">
        {/* LEFT RAIL: Templates Library */}
        <aside className="w-72 shrink-0 border-r border-[#243040] bg-[#111822] flex flex-col">
          <div className="p-3.5 border-b border-[#243040] flex items-center justify-between gap-2">
            <div>
              <div className="text-[10px] uppercase tracking-widest font-semibold text-[#8C9BAD]">
                {mode === 'regiment' ? 'Regiment Templates' : 'Garrison Watch Templates'}
              </div>
              <div className="text-xs font-semibold text-[#F4ECE0] mt-0.5">
                {mode === 'regiment' ? regimentTemplates.length : garrisonTemplates.length} Saved Loadouts
              </div>
            </div>
            <button
              type="button"
              onClick={handleCreateNewTemplate}
              className="px-2.5 py-1.5 text-[11px] font-semibold rounded bg-[#C89B54] text-[#141008] hover:bg-[#D8AD68] flex items-center gap-1"
            >
              <Plus className="w-3.5 h-3.5" />
              New
            </button>
          </div>

          <div className="flex-1 overflow-y-auto divide-y divide-[#1E2836]">
            {mode === 'regiment'
              ? regimentTemplates.map((tpl) => {
                  const active = tpl.id === selectedRegTplId;
                  return (
                    <button
                      key={tpl.id}
                      type="button"
                      onClick={() => loadRegimentTemplate(tpl)}
                      className={`w-full text-left px-4 py-3 transition-colors border-l-2 ${
                        active
                          ? 'bg-[#1B2635] border-l-[#C89B54]'
                          : 'border-l-transparent hover:bg-[#16202C]'
                      }`}
                    >
                      <div className="flex items-center justify-between gap-2">
                        <span className="text-xs font-semibold text-[#F4ECE0] truncate">
                          {tpl.name}
                        </span>
                        <span className="text-[10px] font-mono px-1.5 py-0.5 rounded bg-[#233041] text-[#C89B54] shrink-0">
                          {tpl.troopClass}
                        </span>
                      </div>
                      <div className="flex items-center justify-between mt-1 text-[11px] font-mono tabular-nums text-[#8FA0B4]">
                        <span>{tpl.soldiers} men · {(tpl.unitSlots || []).length} roles</span>
                        <span>{tpl.cost} ◈</span>
                      </div>
                    </button>
                  );
                })
              : garrisonTemplates.map((tpl) => {
                  const active = tpl.id === selectedGarTplId;
                  return (
                    <button
                      key={tpl.id}
                      type="button"
                      onClick={() => loadGarrisonTemplate(tpl)}
                      className={`w-full text-left px-4 py-3 transition-colors border-l-2 ${
                        active
                          ? 'bg-[#1B2635] border-l-[#C89B54]'
                          : 'border-l-transparent hover:bg-[#16202C]'
                      }`}
                    >
                      <div className="flex items-center justify-between gap-2">
                        <span className="text-xs font-semibold text-[#F4ECE0] truncate">
                          {tpl.name}
                        </span>
                        <span className="text-[10px] font-mono px-1.5 py-0.5 rounded bg-[#2E8555]/20 text-[#66C28F] shrink-0">
                          +{tpl.siegeDefenseBonus}% Def
                        </span>
                      </div>
                      <div className="flex items-center justify-between mt-1 text-[11px] font-mono tabular-nums text-[#8FA0B4]">
                        <span>{tpl.unitSlots.length} watch roles</span>
                        <span>{tpl.reinforceCostPer6} ◈ / +6</span>
                      </div>
                    </button>
                  );
                })}
          </div>

          <div className="p-3 border-t border-[#243040] flex items-center gap-2">
            <button
              type="button"
              onClick={handleDuplicateTemplate}
              className="flex-1 py-1.5 text-[11px] font-medium rounded border border-[#2C394A] bg-[#18222F] text-[#C9D4E1] hover:border-[#C89B54] flex items-center justify-center gap-1"
            >
              <Copy className="w-3 h-3" />
              Duplicate
            </button>
            <button
              type="button"
              disabled={
                mode === 'regiment'
                  ? regimentTemplates.length <= 1
                  : garrisonTemplates.length <= 1
              }
              onClick={() => {
                if (mode === 'regiment') {
                  const next = regimentTemplates.find((t) => t.id !== selectedRegTplId);
                  onDeleteRegimentTemplate(selectedRegTplId);
                  if (next) loadRegimentTemplate(next);
                } else {
                  const next = garrisonTemplates.find((t) => t.id !== selectedGarTplId);
                  onDeleteGarrisonTemplate(selectedGarTplId);
                  if (next) loadGarrisonTemplate(next);
                }
              }}
              className="px-2.5 py-1.5 text-[11px] font-medium rounded border border-[#4E282C] bg-[#291518] text-[#E88A8A] hover:bg-[#3A1C20] disabled:opacity-35 flex items-center gap-1"
            >
              <Trash2 className="w-3 h-3" />
              Delete
            </button>
          </div>
        </aside>

        {/* CENTER STAGE: Template Header + Soldier Preview + Unit Composition Roster */}
        <main className="flex-1 overflow-y-auto p-6 space-y-5">
          {/* Template Identity & Class Bar */}
          <section className="rounded-lg border border-[#263344] bg-[#131C26] p-4 space-y-3">
            <div className="grid grid-cols-1 md:grid-cols-12 gap-3">
              <div className="md:col-span-5">
                <label className="block text-[10px] uppercase tracking-wider font-semibold text-[#8C9BAD] mb-1">
                  {mode === 'regiment' ? 'Regiment Template Name' : 'Garrison Watch Template Name'}
                </label>
                <input
                  type="text"
                  value={mode === 'regiment' ? regName : garName}
                  onChange={(e) =>
                    mode === 'regiment' ? setRegName(e.target.value) : setGarName(e.target.value)
                  }
                  className="w-full px-3 py-1.5 text-sm font-semibold rounded bg-[#0E151E] border border-[#2D3B4E] text-[#F4ECE0] focus:outline-none focus:border-[#C89B54]"
                />
              </div>

              <div className="md:col-span-7">
                <label className="block text-[10px] uppercase tracking-wider font-semibold text-[#8C9BAD] mb-1">
                  Tactical Summary
                </label>
                <input
                  type="text"
                  value={mode === 'regiment' ? regSummary : garSummary}
                  onChange={(e) =>
                    mode === 'regiment'
                      ? setRegSummary(e.target.value)
                      : setGarSummary(e.target.value)
                  }
                  className="w-full px-3 py-1.5 text-xs rounded bg-[#0E151E] border border-[#2D3B4E] text-[#C8D4E2] focus:outline-none focus:border-[#C89B54]"
                />
              </div>
            </div>

            {mode === 'regiment' ? (
              <div className="flex flex-wrap items-center justify-between gap-3 pt-2 border-t border-[#222E3D]">
                <div className="flex flex-wrap items-center gap-1.5">
                  <span className="text-[10px] uppercase tracking-wider font-semibold text-[#8C9BAD] mr-1">
                    Formation Class:
                  </span>
                  {TROOP_CLASSES.map((cls) => (
                    <button
                      key={cls}
                      type="button"
                      onClick={() => setRegClass(cls)}
                      className={`px-2 py-1 text-[10px] font-mono font-semibold rounded transition-colors ${
                        regClass === cls
                          ? 'bg-[#C89B54] text-[#141008]'
                          : 'bg-[#1A2534] text-[#9BA9BA] hover:text-white'
                      }`}
                    >
                      {cls} ({REGIMENT_CLASS_CAPS[cls]})
                    </button>
                  ))}
                </div>
                <span
                  className={`text-xs font-mono font-bold tabular-nums ${
                    regOverCap ? 'text-[#E06C75]' : 'text-[#66C28F]'
                  }`}
                >
                  {regMetrics.soldiers} / {regMetrics.cap} soldiers
                </span>
              </div>
            ) : (
              <div className="flex flex-wrap items-center justify-between gap-3 pt-2 border-t border-[#222E3D]">
                <div className="flex items-center gap-2 text-xs">
                  <span className="text-[10px] uppercase tracking-wider font-semibold text-[#8C9BAD]">
                    Preview Scaling At Hold:
                  </span>
                  <select
                    value={previewHold?.id || ''}
                    onChange={(e) => setPreviewHoldId(e.target.value)}
                    className="px-2.5 py-1 text-xs rounded bg-[#0E151E] border border-[#2D3B4E] text-[#E6ECF2]"
                  >
                    {holdings.map((h) => (
                      <option key={h.id} value={h.id}>
                        {h.name} (Tier {h.tier} · {h.garrisonCap} Watch Cap)
                      </option>
                    ))}
                  </select>
                </div>
                <span
                  className={`text-xs font-mono font-bold tabular-nums ${
                    garNot100 ? 'text-[#E06C75]' : 'text-[#66C28F]'
                  }`}
                >
                  Total Ratio: {garMetrics.totalPct}% {garNot100 ? '(Must equal 100%)' : '· Valid'}
                </span>
              </div>
            )}
          </section>

          {/* Preview + Individual Unit Roster Grid */}
          <div className="grid grid-cols-1 xl:grid-cols-12 gap-5">
            <div className="xl:col-span-5 space-y-4">
              {selectedSlot && (
                <SoldierLoadoutPreview
                  slot={selectedSlot}
                  heraldry={kingdomHeraldry}
                  isGarrison={mode === 'garrison'}
                />
              )}

              {/* Live Calculated Template KPIs */}
              <div className="rounded-lg border border-[#263344] bg-[#131C26] p-4 grid grid-cols-2 gap-3">
                {mode === 'regiment' ? (
                  <>
                    <div>
                      <div className="text-[10px] uppercase tracking-wider text-[#8C9BAD]">Muster Cost</div>
                      <div className="text-lg font-bold font-mono tabular-nums text-[#E8C268]">
                        {regMetrics.cost.toLocaleString()} ◈
                      </div>
                    </div>
                    <div>
                      <div className="text-[10px] uppercase tracking-wider text-[#8C9BAD]">Cycle Upkeep</div>
                      <div className="text-lg font-bold font-mono tabular-nums text-[#E06C75]">
                        -{regMetrics.upkeep} ◈/cyc
                      </div>
                    </div>
                    <div>
                      <div className="text-[10px] uppercase tracking-wider text-[#8C9BAD]">Combat Power</div>
                      <div className="text-lg font-bold font-mono tabular-nums text-[#F4ECE0]">
                        {regMetrics.combatPower}
                      </div>
                    </div>
                    <div>
                      <div className="text-[10px] uppercase tracking-wider text-[#8C9BAD]">Avg Armor Rating</div>
                      <div className="text-lg font-bold font-mono tabular-nums text-[#7FB4E2]">
                        {regMetrics.avgArmor}
                      </div>
                    </div>
                  </>
                ) : (
                  <>
                    <div>
                      <div className="text-[10px] uppercase tracking-wider text-[#8C9BAD]">Siege Defense</div>
                      <div className="text-lg font-bold font-mono tabular-nums text-[#66C28F]">
                        +{garMetrics.siegeDefenseBonus}%
                      </div>
                    </div>
                    <div>
                      <div className="text-[10px] uppercase tracking-wider text-[#8C9BAD]">Reinforce (+6)</div>
                      <div className="text-lg font-bold font-mono tabular-nums text-[#E8C268]">
                        {garMetrics.reinforceCostPer6} ◈
                      </div>
                    </div>
                    <div>
                      <div className="text-[10px] uppercase tracking-wider text-[#8C9BAD]">Upkeep / 10 Men</div>
                      <div className="text-lg font-bold font-mono tabular-nums text-[#E06C75]">
                        -{garMetrics.upkeepPer10} ◈/cyc
                      </div>
                    </div>
                    <div>
                      <div className="text-[10px] uppercase tracking-wider text-[#8C9BAD]">Avg Watch Armor</div>
                      <div className="text-lg font-bold font-mono tabular-nums text-[#7FB4E2]">
                        {garMetrics.avgArmor}
                      </div>
                    </div>
                  </>
                )}
              </div>
            </div>

            {/* Individual Unit Roles List */}
            <div className="xl:col-span-7 rounded-lg border border-[#263344] bg-[#131C26] flex flex-col overflow-hidden">
              <div className="px-4 py-3 border-b border-[#243040] flex items-center justify-between">
                <div className="flex items-center gap-2">
                  <Users className="w-4 h-4 text-[#C89B54]" />
                  <h3 className="text-xs font-semibold uppercase tracking-wider text-[#F4ECE0]">
                    {mode === 'regiment'
                      ? `Regiment Unit Slots (${activeSlots.length})`
                      : `Garrison Watch Roles (${activeSlots.length})`}
                  </h3>
                </div>
                <button
                  type="button"
                  onClick={handleAddUnitSlot}
                  className="px-2.5 py-1 text-[11px] font-semibold rounded border border-[#C89B54]/50 bg-[#C89B54]/12 text-[#E8C268] hover:bg-[#C89B54]/20 flex items-center gap-1"
                >
                  <Plus className="w-3 h-3" />
                  Add Unit Slot
                </button>
              </div>

              <div className="p-3 space-y-2 flex-1">
                {activeSlots.map((slot) => {
                  const isSel = slot.id === selectedSlot?.id;
                  const w = findGear(UNIT_WEAPONS, slot.weapon);
                  const o = findGear(UNIT_OFFHANDS, slot.offhand);
                  const a = findGear(UNIT_ARMORS, slot.armor);
                  const h = findGear(UNIT_HELMETS, slot.helmet);
                  const scaledMen =
                    mode === 'garrison' && previewHold
                      ? Math.round((slot.count / Math.max(1, garMetrics.totalPct)) * previewHold.garrisonCap)
                      : slot.count;

                  return (
                    <div
                      key={slot.id}
                      onClick={() =>
                        mode === 'regiment'
                          ? setActiveRegSlotId(slot.id)
                          : setActiveGarSlotId(slot.id)
                      }
                      className={`p-3 rounded-md border cursor-pointer transition-colors ${
                        isSel
                          ? 'border-[#C89B54] bg-[#1B2736]'
                          : 'border-[#243040] bg-[#0F1720] hover:border-[#3A4B63]'
                      }`}
                    >
                      <div className="flex items-center justify-between gap-3">
                        <div className="min-w-0">
                          <div className="text-xs font-semibold text-[#F4ECE0] truncate">
                            {slot.roleName}
                          </div>
                          <div className="text-[11px] text-[#90A1B4] mt-0.5 truncate">
                            {w.name}
                            {o.id !== 'none' ? ` + ${o.name}` : ''} · {a.name} · {h.name}
                          </div>
                        </div>

                        <div
                          className="flex items-center gap-1.5 shrink-0"
                          onClick={(e) => e.stopPropagation()}
                        >
                          <button
                            type="button"
                            onClick={() => {
                              const step = mode === 'garrison' ? 5 : 1;
                              const nextVal = Math.max(mode === 'garrison' ? 5 : 1, slot.count - step);
                              if (mode === 'regiment') {
                                setRegSlots((prev) =>
                                  prev.map((x) => (x.id === slot.id ? { ...x, count: nextVal } : x)),
                                );
                              } else {
                                setGarSlots((prev) =>
                                  prev.map((x) => (x.id === slot.id ? { ...x, count: nextVal } : x)),
                                );
                              }
                            }}
                            className="p-1 rounded bg-[#1B2635] border border-[#2D3B4E] hover:border-[#C89B54]"
                          >
                            <Minus className="w-3 h-3" />
                          </button>

                          <span className="font-mono text-xs font-bold tabular-nums w-12 text-center text-[#E8C268]">
                            {mode === 'garrison' ? `${slot.count}%` : `${slot.count}×`}
                          </span>

                          <button
                            type="button"
                            onClick={() => {
                              const step = mode === 'garrison' ? 5 : 1;
                              const nextVal = slot.count + step;
                              if (mode === 'regiment') {
                                setRegSlots((prev) =>
                                  prev.map((x) => (x.id === slot.id ? { ...x, count: nextVal } : x)),
                                );
                              } else {
                                setGarSlots((prev) =>
                                  prev.map((x) => (x.id === slot.id ? { ...x, count: nextVal } : x)),
                                );
                              }
                            }}
                            className="p-1 rounded bg-[#1B2635] border border-[#2D3B4E] hover:border-[#C89B54]"
                          >
                            <Plus className="w-3 h-3" />
                          </button>

                          {activeSlots.length > 1 && (
                            <button
                              type="button"
                              onClick={() => handleRemoveSlot(slot.id)}
                              title="Remove unit slot"
                              className="p-1 rounded text-[#8C9BAD] hover:text-[#E06C75] ml-1"
                            >
                              <Trash2 className="w-3.5 h-3.5" />
                            </button>
                          )}
                        </div>
                      </div>

                      {mode === 'garrison' && previewHold && (
                        <div className="mt-1.5 text-[10px] font-mono text-[#66C28F]">
                          ≈ {scaledMen} watchmen at {previewHold.name} ({previewHold.garrisonCap} cap) · No Cohesion (Permanent Watch)
                        </div>
                      )}
                    </div>
                  );
                })}
              </div>
            </div>
          </div>
        </main>

        {/* RIGHT INSPECTOR: Individual Unit Loadout Editor */}
        <aside className="w-80 shrink-0 border-l border-[#243040] bg-[#111822] overflow-y-auto p-4 space-y-4">
          {selectedSlot ? (
            <>
              <div className="pb-3 border-b border-[#243040]">
                <div className="text-[10px] uppercase tracking-widest font-semibold text-[#C89B54] flex items-center gap-1.5">
                  <Sparkles className="w-3.5 h-3.5" />
                  Individual Unit Loadout
                </div>
                <input
                  type="text"
                  value={selectedSlot.roleName}
                  onChange={(e) => updateSelectedSlot({ roleName: e.target.value })}
                  className="mt-2 w-full px-2.5 py-1.5 text-sm font-semibold rounded bg-[#0E151E] border border-[#2D3B4E] text-[#F4ECE0] focus:outline-none focus:border-[#C89B54]"
                />
              </div>

              {/* Count / Ratio Slider */}
              <div>
                <div className="flex items-center justify-between text-[11px] mb-1">
                  <span className="uppercase tracking-wider font-semibold text-[#8C9BAD]">
                    {mode === 'regiment' ? 'Soldiers in Slot' : 'Garrison Share (%)'}
                  </span>
                  <span className="font-mono font-bold text-[#E8C268]">
                    {mode === 'regiment' ? `${selectedSlot.count} soldiers` : `${selectedSlot.count}%`}
                  </span>
                </div>
                <input
                  type="range"
                  min={mode === 'regiment' ? 1 : 5}
                  max={mode === 'regiment' ? regMetrics.cap : 100}
                  step={mode === 'regiment' ? 1 : 5}
                  value={selectedSlot.count}
                  onChange={(e) => updateSelectedSlot({ count: Number(e.target.value) })}
                  className="w-full accent-[#C89B54]"
                />
              </div>

              {/* Gear Pack Filter: HYW / Siege Weapons / Vanilla / All */}
              <div>
                <div className="text-[10px] uppercase tracking-wider font-semibold text-[#8C9BAD] mb-1.5">
                  Gear Pack Filter (HYW · Siege · Vanilla · Modded)
                </div>
                <div className="grid grid-cols-4 gap-1">
                  {(
                    [
                      ['all', 'All'],
                      ['hyw', 'HYW'],
                      ['siege', 'Siege'],
                      ['vanilla', 'Vanilla'],
                    ] as const
                  ).map(([id, label]) => (
                    <button
                      key={id}
                      type="button"
                      onClick={() => setGearSourceFilter(id)}
                      className={`py-1 text-[10px] font-semibold rounded transition-colors ${
                        gearSourceFilter === id
                          ? 'bg-[#C89B54] text-[#141008]'
                          : 'bg-[#192331] text-[#9BA8B8] hover:text-white'
                      }`}
                    >
                      {label}
                    </button>
                  ))}
                </div>
              </div>

              {/* Weapon Picker + Custom Modded Registry ID */}
              <div>
                <label className="block text-[10px] uppercase tracking-wider font-semibold text-[#8C9BAD] mb-1">
                  Main Hand / Siege Weapon
                </label>
                <select
                  value={UNIT_WEAPONS.some((w) => w.id === selectedSlot.weapon) ? selectedSlot.weapon : '__custom__'}
                  onChange={(e) => {
                    if (e.target.value !== '__custom__') updateSelectedSlot({ weapon: e.target.value });
                  }}
                  className="w-full px-2.5 py-2 text-xs rounded bg-[#0E151E] border border-[#2D3B4E] text-[#F4ECE0]"
                >
                  {UNIT_WEAPONS.filter(
                    (w) => gearSourceFilter === 'all' || w.source === gearSourceFilter || w.id === selectedSlot.weapon,
                  ).map((w) => (
                    <option key={w.id} value={w.id}>
                      [{w.source.toUpperCase()}] {w.name} (+{w.costPerMan} ◈)
                    </option>
                  ))}
                  {!UNIT_WEAPONS.some((w) => w.id === selectedSlot.weapon) && (
                    <option value="__custom__">[MODDED] {selectedSlot.weapon}</option>
                  )}
                </select>
                <input
                  type="text"
                  value={selectedSlot.weapon}
                  onChange={(e) => updateSelectedSlot({ weapon: e.target.value.trim() || 'minecraft:iron_sword' })}
                  placeholder="modid:weapon_item_id"
                  className="mt-1 w-full px-2 py-1 text-[10px] font-mono rounded bg-[#0B1118] border border-[#243040] text-[#9FB2C7] focus:outline-none focus:border-[#C89B54]"
                />
                <div className="text-[10px] text-[#7E90A4] mt-1">
                  {findGear(UNIT_WEAPONS, selectedSlot.weapon).note}
                </div>
              </div>

              {/* Offhand / Shield / Banner Picker */}
              <div>
                <label className="block text-[10px] uppercase tracking-wider font-semibold text-[#8C9BAD] mb-1">
                  Offhand / Shield / Standard
                </label>
                <select
                  value={UNIT_OFFHANDS.some((o) => o.id === selectedSlot.offhand) ? selectedSlot.offhand : '__custom__'}
                  onChange={(e) => {
                    if (e.target.value !== '__custom__') updateSelectedSlot({ offhand: e.target.value });
                  }}
                  className="w-full px-2.5 py-2 text-xs rounded bg-[#0E151E] border border-[#2D3B4E] text-[#F4ECE0]"
                >
                  {UNIT_OFFHANDS.filter(
                    (o) =>
                      gearSourceFilter === 'all' ||
                      o.id === 'none' ||
                      o.source === gearSourceFilter ||
                      o.id === selectedSlot.offhand,
                  ).map((o) => (
                    <option key={o.id} value={o.id}>
                      [{o.source.toUpperCase()}] {o.name} {o.costPerMan > 0 ? `(+${o.costPerMan} ◈)` : ''}
                    </option>
                  ))}
                  {!UNIT_OFFHANDS.some((o) => o.id === selectedSlot.offhand) && (
                    <option value="__custom__">[MODDED] {selectedSlot.offhand}</option>
                  )}
                </select>
                <input
                  type="text"
                  value={selectedSlot.offhand}
                  onChange={(e) => updateSelectedSlot({ offhand: e.target.value.trim() || 'none' })}
                  placeholder="modid:shield_or_offhand_id"
                  className="mt-1 w-full px-2 py-1 text-[10px] font-mono rounded bg-[#0B1118] border border-[#243040] text-[#9FB2C7] focus:outline-none focus:border-[#C89B54]"
                />
                <div className="text-[10px] text-[#7E90A4] mt-1">
                  {findGear(UNIT_OFFHANDS, selectedSlot.offhand).note}
                </div>
              </div>

              {/* Armor Picker */}
              <div>
                <label className="block text-[10px] uppercase tracking-wider font-semibold text-[#8C9BAD] mb-1">
                  Body Armor (HYW · Vanilla · Modded)
                </label>
                <select
                  value={UNIT_ARMORS.some((a) => a.id === selectedSlot.armor) ? selectedSlot.armor : '__custom__'}
                  onChange={(e) => {
                    if (e.target.value !== '__custom__') updateSelectedSlot({ armor: e.target.value });
                  }}
                  className="w-full px-2.5 py-2 text-xs rounded bg-[#0E151E] border border-[#2D3B4E] text-[#F4ECE0]"
                >
                  {UNIT_ARMORS.filter(
                    (a) =>
                      gearSourceFilter === 'all' ||
                      gearSourceFilter === 'siege' ||
                      a.source === gearSourceFilter ||
                      a.id === selectedSlot.armor,
                  ).map((a) => (
                    <option key={a.id} value={a.id}>
                      [{a.source.toUpperCase()}] {a.name} (+{a.costPerMan} ◈ · Arm {a.armor})
                    </option>
                  ))}
                  {!UNIT_ARMORS.some((a) => a.id === selectedSlot.armor) && (
                    <option value="__custom__">[MODDED] {selectedSlot.armor}</option>
                  )}
                </select>
                <input
                  type="text"
                  value={selectedSlot.armor}
                  onChange={(e) => updateSelectedSlot({ armor: e.target.value.trim() || 'minecraft:iron_chestplate' })}
                  placeholder="modid:armor_chestplate_id"
                  className="mt-1 w-full px-2 py-1 text-[10px] font-mono rounded bg-[#0B1118] border border-[#243040] text-[#9FB2C7] focus:outline-none focus:border-[#C89B54]"
                />
                <div className="text-[10px] text-[#7E90A4] mt-1">
                  {findGear(UNIT_ARMORS, selectedSlot.armor).note}
                </div>
              </div>

              {/* Helmet Picker */}
              <div>
                <label className="block text-[10px] uppercase tracking-wider font-semibold text-[#8C9BAD] mb-1">
                  Helmet &amp; Headgear
                </label>
                <select
                  value={UNIT_HELMETS.some((h) => h.id === selectedSlot.helmet) ? selectedSlot.helmet : '__custom__'}
                  onChange={(e) => {
                    if (e.target.value !== '__custom__') updateSelectedSlot({ helmet: e.target.value });
                  }}
                  className="w-full px-2.5 py-2 text-xs rounded bg-[#0E151E] border border-[#2D3B4E] text-[#F4ECE0]"
                >
                  {UNIT_HELMETS.filter(
                    (h) =>
                      gearSourceFilter === 'all' ||
                      gearSourceFilter === 'siege' ||
                      h.source === gearSourceFilter ||
                      h.id === selectedSlot.helmet,
                  ).map((h) => (
                    <option key={h.id} value={h.id}>
                      [{h.source.toUpperCase()}] {h.name} (+{h.costPerMan} ◈ · Arm {h.armor})
                    </option>
                  ))}
                  {!UNIT_HELMETS.some((h) => h.id === selectedSlot.helmet) && (
                    <option value="__custom__">[MODDED] {selectedSlot.helmet}</option>
                  )}
                </select>
                <input
                  type="text"
                  value={selectedSlot.helmet}
                  onChange={(e) => updateSelectedSlot({ helmet: e.target.value.trim() || 'minecraft:iron_helmet' })}
                  placeholder="modid:helmet_id"
                  className="mt-1 w-full px-2 py-1 text-[10px] font-mono rounded bg-[#0B1118] border border-[#243040] text-[#9FB2C7] focus:outline-none focus:border-[#C89B54]"
                />
                <div className="text-[10px] text-[#7E90A4] mt-1">
                  {findGear(UNIT_HELMETS, selectedSlot.helmet).note}
                </div>
              </div>

              {/* Mount Picker (Regiments only — Permanent Hold Watch stays dismounted on walls) */}
              {mode === 'regiment' && (
                <div>
                  <label className="block text-[10px] uppercase tracking-wider font-semibold text-[#8C9BAD] mb-1">
                    Mount
                  </label>
                  <select
                    value={selectedSlot.mount}
                    onChange={(e) => updateSelectedSlot({ mount: e.target.value })}
                    className="w-full px-2.5 py-2 text-xs rounded bg-[#0E151E] border border-[#2D3B4E] text-[#F4ECE0]"
                  >
                    {UNIT_MOUNTS.map((m) => (
                      <option key={m.id} value={m.id}>
                        [{m.source.toUpperCase()}] {m.name} {m.costPerMan > 0 ? `(+${m.costPerMan} ◈)` : ''}
                      </option>
                    ))}
                  </select>
                  <div className="text-[10px] text-[#7E90A4] mt-1">
                    {findGear(UNIT_MOUNTS, selectedSlot.mount).note}
                  </div>
                </div>
              )}

              {/* Unit Heraldry + Modded Registry Note */}
              <div className="rounded-md p-3 bg-[#15202D] border border-[#263547] text-[11px] text-[#9BB0C7] leading-relaxed">
                Supports <strong className="text-[#F4ECE0]">Hundred Years War</strong> troops,{' '}
                <strong className="text-[#F4ECE0]">Siege Weapons</strong>,{' '}
                <strong className="text-[#F4ECE0]">Vanilla Minecraft</strong> gear, and any{' '}
                <span className="font-mono text-[#E8C268]">modid:item_id</span> loaded on your server. Surcoats &amp; shields bear{' '}
                <strong className="text-[#F4ECE0]">{kingdomName}</strong>’s heraldry.
              </div>
            </>
          ) : (
            <div className="text-xs text-[#8C9BAD]">Select a unit slot to customize its gear.</div>
          )}
        </aside>
      </div>
    </div>
  );
};
