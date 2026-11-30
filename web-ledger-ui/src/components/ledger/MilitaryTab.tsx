import React, { useEffect, useMemo, useState } from 'react';
import {
  AlertTriangle,
  Bot,
  ChevronDown,
  ChevronRight,
  Crosshair,
  Crown,
  Eye,
  Flag,
  Hammer,
  Layers,
  Lock,
  Map,
  Plus,
  Search,
  Shield,
  Sparkles,
  Swords,
  Truck,
  UserPlus,
  Users,
} from 'lucide-react';
import {
  BATTALION_SPECIALIZATIONS,
  KINGDOM_DIRECTIVES,
} from '../../data/ledgerMockData';
import type {
  BattalionFormationPreset,
  BattalionRecord,
  BattalionRegimentPlacement,
  BattalionSpecializationId,
  DoctrineTemplate,
  ForeignRealm,
  HoldingRecord,
  KingdomDirectiveId,
  LedgerThemeMode,
  MilitarySubTab,
  RegimentRecord,
  RegimentStatus,
  TradeConvoy,
} from '../../types/ledger';
import { BattalionFormationCanvas } from './BattalionFormationCanvas';
import { BattalionMapPickerModal } from './BattalionMapPickerModal';
import { getTheme } from './themeTokens';

interface MilitaryTabProps {
  themeMode: LedgerThemeMode;
  subTab: MilitarySubTab;
  onSubTabChange: (sub: MilitarySubTab) => void;
  directive: KingdomDirectiveId;
  onChangeDirective: (d: KingdomDirectiveId) => void;
  treasury: number;
  holdings: HoldingRecord[];
  battalions: BattalionRecord[];
  regiments: RegimentRecord[];
  regimentTemplates: DoctrineTemplate[];
  convoys: TradeConvoy[];
  realms: ForeignRealm[];
  selectedBattalionId?: string | null;
  onSelectBattalionId?: (id: string) => void;
  selectedRegimentId?: string | null;
  onSelectRegimentId?: (id: string) => void;
  preselectedMusterHoldId?: string | null;
  onCreateBattalion: () => void;
  onSetBattalionSpec: (battalionId: string, spec: BattalionSpecializationId, cost: number) => void;
  onToggleBattalionAuto: (battalionId: string) => void;
  onToggleRegimentInBattalion: (battalionId: string, regimentId: string) => void;
  onSetBattalionRegiments: (battalionId: string, regimentIds: string[]) => void;
  onUpdateBattalionPlacements: (
    battalionId: string,
    placements: BattalionRegimentPlacement[],
    preset: BattalionFormationPreset,
  ) => void;
  onOrderBattalion: (battalionId: string, order: BattalionRecord['order'], holdName?: string) => void;
  onAssembleBattalion: (battalionId: string) => void;
  onDisbandBattalion: (battalionId: string) => void;
  onOrderRegiment: (regId: string, status: RegimentStatus, location: string, holdId?: string) => void;
  onReinforceRegiment: (regId: string) => void;
  onMusterRegiment: (doctrineId: string, holdId: string, customName: string) => void;
  onCustomizeRegiment: (templateId?: string, targetRegimentId?: string) => void;
  onPressVassalization: (realmId: string) => void;
  onSeekPeace: (realmId: string) => void;
  onLocateOnMap: (label: string, x: number, z: number) => void;
  onNotify: (msg: string) => void;
}

function getCohesionBand(cohesion: number): {
  label: 'Steady' | 'Shaken' | 'Disorganized';
  color: string;
  canSiege: boolean;
  effect: string;
} {
  if (cohesion >= 60) {
    return {
      label: 'Steady',
      color: 'text-[#2E8555]',
      canSiege: true,
      effect: 'Full rolls · Siege Ready',
    };
  }
  if (cohesion >= 30) {
    return {
      label: 'Shaken',
      color: 'text-[#C97B2B]',
      canSiege: true,
      effect: '-1 roll · -25% siege speed',
    };
  }
  return {
    label: 'Disorganized',
    color: 'text-[#B23B3B]',
    canSiege: false,
    effect: '-2 roll · Cannot Siege · Flees <20%',
  };
}

const STATUS_STYLE: Record<RegimentStatus, { label: string; dot: string; text: string }> = {
  campaign: { label: 'Campaign', dot: 'bg-[#B23B3B]', text: 'text-[#B23B3B]' },
  escort: { label: 'Convoy Escort', dot: 'bg-[#C97B2B]', text: 'text-[#C97B2B]' },
  garrison: { label: 'Garrison', dot: 'bg-[#2E8555]', text: 'text-[#2E8555]' },
  patrol: { label: 'Patrol', dot: 'bg-[#3B7FA6]', text: 'text-[#3B7FA6]' },
  idle: { label: 'Ready', dot: 'bg-[#7D8794]', text: 'text-[#7D8794]' },
};

