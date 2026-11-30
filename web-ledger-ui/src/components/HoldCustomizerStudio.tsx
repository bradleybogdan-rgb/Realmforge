import React, { useCallback, useEffect, useMemo, useState } from 'react';
import {
  ArrowLeft,
  Crosshair,
  FlipHorizontal2,
  Grid2x2,
  Minus,
  Plus,
  Redo2,
  RotateCw,
  SplitSquareHorizontal,
  Tag,
  Trash2,
  Undo2,
} from 'lucide-react';
import {
  AntigravitySpecView,
  BlueprintJsonView,
  PresetsView,
} from './BlueprintModalViews';
import { HoldCanvas } from './HoldCanvas';
import { HoldInspector } from './HoldInspector';
import { PiecePalette } from './PiecePalette';
import { CATALOG_BY_ID, CULTURES, HOLD_PRESETS, HOLD_TIERS } from '../data/holdCatalog';
import type {
  AppView,
  HoldBlueprint,
  HoldTierId,
  PlacedPiece,
  Rotation,
  ToolMode,
} from '../types/hold';
import {
  canPlacePiece,
  cellKey,
  getPieceCells,
  getRotatedSize,
  mirrorBlueprintHorizontal,
  parseCellKey,
} from '../utils/holdGeometry';

const STORAGE_KEY = 'realmforge_hold_customizer_v2';

export interface HoldCustomizerStudioProps {
  initialHoldName?: string;
  initialTier?: HoldTierId;
  initialCulture?: string;
  onClose?: () => void;
  onSaveBlueprint?: (bp: HoldBlueprint) => void;
}

function loadInitialBlueprint(
  initialHoldName?: string,
  initialTier?: HoldTierId,
  initialCulture?: string,
): HoldBlueprint {
  try {
    const storageKey = initialHoldName
      ? `${STORAGE_KEY}_${initialHoldName.toLowerCase().replace(/[^a-z0-9]+/g, '_')}`
      : STORAGE_KEY;
    const raw = localStorage.getItem(storageKey);
    if (raw) {
      const parsed = JSON.parse(raw) as HoldBlueprint;
      if (parsed && parsed.version === 2 && [1, 2, 3, 4].includes(parsed.tier)) {
        return parsed;
      }
    }
  } catch {
    // Fall back to default preset
  }
  const matchingPreset =
    HOLD_PRESETS.find((p) => p.tier === (initialTier ?? 2)) || HOLD_PRESETS[0];
  const bp = matchingPreset.build();
  return {
    ...bp,
    holdName: initialHoldName || bp.holdName,
    tier: initialTier || bp.tier,
    culture: initialCulture || bp.culture,
  };
}

