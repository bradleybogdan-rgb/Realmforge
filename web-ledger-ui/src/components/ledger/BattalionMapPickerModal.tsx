import React, { useMemo, useRef, useState } from 'react';
import {
  AlertTriangle,
  BoxSelect,
  Check,
  ExternalLink,
  Flag,
  Lock,
  MapPin,
  Shield,
  Truck,
  X,
} from 'lucide-react';
import type {
  BattalionRecord,
  ForeignRealm,
  HoldingRecord,
  LedgerThemeMode,
  RegimentRecord,
  TradeConvoy,
} from '../../types/ledger';
import { getTheme } from './themeTokens';

interface WorldBounds {
  minX: number;
  maxX: number;
  minZ: number;
  maxZ: number;
}

const WORLD_BOUNDS: WorldBounds = {
  minX: -1150,
  maxX: 1650,
  minZ: -1100,
  maxZ: 750,
};

function worldToSvg(x: number, z: number): { sx: number; sy: number } {
  const sx = ((x - WORLD_BOUNDS.minX) / (WORLD_BOUNDS.maxX - WORLD_BOUNDS.minX)) * 100;
  const sy = ((z - WORLD_BOUNDS.minZ) / (WORLD_BOUNDS.maxZ - WORLD_BOUNDS.minZ)) * 72;
  return {
    sx: Math.max(4, Math.min(96, sx)),
    sy: Math.max(5, Math.min(67, sy)),
  };
}

function getEligibility(
  reg: RegimentRecord,
  battalion: BattalionRecord,
  allBattalions: BattalionRecord[],
) {
  if (reg.inCombat) {
    return { eligible: false, reason: 'In Active Combat', tag: 'locked' as const };
  }
  if (reg.status === 'escort') {
    return {
      eligible: false,
      reason: 'Escorting Trade Convoy (detach first)',
      tag: 'escort' as const,
    };
  }
  const otherBat = allBattalions.find(
    (b) => b.id !== battalion.id && b.regimentIds.includes(reg.id),
  );
  if (otherBat) {
    return {
      eligible: true,
      reason: `Assigned to ${otherBat.name} (will reassign)`,
      tag: 'reassign' as const,
    };
  }
  const dist = Math.round(
    Math.hypot(reg.coords.x - battalion.coords.x, reg.coords.z - battalion.coords.z),
  );
  if (dist > 450) {
    return {
      eligible: true,
      reason: `${dist}m away — will march to rally point`,
      tag: 'distant' as const,
      dist,
    };
  }
  return {
    eligible: true,
    reason: dist < 40 ? 'At Battalion Rally Point' : `${dist}m from Rally Point`,
    tag: 'ready' as const,
    dist,
  };
}

