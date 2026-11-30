import { CATALOG_BY_ID, HOLD_TIERS } from '../data/holdCatalog';
import { CELL_BLOCKS, type CatalogPiece, type HoldBlueprint, type PlacedPiece, type Rotation } from '../types/hold';

export function cellKey(x: number, z: number): string {
  return `${x},${z}`;
}

export function parseCellKey(key: string): [number, number] {
  const [x, z] = key.split(',').map(Number);
  return [x, z];
}

export function getRotatedSize(piece: CatalogPiece, rotation: Rotation): { w: number; h: number } {
  if (piece.rotatable && (rotation === 90 || rotation === 270)) {
    return { w: piece.height, h: piece.width };
  }
  return { w: piece.width, h: piece.height };
}

export function getPieceCells(piece: PlacedPiece): string[] {
  const spec = CATALOG_BY_ID[piece.pieceId];
  if (!spec) return [];
  const { w, h } = getRotatedSize(spec, piece.rotation);
  const cells: string[] = [];
  for (let dz = 0; dz < h; dz++) {
    for (let dx = 0; dx < w; dx++) {
      cells.push(cellKey(piece.x + dx, piece.z + dz));
    }
  }
  return cells;
}

export function canPlacePiece(
  blueprint: HoldBlueprint,
  pieceId: string,
  x: number,
  z: number,
  rotation: Rotation,
  ignoreUid?: string,
): { valid: boolean; reason?: string } {
  const spec = CATALOG_BY_ID[pieceId];
  if (!spec) return { valid: false, reason: 'Unknown building piece' };
  const gridSize = HOLD_TIERS[blueprint.tier].gridSize;
  const { w, h } = getRotatedSize(spec, rotation);

  if (x < 0 || z < 0 || x + w > gridSize || z + h > gridSize) {
    return { valid: false, reason: 'Outside buildable structure border' };
  }

  const targetCells = new Set<string>();
  for (let dz = 0; dz < h; dz++) {
    for (let dx = 0; dx < w; dx++) {
      targetCells.add(cellKey(x + dx, z + dz));
    }
  }

  for (const existing of blueprint.pieces) {
    if (existing.uid === ignoreUid) continue;
    for (const c of getPieceCells(existing)) {
      if (targetCells.has(c)) {
        const otherSpec = CATALOG_BY_ID[existing.pieceId];
        return {
          valid: false,
          reason: `Overlaps ${existing.customLabel || otherSpec?.name || 'another structure'}`,
        };
      }
    }
  }

  if (!spec.canReplaceWall) {
    const wallSet = new Set(blueprint.walls);
    for (const c of targetCells) {
      if (wallSet.has(c)) {
        return { valid: false, reason: 'Blocked by curtain wall' };
      }
    }
  }

  return { valid: true };
}

export function lineCells(x0: number, z0: number, x1: number, z1: number): Array<[number, number]> {
  const cells: Array<[number, number]> = [];
  let x = x0;
  let z = z0;
  const dx = Math.abs(x1 - x0);
  const dz = Math.abs(z1 - z0);
  const sx = x0 < x1 ? 1 : -1;
  const sz = z0 < z1 ? 1 : -1;
  let err = dx - dz;
  while (true) {
    cells.push([x, z]);
    if (x === x1 && z === z1) break;
    const e2 = 2 * err;
    if (e2 > -dz) {
      err -= dz;
      x += sx;
      if (e2 < dx) {
        cells.push([x, z]);
      }
    }
    if (e2 < dx) {
      err += dx;
      z += sz;
    }
  }
  return cells;
}

export function rectBorderCells(x0: number, z0: number, x1: number, z1: number): Array<[number, number]> {
  const minX = Math.min(x0, x1);
  const maxX = Math.max(x0, x1);
  const minZ = Math.min(z0, z1);
  const maxZ = Math.max(z0, z1);
  const cells: Array<[number, number]> = [];
  for (let x = minX; x <= maxX; x++) {
    cells.push([x, minZ]);
    if (maxZ !== minZ) cells.push([x, maxZ]);
  }
  for (let z = minZ + 1; z < maxZ; z++) {
    cells.push([minX, z]);
    if (maxX !== minX) cells.push([maxX, z]);
  }
  return cells;
}

export function mirrorBlueprintHorizontal(blueprint: HoldBlueprint): HoldBlueprint {
  const size = HOLD_TIERS[blueprint.tier].gridSize;
  const walls = blueprint.walls.map((k) => {
    const [x, z] = parseCellKey(k);
    return cellKey(size - 1 - x, z);
  });
  const roads = blueprint.roads.map((k) => {
    const [x, z] = parseCellKey(k);
    return cellKey(size - 1 - x, z);
  });
  const pieces = blueprint.pieces.map((p) => {
    const spec = CATALOG_BY_ID[p.pieceId];
    if (!spec) return p;
    const { w } = getRotatedSize(spec, p.rotation);
    return {
      ...p,
      x: size - p.x - w,
    };
  });
  return { ...blueprint, walls, roads, pieces };
}

