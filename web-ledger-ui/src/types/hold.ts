export type HoldTierId = 1 | 2 | 3 | 4;

export type PieceCategory = 'defenses' | 'keeps' | 'infrastructure' | 'features';

export type Rotation = 0 | 90 | 180 | 270;

export type ToolMode = 'select' | 'place' | 'wall' | 'wall-rect' | 'road' | 'erase';

export type AppView = 'layout' | 'presets' | 'json' | 'spec';

/** Each drafting cell equals 8×8 Minecraft blocks (half a chunk). */
export const CELL_BLOCKS = 8;

export interface HoldTierSpec {
  tier: HoldTierId;
  name: string;
  structureChunks: number; // 9, 12, 16, 20
  claimChunks: number; // 11, 14, 18, 22
  gridSize: number; // 18, 24, 32, 40 (half-chunk 8-block bays)
  claimMarginCells: number; // 2 cells = 1 chunk buffer on each side
  structureBlocks: number;
  claimBlocks: number;
  defaultSlots: number;
}

export interface CultureSpec {
  id: string;
  name: string;
  motif: string;
  wallFill: string;
  wallStroke: string;
  roofTint: string;
  accent: string;
}

export interface CatalogPiece {
  id: string;
  name: string;
  shortLabel: string;
  category: PieceCategory;
  width: number; // in 8-block bays
  height: number; // in 8-block bays
  rotatable: boolean;
  canReplaceWall: boolean;
  colorFill: string;
  colorBorder: string;
  colorText: string;
  infraCategory?: string;
  charters?: string[];
  description: string;
  pattern?: 'keep' | 'tower' | 'gate' | 'garden' | 'water' | 'freebuild' | 'building' | 'barracks' | 'market';
}

export interface PlacedPiece {
  uid: string;
  pieceId: string;
  x: number; // 0-indexed bay inside structure footprint
  z: number; // 0-indexed bay inside structure footprint
  rotation: Rotation;
  customLabel?: string;
  charter?: string;
}

export interface HoldBlueprint {
  version: 2;
  cellSizeBlocks: number; // 8 blocks per grid cell
  holdName: string;
  isCapital: boolean;
  tier: HoldTierId;
  culture: string;
  /** Wall cells stored as "x,z" bay coordinates inside the structure footprint */
  walls: string[];
  /** Road / courtyard paving cells stored as "x,z" */
  roads: string[];
  /** Placed architectural structures, towers, gates, keeps, infra, features */
  pieces: PlacedPiece[];
}

export interface HoldPreset {
  id: string;
  name: string;
  tier: HoldTierId;
  culture: string;
  summary: string;
  build: () => HoldBlueprint;
}
