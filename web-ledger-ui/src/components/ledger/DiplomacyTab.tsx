import React, { useMemo, useState } from 'react';
import {
  BarChart3,
  Castle,
  Crown,
  EyeOff,
  Handshake,
  Map,
  MapPin,
  Search,
  Swords,
} from 'lucide-react';
import {
  KINGDOM_PERSONALITIES,
  PRIMARY_TRADITIONS,
  SECONDARY_TRADITIONS,
} from '../../data/ledgerMockData';
import type {
  DiplomacySubTab,
  ForeignRealm,
  HoldHeraldry,
  LedgerThemeMode,
  RelationStatus,
} from '../../types/ledger';
import { HeraldryShield } from './HeraldryShield';
import { getTheme } from './themeTokens';

export type DiplomaticDecreeOp =
  | 'defensive_alliance'
  | 'trade_pact'
  | 'nap'
  | 'trade_hold'
  | 'gift'
  | 'subsidy'
  | 'end_treaty'
  | 'war'
  | 'peace'
  | 'embargo'
  | 'marque'
  | 'blockade'
  | 'vassalize'
  | 'intelligence'
  | 'sabotage'
  | 'unrest'
  | 'mutiny'
  | 'open_gate';

interface DiplomacyTabProps {
  themeMode: LedgerThemeMode;
  subTab: DiplomacySubTab;
  onSubTabChange: (sub: DiplomacySubTab) => void;
  realms: ForeignRealm[];
  playerSummary: {
    name: string;
    heraldry?: HoldHeraldry;
    holdingsCount: number;
    troops: number;
    treasury: number;
    netIncome: number;
    wars: number;
  };
  onExecuteDecree: (realmId: string, op: DiplomaticDecreeOp, targetHoldName?: string) => void;
  onLocateOnMap: (label: string, x: number, z: number) => void;
}

const RELATION_STYLE: Record<RelationStatus, { label: string; border: string; pill: string }> = {
  ALLY: { label: 'Ally', border: 'border-l-[#2E8555]', pill: 'bg-[#2E8555]/15 text-[#2E8555]' },
  DEFENSIVE_ALLY: { label: 'Defensive Ally', border: 'border-l-[#2E8555]', pill: 'bg-[#2E8555]/15 text-[#2E8555]' },
  TRADE: { label: 'Trade Partner', border: 'border-l-[#3B7FA6]', pill: 'bg-[#3B7FA6]/15 text-[#3B7FA6]' },
  NAP: { label: 'Non-Aggression', border: 'border-l-[#5E8299]', pill: 'bg-[#5E8299]/15 text-[#5E8299]' },
  VASSAL: { label: 'Vassal', border: 'border-l-[#C4964C]', pill: 'bg-[#C4964C]/18 text-[#C4964C]' },
  NEUTRAL: { label: 'Neutral', border: 'border-l-[#7D8794]', pill: 'bg-[#7D8794]/15 text-[#7D8794]' },
  COLD: { label: 'Cold', border: 'border-l-[#C97B2B]', pill: 'bg-[#C97B2B]/15 text-[#C97B2B]' },
  WAR: { label: 'At War', border: 'border-l-[#B23B3B]', pill: 'bg-[#B23B3B]/15 text-[#B23B3B]' },
};

type ActionCategory = 'treaties' | 'pressure' | 'covert';

