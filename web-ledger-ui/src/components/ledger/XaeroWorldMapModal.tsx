import React, { useMemo, useState } from 'react';
import {
  Bot,
  Crosshair,
  ExternalLink,
  Eye,
  Flag,
  Layers,
  Lock,
  MapPin,
  Shield,
  Swords,
  Truck,
  X,
} from 'lucide-react';
import type {
  BattalionRecord,
  ForeignRealm,
  HoldHeraldry,
  HoldingRecord,
  LedgerThemeMode,
  RegimentRecord,
  TradeConvoy,
} from '../../types/ledger';
import { HeraldryShield } from './HeraldryShield';
import { getTheme } from './themeTokens';

const WORLD_BOUNDS = {
  minX: -1150,
  maxX: 1650,
  minZ: -1100,
  maxZ: 750,
};

function worldToSvg(x: number, z: number): { sx: number; sy: number } {
  const sx = ((x - WORLD_BOUNDS.minX) / (WORLD_BOUNDS.maxX - WORLD_BOUNDS.minX)) * 100;
  const sy = ((z - WORLD_BOUNDS.minZ) / (WORLD_BOUNDS.maxZ - WORLD_BOUNDS.minZ)) * 68;
  return {
    sx: Math.max(4, Math.min(96, sx)),
    sy: Math.max(6, Math.min(62, sy)),
  };
}

export type XaeroSelection =
  | { kind: 'battalion'; id: string }
  | { kind: 'regiment'; id: string }
  | { kind: 'hold'; id: string }
  | null;

interface XaeroWorldMapModalProps {
  themeMode: LedgerThemeMode;
  focusTarget: { label: string; x: number; z: number } | null;
  kingdomHeraldry: HoldHeraldry;
  holdings: HoldingRecord[];
  battalions: BattalionRecord[];
  regiments: RegimentRecord[];
  convoys: TradeConvoy[];
  realms: ForeignRealm[];
  onOpenBattalionInLedger: (battalionId: string) => void;
  onOpenRegimentInLedger: (regimentId: string) => void;
  onOpenHoldInLedger: (holdId: string) => void;
  onOrderBattalion: (battalionId: string, order: BattalionRecord['order'], holdName?: string) => void;
  onToggleBattalionAuto: (battalionId: string) => void;
  onClose: () => void;
}

