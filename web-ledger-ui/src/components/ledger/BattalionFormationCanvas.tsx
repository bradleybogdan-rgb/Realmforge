import React, { useMemo, useRef, useState } from 'react';
import {
  Compass,
  Crosshair,
  Grid,
  Move,
  PencilRuler,
  RotateCcw,
  Trash2,
} from 'lucide-react';
import type {
  BattalionFormationPreset,
  BattalionRecord,
  BattalionRegimentPlacement,
  LedgerThemeMode,
  RegimentRecord,
  TroopFormationClass,
  UnitFormationShape,
} from '../../types/ledger';
import { getTheme } from './themeTokens';

const FIELD_W = 100; // meters (-50 to +50)
const FIELD_H = 68; // meters (-34 to +34)

export const UNIT_FORMATIONS: Array<{
  id: UnitFormationShape;
  label: string;
  desc: string;
}> = [
  { id: 'LINE', label: 'Battle Line', desc: 'Balanced frontage & volley fire' },
  { id: 'SHIELD_WALL', label: 'Shield Wall', desc: 'Dense overlapping front line' },
  { id: 'WEDGE', label: 'Wedge', desc: 'Shock spearhead for cavalry/charges' },
  { id: 'SQUARE', label: 'Hollow Square', desc: '360° anti-cavalry defense' },
  { id: 'SKIRMISH', label: 'Loose / Skirmish', desc: 'Spread ranks vs. artillery & arrows' },
  { id: 'COLUMN', label: 'March Column', desc: 'Narrow road transit depth' },
];

export const BATTALION_PRESETS: Array<{
  id: Exclude<BattalionFormationPreset, 'custom'>;
  label: string;
}> = [
  { id: 'combined_arms', label: 'Combined Arms' },
  { id: 'battle_line', label: 'Battle Line' },
  { id: 'wedge', label: 'Spearhead' },
  { id: 'hollow_square', label: 'Defensive Box' },
  { id: 'envelopment', label: 'Double Flank' },
  { id: 'march_column', label: 'March Column' },
];

const CLASS_COLOR: Record<TroopFormationClass, { fill: string; stroke: string; short: string }> = {
  INFANTRY: { fill: '#4E79A7', stroke: '#8AB5E3', short: 'INF' },
  SHIELD: { fill: '#436B95', stroke: '#7CA8D6', short: 'SHD' },
  PIKE: { fill: '#5B7C99', stroke: '#9DC0DE', short: 'PIK' },
  CAVALRY: { fill: '#C4964C', stroke: '#F0CC82', short: 'CAV' },
  ARCHER: { fill: '#2E8555', stroke: '#62C78F', short: 'ARC' },
  GUNNER: { fill: '#3B7A6F', stroke: '#72C2B3', short: 'GUN' },
  ARTILLERY: { fill: '#B24B3B', stroke: '#EA8473', short: 'ART' },
};

export function defaultFormationForClass(tc: TroopFormationClass): UnitFormationShape {
  if (tc === 'CAVALRY') return 'WEDGE';
  if (tc === 'SHIELD' || tc === 'PIKE') return 'SHIELD_WALL';
  if (tc === 'ARCHER' || tc === 'GUNNER') return 'SKIRMISH';
  return 'LINE';
}