export const DiplomacyTab: React.FC<DiplomacyTabProps> = ({
  themeMode,
  subTab,
  onSubTabChange,
  realms,
  playerSummary,
  onExecuteDecree,
  onLocateOnMap,
}) => {
  const t = getTheme(themeMode);
  const [selectedRealmId, setSelectedRealmId] = useState<string>(realms[0]?.id || '');
  const [realmSearch, setRealmSearch] = useState('');
  const [actionCategory, setActionCategory] = useState<ActionCategory>('treaties');
  const [selectedTargetHold, setSelectedTargetHold] = useState<string>('');

  const [rankingMetric, setRankingMetric] = useState<
    'treasury' | 'troops' | 'holdingsCount' | 'netIncome'
  >('treasury');

  const filteredRealms = useMemo(() => {
    const q = realmSearch.trim().toLowerCase();
    return realms.filter(
      (r) =>
        !q ||
        r.name.toLowerCase().includes(q) ||
        r.culture.toLowerCase().includes(q) ||
        r.relation.toLowerCase().includes(q),
    );
  }, [realms, realmSearch]);

  const selectedRealm =
    realms.find((r) => r.id === selectedRealmId) || realms[0] || null;

  const activeTargetHoldName =
    selectedRealm?.territories.find((x) => x.name === selectedTargetHold)?.name ||
    selectedRealm?.territories[0]?.name ||
    '';

  const standingsRows = useMemo(() => {
    const all = [
      {
        id: 'player',
        name: `${playerSummary.name} (You)`,
        heraldry: playerSummary.heraldry,
        isPlayer: true,
        treasury: playerSummary.treasury,
        troops: playerSummary.troops,
        holdingsCount: playerSummary.holdingsCount,
        netIncome: playerSummary.netIncome,
      },
      ...realms.map((r) => ({
        id: r.id,
        name: r.name,
        heraldry: r.heraldry,
        isPlayer: false,
        treasury: r.treasury,
        troops: r.troops,
        holdingsCount: r.holdingsCount,
        netIncome: r.netIncome,
      })),
    ];
    return all.sort((a, b) => b[rankingMetric] - a[rankingMetric]);
  }, [realms, playerSummary, rankingMetric]);

  const maxStandingVal = Math.max(1, ...standingsRows.map((r) => r[rankingMetric]));

  const sharedEnemies = useMemo(() => {
    if (!selectedRealm || selectedRealm.relation === 'WAR') return [];
    const playerWarIds = realms.filter((r) => r.relation === 'WAR').map((r) => r.id);
    const matches = (selectedRealm.atWarWith || []).filter((id) => playerWarIds.includes(id));
    return matches
      .map((id) => realms.find((r) => r.id === id)?.name)
      .filter((n): n is string => Boolean(n));
  }, [realms, selectedRealm]);

  const giftStatus = useMemo(() => {
    const cd = selectedRealm?.giftCooldownCycles ?? 0;
    const goodwill = selectedRealm?.giftGoodwill ?? 0;
    const atWar = selectedRealm?.relation === 'WAR';
    const nextGain =
      goodwill >= 30 ? 0 : goodwill === 0 ? 15 : goodwill <= 15 ? 10 : Math.min(5, 30 - goodwill);
    const disabled = atWar || cd > 0 || goodwill >= 30;
    const reason = atWar
      ? 'Disabled at War'
      : cd > 0
        ? `Cooldown (${cd} cyc)`
        : goodwill >= 30
          ? 'Cap +30/30'
          : `Issue (+${nextGain})`;
    return { cd, goodwill, atWar, nextGain, disabled, reason };
  }, [selectedRealm]);

  const decreeActions: Record<
    ActionCategory,
    Array<{
      op: DiplomaticDecreeOp;
      title: string;
      hook: string;
      cost?: string;
      desc: string;
      aiRule: string;
      tone?: 'primary' | 'danger' | 'secondary';
      disabled?: boolean;
      buttonLabel?: string;
    }>
  > = {
    treaties: [
      {
        op: 'defensive_alliance',
        title: 'Defensive Alliance',
        hook: 'Auto War-Join · Ally Relief Battalions · +3/cyc Drift',
        desc: 'Mutual defense pact: when either realm is declared war upon, the ally joins and dispatches a Steady battalion to relieve besieged or blockaded holds. Not triggered by Letters of Marque.',
        aiRule: 'AI signs at ≥+50 relation (or vs. shared threat) and sends 1 Steady battalion to any besieged ally hold.',
        tone: 'primary',
      },
      {
        op: 'trade_pact',
        title: 'Sign Trade Charter',
        hook: '+25% Convoy Payout · +30% Restock · +2/cyc Drift',
        desc: 'Opens reciprocal docking across all holds, boosts emerald profit & Pooled Market commodity restock on shared routes, and lifts any active Trade Embargo.',
        aiRule: 'AI prioritizes Trade Charter partners first when picking convoy destinations due to the +25% route payout weight.',
      },
      {
        op: 'nap',
        title: 'Non-Aggression & Border Truce',
        hook: '10-Cycle Lock · Bars War/Blockade/Marque · +1/cyc Drift',
        desc: 'Hard 10-cycle border lock barring War declarations, Holding Blockades, and Letters of Marque so you can safely redeploy frontier battalions to another front.',
        aiRule: 'Isolationist & multi-front AI sign Truces on quiet borders so their army AI shifts battalions to active wars.',
      },
      {
        op: 'subsidy',
        title: selectedRealm?.subsidized ? 'End War Subsidies' : 'Fund War Subsidies',
        hook: 'Direct Treasury Transfer · +3/cyc Goodwill (Cap +25)',
        cost: '120 ◈/cyc',
        desc: 'Transfers emeralds each cycle straight into a partner’s treasury so they can afford Regiment Mustering & Casualty Replenishment against a shared enemy without dragging you into war.',
        aiRule: 'Wealthy AI (>3,000 ◈) subsidizes enemies of its top threat; recipient AI spends it directly via normal mustering.',
      },
      {
        op: 'gift',
        title: 'Send Diplomatic Gift',
        hook:
          giftStatus.cd > 0
            ? `On Cooldown: ${giftStatus.cd} ${giftStatus.cd === 1 ? 'Cycle' : 'Cycles'} Left · Gift Cap ${giftStatus.goodwill}/30`
            : giftStatus.goodwill >= 30
              ? 'Gift Goodwill Cap Reached (+30/30 · Decays −3/cyc)'
              : `Next Gift: +${giftStatus.nextGain} Standing · 3-Cyc CD · Cap ${giftStatus.goodwill}/30`,
        cost: '200 ◈',
        desc: 'Diminishing-return emerald gift (+15 → +10 → +5, capped at +30 decaying −3/cyc) to bridge a realm over a Trade Charter (+15) or Alliance (+50) threshold. Disabled while at War.',
        aiRule: 'AI respects the same 3-cycle cooldown and +30 gift cap and evaluates new standing on its next diplomatic tick.',
        disabled: giftStatus.disabled,
        buttonLabel: giftStatus.reason,
      },
      {
        op: 'trade_hold',
        title: 'Negotiate Hold Exchange',
        hook: 'Peaceful Hold + 512m Village Ring Transfer',
        desc: 'Offer emeralds scaled to Hold Tier & infrastructure value to peacefully purchase a non-capital frontier hold intact with its 512m village influence ring.',
        aiRule: 'AI accepts only for isolated non-capital holds at ≥+30 relation when offered ≥1.4× hold value.',
      },
      {
        op: 'end_treaty',
        title: 'Revoke Active Treaty',
        hook: '2-Cycle Exit Notice · Avoids +35 Notoriety',
        desc: 'Formally dissolves an Alliance, Trade Charter, or Truce cleanly without incurring the heavy Notoriety penalty of a surprise treaty break.',
        aiRule: 'AI revokes treaties cleanly before shifting hostile if relation stays below 0 for 3 consecutive cycles.',
      },
    ],
    pressure: [
      {
        op: selectedRealm?.relation === 'WAR' ? 'peace' : 'war',
        title: selectedRealm?.relation === 'WAR' ? 'Seek Peace Treaty' : 'Declare War',
        hook: selectedRealm?.relation === 'WAR' ? 'Settle Borders · 10-Cycle Truce' : 'Enables Hold Sieges · Capture · Blockades',
        desc:
          selectedRealm?.relation === 'WAR'
            ? 'Negotiate peace to lock in captured holds and end hostilities once War Fatigue or battlefield losses mount.'
            : 'Opens full battalion campaigns, Hold Sieges, 12-chunk Blockades, and territorial conquest. Triggers target’s Defensive Allies.',
        aiRule:
          selectedRealm?.relation === 'WAR'
            ? 'AI accepts peace once War Fatigue ≥ 65% or its capital garrison is critically depleted.'
            : 'AI declares war only with ≥1.15× troop ratio and at least one assembled Steady (≥60% Cohesion) battalion.',
        tone: selectedRealm?.relation === 'WAR' ? 'primary' : 'danger',
      },
      {
        op: 'embargo',
        title: selectedRealm?.embargoed ? 'Lift Trade Embargo' : 'Impose Trade Embargo',
        hook: 'Bans Convoys & Pooled Markets · Vassals Join',
        cost: '0 ◈ · -15 Rel',
        desc: 'Cancels active routes and blocks all Trade Convoys & Pooled Market access between your trade bloc (you + Vassals) and the target—starving them of convoy emeralds & your biome commodities without War or Notoriety.',
        aiRule: 'Simple boolean route check (!isEmbargoed): Mercantile & Vassal AI auto-join blocs; embargoed AI skips blocked holds or escalates to Marque/War.',
      },
      {
        op: 'marque',
        title: selectedRealm?.marqueActive ? 'Revoke Letter of Marque' : 'Issue Letter of Marque',
        hook: 'Plunder Convoys (60%) · Skips Defensive Allies',
        cost: '+15 Notoriety',
        desc: 'Authorizes your Raider & field battalions (and you) to physically intercept and plunder rival Trade Convoys in the world—stealing 60% of cargo & payout without declaring War or calling their Defensive Allies.',
        aiRule: 'Iron Raider AI targets nearest active rival convoy; victims respond with 2–3 Escorts, Embargo, or War.',
        tone: selectedRealm?.marqueActive ? 'secondary' : 'danger',
      },
      {
        op: 'blockade',
        title: 'Order Holding Blockade',
        hook: '12-Chunk Cordon · Freezes Muster & Convoys',
        cost: 'Requires War',
        desc: 'Sends a battalion to cordon the target hold within 12 chunks, halting Regiment Mustering, Casualty Replenishment, Infrastructure builds, and Convoy dispatch from that hold.',
        aiRule: 'Wartime AI blockades high-tier forts it cannot storm alone until reinforcements arrive or defenders sally out.',
      },
      {
        op: 'vassalize',
        title: 'Demand Feudal Vassalization',
        hook: '15% Tribute · Joins Embargoes & Defense',
        desc: 'Forces a beaten (≥60% War Fatigue or fallen capital) or overwhelmed (≥2.5× power) realm into fealty—depositing 15% net income tribute, sharing Pooled Markets, and mirroring your Embargoes.',
        aiRule: 'Feudal Suzerain AI prefers vassalizing weaker realms; Vassal AI mirrors overlord embargoes and defends overlord holds.',
        tone: 'primary',
      },
    ],
    covert: [
      {
        op: 'intelligence',
        title: 'Infiltrate & Track Convoys',
        hook: 'Reveals Watch Count & Live Convoys (6 Cyc)',
        cost: '150 ◈',
        desc: 'Exposes the target hold’s exact Watch Garrison headcount, stationed regiments, and live Trade Convoy locations + escort counts on the Xaero Map for 6 cycles.',
        aiRule: 'Raider & Schemer AI run this first to pick the weakest garrison to siege or the least-escorted convoy to ambush.',
      },
      {
        op: 'mutiny',
        title: 'Sow Mutiny in Field Regiments',
        hook: '-25% Cohesion · +1 Disorganized (Field Units)',
        cost: '240 ◈',
        desc: 'Targets standing regiments & battalions stationed at or within 16 chunks of the hold (not permanent watch). Drops Cohesion & stacks Disorganized (-2 roll)—can push a battalion under 30% Cohesion so it cannot initiate a Siege.',
        aiRule: 'Defensive & Schemer AI cast this on enemy staging holds to drop incoming siege battalions below 30% Combined Cohesion.',
      },
      {
        op: 'open_gate',
        title: 'Open the Postern Gate',
        hook: '-25% Watch Garrison · Strips Fort Bonus (2 Cyc)',
        cost: '280 ◈',
        desc: 'Bribes wall sentries to desert and unbar the postern before an assault—immediately cutting the hold’s Permanent Watch Garrison by 25% and disabling its Fortification Siege Defense bonus for 2 cycles.',
        aiRule: 'Attacking AI triggers this right as its Steady Siege Battalion arrives at a fortified T2–T4 enemy hold.',
      },
      {
        op: 'sabotage',
        title: 'Sabotage Hold Infrastructure',
        hook: 'Disables Top Charter (3 Cyc) · -35% Build',
        cost: '260 ◈',
        desc: 'Knocks offline the target hold’s highest-level Infrastructure Charter (Barracks, Fort, Market, etc.) for 3 cycles and sets back active construction progress. Mitigated by Counterintelligence Office.',
        aiRule: 'Schemer & wartime AI target enemy Capitals or border keeps to disable Barracks, Fort, or Caravanserai charters.',
      },
      {
        op: 'unrest',
        title: 'Subvert Border Villages',
        hook: '-25 Village Standing (512m) · Cuts Market Stock',
        cost: '250 ◈',
        desc: 'Lowers the rival’s Local Standing across villages inside the target hold’s 512m influence ring, shrinking their domestic Pooled Market restock and loosening Charter Support so contested villages can flip to you.',
        aiRule: 'Schemer & Suzerain AI target frontier holds adjacent to their own borders to flip contested villages.',
      },
    ],
  };

  return (
    <div className="flex-1 flex flex-col min-h-0">
      {/* Architectural Underline Subtab Bar */}
      <div className={`px-5 h-10 shrink-0 flex items-center justify-between ${t.subTabBar}`}>
        <div className="flex items-center gap-5 h-full">
          {(
            [
              ['realms', 'Foreign Realms & Decrees', realms.length],
              ['standings', 'World Standings', null],
            ] as Array<[DiplomacySubTab, string, number | null]>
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
          Full Player ↔ NPC diplomatic, military pressure &amp; covert action deck inside each realm dossier
        </span>
      </div>

      {/* FOREIGN REALMS MASTER–DETAIL */}
      {subTab === 'realms' && (
        <div className="flex-1 flex min-h-0">
          <aside className={`w-80 shrink-0 flex flex-col border-r ${t.sidebarRail}`}>
            <div className={`p-3 border-b ${t.divider}`}>
              <div className="relative">
                <Search className={`w-3.5 h-3.5 absolute left-2.5 top-1/2 -translate-y-1/2 ${t.textMuted}`} />
                <input
                  type="text"
                  value={realmSearch}
                  onChange={(e) => setRealmSearch(e.target.value)}
                  placeholder="Search realms or treaties…"
                  className={`w-full pl-8 pr-2.5 py-1.5 text-xs rounded-md ${t.input}`}
                />
              </div>
            </div>

            <div className="flex-1 overflow-y-auto">
              {filteredRealms.map((r) => {
                const selected = r.id === selectedRealm?.id;
                const rel = RELATION_STYLE[r.relation];
                return (
                  <button
                    key={r.id}
                    type="button"
                    onClick={() => {
                      setSelectedRealmId(r.id);
                      setSelectedTargetHold(r.territories[0]?.name || '');
                    }}
                    className={`w-full text-left px-4 py-3 transition-colors ${
                      selected ? t.listRowSelected : t.listRow
                    }`}
                  >
                    <div className="flex items-center justify-between gap-2">
                      <div className="flex items-center gap-2 min-w-0">
                        <HeraldryShield
                          heraldry={r.heraldry}
                          size="xs"
                          title={`${r.name} heraldry`}
                        />
                        <span className={`text-xs font-semibold truncate ${t.textPrimary}`}>
                          {r.name}
                        </span>
                      </div>
                      <span className={`text-[10px] font-semibold px-1.5 py-0.5 rounded shrink-0 ${rel.pill}`}>
                        {rel.label}
                      </span>
                    </div>
                    <div className={`flex items-center justify-between mt-1.5 text-[11px] ${t.textMuted}`}>
                      <span>
                        {r.culture} · {r.holdingsCount} holds
                        {r.embargoed ? ' · Embargoed' : ''}
                      </span>
                      <span className="font-mono tabular-nums">
                        {r.score > 0 ? `+${r.score}` : r.score}
                      </span>
                    </div>
                  </button>
                );
              })}
            </div>
          </aside>

          {/* Right Dossier: Compact Hero + Side-by-Side Decree Workbench & Foreign Intel */}
          <div className="flex-1 overflow-y-auto p-4">
            {selectedRealm ? (
              <div className="w-full max-w-7xl space-y-3.5">
                {/* TIER 1: COMPACT FOREIGN REALM HERO */}
                <div className={`rounded-lg overflow-hidden ${t.heroCard}`}>
                  <div className="p-4 flex flex-wrap items-center justify-between gap-3">
                    <div className="flex items-center gap-3.5 min-w-0">
                      <HeraldryShield
                        heraldry={selectedRealm.heraldry}
                        size="lg"
                        title={`${selectedRealm.name} royal heraldry`}
                        className="shrink-0"
                      />
                      <div className="min-w-0">
                        <div className={`flex flex-wrap items-center gap-1.5 text-xs ${t.textMuted}`}>
                          <span>{selectedRealm.culture}</span>
                          <span aria-hidden="true">·</span>
                          <span>Capital: {selectedRealm.capitalName}</span>
                          <span aria-hidden="true">·</span>
                          <span
                            className={`font-semibold ${
                              selectedRealm.relation === 'WAR'
                                ? 'text-[#B23B3B]'
                                : selectedRealm.score >= 40
                                  ? 'text-[#2E8555]'
                                  : t.textPrimary
                            }`}
                          >
                            {RELATION_STYLE[selectedRealm.relation].label} (
                            {selectedRealm.score > 0 ? `+${selectedRealm.score}` : selectedRealm.score})
                          </span>
                          {selectedRealm.embargoed && (
                            <>
                              <span aria-hidden="true">·</span>
                              <span className="font-semibold text-[#C97B2B]">Embargoed</span>
                            </>
                          )}
                          {selectedRealm.marqueActive && (
                            <>
                              <span aria-hidden="true">·</span>
                              <span className="font-semibold text-[#B23B3B]">Letter of Marque</span>
                            </>
                          )}
                          {selectedRealm.subsidized && (
                            <>
                              <span aria-hidden="true">·</span>
                              <span className="font-semibold text-[#2E8555]">Subsidized</span>
                            </>
                          )}
                          {selectedRealm.intelRevealed && (
                            <>
                              <span aria-hidden="true">·</span>
                              <span className="font-semibold text-[#3B7FA6]">Routes Tracked</span>
                            </>
                          )}
                          {selectedRealm.blockaded && (
                            <>
                              <span aria-hidden="true">·</span>
                              <span className="font-semibold text-[#B23B3B]">Blockaded</span>
                            </>
                          )}
                        </div>
                        <div className="flex flex-wrap items-baseline gap-3 mt-0.5">
                          <h2 className={`text-xl font-semibold ${t.heading}`}>
                            {selectedRealm.name}
                          </h2>
                          <span className={`text-xs ${t.textSecondary}`}>
                            Allies: {selectedRealm.allies.length ? selectedRealm.allies.join(', ') : 'None'}
                          </span>
                        </div>
                      </div>
                    </div>
                  </div>

                  {/* Flush Compact 4-Metric KPI Strip */}
                  <div className={`grid grid-cols-2 sm:grid-cols-4 divide-y sm:divide-y-0 sm:divide-x ${t.divider} ${t.heroStrip}`}>
                    <div className="px-4 py-2.5">
                      <div className={`text-[11px] font-medium ${t.textMuted}`}>Estimated Troops</div>
                      <div className={`text-base font-bold font-mono tabular-nums mt-0.5 ${t.textPrimary}`}>
                        {selectedRealm.troops}
                      </div>
                    </div>
                    <div className="px-4 py-2.5">
                      <div className={`text-[11px] font-medium ${t.textMuted}`}>Treasury</div>
                      <div className={`text-base font-bold font-mono tabular-nums mt-0.5 ${t.textPrimary}`}>
                        {selectedRealm.treasury.toLocaleString()} ◈
                      </div>
                    </div>
                    <div className="px-4 py-2.5">
                      <div className={`text-[11px] font-medium ${t.textMuted}`}>Net / Cycle</div>
                      <div className="text-base font-bold font-mono tabular-nums text-[#2E8555] mt-0.5">
                        +{selectedRealm.netIncome} ◈
                      </div>
                    </div>
                    <div className="px-4 py-2.5">
                      <div className={`text-[11px] font-medium ${t.textMuted}`}>War Fatigue</div>
                      <div
                        className={`text-base font-bold font-mono tabular-nums mt-0.5 ${
                          selectedRealm.warFatigue >= 60 ? 'text-[#B23B3B]' : t.textPrimary
                        }`}
                      >
                        {selectedRealm.warFatigue}%
                      </div>
                    </div>
                  </div>

                  {/* Flush Organic Standing Factors Breakdown Strip */}
                  <div className={`px-4 py-2 border-t flex flex-wrap items-center gap-x-3 gap-y-1 text-[11px] ${t.divider} ${t.heroStrip}`}>
                    <span className={`font-semibold ${t.textPrimary}`}>Standing Factors:</span>
                    <span className={`font-mono tabular-nums ${(selectedRealm.tradeGoodwill ?? 0) > 0 ? 'text-[#2E8555]' : t.textMuted}`}>
                      Trade Convoys +{selectedRealm.tradeGoodwill ?? 0}/25
                    </span>
                    <span aria-hidden="true" className={t.textMuted}>·</span>
                    <span className={`font-mono tabular-nums ${(selectedRealm.giftGoodwill ?? 0) > 0 ? 'text-[#C4964C]' : t.textMuted}`}>
                      Gifts +{selectedRealm.giftGoodwill ?? 0}/30
                      {(selectedRealm.giftCooldownCycles ?? 0) > 0
                        ? ` (${selectedRealm.giftCooldownCycles} cyc CD)`
                        : ' (−3/cyc)'}
                    </span>
                    <span aria-hidden="true" className={t.textMuted}>·</span>
                    <span className={`font-mono tabular-nums ${selectedRealm.subsidized || (selectedRealm.subsidyGoodwill ?? 0) > 0 ? 'text-[#2E8555]' : t.textMuted}`}>
                      Subsidies +{selectedRealm.subsidyGoodwill ?? 0}/25
                    </span>
                    {sharedEnemies.length > 0 && (
                      <>
                        <span aria-hidden="true" className={t.textMuted}>·</span>
                        <span className="font-semibold text-[#2E8555]">
                          Shared Enemy +20 ({sharedEnemies.join(', ')})
                        </span>
                      </>
                    )}
                    <span aria-hidden="true" className={t.textMuted}>·</span>
                    <span className={t.textMuted}>
                      {selectedRealm.relation === 'WAR'
                        ? 'At War (no passive cooling)'
                        : selectedRealm.relation === 'DEFENSIVE_ALLY' || selectedRealm.relation === 'ALLY' || selectedRealm.relation === 'VASSAL'
                          ? 'Treaty Drift +3/cyc'
                          : selectedRealm.relation === 'TRADE'
                            ? 'Trade Charter +2/cyc'
                            : selectedRealm.relation === 'NAP'
                              ? 'Truce Drift +1/cyc'
                              : selectedRealm.score < 0 && !selectedRealm.embargoed && !selectedRealm.marqueActive
                                ? 'Natural Cooling +2/cyc toward 0'
                                : 'No active drift'}
                    </span>
                  </div>
                </div>

                {/* TIER 2: SIDE-BY-SIDE DECREES (LEFT 7 COLS) + TERRITORIES & AI INTEL (RIGHT 5 COLS) */}
                <div className="grid grid-cols-1 xl:grid-cols-12 gap-4 items-start">
                  {/* LEFT COLUMN: UNIFIED 3-CATEGORY DECREE WORKBENCH */}
                  <section className={`xl:col-span-7 rounded-lg overflow-hidden ${t.workbenchCard}`}>
                    <div className={`px-3.5 py-2.5 flex flex-wrap items-center justify-between gap-2 ${t.workbenchHeader}`}>
                      <div className="flex flex-wrap items-center gap-1">
                        {(
                          [
                            ['treaties', 'Treaties & Trade', Handshake],
                            ['pressure', 'War & Pressure', Swords],
                            ['covert', 'Covert Ops', EyeOff],
                          ] as const
                        ).map(([id, label, Icon]) => {
                          const active = actionCategory === id;
                          return (
                            <button
                              key={id}
                              type="button"
                              onClick={() => setActionCategory(id)}
                              className={`px-2.5 py-1.5 text-xs font-semibold rounded-md flex items-center gap-1.5 whitespace-nowrap transition-colors ${
                                active ? t.btnPrimary : t.btnGhost
                              }`}
                            >
                              <Icon className="w-3.5 h-3.5" />
                              {label}
                            </button>
                          );
                        })}
                      </div>

                      <div className="flex items-center gap-1.5 text-xs">
                        <span className={`text-[11px] font-medium ${t.textMuted}`}>Target:</span>
                        <select
                          aria-label="Target foreign hold"
                          value={activeTargetHoldName}
                          onChange={(e) => setSelectedTargetHold(e.target.value)}
                          className={`px-2 py-1 text-xs rounded ${t.input}`}
                        >
                          {selectedRealm.territories.map((ter) => (
                            <option key={ter.id} value={ter.name}>
                              {ter.name} (T{ter.tier})
                            </option>
                          ))}
                        </select>
                      </div>
                    </div>

                    <div className="p-3.5 grid grid-cols-1 md:grid-cols-2 gap-2.5">
                      {decreeActions[actionCategory].map((act) => (
                        <div
                          key={act.op}
                          className={`rounded-md p-3 flex flex-col justify-between gap-2 ${t.well}`}
                        >
                          <div>
                            <div className="flex items-start justify-between gap-2">
                              <span className={`text-xs font-semibold ${t.textPrimary}`}>
                                {act.title}
                              </span>
                              {act.cost && (
                                <span className="font-mono text-[11px] font-semibold text-[#C4964C] shrink-0">
                                  {act.cost}
                                </span>
                              )}
                            </div>
                            <div className="text-[11px] font-medium text-[#C4964C] mt-0.5">
                              {act.hook}
                            </div>
                            <p className={`text-[11px] leading-snug mt-1 ${t.textSecondary}`}>
                              {act.desc}
                            </p>
                          </div>

                          <div className={`pt-2 border-t flex items-end justify-between gap-2 ${t.divider}`}>
                            <div className={`text-[10px] leading-snug min-w-0 ${t.textMuted}`}>
                              <span className={`font-semibold ${t.textPrimary}`}>AI:</span> {act.aiRule}
                            </div>
                            <button
                              type="button"
                              disabled={act.disabled}
                              onClick={() =>
                                onExecuteDecree(selectedRealm.id, act.op, activeTargetHoldName)
                              }
                              className={`px-2.5 py-1 text-[11px] rounded whitespace-nowrap shrink-0 disabled:opacity-45 ${
                                act.tone === 'danger'
                                  ? t.btnDanger
                                  : act.tone === 'primary'
                                    ? t.btnPrimary
                                    : t.btnSecondary
                              }`}
                            >
                              {act.buttonLabel || 'Issue'}
                            </button>
                          </div>
                        </div>
                      ))}
                    </div>
                  </section>

                  {/* RIGHT COLUMN: KNOWN TERRITORIES (CLICK TO TARGET) + AI PERSONALITY DOCTRINE */}
                  <div className="xl:col-span-5 space-y-3.5">
                    {/* KNOWN TERRITORIES */}
                    <section className={`rounded-lg overflow-hidden ${t.referenceCard}`}>
                      <div className={`px-4 py-2.5 border-b flex items-center justify-between gap-2 ${t.divider}`}>
                        <h3 className={`text-xs font-semibold flex items-center gap-1.5 ${t.heading}`}>
                          <Castle className="w-3.5 h-3.5 text-[#C4964C]" />
                          Known Territories ({selectedRealm.territories.length})
                        </h3>
                        <span className={`text-[10px] ${t.textMuted}`}>
                          Click hold to set Decree target
                        </span>
                      </div>

                      <div className={`divide-y ${t.divider}`}>
                        {selectedRealm.territories.map((ter) => {
                          const [cx, cz] = ter.coords.split(',').map((n) => Number(n.trim()) || 0);
                          const isTargeted = activeTargetHoldName === ter.name;
                          return (
                            <div
                              key={ter.id}
                              onClick={() => setSelectedTargetHold(ter.name)}
                              role="button"
                              tabIndex={0}
                              onKeyDown={(e) => {
                                if (e.key === 'Enter' || e.key === ' ') {
                                  e.preventDefault();
                                  setSelectedTargetHold(ter.name);
                                }
                              }}
                              className={`px-4 py-2.5 flex items-center justify-between gap-2 cursor-pointer transition-colors ${
                                isTargeted ? 'bg-[#C4964C]/12' : ''
                              }`}
                            >
                              <div className="min-w-0">
                                <div className="flex items-center gap-1.5 text-xs">
                                  {ter.isCapital && (
                                    <Crown className="w-3.5 h-3.5 text-[#C4964C] shrink-0" />
                                  )}
                                  <span className={`font-semibold truncate ${t.textPrimary}`}>
                                    {ter.name}
                                  </span>
                                  <span aria-hidden="true" className={t.textMuted}>·</span>
                                  <span className={`text-[11px] font-mono ${t.textMuted}`}>
                                    T{ter.tier}
                                  </span>
                                  {isTargeted && (
                                    <>
                                      <span aria-hidden="true" className={t.textMuted}>·</span>
                                      <span className="text-[10px] font-semibold text-[#C4964C]">
                                        Targeted
                                      </span>
                                    </>
                                  )}
                                </div>
                                <div className={`flex items-center gap-2.5 mt-0.5 text-[11px] font-mono tabular-nums ${t.textMuted}`}>
                                  <span className="flex items-center gap-1">
                                    <MapPin className="w-3 h-3" />
                                    {ter.coords}
                                  </span>
                                  <span aria-hidden="true">·</span>
                                  <span>Garrison ~{ter.garrison}</span>
                                </div>
                              </div>

                              <button
                                type="button"
                                onClick={(e) => {
                                  e.stopPropagation();
                                  onLocateOnMap(ter.name, cx, cz);
                                }}
                                title="Locate on Xaero World Map"
                                className={`px-2 py-1 text-[11px] rounded flex items-center gap-1 whitespace-nowrap shrink-0 ${t.btnSecondary}`}
                              >
                                <Map className="w-3 h-3 text-[#C4964C]" />
                                Map
                              </button>
                            </div>
                          );
                        })}
                      </div>
                    </section>

                    {/* AI PERSONALITY & ASYMMETRIC TRADITIONS */}
                    {(() => {
                      const pers =
                        KINGDOM_PERSONALITIES[selectedRealm.personalityId] ??
                        KINGDOM_PERSONALITIES.feudal_suzerain;
                      const maj = PRIMARY_TRADITIONS.find((x) => x.id === selectedRealm.majorTraditionId);
                      const min = SECONDARY_TRADITIONS.find((x) => x.id === selectedRealm.minorTraditionId);
                      return (
                        <section className={`rounded-lg p-3.5 space-y-2.5 ${t.referenceCard}`}>
                          <div>
                            <div className="flex flex-wrap items-center gap-1.5 text-xs">
                              <span
                                className="font-semibold"
                                style={{ color: pers.accent }}
                              >
                                {pers.name} AI
                              </span>
                              {maj && (
                                <>
                                  <span aria-hidden="true" className={t.textMuted}>·</span>
                                  <span className={`font-semibold ${t.textPrimary}`}>{maj.name}</span>
                                </>
                              )}
                              {min && (
                                <>
                                  <span aria-hidden="true" className={t.textMuted}>·</span>
                                  <span className={t.textSecondary}>{min.name}</span>
                                </>
                              )}
                            </div>
                            <p className={`text-[11px] mt-0.5 ${t.textSecondary}`}>{pers.tagline}</p>
                          </div>

                          <div className="grid grid-cols-1 sm:grid-cols-2 gap-2 text-[11px]">
                            <div className={`rounded-md p-2.5 space-y-0.5 ${t.well}`}>
                              <div className={`text-[10px] font-semibold ${t.textMuted}`}>
                                Active Strengths
                              </div>
                              {maj?.buffs.slice(0, 2).map((b) => (
                                <div key={b} className="text-[#2E8555]">+ {b}</div>
                              ))}
                              {min?.buffs.slice(0, 1).map((b) => (
                                <div key={b} className="text-[#2E8555]">+ {b}</div>
                              ))}
                            </div>

                            <div className={`rounded-md p-2.5 space-y-0.5 ${t.well}`}>
                              <div className={`text-[10px] font-semibold ${t.textMuted}`}>
                                Trade-Offs &amp; Counterplay
                              </div>
                              {maj?.debuffs.slice(0, 1).map((d) => (
                                <div key={d} className="text-[#B23B3B]">− {d}</div>
                              ))}
                              <div className={`pt-0.5 ${t.textSecondary}`}>
                                <span className="font-semibold text-[#C4964C]">Counter:</span> {pers.counterplay}
                              </div>
                            </div>
                          </div>

                          <div className={`pt-2 border-t space-y-1 text-[11px] ${t.divider} ${t.textMuted}`}>
                            <div>
                              <span className={`font-semibold ${t.textPrimary}`}>Favored Decrees:</span>{' '}
                              {pers.aiDecrees.join(' · ')}
                            </div>
                            <div>
                              <span className={`font-semibold ${t.textPrimary}`}>AI Battalions:</span>{' '}
                              Forms proximal battalions during mustering, rotates disorganized regiments back to holds, and keeps Combined Cohesion ≥ 60% before sieging.
                            </div>
                          </div>
                        </section>
                      );
                    })()}
                  </div>
                </div>
              </div>
            ) : null}
          </div>
        </div>
      )}

      {/* WORLD STANDINGS SUBTAB */}
      {subTab === 'standings' && (
        <div className="flex-1 overflow-y-auto p-5">
          <div className="max-w-4xl mx-auto space-y-4">
            <div className="flex flex-wrap items-center justify-between gap-3">
              <h2 className={`text-lg font-semibold flex items-center gap-2 ${t.heading}`}>
                <BarChart3 className="w-5 h-5 text-[#C4964C]" />
                World Power Standings
              </h2>
              <div className="flex items-center gap-1.5">
                {(
                  [
                    ['treasury', 'Treasury'],
                    ['troops', 'Field Troops'],
                    ['holdingsCount', 'Holdings'],
                    ['netIncome', 'Net Income'],
                  ] as const
                ).map(([id, label]) => (
                  <button
                    key={id}
                    type="button"
                    onClick={() => setRankingMetric(id)}
                    className={`px-3 py-1.5 text-xs rounded-md ${
                      rankingMetric === id ? t.btnPrimary : t.btnSecondary
                    }`}
                  >
                    {label}
                  </button>
                ))}
              </div>
            </div>

            <div className={`rounded-lg p-5 space-y-3.5 ${t.card}`}>
              {standingsRows.map((row, idx) => {
                const val = row[rankingMetric];
                const pct = Math.max(4, Math.round((val / maxStandingVal) * 100));
                return (
                  <div key={row.id}>
                    <div className="flex items-center justify-between text-xs mb-1">
                      <span className={`font-semibold flex items-center gap-2 ${row.isPlayer ? 'text-[#C4964C]' : t.textPrimary}`}>
                        <span className={`font-mono text-[11px] tabular-nums w-4 ${t.textMuted}`}>{idx + 1}.</span>
                        {row.heraldry && (
                          <HeraldryShield heraldry={row.heraldry} size="xs" title={`${row.name} heraldry`} />
                        )}
                        {row.name}
                      </span>
                      <span className={`font-mono font-bold tabular-nums ${t.textPrimary}`}>
                        {val.toLocaleString()}
                        {rankingMetric === 'treasury' || rankingMetric === 'netIncome' ? ' ◈' : ''}
                      </span>
                    </div>
                    <div className={`h-2.5 rounded-full overflow-hidden ${t.progressTrack}`}>
                      <div
                        className={`h-full rounded-full transition-all ${
                          row.isPlayer ? 'bg-[#C4964C]' : 'bg-[#5A758A]'
                        }`}
                        style={{ width: `${pct}%` }}
                      />
                    </div>
                  </div>
                );
              })}
            </div>
          </div>
        </div>
      )}
    </div>
  );
};
