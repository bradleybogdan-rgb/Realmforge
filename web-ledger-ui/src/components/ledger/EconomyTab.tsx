import React, { useState } from 'react';
import {
  AlertTriangle,
  ArrowRight,
  Compass,
  Map,
  MapPin,
  Package,
  Plus,
  Route,
  Shield,
  ShieldCheck,
  ShoppingBag,
  Trash2,
  Truck,
  X,
} from 'lucide-react';
import type {
  EconomySubTab,
  ForeignRealm,
  HoldingRecord,
  LedgerThemeMode,
  MarketCommodity,
  RegimentRecord,
  TradeConvoy,
} from '../../types/ledger';
import { getTheme } from './themeTokens';

interface EconomyTabProps {
  themeMode: LedgerThemeMode;
  subTab: EconomySubTab;
  onSubTabChange: (sub: EconomySubTab) => void;
  treasury: number;
  holdings: HoldingRecord[];
  convoys: TradeConvoy[];
  regiments: RegimentRecord[];
  marketStock: MarketCommodity[];
  realms: ForeignRealm[];
  onToggleConvoyThreatAware: (convoyId: string) => void;
  onToggleConvoyAvoidRealm: (convoyId: string, realmId: string) => void;
  onAddConvoyWaypoint: (convoyId: string, label: string, coords: string) => void;
  onRemoveConvoyWaypoint: (convoyId: string, waypointId: string) => void;
  onToggleEscort: (convoyId: string, regimentId: string) => void;
  onDispatchConvoy: (originHoldId: string, destRealmId: string, escortIds: string[]) => void;
  onBuyMarketItem: (commodityId: string, qty: number) => void;
  onLocateOnMap: (label: string, x: number, z: number) => void;
  onNotify: (msg: string) => void;
}

const FORMATION_SLOTS = ['Left Flank Escort', 'Right Flank Escort', 'Rear Guard Escort'];

