import React, { useMemo, useRef, useState } from 'react';
import { CATALOG_BY_ID, CULTURES, HOLD_TIERS } from '../data/holdCatalog';
import {
  CELL_BLOCKS,
  type HoldBlueprint,
  type PlacedPiece,
  type Rotation,
  type ToolMode,
} from '../types/hold';
import {
  canPlacePiece,
  cellKey,
  getPieceCells,
  getRotatedSize,
  lineCells,
  parseCellKey,
  rectBorderCells,
} from '../utils/holdGeometry';

interface HoldCanvasProps {
  blueprint: HoldBlueprint;
  tool: ToolMode;
  activePieceId: string | null;
  draggingCatalogPieceId: string | null;
  placementRotation: Rotation;
  selectedPieceUid: string | null;
  showLabels: boolean;
  showClaimBuffer: boolean;
  showCenterGuides: boolean;
  symmetryX: boolean;
  zoom: number;
  onSelectPieceUid: (uid: string | null) => void;
  onPlacePiece: (pieceId: string, x: number, z: number, rotation: Rotation) => void;
  onMovePiece: (uid: string, x: number, z: number) => void;
  onPaintWalls: (cells: Array<[number, number]>, mode: 'add' | 'remove') => void;
  onPaintRoads: (cells: Array<[number, number]>, mode: 'add' | 'remove') => void;
  onEraseAt: (x: number, z: number) => void;
  onRotatePlacement: () => void;
}