export interface HoldAnalysis {
  wallCount: number;
  roadCount: number;
  towerCount: number;
  gateCount: number;
  keepCount: number;
  infraCount: number;
  featureCount: number;
  freebuildBays: number;
  occupiedBays: number;
  totalBays: number;
  hasEnclosedPerimeter: boolean;
  notes: Array<{ level: 'ok' | 'warn'; text: string }>;
}

export function analyzeBlueprint(blueprint: HoldBlueprint): HoldAnalysis {
  const size = HOLD_TIERS[blueprint.tier].gridSize;
  const totalBays = size * size;
  const wallSet = new Set(blueprint.walls);
  const defenseBarrier = new Set<string>(blueprint.walls);

  let towerCount = 0;
  let gateCount = 0;
  let keepCount = 0;
  let infraCount = 0;
  let featureCount = 0;
  let freebuildBays = 0;

  const occupied = new Set<string>(blueprint.walls);

  for (const p of blueprint.pieces) {
    const spec = CATALOG_BY_ID[p.pieceId];
    if (!spec) continue;
    const cells = getPieceCells(p);
    for (const c of cells) occupied.add(c);
    if (spec.canReplaceWall) {
      for (const c of cells) defenseBarrier.add(c);
    }
    if (spec.pattern === 'tower') towerCount++;
    else if (spec.pattern === 'gate') gateCount++;
    else if (spec.pattern === 'keep') keepCount++;
    else if (spec.pattern === 'freebuild') freebuildBays += cells.length;
    else if (spec.category === 'infrastructure') infraCount++;
    else featureCount++;
  }

  const outside = new Set<string>();
  const queue: Array<[number, number]> = [];
  for (let i = 0; i < size; i++) {
    for (const [x, z] of [
      [i, 0],
      [i, size - 1],
      [0, i],
      [size - 1, i],
    ] as Array<[number, number]>) {
      const k = cellKey(x, z);
      if (!defenseBarrier.has(k) && !outside.has(k)) {
        outside.add(k);
        queue.push([x, z]);
      }
    }
  }
  while (queue.length > 0) {
    const [cx, cz] = queue.shift()!;
    for (const [dx, dz] of [
      [1, 0],
      [-1, 0],
      [0, 1],
      [0, -1],
    ]) {
      const nx = cx + dx;
      const nz = cz + dz;
      if (nx < 0 || nz < 0 || nx >= size || nz >= size) continue;
      const nk = cellKey(nx, nz);
      if (!defenseBarrier.has(nk) && !outside.has(nk)) {
        outside.add(nk);
        queue.push([nx, nz]);
      }
    }
  }
  let enclosedCells = 0;
  for (let z = 0; z < size; z++) {
    for (let x = 0; x < size; x++) {
      const k = cellKey(x, z);
      if (!defenseBarrier.has(k) && !outside.has(k)) enclosedCells++;
    }
  }
  const hasEnclosedPerimeter = enclosedCells >= 8;

  const notes: Array<{ level: 'ok' | 'warn'; text: string }> = [];
  if (hasEnclosedPerimeter) {
    const sqBlocks = enclosedCells * CELL_BLOCKS * CELL_BLOCKS;
    notes.push({
      level: 'ok',
      text: `Enclosed courtyard detected (${enclosedCells} bays · ${sqBlocks.toLocaleString()} sq blocks).`,
    });
  } else if (wallSet.size > 0) {
    notes.push({
      level: 'warn',
      text: 'Perimeter wall is open; close gaps or add a gatehouse to enclose the courtyard.',
    });
  } else {
    notes.push({ level: 'ok', text: 'Open sanctuary layout (no curtain walls placed).' });
  }

  if (hasEnclosedPerimeter && gateCount === 0) {
    notes.push({ level: 'warn', text: 'Enclosed courtyard has no gatehouse or postern gate.' });
  }
  if (keepCount === 0) {
    notes.push({ level: 'warn', text: 'No central keep placed — acts as a Freebuild / courtyard hold.' });
  }
  if (infraCount > HOLD_TIERS[blueprint.tier].defaultSlots) {
    notes.push({
      level: 'warn',
      text: `${infraCount} infrastructure buildings placed (Tier ${blueprint.tier} default limit is ${HOLD_TIERS[blueprint.tier].defaultSlots}).`,
    });
  }

  return {
    wallCount: wallSet.size,
    roadCount: blueprint.roads.length,
    towerCount,
    gateCount,
    keepCount,
    infraCount,
    featureCount,
    freebuildBays,
    occupiedBays: occupied.size,
    totalBays,
    hasEnclosedPerimeter,
    notes,
  };
}