export const HoldCustomizerStudio: React.FC<HoldCustomizerStudioProps> = ({
  initialHoldName,
  initialTier,
  initialCulture,
  onClose,
  onSaveBlueprint,
}) => {
  const [view, setView] = useState<AppView>('layout');
  const [blueprint, setBlueprint] = useState<HoldBlueprint>(() =>
    loadInitialBlueprint(initialHoldName, initialTier, initialCulture),
  );
  const [past, setPast] = useState<HoldBlueprint[]>([]);
  const [future, setFuture] = useState<HoldBlueprint[]>([]);

  const [tool, setTool] = useState<ToolMode>('select');
  const [activePieceId, setActivePieceId] = useState<string | null>(null);
  const [draggingCatalogPieceId, setDraggingCatalogPieceId] = useState<string | null>(null);
  const [placementRotation, setPlacementRotation] = useState<Rotation>(0);
  const [selectedPieceUid, setSelectedPieceUid] = useState<string | null>(null);

  const [showLabels, setShowLabels] = useState(true);
  const [showClaimBuffer, setShowClaimBuffer] = useState(true);
  const [showCenterGuides, setShowCenterGuides] = useState(true);
  const [symmetryX, setSymmetryX] = useState(false);
  const [zoom, setZoom] = useState(1);
  const [notice, setNotice] = useState<string | null>(null);

  useEffect(() => {
    try {
      const storageKey = initialHoldName
        ? `${STORAGE_KEY}_${initialHoldName.toLowerCase().replace(/[^a-z0-9]+/g, '_')}`
        : STORAGE_KEY;
      localStorage.setItem(storageKey, JSON.stringify(blueprint));
    } catch {
      // Ignore storage quota errors
    }
  }, [blueprint, initialHoldName]);

  const flashNotice = useCallback((msg: string) => {
    setNotice(msg);
    window.setTimeout(() => {
      setNotice((prev) => (prev === msg ? null : prev));
    }, 2200);
  }, []);

  const commitBlueprint = useCallback((updater: (prev: HoldBlueprint) => HoldBlueprint) => {
    setBlueprint((prev) => {
      const next = updater(prev);
      if (next === prev) return prev;
      setPast((history) => [...history.slice(-39), prev]);
      setFuture([]);
      return next;
    });
  }, []);

  const handleUndo = useCallback(() => {
    setPast((history) => {
      if (history.length === 0) return history;
      const previous = history[history.length - 1];
      setBlueprint((current) => {
        setFuture((f) => [current, ...f.slice(0, 39)]);
        return previous;
      });
      return history.slice(0, -1);
    });
  }, []);

  const handleRedo = useCallback(() => {
    setFuture((f) => {
      if (f.length === 0) return f;
      const next = f[0];
      setBlueprint((current) => {
        setPast((history) => [...history.slice(-39), current]);
        return next;
      });
      return f.slice(1);
    });
  }, []);

  const selectedPiece = useMemo(
    () => blueprint.pieces.find((p) => p.uid === selectedPieceUid) || null,
    [blueprint.pieces, selectedPieceUid],
  );

  const handleTierChange = (nextTier: HoldTierId) => {
    if (nextTier === blueprint.tier) return;
    const nextSize = HOLD_TIERS[nextTier].gridSize;
    commitBlueprint((prev) => {
      const walls = prev.walls.filter((k) => {
        const [x, z] = parseCellKey(k);
        return x >= 0 && z >= 0 && x < nextSize && z < nextSize;
      });
      const roads = prev.roads.filter((k) => {
        const [x, z] = parseCellKey(k);
        return x >= 0 && z >= 0 && x < nextSize && z < nextSize;
      });
      const pieces = prev.pieces.filter((p) => {
        const spec = CATALOG_BY_ID[p.pieceId];
        if (!spec) return false;
        const { w, h } = getRotatedSize(spec, p.rotation);
        return p.x >= 0 && p.z >= 0 && p.x + w <= nextSize && p.z + h <= nextSize;
      });
      return { ...prev, tier: nextTier, walls, roads, pieces };
    });
    setSelectedPieceUid(null);
  };

  const handlePlacePiece = useCallback(
    (pieceId: string, x: number, z: number, rotation: Rotation) => {
      const spec = CATALOG_BY_ID[pieceId];
      if (!spec) return;
      const uid = `p-${Date.now().toString(36)}-${Math.random().toString(36).slice(2, 6)}`;
      const primaryPiece: PlacedPiece = { uid, pieceId, x, z, rotation };

      commitBlueprint((prev) => {
        const gridSize = HOLD_TIERS[prev.tier].gridSize;
        const { w } = getRotatedSize(spec, rotation);
        const toAdd: PlacedPiece[] = [primaryPiece];

        if (symmetryX) {
          const mx = gridSize - x - w;
          const overlapsSelf = mx < x + w && mx + w > x;
          if (!overlapsSelf) {
            const tempBp: HoldBlueprint = {
              ...prev,
              pieces: [...prev.pieces, primaryPiece],
            };
            if (canPlacePiece(tempBp, pieceId, mx, z, rotation).valid) {
              toAdd.push({
                uid: `${uid}-m`,
                pieceId,
                x: mx,
                z,
                rotation,
              });
            }
          }
        }

        const occupied = new Set<string>();
        for (const p of toAdd) {
          for (const c of getPieceCells(p)) occupied.add(c);
        }

        return {
          ...prev,
          walls: spec.canReplaceWall ? prev.walls.filter((wl) => !occupied.has(wl)) : prev.walls,
          pieces: [...prev.pieces, ...toAdd],
        };
      });
      setSelectedPieceUid(uid);
    },
    [commitBlueprint, symmetryX],
  );

  const handleMovePiece = useCallback(
    (uid: string, x: number, z: number) => {
      commitBlueprint((prev) => {
        const target = prev.pieces.find((p) => p.uid === uid);
        if (!target || (target.x === x && target.z === z)) return prev;
        const spec = CATALOG_BY_ID[target.pieceId];
        const moved: PlacedPiece = { ...target, x, z };
        const occupied = new Set(getPieceCells(moved));
        return {
          ...prev,
          walls: spec?.canReplaceWall ? prev.walls.filter((w) => !occupied.has(w)) : prev.walls,
          pieces: prev.pieces.map((p) => (p.uid === uid ? moved : p)),
        };
      });
    },
    [commitBlueprint],
  );

  const handlePaintWalls = useCallback(
    (cells: Array<[number, number]>, mode: 'add' | 'remove') => {
      commitBlueprint((prev) => {
        const size = HOLD_TIERS[prev.tier].gridSize;
        const wallSet = new Set(prev.walls);
        const blockedByPieces = new Set<string>();
        for (const p of prev.pieces) {
          for (const c of getPieceCells(p)) blockedByPieces.add(c);
        }

        const expanded = symmetryX
          ? cells.flatMap(([x, z]): Array<[number, number]> => [
              [x, z],
              [size - 1 - x, z],
            ])
          : cells;

        let changed = false;
        for (const [x, z] of expanded) {
          if (x < 0 || z < 0 || x >= size || z >= size) continue;
          const k = cellKey(x, z);
          if (mode === 'add') {
            if (!blockedByPieces.has(k) && !wallSet.has(k)) {
              wallSet.add(k);
              changed = true;
            }
          } else if (wallSet.delete(k)) {
            changed = true;
          }
        }
        return changed ? { ...prev, walls: Array.from(wallSet) } : prev;
      });
    },
    [commitBlueprint, symmetryX],
  );

  const handlePaintRoads = useCallback(
    (cells: Array<[number, number]>, mode: 'add' | 'remove') => {
      commitBlueprint((prev) => {
        const size = HOLD_TIERS[prev.tier].gridSize;
        const roadSet = new Set(prev.roads);
        const expanded = symmetryX
          ? cells.flatMap(([x, z]): Array<[number, number]> => [
              [x, z],
              [size - 1 - x, z],
            ])
          : cells;

        let changed = false;
        for (const [x, z] of expanded) {
          if (x < 0 || z < 0 || x >= size || z >= size) continue;
          const k = cellKey(x, z);
          if (mode === 'add') {
            if (!roadSet.has(k)) {
              roadSet.add(k);
              changed = true;
            }
          } else if (roadSet.delete(k)) {
            changed = true;
          }
        }
        return changed ? { ...prev, roads: Array.from(roadSet) } : prev;
      });
    },
    [commitBlueprint, symmetryX],
  );

  const handleEraseAt = useCallback(
    (x: number, z: number) => {
      commitBlueprint((prev) => {
        const size = HOLD_TIERS[prev.tier].gridSize;
        const targets = symmetryX
          ? Array.from(new Set([cellKey(x, z), cellKey(size - 1 - x, z)]))
          : [cellKey(x, z)];

        let nextPieces = prev.pieces;
        let nextWalls = prev.walls;
        let nextRoads = prev.roads;
        let changed = false;

        for (const k of targets) {
          const hitPiece = [...nextPieces]
            .reverse()
            .find((p) => getPieceCells(p).includes(k));
          if (hitPiece) {
            if (hitPiece.uid === selectedPieceUid) setSelectedPieceUid(null);
            nextPieces = nextPieces.filter((p) => p.uid !== hitPiece.uid);
            changed = true;
            continue;
          }
          if (nextWalls.includes(k)) {
            nextWalls = nextWalls.filter((w) => w !== k);
            changed = true;
            continue;
          }
          if (nextRoads.includes(k)) {
            nextRoads = nextRoads.filter((r) => r !== k);
            changed = true;
          }
        }
        return changed ? { ...prev, pieces: nextPieces, walls: nextWalls, roads: nextRoads } : prev;
      });
    },
    [commitBlueprint, selectedPieceUid, symmetryX],
  );

  const handleRotateAction = useCallback(() => {
    if (tool === 'place' || draggingCatalogPieceId) {
      setPlacementRotation((r) => (((r + 90) % 360) as Rotation));
      return;
    }
    if (selectedPiece) {
      const spec = CATALOG_BY_ID[selectedPiece.pieceId];
      if (!spec?.rotatable) return;
      const nextRot = ((selectedPiece.rotation + 90) % 360) as Rotation;
      const check = canPlacePiece(
        blueprint,
        selectedPiece.pieceId,
        selectedPiece.x,
        selectedPiece.z,
        nextRot,
        selectedPiece.uid,
      );
      if (!check.valid) {
        flashNotice(check.reason || 'Cannot rotate in place');
        return;
      }
      commitBlueprint((prev) => ({
        ...prev,
        pieces: prev.pieces.map((p) =>
          p.uid === selectedPiece.uid ? { ...p, rotation: nextRot } : p,
        ),
      }));
    } else {
      setPlacementRotation((r) => (((r + 90) % 360) as Rotation));
    }
  }, [tool, draggingCatalogPieceId, selectedPiece, blueprint, commitBlueprint, flashNotice]);

  const handleDuplicateSelected = useCallback(() => {
    if (!selectedPiece) return;
    const size = HOLD_TIERS[blueprint.tier].gridSize;
    for (let offset = 1; offset < size; offset++) {
      for (const [dx, dz] of [
        [offset, 0],
        [0, offset],
        [-offset, 0],
        [0, -offset],
      ]) {
        const nx = selectedPiece.x + dx;
        const nz = selectedPiece.z + dz;
        if (
          canPlacePiece(blueprint, selectedPiece.pieceId, nx, nz, selectedPiece.rotation).valid
        ) {
          handlePlacePiece(selectedPiece.pieceId, nx, nz, selectedPiece.rotation);
          return;
        }
      }
    }
    flashNotice('No open adjacent space to duplicate');
  }, [selectedPiece, blueprint, handlePlacePiece, flashNotice]);

  const handleDeleteSelected = useCallback(() => {
    if (!selectedPieceUid) return;
    commitBlueprint((prev) => ({
      ...prev,
      pieces: prev.pieces.filter((p) => p.uid !== selectedPieceUid),
    }));
    setSelectedPieceUid(null);
  }, [selectedPieceUid, commitBlueprint]);

  const handleExportDownload = () => {
    const formatted = JSON.stringify(blueprint, null, 2);
    const blob = new Blob([formatted], { type: 'application/json' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = `${blueprint.holdName.toLowerCase().replace(/[^a-z0-9]+/g, '_') || 'hold'}_t${blueprint.tier}_blueprint.json`;
    a.click();
    URL.revokeObjectURL(url);
    flashNotice('Blueprint JSON exported');
  };

  useEffect(() => {
    const onKeyDown = (e: KeyboardEvent) => {
      const target = e.target as HTMLElement | null;
      if (
        target &&
        (target.tagName === 'INPUT' ||
          target.tagName === 'TEXTAREA' ||
          target.tagName === 'SELECT')
      ) {
        return;
      }

      if ((e.metaKey || e.ctrlKey) && e.key.toLowerCase() === 'z') {
        e.preventDefault();
        if (e.shiftKey) handleRedo();
        else handleUndo();
        return;
      }
      if ((e.metaKey || e.ctrlKey) && e.key.toLowerCase() === 'y') {
        e.preventDefault();
        handleRedo();
        return;
      }

      if (selectedPiece && ['ArrowUp', 'ArrowDown', 'ArrowLeft', 'ArrowRight'].includes(e.key)) {
        e.preventDefault();
        const dx = e.key === 'ArrowLeft' ? -1 : e.key === 'ArrowRight' ? 1 : 0;
        const dz = e.key === 'ArrowUp' ? -1 : e.key === 'ArrowDown' ? 1 : 0;
        const nx = selectedPiece.x + dx;
        const nz = selectedPiece.z + dz;
        const check = canPlacePiece(
          blueprint,
          selectedPiece.pieceId,
          nx,
          nz,
          selectedPiece.rotation,
          selectedPiece.uid,
        );
        if (check.valid) {
          handleMovePiece(selectedPiece.uid, nx, nz);
        }
        return;
      }

      switch (e.key.toLowerCase()) {
        case 'v':
          setTool('select');
          break;
        case 'w':
          setTool('wall');
          break;
        case 'b':
          setTool('wall-rect');
          break;
        case 'p':
          setTool('road');
          break;
        case 'e':
          setTool('erase');
          break;
        case 'r':
          e.preventDefault();
          handleRotateAction();
          break;
        case 'delete':
        case 'backspace':
          if (selectedPieceUid) {
            e.preventDefault();
            handleDeleteSelected();
          }
          break;
        case 'escape':
          setTool('select');
          setActivePieceId(null);
          setSelectedPieceUid(null);
          break;
      }
    };
    window.addEventListener('keydown', onKeyDown);
    return () => window.removeEventListener('keydown', onKeyDown);
  }, [
    handleUndo,
    handleRedo,
    handleRotateAction,
    handleDeleteSelected,
    handleMovePiece,
    selectedPieceUid,
    selectedPiece,
    blueprint,
  ]);

  return (
    <div className="h-screen w-screen flex flex-col overflow-hidden bg-[#0F1419] text-[#EAE5DA]">
      <header className="h-14 shrink-0 px-5 border-b border-[#252E3A] bg-[#121820] flex items-center justify-between gap-6">
        <div className="flex items-center gap-3.5 shrink-0">
          {onClose && (
            <button
              type="button"
              onClick={onClose}
              className="flex items-center gap-1.5 px-2.5 py-1.5 text-xs font-medium rounded-md border border-[#2C3747] bg-[#19222D] text-[#DCE3ED] hover:border-[#C89B54] hover:text-white transition-colors whitespace-nowrap"
            >
              <ArrowLeft className="w-3.5 h-3.5" />
              Back to Ledger
            </button>
          )}
          <span className="font-[var(--font-display)] text-base font-semibold tracking-wide text-[#F4ECE0] whitespace-nowrap">
            Customize Hold · {blueprint.holdName}
          </span>
        </div>

        <nav className="flex items-center gap-6 text-sm font-medium">
          {(
            [
              ['layout', 'Layout'],
              ['presets', 'Presets'],
              ['json', 'Blueprint JSON'],
              ['spec', 'Antigravity Spec'],
            ] as Array<[AppView, string]>
          ).map(([id, label]) => {
            const active = view === id;
            return (
              <button
                key={id}
                type="button"
                onClick={() => setView(id)}
                className={`py-1 transition-colors whitespace-nowrap shrink-0 border-b-2 ${
                  active
                    ? 'text-[#F6EAD2] border-[#C89B54]'
                    : 'text-[#9AA5B4] border-transparent hover:text-[#EAE5DA]'
                }`}
              >
                {label}
              </button>
            );
          })}
        </nav>

        <div className="flex items-center gap-2 shrink-0">
          {onSaveBlueprint && (
            <button
              type="button"
              onClick={() => {
                onSaveBlueprint(blueprint);
                flashNotice('Blueprint saved to Hold Charter');
              }}
              className="px-3.5 py-1.5 text-xs font-semibold rounded-md bg-[#C89B54] text-[#14110B] hover:bg-[#D8AD66] transition-colors whitespace-nowrap"
            >
              Save to Hold
            </button>
          )}
          <button
            type="button"
            onClick={handleExportDownload}
            className="px-3 py-1.5 text-xs font-medium rounded-md border border-[#324052] bg-[#17202B] text-[#DCE3ED] hover:border-[#C89B54] transition-colors whitespace-nowrap"
          >
            Export JSON
          </button>
        </div>
      </header>

      {view === 'layout' && (
        <div className="flex-1 flex flex-col min-h-0">
          <div className="h-12 shrink-0 px-4 border-b border-[#252E3A] bg-[#161D26] flex items-center justify-between gap-3 overflow-x-auto">
            <div className="flex items-center gap-2.5 shrink-0">
              <div className="flex items-center gap-1 p-0.5 bg-[#0F1419] border border-[#252F3C] rounded-md">
                {([1, 2, 3, 4] as HoldTierId[]).map((t) => {
                  const spec = HOLD_TIERS[t];
                  const active = blueprint.tier === t;
                  return (
                    <button
                      key={t}
                      type="button"
                      onClick={() => handleTierChange(t)}
                      className={`px-2.5 py-1 text-xs font-medium rounded transition-colors whitespace-nowrap ${
                        active
                          ? 'bg-[#263140] text-[#F5ECD9]'
                          : 'text-[#8792A2] hover:text-[#DCE3ED]'
                      }`}
                    >
                      T{t} {spec.name}
                    </button>
                  );
                })}
              </div>

              <select
                aria-label="Hold architectural culture"
                value={blueprint.culture}
                onChange={(e) =>
                  commitBlueprint((prev) => ({ ...prev, culture: e.target.value }))
                }
                className="bg-[#0F1419] border border-[#27313E] rounded-md px-2.5 py-1.5 text-xs text-[#EAE5DA] focus:outline-none focus:border-[#C89B54]"
              >
                {CULTURES.map((c) => (
                  <option key={c.id} value={c.id}>
                    {c.name}
                  </option>
                ))}
              </select>
            </div>

            <div className="flex items-center gap-1.5 shrink-0">
              {notice && (
                <span className="text-xs text-[#E4BC74] mr-2 whitespace-nowrap">{notice}</span>
              )}

              <button
                type="button"
                onClick={handleUndo}
                disabled={past.length === 0}
                title="Undo (Ctrl+Z)"
                className="p-1.5 rounded-md border border-[#27313E] bg-[#121820] text-[#C6CED8] hover:border-[#415064] disabled:opacity-35 transition-colors"
              >
                <Undo2 className="w-3.5 h-3.5" />
              </button>
              <button
                type="button"
                onClick={handleRedo}
                disabled={future.length === 0}
                title="Redo (Ctrl+Shift+Z)"
                className="p-1.5 rounded-md border border-[#27313E] bg-[#121820] text-[#C6CED8] hover:border-[#415064] disabled:opacity-35 transition-colors"
              >
                <Redo2 className="w-3.5 h-3.5" />
              </button>

              <div className="w-px h-5 bg-[#252E3A] mx-0.5" />

              <button
                type="button"
                onClick={handleRotateAction}
                title="Rotate shape (R)"
                className="flex items-center gap-1.5 px-2.5 py-1.5 text-xs rounded-md border border-[#27313E] bg-[#121820] text-[#C6CED8] hover:border-[#C89B54] transition-colors whitespace-nowrap"
              >
                <RotateCw className="w-3.5 h-3.5" />
                Rotate
              </button>

              <button
                type="button"
                onClick={() => setSymmetryX((v) => !v)}
                title="Live mirror drawing across N–S center axis"
                className={`flex items-center gap-1.5 px-2.5 py-1.5 text-xs rounded-md border transition-colors whitespace-nowrap ${
                  symmetryX
                    ? 'bg-[#C89B54]/18 border-[#C89B54] text-[#F7E8CC]'
                    : 'bg-[#121820] border-[#27313E] text-[#9AA5B4] hover:text-[#EAE5DA]'
                }`}
              >
                <SplitSquareHorizontal className="w-3.5 h-3.5" />
                Symmetry
              </button>

              <button
                type="button"
                onClick={() => commitBlueprint((prev) => mirrorBlueprintHorizontal(prev))}
                title="Flip entire layout horizontally"
                className="p-1.5 rounded-md border border-[#27313E] bg-[#121820] text-[#C6CED8] hover:border-[#415064] transition-colors"
              >
                <FlipHorizontal2 className="w-3.5 h-3.5" />
              </button>

              <div className="w-px h-5 bg-[#252E3A] mx-0.5" />

              <button
                type="button"
                onClick={() => setShowCenterGuides((v) => !v)}
                title="Show N–S and E–W center guides"
                className={`flex items-center gap-1.5 px-2.5 py-1.5 text-xs rounded-md border transition-colors whitespace-nowrap ${
                  showCenterGuides
                    ? 'bg-[#222C38] border-[#3C4B5E] text-[#F2E9D8]'
                    : 'bg-[#121820] border-[#27313E] text-[#838E9E]'
                }`}
              >
                <Crosshair className="w-3.5 h-3.5" />
                Guides
              </button>
              <button
                type="button"
                onClick={() => setShowLabels((v) => !v)}
                className={`flex items-center gap-1.5 px-2.5 py-1.5 text-xs rounded-md border transition-colors whitespace-nowrap ${
                  showLabels
                    ? 'bg-[#222C38] border-[#3C4B5E] text-[#F2E9D8]'
                    : 'bg-[#121820] border-[#27313E] text-[#838E9E]'
                }`}
              >
                <Tag className="w-3.5 h-3.5" />
                Labels
              </button>
              <button
                type="button"
                onClick={() => setShowClaimBuffer((v) => !v)}
                className={`flex items-center gap-1.5 px-2.5 py-1.5 text-xs rounded-md border transition-colors whitespace-nowrap ${
                  showClaimBuffer
                    ? 'bg-[#222C38] border-[#3C4B5E] text-[#F2E9D8]'
                    : 'bg-[#121820] border-[#27313E] text-[#838E9E]'
                }`}
              >
                <Grid2x2 className="w-3.5 h-3.5" />
                Claim
              </button>

              <div className="w-px h-5 bg-[#252E3A] mx-0.5" />

              <button
                type="button"
                onClick={() => setZoom((z) => Math.max(0.75, Number((z - 0.15).toFixed(2))))}
                aria-label="Zoom out"
                className="p-1.5 rounded-md border border-[#27313E] bg-[#121820] text-[#C6CED8] hover:border-[#415064] transition-colors"
              >
                <Minus className="w-3.5 h-3.5" />
              </button>
              <span className="font-mono text-xs text-[#9AA5B4] tabular-nums w-9 text-center">
                {Math.round(zoom * 100)}%
              </span>
              <button
                type="button"
                onClick={() => setZoom((z) => Math.min(1.6, Number((z + 0.15).toFixed(2))))}
                aria-label="Zoom in"
                className="p-1.5 rounded-md border border-[#27313E] bg-[#121820] text-[#C6CED8] hover:border-[#415064] transition-colors"
              >
                <Plus className="w-3.5 h-3.5" />
              </button>

              <button
                type="button"
                onClick={() => {
                  commitBlueprint((prev) => ({
                    ...prev,
                    walls: [],
                    roads: [],
                    pieces: [],
                  }));
                  setSelectedPieceUid(null);
                  flashNotice('Board cleared');
                }}
                className="flex items-center gap-1.5 px-2.5 py-1.5 text-xs rounded-md border border-[#4D2A2E] bg-[#241618] text-[#F0B4BA] hover:border-[#9E454E] transition-colors whitespace-nowrap ml-0.5"
              >
                <Trash2 className="w-3.5 h-3.5" />
                Clear
              </button>
            </div>
          </div>

          <div className="flex-1 flex min-h-0">
            <PiecePalette
              tool={tool}
              activePieceId={activePieceId}
              onSelectTool={(t) => {
                setTool(t);
                if (t !== 'place') setActivePieceId(null);
              }}
              onSelectPiece={(pieceId) => {
                setActivePieceId(pieceId);
                setTool('place');
              }}
              onDragStartPiece={(pieceId) => setDraggingCatalogPieceId(pieceId)}
              onDragEndPiece={() => setDraggingCatalogPieceId(null)}
            />

            <HoldCanvas
              blueprint={blueprint}
              tool={tool}
              activePieceId={activePieceId}
              draggingCatalogPieceId={draggingCatalogPieceId}
              placementRotation={placementRotation}
              selectedPieceUid={selectedPieceUid}
              showLabels={showLabels}
              showClaimBuffer={showClaimBuffer}
              showCenterGuides={showCenterGuides}
              symmetryX={symmetryX}
              zoom={zoom}
              onSelectPieceUid={setSelectedPieceUid}
              onPlacePiece={handlePlacePiece}
              onMovePiece={handleMovePiece}
              onPaintWalls={handlePaintWalls}
              onPaintRoads={handlePaintRoads}
              onEraseAt={handleEraseAt}
              onRotatePlacement={handleRotateAction}
            />

            <HoldInspector
              blueprint={blueprint}
              selectedPiece={selectedPiece}
              onUpdateHoldMeta={(patch) =>
                commitBlueprint((prev) => ({ ...prev, ...patch }))
              }
              onUpdatePiece={(uid, patch) =>
                commitBlueprint((prev) => ({
                  ...prev,
                  pieces: prev.pieces.map((p) => (p.uid === uid ? { ...p, ...patch } : p)),
                }))
              }
              onRotateSelected={handleRotateAction}
              onDuplicateSelected={handleDuplicateSelected}
              onDeleteSelected={handleDeleteSelected}
            />
          </div>
        </div>
      )}

      {view === 'presets' && (
        <PresetsView
          activeCulture={blueprint.culture}
          onLoadPreset={(bp) => {
            commitBlueprint(() => bp);
            setSelectedPieceUid(null);
            setView('layout');
            flashNotice(`Loaded ${bp.holdName}`);
          }}
          onSelectCulture={(cultureId) => {
            commitBlueprint((prev) => ({ ...prev, culture: cultureId }));
            setView('layout');
            flashNotice('Culture palette updated');
          }}
        />
      )}

      {view === 'json' && (
        <BlueprintJsonView
          blueprint={blueprint}
          onImportBlueprint={(bp) => {
            commitBlueprint(() => bp);
            setSelectedPieceUid(null);
            setView('layout');
            flashNotice(`Imported ${bp.holdName}`);
          }}
        />
      )}

      {view === 'spec' && <AntigravitySpecView />}
    </div>
  );
};