export const EconomyTab: React.FC<EconomyTabProps> = ({
  themeMode,
  subTab,
  onSubTabChange,
  treasury,
  holdings,
  convoys,
  regiments,
  marketStock,
  realms,
  onToggleConvoyThreatAware,
  onToggleConvoyAvoidRealm,
  onAddConvoyWaypoint,
  onRemoveConvoyWaypoint,
  onToggleEscort,
  onDispatchConvoy,
  onBuyMarketItem,
  onLocateOnMap,
  onNotify,
}) => {
  const t = getTheme(themeMode);
  const [selectedConvoyId, setSelectedConvoyId] = useState<string>(convoys[0]?.id || '');
  const [creatingConvoy, setCreatingConvoy] = useState(false);
  const [editingRoute, setEditingRoute] = useState(false);
  const [wpLabel, setWpLabel] = useState('');
  const [wpCoords, setWpCoords] = useState('');

  const [draftOrigin, setDraftOrigin] = useState(holdings[0]?.id || '');
  const [draftDest, setDraftDest] = useState(
    realms.find((r) => r.relation !== 'WAR')?.id || realms[0]?.id || '',
  );
  const [draftEscorts, setDraftEscorts] = useState<string[]>([]);

  const selectedConvoy =
    convoys.find((c) => c.id === selectedConvoyId) || convoys[0] || null;

  const totalGross = holdings.reduce((s, h) => s + h.grossIncome, 0);
  const holdUpkeep = holdings.reduce((s, h) => s + h.upkeep, 0);
  const regUpkeep = regiments.reduce((s, r) => s + r.upkeepPerCycle, 0);
  const convoyIncome = convoys.reduce((s, c) => s + Math.round(c.estimatedProfit * 0.45), 0);
  const netCycle = totalGross + convoyIncome - holdUpkeep - regUpkeep;

  const eligibleForEscort = regiments.filter(
    (r) =>
      r.status === 'idle' ||
      r.status === 'garrison' ||
      (selectedConvoy && r.assignedConvoyId === selectedConvoy.id),
  );

  const freeRegimentsForNew = regiments.filter(
    (r) => r.status === 'idle' || r.status === 'garrison',
  );

  return (
    <div className="flex-1 flex flex-col min-h-0">
      {/* Architectural Underline Subtab Bar */}
      <div className={`px-5 h-10 shrink-0 flex items-center justify-between ${t.subTabBar}`}>
        <div className="flex items-center gap-5 h-full">
          {(
            [
              ['treasury', 'Treasury & Ledger', null],
              ['convoys', 'Trade Convoys', convoys.length],
              ['markets', 'Pooled Markets', marketStock.length],
            ] as Array<[EconomySubTab, string, number | null]>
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
          {subTab === 'convoys'
            ? 'Armored trotting wagons · Manual detour waypoints & Xaero route plotting'
            : subTab === 'markets'
              ? 'Buy-only pool restocked passively by villages & in bulk by completed convoy trips'
              : 'All hold profits auto-deposit into Royal Treasury each cycle'}
        </span>
      </div>

      {/* TREASURY SUBTAB — CROWN HERO BALANCE + CLEAN LEDGER TABLE */}
      {subTab === 'treasury' && (
        <div className="flex-1 overflow-y-auto p-6">
          <div className="max-w-6xl mx-auto space-y-5">
            {/* TIER 1: TREASURY HERO */}
            <section className={`rounded-lg overflow-hidden ${t.heroCard}`}>
              <div className="p-5 flex flex-wrap items-center justify-between gap-4">
                <div>
                  <div className={`text-xs ${t.textMuted}`}>
                    Royal Exchequer · Auto-Depositing Every Cycle
                  </div>
                  <div className="text-3xl font-bold font-mono tabular-nums text-[#C4964C] mt-1">
                    {treasury.toLocaleString()} ◈
                  </div>
                </div>
                <div className="text-right">
                  <div className={`text-xs ${t.textMuted}`}>Net Cashflow / Cycle</div>
                  <div
                    className={`text-2xl font-bold font-mono tabular-nums mt-0.5 ${
                      netCycle >= 0 ? 'text-[#2E8555]' : 'text-[#B23B3B]'
                    }`}
                  >
                    {netCycle >= 0 ? `+${netCycle}` : netCycle} ◈
                  </div>
                </div>
              </div>

              <div className={`grid grid-cols-1 sm:grid-cols-3 divide-y sm:divide-y-0 sm:divide-x ${t.divider} ${t.heroStrip}`}>
                <div className="px-5 py-3">
                  <div className={`text-[11px] font-medium ${t.textMuted}`}>Gross Revenue / Cycle</div>
                  <div className="text-base font-bold font-mono tabular-nums text-[#2E8555] mt-0.5">
                    +{(totalGross + convoyIncome).toLocaleString()} ◈
                  </div>
                  <div className={`text-[11px] ${t.textSecondary}`}>
                    Holds +{totalGross} · Convoys +{convoyIncome}
                  </div>
                </div>
                <div className="px-5 py-3">
                  <div className={`text-[11px] font-medium ${t.textMuted}`}>Hold &amp; Military Upkeep</div>
                  <div className="text-base font-bold font-mono tabular-nums text-[#B23B3B] mt-0.5">
                    -{(holdUpkeep + regUpkeep).toLocaleString()} ◈
                  </div>
                  <div className={`text-[11px] ${t.textSecondary}`}>
                    Holds -{holdUpkeep} · Regiments -{regUpkeep}
                  </div>
                </div>
                <div className="px-5 py-3">
                  <div className={`text-[11px] font-medium ${t.textMuted}`}>Treasury Flow</div>
                  <div className={`text-sm font-semibold mt-1 ${t.textPrimary}`}>
                    Automatic Collection Active
                  </div>
                  <div className={`text-[11px] ${t.textSecondary}`}>
                    All {holdings.length} holds deposit directly
                  </div>
                </div>
              </div>
            </section>

            {/* TIER 3: QUIET REFERENCE LEDGER TABLE */}
            <section className={`rounded-lg overflow-hidden ${t.referenceCard}`}>
              <div className={`px-5 py-3.5 flex items-center justify-between border-b ${t.divider}`}>
                <div>
                  <h3 className={`text-sm font-semibold ${t.heading}`}>
                    Hold Revenue &amp; Upkeep Breakdown
                  </h3>
                  <p className={`text-[11px] ${t.textMuted}`}>
                    No manual collection needed — net emerald yield flows straight into your Royal Treasury.
                  </p>
                </div>
              </div>

              <table className="w-full text-left border-collapse">
                <thead>
                  <tr className={`border-b text-[10px] uppercase tracking-wider font-semibold ${t.divider} ${t.well} ${t.textMuted}`}>
                    <th className="py-2.5 px-5">Holding</th>
                    <th className="py-2.5 px-3">Biome</th>
                    <th className="py-2.5 px-3 text-right">Gross / Cycle</th>
                    <th className="py-2.5 px-3 text-right">Upkeep / Cycle</th>
                    <th className="py-2.5 px-5 text-right">Net Auto-Deposit</th>
                  </tr>
                </thead>
                <tbody className={`divide-y ${t.divider}`}>
                  {holdings.map((h) => (
                    <tr key={h.id} className="text-xs">
                      <td className="py-3 px-5">
                        <span className={`font-semibold ${t.textPrimary}`}>{h.name}</span>
                        <span className={`ml-2 text-[10px] font-mono ${t.textMuted}`}>T{h.tier}</span>
                      </td>
                      <td className={`py-3 px-3 ${t.textSecondary}`}>{h.biomeLabel}</td>
                      <td className="py-3 px-3 text-right font-mono tabular-nums text-[#2E8555]">
                        +{h.grossIncome} ◈
                      </td>
                      <td className="py-3 px-3 text-right font-mono tabular-nums text-[#B23B3B]">
                        -{h.upkeep} ◈
                      </td>
                      <td className="py-3 px-5 text-right font-mono font-semibold tabular-nums text-[#2E8555]">
                        +{h.grossIncome - h.upkeep} ◈
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </section>
          </div>
        </div>
      )}

      {/* TRADE CONVOYS SUBTAB — RECESSED RAIL + CROWN HERO + ESCORT WORKBENCH */}
      {subTab === 'convoys' && (
        <div className="flex-1 flex min-h-0">
          <aside className={`w-80 shrink-0 flex flex-col border-r ${t.sidebarRail}`}>
            <div className={`p-3 border-b flex items-center justify-between gap-2 ${t.divider}`}>
              <span className={`text-xs font-semibold ${t.textPrimary}`}>
                Active Convoys ({convoys.length} / 4)
              </span>
              <button
                type="button"
                onClick={() => setCreatingConvoy((v) => !v)}
                className={`px-2.5 py-1 text-[11px] rounded flex items-center gap-1 ${t.btnPrimary}`}
              >
                <Plus className="w-3 h-3" />
                New Route
              </button>
            </div>

            <div className="flex-1 overflow-y-auto">
              {convoys.map((c) => {
                const selected = !creatingConvoy && c.id === selectedConvoy?.id;
                return (
                  <button
                    key={c.id}
                    type="button"
                    onClick={() => {
                      setCreatingConvoy(false);
                      setEditingRoute(false);
                      setSelectedConvoyId(c.id);
                    }}
                    className={`w-full text-left px-4 py-3 transition-colors ${
                      selected ? t.listRowSelected : t.listRow
                    }`}
                  >
                    <div className="flex items-center justify-between gap-2">
                      <span className={`text-xs font-semibold truncate ${t.textPrimary}`}>
                        {c.name}
                      </span>
                      <span
                        className={`text-[10px] font-semibold uppercase ${
                          c.status === 'rerouting' ? 'text-[#C97B2B]' : 'text-[#2E8555]'
                        }`}
                      >
                        {c.status}
                      </span>
                    </div>
                    <div className={`text-[11px] mt-1 flex items-center gap-1 ${t.textSecondary}`}>
                      <span className="truncate">{c.originName}</span>
                      <ArrowRight className="w-3 h-3 shrink-0" />
                      <span className="truncate">{c.destinationName}</span>
                    </div>
                    <div className={`mt-2 flex items-center justify-between text-[10px] font-mono tabular-nums ${t.textMuted}`}>
                      <span>Escorts: {c.escortRegimentIds.length}/3</span>
                      <span className="text-[#2E8555]">+{c.estimatedProfit} ◈</span>
                    </div>
                  </button>
                );
              })}
            </div>
          </aside>

          <div className="flex-1 overflow-y-auto p-5">
            {creatingConvoy ? (
              <div className={`max-w-3xl rounded-lg p-5 space-y-4 ${t.card}`}>
                <div className="flex items-center justify-between">
                  <div>
                    <div className={`text-[10px] uppercase tracking-widest font-semibold ${t.textMuted}`}>
                      Trade Route Dispatch
                    </div>
                    <h2 className={`text-xl font-semibold ${t.heading}`}>
                      Establish Armored Wagon Convoy
                    </h2>
                  </div>
                  <button
                    type="button"
                    onClick={() => setCreatingConvoy(false)}
                    className={`p-1.5 rounded ${t.btnGhost}`}
                  >
                    <X className="w-4 h-4" />
                  </button>
                </div>

                <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
                  <div>
                    <label className={`block text-[10px] uppercase tracking-wider font-semibold mb-1.5 ${t.textMuted}`}>
                      Origin Holding
                    </label>
                    <select
                      value={draftOrigin}
                      onChange={(e) => setDraftOrigin(e.target.value)}
                      className={`w-full px-3 py-2 text-xs rounded-md ${t.input}`}
                    >
                      {holdings.map((h) => (
                        <option key={h.id} value={h.id}>
                          {h.name} (T{h.tier})
                        </option>
                      ))}
                    </select>
                  </div>
                  <div>
                    <label className={`block text-[10px] uppercase tracking-wider font-semibold mb-1.5 ${t.textMuted}`}>
                      Trade Destination Realm
                    </label>
                    <select
                      value={draftDest}
                      onChange={(e) => setDraftDest(e.target.value)}
                      className={`w-full px-3 py-2 text-xs rounded-md ${t.input}`}
                    >
                      {realms
                        .filter((r) => r.relation !== 'WAR')
                        .map((r) => (
                          <option key={r.id} value={r.id}>
                            {r.capitalName} ({r.name} · {r.relation})
                          </option>
                        ))}
                    </select>
                  </div>
                </div>

                <div>
                  <div className={`text-[10px] uppercase tracking-wider font-semibold mb-2 ${t.textMuted}`}>
                    Assign Escort Regiments (0–3 · Left Flank / Right Flank / Rear Guard)
                  </div>
                  {freeRegimentsForNew.length === 0 ? (
                    <div className={`p-3 rounded text-xs ${t.well} ${t.textMuted}`}>
                      No idle or garrison regiments available. Convoy can still run unescorted (high raid risk).
                    </div>
                  ) : (
                    <div className="grid grid-cols-1 sm:grid-cols-2 gap-2">
                      {freeRegimentsForNew.map((r) => {
                        const checked = draftEscorts.includes(r.id);
                        return (
                          <button
                            key={r.id}
                            type="button"
                            onClick={() =>
                              setDraftEscorts((prev) =>
                                checked
                                  ? prev.filter((id) => id !== r.id)
                                  : prev.length < 3
                                    ? [...prev, r.id]
                                    : prev,
                              )
                            }
                            className={`p-2.5 rounded-md text-left border transition-colors ${
                              checked
                                ? 'border-[#C4964C] bg-[#C4964C]/12'
                                : `${t.well}`
                            }`}
                          >
                            <div className={`text-xs font-semibold ${t.textPrimary}`}>{r.name}</div>
                            <div className={`text-[11px] ${t.textMuted}`}>
                              {r.doctrine} · {r.strength}/{r.maxStrength} soldiers
                            </div>
                          </button>
                        );
                      })}
                    </div>
                  )}
                </div>

                <div className={`pt-3 border-t flex items-center justify-between ${t.divider}`}>
                  <span className={`text-xs ${t.textSecondary}`}>
                    Armored Trotting Wagon + 2 Horses + {draftEscorts.length} escort regiment(s)
                  </span>
                  <button
                    type="button"
                    onClick={() => {
                      onDispatchConvoy(draftOrigin, draftDest, draftEscorts);
                      setDraftEscorts([]);
                      setCreatingConvoy(false);
                    }}
                    className={`px-4 py-2 text-xs rounded-md ${t.btnPrimary}`}
                  >
                    Launch Trade Convoy (250 ◈)
                  </button>
                </div>
              </div>
            ) : selectedConvoy ? (
              <div className="max-w-4xl space-y-5">
                {/* TIER 1: SELECTED CONVOY HERO */}
                <div className={`rounded-lg p-5 ${t.heroCard}`}>
                  <div className="flex flex-wrap items-start justify-between gap-4">
                    <div>
                      <div className={`text-[10px] uppercase tracking-widest font-semibold ${t.textMuted}`}>
                        Virtualized → Physical Armored Trotting Wagon
                      </div>
                      <h2 className={`text-2xl font-semibold mt-0.5 ${t.heading}`}>
                        {selectedConvoy.name}
                      </h2>
                      <div className={`text-xs mt-1 flex items-center gap-2 ${t.textSecondary}`}>
                        <span>{selectedConvoy.originName}</span>
                        <ArrowRight className="w-3.5 h-3.5 text-[#C4964C]" />
                        <span>
                          {selectedConvoy.destinationName} ({selectedConvoy.destinationRealm})
                        </span>
                      </div>
                    </div>

                    <div className="flex flex-wrap items-center gap-2">
                      <button
                        type="button"
                        onClick={() =>
                          onLocateOnMap(selectedConvoy.name, selectedConvoy.coords.x, selectedConvoy.coords.z)
                        }
                        className={`px-3 py-1.5 text-xs rounded-md flex items-center gap-1.5 ${t.btnSecondary}`}
                      >
                        <Map className="w-3.5 h-3.5 text-[#C4964C]" />
                        Locate on Map
                      </button>
                      <button
                        type="button"
                        onClick={() => setEditingRoute((v) => !v)}
                        className={`px-3 py-1.5 text-xs rounded-md flex items-center gap-1.5 ${
                          editingRoute ? t.btnPrimary : t.btnSecondary
                        }`}
                      >
                        <Route className="w-3.5 h-3.5" />
                        Alter Route ({selectedConvoy.waypoints.length} pts)
                      </button>
                      <button
                        type="button"
                        onClick={() => onToggleConvoyThreatAware(selectedConvoy.id)}
                        className={`px-3 py-1.5 text-xs rounded-md flex items-center gap-1.5 ${
                          selectedConvoy.threatAware ? t.btnSecondary : t.btnGhost
                        }`}
                      >
                        <Compass className="w-3.5 h-3.5 text-[#C4964C]" />
                        Threat-Aware: {selectedConvoy.threatAware ? 'ON' : 'OFF'}
                      </button>
                    </div>
                  </div>

                  {selectedConvoy.threatWarning && (
                    <div className="mt-4 p-3 rounded-md bg-[#C97B2B]/14 border border-[#C97B2B]/40 flex items-center gap-2.5 text-xs">
                      <AlertTriangle className="w-4 h-4 text-[#C97B2B] shrink-0" />
                      <span className={t.textPrimary}>{selectedConvoy.threatWarning}</span>
                    </div>
                  )}

                  {/* Manual Route & Detour Editor Drawer */}
                  {editingRoute && (
                    <div className={`mt-4 p-4 rounded-md space-y-3 border border-[#C4964C]/50 ${t.well}`}>
                      <div className="flex flex-wrap items-center justify-between gap-2">
                        <div>
                          <div className={`text-xs font-semibold ${t.textPrimary}`}>
                            Manual Convoy Routing & Avoidance
                          </div>
                          <div className={`text-[11px] ${t.textMuted}`}>
                            Drop detour waypoints here or plot directly on Xaero World Map to steer around hostile territory.
                          </div>
                        </div>
                        <button
                          type="button"
                          onClick={() =>
                            onNotify(`Opened Xaero Map route editor for ${selectedConvoy.name} — right-click map to pin detour`)
                          }
                          className={`px-3 py-1.5 text-xs rounded-md flex items-center gap-1.5 ${t.btnPrimary}`}
                        >
                          <MapPin className="w-3.5 h-3.5" />
                          Plot Route on Xaero Map
                        </button>
                      </div>

                      {/* Avoid Kingdoms Toggle Chips */}
                      <div>
                        <div className={`text-[10px] uppercase tracking-wider font-semibold mb-1.5 ${t.textMuted}`}>
                          Avoid Territory of Kingdoms
                        </div>
                        <div className="flex flex-wrap gap-1.5">
                          {realms.map((r) => {
                            const avoided = selectedConvoy.avoidRealmIds.includes(r.id);
                            return (
                              <button
                                key={r.id}
                                type="button"
                                onClick={() => onToggleConvoyAvoidRealm(selectedConvoy.id, r.id)}
                                className={`px-2.5 py-1 text-[11px] rounded border transition-colors ${
                                  avoided
                                    ? 'border-[#B23B3B] bg-[#B23B3B]/15 text-[#B23B3B] font-semibold'
                                    : `${t.badgeNeutral}`
                                }`}
                              >
                                {avoided ? '✕ Avoiding ' : '+ Avoid '}
                                {r.name}
                              </button>
                            );
                          })}
                        </div>
                      </div>

                      {/* Waypoints List */}
                      <div className="space-y-1.5">
                        <div className={`text-[10px] uppercase tracking-wider font-semibold ${t.textMuted}`}>
                          Active Route Waypoints
                        </div>
                        {selectedConvoy.waypoints.map((wp, idx) => (
                          <div
                            key={wp.id}
                            className={`px-3 py-2 rounded flex items-center justify-between text-xs ${t.card}`}
                          >
                            <div className="flex items-center gap-2">
                              <span className="font-mono text-[10px] text-[#C4964C] font-bold">
                                #{idx + 1}
                              </span>
                              <span className={`font-medium ${t.textPrimary}`}>{wp.label}</span>
                              <span className={`font-mono text-[11px] ${t.textMuted}`}>
                                ({wp.coords})
                              </span>
                            </div>
                            <button
                              type="button"
                              onClick={() => onRemoveConvoyWaypoint(selectedConvoy.id, wp.id)}
                              className={`p-1 rounded ${t.btnGhost}`}
                              title="Remove waypoint"
                            >
                              <Trash2 className="w-3.5 h-3.5" />
                            </button>
                          </div>
                        ))}
                      </div>

                      {/* Quick Add Custom Detour Waypoint */}
                      <div className="flex flex-wrap gap-2 pt-1">
                        <input
                          type="text"
                          value={wpLabel}
                          onChange={(e) => setWpLabel(e.target.value)}
                          placeholder="Detour name (e.g. Safe East Bridge)"
                          className={`flex-1 min-w-[160px] px-2.5 py-1.5 text-xs rounded-md ${t.input}`}
                        />
                        <input
                          type="text"
                          value={wpCoords}
                          onChange={(e) => setWpCoords(e.target.value)}
                          placeholder="X, Z (e.g. 420, -310)"
                          className={`w-36 px-2.5 py-1.5 text-xs font-mono rounded-md ${t.input}`}
                        />
                        <button
                          type="button"
                          onClick={() => {
                            if (!wpLabel.trim()) return;
                            onAddConvoyWaypoint(
                              selectedConvoy.id,
                              wpLabel.trim(),
                              wpCoords.trim() || '310, -240',
                            );
                            setWpLabel('');
                            setWpCoords('');
                          }}
                          className={`px-3 py-1.5 text-xs rounded-md ${t.btnSecondary}`}
                        >
                          + Add Detour
                        </button>
                      </div>
                    </div>
                  )}

                  {/* Route Progress Bar */}
                  <div className={`mt-4 pt-4 border-t ${t.divider}`}>
                    <div className="flex items-center justify-between text-xs mb-1.5">
                      <span className={`font-semibold flex items-center gap-1.5 ${t.textPrimary}`}>
                        <Truck className="w-3.5 h-3.5 text-[#C4964C]" />
                        Leg Progress ({selectedConvoy.status})
                      </span>
                      <span className={`font-mono tabular-nums ${t.textSecondary}`}>
                        {selectedConvoy.progressPct}% · Est. payout +{selectedConvoy.estimatedProfit} ◈
                      </span>
                    </div>
                    <div className={`h-2 rounded-full overflow-hidden ${t.progressTrack}`}>
                      <div
                        className="h-full bg-[#C4964C] rounded-full transition-all"
                        style={{ width: `${selectedConvoy.progressPct}%` }}
                      />
                    </div>
                    <div className="grid grid-cols-1 sm:grid-cols-2 gap-3 mt-3">
                      <div className={`rounded-md p-2.5 text-xs ${t.well}`}>
                        <div className={`text-[10px] uppercase tracking-wider font-semibold ${t.textMuted}`}>
                          Outbound Cargo
                        </div>
                        <div className={`mt-0.5 font-medium ${t.textPrimary}`}>
                          {selectedConvoy.cargoOut}
                        </div>
                      </div>
                      <div className={`rounded-md p-2.5 text-xs ${t.well}`}>
                        <div className={`text-[10px] uppercase tracking-wider font-semibold ${t.textMuted}`}>
                          Return Cargo (Restocks Pooled Market on Arrival)
                        </div>
                        <div className={`mt-0.5 font-medium ${t.textPrimary}`}>
                          {selectedConvoy.cargoReturn}
                        </div>
                      </div>
                    </div>
                  </div>
                </div>

                {/* TIER 2: CONVOY ESCORT WORKBENCH */}
                <section className={`rounded-lg overflow-hidden ${t.workbenchCard}`}>
                  <div className={`px-5 py-3 flex flex-wrap items-center justify-between gap-2 ${t.workbenchHeader}`}>
                    <div>
                      <h3 className={`text-sm font-semibold flex items-center gap-2 ${t.heading}`}>
                        <ShieldCheck className="w-4 h-4 text-[#C4964C]" />
                        Convoy Escort Formation ({selectedConvoy.escortRegimentIds.length} / 3)
                      </h3>
                      <p className={`text-[11px] ${t.textMuted}`}>
                        Escorts march on Left, Right, and Rear of the wagon; pursue threats briefly, then return to tether.
                      </p>
                    </div>
                  </div>
                  <div className="p-5">

                  <div className="grid grid-cols-1 sm:grid-cols-3 gap-3 mb-4">
                    {FORMATION_SLOTS.map((slotLabel, idx) => {
                      const regId = selectedConvoy.escortRegimentIds[idx];
                      const reg = regiments.find((r) => r.id === regId);
                      return (
                        <div
                          key={slotLabel}
                          className={`rounded-md p-3 border ${
                            reg
                              ? 'border-[#C4964C]/60 bg-[#C4964C]/8'
                              : `${t.well} border-dashed`
                          }`}
                        >
                          <div className={`text-[10px] uppercase tracking-wider font-semibold ${t.textMuted}`}>
                            {slotLabel}
                          </div>
                          {reg ? (
                            <div className="mt-1.5">
                              <div className={`text-xs font-semibold ${t.textPrimary}`}>{reg.name}</div>
                              <div className={`text-[11px] font-mono tabular-nums ${t.textSecondary}`}>
                                {reg.strength}/{reg.maxStrength} · {reg.troopClass}
                              </div>
                              <button
                                type="button"
                                onClick={() => onToggleEscort(selectedConvoy.id, reg.id)}
                                className={`mt-2 text-[11px] underline ${t.textMuted} hover:text-[#B23B3B]`}
                              >
                                Detach escort
                              </button>
                            </div>
                          ) : (
                            <div className={`text-xs mt-2 ${t.textMuted}`}>Unassigned slot</div>
                          )}
                        </div>
                      );
                    })}
                  </div>

                  <div className={`pt-3 border-t ${t.divider}`}>
                    <div className={`text-[10px] uppercase tracking-wider font-semibold mb-2 ${t.textMuted}`}>
                      Available Regiments to Attach
                    </div>
                    <div className="flex flex-wrap gap-2">
                      {eligibleForEscort
                        .filter((r) => !selectedConvoy.escortRegimentIds.includes(r.id))
                        .map((r) => (
                          <button
                            key={r.id}
                            type="button"
                            disabled={selectedConvoy.escortRegimentIds.length >= 3}
                            onClick={() => onToggleEscort(selectedConvoy.id, r.id)}
                            className={`px-3 py-1.5 text-xs rounded-md flex items-center gap-1.5 disabled:opacity-40 ${t.btnSecondary}`}
                          >
                            <Shield className="w-3.5 h-3.5 text-[#C4964C]" />
                            Attach {r.name} ({r.strength})
                          </button>
                        ))}
                    </div>
                  </div>
                  </div>
                </section>
              </div>
            ) : null}
          </div>
        </div>
      )}

      {/* POOLED MARKETS SUBTAB — CLARIFIED DOMESTIC + CONVOY SUPPLY FLOW */}
      {subTab === 'markets' && (
        <div className="flex-1 overflow-y-auto p-5">
          <div className="max-w-6xl mx-auto space-y-4">
            <div className={`rounded-lg p-4 flex flex-wrap items-center justify-between gap-3 ${t.card}`}>
              <div>
                <div className={`text-xs font-semibold ${t.textPrimary}`}>
                  How Your Kingdom&apos;s Pooled Market Restocks (Buy-Only)
                </div>
                <p className={`text-[11px] mt-0.5 ${t.textSecondary}`}>
                  <strong>Domestic Villages</strong> within 512m steadily trickle their biome goods every cycle, while <strong>Linked Trade Convoys</strong> unload bulk shipments of foreign biome goods upon completing each round trip.
                </p>
              </div>
              <span className={`text-[11px] font-mono tabular-nums px-2.5 py-1 rounded ${t.badgeNeutral}`}>
                Active Convoys: {convoys.length}
              </span>
            </div>

            {marketStock.length === 0 ? (
              <div className={`rounded-lg p-8 text-center space-y-2 ${t.card}`}>
                <Package className={`w-8 h-8 mx-auto opacity-50 ${t.textMuted}`} />
                <div className={`text-sm font-semibold ${t.textPrimary}`}>
                  No Pooled Market Goods Yet
                </div>
                <p className={`text-xs max-w-md mx-auto ${t.textSecondary}`}>
                  Pooled markets are dynamically generated from villages within 512m of your holdings and active trade convoys connected to other kingdoms. Stock fills up as caravans arrive.
                </p>
              </div>
            ) : (
            <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-4">
              {marketStock.map((item) => {
                const pct = Math.round((item.stock / item.maxStock) * 100);
                const packCost = item.unitPrice * 10;
                return (
                  <div key={item.id} className={`rounded-lg p-4 flex flex-col justify-between gap-3 ${t.card}`}>
                    <div>
                      <div className="flex items-center justify-between gap-2">
                        <span className={`text-[10px] uppercase tracking-wider font-semibold ${t.textMuted}`}>
                          {item.specialtyLabel}
                        </span>
                        <span className="font-mono text-xs font-bold tabular-nums text-[#C4964C]">
                          {item.unitPrice} ◈ / ea
                        </span>
                      </div>
                      <h3 className={`text-sm font-semibold mt-1 flex items-center gap-1.5 ${t.textPrimary}`}>
                        <Package className="w-4 h-4 text-[#C4964C]" />
                        {item.name}
                      </h3>

                      <div className={`mt-2 p-2 rounded text-[11px] space-y-0.5 ${t.well}`}>
                        <div className={t.textSecondary}>{item.supplyOriginSummary}</div>
                        <div className="flex items-center justify-between font-mono text-[10px] text-[#2E8555]">
                          <span>Village: +{item.domesticRestockPerCycle}/cyc</span>
                          <span>Convoy: +{item.convoyRestockPerTrip}/trip</span>
                        </div>
                      </div>

                      <div className="mt-3">
                        <div className="flex items-center justify-between text-[11px] font-mono tabular-nums mb-1">
                          <span className={t.textSecondary}>Available Stock</span>
                          <span className={t.textPrimary}>
                            {item.stock} / {item.maxStock}
                          </span>
                        </div>
                        <div className={`h-1.5 rounded-full overflow-hidden ${t.progressTrack}`}>
                          <div
                            className="h-full bg-[#36A269] rounded-full transition-all"
                            style={{ width: `${pct}%` }}
                          />
                        </div>
                      </div>
                    </div>

                    <div className={`pt-3 border-t flex items-center justify-between gap-2 ${t.divider}`}>
                      <span className={`text-[11px] font-mono tabular-nums ${t.textMuted}`}>
                        10× crate: {packCost} ◈
                      </span>
                      <button
                        type="button"
                        disabled={item.stock < 10 || treasury < packCost}
                        onClick={() => onBuyMarketItem(item.id, 10)}
                        className={`px-3 py-1.5 text-xs rounded-md flex items-center gap-1.5 disabled:opacity-40 ${t.btnPrimary}`}
                      >
                        <ShoppingBag className="w-3.5 h-3.5" />
                        Buy 10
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
    </div>
  );
};