export const BattalionMapPickerModal: React.FC<{
  themeMode: LedgerThemeMode;
  battalion: BattalionRecord;
  allBattalions: BattalionRecord[];
  regiments: RegimentRecord[];
  holdings: HoldingRecord[];
  convoys: TradeConvoy[];
  realms: ForeignRealm[];
  onConfirmSelection: (battalionId: string, regimentIds: string[]) => void;
  onOpenFullXaeroMap: () => void;
  onClose: () => void;
}> = ({
  themeMode,
  battalion,
  allBattalions,
  regiments,
  holdings,
  convoys,
  realms,
  onConfirmSelection,
  onOpenFullXaeroMap,
  onClose,
}) => {
  const t = getTheme(themeMode);
  const isSlate = themeMode === 'slate';
  const svgRef = useRef<SVGSVGElement | null>(null);

  const [draftIds, setDraftIds] = useState<string[]>(battalion.regimentIds);
  const [hoveredRegId, setHoveredRegId] = useState<string | null>(null);
  const [hoveredBatId, setHoveredBatId] = useState<string | null>(null);
  const [onlyNearby, setOnlyNearby] = useState(false);

  // Drag-box marquee selection state (like RTS / Xaero World Map!)
  const [marquee, setMarquee] = useState<{
    x1: number;
    y1: number;
    x2: number;
    y2: number;
  } | null>(null);

  const rallyPos = useMemo(
    () => worldToSvg(battalion.coords.x, battalion.coords.z),
    [battalion.coords],
  );

  const toggleDraft = (reg: RegimentRecord) => {
    const check = getEligibility(reg, battalion, allBattalions);
    if (!check.eligible) return;
    setDraftIds((prev) =>
      prev.includes(reg.id) ? prev.filter((id) => id !== reg.id) : [...prev, reg.id],
    );
  };

  const clientToSvg = (clientX: number, clientY: number) => {
    const svg = svgRef.current;
    if (!svg) return { sx: 0, sy: 0 };
    const rect = svg.getBoundingClientRect();
    return {
      sx: ((clientX - rect.left) / rect.width) * 100,
      sy: ((clientY - rect.top) / rect.height) * 72,
    };
  };

  const handleSvgDown = (e: React.PointerEvent<SVGSVGElement>) => {
    e.currentTarget.setPointerCapture(e.pointerId);
    const pt = clientToSvg(e.clientX, e.clientY);
    setMarquee({ x1: pt.sx, y1: pt.sy, x2: pt.sx, y2: pt.sy });
  };

  const handleSvgMove = (e: React.PointerEvent<SVGSVGElement>) => {
    if (!marquee) return;
    const pt = clientToSvg(e.clientX, e.clientY);
    setMarquee({ ...marquee, x2: pt.sx, y2: pt.sy });
  };

  const handleSvgUp = () => {
    if (!marquee) return;
    const minX = Math.min(marquee.x1, marquee.x2);
    const maxX = Math.max(marquee.x1, marquee.x2);
    const minY = Math.min(marquee.y1, marquee.y2);
    const maxY = Math.max(marquee.y1, marquee.y2);

    if (maxX - minX > 2 || maxY - minY > 2) {
      const captured: string[] = [];
      regiments.forEach((reg) => {
        const check = getEligibility(reg, battalion, allBattalions);
        if (!check.eligible) return;
        const pos = worldToSvg(reg.coords.x, reg.coords.z);
        if (pos.sx >= minX && pos.sx <= maxX && pos.sy >= minY && pos.sy <= maxY) {
          captured.push(reg.id);
        }
      });
      if (captured.length > 0) {
        setDraftIds((prev) => Array.from(new Set([...prev, ...captured])));
      }
    }
    setMarquee(null);
  };

  const visibleRegiments = useMemo(() => {
    return regiments.filter((r) => {
      if (!onlyNearby) return true;
      const dist = Math.hypot(r.coords.x - battalion.coords.x, r.coords.z - battalion.coords.z);
      return dist <= 600 || draftIds.includes(r.id);
    });
  }, [regiments, onlyNearby, battalion.coords, draftIds]);

  const formedOtherBattalions = useMemo(
    () => allBattalions.filter((b) => b.id !== battalion.id && b.regimentIds.length > 0),
    [allBattalions, battalion.id],
  );

  const hoveredReg = regiments.find((r) => r.id === hoveredRegId) || null;
  const hoveredBat = allBattalions.find((b) => b.id === hoveredBatId) || null;

  const toggleWholeBattalion = (otherBat: BattalionRecord) => {
    const eligibleIds = otherBat.regimentIds.filter((rid) => {
      const reg = regiments.find((r) => r.id === rid);
      return reg && getEligibility(reg, battalion, allBattalions).eligible;
    });
    if (eligibleIds.length === 0) return;
    const allIncluded = eligibleIds.every((id) => draftIds.includes(id));
    if (allIncluded) {
      setDraftIds((prev) => prev.filter((id) => !eligibleIds.includes(id)));
    } else {
      setDraftIds((prev) => Array.from(new Set([...prev, ...eligibleIds])));
    }
  };

  return (
    <div className="fixed inset-0 z-50 bg-black/65 backdrop-blur-[2px] flex items-center justify-center p-4">
      <div
        className={`w-full max-w-5xl max-h-[88vh] rounded-xl overflow-hidden flex flex-col shadow-2xl border ${
          isSlate
            ? 'bg-[#121A23] border-[#2C3C4E] text-[#ECE6DA]'
            : 'bg-[#F8F3E6] border-[#C9B895] text-[#2B1F14]'
        }`}
      >
        {/* Header */}
        <div className={`px-5 py-3.5 border-b flex flex-wrap items-center justify-between gap-3 ${t.divider}`}>
          <div>
            <div className={`text-[10px] uppercase tracking-widest font-semibold ${t.textMuted}`}>
              Mini Xaero Tactical Map · Battalion Roster Picker
            </div>
            <h3 className={`text-lg font-semibold ${t.heading}`}>
              Select Regiments for {battalion.name}
            </h3>
          </div>

          <div className="flex items-center gap-2">
            <button
              type="button"
              onClick={onOpenFullXaeroMap}
              className={`px-3 py-1.5 text-xs rounded-md flex items-center gap-1.5 ${t.btnSecondary}`}
            >
              <ExternalLink className="w-3.5 h-3.5 text-[#C4964C]" />
              Pick on Full Xaero Map
            </button>
            <button
              type="button"
              onClick={onClose}
              aria-label="Close tactical map picker"
              className={`p-1.5 rounded-md ${t.btnGhost}`}
            >
              <X className="w-4 h-4" />
            </button>
          </div>
        </div>

        {/* Body: Left Mini Xaero Map + Right Eligibility Roster */}
        <div className="flex-1 min-h-0 grid grid-cols-1 lg:grid-cols-12 overflow-hidden">
          {/* Left: Interactive Mini Xaero World Map */}
          <div className="lg:col-span-7 flex flex-col border-b lg:border-b-0 lg:border-r border-inherit min-h-[340px]">
            <div
              className={`px-4 py-2 flex flex-wrap items-center justify-between gap-2 text-[11px] border-b ${t.divider} ${t.well}`}
            >
              <span className="flex items-center gap-1.5 font-medium">
                <BoxSelect className="w-3.5 h-3.5 text-[#C4964C]" />
                Click any regiment pin or drag a selection box across the map
              </span>
              <label className="flex items-center gap-1.5 cursor-pointer text-[11px]">
                <input
                  type="checkbox"
                  checked={onlyNearby}
                  onChange={(e) => setOnlyNearby(e.target.checked)}
                  className="accent-[#C4964C]"
                />
                Nearby only (&lt;600m)
              </label>
            </div>

            <div
              className={`relative flex-1 min-h-[300px] select-none ${
                isSlate ? 'bg-[#0A1118]' : 'bg-[#D9D0B4]'
              }`}
            >
              <svg
                ref={svgRef}
                viewBox="0 0 100 72"
                onPointerDown={handleSvgDown}
                onPointerMove={handleSvgMove}
                onPointerUp={handleSvgUp}
                onPointerLeave={handleSvgUp}
                className="w-full h-full min-h-[300px] block touch-none cursor-crosshair"
              >
                <defs>
                  <pattern id="xaeroChunks" width="5" height="5" patternUnits="userSpaceOnUse">
                    <path
                      d="M 5 0 L 0 0 0 5"
                      fill="none"
                      stroke={isSlate ? '#13202D' : '#C8BD9D'}
                      strokeWidth="0.22"
                    />
                  </pattern>
                </defs>

                {/* Stylized Xaero Chunk Map Terrain */}
                <rect width="100" height="72" fill="url(#xaeroChunks)" />
                {/* Stylized biome patches */}
                <ellipse
                  cx="52"
                  cy="44"
                  rx="26"
                  ry="16"
                  fill={isSlate ? '#15251E' : '#C9D3A8'}
                  opacity="0.45"
                />
                <ellipse
                  cx="35"
                  cy="22"
                  rx="19"
                  ry="12"
                  fill={isSlate ? '#18212C' : '#C8C5B8'}
                  opacity="0.45"
                />
                <ellipse
                  cx="82"
                  cy="58"
                  rx="16"
                  ry="13"
                  fill={isSlate ? '#112233' : '#9FC0CE'}
                  opacity="0.4"
                />

                {/* Kingdom Hold Influence Halos & Castle Markers */}
                {holdings.map((h) => {
                  const pos = worldToSvg(h.coords.x, h.coords.z);
                  return (
                    <g key={h.id} transform={`translate(${pos.sx}, ${pos.sy})`} className="pointer-events-none">
                      <circle
                        r={h.isCapital ? 9 : 6.5}
                        fill={h.blockaded ? '#B83A3A' : '#C4964C'}
                        fillOpacity="0.11"
                        stroke={h.blockaded ? '#B83A3A' : '#C4964C'}
                        strokeOpacity="0.35"
                        strokeWidth="0.3"
                        strokeDasharray="1.2 1"
                      />
                      <rect
                        x={-1.4}
                        y={-1.4}
                        width={2.8}
                        height={2.8}
                        rx={0.4}
                        fill={h.blockaded ? '#B83A3A' : '#C4964C'}
                        stroke="#141008"
                        strokeWidth="0.3"
                      />
                      <text
                        y={-2.5}
                        textAnchor="middle"
                        fontSize="2.1"
                        fontWeight="700"
                        fill={isSlate ? '#E7DEC9' : '#2E2115'}
                      >
                        {h.name}
                      </text>
                    </g>
                  );
                })}

                {/* Foreign Hostile / Allied Capital Markers */}
                {realms.slice(0, 2).map((rm) => {
                  const firstCoord = rm.territories[0]?.coords.split(',').map((n) => Number(n.trim()));
                  if (!firstCoord || firstCoord.length < 2) return null;
                  const pos = worldToSvg(firstCoord[0], firstCoord[1]);
                  return (
                    <g key={rm.id} transform={`translate(${pos.sx}, ${pos.sy})`} className="pointer-events-none">
                      <circle
                        r={1.7}
                        fill={rm.color}
                        stroke="#111"
                        strokeWidth="0.3"
                      />
                      <text
                        y={3.6}
                        textAnchor="middle"
                        fontSize="1.8"
                        fontWeight="600"
                        fill={rm.color}
                      >
                        {rm.capitalName}
                      </text>
                    </g>
                  );
                })}

                {/* Active Convoy Markers */}
                {convoys.map((cv) => {
                  const pos = worldToSvg(cv.coords.x, cv.coords.z);
                  return (
                    <g key={cv.id} transform={`translate(${pos.sx}, ${pos.sy})`} className="pointer-events-none">
                      <polygon
                        points="0,-1.5 1.5,1.2 -1.5,1.2"
                        fill="#D98A3C"
                        stroke="#141008"
                        strokeWidth="0.25"
                      />
                    </g>
                  );
                })}

                {/* Dashed Rally Lines from Battalion Flag to Draft-Selected Regiments */}
                {draftIds.map((rid) => {
                  const reg = regiments.find((r) => r.id === rid);
                  if (!reg) return null;
                  const pos = worldToSvg(reg.coords.x, reg.coords.z);
                  return (
                    <line
                      key={`rally-${rid}`}
                      x1={rallyPos.sx}
                      y1={rallyPos.sy}
                      x2={pos.sx}
                      y2={pos.sy}
                      stroke="#E5BC6C"
                      strokeWidth="0.45"
                      strokeDasharray="1.4 1"
                      className="pointer-events-none"
                    />
                  );
                })}

                {/* Current Battalion Grouped Rally Standard */}
                <g transform={`translate(${rallyPos.sx}, ${rallyPos.sy})`} className="pointer-events-none">
                  <circle
                    r={4.2}
                    fill="#E5BC6C"
                    fillOpacity="0.14"
                    stroke="#E5BC6C"
                    strokeWidth="0.45"
                    strokeDasharray="1 0.8"
                  />
                  <polygon
                    points="0,-2.4 2.4,0 0,2.4 -2.4,0"
                    fill="#E5BC6C"
                    stroke="#141008"
                    strokeWidth="0.4"
                  />
                  <text y={0.65} textAnchor="middle" fontSize="1.6" fontWeight="800" fill="#141008">
                    B{battalion.slot}
                  </text>
                </g>

                {/* Other Formed Battalions Shown as Clickable Grouped Standards */}
                {formedOtherBattalions.map((otherBat) => {
                  const pos = worldToSvg(otherBat.coords.x, otherBat.coords.z);
                  const allSelected =
                    otherBat.regimentIds.length > 0 &&
                    otherBat.regimentIds.every((id) => draftIds.includes(id));
                  return (
                    <g
                      key={otherBat.id}
                      transform={`translate(${pos.sx}, ${pos.sy})`}
                      onPointerDown={(e) => {
                        e.stopPropagation();
                        toggleWholeBattalion(otherBat);
                      }}
                      onMouseEnter={() => setHoveredBatId(otherBat.id)}
                      onMouseLeave={() => setHoveredBatId(null)}
                      className="cursor-pointer"
                    >
                      <circle
                        r={4.0}
                        fill="#D98A3C"
                        fillOpacity={allSelected ? 0.25 : 0.14}
                        stroke={allSelected ? '#F4D285' : '#D98A3C'}
                        strokeWidth="0.45"
                      />
                      <polygon
                        points="0,-2.6 2.6,0 0,2.6 -2.6,0"
                        fill={allSelected ? '#E5BC6C' : '#263442'}
                        stroke="#E09A4B"
                        strokeWidth="0.45"
                      />
                      <text
                        y={0.7}
                        textAnchor="middle"
                        fontSize="1.7"
                        fontWeight="800"
                        fill={allSelected ? '#141008' : '#F6ECE0'}
                      >
                        B{otherBat.slot}
                      </text>
                      <text
                        y={-3.4}
                        textAnchor="middle"
                        fontSize="1.7"
                        fontWeight="700"
                        fill={isSlate ? '#F4D094' : '#7A4614'}
                      >
                        {otherBat.name} (×{otherBat.regimentIds.length})
                      </text>
                    </g>
                  );
                })}

                {/* Clickable Regiment Pins */}
                {visibleRegiments.map((reg) => {
                  const pos = worldToSvg(reg.coords.x, reg.coords.z);
                  const check = getEligibility(reg, battalion, allBattalions);
                  const selected = draftIds.includes(reg.id);
                  const fill = !check.eligible
                    ? '#7D6868'
                    : selected
                      ? '#E5BC6C'
                      : check.tag === 'reassign'
                        ? '#D98A3C'
                        : '#3CA370';

                  return (
                    <g
                      key={reg.id}
                      transform={`translate(${pos.sx}, ${pos.sy})`}
                      onPointerDown={(e) => {
                        e.stopPropagation();
                        toggleDraft(reg);
                      }}
                      onMouseEnter={() => setHoveredRegId(reg.id)}
                      onMouseLeave={() => setHoveredRegId(null)}
                      className={check.eligible ? 'cursor-pointer' : 'cursor-not-allowed'}
                    >
                      {selected && (
                        <circle
                          r={3.1}
                          fill="none"
                          stroke="#F4D285"
                          strokeWidth="0.55"
                        />
                      )}
                      <circle
                        r={selected ? 2.1 : 1.75}
                        fill={fill}
                        stroke="#11161C"
                        strokeWidth="0.45"
                      />
                      <text
                        y={selected ? 4.4 : 3.9}
                        textAnchor="middle"
                        fontSize="1.85"
                        fontWeight={selected ? '700' : '600'}
                        fill={
                          !check.eligible
                            ? isSlate
                              ? '#8D7F82'
                              : '#7E6C68'
                            : isSlate
                              ? '#F5EEE0'
                              : '#21170E'
                        }
                      >
                        {reg.name}
                      </text>
                    </g>
                  );
                })}

                {/* Marquee Box-Select Rectangle */}
                {marquee && (
                  <rect
                    x={Math.min(marquee.x1, marquee.x2)}
                    y={Math.min(marquee.y1, marquee.y2)}
                    width={Math.abs(marquee.x2 - marquee.x1)}
                    height={Math.abs(marquee.y2 - marquee.y1)}
                    fill="#C4964C"
                    fillOpacity="0.18"
                    stroke="#F2C974"
                    strokeWidth="0.45"
                    strokeDasharray="1.4 0.8"
                  />
                )}
              </svg>

              {/* Floating Hover Inspector Pill (Regiment or Grouped Battalion) */}
              {(hoveredReg || hoveredBat) && (
                <div
                  className={`absolute bottom-3 left-3 right-3 px-3 py-2 rounded-md border text-xs flex items-center justify-between gap-2 pointer-events-none ${
                    isSlate
                      ? 'bg-[#101821]/95 border-[#314458] text-[#F1ECE2]'
                      : 'bg-[#FBF8F1]/95 border-[#C6B491] text-[#2B1F14]'
                  }`}
                >
                  {hoveredBat ? (
                    <>
                      <div>
                        <span className="font-semibold">
                          Grouped Battalion: {hoveredBat.name} (B{hoveredBat.slot})
                        </span>{' '}
                        <span className={t.textMuted}>
                          ({hoveredBat.specialization} · {hoveredBat.regimentIds.length} regiments)
                        </span>
                        <div className={`text-[11px] ${t.textSecondary}`}>
                          Click grouped standard to toggle all eligible regiments from this battalion
                        </div>
                      </div>
                      <span className="font-mono text-[10px] text-[#C4964C]">
                        X {hoveredBat.coords.x}, Z {hoveredBat.coords.z}
                      </span>
                    </>
                  ) : hoveredReg ? (
                    <>
                      <div>
                        <span className="font-semibold">{hoveredReg.name}</span>{' '}
                        <span className={t.textMuted}>
                          ({hoveredReg.troopClass} · {hoveredReg.strength}/{hoveredReg.maxStrength})
                        </span>
                        <div className={`text-[11px] ${t.textSecondary}`}>
                          {getEligibility(hoveredReg, battalion, allBattalions).reason}
                        </div>
                      </div>
                      <span className="font-mono text-[10px] text-[#C4964C]">
                        X {hoveredReg.coords.x}, Z {hoveredReg.coords.z}
                      </span>
                    </>
                  ) : null}
                </div>
              )}
            </div>

            {/* Map Legend */}
            <div
              className={`px-4 py-2 border-t flex flex-wrap items-center gap-4 text-[10px] ${t.divider} ${t.well}`}
            >
              <span className="flex items-center gap-1.5">
                <span className="w-2.5 h-2.5 rounded-full bg-[#E5BC6C]" />
                Selected ({draftIds.length})
              </span>
              <span className="flex items-center gap-1.5">
                <span className="w-2.5 h-2.5 rounded-full bg-[#3CA370]" />
                Available
              </span>
              <span className="flex items-center gap-1.5">
                <span className="w-2.5 h-2.5 rounded-full bg-[#D98A3C]" />
                In Other Battalion (Reassignable)
              </span>
              <span className="flex items-center gap-1.5">
                <span className="w-2.5 h-2.5 rounded-full bg-[#7D6868]" />
                Locked (Escort / Combat)
              </span>
            </div>
          </div>

          {/* Right: Regiment Eligibility List */}
          <div className="lg:col-span-5 flex flex-col min-h-0">
            <div className={`px-4 py-2.5 border-b flex items-center justify-between ${t.divider}`}>
              <span className={`text-xs font-semibold ${t.textPrimary}`}>
                Kingdom Regiments ({draftIds.length} selected)
              </span>
              {draftIds.length > 0 && (
                <button
                  type="button"
                  onClick={() => setDraftIds([])}
                  className={`text-[11px] ${t.btnGhost} px-2 py-0.5 rounded`}
                >
                  Clear All
                </button>
              )}
            </div>

            <div className="flex-1 overflow-y-auto divide-y divide-inherit">
              {visibleRegiments.map((reg) => {
                const check = getEligibility(reg, battalion, allBattalions);
                const selected = draftIds.includes(reg.id);
                return (
                  <button
                    key={reg.id}
                    type="button"
                    disabled={!check.eligible}
                    onClick={() => toggleDraft(reg)}
                    onMouseEnter={() => setHoveredRegId(reg.id)}
                    onMouseLeave={() => setHoveredRegId(null)}
                    className={`w-full text-left px-4 py-3 flex items-start justify-between gap-3 transition-colors disabled:opacity-55 disabled:cursor-not-allowed ${
                      selected
                        ? 'bg-[#C4964C]/12'
                        : isSlate
                          ? 'hover:bg-[#192430]'
                          : 'hover:bg-[#F2EBD9]'
                    }`}
                  >
                    <div className="min-w-0">
                      <div className="flex items-center gap-2">
                        <span className={`text-xs font-semibold truncate ${t.textPrimary}`}>
                          {reg.name}
                        </span>
                        <span className={`text-[10px] font-mono px-1.5 py-0.5 rounded ${t.badgeNeutral}`}>
                          {reg.troopClass}
                        </span>
                      </div>
                      <div className={`text-[11px] mt-0.5 flex items-center gap-1.5 ${t.textSecondary}`}>
                        <MapPin className="w-3 h-3 shrink-0 text-[#C4964C]" />
                        <span className="truncate">{reg.stationedAt}</span>
                      </div>
                      <div
                        className={`text-[10px] mt-1 flex items-center gap-1 font-medium ${
                          check.tag === 'escort' || check.tag === 'locked'
                            ? 'text-[#C85353]'
                            : check.tag === 'reassign'
                              ? 'text-[#D98A3C]'
                              : check.tag === 'distant'
                                ? 'text-[#5A9BD4]'
                                : 'text-[#2E8555]'
                        }`}
                      >
                        {check.tag === 'escort' ? (
                          <Truck className="w-3 h-3 shrink-0" />
                        ) : check.tag === 'locked' ? (
                          <Lock className="w-3 h-3 shrink-0" />
                        ) : check.tag === 'reassign' ? (
                          <AlertTriangle className="w-3 h-3 shrink-0" />
                        ) : check.tag === 'distant' ? (
                          <Flag className="w-3 h-3 shrink-0" />
                        ) : (
                          <Shield className="w-3 h-3 shrink-0" />
                        )}
                        <span>{check.reason}</span>
                      </div>
                    </div>

                    <div
                      className={`w-5 h-5 rounded border flex items-center justify-center shrink-0 mt-0.5 ${
                        !check.eligible
                          ? 'border-gray-500/40 bg-gray-500/10'
                          : selected
                            ? 'border-[#C4964C] bg-[#C4964C] text-[#141008]'
                            : isSlate
                              ? 'border-[#3C4F63]'
                              : 'border-[#B9A682]'
                      }`}
                    >
                      {selected ? (
                        <Check className="w-3.5 h-3.5 stroke-[3]" />
                      ) : !check.eligible ? (
                        <Lock className="w-2.5 h-2.5 opacity-60" />
                      ) : null}
                    </div>
                  </button>
                );
              })}
            </div>
          </div>
        </div>

        {/* Footer Actions */}
        <div className={`px-5 py-3 border-t flex flex-wrap items-center justify-between gap-3 ${t.divider} ${t.well}`}>
          <span className={`text-[11px] ${t.textMuted}`}>
            Any regiment outside the rally point automatically marches to form up once confirmed.
          </span>
          <div className="flex items-center gap-2">
            <button
              type="button"
              onClick={onClose}
              className={`px-3.5 py-1.5 text-xs rounded-md ${t.btnSecondary}`}
            >
              Cancel
            </button>
            <button
              type="button"
              onClick={() => {
                onConfirmSelection(battalion.id, draftIds);
                onClose();
              }}
              className={`px-4 py-1.5 text-xs rounded-md ${t.btnPrimary}`}
            >
              Confirm Battalion Roster ({draftIds.length})
            </button>
          </div>
        </div>
      </div>
    </div>
  );
};