export const MilitaryTab: React.FC<MilitaryTabProps> = ({
  themeMode,
  subTab,
  onSubTabChange,
  directive,
  onChangeDirective,
  treasury,
  holdings,
  battalions,
  regiments,
  regimentTemplates,
  convoys,
  realms,
  selectedBattalionId,
  onSelectBattalionId,
  selectedRegimentId,
  onSelectRegimentId,
  preselectedMusterHoldId,
  onCreateBattalion,
  onSetBattalionSpec,
  onToggleBattalionAuto,
  onToggleRegimentInBattalion,
  onSetBattalionRegiments,
  onUpdateBattalionPlacements,
  onOrderBattalion,
  onAssembleBattalion,
  onDisbandBattalion,
  onOrderRegiment,
  onReinforceRegiment,
  onMusterRegiment,
  onCustomizeRegiment,
  onPressVassalization,
  onSeekPeace,
  onLocateOnMap,
  onNotify,
}) => {
  const t = getTheme(themeMode);
  const [localBatId, setLocalBatId] = useState<string>(battalions[0]?.id || '');
  const [localRegId, setLocalRegId] = useState<string>(regiments[0]?.id || '');
  const [regSearch, setRegSearch] = useState('');
  const [garrisonHoldChoice, setGarrisonHoldChoice] = useState<string>(holdings[0]?.id || '');
  const [batGarrisonHold, setBatGarrisonHold] = useState<string>(holdings[0]?.id || '');
  const [mapPickerOpen, setMapPickerOpen] = useState<boolean>(false);
  const [expandedRailBatIds, setExpandedRailBatIds] = useState<string[]>(() =>
    battalions[0]?.id ? [battalions[0].id] : [],
  );
  const [batPanel, setBatPanel] = useState<'roster' | 'battlefield' | 'specialization'>('roster');

  // Muster state
  const [doctrineId, setDoctrineId] = useState(regimentTemplates[0]?.id || '');
  const [musterHoldId, setMusterHoldId] = useState(preselectedMusterHoldId || holdings[0]?.id || '');
  const [musterName, setMusterName] = useState('');

  useEffect(() => {
    if (preselectedMusterHoldId) {
      setMusterHoldId(preselectedMusterHoldId);
    }
  }, [preselectedMusterHoldId]);

  const activeBatId = selectedBattalionId || localBatId;
  const setSelectedBatId = (id: string) => {
    setLocalBatId(id);
    onSelectBattalionId?.(id);
  };

  const activeRegId = selectedRegimentId || localRegId;
  const setActiveRegId = (id: string) => {
    setLocalRegId(id);
    onSelectRegimentId?.(id);
  };

  const activeWars = realms.filter((r) => r.relation === 'WAR');
  const disorganizedCount = regiments.filter((r) => r.disorganizedStacks > 0).length;

  const filteredRegiments = useMemo(() => {
    const q = regSearch.trim().toLowerCase();
    return regiments.filter(
      (r) =>
        !q ||
        r.name.toLowerCase().includes(q) ||
        r.doctrine.toLowerCase().includes(q) ||
        r.stationedAt.toLowerCase().includes(q),
    );
  }, [regiments, regSearch]);

  const selectedBat =
    battalions.find((b) => b.id === activeBatId) || battalions[0] || null;
  const selectedReg =
    regiments.find((r) => r.id === activeRegId) || regiments[0] || null;
  const selectedDoctrine =
    regimentTemplates.find((d) => d.id === doctrineId) || regimentTemplates[0];

  const currentDirectiveObj =
    KINGDOM_DIRECTIVES.find((d) => d.id === directive) || KINGDOM_DIRECTIVES[0];

  // Members & aggregate stats for the selected Battalion
  const batMembers = useMemo(() => {
    if (!selectedBat) return [];
    return selectedBat.regimentIds
      .map((id) => regiments.find((r) => r.id === id))
      .filter((r): r is RegimentRecord => Boolean(r));
  }, [selectedBat, regiments]);

  const batStats = useMemo(() => {
    const strength = batMembers.reduce((s, r) => s + r.strength, 0);
    const maxStrength = batMembers.reduce((s, r) => s + r.maxStrength, 0);
    const combatPower = batMembers.reduce((s, r) => s + r.combatPower, 0);
    const upkeep = batMembers.reduce((s, r) => s + r.upkeepPerCycle, 0);
    const disorganized = batMembers.filter((r) => r.disorganizedStacks > 0 || r.cohesion < 30).length;
    const avgCohesion =
      strength > 0
        ? Math.round(
            batMembers.reduce((s, r) => s + r.cohesion * r.strength, 0) / strength,
          )
        : 0;
    const lowestCohesion =
      batMembers.length > 0 ? Math.min(...batMembers.map((r) => r.cohesion)) : 0;
    const stragglers = selectedBat
      ? batMembers.filter(
          (r) =>
            Math.hypot(r.coords.x - selectedBat.coords.x, r.coords.z - selectedBat.coords.z) > 120,
        )
      : [];
    const band = getCohesionBand(avgCohesion);
    return {
      strength,
      maxStrength,
      combatPower,
      upkeep,
      disorganized,
      avgCohesion,
      lowestCohesion,
      stragglers,
      band,
    };
  }, [batMembers, selectedBat]);

  const toggleRailExpand = (batId: string) => {
    setExpandedRailBatIds((prev) =>
      prev.includes(batId) ? prev.filter((id) => id !== batId) : [...prev, batId],
    );
  };

  // Reinforce eligibility check for selected regiment
  const reinforceCheck = useMemo(() => {
    if (!selectedReg) return { ok: false, reason: '' };
    const missing = selectedReg.maxStrength - selectedReg.strength;
    if (missing <= 0) return { ok: false, reason: 'At full strength' };
    if (selectedReg.inCombat) return { ok: false, reason: 'Cannot reinforce in combat' };
    if (!selectedReg.atFriendlyHoldId)
      return { ok: false, reason: 'Must be stationary at a friendly holding' };
    const hold = holdings.find((h) => h.id === selectedReg.atFriendlyHoldId);
    if (hold?.blockaded)
      return { ok: false, reason: `${hold.name} is blockaded (enemies within 12 chunks)` };
    const cost = missing * 50;
    if (treasury < cost) return { ok: false, reason: `Needs ${cost} ◈` };
    return { ok: true, reason: `${cost} ◈`, cost };
  }, [selectedReg, holdings, treasury]);

  const musterHold = holdings.find((h) => h.id === musterHoldId);

  return (
    <div className="flex-1 flex flex-col min-h-0">
      {/* Subtab Bar + Realm Military Directive Selector */}
      <div className={`px-5 h-10 shrink-0 flex items-center justify-between gap-3 ${t.subTabBar}`}>
        <div className="flex items-center gap-5 h-full overflow-x-auto">
          {(
            [
              ['battalions', 'Battalions', `${battalions.length}/6`],
              ['regiments', 'Regiments', `${regiments.length}/16`],
              ['muster', 'Muster & Doctrines', `${regimentTemplates.length}`],
              ['war', 'War Room', `${activeWars.length}`],
            ] as Array<[MilitarySubTab, string, string]>
          ).map(([id, label, badge]) => {
            const active = subTab === id;
            return (
              <button
                key={id}
                type="button"
                onClick={() => onSubTabChange(id)}
                className={`h-full px-1 text-xs font-semibold transition-colors flex items-center gap-1.5 whitespace-nowrap ${
                  active ? t.subTabActive : t.subTabInactive
                }`}
              >
                {label}
                <span
                  className={`font-mono text-[10px] tabular-nums ${
                    id === 'war' && activeWars.length > 0 ? 'text-[#B23B3B] font-bold' : t.textMuted
                  }`}
                >
                  {badge}
                </span>
              </button>
            );
          })}
        </div>

        {/* Kingdom-Wide Strategic Directive */}
        <div className="flex items-center gap-2.5 shrink-0">
          {disorganizedCount > 0 && (
            <span className="text-[11px] font-semibold text-[#C97B2B] hidden xl:flex items-center gap-1">
              <AlertTriangle className="w-3.5 h-3.5" />
              {disorganizedCount} Disorganized
            </span>
          )}
          <span className={`text-[10px] uppercase tracking-wider font-semibold hidden md:inline ${t.textMuted}`}>
            Directive:
          </span>
          <select
            aria-label="Realm Military Directive"
            value={directive}
            onChange={(e) => onChangeDirective(e.target.value as KingdomDirectiveId)}
            className={`px-2.5 py-1 text-xs rounded-md font-medium ${t.input}`}
          >
            {KINGDOM_DIRECTIVES.map((d) => (
              <option key={d.id} value={d.id}>
                {d.label}
              </option>
            ))}
          </select>
        </div>
      </div>

      {/* BATTALIONS SUBTAB — COMBINED-ARMS FORMATIONS & BATTALION SPECIALIZATIONS */}
      {subTab === 'battalions' && (
        <div className="flex-1 flex min-h-0">
          <aside className={`w-80 shrink-0 flex flex-col border-r ${t.sidebarRail}`}>
            <div className={`p-3 border-b flex items-center justify-between gap-2 ${t.divider}`}>
              <div>
                <div className={`text-xs font-semibold ${t.textPrimary}`}>
                  Battalions ({battalions.length} / 6)
                </div>
                <div className={`text-[10px] ${t.textMuted}`}>
                  Active: {currentDirectiveObj.label}
                </div>
              </div>
              <button
                type="button"
                disabled={battalions.length >= 6}
                onClick={onCreateBattalion}
                className={`px-2.5 py-1 text-[11px] rounded flex items-center gap-1 disabled:opacity-40 ${t.btnPrimary}`}
              >
                <Plus className="w-3 h-3" />
                New
              </button>
            </div>

            <div className="flex-1 overflow-y-auto">
              {battalions.map((b) => {
                const selected = b.id === selectedBat?.id;
                const members = b.regimentIds
                  .map((id) => regiments.find((x) => x.id === id))
                  .filter((r): r is RegimentRecord => Boolean(r));
                const strengthSum = members.reduce((sum, r) => sum + r.strength, 0);
                const maxStrengthSum = members.reduce((sum, r) => sum + r.maxStrength, 0);
                const isExpanded = expandedRailBatIds.includes(b.id);

                return (
                  <div key={b.id} className={`border-b ${t.divider}`}>
                    <div
                      className={`flex items-stretch transition-colors ${
                        selected ? t.listRowSelected : t.listRow
                      } !border-b-0`}
                    >
                      <button
                        type="button"
                        aria-label={isExpanded ? `Collapse ${b.name} regiments` : `Expand ${b.name} regiments`}
                        onClick={() => toggleRailExpand(b.id)}
                        className={`pl-2.5 pr-1 flex items-center justify-center ${t.textMuted} hover:text-[#C4964C]`}
                      >
                        {isExpanded ? (
                          <ChevronDown className="w-3.5 h-3.5" />
                        ) : (
                          <ChevronRight className="w-3.5 h-3.5" />
                        )}
                      </button>

                      <button
                        type="button"
                        onClick={() => {
                          setSelectedBatId(b.id);
                          if (!expandedRailBatIds.includes(b.id)) {
                            setExpandedRailBatIds((prev) => [...prev, b.id]);
                          }
                        }}
                        className="flex-1 text-left pr-3.5 pl-1 py-3 min-w-0"
                      >
                        <div className="flex items-center justify-between gap-2">
                          <span className={`text-xs font-semibold truncate ${t.textPrimary}`}>
                            Slot {b.slot} · {b.name}
                          </span>
                          <span className="text-[10px] font-semibold text-[#C4964C] shrink-0">
                            {b.specialization}
                          </span>
                        </div>
                        <div className={`flex items-center justify-between mt-1 text-[11px] ${t.textMuted}`}>
                          <span className="font-mono tabular-nums font-medium">
                            {members.length} reg · {strengthSum}/{maxStrengthSum} men
                          </span>
                          <span className={b.autoCommand ? 'text-[#2E8555]' : 'text-[#C4964C]'}>
                            {b.autoCommand ? 'Auto' : 'Pinned'}
                          </span>
                        </div>
                      </button>
                    </div>

                    {/* Nested Member Regiments Dropdown in Left Rail */}
                    {isExpanded && (
                      <div className={`pl-7 pr-3 pb-2.5 pt-1 space-y-1.5 ${t.well}`}>
                        {members.length === 0 ? (
                          <div className={`text-[10px] py-1 ${t.textMuted}`}>
                            No regiments assigned yet
                          </div>
                        ) : (
                          members.map((reg) => {
                            const st = STATUS_STYLE[reg.status];
                            return (
                              <button
                                key={reg.id}
                                type="button"
                                onClick={() => {
                                  setActiveRegId(reg.id);
                                  onSubTabChange('regiments');
                                }}
                                className={`w-full text-left px-2.5 py-1.5 rounded border transition-colors ${t.card} ${t.cardHover}`}
                              >
                                <div className="flex items-center justify-between gap-2">
                                  <span className={`text-[11px] font-semibold truncate flex items-center gap-1.5 ${t.textPrimary}`}>
                                    <span className={`w-1.5 h-1.5 rounded-full shrink-0 ${st.dot}`} />
                                    <span className="truncate">{reg.name}</span>
                                  </span>
                                  <span className={`font-mono text-[10px] tabular-nums shrink-0 ${t.textSecondary}`}>
                                    {reg.strength}/{reg.maxStrength}
                                  </span>
                                </div>
                                <div className={`flex items-center justify-between mt-0.5 text-[10px] ${t.textMuted}`}>
                                  <span>{reg.troopClass}</span>
                                  <span className="font-mono tabular-nums">
                                    Coh {reg.cohesion}%
                                    {reg.disorganizedStacks > 0 ? (
                                      <span className="text-[#C97B2B] font-semibold">
                                        {' '}· Disorg ×{reg.disorganizedStacks}
                                      </span>
                                    ) : null}
                                  </span>
                                </div>
                              </button>
                            );
                          })
                        )}
                      </div>
                    )}
                  </div>
                );
              })}
            </div>
          </aside>

          <div className="flex-1 overflow-y-auto p-4">
            {selectedBat ? (
              <div className="w-full max-w-7xl space-y-3.5">
                {/* TIER 1: REFINED BATTALION HERO DOSSIER */}
                <div className={`rounded-lg overflow-hidden ${t.heroCard}`}>
                  <div className="p-4">
                    <div className="flex flex-wrap items-start justify-between gap-3">
                      <div className="min-w-0">
                        <div className={`text-xs flex flex-wrap items-center gap-1.5 ${t.textMuted}`}>
                          <span>Battalion Slot {selectedBat.slot}</span>
                          <span aria-hidden="true">·</span>
                          {batMembers.length === 0 ? (
                            <span>Empty Slot</span>
                          ) : batStats.stragglers.length > 0 ? (
                            <span className="font-semibold text-[#C97B2B]">
                              Assembling · Waiting on {batStats.stragglers.length} Reg
                            </span>
                          ) : (
                            <span className="font-semibold text-[#2E8555]">
                              Formed &amp; Locked Together
                            </span>
                          )}
                          <span aria-hidden="true">·</span>
                          <button
                            type="button"
                            onClick={() => setBatPanel('specialization')}
                            className="font-semibold text-[#C4964C] hover:underline"
                          >
                            {selectedBat.specialization} Specialization
                          </button>
                        </div>

                        <div className="flex flex-wrap items-baseline gap-3 mt-0.5">
                          <h2 className={`text-xl font-semibold ${t.heading}`}>
                            {selectedBat.name}
                          </h2>
                          <span className={`text-xs ${t.textSecondary}`}>
                            {selectedBat.locationLabel} ·{' '}
                            <span className="font-mono tabular-nums">
                              X {selectedBat.coords.x}, Z {selectedBat.coords.z}
                            </span>
                          </span>
                        </div>
                      </div>

                      <div className="flex flex-wrap items-center gap-1.5 shrink-0">
                        {batStats.stragglers.length > 0 && (
                          <button
                            type="button"
                            onClick={() => onAssembleBattalion(selectedBat.id)}
                            className={`px-3 py-1.5 text-xs rounded-md flex items-center gap-1.5 whitespace-nowrap ${t.btnPrimary}`}
                          >
                            <Users className="w-3.5 h-3.5" />
                            Rally {batStats.stragglers.length} Straggler{batStats.stragglers.length > 1 ? 's' : ''}
                          </button>
                        )}
                        <button
                          type="button"
                          onClick={() =>
                            onLocateOnMap(selectedBat.name, selectedBat.coords.x, selectedBat.coords.z)
                          }
                          className={`px-2.5 py-1.5 text-xs rounded-md flex items-center gap-1.5 whitespace-nowrap ${t.btnSecondary}`}
                        >
                          <Map className="w-3.5 h-3.5 text-[#C4964C]" />
                          Locate
                        </button>
                        <button
                          type="button"
                          onClick={() => onToggleBattalionAuto(selectedBat.id)}
                          className={`px-2.5 py-1.5 text-xs rounded-md flex items-center gap-1.5 whitespace-nowrap ${
                            selectedBat.autoCommand ? t.btnPrimary : t.btnSecondary
                          }`}
                        >
                          {selectedBat.autoCommand ? (
                            <>
                              <Bot className="w-3.5 h-3.5" />
                              Follows Directive
                            </>
                          ) : (
                            <>
                              <Lock className="w-3.5 h-3.5" />
                              Player-Pinned
                            </>
                          )}
                        </button>
                        <button
                          type="button"
                          onClick={() => onDisbandBattalion(selectedBat.id)}
                          title="Disband battalion and release all regiments back to individual control"
                          className={`px-2.5 py-1.5 text-xs rounded-md whitespace-nowrap ${t.btnGhost}`}
                        >
                          Disband
                        </button>
                      </div>
                    </div>

                    {/* CONTEXTUAL WARNINGS & READINESS NOTICES */}
                    {(batStats.stragglers.length > 0 ||
                      (batMembers.length > 0 && (batStats.disorganized > 0 || batStats.avgCohesion < 60))) && (
                      <div className="mt-3 space-y-2">
                        {batStats.stragglers.length > 0 && (
                          <div className="p-2.5 rounded-md bg-[#C97B2B]/10 border border-[#C97B2B]/35 flex items-center gap-2 text-xs">
                            <AlertTriangle className="w-4 h-4 text-[#C97B2B] shrink-0" />
                            <span className={t.textPrimary}>
                              <strong>Mustering Into Formation:</strong> Waiting on{' '}
                              {batStats.stragglers.map((r) => r.name).join(', ')} to arrive within proximity before marching united.
                            </span>
                          </div>
                        )}

                        {batMembers.length > 0 && batStats.avgCohesion < 60 ? (
                          <div className="p-2.5 rounded-md bg-[#B23B3B]/10 border border-[#B23B3B]/35 flex items-center gap-2 text-xs">
                            <AlertTriangle className="w-4 h-4 text-[#B23B3B] shrink-0" />
                            <span className={t.textPrimary}>
                              <strong>Siege Locked ({batStats.avgCohesion}% Combined Cohesion):</strong>{' '}
                              Combined Cohesion is below the 60% siege threshold
                              {batStats.disorganized > 0
                                ? ` (${batStats.disorganized} disorganized ${batStats.disorganized === 1 ? 'regiment' : 'regiments'})`
                                : ''}
                              . Fall back to a friendly hold to recover or swap in fresh regiments.
                            </span>
                          </div>
                        ) : batMembers.length > 0 && batStats.disorganized > 0 ? (
                          <div className="p-2.5 rounded-md bg-[#C4964C]/12 border border-[#C4964C]/35 flex items-center gap-2 text-xs">
                            <AlertTriangle className="w-4 h-4 text-[#C4964C] shrink-0" />
                            <span className={t.textPrimary}>
                              <strong>Steady Formation Carrying {batStats.disorganized} Disorganized {batStats.disorganized === 1 ? 'Regiment' : 'Regiments'}:</strong>{' '}
                              Combined Cohesion is {batStats.avgCohesion}% (≥ 60%), so this battalion can still initiate sieges. Rotate battered units to a hold to clear Disorganized stacks.
                            </span>
                          </div>
                        ) : null}
                      </div>
                    )}
                  </div>

                  {/* Clean 4-Metric Grouped KPI Strip */}
                  <div className={`grid grid-cols-2 sm:grid-cols-4 divide-y sm:divide-y-0 sm:divide-x ${t.divider} ${t.heroStrip}`}>
                    <div className="px-4 py-2.5">
                      <div className={`text-[11px] font-medium ${t.textMuted}`}>Total Strength</div>
                      <div className="flex items-baseline gap-2 mt-0.5">
                        <span className={`text-base font-bold font-mono tabular-nums ${t.textPrimary}`}>
                          {batStats.strength} / {batStats.maxStrength}
                        </span>
                        <span className={`text-[10px] ${t.textMuted}`}>
                          {batMembers.length} {batMembers.length === 1 ? 'reg' : 'regs'}
                        </span>
                      </div>
                    </div>

                    <div className="px-4 py-2.5">
                      <div className={`text-[11px] font-medium flex items-center justify-between ${t.textMuted}`}>
                        <span>Combined Cohesion</span>
                        {batMembers.length > 0 && (
                          <span className={`font-semibold ${batStats.band.color}`}>
                            {batStats.band.label}
                          </span>
                        )}
                      </div>
                      <div className="flex items-baseline gap-2 mt-0.5">
                        <span
                          className={`text-base font-bold font-mono tabular-nums ${
                            batMembers.length > 0 ? batStats.band.color : t.textPrimary
                          }`}
                        >
                          {batMembers.length > 0 ? `${batStats.avgCohesion}%` : '—'}
                        </span>
                        <span className={`text-[10px] truncate ${t.textMuted}`}>
                          {batMembers.length === 0 ? 'Empty' : batStats.band.effect}
                        </span>
                      </div>
                    </div>

                    <div className="px-4 py-2.5">
                      <div className={`text-[11px] font-medium ${t.textMuted}`}>Combat Power</div>
                      <div className="flex items-baseline gap-2 mt-0.5">
                        <span className="text-base font-bold font-mono tabular-nums text-[#C4964C]">
                          {batStats.combatPower.toLocaleString()}
                        </span>
                        <span className={`text-[10px] ${t.textMuted}`}>Field rating</span>
                      </div>
                    </div>

                    <div className="px-4 py-2.5">
                      <div className={`text-[11px] font-medium ${t.textMuted}`}>Upkeep &amp; Order</div>
                      <div className="flex items-baseline gap-2 mt-0.5">
                        <span className="text-base font-bold font-mono tabular-nums text-[#B23B3B]">
                          -{batStats.upkeep} ◈/cyc
                        </span>
                        <span className={`text-[10px] truncate ${t.textSecondary}`}>
                          {selectedBat.order}
                        </span>
                      </div>
                    </div>
                  </div>
                </div>

                {/* TIER 2: UNIFIED 3-PANEL BATTALION WORKBENCH (NO VERTICAL SCROLL STACKING) */}
                <section className={`rounded-lg overflow-hidden ${t.workbenchCard}`}>
                  {/* Prominent 3-Panel Switcher Header + Always-Accessible Mini-Map Button */}
                  <div className={`px-4 py-2.5 flex flex-wrap items-center justify-between gap-2 ${t.workbenchHeader}`}>
                    <div className="flex flex-wrap items-center gap-1">
                      {(
                        [
                          ['roster', `Orders & Regiments (${batMembers.length})`, Users],
                          ['battlefield', 'Virtual Battlefield', Layers],
                          ['specialization', `Specializations · ${selectedBat.specialization}`, Sparkles],
                        ] as const
                      ).map(([id, label, Icon]) => {
                        const active = batPanel === id;
                        return (
                          <button
                            key={id}
                            type="button"
                            onClick={() => setBatPanel(id)}
                            className={`px-3 py-1.5 text-xs font-semibold rounded-md flex items-center gap-1.5 whitespace-nowrap transition-colors ${
                              active ? t.btnPrimary : t.btnGhost
                            }`}
                          >
                            <Icon className="w-3.5 h-3.5" />
                            {label}
                          </button>
                        );
                      })}
                    </div>

                    <button
                      type="button"
                      onClick={() => setMapPickerOpen(true)}
                      className={`px-3 py-1.5 text-xs rounded-md flex items-center gap-1.5 whitespace-nowrap shrink-0 ${t.btnSecondary}`}
                    >
                      <Map className="w-3.5 h-3.5 text-[#C4964C]" />
                      Select Regiments on Mini-Map
                    </button>
                  </div>

                  {/* PANEL 1: STANDING ORDERS + ASSIGNED REGIMENTS */}
                  {batPanel === 'roster' && (
                    <div className={`divide-y ${t.divider}`}>
                      {/* Standing Order Command Bar */}
                      <div className={`px-4 py-2.5 flex flex-wrap items-center justify-between gap-2 ${t.heroStrip}`}>
                        <div className="flex flex-wrap items-center gap-2">
                          <span className={`text-xs font-semibold ${t.textSecondary}`}>
                            Standing Order:
                          </span>
                          <select
                            aria-label="Fallback hold for battalion"
                            value={batGarrisonHold}
                            onChange={(e) => setBatGarrisonHold(e.target.value)}
                            className={`px-2.5 py-1.5 text-xs rounded-md ${t.input}`}
                          >
                            {holdings.map((h) => (
                              <option key={h.id} value={h.id}>
                                Fall Back / Garrison: {h.name}
                              </option>
                            ))}
                          </select>
                          <button
                            type="button"
                            onClick={() => {
                              const h = holdings.find((x) => x.id === batGarrisonHold);
                              onOrderBattalion(selectedBat.id, 'Garrison', h?.name);
                            }}
                            className={`px-3 py-1.5 text-xs rounded-md whitespace-nowrap ${t.btnSecondary}`}
                          >
                            Fall Back &amp; Recover
                          </button>
                          <button
                            type="button"
                            onClick={() => onOrderBattalion(selectedBat.id, 'Frontier Patrol')}
                            className={`px-3 py-1.5 text-xs rounded-md whitespace-nowrap ${t.btnSecondary}`}
                          >
                            Frontier Patrol
                          </button>
                          <button
                            type="button"
                            onClick={() => onOrderBattalion(selectedBat.id, 'Form Up')}
                            className={`px-3 py-1.5 text-xs rounded-md whitespace-nowrap ${t.btnPrimary}`}
                          >
                            Form Up on Commander
                          </button>
                        </div>
                      </div>

                      {/* Assigned Regiment Cards Grid */}
                      <div className="p-4">
                        {batMembers.length === 0 ? (
                          <div className={`text-xs text-center py-6 rounded-md ${t.well} ${t.textMuted}`}>
                            No regiments assigned to {selectedBat.name}. Click “Select Regiments on Mini-Map” above to form up nearby units.
                          </div>
                        ) : (
                          <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-3">
                            {batMembers.map((reg) => {
                              const st = STATUS_STYLE[reg.status];
                              const strPct = Math.round((reg.strength / Math.max(1, reg.maxStrength)) * 100);
                              return (
                                <div
                                  key={reg.id}
                                  className={`rounded-md p-3.5 flex flex-col justify-between gap-2.5 ${t.card}`}
                                >
                                  <div>
                                    <div className="flex items-start justify-between gap-2">
                                      <div className="min-w-0">
                                        <div className={`text-xs font-semibold truncate ${t.textPrimary}`}>
                                          {reg.name}
                                        </div>
                                        <div className={`text-[11px] mt-0.5 ${t.textMuted}`}>
                                          {reg.troopClass} · {reg.veteranRank} ·{' '}
                                          <span className={st.text}>{st.label}</span>
                                        </div>
                                      </div>
                                      <span className="font-mono text-[11px] font-bold tabular-nums text-[#B23B3B] shrink-0">
                                        -{reg.upkeepPerCycle} ◈
                                      </span>
                                    </div>

                                    <div className="mt-2.5 grid grid-cols-2 gap-2.5">
                                      <div>
                                        <div className="flex items-center justify-between text-[10px] mb-1">
                                          <span className={t.textMuted}>Strength</span>
                                          <span className={`font-mono font-semibold tabular-nums ${t.textPrimary}`}>
                                            {reg.strength}/{reg.maxStrength}
                                          </span>
                                        </div>
                                        <div className={`h-1.5 rounded-full overflow-hidden ${t.progressTrack}`}>
                                          <div
                                            className="h-full bg-[#2E8555] rounded-full"
                                            style={{ width: `${strPct}%` }}
                                          />
                                        </div>
                                      </div>

                                      <div>
                                        <div className="flex items-center justify-between text-[10px] mb-1">
                                          <span className={t.textMuted}>Cohesion</span>
                                          <span
                                            className={`font-mono font-semibold tabular-nums ${
                                              reg.cohesion < 55 ? 'text-[#C97B2B]' : t.textPrimary
                                            }`}
                                          >
                                            {reg.cohesion}%
                                          </span>
                                        </div>
                                        <div className={`h-1.5 rounded-full overflow-hidden ${t.progressTrack}`}>
                                          <div
                                            className={`h-full rounded-full ${
                                              reg.cohesion < 55 ? 'bg-[#C97B2B]' : 'bg-[#C4964C]'
                                            }`}
                                            style={{ width: `${reg.cohesion}%` }}
                                          />
                                        </div>
                                      </div>
                                    </div>

                                    {reg.disorganizedStacks > 0 && (
                                      <div className="mt-2 text-[10px] font-semibold text-[#C97B2B] flex items-center gap-1">
                                        <AlertTriangle className="w-3 h-3 shrink-0" />
                                        Disorganized ×{reg.disorganizedStacks} (-{reg.disorganizedStacks * 2} rolls)
                                      </div>
                                    )}
                                  </div>

                                  <div className={`pt-2 border-t flex items-center justify-between gap-2 ${t.divider}`}>
                                    <span className={`text-[10px] truncate ${t.textMuted}`}>
                                      {reg.stationedAt}
                                    </span>
                                    <button
                                      type="button"
                                      onClick={() => {
                                        setActiveRegId(reg.id);
                                        onSubTabChange('regiments');
                                      }}
                                      className={`px-2 py-0.5 text-[10px] font-semibold rounded shrink-0 ${t.btnSecondary}`}
                                    >
                                      Inspect
                                    </button>
                                  </div>
                                </div>
                              );
                            })}
                          </div>
                        )}
                      </div>
                    </div>
                  )}

                  {/* PANEL 2: FREEFORM VIRTUAL BATTLEFIELD & FORMATION */}
                  {batPanel === 'battlefield' && (
                    <div className="p-4 space-y-2.5">
                      <p className={`text-xs ${t.textMuted}`}>
                        Drag regiments freely anywhere relative to each other, apply formation presets, or set individual stances — no locked troop slots.
                      </p>
                      <BattalionFormationCanvas
                        themeMode={themeMode}
                        battalion={selectedBat}
                        members={batMembers}
                        onUpdatePlacements={onUpdateBattalionPlacements}
                        onRemoveRegiment={onToggleRegimentInBattalion}
                      />
                    </div>
                  )}

                  {/* PANEL 3: ALL 9 BATTALION SPECIALIZATIONS AT A GLANCE */}
                  {batPanel === 'specialization' && (
                    <div className="p-4 space-y-3">
                      <div className="flex flex-wrap items-center justify-between gap-2">
                        <p className={`text-xs ${t.textMuted}`}>
                          Purchased once per battalion and shared across all member regiments. Current doctrine:{' '}
                          <span className="font-semibold text-[#C4964C]">{selectedBat.specialization}</span>.
                        </p>
                        <span className={`text-xs font-mono tabular-nums ${t.textSecondary}`}>
                          Treasury: {treasury.toLocaleString()} ◈
                        </span>
                      </div>

                      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-2.5">
                        {BATTALION_SPECIALIZATIONS.map((sp) => {
                          const isCurrent = selectedBat.specialization === sp.id;
                          return (
                            <button
                              key={sp.id}
                              type="button"
                              disabled={isCurrent || treasury < sp.cost}
                              onClick={() => onSetBattalionSpec(selectedBat.id, sp.id, sp.cost)}
                              className={`p-3 rounded-md text-left border transition-colors disabled:opacity-65 ${
                                isCurrent
                                  ? 'border-[#C4964C] bg-[#C4964C]/14'
                                  : `${t.well} ${t.cardHover}`
                              }`}
                            >
                              <div className="flex items-center justify-between gap-2">
                                <span className={`text-xs font-semibold ${t.textPrimary}`}>
                                  {sp.id}
                                </span>
                                <span className={`font-mono text-[11px] font-semibold ${isCurrent ? 'text-[#2E8555]' : 'text-[#C4964C]'}`}>
                                  {isCurrent ? 'Active' : sp.cost === 0 ? 'Free' : `${sp.cost} ◈`}
                                </span>
                              </div>
                              <div className={`text-[11px] font-mono mt-1 ${t.textSecondary}`}>
                                {sp.combat} · Sight {sp.vision}
                              </div>
                              <p className={`text-[11px] mt-1 ${t.textMuted}`}>{sp.perk}</p>
                            </button>
                          );
                        })}
                      </div>
                    </div>
                  )}
                </section>

                {/* Mini Xaero Tactical Map Regiment Picker Modal */}
                {mapPickerOpen && (
                  <BattalionMapPickerModal
                    themeMode={themeMode}
                    battalion={selectedBat}
                    allBattalions={battalions}
                    regiments={regiments}
                    holdings={holdings}
                    convoys={convoys}
                    realms={realms}
                    onConfirmSelection={onSetBattalionRegiments}
                    onOpenFullXaeroMap={() => {
                      setMapPickerOpen(false);
                      onLocateOnMap(selectedBat.name, selectedBat.coords.x, selectedBat.coords.z);
                    }}
                    onClose={() => setMapPickerOpen(false)}
                  />
                )}
              </div>
            ) : null}
          </div>
        </div>
      )}

      {/* REGIMENTS MASTER–DETAIL (COHESION + DISORGANIZED + REAL REINFORCE RULES) */}
      {subTab === 'regiments' && (
        <div className="flex-1 flex min-h-0">
          <aside className={`w-80 shrink-0 flex flex-col border-r ${t.sidebarRail}`}>
            <div className={`p-3 border-b ${t.divider}`}>
              <div className="relative">
                <Search className={`w-3.5 h-3.5 absolute left-2.5 top-1/2 -translate-y-1/2 ${t.textMuted}`} />
                <input
                  type="text"
                  value={regSearch}
                  onChange={(e) => setRegSearch(e.target.value)}
                  placeholder="Search regiments or locations…"
                  className={`w-full pl-8 pr-2.5 py-1.5 text-xs rounded-md ${t.input}`}
                />
              </div>
            </div>

            <div className="flex-1 overflow-y-auto">
              {filteredRegiments.map((r) => {
                const selected = r.id === selectedReg?.id;
                const st = STATUS_STYLE[r.status];
                return (
                  <button
                    key={r.id}
                    type="button"
                    onClick={() => setActiveRegId(r.id)}
                    className={`w-full text-left px-3.5 py-3 transition-colors ${
                      selected ? t.listRowSelected : t.listRow
                    }`}
                  >
                    <div className="flex items-center justify-between gap-2">
                      <span className={`text-xs font-semibold truncate flex items-center gap-1.5 ${t.textPrimary}`}>
                        <span className={`w-1.5 h-1.5 rounded-full shrink-0 ${st.dot}`} />
                        <span className="truncate">{r.name}</span>
                      </span>
                      <span className={`text-[10px] font-semibold uppercase shrink-0 ${st.text}`}>
                        {st.label}
                      </span>
                    </div>
                    <div className={`text-[11px] mt-1 flex items-center justify-between ${t.textMuted}`}>
                      <span className="truncate">{r.troopClass} · {r.stationedAt}</span>
                      <span className="font-mono tabular-nums">
                        {r.strength}/{r.maxStrength}
                      </span>
                    </div>
                    {r.disorganizedStacks > 0 && (
                      <div className="mt-1 text-[10px] font-semibold text-[#C97B2B]">
                        Disorganized ×{r.disorganizedStacks} (-{r.disorganizedStacks * 2} combat roll)
                      </div>
                    )}
                  </button>
                );
              })}
            </div>
          </aside>

          <div className="flex-1 overflow-y-auto p-5">
            {selectedReg ? (
              <div className="max-w-4xl space-y-5">
                {/* TIER 1: Crown Hero Regiment Dossier + Flush 4-Metric KPI Strip */}
                <div className={`rounded-lg overflow-hidden ${t.heroCard}`}>
                  <div className="p-5">
                    <div className="flex flex-wrap items-start justify-between gap-4">
                      <div>
                        <div className={`text-[10px] uppercase tracking-widest font-semibold flex flex-wrap items-center gap-1.5 ${t.textMuted}`}>
                          <span>{selectedReg.troopClass}</span>
                          <span>·</span>
                          <span>{selectedReg.doctrine}</span>
                          <span>·</span>
                          <span>{selectedReg.veteranRank}</span>
                          <span>·</span>
                          {selectedReg.disorganizedStacks > 0 ? (
                            <span className="text-[#C97B2B]">
                              Disorganized ×{selectedReg.disorganizedStacks} (-{selectedReg.disorganizedStacks * 2} rolls)
                            </span>
                          ) : (
                            <span className="text-[#2E8555]">In Good Order</span>
                          )}
                        </div>
                        <h2 className={`text-2xl font-semibold mt-1 ${t.heading}`}>
                          {selectedReg.name}
                        </h2>
                        <div className={`text-xs mt-1 ${t.textSecondary}`}>
                          Location: <span className={`font-medium ${t.textPrimary}`}>{selectedReg.stationedAt}</span>{' '}
                          · <span className="font-mono tabular-nums">X {selectedReg.coords.x}, Z {selectedReg.coords.z}</span>
                        </div>
                      </div>

                      <div className="flex flex-wrap items-center gap-2">
                        <button
                          type="button"
                          onClick={() => {
                            const matchedTpl = regimentTemplates.find(
                              (tpl) => tpl.name === selectedReg.doctrine,
                            );
                            onCustomizeRegiment(matchedTpl?.id, selectedReg.id);
                          }}
                          className={`px-3 py-1.5 text-xs rounded-md flex items-center gap-1.5 ${t.btnSecondary}`}
                        >
                          <Hammer className="w-3.5 h-3.5 text-[#C4964C]" />
                          Customize Regiment
                        </button>

                        <button
                          type="button"
                          onClick={() =>
                            onLocateOnMap(selectedReg.name, selectedReg.coords.x, selectedReg.coords.z)
                          }
                          className={`px-3 py-1.5 text-xs rounded-md flex items-center gap-1.5 ${t.btnSecondary}`}
                        >
                          <Map className="w-3.5 h-3.5 text-[#C4964C]" />
                          Locate on Map
                        </button>

                        {selectedReg.strength < selectedReg.maxStrength && (
                          <button
                            type="button"
                            disabled={!reinforceCheck.ok}
                            title={reinforceCheck.reason}
                            onClick={() => onReinforceRegiment(selectedReg.id)}
                            className={`px-3 py-1.5 text-xs rounded-md flex items-center gap-1.5 disabled:opacity-45 ${t.btnPrimary}`}
                          >
                            <UserPlus className="w-3.5 h-3.5" />
                            {reinforceCheck.ok
                              ? `Replenish (${reinforceCheck.reason})`
                              : reinforceCheck.reason}
                          </button>
                        )}
                      </div>
                    </div>

                    {selectedReg.disorganizedStacks > 0 && (
                      <div className="mt-4 p-3 rounded-md bg-[#C97B2B]/10 border border-[#C97B2B]/35 flex items-center gap-2 text-xs">
                        <AlertTriangle className="w-4 h-4 text-[#C97B2B] shrink-0" />
                        <span className={t.textPrimary}>
                          <strong>Disorganized ({selectedReg.disorganizedStacks} withdrawal stack{selectedReg.disorganizedStacks > 1 ? 's' : ''}):</strong>{' '}
                          Suffers -{selectedReg.disorganizedStacks * 2} on combat rolls until resting at a friendly hold or supported by a Support battalion.
                        </span>
                      </div>
                    )}
                  </div>

                  {/* Flush Bottom Combat Metrics Strip */}
                  <div className={`grid grid-cols-2 sm:grid-cols-4 divide-y sm:divide-y-0 sm:divide-x ${t.divider} ${t.heroStrip}`}>
                    <div className="px-5 py-3.5">
                      <div className={`text-[10px] uppercase tracking-wider font-semibold ${t.textMuted}`}>
                        Strength
                      </div>
                      <div className={`text-lg font-bold font-mono tabular-nums mt-0.5 ${t.textPrimary}`}>
                        {selectedReg.strength} / {selectedReg.maxStrength}
                      </div>
                    </div>
                    <div className="px-5 py-3.5">
                      {(() => {
                        const regBand = getCohesionBand(selectedReg.cohesion);
                        return (
                          <>
                            <div className={`text-[10px] uppercase tracking-wider font-semibold flex items-center justify-between ${t.textMuted}`}>
                              <span>Cohesion</span>
                              <span className={`font-bold ${regBand.color}`}>{regBand.label}</span>
                            </div>
                            <div className={`text-lg font-bold font-mono tabular-nums mt-0.5 ${regBand.color}`}>
                              {selectedReg.cohesion}%
                            </div>
                            <div className={`text-[10px] ${t.textMuted}`}>
                              {regBand.effect}
                            </div>
                          </>
                        );
                      })()}
                    </div>
                    <div className="px-5 py-3.5">
                      <div className={`text-[10px] uppercase tracking-wider font-semibold ${t.textMuted}`}>
                        Sight Range
                      </div>
                      <div className={`text-lg font-bold font-mono tabular-nums flex items-center gap-1 mt-0.5 ${t.textPrimary}`}>
                        <Eye className="w-3.5 h-3.5 text-[#C4964C]" />
                        {selectedReg.sightChunks} ch
                      </div>
                    </div>
                    <div className="px-5 py-3.5">
                      <div className={`text-[10px] uppercase tracking-wider font-semibold ${t.textMuted}`}>
                        Upkeep
                      </div>
                      <div className="text-lg font-bold font-mono tabular-nums text-[#B23B3B] mt-0.5">
                        -{selectedReg.upkeepPerCycle} ◈/cyc
                      </div>
                    </div>
                  </div>
                </div>

                {/* TIER 2: Interactive Workbench — Direct Regiment Orders (or Battalion Lock Notice) */}
                <section className={`rounded-lg overflow-hidden ${t.workbenchCard}`}>
                  <div className={`px-5 py-3 flex flex-wrap items-center justify-between gap-2 ${t.workbenchHeader}`}>
                    <h3 className={`text-sm font-semibold flex items-center gap-2 ${t.heading}`}>
                      <Crosshair className="w-4 h-4 text-[#C4964C]" />
                      {selectedReg.battalionId ? 'Battalion Command Lock' : 'Individual Regiment Orders'}
                    </h3>
                    <span className={`text-[11px] ${t.textMuted}`}>
                      Battalion: <strong className={t.textPrimary}>{battalions.find((b) => b.id === selectedReg.battalionId)?.name || 'Standalone (Individual Cohesion)'}</strong>
                    </span>
                  </div>

                  <div className="p-4">
                    {selectedReg.battalionId ? (
                      (() => {
                        const parentBat = battalions.find((b) => b.id === selectedReg.battalionId);
                        return (
                          <div className={`p-3.5 rounded-md flex flex-wrap items-center justify-between gap-3 ${t.well}`}>
                            <div className="flex items-start gap-2.5 text-xs">
                              <Layers className="w-4 h-4 text-[#C4964C] shrink-0 mt-0.5" />
                              <div>
                                <div className={`font-semibold ${t.textPrimary}`}>
                                  Selected &amp; Commanded Together Inside {parentBat?.name || 'Battalion'}
                                </div>
                                <div className={`text-[11px] mt-0.5 ${t.textSecondary}`}>
                                  Formed battalions share Combined Cohesion and move as one unit until disbanded or reorganized.
                                </div>
                              </div>
                            </div>
                            <div className="flex items-center gap-2 shrink-0">
                              <button
                                type="button"
                                onClick={() => {
                                  if (parentBat) {
                                    setSelectedBatId(parentBat.id);
                                    onSubTabChange('battalions');
                                  }
                                }}
                                className={`px-3 py-1.5 text-xs rounded-md ${t.btnPrimary}`}
                              >
                                Open Battalion
                              </button>
                              <button
                                type="button"
                                onClick={() => {
                                  if (parentBat) onToggleRegimentInBattalion(parentBat.id, selectedReg.id);
                                }}
                                className={`px-2.5 py-1.5 text-xs rounded-md ${t.btnGhost}`}
                              >
                                Detach Regiment
                              </button>
                            </div>
                          </div>
                        );
                      })()
                    ) : selectedReg.status === 'escort' ? (
                      <div className={`p-3.5 rounded-md flex items-center justify-between gap-3 ${t.well}`}>
                        <div className="flex items-center gap-2.5 text-xs">
                          <Truck className="w-4 h-4 text-[#C97B2B]" />
                          <span className={t.textPrimary}>
                            Tethered to an active Trade Convoy. Detach in Economy → Trade Convoys or recall to a hold.
                          </span>
                        </div>
                        <button
                          type="button"
                          onClick={() => onOrderRegiment(selectedReg.id, 'garrison', 'Valenhearth', 'h-valenhearth')}
                          className={`px-3 py-1.5 text-xs rounded-md shrink-0 ${t.btnSecondary}`}
                        >
                          Recall to Valenhearth
                        </button>
                      </div>
                    ) : (
                      <div className="grid grid-cols-1 sm:grid-cols-3 gap-3">
                        <div className={`p-3.5 rounded-md space-y-2 ${t.card}`}>
                          <div className={`text-xs font-semibold flex items-center gap-1.5 ${t.textPrimary}`}>
                            <Shield className="w-3.5 h-3.5 text-[#2E8555]" />
                            Garrison Hold
                          </div>
                          <select
                            value={garrisonHoldChoice}
                            onChange={(e) => setGarrisonHoldChoice(e.target.value)}
                            className={`w-full px-2 py-1 text-xs rounded ${t.input}`}
                          >
                            {holdings.map((h) => (
                              <option key={h.id} value={h.id}>
                                {h.name} {h.blockaded ? '(Blockaded)' : ''}
                              </option>
                            ))}
                          </select>
                          <button
                            type="button"
                            onClick={() => {
                              const h = holdings.find((x) => x.id === garrisonHoldChoice);
                              if (h) onOrderRegiment(selectedReg.id, 'garrison', h.name, h.id);
                            }}
                            className={`w-full py-1.5 text-xs rounded ${t.btnSecondary}`}
                          >
                            Station at Hold
                          </button>
                        </div>

                        <button
                          type="button"
                          onClick={() => onOrderRegiment(selectedReg.id, 'patrol', 'Border Trade Roads')}
                          className={`p-3.5 rounded-md text-left transition-colors ${t.card} ${t.cardHover}`}
                        >
                          <div className={`text-xs font-semibold flex items-center gap-1.5 ${t.textPrimary}`}>
                            <Flag className="w-3.5 h-3.5 text-[#3B7FA6]" />
                            Patrol Roads
                          </div>
                          <div className={`text-[11px] mt-1.5 leading-relaxed ${t.textMuted}`}>
                            Sweep regional trade corridors and intercept raiders.
                          </div>
                        </button>

                        <button
                          type="button"
                          onClick={() => onOrderRegiment(selectedReg.id, 'campaign', 'Greymoor Front')}
                          className={`p-3.5 rounded-md text-left transition-colors ${t.card} ${t.cardHover}`}
                        >
                          <div className={`text-xs font-semibold flex items-center gap-1.5 ${t.textPrimary}`}>
                            <Swords className="w-3.5 h-3.5 text-[#B23B3B]" />
                            Deploy to Front
                          </div>
                          <div className={`text-[11px] mt-1.5 leading-relaxed ${t.textMuted}`}>
                            March to active war zone &amp; enemy hold blockades.
                          </div>
                        </button>
                      </div>
                    )}
                  </div>
                </section>
              </div>
            ) : null}
          </div>
        </div>
      )}

      {/* MUSTER & DOCTRINES SUBTAB */}
      {subTab === 'muster' && (
        <div className="flex-1 overflow-y-auto p-5">
          <div className="max-w-5xl mx-auto grid grid-cols-1 lg:grid-cols-12 gap-5">
            {/* TIER 2: Interactive Workbench — Recruitment Form */}
            <section className={`lg:col-span-7 rounded-lg overflow-hidden ${t.workbenchCard}`}>
              <div className={`px-5 py-3.5 flex items-center justify-between ${t.workbenchHeader}`}>
                <div>
                  <div className={`text-[10px] uppercase tracking-widest font-semibold ${t.textMuted}`}>
                    Recruitment ({regiments.length} / 16 Cap)
                  </div>
                  <h2 className={`text-lg font-semibold mt-0.5 ${t.heading}`}>
                    Muster New Regiment
                  </h2>
                </div>
                <button
                  type="button"
                  onClick={() => onCustomizeRegiment(selectedDoctrine?.id)}
                  className={`px-3 py-1.5 text-xs rounded-md flex items-center gap-1.5 ${t.btnSecondary}`}
                >
                  <Hammer className="w-3.5 h-3.5 text-[#C4964C]" />
                  Customize Regiment
                </button>
              </div>

              <div className="p-5 space-y-4">
                <div className="grid grid-cols-1 sm:grid-cols-2 gap-2.5">
                  {regimentTemplates.map((d) => {
                    const active = d.id === selectedDoctrine?.id;
                    return (
                      <button
                        key={d.id}
                        type="button"
                        onClick={() => setDoctrineId(d.id)}
                        className={`p-3 rounded-md text-left border transition-colors ${
                          active ? 'border-[#C4964C] bg-[#C4964C]/12' : `${t.card} ${t.cardHover}`
                        }`}
                      >
                        <div className="flex items-center justify-between gap-2">
                          <span className={`text-xs font-semibold ${t.textPrimary}`}>{d.name}</span>
                          <span className={`text-[10px] font-mono ${t.textMuted}`}>{d.troopClass}</span>
                        </div>
                        <div className={`text-[11px] font-mono tabular-nums mt-1 ${t.textSecondary}`}>
                          {d.soldiers} men · {d.cost.toLocaleString()} ◈
                        </div>
                      </button>
                    );
                  })}
                </div>

                <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
                  <div>
                    <label className={`block text-[10px] uppercase tracking-wider font-semibold mb-1 ${t.textMuted}`}>
                      Muster Holding
                    </label>
                    <select
                      value={musterHoldId}
                      onChange={(e) => setMusterHoldId(e.target.value)}
                      className={`w-full px-3 py-2 text-xs rounded-md ${t.input}`}
                    >
                      {holdings.map((h) => (
                        <option key={h.id} value={h.id}>
                          {h.name} (T{h.tier}){h.blockaded ? ' — BLOCKADED' : ''}
                        </option>
                      ))}
                    </select>
                  </div>
                  <div>
                    <label className={`block text-[10px] uppercase tracking-wider font-semibold mb-1 ${t.textMuted}`}>
                      Regiment Title (Optional)
                    </label>
                    <input
                      type="text"
                      value={musterName}
                      onChange={(e) => setMusterName(e.target.value)}
                      placeholder={selectedDoctrine.name}
                      className={`w-full px-3 py-2 text-xs rounded-md ${t.input}`}
                    />
                  </div>
                </div>
              </div>

              <div className={`px-5 py-3.5 flex items-center justify-between ${t.heroStrip}`}>
                <div>
                  <div className={`text-xs font-semibold ${t.textPrimary}`}>
                    Cost: <span className="font-mono tabular-nums text-[#C4964C]">{selectedDoctrine.cost.toLocaleString()} ◈</span>
                  </div>
                  <div className={`text-[11px] font-mono tabular-nums ${t.textMuted}`}>
                    {musterHold?.blockaded
                      ? 'Cannot muster at a blockaded hold'
                      : `Upkeep: -${selectedDoctrine.upkeep} ◈ / cycle`}
                  </div>
                </div>
                <button
                  type="button"
                  disabled={
                    Boolean(musterHold?.blockaded) ||
                    treasury < selectedDoctrine.cost ||
                    regiments.length >= 16
                  }
                  onClick={() => {
                    onMusterRegiment(doctrineId, musterHoldId, musterName.trim());
                    setMusterName('');
                  }}
                  className={`px-4 py-2 text-xs rounded-md disabled:opacity-40 ${t.btnPrimary}`}
                >
                  Muster Regiment
                </button>
              </div>
            </section>

            {/* TIER 3: Quiet Supporting Reference — Doctrine Composition */}
            <section className={`lg:col-span-5 rounded-lg p-5 ${t.referenceCard}`}>
              <div className={`text-[10px] uppercase tracking-widest font-semibold ${t.textMuted}`}>
                Doctrine Composition
              </div>
              <h3 className={`text-lg font-semibold mt-0.5 ${t.heading}`}>
                {selectedDoctrine.name}
              </h3>
              <p className={`text-xs mt-1.5 leading-relaxed ${t.textSecondary}`}>
                {selectedDoctrine.summary}
              </p>

              <div className={`mt-4 border-t divide-y ${t.divider}`}>
                {selectedDoctrine.slots.map((slot, i) => (
                  <div
                    key={slot}
                    className="py-2.5 text-xs flex items-center justify-between"
                  >
                    <span className={`font-medium ${t.textPrimary}`}>{slot}</span>
                    <span className={`font-mono text-[10px] ${t.textMuted}`}>Rank {i + 1}</span>
                  </div>
                ))}
              </div>
            </section>
          </div>
        </div>
      )}

      {/* WAR ROOM SUBTAB */}
      {subTab === 'war' && (
        <div className="flex-1 overflow-y-auto p-5">
          <div className="max-w-5xl mx-auto space-y-5">
            {activeWars.length === 0 ? (
              <div className={`rounded-lg p-10 text-center ${t.referenceCard}`}>
                <Shield className="w-8 h-8 mx-auto text-[#2E8555] mb-2" />
                <div className={`text-sm font-semibold ${t.heading}`}>The Realm Is at Peace</div>
                <p className={`text-xs mt-1 ${t.textMuted}`}>
                  No active wars. Diplomatic declarations are managed under Diplomacy → Foreign Realms.
                </p>
              </div>
            ) : (
              activeWars.map((enemy) => (
                <section
                  key={enemy.id}
                  className={`rounded-lg overflow-hidden ${t.heroCard} !border-t-[#B23B3B]`}
                >
                  <div className="p-5 flex flex-wrap items-start justify-between gap-4">
                    <div>
                      <div className="flex items-center gap-2 text-[10px] uppercase tracking-widest font-bold text-[#B23B3B]">
                        <span>Active War · Capital Siege Parity</span>
                        {enemy.capitalUnderSiege && (
                          <>
                            <span>·</span>
                            <span>{enemy.capitalName} Under Siege</span>
                          </>
                        )}
                      </div>
                      <h2 className={`text-2xl font-semibold mt-1 ${t.heading}`}>
                        War Against {enemy.name}
                      </h2>
                      <p className={`text-xs mt-1 ${t.textSecondary}`}>
                        Enemy Field Strength: <span className="font-mono tabular-nums font-semibold">{enemy.troops}</span> · Holdings: <span className="font-mono tabular-nums">{enemy.holdingsCount}</span>
                      </p>
                    </div>

                    <div className="flex items-center gap-2">
                      <button
                        type="button"
                        onClick={() => onSeekPeace(enemy.id)}
                        className={`px-3 py-2 text-xs rounded-md ${t.btnSecondary}`}
                      >
                        Offer White Peace
                      </button>
                      <button
                        type="button"
                        disabled={enemy.warFatigue < 60}
                        onClick={() => onPressVassalization(enemy.id)}
                        className={`px-3.5 py-2 text-xs rounded-md flex items-center gap-1.5 disabled:opacity-40 ${t.btnPrimary}`}
                      >
                        <Crown className="w-3.5 h-3.5" />
                        Demand Vassalization
                      </button>
                    </div>
                  </div>

                  <div className={`px-5 py-3.5 ${t.heroStrip}`}>
                    <div className="flex items-center justify-between text-xs mb-1.5">
                      <span className={`font-semibold ${t.textPrimary}`}>
                        Enemy War Fatigue (Vassalization unlocks at 60%+)
                      </span>
                      <span className="font-mono font-bold tabular-nums text-[#B23B3B]">
                        {enemy.warFatigue}%
                      </span>
                    </div>
                    <div className={`h-2 rounded-full overflow-hidden ${t.progressTrack}`}>
                      <div
                        className="h-full bg-[#B23B3B] rounded-full"
                        style={{ width: `${enemy.warFatigue}%` }}
                      />
                    </div>
                  </div>
                </section>
              ))
            )}
          </div>
        </div>
      )}
    </div>
  );
};