export function buildPresetPlacements(
  preset: Exclude<BattalionFormationPreset, 'custom'>,
  members: RegimentRecord[],
): BattalionRegimentPlacement[] {
  if (members.length === 0) return [];

  if (preset === 'battle_line') {
    const spacing = Math.min(20, 78 / Math.max(1, members.length));
    const startX = -((members.length - 1) * spacing) / 2;
    return members.map((r, i) => ({
      regimentId: r.id,
      x: Math.round(startX + i * spacing),
      y: -6,
      facingDeg: 0,
      widthMeters: Math.max(10, Math.min(18, Math.round(spacing - 2))),
      formation: r.troopClass === 'SHIELD' ? 'SHIELD_WALL' : 'LINE',
    }));
  }

  if (preset === 'wedge') {
    return members.map((r, i) => {
      if (i === 0) {
        return {
          regimentId: r.id,
          x: 0,
          y: -18,
          facingDeg: 0,
          widthMeters: 14,
          formation: 'WEDGE',
        };
      }
      const side = i % 2 === 1 ? -1 : 1;
      const tier = Math.ceil(i / 2);
      return {
        regimentId: r.id,
        x: side * Math.min(34, tier * 16),
        y: -18 + tier * 12,
        facingDeg: side * 18,
        widthMeters: 14,
        formation: r.troopClass === 'CAVALRY' ? 'WEDGE' : 'LINE',
      };
    });
  }

  if (preset === 'hollow_square') {
    const anchors = [
      { x: 0, y: -16, facingDeg: 0, formation: 'SHIELD_WALL' as UnitFormationShape },
      { x: 22, y: 0, facingDeg: 90, formation: 'SHIELD_WALL' as UnitFormationShape },
      { x: 0, y: 16, facingDeg: 180, formation: 'SHIELD_WALL' as UnitFormationShape },
      { x: -22, y: 0, facingDeg: -90, formation: 'SHIELD_WALL' as UnitFormationShape },
      { x: 0, y: 0, facingDeg: 0, formation: 'SQUARE' as UnitFormationShape },
      { x: 0, y: -6, facingDeg: 0, formation: 'LINE' as UnitFormationShape },
    ];
    return members.map((r, i) => {
      const a = anchors[i % anchors.length];
      return {
        regimentId: r.id,
        x: a.x,
        y: a.y,
        facingDeg: a.facingDeg,
        widthMeters: 16,
        formation: r.troopClass === 'ARTILLERY' ? 'LINE' : a.formation,
      };
    });
  }

  if (preset === 'march_column') {
    const spacing = Math.min(13, 52 / Math.max(1, members.length));
    const startY = -((members.length - 1) * spacing) / 2;
    return members.map((r, i) => ({
      regimentId: r.id,
      x: 0,
      y: Math.round(startY + i * spacing),
      facingDeg: 0,
      widthMeters: 9,
      formation: 'COLUMN',
    }));
  }

  if (preset === 'envelopment') {
    return members.map((r, i) => {
      if (i === 0) {
        return {
          regimentId: r.id,
          x: 0,
          y: 4,
          facingDeg: 0,
          widthMeters: 18,
          formation: 'SHIELD_WALL',
        };
      }
      const side = i % 2 === 1 ? -1 : 1;
      const rank = Math.ceil(i / 2);
      return {
        regimentId: r.id,
        x: side * Math.min(36, 16 + rank * 11),
        y: -14 + (rank - 1) * 10,
        facingDeg: -side * 22,
        widthMeters: 14,
        formation: r.troopClass === 'CAVALRY' ? 'WEDGE' : 'LINE',
      };
    });
  }

  // Default: Combined Arms
  const front = members.filter((r) => r.troopClass === 'INFANTRY' || r.troopClass === 'SHIELD');
  const support = members.filter(
    (r) => r.troopClass === 'PIKE' || r.troopClass === 'ARCHER' || r.troopClass === 'GUNNER',
  );
  const flanks = members.filter((r) => r.troopClass === 'CAVALRY');
  const rear = members.filter((r) => r.troopClass === 'ARTILLERY');

  const out: BattalionRegimentPlacement[] = [];
  const placeRow = (
    list: RegimentRecord[],
    y: number,
    defaultForm: UnitFormationShape,
    width = 16,
  ) => {
    const step = 20;
    const startX = -((list.length - 1) * step) / 2;
    list.forEach((r, idx) => {
      out.push({
        regimentId: r.id,
        x: Math.round(startX + idx * step),
        y,
        facingDeg: 0,
        widthMeters: width,
        formation: defaultForm,
      });
    });
  };

  placeRow(front, -14, 'SHIELD_WALL', 16);
  placeRow(support, front.length > 0 ? 0 : -12, 'LINE', 16);
  placeRow(rear, 16, 'LINE', 15);

  flanks.forEach((r, idx) => {
    const side = idx % 2 === 0 ? 1 : -1;
    const depth = Math.floor(idx / 2) * 12;
    out.push({
      regimentId: r.id,
      x: side * 26,
      y: -6 + depth,
      facingDeg: side * 12,
      widthMeters: 14,
      formation: 'WEDGE',
    });
  });

  return out;
}

