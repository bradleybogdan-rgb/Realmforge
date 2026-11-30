import React, { useMemo, useState } from 'react';
import {
  AlertTriangle,
  Building2,
  Castle,
  ChevronDown,
  ChevronUp,
  Compass,
  Crown,
  GitBranch,
  Hammer,
  LogOut,
  Map,
  MapPin,
  PencilRuler,
  Plus,
  Search,
  Shield,
  ShieldPlus,
  Sparkles,
  Swords,
  Trash2,
  Trees,
  UserPlus,
  Users,
} from 'lucide-react';
import { HOLD_TIERS } from '../../data/holdCatalog';
import {
  INFRASTRUCTURE_TREES,
  PRIMARY_TRADITIONS,
  SECONDARY_TRADITIONS,
} from '../../data/ledgerMockData';
import type {
  GarrisonTemplate,
  HoldHeraldry,
  HoldingRecord,
  InfraCategoryId,
  KingdomMember,
  LedgerThemeMode,
  RealmSubTab,
  RegimentRecord,
  VillageRecord,
} from '../../types/ledger';
import { HeraldryShield } from './HeraldryShield';
import { getTheme } from './themeTokens';

interface RealmTabProps {
  themeMode: LedgerThemeMode;
  subTab: RealmSubTab;
  onSubTabChange: (sub: RealmSubTab) => void;
  kingdom: {
    name: string;
    color: string;
    heraldry: HoldHeraldry;
    culture: string;
    cultureName: string;
    majorTraditionId: string;
    minorTraditionId: string;
    majorTradition: string;
    minorTradition: string;
    treasury: number;
    charterSupportCount: number;
    charterRequired: number;
  };
  members: KingdomMember[];
  holdings: HoldingRecord[];
  selectedHoldId?: string | null;
  onSelectHoldId?: (id: string) => void;
  regiments: RegimentRecord[];
  villages: VillageRecord[];
  onRenameKingdom: (name: string) => void;
  onChangeColor: (color: string) => void;
  onChangeTraditions: (majorId: string, minorId: string) => void;
  onBuildInfra: (holdId: string, category: InfraCategoryId) => void;
  onUpgradeInfra: (holdId: string, infraId: string, charterId?: string) => void;
  onDeconstructInfra: (holdId: string, infraId: string) => void;
  garrisonTemplates: GarrisonTemplate[];
  onAssignGarrisonTemplate: (holdId: string, templateId: string) => void;
  onCustomizeGarrison: (hold: HoldingRecord) => void;
  onOpenCustomizer: (hold: HoldingRecord) => void;
  onMusterAtHold: (holdId: string) => void;
  onReinforceHoldGarrison: (holdId: string) => void;
  onAssignRegimentToHold: (regimentId: string, holdId: string) => void;
  onUnstationRegiment: (regimentId: string) => void;
  onInspectRegiment: (regimentId: string) => void;
  onBoostVillageStanding: (villageId: string) => void;
  onLocateOnMap: (label: string, x: number, z: number) => void;
  onJumpToConvoys: () => void;
  onNotify: (msg: string) => void;
  traditionsLocked?: boolean;
  foundingCost?: number;
  onEstablishHold?: () => void;
}