export const HoldCanvas: React.FC<HoldCanvasProps> = ({
  blueprint,
  tool,
  activePieceId,
  draggingCatalogPieceId,
  placementRotation,
  selectedPieceUid,
  showLabels,
  showClaimBuffer,
  showCenterGuides,
  symmetryX,
  zoom,
  onSelectPieceUid,
  onPlacePiece,
  onMovePiece,
  onPaintWalls,
  onPaintRoads,
  onEraseAt,
  onRotatePlacement,
}) => {
  const tierSpec = HOLD_TIERS[blueprint.tier];
  const gridSize = tierSpec.gridSize; // 18, 24, 32, 40 (8-block bays)
  const claimMargin = showClaimBuffer ? tierSpec.claimMarginCells : 0; // 2 bays = 1 chunk
  const totalCols = gridSize + claimMargin * 2;

  const culture = useMemo(
    () => CULTURES.find((c) => c.id === blueprint.culture) || CULTURES[0],
    [blueprint.culture],
  );

  // Crisp cell scaling for 18..40 bays
  const baseCellPx = gridSize <= 18 ? 30 : gridSize <= 24 ? 24 : gridSize <= 32 ? 19 : 16;
  const cellPx = Math.max(11, Math.round(baseCellPx * zoom));
  const boardPx = totalCols * cellPx;

  const boardRef = useRef<HTMLDivElement | null>(null);
  const [hoverCell, setHoverCell] = useState<[number, number] | null>(null);
  const [wallDragLast, setWallDragLast] = useState<[number, number] | null>(null);
  const [rectStart, setRectStart] = useState<[number, number] | null>(null);
  const [isPointerDown, setIsPointerDown] = useState(false);

  const [movingPiece, setMovingPiece] = useState<{
    uid: string;
    pieceId: string;
    rotation: Rotation;
    offsetX: number;
    offsetZ: number;
  } | null>(null);

  const wallSet = useMemo(() => new Set(blueprint.walls), [blueprint.walls]);
  const roadSet = useMemo(() => new Set(blueprint.roads), [blueprint.roads]);

  const wallConnectorSet = useMemo(() => {
    const s = new Set<string>(blueprint.walls);
    for (const p of blueprint.pieces) {
      const spec = CATALOG_BY_ID[p.pieceId];
      if (spec?.canReplaceWall) {
        for (const c of getPieceCells(p)) s.add(c);
      }
    }
    return s;
  }, [blueprint.walls, blueprint.pieces]);

  const getCellFromClient = (clientX: number, clientY: number): [number, number] | null => {
    const el = boardRef.current;
    if (!el) return null;
    const rect = el.getBoundingClientRect();
    const gx = Math.floor((clientX - rect.left) / cellPx) - claimMargin;
    const gz = Math.floor((clientY - rect.top) / cellPx) - claimMargin;
    if (gx < 0 || gz < 0 || gx >= gridSize || gz >= gridSize) return null;
    return [gx, gz];
  };

  const findPieceAt = (x: number, z: number): PlacedPiece | undefined => {
    const key = cellKey(x, z);
    for (let i = blueprint.pieces.length - 1; i >= 0; i--) {
      if (getPieceCells(blueprint.pieces[i]).includes(key)) {
        return blueprint.pieces[i];
      }
    }
    return undefined;
  };

  const handlePointerDown = (e: React.PointerEvent) => {
    if (e.button === 2) {
      e.preventDefault();
      onRotatePlacement();
      return;
    }
    if (e.button !== 0) return;

    const cell = getCellFromClient(e.clientX, e.clientY);
    if (!cell) {
      onSelectPieceUid(null);
      return;
    }
    const [cx, cz] = cell;
    setIsPointerDown(true);

    if (tool === 'select') {
      const hit = findPieceAt(cx, cz);
      if (hit) {
        onSelectPieceUid(hit.uid);
        setMovingPiece({
          uid: hit.uid,
          pieceId: hit.pieceId,
          rotation: hit.rotation,
          offsetX: cx - hit.x,
          offsetZ: cz - hit.z,
        });
      } else {
        onSelectPieceUid(null);
      }
      return;
    }

    if (tool === 'place' && activePieceId) {
      const spec = CATALOG_BY_ID[activePieceId];
      if (!spec) return;
      const { w, h } = getRotatedSize(spec, placementRotation);
      const px = cx - Math.floor(w / 2);
      const pz = cz - Math.floor(h / 2);
      const check = canPlacePiece(blueprint, activePieceId, px, pz, placementRotation);
      if (check.valid) {
        onPlacePiece(activePieceId, px, pz, placementRotation);
      }
      return;
    }

    if (tool === 'wall') {
      setWallDragLast([cx, cz]);
      onPaintWalls([[cx, cz]], 'add');
      return;
    }

    if (tool === 'wall-rect') {
      setRectStart([cx, cz]);
      return;
    }

    if (tool === 'road') {
      setWallDragLast([cx, cz]);
      onPaintRoads([[cx, cz]], 'add');
      return;
    }

    if (tool === 'erase') {
      onEraseAt(cx, cz);
    }
  };

  const handlePointerMove = (e: React.PointerEvent) => {
    const cell = getCellFromClient(e.clientX, e.clientY);
    setHoverCell(cell);
    if (!isPointerDown || !cell) return;
    const [cx, cz] = cell;

    if (tool === 'wall' && wallDragLast) {
      if (cx !== wallDragLast[0] || cz !== wallDragLast[1]) {
        onPaintWalls(lineCells(wallDragLast[0], wallDragLast[1], cx, cz), 'add');
        setWallDragLast([cx, cz]);
      }
      return;
    }

    if (tool === 'road' && wallDragLast) {
      if (cx !== wallDragLast[0] || cz !== wallDragLast[1]) {
        onPaintRoads(lineCells(wallDragLast[0], wallDragLast[1], cx, cz), 'add');
        setWallDragLast([cx, cz]);
      }
      return;
    }

    if (tool === 'erase') {
      onEraseAt(cx, cz);
    }
  };

  const handlePointerUp = (e: React.PointerEvent) => {
    const cell = getCellFromClient(e.clientX, e.clientY);

    if (movingPiece && cell) {
      const nx = cell[0] - movingPiece.offsetX;
      const nz = cell[1] - movingPiece.offsetZ;
      const check = canPlacePiece(
        blueprint,
        movingPiece.pieceId,
        nx,
        nz,
        movingPiece.rotation,
        movingPiece.uid,
      );
      if (check.valid) {
        onMovePiece(movingPiece.uid, nx, nz);
      }
    }

    if (tool === 'wall-rect' && rectStart && cell) {
      onPaintWalls(rectBorderCells(rectStart[0], rectStart[1], cell[0], cell[1]), 'add');
    }

    setMovingPiece(null);
    setRectStart(null);
    setWallDragLast(null);
    setIsPointerDown(false);
  };

  const handleDragOver = (e: React.DragEvent) => {
    e.preventDefault();
    e.dataTransfer.dropEffect = 'copy';
    const cell = getCellFromClient(e.clientX, e.clientY);
    setHoverCell(cell);
  };

  const handleDrop = (e: React.DragEvent) => {
    e.preventDefault();
    const pieceId = e.dataTransfer.getData('application/x-realmforge-piece') || draggingCatalogPieceId;
    const cell = getCellFromClient(e.clientX, e.clientY);
    if (!pieceId || !cell) return;
    const spec = CATALOG_BY_ID[pieceId];
    if (!spec) return;
    const { w, h } = getRotatedSize(spec, placementRotation);
    const px = cell[0] - Math.floor(w / 2);
    const pz = cell[1] - Math.floor(h / 2);
    const check = canPlacePiece(blueprint, pieceId, px, pz, placementRotation);
    if (check.valid) {
      onPlacePiece(pieceId, px, pz, placementRotation);
    }
    setHoverCell(null);
  };

  const ghostPreview = useMemo(() => {
    if (!hoverCell) return null;
    if (movingPiece) {
      const spec = CATALOG_BY_ID[movingPiece.pieceId];
      if (!spec) return null;
      const { w, h } = getRotatedSize(spec, movingPiece.rotation);
      const x = hoverCell[0] - movingPiece.offsetX;
      const z = hoverCell[1] - movingPiece.offsetZ;
      const check = canPlacePiece(blueprint, movingPiece.pieceId, x, z, movingPiece.rotation, movingPiece.uid);
      return { x, z, w, h, label: spec.shortLabel, valid: check.valid, isCenteredX: x * 2 + w === gridSize };
    }
    const pieceId = draggingCatalogPieceId || (tool === 'place' ? activePieceId : null);
    if (!pieceId) return null;
    const spec = CATALOG_BY_ID[pieceId];
    if (!spec) return null;
    const { w, h } = getRotatedSize(spec, placementRotation);
    const x = hoverCell[0] - Math.floor(w / 2);
    const z = hoverCell[1] - Math.floor(h / 2);
    const check = canPlacePiece(blueprint, pieceId, x, z, placementRotation);
    return { x, z, w, h, label: spec.shortLabel, valid: check.valid, isCenteredX: x * 2 + w === gridSize };
  }, [hoverCell, movingPiece, draggingCatalogPieceId, tool, activePieceId, placementRotation, blueprint, gridSize]);

  // Mirror ghost preview when Symmetry X is active while placing a piece off-center
  const mirrorGhost = useMemo(() => {
    if (!symmetryX || !ghostPreview || movingPiece) return null;
    const mx = gridSize - ghostPreview.x - ghostPreview.w;
    if (mx === ghostPreview.x) return null; // centered on axis
    const overlapsOriginal =
      mx < ghostPreview.x + ghostPreview.w && mx + ghostPreview.w > ghostPreview.x;
    if (overlapsOriginal) return null;
    return { ...ghostPreview, x: mx };
  }, [symmetryX, ghostPreview, movingPiece, gridSize]);

  const rectPreviewCells = useMemo(() => {
    if (tool !== 'wall-rect' || !rectStart || !hoverCell) return [];
    const base = rectBorderCells(rectStart[0], rectStart[1], hoverCell[0], hoverCell[1]);
    if (!symmetryX) return base;
    const seen = new Set(base.map(([x, z]) => cellKey(x, z)));
    const combined = [...base];
    for (const [x, z] of base) {
      const mx = gridSize - 1 - x;
      const mk = cellKey(mx, z);
      if (!seen.has(mk)) {
        seen.add(mk);
        combined.push([mx, z]);
      }
    }
    return combined;
  }, [tool, rectStart, hoverCell, symmetryX, gridSize]);

  const centerOffsetPx = (claimMargin + gridSize / 2) * cellPx;

  return (
    <div className="flex-1 min-w-0 min-h-0 overflow-auto bg-[#0D1217] flex items-center justify-center p-6 relative select-none">
      <div className="relative flex flex-col items-center">
        {/* North Compass & Scale Readout */}
        <div className="flex items-center justify-between w-full mb-2 px-1 text-[11px] font-mono text-[#8692A3] tabular-nums">
          <span>
            {tierSpec.name} · {gridSize}×{gridSize} bays ({CELL_BLOCKS}m/bay · {tierSpec.structureBlocks}m)
          </span>
          <span className="font-semibold text-[#C89B54]">N</span>
          <span>
            {hoverCell
              ? `Bay (${hoverCell[0]}, ${hoverCell[1]}) · ${hoverCell[0] * CELL_BLOCKS}m, ${hoverCell[1] * CELL_BLOCKS}m`
              : `Claim ${tierSpec.claimBlocks}×${tierSpec.claimBlocks}m`}
          </span>
        </div>

        {/* Drafting Board Surface */}
        <div
          ref={boardRef}
          style={{ width: boardPx, height: boardPx }}
          onPointerDown={handlePointerDown}
          onPointerMove={handlePointerMove}
          onPointerUp={handlePointerUp}
          onPointerLeave={() => {
            setHoverCell(null);
            if (!movingPiece) {
              setIsPointerDown(false);
              setWallDragLast(null);
            }
          }}
          onDragOver={handleDragOver}
          onDragLeave={() => setHoverCell(null)}
          onDrop={handleDrop}
          onContextMenu={(e) => {
            e.preventDefault();
            onRotatePlacement();
          }}
          className={`relative rounded-lg border border-[#293442] bg-[#121921] shadow-[0_18px_50px_rgba(0,0,0,0.45)] overflow-hidden ${
            tool === 'select'
              ? movingPiece
                ? 'cursor-grabbing'
                : 'cursor-default'
              : tool === 'erase'
                ? 'cursor-not-allowed'
                : 'cursor-crosshair'
          }`}
        >
          {/* Outer Claim Buffer Ring (1 chunk = 2 bays) */}
          {showClaimBuffer && (
            <div
              className="absolute inset-0 pointer-events-none"
              style={{
                backgroundImage:
                  'repeating-linear-gradient(135deg, rgba(200,155,84,0.035) 0px, rgba(200,155,84,0.035) 6px, transparent 6px, transparent 14px)',
              }}
            >
              <div className="absolute top-1 left-2 text-[10px] font-mono text-[#7C8694]">
                Claim Buffer (+16m)
              </div>
            </div>
          )}

          {/* Buildable Structure Footprint Interior: 8m sub-grid + 16m chunk major grid */}
          <div
            className="absolute bg-[#151D26] border-2 border-[#C89B54]/70 pointer-events-none"
            style={{
              left: claimMargin * cellPx,
              top: claimMargin * cellPx,
              width: gridSize * cellPx,
              height: gridSize * cellPx,
              backgroundImage: [
                `linear-gradient(to right, rgba(148,163,184,0.16) 1px, transparent 1px)`,
                `linear-gradient(to bottom, rgba(148,163,184,0.16) 1px, transparent 1px)`,
                `linear-gradient(to right, rgba(148,163,184,0.06) 1px, transparent 1px)`,
                `linear-gradient(to bottom, rgba(148,163,184,0.06) 1px, transparent 1px)`,
              ].join(', '),
              backgroundSize: `${cellPx * 2}px ${cellPx * 2}px, ${cellPx * 2}px ${cellPx * 2}px, ${cellPx}px ${cellPx}px, ${cellPx}px ${cellPx}px`,
            }}
          />

          {/* Center Axis Crosshair Guides (exact N-S & E-W symmetry axes) */}
          {showCenterGuides && (
            <>
              <div
                className="absolute top-0 bottom-0 pointer-events-none z-10 border-l border-dashed"
                style={{
                  left: centerOffsetPx,
                  borderColor: symmetryX ? 'rgba(224,180,102,0.75)' : 'rgba(200,155,84,0.38)',
                }}
              />
              <div
                className="absolute left-0 right-0 pointer-events-none z-10 border-t border-dashed"
                style={{
                  top: centerOffsetPx,
                  borderColor: 'rgba(200,155,84,0.32)',
                }}
              />
            </>
          )}

          {/* Road / Courtyard Paving Layer */}
          {Array.from(roadSet).map((key) => {
            const [x, z] = parseCellKey(key);
            if (x >= gridSize || z >= gridSize) return null;
            return (
              <div
                key={`rd-${key}`}
                className="absolute pointer-events-none"
                style={{
                  left: (x + claimMargin) * cellPx,
                  top: (z + claimMargin) * cellPx,
                  width: cellPx,
                  height: cellPx,
                  backgroundColor: '#293038',
                  boxShadow: 'inset 0 0 0 1px rgba(255,255,255,0.05)',
                }}
              />
            );
          })}

          {/* Auto-Connected Curtain Wall Layer */}
          {Array.from(wallSet).map((key) => {
            const [x, z] = parseCellKey(key);
            if (x >= gridSize || z >= gridSize) return null;
            const n = wallConnectorSet.has(cellKey(x, z - 1));
            const s = wallConnectorSet.has(cellKey(x, z + 1));
            const w = wallConnectorSet.has(cellKey(x - 1, z));
            const e = wallConnectorSet.has(cellKey(x + 1, z));
            const thick = Math.max(8, Math.round(cellPx * 0.68));
            const pad = Math.round((cellPx - thick) / 2);

            return (
              <div
                key={`wl-${key}`}
                className="absolute pointer-events-none"
                style={{
                  left: (x + claimMargin) * cellPx,
                  top: (z + claimMargin) * cellPx,
                  width: cellPx,
                  height: cellPx,
                }}
              >
                <div
                  style={{
                    position: 'absolute',
                    left: w ? 0 : pad,
                    right: e ? 0 : pad,
                    top: n ? 0 : pad,
                    bottom: s ? 0 : pad,
                    backgroundColor: culture.wallFill,
                    borderTop: n ? 'none' : `2px solid ${culture.wallStroke}`,
                    borderBottom: s ? 'none' : `2px solid ${culture.wallStroke}`,
                    borderLeft: w ? 'none' : `2px solid ${culture.wallStroke}`,
                    borderRight: e ? 'none' : `2px solid ${culture.wallStroke}`,
                  }}
                />
              </div>
            );
          })}

          {/* Wall Rectangle Live Preview */}
          {rectPreviewCells.map(([rx, rz]) => (
            <div
              key={`rp-${rx},${rz}`}
              className="absolute pointer-events-none bg-[#C89B54]/35 border border-[#C89B54]"
              style={{
                left: (rx + claimMargin) * cellPx + 1,
                top: (rz + claimMargin) * cellPx + 1,
                width: cellPx - 2,
                height: cellPx - 2,
              }}
            />
          ))}

          {/* Placed Structures, Towers, Gates, Keeps, Infra & Features (ALL LABELED) */}
          {blueprint.pieces.map((piece) => {
            const spec = CATALOG_BY_ID[piece.pieceId];
            if (!spec) return null;
            const { w, h } = getRotatedSize(spec, piece.rotation);
            const isSelected = piece.uid === selectedPieceUid;
            const isBeingMoved = movingPiece?.uid === piece.uid;
            const label = piece.customLabel?.trim() || spec.shortLabel;
            const pxW = w * cellPx;
            const pxH = h * cellPx;
            const tiny = pxW < 34 || pxH < 28;
            const compact = pxW < 62 || pxH < 44;

            return (
              <div
                key={piece.uid}
                style={{
                  left: (piece.x + claimMargin) * cellPx + 1,
                  top: (piece.z + claimMargin) * cellPx + 1,
                  width: pxW - 2,
                  height: pxH - 2,
                  backgroundColor: spec.colorFill,
                  borderColor: isSelected ? '#F0C678' : spec.colorBorder,
                  opacity: isBeingMoved ? 0.35 : 1,
                }}
                className={`absolute rounded-[3px] border-2 flex flex-col items-center justify-center overflow-hidden pointer-events-none transition-opacity ${
                  isSelected ? 'ring-2 ring-[#F0C678]/65 z-20' : 'z-10'
                }`}
              >
                {spec.pattern === 'freebuild' && (
                  <div
                    className="absolute inset-0 opacity-35"
                    style={{
                      backgroundImage:
                        'repeating-linear-gradient(45deg, transparent 0px, transparent 6px, rgba(82,168,139,0.5) 6px, rgba(82,168,139,0.5) 8px)',
                    }}
                  />
                )}
                {spec.pattern === 'keep' && (
                  <div
                    className="absolute inset-1.5 border border-dashed rounded-[2px] opacity-45"
                    style={{ borderColor: spec.colorBorder }}
                  />
                )}
                {spec.pattern === 'tower' && (
                  <>
                    <div className="absolute top-0.5 left-0.5 w-1.5 h-1.5 bg-white/30 rounded-[1px]" />
                    <div className="absolute top-0.5 right-0.5 w-1.5 h-1.5 bg-white/30 rounded-[1px]" />
                    <div className="absolute bottom-0.5 left-0.5 w-1.5 h-1.5 bg-white/30 rounded-[1px]" />
                    <div className="absolute bottom-0.5 right-0.5 w-1.5 h-1.5 bg-white/30 rounded-[1px]" />
                  </>
                )}
                {spec.pattern === 'gate' && (
                  <div
                    className="absolute inset-y-0 left-1/2 -translate-x-1/2 w-1/3 border-x border-[#F0C678]/55 bg-black/30"
                    style={{
                      transform:
                        piece.rotation === 90 || piece.rotation === 270
                          ? 'translateX(-50%) rotate(90deg)'
                          : 'translateX(-50%)',
                    }}
                  />
                )}
                {spec.pattern === 'garden' && (
                  <div
                    className="absolute inset-1 rounded-[2px] opacity-25"
                    style={{
                      backgroundImage:
                        'radial-gradient(circle, rgba(160,235,178,0.85) 1.5px, transparent 1.5px)',
                      backgroundSize: '10px 10px',
                    }}
                  />
                )}
                {spec.pattern === 'water' && (
                  <div className="absolute inset-1.5 rounded-full border border-[#8CD9F7]/45 bg-[#61B0D1]/20" />
                )}

                {showLabels && (
                  <div className="relative z-10 px-1 text-center leading-tight max-w-full">
                    <div
                      style={{ color: spec.colorText }}
                      className={`font-semibold truncate drop-shadow-[0_1px_2px_rgba(0,0,0,0.9)] ${
                        tiny ? 'text-[8px]' : compact ? 'text-[10px]' : 'text-[11px]'
                      }`}
                    >
                      {tiny ? label.slice(0, 3) : label}
                    </div>
                    {!compact && (
                      <div className="font-mono text-[9px] text-white/75 tabular-nums mt-0.5">
                        {w * CELL_BLOCKS}×{h * CELL_BLOCKS}m
                      </div>
                    )}
                  </div>
                )}
              </div>
            );
          })}

          {/* Primary Placement / Move Ghost */}
          {ghostPreview && (
            <div
              style={{
                left: (ghostPreview.x + claimMargin) * cellPx + 1,
                top: (ghostPreview.z + claimMargin) * cellPx + 1,
                width: ghostPreview.w * cellPx - 2,
                height: ghostPreview.h * cellPx - 2,
              }}
              className={`absolute z-30 rounded-[3px] border-2 border-dashed flex flex-col items-center justify-center pointer-events-none ${
                ghostPreview.valid
                  ? ghostPreview.isCenteredX
                    ? 'bg-[#C89B54]/30 border-[#F0C678] text-[#FFF8EB]'
                    : 'bg-[#38A169]/30 border-[#68D391] text-[#E6FFFA]'
                  : 'bg-[#E53E3E]/30 border-[#FC8181] text-[#FFF5F5]'
              }`}
            >
              <span className="text-[10px] font-semibold px-1 text-center truncate drop-shadow">
                {ghostPreview.label}
              </span>
              {ghostPreview.isCenteredX && ghostPreview.valid && (
                <span className="text-[8px] font-mono text-[#FCE8B8]">CENTERED</span>
              )}
            </div>
          )}

          {/* Symmetry Mirrored Ghost */}
          {mirrorGhost && (
            <div
              style={{
                left: (mirrorGhost.x + claimMargin) * cellPx + 1,
                top: (mirrorGhost.z + claimMargin) * cellPx + 1,
                width: mirrorGhost.w * cellPx - 2,
                height: mirrorGhost.h * cellPx - 2,
              }}
              className="absolute z-25 rounded-[3px] border-2 border-dashed border-[#C89B54]/80 bg-[#C89B54]/20 flex items-center justify-center pointer-events-none"
            >
              <span className="text-[9px] font-semibold text-[#F6E4BE] px-1 truncate">
                {mirrorGhost.label}
              </span>
            </div>
          )}
        </div>

        {/* South Compass & Active Mode Footer */}
        <div className="flex items-center justify-between w-full mt-2 px-1 text-[11px] text-[#7F8B9C]">
          <span>
            Culture: <strong className="text-[#D4CFC3] font-medium">{culture.name}</strong> · Major grid = 1 chunk (16m) · Sub-grid = 8m bay
          </span>
          <span className="font-mono text-[#7F8B9C]">S</span>
        </div>
      </div>
    </div>
  );
};