/** Generate soldier dot coordinates in local regiment space (centered at 0,0) */
function computeSoldierDots(
  count: number,
  width: number,
  formation: UnitFormationShape,
): { dots: Array<{ x: number; y: number }>; depth: number } {
  const n = Math.max(4, Math.min(16, count));
  const dots: Array<{ x: number; y: number }> = [];

  if (formation === 'WEDGE') {
    let placed = 0;
    let row = 0;
    while (placed < n) {
      const inRow = Math.min(row + 1, n - placed);
      const rowW = (inRow - 1) * (width / Math.max(3, Math.ceil(Math.sqrt(n * 2))));
      for (let i = 0; i < inRow; i++) {
        dots.push({
          x: inRow === 1 ? 0 : -rowW / 2 + (i / (inRow - 1)) * rowW,
          y: -3.2 + row * 2.1,
        });
        placed++;
      }
      row++;
    }
    return { dots, depth: Math.max(6, row * 2.3 + 2) };
  }

  if (formation === 'SQUARE') {
    const halfW = width * 0.42;
    const halfH = Math.max(3.5, Math.min(6.5, width * 0.34));
    for (let i = 0; i < n; i++) {
      const t = i / n;
      const perim = t * 4;
      let x = 0;
      let y = 0;
      if (perim < 1) {
        x = -halfW + perim * 2 * halfW;
        y = -halfH;
      } else if (perim < 2) {
        x = halfW;
        y = -halfH + (perim - 1) * 2 * halfH;
      } else if (perim < 3) {
        x = halfW - (perim - 2) * 2 * halfW;
        y = halfH;
      } else {
        x = -halfW;
        y = halfH - (perim - 3) * 2 * halfH;
      }
      dots.push({ x, y });
    }
    return { dots, depth: halfH * 2 + 2.5 };
  }

  if (formation === 'COLUMN') {
    const cols = 2;
    const rows = Math.ceil(n / cols);
    const colGap = Math.min(3.5, width * 0.35);
    const rowGap = 2.0;
    for (let i = 0; i < n; i++) {
      const r = Math.floor(i / cols);
      const c = i % cols;
      dots.push({
        x: (c - 0.5) * colGap,
        y: -((rows - 1) * rowGap) / 2 + r * rowGap,
      });
    }
    return { dots, depth: rows * rowGap + 2.6 };
  }

  // LINE, SHIELD_WALL, SKIRMISH
  const targetCols =
    formation === 'SHIELD_WALL'
      ? Math.max(3, Math.round(width / 2.6))
      : formation === 'SKIRMISH'
        ? Math.max(3, Math.round(width / 3.8))
        : Math.max(3, Math.round(width / 3.1));

  const cols = Math.min(n, targetCols);
  const rows = Math.ceil(n / cols);
  const rowGap = formation === 'SHIELD_WALL' ? 1.55 : formation === 'SKIRMISH' ? 2.8 : 2.1;
  const usableW = Math.max(4, width - 2.4);

  for (let i = 0; i < n; i++) {
    const r = Math.floor(i / cols);
    const c = i % cols;
    const rowCount = r === rows - 1 ? n - r * cols : cols;
    const xStep = rowCount > 1 ? usableW / (rowCount - 1) : 0;
    const stagger = formation === 'SKIRMISH' && r % 2 === 1 ? 0.65 : 0;
    dots.push({
      x: rowCount > 1 ? -usableW / 2 + c * xStep + stagger : 0,
      y: -((rows - 1) * rowGap) / 2 + r * rowGap,
    });
  }
  return { dots, depth: Math.max(4.6, rows * rowGap + 2.4) };
}

type InteractionState =
  | { kind: 'idle' }
  | {
      kind: 'move';
      regimentId: string;
      offsetX: number;
      offsetY: number;
    }
  | {
      kind: 'resize';
      regimentId: string;
    }
  | {
      kind: 'rotate';
      regimentId: string;
    }
  | {
      kind: 'draw_line';
      regimentId: string;
      startX: number;
      startY: number;
      curX: number;
      curY: number;
    };