export const RealmTab: React.FC<RealmTabProps> = ({
  themeMode,
  subTab,
  onSubTabChange,
  kingdom,
  members,
  holdings,
  selectedHoldId: controlledHoldId,
  onSelectHoldId,
  regiments,
  villages,
  onRenameKingdom,
  onChangeColor,
  onChangeTraditions,
  onBuildInfra,
  onUpgradeInfra,
  onDeconstructInfra,
  garrisonTemplates,
  onAssignGarrisonTemplate,
  onCustomizeGarrison,
  onOpenCustomizer,
  onMusterAtHold,
  onReinforceHoldGarrison,
  onAssignRegimentToHold,
  onUnstationRegiment,
  onInspectRegiment,
  onBoostVillageStanding,
  onLocateOnMap,
  onJumpToConvoys,
  onNotify,
  traditionsLocked = false,
  foundingCost = 300,
  onEstablishHold,
}) => {
  const t = getTheme(themeMode);
  const [localHoldId, setLocalHoldId] = useState<string>(holdings[0]?.id || '');
  const selectedHoldId = controlledHoldId || localHoldId;
  const setSelectedHoldId = (id: string) => {
    setLocalHoldId(id);
    onSelectHoldId?.(id);
  };
  const [holdSearch, setHoldSearch] = useState('');
  const [assignRegId, setAssignRegId] = useState<string>('');
  const [infraTreeOpen, setInfraTreeOpen] = useState(false);
  const [pickingCharterForId, setPickingCharterForId] = useState<string | null>(null);
  const [confirmDeconstructId, setConfirmDeconstructId] = useState<string | null>(null);
  const [traditionPickerOpen, setTraditionPickerOpen] = useState(false);
  const [manageDrawerOpen, setManageDrawerOpen] = useState(false);
  const [renameDraft, setRenameDraft] = useState(kingdom.name);
  const [colorDraft, setColorDraft] = useState(kingdom.color);
  const [villageFilter, setVillageFilter] = useState<'all' | 'within_influence' | 'contested'>('all');

  const filteredHoldings = useMemo(() => {
    const q = holdSearch.trim().toLowerCase();
    return holdings.filter(
      (h) =>
        !q ||
        h.name.toLowerCase().includes(q) ||
        h.biomeLabel.toLowerCase().includes(q),
    );
  }, [holdings, holdSearch]);

  const selectedHold =
    holdings.find((h) => h.id === selectedHoldId) || holdings[0] || null;

  const stationedRegiments = useMemo(() => {
    if (!selectedHold) return [];
    return regiments.filter(
      (r) => r.atFriendlyHoldId === selectedHold.id && r.status === 'garrison',
    );
  }, [regiments, selectedHold]);

  const assignableRegiments = useMemo(() => {
    if (!selectedHold) return [];
    return regiments.filter(
      (r) =>
        !r.inCombat &&
        !(r.atFriendlyHoldId === selectedHold.id && r.status === 'garrison'),
    );
  }, [regiments, selectedHold]);

  const effectiveAssignRegId =
    assignableRegiments.find((r) => r.id === assignRegId)?.id ||
    assignableRegiments[0]?.id ||
    '';

  const filteredVillages = useMemo(() => {
    return villages.filter((v) =>
      villageFilter === 'all' ? true : v.status === villageFilter,
    );
  }, [villages, villageFilter]);

  const totalGarrison = holdings.reduce((s, h) => s + h.garrisonStrength, 0);
  const totalGarrisonCap = holdings.reduce((s, h) => s + h.garrisonCap, 0);
  const totalHoldNet = holdings.reduce((s, h) => s + (h.grossIncome - h.upkeep), 0);
  const underConstructionCount = holdings.filter((h) => h.underConstruction).length;

  return (
    <div className="flex-1 flex flex-col min-h-0">
      {/* Architectural Underline Subtab Bar */}
      <div className={`px-5 h-10 shrink-0 flex items-center justify-between ${t.subTabBar}`}>
        <div className="flex items-center gap-5 h-full">
          {(
            [
              ['overview', 'Overview', null],
              ['holdings', 'Your Holdings', holdings.length],
              ['villages', 'Villages & Influence', villages.length],
            ] as Array<[RealmSubTab, string, number | null]>
          ).map(([id, label, count]) => {
            const active = subTab === id;
            return (
              <button
                key={id}
                type="button"
                onClick={() => onSubTabChange(id)}
                className={`h-full px-1 text-xs font-semibold transition-colors flex items-center gap-2 whitespace-nowrap ${
                  active ? t.subTabActive : t.subTabInactive
                }`}
              >
                {label}
                {count !== null && (
                  <span className={`font-mono text-[10px] tabular-nums ${t.textMuted}`}>
                    {count}
                  </span>
                )}
              </button>
            );
          })}
        </div>

        <span className={`text-[11px] hidden sm:inline ${t.textMuted}`}>
          {subTab === 'holdings'
            ? 'All hold income auto-deposits into Treasury · Foreign territories live under Diplomacy'
            : subTab === 'villages'
              ? 'Influence radius: 512m · Village buffer: 256m'
              : 'Royal identity, traditions, and realm alerts'}
        </span>
      </div>

      {/* OVERVIEW SUBTAB */}
      {subTab === 'overview' && (
        <div className="flex-1 overflow-y-auto p-5">
          <div className="max-w-6xl mx-auto space-y-4">
            {/* TIER 1: ROYAL CROWN HERO DOSSIER (Integrated Flush KPI Strip) */}
            <section className={`rounded-lg overflow-hidden ${t.heroCard}`}>
              <div className="p-5 flex flex-wrap items-start justify-between gap-4">
                <div className="flex items-center gap-4">
                  <HeraldryShield
                    heraldry={kingdom.heraldry}
                    size="lg"
                    title={`${kingdom.name} Royal Heraldry`}
                  />
                  <div>
                    <div className={`text-[11px] font-medium ${t.textMuted}`}>
                      Sovereign Realm · {kingdom.cultureName} Architecture · Capital: Valenhearth (T3)
                    </div>
                    <h2 className={`text-2xl font-semibold mt-0.5 ${t.heading}`}>
                      {kingdom.name}
                    </h2>
                    <div className={`flex flex-wrap items-center gap-x-3 gap-y-1 mt-1 text-xs ${t.textSecondary}`}>
                      <span className="flex items-center gap-1.5">
                        <Sparkles className="w-3.5 h-3.5 text-[#C4964C]" />
                        {kingdom.majorTradition}
                      </span>
                      <span className={t.textMuted}>·</span>
                      <span className="flex items-center gap-1.5">
                        <Hammer className="w-3.5 h-3.5 text-[#C4964C]" />
                        {kingdom.minorTradition}
                      </span>
                    </div>
                  </div>
                </div>

                <button
                  type="button"
                  onClick={() => onNotify('Heraldry Studio module opened (lazy-loaded)')}
                  className={`px-3.5 py-2 rounded-md text-xs shrink-0 ${t.btnSecondary}`}
                >
                  Heraldry Studio
                </button>
              </div>

              {/* Flush 4-Metric Royal Status Strip */}
              <div className={`grid grid-cols-2 lg:grid-cols-4 divide-y lg:divide-y-0 lg:divide-x ${t.divider} ${t.heroStrip}`}>
                {[
                  { label: 'Controlled Holds', value: `${holdings.length}`, sub: `${underConstructionCount} under construction`, accent: t.textPrimary },
                  { label: 'Hold Net / Cycle', value: `+${totalHoldNet.toLocaleString()} ◈`, sub: 'Auto-deposited to Treasury', accent: 'text-[#2E8555]' },
                  { label: 'Garrison Readiness', value: `${totalGarrison} / ${totalGarrisonCap}`, sub: `${Math.round((totalGarrison / Math.max(1, totalGarrisonCap)) * 100)}% manned`, accent: t.textPrimary },
                  { label: 'Charter Support', value: `${kingdom.charterSupportCount} / ${kingdom.charterRequired}`, sub: 'Villages aligned', accent: 'text-[#C4964C]' },
                ].map((m) => (
                  <div key={m.label} className="px-5 py-3.5">
                    <div className={`text-[11px] font-medium ${t.textMuted}`}>{m.label}</div>
                    <div className={`text-xl font-bold font-mono tabular-nums mt-0.5 ${m.accent}`}>
                      {m.value}
                    </div>
                    <div className={`text-[11px] mt-0.5 ${t.textSecondary}`}>{m.sub}</div>
                  </div>
                ))}
              </div>
            </section>

            {/* ASYMMETRIC CULTURE TRADITIONS (PRIMARY + SECONDARY BUFFS & TRADE-OFFS) */}
            {(() => {
              const activePrimary =
                PRIMARY_TRADITIONS.find((tr) => tr.id === kingdom.majorTraditionId) ||
                PRIMARY_TRADITIONS[0];
              const activeSecondary =
                SECONDARY_TRADITIONS.find((tr) => tr.id === kingdom.minorTraditionId) ||
                SECONDARY_TRADITIONS[0];

              return (
                <section className={`rounded-lg overflow-hidden ${t.workbenchCard}`}>
                  <div className={`px-5 py-3 flex flex-wrap items-center justify-between gap-2 ${t.workbenchHeader}`}>
                    <div>
                      <h3 className={`text-sm font-semibold flex items-center gap-2 ${t.heading}`}>
                        <Sparkles className="w-4 h-4 text-[#C4964C]" />
                        Culture Traditions &amp; Asymmetric Playstyle
                      </h3>
                      <div className={`text-[11px] mt-0.5 ${t.textMuted}`}>
                        Substantial buffs &amp; trade-offs shaping your convoys, battalions, holds, and intrigue
                      </div>
                    </div>
                    {traditionsLocked ? (
                      <span className={`px-2.5 py-1 text-[11px] font-semibold rounded-md ${t.badgeNeutral}`}>
                        Locked at Kingdom Founding
                      </span>
                    ) : (
                      <button
                        type="button"
                        onClick={() => setTraditionPickerOpen((v) => !v)}
                        className={`px-3 py-1.5 text-xs rounded-md ${
                          traditionPickerOpen ? t.btnPrimary : t.btnSecondary
                        }`}
                      >
                        {traditionPickerOpen ? 'Close Tradition Preview' : 'Swap Tradition Build (6×6)'}
                      </button>
                    )}
                  </div>

                  <div className="p-4 grid grid-cols-1 md:grid-cols-2 gap-3.5">
                    {[
                      { label: 'Primary Tradition', spec: activePrimary },
                      { label: 'Secondary Tradition', spec: activeSecondary },
                    ].map(({ label, spec }) => (
                      <div key={spec.id} className={`rounded-md p-4 space-y-2.5 ${t.card}`}>
                        <div className="flex items-center justify-between gap-2">
                          <div>
                            <div className={`text-[10px] uppercase tracking-wider font-semibold ${t.textMuted}`}>
                              {label}
                            </div>
                            <div className={`text-sm font-semibold ${t.textPrimary}`}>
                              {spec.name}
                            </div>
                          </div>
                          <span className="text-[10px] font-semibold px-2 py-0.5 rounded bg-[#C4964C]/15 text-[#C4964C]">
                            {spec.playstyle}
                          </span>
                        </div>

                        <div className="space-y-1">
                          {spec.buffs.map((b) => (
                            <div key={b} className="text-[11px] text-[#2E8555] flex items-start gap-1.5">
                              <span className="font-bold shrink-0">+</span>
                              <span>{b}</span>
                            </div>
                          ))}
                        </div>

                        <div className={`pt-2 border-t space-y-1 ${t.divider}`}>
                          {spec.debuffs.map((d) => (
                            <div key={d} className="text-[11px] text-[#B23B3B] flex items-start gap-1.5">
                              <span className="font-bold shrink-0">−</span>
                              <span>{d}</span>
                            </div>
                          ))}
                        </div>
                      </div>
                    ))}
                  </div>

                  {traditionPickerOpen && (
                    <div className={`px-4 pb-4 pt-3 border-t space-y-3 ${t.divider} ${t.well}`}>
                      <div className="grid grid-cols-1 lg:grid-cols-2 gap-4">
                        <div className="space-y-1.5">
                          <div className={`text-[10px] uppercase tracking-wider font-bold ${t.textMuted}`}>
                            Choose Primary Tradition (Core Strategic Identity)
                          </div>
                          <div className="grid grid-cols-1 sm:grid-cols-2 gap-2">
                            {PRIMARY_TRADITIONS.map((tr) => {
                              const active = tr.id === activePrimary.id;
                              return (
                                <button
                                  key={tr.id}
                                  type="button"
                                  onClick={() => onChangeTraditions(tr.id, activeSecondary.id)}
                                  className={`p-2.5 rounded-md text-left transition-colors ${
                                    active
                                      ? 'border border-[#C4964C] bg-[#C4964C]/12'
                                      : t.card
                                  }`}
                                >
                                  <div className={`text-xs font-semibold ${t.textPrimary}`}>{tr.name}</div>
                                  <div className={`text-[10px] ${t.textMuted}`}>{tr.playstyle}</div>
                                </button>
                              );
                            })}
                          </div>
                        </div>

                        <div className="space-y-1.5">
                          <div className={`text-[10px] uppercase tracking-wider font-bold ${t.textMuted}`}>
                            Choose Secondary Tradition (Tactical &amp; Economic Twist)
                          </div>
                          <div className="grid grid-cols-1 sm:grid-cols-2 gap-2">
                            {SECONDARY_TRADITIONS.map((tr) => {
                              const active = tr.id === activeSecondary.id;
                              return (
                                <button
                                  key={tr.id}
                                  type="button"
                                  onClick={() => onChangeTraditions(activePrimary.id, tr.id)}
                                  className={`p-2.5 rounded-md text-left transition-colors ${
                                    active
                                      ? 'border border-[#C4964C] bg-[#C4964C]/12'
                                      : t.card
                                  }`}
                                >
                                  <div className={`text-xs font-semibold ${t.textPrimary}`}>{tr.name}</div>
                                  <div className={`text-[10px] ${t.textMuted}`}>{tr.playstyle}</div>
                                </button>
                              );
                            })}
                          </div>
                        </div>
                      </div>
                    </div>
                  )}
                </section>
              );
            })()}

            <div className="grid grid-cols-1 lg:grid-cols-12 gap-5">
              {/* TIER 2: PRIORITY REALM ALERTS WORKBENCH */}
              <div className="lg:col-span-7">
                <section className={`rounded-lg overflow-hidden ${t.workbenchCard}`}>
                  <div className={`px-5 py-3 flex items-center justify-between ${t.workbenchHeader}`}>
                    <h3 className={`text-sm font-semibold flex items-center gap-2 ${t.heading}`}>
                      <AlertTriangle className="w-4 h-4 text-[#C97B2B]" />
                      Actionable Realm Alerts
                    </h3>
                    <span className={`text-[11px] font-mono ${t.textMuted}`}>3 active notices</span>
                  </div>
                  <div className="p-4 space-y-2.5">
                    <div className="rounded-md p-3.5 flex items-center justify-between gap-3 bg-[#B23B3B]/10 border border-[#B23B3B]/30">
                      <div className="flex items-start gap-2.5">
                        <AlertTriangle className="w-4 h-4 text-[#B23B3B] shrink-0 mt-0.5" />
                        <div>
                          <div className={`text-xs font-semibold ${t.textPrimary}`}>
                            Ashenwatch Is Blockaded (Enemies Within 12 Chunks)
                          </div>
                          <div className={`text-[11px] mt-0.5 ${t.textSecondary}`}>
                            Mustering and regiment replenishment are paused until raiders are cleared.
                          </div>
                        </div>
                      </div>
                      <button
                        type="button"
                        onClick={() => onLocateOnMap('Ashenwatch', -120, -790)}
                        className={`px-2.5 py-1.5 text-[11px] rounded shrink-0 flex items-center gap-1 ${t.btnSecondary}`}
                      >
                        <Map className="w-3 h-3" />
                        Map
                      </button>
                    </div>

                    <div className="rounded-md p-3.5 flex items-center justify-between gap-3 bg-[#C97B2B]/10 border border-[#C97B2B]/30">
                      <div className="flex items-start gap-2.5">
                        <AlertTriangle className="w-4 h-4 text-[#C97B2B] shrink-0 mt-0.5" />
                        <div>
                          <div className={`text-xs font-semibold ${t.textPrimary}`}>
                            Greymoor Raiders Near Northern Trade Trail
                          </div>
                          <div className={`text-[11px] mt-0.5 ${t.textSecondary}`}>
                            Northern Ore &amp; Timber Train only has 1/3 escort regiments assigned.
                          </div>
                        </div>
                      </div>
                      <button
                        type="button"
                        onClick={onJumpToConvoys}
                        className={`px-2.5 py-1.5 text-[11px] rounded shrink-0 ${t.btnSecondary}`}
                      >
                        Convoys
                      </button>
                    </div>

                    <div className="rounded-md p-3.5 flex items-center justify-between gap-3 bg-[#2E8555]/10 border border-[#2E8555]/30">
                      <div className="flex items-start gap-2.5">
                        <Castle className="w-4 h-4 text-[#2E8555] shrink-0 mt-0.5" />
                        <div>
                          <div className={`text-xs font-semibold ${t.textPrimary}`}>
                            2 Holds Ready for Custom Layout Blueprints
                          </div>
                          <div className={`text-[11px] mt-0.5 ${t.textSecondary}`}>
                            Brineford Haven and Ashenwatch still use default culture templates.
                          </div>
                        </div>
                      </div>
                      <button
                        type="button"
                        onClick={() => {
                          setSelectedHoldId('h-brineford');
                          onSubTabChange('holdings');
                        }}
                        className={`px-2.5 py-1.5 text-[11px] rounded shrink-0 ${t.btnSecondary}`}
                      >
                        Holdings
                      </button>
                    </div>
                  </div>
                </section>
              </div>

              {/* TIER 3: QUIET REFERENCE SIDEBAR (COURT & SETTINGS) */}
              <div className="lg:col-span-5 space-y-4">
                <section className={`rounded-lg p-5 ${t.referenceCard}`}>
                  <div className="flex items-center justify-between mb-3">
                    <h3 className={`text-sm font-semibold flex items-center gap-2 ${t.heading}`}>
                      <Users className="w-4 h-4 text-[#C4964C]" />
                      Court &amp; Members
                    </h3>
                    <button
                      type="button"
                      onClick={() => onNotify('Player invitation sent via local bridge')}
                      className={`px-2.5 py-1 rounded text-[11px] ${t.btnSecondary}`}
                    >
                      + Invite Player
                    </button>
                  </div>

                  <div className={`divide-y ${t.divider}`}>
                    {members.map((m) => (
                      <div key={m.id} className="py-2.5 flex items-center justify-between">
                        <div className="flex items-center gap-2.5">
                          <span className={`text-xs font-semibold ${t.textPrimary}`}>{m.name}</span>
                          <span className={`text-[10px] ${m.online ? 'text-[#2E8555]' : t.textMuted}`}>
                            {m.online ? 'Online' : 'Offline'}
                          </span>
                        </div>
                        <span className={`text-xs ${t.textSecondary}`}>
                          {m.role}
                        </span>
                      </div>
                    ))}
                  </div>
                </section>

                <section className={`rounded-lg overflow-hidden ${t.referenceCard}`}>
                  <button
                    type="button"
                    onClick={() => setManageDrawerOpen((v) => !v)}
                    className="w-full px-5 py-3.5 flex items-center justify-between text-left"
                  >
                    <div>
                      <div className={`text-xs font-semibold ${t.textPrimary}`}>
                        Manage Realm Settings
                      </div>
                      <div className={`text-[11px] ${t.textMuted}`}>
                        Rename kingdom, adjust banner color, or step down
                      </div>
                    </div>
                    {manageDrawerOpen ? (
                      <ChevronUp className={`w-4 h-4 ${t.textMuted}`} />
                    ) : (
                      <ChevronDown className={`w-4 h-4 ${t.textMuted}`} />
                    )}
                  </button>

                  {manageDrawerOpen && (
                    <div className={`px-5 pb-4 pt-3 border-t space-y-3 ${t.divider}`}>
                      <div>
                        <label className={`block text-[10px] uppercase tracking-wider font-semibold mb-1 ${t.textMuted}`}>
                          Kingdom Display Name
                        </label>
                        <div className="flex gap-2">
                          <input
                            type="text"
                            value={renameDraft}
                            onChange={(e) => setRenameDraft(e.target.value)}
                            className={`flex-1 px-2.5 py-1.5 text-xs rounded-md ${t.input}`}
                          />
                          <button
                            type="button"
                            onClick={() => {
                              if (renameDraft.trim()) onRenameKingdom(renameDraft.trim());
                            }}
                            className={`px-3 py-1.5 text-xs rounded-md ${t.btnPrimary}`}
                          >
                            Apply
                          </button>
                        </div>
                      </div>

                      <div className="flex items-center justify-between gap-2">
                        <div>
                          <div className={`text-[10px] uppercase tracking-wider font-semibold ${t.textMuted}`}>
                            Banner Color
                          </div>
                          <div className={`text-[11px] font-mono ${t.textSecondary}`}>{colorDraft}</div>
                        </div>
                        <div className="flex items-center gap-2">
                          <input
                            type="color"
                            value={colorDraft}
                            onChange={(e) => setColorDraft(e.target.value)}
                            className="w-8 h-7 rounded cursor-pointer border-0 bg-transparent"
                          />
                          <button
                            type="button"
                            onClick={() => onChangeColor(colorDraft)}
                            className={`px-2.5 py-1 text-xs rounded-md ${t.btnSecondary}`}
                          >
                            Set Color
                          </button>
                        </div>
                      </div>
                    </div>
                  )}
                </section>
              </div>
            </div>
          </div>
        </div>
      )}

      {/* HOLDINGS SUBTAB — RECESSED RAIL + CROWN HERO DOSSIER + WORKBENCH */}
      {subTab === 'holdings' && (
        <div className="flex-1 flex min-h-0">
          <aside className={`w-80 shrink-0 flex flex-col border-r ${t.sidebarRail}`}>
            <div className={`p-3 border-b ${t.divider} flex items-center gap-2`}>
              <div className="relative flex-1 min-w-0">
                <Search className={`w-3.5 h-3.5 absolute left-2.5 top-1/2 -translate-y-1/2 ${t.textMuted}`} />
                <input
                  type="text"
                  value={holdSearch}
                  onChange={(e) => setHoldSearch(e.target.value)}
                  placeholder="Filter your holdings…"
                  className={`w-full pl-8 pr-2.5 py-1.5 text-xs rounded-md ${t.input}`}
                />
              </div>
              {onEstablishHold && (
                <button
                  type="button"
                  onClick={onEstablishHold}
                  title={`Establish a new holding on Xaero's World Map (${foundingCost} emeralds)`}
                  aria-label="Establish new holding"
                  className={`w-8 h-8 shrink-0 rounded-md flex items-center justify-center ${t.btnPrimary}`}
                >
                  <Plus className="w-4 h-4" />
                </button>
              )}
            </div>

            <div className="flex-1 overflow-y-auto">
              {filteredHoldings.map((h) => {
                const selected = h.id === selectedHold?.id;
                const net = h.grossIncome - h.upkeep;
                return (
                  <button
                    key={h.id}
                    type="button"
                    onClick={() => setSelectedHoldId(h.id)}
                    className={`w-full text-left px-3.5 py-3 transition-colors flex items-center gap-3 ${
                      selected ? t.listRowSelected : t.listRow
                    }`}
                  >
                    <HeraldryShield
                      heraldry={kingdom.heraldry}
                      size="sm"
                      title={`${kingdom.name} Heraldry`}
                    />
                    <div className="min-w-0 flex-1">
                      <div className="flex items-center justify-between gap-2">
                        <div className="flex items-center gap-1.5 min-w-0">
                          <span className={`text-xs font-semibold truncate ${t.textPrimary}`}>
                            {h.name}
                          </span>
                          {h.isCapital && (
                            <span className="text-[9px] uppercase tracking-wider font-bold text-[#C4964C] shrink-0">
                              Capital
                            </span>
                          )}
                        </div>
                        <span className="font-mono text-[11px] tabular-nums text-[#2E8555] font-semibold shrink-0">
                          +{net}/cyc
                        </span>
                      </div>
                      <div className={`flex items-center justify-between mt-0.5 text-[11px] ${t.textMuted}`}>
                        <span className="truncate">
                          Tier {h.tier} · {h.biomeLabel}
                        </span>
                        {h.blockaded && (
                          <span className="text-[10px] font-semibold text-[#B23B3B] shrink-0">
                            Blockaded
                          </span>
                        )}
                      </div>
                    </div>
                  </button>
                );
              })}
            </div>
          </aside>

          <div className="flex-1 overflow-y-auto p-4">
            {selectedHold ? (
              <div className="w-full max-w-7xl space-y-4">
                {/* TIER 1: COMPACT SELECTED HOLD HERO */}
                <div className={`rounded-lg overflow-hidden ${t.heroCard}`}>
                  <div className="p-4">
                    <div className="flex flex-wrap items-center justify-between gap-3">
                      <div className="flex items-center gap-3.5 min-w-0">
                        <HeraldryShield
                          heraldry={kingdom.heraldry}
                          size="lg"
                          title={`${kingdom.name} Heraldry`}
                          className="shrink-0"
                        />
                        <div className="min-w-0">
                          <div className={`text-xs flex flex-wrap items-center gap-1.5 ${t.textMuted}`}>
                            <span>
                              Tier {selectedHold.tier}{' '}
                              {selectedHold.isCapital ? 'Capital Citadel' : 'Regional Hold'}
                            </span>
                            <span aria-hidden="true">·</span>
                            <span className="capitalize">{selectedHold.culture}</span>
                            <span aria-hidden="true">·</span>
                            <span>{selectedHold.biomeLabel}</span>
                            {selectedHold.blockaded && (
                              <>
                                <span aria-hidden="true">·</span>
                                <span className="font-semibold text-[#B23B3B]">Blockaded</span>
                              </>
                            )}
                          </div>
                          <div className="flex flex-wrap items-baseline gap-3 mt-0.5">
                            <h2 className={`text-xl font-semibold ${t.heading}`}>
                              {selectedHold.name}
                            </h2>
                            <span className={`flex items-center gap-1 text-xs font-mono tabular-nums ${t.textSecondary}`}>
                              <MapPin className="w-3.5 h-3.5 text-[#C4964C]" />
                              X {selectedHold.coords.x}, Z {selectedHold.coords.z}
                            </span>
                          </div>
                        </div>
                      </div>

                      <div className="flex flex-wrap items-center gap-2 shrink-0">
                        <button
                          type="button"
                          onClick={() =>
                            onLocateOnMap(selectedHold.name, selectedHold.coords.x, selectedHold.coords.z)
                          }
                          className={`px-3 py-1.5 text-xs rounded-md flex items-center gap-1.5 whitespace-nowrap shrink-0 ${t.btnSecondary}`}
                        >
                          <Map className="w-3.5 h-3.5 text-[#C4964C]" />
                          Locate
                        </button>
                        <button
                          type="button"
                          disabled={selectedHold.blockaded}
                          title={
                            selectedHold.blockaded
                              ? 'Cannot muster at a blockaded hold'
                              : `Jump to Military → Muster with ${selectedHold.name} selected`
                          }
                          onClick={() => onMusterAtHold(selectedHold.id)}
                          className={`px-3 py-1.5 text-xs rounded-md flex items-center gap-1.5 whitespace-nowrap shrink-0 disabled:opacity-45 ${t.btnSecondary}`}
                        >
                          <Swords className="w-3.5 h-3.5 text-[#C4964C]" />
                          Muster Regiment
                        </button>
                        <button
                          type="button"
                          onClick={() => onOpenCustomizer(selectedHold)}
                          className={`px-3.5 py-1.5 text-xs rounded-md flex items-center gap-1.5 whitespace-nowrap shrink-0 ${t.btnPrimary}`}
                        >
                          <PencilRuler className="w-3.5 h-3.5" />
                          Customize Hold
                        </button>
                      </div>
                    </div>

                    {selectedHold.blockaded && (
                      <div className="mt-3 p-2.5 rounded-md bg-[#B23B3B]/10 border border-[#B23B3B]/35 flex items-center gap-2 text-xs">
                        <AlertTriangle className="w-4 h-4 text-[#B23B3B] shrink-0" />
                        <span className={t.textPrimary}>
                          <strong>Hold Blockaded:</strong> Enemy regiments detected within 12 chunks. Mustering, regiment replenishment, and garrison upgrades are halted until cleared.
                        </span>
                      </div>
                    )}

                    {selectedHold.underConstruction && (
                      <div className="mt-3 pt-2.5 border-t border-dashed border-[#C4964C]/35">
                        <div className="flex items-center justify-between text-xs mb-1">
                          <span className={`font-semibold flex items-center gap-1.5 ${t.textPrimary}`}>
                            <Hammer className="w-3.5 h-3.5 text-[#C4964C]" />
                            Active Construction: {selectedHold.underConstruction.project}
                          </span>
                          <span className={`font-mono text-[11px] tabular-nums ${t.textSecondary}`}>
                            {selectedHold.underConstruction.progressPct}% · {selectedHold.underConstruction.cyclesLeft} cycles left
                          </span>
                        </div>
                        <div className={`h-1.5 rounded-full overflow-hidden ${t.progressTrack}`}>
                          <div
                            className="h-full bg-[#C4964C] rounded-full"
                            style={{ width: `${selectedHold.underConstruction.progressPct}%` }}
                          />
                        </div>
                      </div>
                    )}
                  </div>

                  {/* Flush Bottom KPI Strip */}
                  <div className={`grid grid-cols-1 sm:grid-cols-3 divide-y sm:divide-y-0 sm:divide-x ${t.divider} ${t.heroStrip}`}>
                    <div className="px-4 py-2.5">
                      <div className={`text-[11px] font-medium ${t.textMuted}`}>Auto-Deposited Net</div>
                      <div className="flex items-baseline gap-2 mt-0.5">
                        <span className="text-base font-bold font-mono tabular-nums text-[#2E8555]">
                          +{selectedHold.grossIncome - selectedHold.upkeep} ◈/cyc
                        </span>
                        <span className={`text-[10px] font-mono tabular-nums ${t.textMuted}`}>
                          (+{selectedHold.grossIncome} / -{selectedHold.upkeep})
                        </span>
                      </div>
                    </div>
                    <div className="px-4 py-2.5">
                      <div className={`text-[11px] font-medium ${t.textMuted}`}>Hold Garrison</div>
                      <div className="flex items-baseline gap-2 mt-0.5">
                        <span className={`text-base font-bold font-mono tabular-nums ${t.textPrimary}`}>
                          {selectedHold.garrisonStrength} / {selectedHold.garrisonCap}
                        </span>
                        <span className={`text-[10px] ${t.textMuted}`}>
                          +{stationedRegiments.length} stationed {stationedRegiments.length === 1 ? 'reg' : 'regs'}
                        </span>
                      </div>
                    </div>
                    <div className="px-4 py-2.5">
                      <div className={`text-[11px] font-medium ${t.textMuted}`}>Development</div>
                      <div className="flex items-baseline gap-2 mt-0.5">
                        <span className={`text-base font-bold font-mono tabular-nums ${t.textPrimary}`}>
                          {selectedHold.development} / 100
                        </span>
                        <span className={`text-[10px] ${t.textMuted}`}>Territorial index</span>
                      </div>
                    </div>
                  </div>
                </div>

                {/* TIER 2: SIDE-BY-SIDE GARRISON (LEFT 5 COLS) + INFRASTRUCTURE (RIGHT 7 COLS) */}
                <div className="grid grid-cols-1 xl:grid-cols-12 gap-4 items-start">
                  {/* LEFT COLUMN: DECLUTTERED HOLD GARRISON & STATIONED FORCES */}
                  <section className={`xl:col-span-5 rounded-lg overflow-hidden ${t.workbenchCard}`}>
                    <div className={`px-4 py-2.5 flex items-center justify-between gap-2 ${t.workbenchHeader}`}>
                      <h3 className={`text-sm font-semibold flex items-center gap-2 ${t.heading}`}>
                        <Shield className="w-4 h-4 text-[#2E8555]" />
                        Hold Garrison
                      </h3>
                      <button
                        type="button"
                        onClick={() => onCustomizeGarrison(selectedHold)}
                        className={`px-2.5 py-1 text-[11px] rounded-md flex items-center gap-1.5 whitespace-nowrap shrink-0 ${t.btnSecondary}`}
                      >
                        <Shield className="w-3 h-3 text-[#C4964C]" />
                        Customize Garrison
                      </button>
                    </div>

                    <div className={`divide-y ${t.divider}`}>
                      {/* ZONE 1: PERMANENT HOLD WATCH */}
                      {(() => {
                        const activeGarTpl =
                          garrisonTemplates.find((g) => g.id === selectedHold.garrisonTemplateId) ||
                          garrisonTemplates[0];
                        const reinforceCost = activeGarTpl?.reinforceCostPer6 ?? 150;
                        const watchPct = Math.min(
                          100,
                          Math.round(
                            (selectedHold.garrisonStrength / Math.max(1, selectedHold.garrisonCap)) * 100,
                          ),
                        );

                        return (
                          <div className="p-4 space-y-3">
                            <div>
                              <div className="flex items-center justify-between text-xs mb-1.5">
                                <span className={`font-semibold ${t.textPrimary}`}>
                                  Hold Garrison
                                </span>
                                <span className="font-mono font-semibold tabular-nums text-[#2E8555]">
                                  {selectedHold.garrisonStrength} / {selectedHold.garrisonCap} men
                                </span>
                              </div>
                              <div className={`h-1.5 rounded-full overflow-hidden ${t.progressTrack}`}>
                                <div
                                  className="h-full bg-[#2E8555] rounded-full transition-all"
                                  style={{ width: `${watchPct}%` }}
                                />
                              </div>
                            </div>

                            {/* Clean 2-Control Row: Loadout Select + Reinforce Button */}
                            <div className="flex items-center gap-2">
                              {activeGarTpl && (
                                <select
                                  aria-label="Hold Garrison Loadout"
                                  value={activeGarTpl.id}
                                  onChange={(e) =>
                                    onAssignGarrisonTemplate(selectedHold.id, e.target.value)
                                  }
                                  className={`flex-1 min-w-0 px-2.5 py-1.5 text-xs rounded-md ${t.input}`}
                                >
                                  {garrisonTemplates.map((gt) => (
                                    <option key={gt.id} value={gt.id}>
                                      {gt.name} (+{gt.siegeDefenseBonus}% Siege Def)
                                    </option>
                                  ))}
                                </select>
                              )}

                              <button
                                type="button"
                                disabled={
                                  selectedHold.blockaded ||
                                  selectedHold.garrisonStrength >= selectedHold.garrisonCap ||
                                  kingdom.treasury < reinforceCost
                                }
                                onClick={() => onReinforceHoldGarrison(selectedHold.id)}
                                className={`px-3 py-1.5 text-xs rounded-md flex items-center gap-1.5 whitespace-nowrap shrink-0 disabled:opacity-45 ${t.btnPrimary}`}
                              >
                                <UserPlus className="w-3.5 h-3.5" />
                                {selectedHold.garrisonStrength >= selectedHold.garrisonCap
                                  ? 'Full'
                                  : selectedHold.blockaded
                                    ? 'Blockaded'
                                    : `+6 Watch (${reinforceCost} ◈)`}
                              </button>
                            </div>

                            {activeGarTpl && (
                              <div className={`text-[11px] flex flex-wrap items-center gap-x-2 gap-y-0.5 ${t.textMuted}`}>
                                <span className="font-medium text-[#2E8555]">
                                  +{activeGarTpl.siegeDefenseBonus}% Siege Defense
                                </span>
                                <span aria-hidden="true">·</span>
                                <span className="font-mono text-[10px]">
                                  {activeGarTpl.unitSlots.map((u) => `${u.count}% ${u.roleName}`).join(' · ')}
                                </span>
                              </div>
                            )}
                          </div>
                        );
                      })()}

                      {/* ZONE 2: STATIONED REGIMENTS */}
                      <div className="p-4 space-y-2.5">
                        <div className="flex items-center justify-between gap-2">
                          <span className={`text-xs font-semibold ${t.textPrimary}`}>
                            Stationed Regiments ({stationedRegiments.length})
                          </span>
                          <span className={`text-[10px] ${t.textMuted}`}>
                            Recovers cohesion &amp; clears Disorganized
                          </span>
                        </div>

                        {stationedRegiments.length === 0 ? (
                          <div className={`text-xs py-2.5 px-3 rounded-md ${t.well} ${t.textMuted}`}>
                            No standing regiments stationed here. Station a field regiment below or muster one at this hold.
                          </div>
                        ) : (
                          <div className={`divide-y border rounded-md overflow-hidden ${t.divider} ${t.well}`}>
                            {stationedRegiments.map((reg) => (
                              <div
                                key={reg.id}
                                className="px-3 py-2 flex items-center justify-between gap-2 text-xs"
                              >
                                <div className="min-w-0">
                                  <div className={`font-semibold truncate ${t.textPrimary}`}>
                                    {reg.name}
                                  </div>
                                  <div className={`text-[10px] font-mono tabular-nums ${t.textMuted}`}>
                                    {reg.strength}/{reg.maxStrength} men · {reg.cohesion}% cohesion
                                  </div>
                                </div>
                                <div className="flex items-center gap-1.5 shrink-0">
                                  <button
                                    type="button"
                                    onClick={() => onInspectRegiment(reg.id)}
                                    className={`px-2 py-1 text-[11px] rounded whitespace-nowrap ${t.btnSecondary}`}
                                  >
                                    Inspect
                                  </button>
                                  <button
                                    type="button"
                                    onClick={() => onUnstationRegiment(reg.id)}
                                    title={`Release ${reg.name} from garrison duty into Field Reserve`}
                                    className={`p-1.5 rounded ${t.btnGhost}`}
                                  >
                                    <LogOut className="w-3.5 h-3.5" />
                                  </button>
                                </div>
                              </div>
                            ))}
                          </div>
                        )}

                        {assignableRegiments.length > 0 && (
                          <div className="pt-1 flex items-center gap-2">
                            <select
                              aria-label="Select regiment to garrison hold"
                              value={effectiveAssignRegId}
                              onChange={(e) => setAssignRegId(e.target.value)}
                              className={`flex-1 min-w-0 px-2.5 py-1.5 text-xs rounded-md ${t.input}`}
                            >
                              {assignableRegiments.map((r) => (
                                <option key={r.id} value={r.id}>
                                  {r.name} ({r.strength}/{r.maxStrength} · {r.stationedAt})
                                </option>
                              ))}
                            </select>
                            <button
                              type="button"
                              disabled={!effectiveAssignRegId}
                              onClick={() => {
                                if (effectiveAssignRegId) {
                                  onAssignRegimentToHold(effectiveAssignRegId, selectedHold.id);
                                }
                              }}
                              className={`px-3 py-1.5 text-xs rounded-md flex items-center gap-1.5 whitespace-nowrap shrink-0 ${t.btnSecondary}`}
                            >
                              <ShieldPlus className="w-3.5 h-3.5 text-[#2E8555]" />
                              Station
                            </button>
                          </div>
                        )}
                      </div>
                    </div>
                  </section>

                  {/* RIGHT COLUMN: HOLD INFRASTRUCTURE & BUILD TREES (VISIBLE AT A GLANCE) */}
                  {(() => {
                    const maxSlots = (HOLD_TIERS[selectedHold.tier] ?? HOLD_TIERS[1]).defaultSlots;
                    const usedSlots = (selectedHold.infrastructure ?? []).length;
                    const openSlots = Math.max(0, maxSlots - usedSlots);

                    return (
                      <section className={`xl:col-span-7 rounded-lg overflow-hidden ${t.workbenchCard}`}>
                        <div className={`px-4 py-2.5 flex flex-wrap items-center justify-between gap-2 ${t.workbenchHeader}`}>
                          <div className="flex items-baseline gap-2.5 min-w-0">
                            <h3 className={`text-sm font-semibold flex items-center gap-2 ${t.heading}`}>
                              <Building2 className="w-4 h-4 text-[#C4964C]" />
                              Hold Infrastructure
                            </h3>
                            <span className={`text-[11px] font-mono tabular-nums ${t.textMuted}`}>
                              Slots {usedSlots}/{maxSlots} · -15% Mason discount
                            </span>
                          </div>

                          <button
                            type="button"
                            onClick={() => setInfraTreeOpen((v) => !v)}
                            className={`px-2.5 py-1 text-[11px] rounded-md flex items-center gap-1.5 whitespace-nowrap shrink-0 ${
                              infraTreeOpen ? t.btnPrimary : t.btnSecondary
                            }`}
                          >
                            <GitBranch className="w-3.5 h-3.5" />
                            {infraTreeOpen ? 'Hide Build Trees' : 'Build Trees (7)'}
                          </button>
                        </div>

                        {/* BUILT INFRASTRUCTURE SLOTS */}
                        <div className={`divide-y ${t.divider}`}>
                          {selectedHold.infrastructure.map((inf) => {
                            const maxed = inf.level >= inf.maxLevel;
                            const tree = INFRASTRUCTURE_TREES.find((tr) => tr.category === inf.category);
                            const isFoundation = inf.level === 1 && !inf.charterId;
                            const isPickingCharter = pickingCharterForId === inf.id;
                            const isConfirmingDeconstruct = confirmDeconstructId === inf.id;
                            const salvageRefund = Math.round(inf.investedCost * 0.5);

                            return (
                              <div key={inf.id} className="px-4 py-3 space-y-2">
                                <div className="flex flex-wrap items-center justify-between gap-2.5">
                                  <div className="min-w-0 flex-1">
                                    <div className="flex flex-wrap items-center gap-1.5 text-xs">
                                      <span className={`font-semibold ${t.textPrimary}`}>
                                        {inf.name}
                                      </span>
                                      <span aria-hidden="true" className={t.textMuted}>·</span>
                                      <span
                                        className="text-[11px] font-semibold capitalize"
                                        style={{ color: tree?.accent || '#C4964C' }}
                                      >
                                        {inf.category}
                                      </span>
                                      <span aria-hidden="true" className={t.textMuted}>·</span>
                                      <span className={`text-[11px] font-mono tabular-nums ${t.textMuted}`}>
                                        Lv. {inf.level}/{inf.maxLevel}
                                      </span>
                                      {isFoundation && (
                                        <>
                                          <span aria-hidden="true" className={t.textMuted}>·</span>
                                          <span className="text-[11px] font-medium text-[#C97B2B]">
                                            Branches at Lv. 2
                                          </span>
                                        </>
                                      )}
                                    </div>
                                    <p className={`text-[11px] mt-0.5 ${t.textSecondary}`}>{inf.effect}</p>
                                  </div>

                                  <div className="flex items-center gap-1.5 shrink-0">
                                    {!isConfirmingDeconstruct ? (
                                      <button
                                        type="button"
                                        disabled={selectedHold.blockaded}
                                        onClick={() => {
                                          setConfirmDeconstructId(inf.id);
                                          setPickingCharterForId(null);
                                        }}
                                        title="Deconstruct to free slot and recover 50% emerald salvage"
                                        className={`p-1.5 rounded-md disabled:opacity-40 ${t.btnGhost}`}
                                      >
                                        <Trash2 className="w-3.5 h-3.5 text-[#B23B3B]" />
                                      </button>
                                    ) : (
                                      <div className="flex items-center gap-1">
                                        <button
                                          type="button"
                                          onClick={() => {
                                            onDeconstructInfra(selectedHold.id, inf.id);
                                            setConfirmDeconstructId(null);
                                          }}
                                          className="px-2 py-1 text-[11px] font-semibold rounded bg-[#B23B3B] text-white hover:bg-[#993030] whitespace-nowrap"
                                        >
                                          Confirm (+{salvageRefund} ◈)
                                        </button>
                                        <button
                                          type="button"
                                          onClick={() => setConfirmDeconstructId(null)}
                                          className={`px-2 py-1 text-[11px] rounded ${t.btnGhost}`}
                                        >
                                          Cancel
                                        </button>
                                      </div>
                                    )}

                                    <span className="text-xs font-mono font-semibold tabular-nums text-[#C4964C] min-w-[48px] text-right">
                                      {maxed ? 'Max' : `${inf.upgradeCost} ◈`}
                                    </span>

                                    {isFoundation && tree ? (
                                      <button
                                        type="button"
                                        disabled={selectedHold.blockaded || kingdom.treasury < inf.upgradeCost}
                                        onClick={() => {
                                          setPickingCharterForId(isPickingCharter ? null : inf.id);
                                          setConfirmDeconstructId(null);
                                        }}
                                        className={`px-2.5 py-1.5 text-xs rounded-md flex items-center gap-1 whitespace-nowrap disabled:opacity-40 ${t.btnPrimary}`}
                                      >
                                        <GitBranch className="w-3 h-3" />
                                        {selectedHold.blockaded
                                          ? 'Blockaded'
                                          : isPickingCharter
                                            ? 'Close'
                                            : 'Choose Charter'}
                                      </button>
                                    ) : (
                                      <button
                                        type="button"
                                        disabled={maxed || selectedHold.blockaded || kingdom.treasury < inf.upgradeCost}
                                        onClick={() => onUpgradeInfra(selectedHold.id, inf.id)}
                                        className={`px-2.5 py-1.5 text-xs rounded-md whitespace-nowrap disabled:opacity-40 ${
                                          maxed ? t.btnGhost : t.btnSecondary
                                        }`}
                                      >
                                        {maxed ? 'Maxed' : selectedHold.blockaded ? 'Blockaded' : 'Upgrade'}
                                      </button>
                                    )}
                                  </div>
                                </div>

                                {/* INLINE CHARTER BRANCH PICKER WHEN UPGRADING LV. 1 -> LV. 2 */}
                                {isPickingCharter && tree && (
                                  <div className={`p-3 rounded-md space-y-2 ${t.well}`}>
                                    <div className="flex items-center justify-between text-[11px]">
                                      <span className={`font-semibold flex items-center gap-1.5 ${t.textPrimary}`}>
                                        <GitBranch className="w-3.5 h-3.5 text-[#C4964C]" />
                                        Select Lv. 2 Charter Branch for {tree.name} ({inf.upgradeCost} ◈)
                                      </span>
                                      <span className={t.textMuted}>Permanent until deconstructed</span>
                                    </div>
                                    <div className="grid grid-cols-1 md:grid-cols-3 gap-2">
                                      {tree.charters.map((ch) => (
                                        <button
                                          key={ch.id}
                                          type="button"
                                          onClick={() => {
                                            onUpgradeInfra(selectedHold.id, inf.id, ch.id);
                                            setPickingCharterForId(null);
                                          }}
                                          className={`p-2.5 rounded-md text-left transition-colors ${t.card} hover:border-[#C4964C]`}
                                        >
                                          <div className={`text-xs font-semibold ${t.textPrimary}`}>
                                            {ch.name}
                                          </div>
                                          <div className={`text-[11px] mt-0.5 ${t.textMuted}`}>
                                            {ch.summary}
                                          </div>
                                          <div className="text-[11px] mt-1 font-medium text-[#2E8555]">
                                            {ch.perLevelEffect}
                                          </div>
                                        </button>
                                      ))}
                                    </div>
                                  </div>
                                )}
                              </div>
                            );
                          })}

                          {/* OPEN INFRASTRUCTURE SLOTS PROMPT */}
                          {openSlots > 0 && (
                            <div className="px-4 py-2.5 flex flex-wrap items-center justify-between gap-2">
                              <div className={`text-xs ${t.textMuted}`}>
                                <span className={`font-semibold ${t.textPrimary}`}>
                                  {openSlots} Open {openSlots === 1 ? 'Slot' : 'Slots'}
                                </span>{' '}
                                available in {selectedHold.name}
                              </div>
                              <button
                                type="button"
                                disabled={selectedHold.blockaded}
                                onClick={() => setInfraTreeOpen(true)}
                                className={`px-3 py-1.5 text-xs rounded-md flex items-center gap-1.5 whitespace-nowrap disabled:opacity-45 ${t.btnPrimary}`}
                              >
                                <Plus className="w-3.5 h-3.5" />
                                Construct Infrastructure
                              </button>
                            </div>
                          )}
                        </div>

                        {/* FULL 7-CATEGORY INFRASTRUCTURE BUILD TREES BROWSER */}
                        {infraTreeOpen && (
                          <div className={`p-4 border-t space-y-3 ${t.divider} ${t.well}`}>
                            <div className="flex flex-wrap items-center justify-between gap-2">
                              <div>
                                <div className={`text-xs font-semibold flex items-center gap-1.5 ${t.textPrimary}`}>
                                  <GitBranch className="w-3.5 h-3.5 text-[#C4964C]" />
                                  Infrastructure Build Trees (7 Paths · 21 Charters)
                                </div>
                                <div className={`text-[11px] ${t.textMuted}`}>
                                  Starts at Lv. 1 Foundation, then branches into 1 of 3 Charters at Lv. 2.
                                </div>
                              </div>
                              <span className={`text-[11px] font-mono tabular-nums ${t.textSecondary}`}>
                                {openSlots} open {openSlots === 1 ? 'slot' : 'slots'}
                              </span>
                            </div>

                            <div className="grid grid-cols-1 md:grid-cols-2 gap-2.5">
                              {INFRASTRUCTURE_TREES.map((tree) => {
                                const alreadyBuilt = selectedHold.infrastructure.find(
                                  (i) => i.category === tree.category,
                                );
                                const discountedCost = Math.round(tree.buildCost * 0.85);
                                const canBuild =
                                  !alreadyBuilt &&
                                  openSlots > 0 &&
                                  !selectedHold.blockaded &&
                                  kingdom.treasury >= discountedCost;

                                return (
                                  <div
                                    key={tree.category}
                                    className={`p-3 rounded-md space-y-2 ${t.card}`}
                                  >
                                    <div className="flex items-start justify-between gap-2">
                                      <div className="min-w-0">
                                        <div className="flex items-center gap-1.5 text-xs">
                                          <span className={`font-semibold ${t.textPrimary}`}>
                                            {tree.name}
                                          </span>
                                          <span aria-hidden="true" className={t.textMuted}>·</span>
                                          <span
                                            className="text-[11px] font-semibold capitalize"
                                            style={{ color: tree.accent }}
                                          >
                                            {tree.category}
                                          </span>
                                        </div>
                                        <div className={`text-[11px] mt-0.5 ${t.textSecondary}`}>
                                          <span className="font-medium">Lv. 1 {tree.foundationName}:</span>{' '}
                                          {tree.foundationEffect}
                                        </div>
                                      </div>

                                      {alreadyBuilt ? (
                                        <span className="text-[11px] font-mono font-semibold text-[#2E8555] shrink-0">
                                          Built Lv.{alreadyBuilt.level}
                                        </span>
                                      ) : (
                                        <button
                                          type="button"
                                          disabled={!canBuild}
                                          onClick={() => onBuildInfra(selectedHold.id, tree.category)}
                                          className={`px-2.5 py-1 text-[11px] rounded-md whitespace-nowrap shrink-0 disabled:opacity-45 ${t.btnPrimary}`}
                                        >
                                          {openSlots === 0
                                            ? 'Full'
                                            : selectedHold.blockaded
                                              ? 'Blockaded'
                                              : `Build (${discountedCost} ◈)`}
                                        </button>
                                      )}
                                    </div>

                                    <div className={`pt-2 border-t space-y-1 ${t.divider}`}>
                                      {tree.charters.map((ch) => {
                                        const isSelectedBranch = alreadyBuilt?.charterId === ch.id;
                                        return (
                                          <div key={ch.id} className="text-[11px]">
                                            <span
                                              className={`font-semibold ${
                                                isSelectedBranch ? 'text-[#2E8555]' : t.textPrimary
                                              }`}
                                            >
                                              {isSelectedBranch ? 'Active: ' : ''}
                                              {ch.name}
                                            </span>
                                            <span className={`ml-1 ${t.textMuted}`}>
                                              — {ch.perLevelEffect}
                                            </span>
                                          </div>
                                        );
                                      })}
                                    </div>
                                  </div>
                                );
                              })}
                            </div>
                          </div>
                        )}
                      </section>
                    );
                  })()}
                </div>
              </div>
            ) : null}
          </div>
        </div>
      )}

      {/* VILLAGES & INFLUENCE SUBTAB */}
      {subTab === 'villages' && (
        <div className="flex-1 overflow-y-auto p-5">
          <div className="max-w-6xl mx-auto space-y-4">
            <div className="flex flex-wrap items-center justify-between gap-3">
              <div className="flex items-center gap-1.5">
                {(
                  [
                    ['all', 'All Known Villages'],
                    ['within_influence', 'Within Influence (512m)'],
                    ['contested', 'Contested / Border'],
                  ] as const
                ).map(([id, label]) => (
                  <button
                    key={id}
                    type="button"
                    onClick={() => setVillageFilter(id)}
                    className={`px-3 py-1.5 text-xs rounded-md font-medium transition-colors ${
                      villageFilter === id ? t.btnPrimary : t.btnSecondary
                    }`}
                  >
                    {label}
                  </button>
                ))}
              </div>
              <div className={`text-xs flex items-center gap-2 ${t.textSecondary}`}>
                <Compass className="w-3.5 h-3.5 text-[#C4964C]" />
                <span>Unified Local Standing (-100..+100) feeds domestic Pooled Market stock</span>
              </div>
            </div>

            <div className={`rounded-lg overflow-hidden ${t.card}`}>
              <table className="w-full text-left border-collapse">
                <thead>
                  <tr className={`border-b text-[10px] uppercase tracking-wider font-semibold ${t.divider} ${t.well} ${t.textMuted}`}>
                    <th className="py-2.5 px-4">Village & Biome</th>
                    <th className="py-2.5 px-3">Specialty</th>
                    <th className="py-2.5 px-3">Nearest Hold</th>
                    <th className="py-2.5 px-3">Local Standing</th>
                    <th className="py-2.5 px-3">Influence</th>
                    <th className="py-2.5 px-4 text-right">Actions</th>
                  </tr>
                </thead>
                <tbody className={`divide-y ${t.divider}`}>
                  {filteredVillages.map((v) => {
                    const standingColor =
                      v.localStanding >= 40
                        ? 'text-[#2E8555]'
                        : v.localStanding >= 0
                          ? 'text-[#C97B2B]'
                          : 'text-[#B23B3B]';
                    return (
                      <tr key={v.id} className="text-xs">
                        <td className="py-3 px-4">
                          <div className={`font-semibold flex items-center gap-2 ${t.textPrimary}`}>
                            {v.name}
                            {v.supportsCharter && (
                              <span className="text-[10px] font-medium px-1.5 py-0.5 rounded bg-[#2E8555]/15 text-[#2E8555]">
                                Charter Pledge
                              </span>
                            )}
                          </div>
                          <div className={`text-[11px] flex items-center gap-1 mt-0.5 ${t.textMuted}`}>
                            <Trees className="w-3 h-3" />
                            {v.biomeName} · <span className="font-mono">{v.coords.x}, {v.coords.z}</span>
                          </div>
                        </td>
                        <td className="py-3 px-3">
                          <span className={`text-[11px] px-2 py-0.5 rounded font-medium ${t.badgeNeutral}`}>
                            {v.specialtyLabel}
                          </span>
                        </td>
                        <td className="py-3 px-3">
                          <div className={`font-medium ${t.textPrimary}`}>{v.nearestHoldName}</div>
                          <div className={`text-[11px] font-mono tabular-nums ${t.textMuted}`}>
                            {v.distanceFromNearestHold}m away
                          </div>
                        </td>
                        <td className="py-3 px-3">
                          <span className={`font-mono font-bold tabular-nums ${standingColor}`}>
                            {v.localStanding > 0 ? `+${v.localStanding}` : v.localStanding}
                          </span>
                        </td>
                        <td className="py-3 px-3 w-36">
                          <div className="flex items-center justify-between text-[10px] font-mono tabular-nums mb-1">
                            <span className={t.textSecondary}>{v.influencePct}%</span>
                            <span className={t.textMuted}>
                              {v.status === 'within_influence' ? 'Bound' : v.status}
                            </span>
                          </div>
                          <div className={`h-1.5 rounded-full overflow-hidden ${t.progressTrack}`}>
                            <div
                              className="h-full bg-[#C4964C] rounded-full"
                              style={{ width: `${v.influencePct}%` }}
                            />
                          </div>
                        </td>
                        <td className="py-3 px-4 text-right">
                          <div className="inline-flex items-center gap-1.5">
                            <button
                              type="button"
                              onClick={() => onLocateOnMap(v.name, v.coords.x, v.coords.z)}
                              title="Locate village on Xaero World Map"
                              className={`p-1.5 rounded ${t.btnSecondary}`}
                            >
                              <Map className="w-3.5 h-3.5" />
                            </button>
                            <button
                              type="button"
                              onClick={() => onBoostVillageStanding(v.id)}
                              className={`px-2.5 py-1 text-[11px] rounded ${t.btnSecondary}`}
                            >
                              Send Envoy (120 ◈)
                            </button>
                          </div>
                        </td>
                      </tr>
                    );
                  })}
                </tbody>
              </table>
            </div>
          </div>
        </div>
      )}
    </div>
  );
};