export const XaeroWorldMapModal: React.FC<XaeroWorldMapModalProps> = ({
  themeMode,
  focusTarget,
  kingdomHeraldry,
  holdings,
  battalions,
  regiments,
  convoys,
  realms,
  onOpenBattalionInLedger,
  onOpenRegimentInLedger,
  onOpenHoldInLedger,
  onOrderBattalion,
  onToggleBattalionAuto,
  onClose,
}) => {
  const t = getTheme(themeMode);

  // Auto-select matching battalion, regiment, or hold if focusTarget matches
  const initialSelection = useMemo<XaeroSelection>(() => {
    if (!focusTarget) {
      const firstFormed = battalions.find((b) => b.regimentIds.length > 0);
      return firstFormed ? { kind: 'battalion', id: firstFormed.id } : null;
    }
    const bat = battalions.find(
      (b) => b.name.toLowerCase() === focusTarget.label.toLowerCase(),
    );
    if (bat) return { kind: 'battalion', id: bat.id };
    const reg = regiments.find(
      (r) => r.name.toLowerCase() === focusTarget.label.toLowerCase(),
    );
    if (reg) {
      if (reg.battalionId) return { kind: 'battalion', id: reg.battalionId };
      return { kind: 'regiment', id: reg.id };
    }
    const hold = holdings.find(
      (h) => h.name.toLowerCase() === focusTarget.label.toLowerCase(),
    );
    if (hold) return { kind: 'hold', id: hold.id };
    return null;
  }, [focusTarget, battalions, regiments, holdings]);

  const [selection, setSelection] = useState<XaeroSelection>(initialSelection);
  const [groupBattalions, setGroupBattalions] = useState<boolean>(true);
  const [expandedBatIds, setExpandedBatIds] = useState<string[]>([]);
  const [marchHoldId, setMarchHoldId] = useState<string>(holdings[0]?.id || '');

  // Formed battalions (at least 1 assigned regiment)
  const formedBattalions = useMemo(
    () => battalions.filter((b) => b.regimentIds.length > 0),
    [battalions],
  );

  // Regiments that belong to a grouped (non-expanded) battalion are collapsed into the Battalion marker!
  const groupedRegimentIds = useMemo(() => {
    if (!groupBattalions) return new Set<string>();
    const set = new Set<string>();
    formedBattalions.forEach((b) => {
      if (!expandedBatIds.includes(b.id)) {
        b.regimentIds.forEach((id) => set.add(id));
      }
    });
    return set;
  }, [groupBattalions, formedBattalions, expandedBatIds]);

  const standaloneRegiments = useMemo(
    () => regiments.filter((r) => !groupedRegimentIds.has(r.id)),
    [regiments, groupedRegimentIds],
  );

  const selectedBat =
    selection?.kind === 'battalion'
      ? battalions.find((b) => b.id === selection.id) || null
      : null;
  const selectedReg =
    selection?.kind === 'regiment'
      ? regiments.find((r) => r.id === selection.id) || null
      : null;
  const selectedHold =
    selection?.kind === 'hold'
      ? holdings.find((h) => h.id === selection.id) || null
      : null;

  const selectedBatMembers = useMemo(() => {
    if (!selectedBat) return [];
    return selectedBat.regimentIds
      .map((id) => regiments.find((r) => r.id === id))
      .filter((r): r is RegimentRecord => Boolean(r));
  }, [selectedBat, regiments]);

  const toggleExpandBat = (batId: string) => {
    setExpandedBatIds((prev) =>
      prev.includes(batId) ? prev.filter((id) => id !== batId) : [...prev, batId],
    );
  };

  const focusPos = focusTarget ? worldToSvg(focusTarget.x, focusTarget.z) : null;

  return (
    <div className="fixed inset-0 z-50 bg-black/75 backdrop-blur-[2px] flex items-center justify-center p-4">
      <div className="w-full max-w-6xl h-[88vh] rounded-xl overflow-hidden flex flex-col bg-[#0D131A] border border-[#2C3E50] text-[#ECE6DA] shadow-2xl">
        {/* Xaero Top Bar */}
        <div className="px-5 py-3 shrink-0 bg-[#111922] border-b border-[#243444] flex flex-wrap items-center justify-between gap-3">
          <div className="flex items-center gap-3">
            <div>
              <div className="text-[10px] uppercase tracking-widest text-[#C4964C] font-semibold">
                Xaero World Map · Realmforge Tactical Layer
              </div>
              <h2 className="font-[var(--font-display)] text-base font-semibold text-[#F7EFE0]">
                {focusTarget
                  ? `Focused on ${focusTarget.label} (X ${focusTarget.x}, Z ${focusTarget.z})`
                  : 'Kingdom Strategic Map — Click Any Battalion, Regiment, or Hold'}
              </h2>
            </div>
          </div>

          <div className="flex items-center gap-3">
            <label className="flex items-center gap-2 text-xs text-[#C7D3DF] bg-[#17222E] border border-[#2C3F52] px-3 py-1.5 rounded-md cursor-pointer select-none">
              <input
                type="checkbox"
                checked={groupBattalions}
                onChange={(e) => setGroupBattalions(e.target.checked)}
                className="accent-[#C4964C]"
              />
              <Layers className="w-3.5 h-3.5 text-[#C4964C]" />
              <span>Group Formed Battalions</span>
            </label>

            <button
              type="button"
              onClick={onClose}
              aria-label="Close Xaero World Map"
              className="px-3 py-1.5 rounded-md text-xs font-semibold bg-[#1B2734] border border-[#32465B] text-[#E6DFD1] hover:border-[#C4964C] hover:text-white flex items-center gap-1.5 transition-colors"
            >
              <X className="w-3.5 h-3.5" />
              Return to Ledger
            </button>
          </div>
        </div>

        {/* Main Split: Xaero Tactical Canvas + Selected Unit Command Drawer */}
        <div className="flex-1 min-h-0 grid grid-cols-1 lg:grid-cols-12 overflow-hidden">
          {/* Left 8 Columns: Xaero Chunk Map */}
          <div className="lg:col-span-8 flex flex-col min-h-[340px] border-b lg:border-b-0 lg:border-r border-[#243444] bg-[#091016] relative">
            <div className="flex-1 relative select-none overflow-hidden">
              <svg
                viewBox="0 0 100 68"
                className="w-full h-full block"
                role="img"
                aria-label="Xaero World Map with grouped battalions"
              >
                <defs>
                  <pattern id="xaeroFullChunks" width="4" height="4" patternUnits="userSpaceOnUse">
                    <path
                      d="M 4 0 L 0 0 0 4"
                      fill="none"
                      stroke="#142230"
                      strokeWidth="0.18"
                    />
                  </pattern>
                  <pattern id="xaeroRegions" width="16" height="16" patternUnits="userSpaceOnUse">
                    <path
                      d="M 16 0 L 0 0 0 16"
                      fill="none"
                      stroke="#1D3042"
                      strokeWidth="0.28"
                    />
                  </pattern>
                </defs>

                {/* Base Xaero Terrain & Chunk Grid */}
                <rect width="100" height="68" fill="#0A1219" />
                <ellipse cx="52" cy="41" rx="30" ry="17" fill="#172A1E" opacity="0.55" />
                <ellipse cx="32" cy="20" rx="20" ry="12" fill="#1E2733" opacity="0.6" />
                <ellipse cx="83" cy="54" rx="17" ry="13" fill="#10293F" opacity="0.55" />
                <ellipse cx="22" cy="48" rx="16" ry="11" fill="#15261B" opacity="0.5" />
                <rect width="100" height="68" fill="url(#xaeroFullChunks)" />
                <rect width="100" height="68" fill="url(#xaeroRegions)" />

                {/* Focus Pulse Ring */}
                {focusPos && (
                  <g transform={`translate(${focusPos.sx}, ${focusPos.sy})`} className="pointer-events-none">
                    <circle
                      r={5.8}
                      fill="none"
                      stroke="#F2C872"
                      strokeWidth="0.4"
                      strokeDasharray="1.6 1"
                      opacity="0.85"
                    />
                  </g>
                )}

                {/* Foreign Capitals */}
                {realms.slice(0, 3).map((rm) => {
                  const firstCoord = rm.territories[0]?.coords.split(',').map((n) => Number(n.trim()));
                  if (!firstCoord || firstCoord.length < 2) return null;
                  const pos = worldToSvg(firstCoord[0], firstCoord[1]);
                  return (
                    <g key={rm.id} transform={`translate(${pos.sx}, ${pos.sy})`} className="pointer-events-none">
                      <circle r={1.8} fill={rm.color} stroke="#0B0F14" strokeWidth="0.35" />
                      <text
                        y={3.8}
                        textAnchor="middle"
                        fontSize="1.75"
                        fontWeight="600"
                        fill={rm.color}
                      >
                        {rm.capitalName}
                      </text>
                    </g>
                  );
                })}

                {/* Trade Convoys */}
                {convoys.map((cv) => {
                  const pos = worldToSvg(cv.coords.x, cv.coords.z);
                  return (
                    <g key={cv.id} transform={`translate(${pos.sx}, ${pos.sy})`} className="pointer-events-none">
                      <polygon
                        points="0,-1.5 1.5,1.2 -1.5,1.2"
                        fill="#E0913E"
                        stroke="#0D1218"
                        strokeWidth="0.3"
                      />
                      <text y={3.1} textAnchor="middle" fontSize="1.5" fill="#E6AE6E">
                        Convoy
                      </text>
                    </g>
                  );
                })}

                {/* Kingdom Holdings with Mini Shield Markers */}
                {holdings.map((h) => {
                  const pos = worldToSvg(h.coords.x, h.coords.z);
                  const isSel = selection?.kind === 'hold' && selection.id === h.id;
                  return (
                    <g
                      key={h.id}
                      transform={`translate(${pos.sx}, ${pos.sy})`}
                      onClick={() => setSelection({ kind: 'hold', id: h.id })}
                      className="cursor-pointer"
                    >
                      <circle
                        r={h.isCapital ? 8.5 : 6}
                        fill={h.blockaded ? '#B83A3A' : '#C4964C'}
                        fillOpacity="0.09"
                        stroke={h.blockaded ? '#B83A3A' : '#C4964C'}
                        strokeOpacity={isSel ? '0.8' : '0.32'}
                        strokeWidth={isSel ? '0.45' : '0.28'}
                        strokeDasharray="1.2 1"
                      />
                      <path
                        d="M -1.7 -2 H 1.7 V 0.3 C 1.7 1.6 0.6 2.3 0 2.6 C -0.6 2.3 -1.7 1.6 -1.7 0.3 Z"
                        fill={kingdomHeraldry.primary}
                        stroke={isSel ? '#FFE39E' : '#D9B16A'}
                        strokeWidth={isSel ? '0.55' : '0.35'}
                      />
                      <text
                        y={-3.1}
                        textAnchor="middle"
                        fontSize="2.0"
                        fontWeight="700"
                        fill={h.blockaded ? '#F27C7C' : '#F3EBDD'}
                      >
                        {h.name}
                      </text>
                    </g>
                  );
                })}

                {/* Tether Lines When a Battalion Is Expanded */}
                {formedBattalions
                  .filter((b) => expandedBatIds.includes(b.id) || !groupBattalions)
                  .map((b) => {
                    const bPos = worldToSvg(b.coords.x, b.coords.z);
                    return b.regimentIds.map((rid) => {
                      const reg = regiments.find((r) => r.id === rid);
                      if (!reg) return null;
                      const rPos = worldToSvg(reg.coords.x, reg.coords.z);
                      return (
                        <line
                          key={`tether-${b.id}-${rid}`}
                          x1={bPos.sx}
                          y1={bPos.sy}
                          x2={rPos.sx}
                          y2={rPos.sy}
                          stroke="#C4964C"
                          strokeOpacity="0.55"
                          strokeWidth="0.35"
                          strokeDasharray="1 0.8"
                          className="pointer-events-none"
                        />
                      );
                    });
                  })}

                {/* Standalone / Unassigned / Expanded Individual Regiment Pins */}
                {standaloneRegiments.map((reg) => {
                  const pos = worldToSvg(reg.coords.x, reg.coords.z);
                  const isSel = selection?.kind === 'regiment' && selection.id === reg.id;
                  const fill =
                    reg.status === 'campaign'
                      ? '#D64F4F'
                      : reg.status === 'escort'
                        ? '#DF8B3B'
                        : '#3FA873';
                  return (
                    <g
                      key={reg.id}
                      transform={`translate(${pos.sx}, ${pos.sy})`}
                      onClick={() => setSelection({ kind: 'regiment', id: reg.id })}
                      className="cursor-pointer"
                    >
                      {isSel && (
                        <circle r={2.8} fill="none" stroke="#F6D587" strokeWidth="0.45" />
                      )}
                      <circle
                        r={1.6}
                        fill={fill}
                        stroke="#0D1218"
                        strokeWidth="0.4"
                      />
                      <text
                        y={3.4}
                        textAnchor="middle"
                        fontSize="1.65"
                        fontWeight={isSel ? '700' : '600'}
                        fill="#D4E0EC"
                      >
                        {reg.name}
                      </text>
                    </g>
                  );
                })}

                {/* GROUPED FORMED BATTALION STANDARDS (Clickable & Selectable as a Whole Unit!) */}
                {formedBattalions.map((bat) => {
                  const pos = worldToSvg(bat.coords.x, bat.coords.z);
                  const isSel = selection?.kind === 'battalion' && selection.id === bat.id;
                  const isExpanded = expandedBatIds.includes(bat.id);
                  const totalMen = bat.regimentIds.reduce(
                    (sum, id) => sum + (regiments.find((r) => r.id === id)?.strength || 0),
                    0,
                  );

                  return (
                    <g
                      key={bat.id}
                      transform={`translate(${pos.sx}, ${pos.sy})`}
                      onClick={() => setSelection({ kind: 'battalion', id: bat.id })}
                      className="cursor-pointer"
                    >
                      {/* Battalion Command Aura */}
                      <circle
                        r={isSel ? 5.6 : 4.4}
                        fill="#C4964C"
                        fillOpacity={isSel ? 0.22 : 0.11}
                        stroke="#E8C26F"
                        strokeWidth={isSel ? 0.55 : 0.35}
                        strokeDasharray={isExpanded ? '1.1 0.8' : undefined}
                      />

                      {/* Grouped Battalion Diamond Banner Badge */}
                      <polygon
                        points="0,-3.4 3.4,0 0,3.4 -3.4,0"
                        fill={isSel ? '#E5BC68' : '#243544'}
                        stroke={isSel ? '#FFF3D1' : '#D9AE5B'}
                        strokeWidth="0.55"
                      />

                      {/* Slot Number inside Battalion Standard */}
                      <text
                        y={0.85}
                        textAnchor="middle"
                        fontSize="2.2"
                        fontWeight="800"
                        fill={isSel ? '#141008' : '#F8EFE0'}
                      >
                        B{bat.slot}
                      </text>

                      {/* Regiment Count Pill Badge (Top Right of Battalion Icon) */}
                      <g transform="translate(3.0, -2.5)">
                        <rect
                          x={-2.3}
                          y={-1.4}
                          width={4.6}
                          height={2.6}
                          rx={1.1}
                          fill="#C4964C"
                          stroke="#141008"
                          strokeWidth="0.25"
                        />
                        <text
                          y={0.55}
                          textAnchor="middle"
                          fontSize="1.5"
                          fontWeight="800"
                          fill="#141008"
                        >
                          ×{bat.regimentIds.length}
                        </text>
                      </g>

                      {/* Battalion Name + Combined Strength Callout */}
                      <g transform="translate(0, 5.4)">
                        <rect
                          x={-11.5}
                          y={-1.6}
                          width={23}
                          height={4.2}
                          rx={0.9}
                          fill={isSel ? '#1E2C3A' : '#101923'}
                          fillOpacity="0.92"
                          stroke={isSel ? '#E5BC68' : '#31465A'}
                          strokeWidth="0.3"
                        />
                        <text
                          y={0.3}
                          textAnchor="middle"
                          fontSize="1.75"
                          fontWeight="700"
                          fill="#F7EFE0"
                        >
                          {bat.name}
                        </text>
                        <text
                          y={2.0}
                          textAnchor="middle"
                          fontSize="1.35"
                          fontWeight="600"
                          fill="#DFBA70"
                        >
                          {bat.specialization} · {bat.regimentIds.length} Reg · {totalMen} Men
                        </text>
                      </g>
                    </g>
                  );
                })}
              </svg>

              {/* Bottom Map Legend Bar */}
              <div className="absolute bottom-3 left-3 right-3 px-3.5 py-2 rounded-lg bg-[#0D151E]/92 border border-[#253647] flex flex-wrap items-center justify-between gap-3 text-[11px] text-[#B8C7D6]">
                <div className="flex flex-wrap items-center gap-4">
                  <span className="flex items-center gap-1.5">
                    <span className="w-2.5 h-2.5 rotate-45 bg-[#E5BC68] inline-block" />
                    <strong className="text-[#F5ECD9]">Grouped Battalion</strong> (Click to select entire formation)
                  </span>
                  <span className="flex items-center gap-1.5">
                    <span className="w-2.5 h-2.5 rounded-full bg-[#3FA873] inline-block" />
                    Standalone Regiment
                  </span>
                  <span className="flex items-center gap-1.5">
                    <span className="w-2.5 h-2.5 rounded-sm bg-[#7D1E26] border border-[#D9B16A] inline-block" />
                    Kingdom Hold
                  </span>
                </div>
                <span className="font-mono text-[10px] text-[#8EA2B5]">
                  {formedBattalions.length} Formed Battalions · {standaloneRegiments.length} Visible Regiments
                </span>
              </div>
            </div>
          </div>

          {/* Right 4 Columns: Selected Battalion / Regiment / Hold Inspector & Direct Xaero Commands */}
          <aside className="lg:col-span-4 flex flex-col bg-[#111821] overflow-y-auto">
            {/* Quick Formed Battalion Selector Strip */}
            <div className="p-3.5 border-b border-[#22303F] bg-[#0E141C]">
              <div className="text-[10px] uppercase tracking-widest font-semibold text-[#8EA2B5] mb-2">
                Formed Battalions on Map ({formedBattalions.length})
              </div>
              <div className="flex flex-wrap gap-1.5">
                {formedBattalions.map((b) => {
                  const active = selection?.kind === 'battalion' && selection.id === b.id;
                  return (
                    <button
                      key={b.id}
                      type="button"
                      onClick={() => setSelection({ kind: 'battalion', id: b.id })}
                      className={`px-2.5 py-1.5 rounded-md text-xs font-semibold flex items-center gap-1.5 transition-colors ${
                        active
                          ? 'bg-[#C4964C] text-[#141008]'
                          : 'bg-[#18232F] border border-[#2B3D4E] text-[#DCE4EC] hover:border-[#C4964C]'
                      }`}
                    >
                      <Layers className="w-3.5 h-3.5" />
                      <span>B{b.slot} · {b.name}</span>
                      <span className="font-mono text-[10px] opacity-80">({b.regimentIds.length})</span>
                    </button>
                  );
                })}
              </div>
            </div>

            {/* Detail Panel */}
            <div className="p-4 flex-1 space-y-4">
              {selectedBat && (
                <>
                  <div className="rounded-lg p-4 bg-[#16202B] border border-[#2C3E50] border-t-2 border-t-[#C4964C] space-y-3">
                    <div className="flex items-start justify-between gap-2">
                      <div>
                        <div className="text-[10px] uppercase tracking-widest font-semibold text-[#DFBA70]">
                          Grouped Battalion · Slot {selectedBat.slot} · {selectedBat.specialization}
                        </div>
                        <h3 className="font-[var(--font-display)] text-lg font-semibold text-[#F8F0E2] mt-0.5">
                          {selectedBat.name}
                        </h3>
                        <div className="text-xs text-[#A9BACB] mt-0.5 flex items-center gap-1.5">
                          <MapPin className="w-3.5 h-3.5 text-[#C4964C]" />
                          <span>{selectedBat.locationLabel}</span>
                          <span className="font-mono text-[11px] text-[#8396A8]">
                            ({selectedBat.coords.x}, {selectedBat.coords.z})
                          </span>
                        </div>
                      </div>
                    </div>

                    {/* Combined Battalion Stats */}
                    <div className="grid grid-cols-3 gap-2 pt-2 border-t border-[#243444] text-center">
                      <div className="bg-[#101720] rounded p-2">
                        <div className="text-[10px] text-[#8EA2B5]">Regiments</div>
                        <div className="font-mono font-bold text-sm text-[#F5ECD9] tabular-nums">
                          {selectedBatMembers.length}
                        </div>
                      </div>
                      <div className="bg-[#101720] rounded p-2">
                        <div className="text-[10px] text-[#8EA2B5]">Strength</div>
                        <div className="font-mono font-bold text-sm text-[#5CE09B] tabular-nums">
                          {selectedBatMembers.reduce((s, r) => s + r.strength, 0)}
                        </div>
                      </div>
                      <div className="bg-[#101720] rounded p-2">
                        <div className="text-[10px] text-[#8EA2B5]">Order</div>
                        <div className="text-xs font-semibold text-[#E5BC68] truncate mt-0.5">
                          {selectedBat.order}
                        </div>
                      </div>
                    </div>

                    {/* Map-to-Ledger Parity + Expand Toggle */}
                    <div className="flex flex-wrap gap-2 pt-1">
                      <button
                        type="button"
                        onClick={() => onOpenBattalionInLedger(selectedBat.id)}
                        className="flex-1 px-3 py-2 rounded-md text-xs font-semibold bg-[#C4964C] text-[#141008] hover:bg-[#D5A85D] flex items-center justify-center gap-1.5 transition-colors"
                      >
                        <ExternalLink className="w-3.5 h-3.5" />
                        Open Battalion in Ledger
                      </button>
                      <button
                        type="button"
                        onClick={() => toggleExpandBat(selectedBat.id)}
                        className="px-3 py-2 rounded-md text-xs font-medium bg-[#1D2A38] border border-[#32465B] text-[#DCE4EC] hover:border-[#C4964C] flex items-center gap-1.5 transition-colors"
                      >
                        <Eye className="w-3.5 h-3.5 text-[#C4964C]" />
                        {expandedBatIds.includes(selectedBat.id) ? 'Collapse Pins' : 'Expand Regiments'}
                      </button>
                    </div>
                  </div>

                  {/* Direct Xaero Battalion Orders */}
                  <div className="rounded-lg p-4 bg-[#141D27] border border-[#243444] space-y-2.5">
                    <div className="flex items-center justify-between">
                      <span className="text-xs font-semibold text-[#F2ECE0] flex items-center gap-1.5">
                        <Crosshair className="w-3.5 h-3.5 text-[#C4964C]" />
                        Issue Battalion Order on Map
                      </span>
                      <button
                        type="button"
                        onClick={() => onToggleBattalionAuto(selectedBat.id)}
                        className="text-[11px] font-semibold flex items-center gap-1 text-[#DFBA70] hover:underline"
                      >
                        {selectedBat.autoCommand ? (
                          <>
                            <Bot className="w-3 h-3" /> Auto-Directive
                          </>
                        ) : (
                          <>
                            <Lock className="w-3 h-3" /> Player-Pinned
                          </>
                        )}
                      </button>
                    </div>

                    <div className="flex gap-2">
                      <select
                        value={marchHoldId}
                        onChange={(e) => setMarchHoldId(e.target.value)}
                        className="flex-1 px-2.5 py-1.5 text-xs rounded bg-[#0D131A] border border-[#2C3E50] text-[#ECE6DA]"
                      >
                        {holdings.map((h) => (
                          <option key={h.id} value={h.id}>
                            March to {h.name}
                          </option>
                        ))}
                      </select>
                      <button
                        type="button"
                        onClick={() => {
                          const h = holdings.find((x) => x.id === marchHoldId);
                          onOrderBattalion(selectedBat.id, 'Garrison', h?.name);
                        }}
                        className="px-3 py-1.5 text-xs rounded font-semibold bg-[#1E2B39] border border-[#344A60] text-[#F1ECE2] hover:border-[#C4964C]"
                      >
                        March
                      </button>
                    </div>

                    <div className="grid grid-cols-2 gap-2">
                      <button
                        type="button"
                        onClick={() => onOrderBattalion(selectedBat.id, 'Frontier Patrol')}
                        className="py-1.5 text-xs rounded font-medium bg-[#1A2633] border border-[#2D4053] text-[#DCE4EC] hover:border-[#C4964C] flex items-center justify-center gap-1.5"
                      >
                        <Flag className="w-3 h-3 text-[#5A9BD4]" />
                        Frontier Patrol
                      </button>
                      <button
                        type="button"
                        onClick={() => onOrderBattalion(selectedBat.id, 'Form Up')}
                        className="py-1.5 text-xs rounded font-medium bg-[#1A2633] border border-[#2D4053] text-[#DCE4EC] hover:border-[#C4964C] flex items-center justify-center gap-1.5"
                      >
                        <Swords className="w-3 h-3 text-[#C4964C]" />
                        Form Up
                      </button>
                    </div>
                  </div>

                  {/* Member Regiments Inside This Grouped Battalion */}
                  <div className="rounded-lg overflow-hidden border border-[#243444] bg-[#141D27]">
                    <div className="px-3.5 py-2 border-b border-[#243444] text-[10px] uppercase tracking-wider font-semibold text-[#8EA2B5]">
                      Grouped Regiments ({selectedBatMembers.length})
                    </div>
                    <div className="divide-y divide-[#1E2B38]">
                      {selectedBatMembers.map((reg) => (
                        <div
                          key={reg.id}
                          className="px-3.5 py-2.5 flex items-center justify-between gap-2 text-xs"
                        >
                          <div className="min-w-0">
                            <div className="font-semibold text-[#F1ECE2] truncate">{reg.name}</div>
                            <div className="text-[11px] text-[#8EA2B5]">
                              {reg.troopClass} · {reg.strength}/{reg.maxStrength} men
                            </div>
                          </div>
                          <button
                            type="button"
                            onClick={() => onOpenRegimentInLedger(reg.id)}
                            className="px-2 py-1 text-[10px] rounded bg-[#1C2835] border border-[#2F4256] text-[#DCE4EC] hover:border-[#C4964C] shrink-0"
                          >
                            Ledger
                          </button>
                        </div>
                      ))}
                    </div>
                  </div>
                </>
              )}

              {selectedReg && (
                <div className="rounded-lg p-4 bg-[#16202B] border border-[#2C3E50] space-y-3">
                  <div className="text-[10px] uppercase tracking-widest font-semibold text-[#5CE09B]">
                    Standalone Regiment · {selectedReg.troopClass}
                  </div>
                  <h3 className="font-[var(--font-display)] text-lg font-semibold text-[#F8F0E2]">
                    {selectedReg.name}
                  </h3>
                  <div className="text-xs text-[#A9BACB] space-y-1">
                    <div>Stationed: {selectedReg.stationedAt}</div>
                    <div className="font-mono tabular-nums">
                      Strength: {selectedReg.strength}/{selectedReg.maxStrength} · Cohesion {selectedReg.cohesion}%
                    </div>
                    {selectedReg.status === 'escort' && (
                      <div className="text-[#E0913E] flex items-center gap-1 pt-1">
                        <Truck className="w-3.5 h-3.5" />
                        Escorting Trade Convoy
                      </div>
                    )}
                  </div>
                  <button
                    type="button"
                    onClick={() => onOpenRegimentInLedger(selectedReg.id)}
                    className="w-full py-2 rounded-md text-xs font-semibold bg-[#C4964C] text-[#141008] hover:bg-[#D5A85D] flex items-center justify-center gap-1.5"
                  >
                    <ExternalLink className="w-3.5 h-3.5" />
                    Open Regiment in Ledger
                  </button>
                </div>
              )}

              {selectedHold && (
                <div className="rounded-lg p-4 bg-[#16202B] border border-[#2C3E50] space-y-3">
                  <div className="flex items-center gap-3">
                    <HeraldryShield heraldry={kingdomHeraldry} size="md" />
                    <div>
                      <div className="text-[10px] uppercase tracking-widest font-semibold text-[#DFBA70]">
                        Tier {selectedHold.tier} {selectedHold.isCapital ? 'Capital' : 'Hold'}
                      </div>
                      <h3 className="font-[var(--font-display)] text-lg font-semibold text-[#F8F0E2]">
                        {selectedHold.name}
                      </h3>
                    </div>
                  </div>
                  <div className="text-xs text-[#A9BACB] space-y-1">
                    <div>Biome: {selectedHold.biomeLabel}</div>
                    <div className="font-mono tabular-nums">
                      Garrison: {selectedHold.garrisonStrength}/{selectedHold.garrisonCap} · Net +{selectedHold.grossIncome - selectedHold.upkeep} ◈/cyc
                    </div>
                  </div>
                  <button
                    type="button"
                    onClick={() => onOpenHoldInLedger(selectedHold.id)}
                    className="w-full py-2 rounded-md text-xs font-semibold bg-[#C4964C] text-[#141008] hover:bg-[#D5A85D] flex items-center justify-center gap-1.5"
                  >
                    <ExternalLink className="w-3.5 h-3.5" />
                    Open Hold in Ledger
                  </button>
                </div>
              )}

              {!selectedBat && !selectedReg && !selectedHold && (
                <div className={`rounded-lg p-6 text-center border border-[#243444] bg-[#141D27] text-xs ${t.textMuted}`}>
                  <Shield className="w-7 h-7 mx-auto mb-2 text-[#C4964C] opacity-70" />
                  Click any grouped Battalion standard, Regiment pin, or Hold crest on Xaero&apos;s map to inspect and command it.
                </div>
              )}
            </div>
          </aside>
        </div>
      </div>
    </div>
  );
};