export const BattalionFormationCanvas: React.FC<{
  themeMode: LedgerThemeMode;
  battalion: BattalionRecord;
  members: RegimentRecord[];
  onUpdatePlacements: (
    battalionId: string,
    placements: BattalionRegimentPlacement[],
    preset: BattalionFormationPreset,
  ) => void;
  onRemoveRegiment: (battalionId: string, regimentId: string) => void;
}> = ({ themeMode, battalion, members, onUpdatePlacements, onRemoveRegiment }) => {
  const t = getTheme(themeMode);
  const isSlate = themeMode === 'slate';
  const svgRef = useRef<SVGSVGElement | null>(null);

  const [selectedId, setSelectedId] = useState<string>(members[0]?.id || '');
  const [toolMode, setToolMode] = useState<'move' | 'draw_line'>('move');
  const [snapToGrid, setSnapToGrid] = useState<boolean>(true);
  const [interaction, setInteraction] = useState<InteractionState>({ kind: 'idle' });

  // Ensure every member regiment has a placement (fallback if newly added)
  const placements = useMemo<BattalionRegimentPlacement[]>(() => {
    const existing = new Map(battalion.placements.map((p) => [p.regimentId, p]));
    return members.map((m, idx) => {
      const found = existing.get(m.id);
      if (found) return found;
      return {
        regimentId: m.id,
        x: ((idx % 3) - 1) * 18,
        y: -8 + Math.floor(idx / 3) * 14,
        facingDeg: 0,
        widthMeters: 15,
        formation: defaultFormationForClass(m.troopClass),
      };
    });
  }, [battalion.placements, members]);

  const activeSelectedId = members.some((m) => m.id === selectedId)
    ? selectedId
    : members[0]?.id || '';

  const selectedPlacement = placements.find((p) => p.regimentId === activeSelectedId) || null;
  const selectedRegiment = members.find((m) => m.id === activeSelectedId) || null;

  const clientToField = (clientX: number, clientY: number) => {
    const svg = svgRef.current;
    if (!svg) return { x: 0, y: 0 };
    const rect = svg.getBoundingClientRect();
    const nx = (clientX - rect.left) / rect.width;
    const ny = (clientY - rect.top) / rect.height;
    return {
      x: nx * FIELD_W - FIELD_W / 2,
      y: ny * FIELD_H - FIELD_H / 2,
    };
  };

  const clampVal = (v: number, min: number, max: number) => Math.max(min, Math.min(max, v));
  const maybeSnap = (v: number) => (snapToGrid ? Math.round(v / 2) * 2 : Math.round(v * 2) / 2);

  const commitSingle = (updated: BattalionRegimentPlacement) => {
    const next = placements.map((p) => (p.regimentId === updated.regimentId ? updated : p));
    onUpdatePlacements(battalion.id, next, 'custom');
  };

  const handleCanvasPointerDown = (e: React.PointerEvent<SVGSVGElement>) => {
    if (toolMode !== 'draw_line' || !activeSelectedId) return;
    e.currentTarget.setPointerCapture(e.pointerId);
    const pt = clientToField(e.clientX, e.clientY);
    setInteraction({
      kind: 'draw_line',
      regimentId: activeSelectedId,
      startX: clampVal(pt.x, -44, 44),
      startY: clampVal(pt.y, -28, 28),
      curX: clampVal(pt.x, -44, 44),
      curY: clampVal(pt.y, -28, 28),
    });
  };

  const handlePointerMove = (e: React.PointerEvent<SVGSVGElement>) => {
    if (interaction.kind === 'idle') return;
    const pt = clientToField(e.clientX, e.clientY);

    if (interaction.kind === 'move') {
      const target = placements.find((p) => p.regimentId === interaction.regimentId);
      if (!target) return;
      const nx = clampVal(maybeSnap(pt.x - interaction.offsetX), -42, 42);
      const ny = clampVal(maybeSnap(pt.y - interaction.offsetY), -27, 27);
      commitSingle({ ...target, x: nx, y: ny });
      return;
    }

    if (interaction.kind === 'resize') {
      const target = placements.find((p) => p.regimentId === interaction.regimentId);
      if (!target) return;
      const rad = (target.facingDeg * Math.PI) / 180;
      const dx = pt.x - target.x;
      const dy = pt.y - target.y;
      // Project onto local right axis
      const localRight = Math.abs(dx * Math.cos(rad) + dy * Math.sin(rad));
      const newWidth = clampVal(Math.round(localRight * 2), 8, 26);
      commitSingle({ ...target, widthMeters: newWidth });
      return;
    }

    if (interaction.kind === 'rotate') {
      const target = placements.find((p) => p.regimentId === interaction.regimentId);
      if (!target) return;
      const dx = pt.x - target.x;
      const dy = pt.y - target.y;
      // 0 deg = straight up (0, -1)
      let deg = (Math.atan2(dx, -dy) * 180) / Math.PI;
      if (snapToGrid) deg = Math.round(deg / 15) * 15;
      else deg = Math.round(deg);
      commitSingle({ ...target, facingDeg: deg });
      return;
    }

    if (interaction.kind === 'draw_line') {
      setInteraction({
        ...interaction,
        curX: clampVal(pt.x, -44, 44),
        curY: clampVal(pt.y, -28, 28),
      });
    }
  };

  const handlePointerUp = () => {
    if (interaction.kind === 'draw_line') {
      const dx = interaction.curX - interaction.startX;
      const dy = interaction.curY - interaction.startY;
      const dist = Math.hypot(dx, dy);
      const target = placements.find((p) => p.regimentId === interaction.regimentId);
      if (target && dist >= 4) {
        const midX = clampVal(maybeSnap((interaction.startX + interaction.curX) / 2), -42, 42);
        const midY = clampVal(maybeSnap((interaction.startY + interaction.curY) / 2), -27, 27);
        // Line goes from start -> end; facing is perpendicular left-of-drag (so dragging left-to-right faces UP / North!)
        const lineAngleDeg = (Math.atan2(dy, dx) * 180) / Math.PI;
        let facingDeg = Math.round(lineAngleDeg);
        if (facingDeg > 180) facingDeg -= 360;
        if (facingDeg < -180) facingDeg += 360;
        const widthMeters = clampVal(Math.round(dist), 8, 26);
        commitSingle({
          ...target,
          x: midX,
          y: midY,
          facingDeg,
          widthMeters,
        });
      }
    }
    setInteraction({ kind: 'idle' });
  };

  const drawPreview = useMemo(() => {
    if (interaction.kind !== 'draw_line') return null;
    const dx = interaction.curX - interaction.startX;
    const dy = interaction.curY - interaction.startY;
    const dist = Math.hypot(dx, dy);
    if (dist < 2) return null;
    const midX = (interaction.startX + interaction.curX) / 2;
    const midY = (interaction.startY + interaction.curY) / 2;
    const angleDeg = (Math.atan2(dy, dx) * 180) / Math.PI;
    const rad = (angleDeg * Math.PI) / 180;
    // Perpendicular facing arrow (upward when dragging left-to-right)
    const fx = Math.sin(rad) * 7;
    const fy = -Math.cos(rad) * 7;
    return { midX, midY, dist: Math.round(dist), fx, fy, angleDeg: Math.round(angleDeg) };
  }, [interaction]);

  return (
    <div className="space-y-3">
      {/* Top Tactical Controls Bar: Presets + Move vs. Drag-Out Line Tool */}
      <div className="flex flex-wrap items-center justify-between gap-2">
        {/* Preset Quick-Arrange Buttons */}
        <div className="flex flex-wrap items-center gap-1">
          {BATTALION_PRESETS.map((p) => {
            const active = battalion.formationPreset === p.id;
            return (
              <button
                key={p.id}
                type="button"
                onClick={() =>
                  onUpdatePlacements(battalion.id, buildPresetPlacements(p.id, members), p.id)
                }
                className={`px-2.5 py-1 text-[11px] font-semibold rounded transition-colors ${
                  active
                    ? 'bg-[#C4964C] text-[#141008]'
                    : `${t.badgeNeutral} hover:border-[#C4964C]`
                }`}
              >
                {p.label}
              </button>
            );
          })}
          {battalion.formationPreset === 'custom' && (
            <span className="px-2 py-1 text-[10px] font-mono uppercase tracking-wider rounded bg-[#C4964C]/18 text-[#C4964C] border border-[#C4964C]/40">
              Custom Layout
            </span>
          )}
        </div>

        {/* Tool Mode + Grid Snap */}
        <div className="flex items-center gap-1.5">
          <div className={`flex items-center p-0.5 rounded-md ${t.well}`}>
            <button
              type="button"
              onClick={() => setToolMode('move')}
              title="Drag regiments freely anywhere; drag side/front handles to widen or rotate"
              className={`px-2.5 py-1 text-[11px] font-semibold rounded flex items-center gap-1 transition-colors ${
                toolMode === 'move'
                  ? 'bg-[#C4964C] text-[#141008]'
                  : `${t.textSecondary} hover:opacity-100 opacity-80`
              }`}
            >
              <Move className="w-3 h-3" />
              Drag &amp; Position
            </button>
            <button
              type="button"
              onClick={() => setToolMode('draw_line')}
              title="Click and drag on the battlefield to draw the selected regiment's frontage & facing like the in-game command tool"
              className={`px-2.5 py-1 text-[11px] font-semibold rounded flex items-center gap-1 transition-colors ${
                toolMode === 'draw_line'
                  ? 'bg-[#C4964C] text-[#141008]'
                  : `${t.textSecondary} hover:opacity-100 opacity-80`
              }`}
            >
              <PencilRuler className="w-3 h-3" />
              Drag-Out Line
            </button>
          </div>

          <button
            type="button"
            onClick={() => setSnapToGrid((s) => !s)}
            title="Toggle 2m / 15° snap"
            className={`px-2 py-1 text-[11px] rounded border flex items-center gap-1 transition-colors ${
              snapToGrid
                ? 'border-[#C4964C] bg-[#C4964C]/15 text-[#C4964C] font-semibold'
                : t.badgeNeutral
            }`}
          >
            <Grid className="w-3 h-3" />
            Snap
          </button>
        </div>
      </div>

      {/* Virtual Battlefield SVG Canvas */}
      <div
        className={`relative rounded-lg overflow-hidden border select-none ${
          isSlate
            ? 'bg-[#0C131B] border-[#263547]'
            : 'bg-[#E5DBBF] border-[#C9B893]'
        }`}
      >
        {/* Top Direction Banner */}
        <div
          className={`px-3 py-1.5 flex items-center justify-between text-[10px] font-semibold uppercase tracking-widest border-b ${
            isSlate
              ? 'bg-[#101923] border-[#212F3F] text-[#9BB0C4]'
              : 'bg-[#DDD1B0] border-[#C7B691] text-[#665038]'
          }`}
        >
          <span className="flex items-center gap-1.5">
            <Compass className="w-3.5 h-3.5 text-[#C4964C]" />
            Virtual Battlefield (100m × 68m)
          </span>
          <span className="text-[#C4964C]">▲ ADVANCE / ENEMY FRONT ▲</span>
          <span className="font-mono normal-case">
            {toolMode === 'draw_line'
              ? 'Click & drag across field to stretch formation line'
              : 'Drag unit · Side handles = width · Top handle = facing'}
          </span>
        </div>

        <svg
          ref={svgRef}
          viewBox={`${-FIELD_W / 2} ${-FIELD_H / 2} ${FIELD_W} ${FIELD_H}`}
          onPointerDown={handleCanvasPointerDown}
          onPointerMove={handlePointerMove}
          onPointerUp={handlePointerUp}
          onPointerLeave={handlePointerUp}
          className={`w-full h-[340px] block touch-none ${
            toolMode === 'draw_line' ? 'cursor-crosshair' : 'cursor-default'
          }`}
        >
          <defs>
            <pattern id="tacGridMinor" width="4" height="4" patternUnits="userSpaceOnUse">
              <path
                d="M 4 0 L 0 0 0 4"
                fill="none"
                stroke={isSlate ? '#15212E' : '#D8CCA9'}
                strokeWidth="0.18"
              />
            </pattern>
            <pattern id="tacGridMajor" width="16" height="16" patternUnits="userSpaceOnUse">
              <rect width="16" height="16" fill="url(#tacGridMinor)" />
              <path
                d="M 16 0 L 0 0 0 16"
                fill="none"
                stroke={isSlate ? '#1E2F41' : '#C7B792'}
                strokeWidth="0.3"
              />
            </pattern>
          </defs>

          {/* Tactical Grid */}
          <rect
            x={-FIELD_W / 2}
            y={-FIELD_H / 2}
            width={FIELD_W}
            height={FIELD_H}
            fill="url(#tacGridMajor)"
          />

          {/* Subtle Distance Rings around Battalion Commander Center (0,0) */}
          {[14, 28].map((r) => (
            <circle
              key={r}
              cx={0}
              cy={0}
              r={r}
              fill="none"
              stroke={isSlate ? '#243547' : '#C7B58D'}
              strokeWidth="0.28"
              strokeDasharray="1.5 1.5"
            />
          ))}

          {/* Center Crosshair Axes */}
          <line
            x1={-FIELD_W / 2}
            y1={0}
            x2={FIELD_W / 2}
            y2={0}
            stroke={isSlate ? '#223344' : '#C3B18B'}
            strokeWidth="0.25"
          />
          <line
            x1={0}
            y1={-FIELD_H / 2}
            x2={0}
            y2={FIELD_H / 2}
            stroke={isSlate ? '#223344' : '#C3B18B'}
            strokeWidth="0.25"
          />

          {/* Battalion Center Anchor Flag */}
          <g className="pointer-events-none">
            <circle
              cx={0}
              cy={0}
              r={1.4}
              fill="none"
              stroke="#C4964C"
              strokeWidth="0.4"
            />
            <circle cx={0} cy={0} r={0.45} fill="#C4964C" />
            <text
              x={0}
              y={3.2}
              textAnchor="middle"
              fontSize="1.75"
              fontWeight="600"
              fill={isSlate ? '#788FA6' : '#7D664B'}
            >
              CENTER (0, 0)
            </text>
          </g>

          {/* Subtle tether lines from center to each regiment */}
          {placements.map((p) => {
            const isSel = p.regimentId === activeSelectedId;
            return (
              <line
                key={`tether-${p.regimentId}`}
                x1={0}
                y1={0}
                x2={p.x}
                y2={p.y}
                stroke={isSel ? '#C4964C' : isSlate ? '#293B4E' : '#BDA982'}
                strokeWidth={isSel ? '0.35' : '0.22'}
                strokeDasharray="1 1.2"
                className="pointer-events-none"
              />
            );
          })}

          {/* Regiment Formation Blocks (Freely Draggable & Rotatable!) */}
          {placements.map((p) => {
            const reg = members.find((m) => m.id === p.regimentId);
            if (!reg) return null;
            const style = CLASS_COLOR[reg.troopClass];
            const isSel = reg.id === activeSelectedId;
            const { dots, depth } = computeSoldierDots(reg.strength, p.widthMeters, p.formation);
            const halfW = p.widthMeters / 2;
            const halfD = depth / 2;

            return (
              <g
                key={reg.id}
                transform={`translate(${p.x}, ${p.y}) rotate(${p.facingDeg})`}
                onPointerDown={(e) => {
                  if (toolMode === 'draw_line') {
                    setSelectedId(reg.id);
                    return;
                  }
                  e.stopPropagation();
                  (e.currentTarget as unknown as Element).setPointerCapture?.(e.pointerId);
                  setSelectedId(reg.id);
                  const pt = clientToField(e.clientX, e.clientY);
                  setInteraction({
                    kind: 'move',
                    regimentId: reg.id,
                    offsetX: pt.x - p.x,
                    offsetY: pt.y - p.y,
                  });
                }}
                className={toolMode === 'move' ? 'cursor-grab active:cursor-grabbing' : 'cursor-pointer'}
              >
                {/* Facing Chevron Arrow */}
                <path
                  d={`M 0 ${-halfD - 3.6} L 1.6 ${-halfD - 1.1} L -1.6 ${-halfD - 1.1} Z`}
                  fill={isSel ? '#F2C974' : style.stroke}
                />

                {/* Regiment Footprint Rectangle */}
                <rect
                  x={-halfW}
                  y={-halfD}
                  width={p.widthMeters}
                  height={depth}
                  rx={1.1}
                  fill={style.fill}
                  fillOpacity={isSel ? 0.34 : 0.22}
                  stroke={isSel ? '#F2C974' : style.stroke}
                  strokeWidth={isSel ? '0.65' : '0.4'}
                />

                {/* Individual Soldier Dots in Selected Formation Shape */}
                {dots.map((d, idx) => (
                  <circle
                    key={idx}
                    cx={d.x}
                    cy={d.y}
                    r={0.62}
                    fill={isSel ? '#FFF4D8' : style.stroke}
                    className="pointer-events-none"
                  />
                ))}

                {/* Interactive Handles when selected in Move Mode */}
                {isSel && toolMode === 'move' && (
                  <>
                    {/* Left & Right Width Handles */}
                    <circle
                      cx={halfW}
                      cy={0}
                      r={1.35}
                      fill="#C4964C"
                      stroke="#141008"
                      strokeWidth="0.35"
                      className="cursor-ew-resize"
                      onPointerDown={(e) => {
                        e.stopPropagation();
                        svgRef.current?.setPointerCapture(e.pointerId);
                        setInteraction({ kind: 'resize', regimentId: reg.id });
                      }}
                    />
                    <circle
                      cx={-halfW}
                      cy={0}
                      r={1.35}
                      fill="#C4964C"
                      stroke="#141008"
                      strokeWidth="0.35"
                      className="cursor-ew-resize"
                      onPointerDown={(e) => {
                        e.stopPropagation();
                        svgRef.current?.setPointerCapture(e.pointerId);
                        setInteraction({ kind: 'resize', regimentId: reg.id });
                      }}
                    />
                    {/* Top Facing Rotate Handle */}
                    <line
                      x1={0}
                      y1={-halfD}
                      x2={0}
                      y2={-halfD - 5.4}
                      stroke="#F2C974"
                      strokeWidth="0.35"
                    />
                    <circle
                      cx={0}
                      cy={-halfD - 5.8}
                      r={1.35}
                      fill="#F2C974"
                      stroke="#141008"
                      strokeWidth="0.35"
                      className="cursor-grab"
                      onPointerDown={(e) => {
                        e.stopPropagation();
                        svgRef.current?.setPointerCapture(e.pointerId);
                        setInteraction({ kind: 'rotate', regimentId: reg.id });
                      }}
                    />
                  </>
                )}

                {/* Upright Label Pill (un-rotated for crisp readability) */}
                <g transform={`translate(0, ${halfD + 2.8}) rotate(${-p.facingDeg})`} className="pointer-events-none">
                  <text
                    textAnchor="middle"
                    fontSize="2.2"
                    fontWeight="700"
                    fill={isSlate ? '#F6EFE2' : '#24180E'}
                  >
                    {reg.name}
                  </text>
                  <text
                    y="2.3"
                    textAnchor="middle"
                    fontSize="1.7"
                    fontWeight="600"
                    fill={isSlate ? '#9EB3C7' : '#6A533A'}
                  >
                    {style.short} · {reg.strength} men · {p.formation.replace('_', ' ')}
                  </text>
                </g>
              </g>
            );
          })}

          {/* Live Ghost Preview while Dragging-Out a Formation Line */}
          {interaction.kind === 'draw_line' && drawPreview && (
            <g className="pointer-events-none">
              <line
                x1={interaction.startX}
                y1={interaction.startY}
                x2={interaction.curX}
                y2={interaction.curY}
                stroke="#F2C974"
                strokeWidth="0.9"
                strokeDasharray="1.5 1"
              />
              <circle cx={interaction.startX} cy={interaction.startY} r={1.1} fill="#F2C974" />
              <circle cx={interaction.curX} cy={interaction.curY} r={1.1} fill="#F2C974" />
              {/* Facing vector arrow */}
              <line
                x1={drawPreview.midX}
                y1={drawPreview.midY}
                x2={drawPreview.midX + drawPreview.fx}
                y2={drawPreview.midY + drawPreview.fy}
                stroke="#52C48A"
                strokeWidth="0.7"
              />
              <text
                x={drawPreview.midX}
                y={drawPreview.midY - 2.2}
                textAnchor="middle"
                fontSize="2.3"
                fontWeight="700"
                fill="#F2C974"
              >
                Frontage {drawPreview.dist}m · Facing {drawPreview.angleDeg}°
              </text>
            </g>
          )}

          {members.length === 0 && (
            <text
              x={0}
              y={-6}
              textAnchor="middle"
              fontSize="2.8"
              fill={isSlate ? '#7D92A8' : '#7B6549'}
            >
              No regiments assigned yet — select regiments on the Tactical Map below.
            </text>
          )}
        </svg>
      </div>

      {/* Selected Regiment Tactical Inspector Bar */}
      {selectedPlacement && selectedRegiment && (
        <div className={`rounded-md p-3.5 space-y-3 ${t.well}`}>
          <div className="flex flex-wrap items-center justify-between gap-2">
            <div className="flex items-center gap-2">
              <span
                className="w-2.5 h-2.5 rounded-full"
                style={{ backgroundColor: CLASS_COLOR[selectedRegiment.troopClass].fill }}
              />
              <span className={`text-xs font-semibold ${t.textPrimary}`}>
                {selectedRegiment.name}
              </span>
              <span className={`text-[10px] font-mono ${t.textMuted}`}>
                Offset X {selectedPlacement.x >= 0 ? `+${selectedPlacement.x}` : selectedPlacement.x}m,
                Z {selectedPlacement.y >= 0 ? `+${selectedPlacement.y}` : selectedPlacement.y}m ·
                Width {selectedPlacement.widthMeters}m · Facing {selectedPlacement.facingDeg}°
              </span>
            </div>

            <div className="flex items-center gap-1.5">
              <button
                type="button"
                onClick={() =>
                  commitSingle({ ...selectedPlacement, facingDeg: 0, widthMeters: 16 })
                }
                className={`px-2 py-1 text-[11px] rounded flex items-center gap-1 ${t.btnGhost}`}
              >
                <RotateCcw className="w-3 h-3" />
                Reset Facing
              </button>
              <button
                type="button"
                onClick={() => onRemoveRegiment(battalion.id, selectedRegiment.id)}
                className="px-2 py-1 text-[11px] rounded text-[#C85353] hover:bg-[#B83A3A]/15 flex items-center gap-1 font-medium"
              >
                <Trash2 className="w-3 h-3" />
                Remove
              </button>
            </div>
          </div>

          <div className="grid grid-cols-1 md:grid-cols-12 gap-3 items-center">
            {/* Unit Stance / Formation Selector */}
            <div className="md:col-span-6">
              <div className={`text-[10px] uppercase tracking-wider font-semibold mb-1.5 ${t.textMuted}`}>
                Unit Formation Shape
              </div>
              <div className="flex flex-wrap gap-1">
                {UNIT_FORMATIONS.map((uf) => {
                  const active = selectedPlacement.formation === uf.id;
                  return (
                    <button
                      key={uf.id}
                      type="button"
                      title={uf.desc}
                      onClick={() => commitSingle({ ...selectedPlacement, formation: uf.id })}
                      className={`px-2 py-1 text-[11px] rounded font-medium transition-colors ${
                        active
                          ? 'bg-[#C4964C] text-[#141008] font-semibold'
                          : `${t.badgeNeutral} hover:border-[#C4964C]`
                      }`}
                    >
                      {uf.label}
                    </button>
                  );
                })}
              </div>
            </div>

            {/* Quick Facing Buttons */}
            <div className="md:col-span-3">
              <div className={`text-[10px] uppercase tracking-wider font-semibold mb-1.5 ${t.textMuted}`}>
                Facing Direction
              </div>
              <div className="flex items-center gap-1">
                {(
                  [
                    ['Front', 0],
                    ['Left', -90],
                    ['Right', 90],
                    ['Rear', 180],
                  ] as const
                ).map(([lbl, deg]) => (
                  <button
                    key={lbl}
                    type="button"
                    onClick={() => commitSingle({ ...selectedPlacement, facingDeg: deg })}
                    className={`px-2 py-1 text-[10px] rounded font-semibold transition-colors ${
                      selectedPlacement.facingDeg === deg
                        ? 'bg-[#C4964C] text-[#141008]'
                        : t.badgeNeutral
                    }`}
                  >
                    {lbl}
                  </button>
                ))}
              </div>
            </div>

            {/* Frontage Width Slider */}
            <div className="md:col-span-3">
              <div className="flex items-center justify-between text-[10px] uppercase tracking-wider font-semibold mb-1">
                <span className={t.textMuted}>Frontage Width</span>
                <span className="font-mono text-[#C4964C]">{selectedPlacement.widthMeters}m</span>
              </div>
              <input
                type="range"
                min={8}
                max={26}
                step={1}
                value={selectedPlacement.widthMeters}
                onChange={(e) =>
                  commitSingle({
                    ...selectedPlacement,
                    widthMeters: Number(e.target.value),
                  })
                }
                className="w-full accent-[#C4964C]"
              />
            </div>
          </div>
        </div>
      )}
    </div>
  );
};
