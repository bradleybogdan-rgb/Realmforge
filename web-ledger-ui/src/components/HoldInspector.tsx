import React from 'react';
import { Copy, RotateCw, Trash2 } from 'lucide-react';
import { CATALOG_BY_ID, HOLD_TIERS } from '../data/holdCatalog';
import { CELL_BLOCKS, type HoldBlueprint, type PlacedPiece } from '../types/hold';
import { analyzeBlueprint, getRotatedSize } from '../utils/holdGeometry';

interface HoldInspectorProps {
  blueprint: HoldBlueprint;
  selectedPiece: PlacedPiece | null;
  onUpdateHoldMeta: (patch: Partial<Pick<HoldBlueprint, 'holdName' | 'isCapital'>>) => void;
  onUpdatePiece: (uid: string, patch: Partial<PlacedPiece>) => void;
  onRotateSelected: () => void;
  onDuplicateSelected: () => void;
  onDeleteSelected: () => void;
}

export const HoldInspector: React.FC<HoldInspectorProps> = ({
  blueprint,
  selectedPiece,
  onUpdateHoldMeta,
  onUpdatePiece,
  onRotateSelected,
  onDuplicateSelected,
  onDeleteSelected,
}) => {
  const tierSpec = HOLD_TIERS[blueprint.tier];
  const analysis = analyzeBlueprint(blueprint);
  const selectedSpec = selectedPiece ? CATALOG_BY_ID[selectedPiece.pieceId] : null;
  const selectedSize =
    selectedPiece && selectedSpec ? getRotatedSize(selectedSpec, selectedPiece.rotation) : null;

  return (
    <aside className="w-[276px] shrink-0 bg-[#141A21] border-l border-[#252E3A] flex flex-col min-h-0 overflow-y-auto">
      {/* Hold Identity */}
      <div className="p-4 border-b border-[#252E3A] space-y-3">
        <h2 className="text-xs font-semibold text-[#A4AEBA]">Hold Properties</h2>
        <div>
          <label htmlFor="hold-name-input" className="block text-[11px] text-[#8590A0] mb-1">
            Hold Name
          </label>
          <input
            id="hold-name-input"
            type="text"
            value={blueprint.holdName}
            onChange={(e) => onUpdateHoldMeta({ holdName: e.target.value })}
            className="w-full bg-[#0F1419] border border-[#27313E] rounded-md px-2.5 py-1.5 text-xs text-[#EAE5DA] focus:outline-none focus:border-[#C89B54]"
          />
        </div>
        <label className="flex items-center justify-between gap-2 text-xs text-[#CFD6DF] cursor-pointer">
          <span>Capital Hold</span>
          <input
            type="checkbox"
            checked={blueprint.isCapital}
            onChange={(e) => onUpdateHoldMeta({ isCapital: e.target.checked })}
            className="accent-[#C89B54] w-4 h-4 rounded"
          />
        </label>
      </div>

      {/* Selected Piece Inspector */}
      <div className="p-4 border-b border-[#252E3A]">
        <h2 className="text-xs font-semibold text-[#A4AEBA] mb-2.5">Selected Shape</h2>
        {selectedPiece && selectedSpec && selectedSize ? (
          <div className="space-y-3">
            <div>
              <div className="text-sm font-semibold text-[#F4ECE0]">{selectedSpec.name}</div>
              <div className="text-[11px] text-[#8590A0] mt-0.5 leading-relaxed">
                {selectedSpec.description}
              </div>
            </div>

            <div className="grid grid-cols-2 gap-x-3 gap-y-1.5 text-xs pt-1 border-t border-[#222B36]">
              <span className="text-[#8590A0]">Dimensions</span>
              <span className="text-right font-mono tabular-nums text-[#E2DDD2]">
                {selectedSize.w * CELL_BLOCKS}×{selectedSize.h * CELL_BLOCKS}m ({selectedSize.w}×{selectedSize.h})
              </span>
              <span className="text-[#8590A0]">Bay Position</span>
              <span className="text-right font-mono tabular-nums text-[#E2DDD2]">
                ({selectedPiece.x}, {selectedPiece.z})
              </span>
              <span className="text-[#8590A0]">Alignment</span>
              <span className="text-right font-mono tabular-nums text-[#E2DDD2]">
                {selectedPiece.x * 2 + selectedSize.w === tierSpec.gridSize ? 'Centered N–S' : 'Offset'}
              </span>
              <span className="text-[#8590A0]">Facing</span>
              <span className="text-right font-mono tabular-nums text-[#E2DDD2]">
                {selectedPiece.rotation === 0
                  ? 'South'
                  : selectedPiece.rotation === 90
                    ? 'West'
                    : selectedPiece.rotation === 180
                      ? 'North'
                      : 'East'}
              </span>
            </div>

            <div>
              <label htmlFor="piece-label-input" className="block text-[11px] text-[#8590A0] mb-1">
                Custom Map Label
              </label>
              <input
                id="piece-label-input"
                type="text"
                value={selectedPiece.customLabel || ''}
                placeholder={selectedSpec.shortLabel}
                onChange={(e) => onUpdatePiece(selectedPiece.uid, { customLabel: e.target.value })}
                className="w-full bg-[#0F1419] border border-[#27313E] rounded-md px-2.5 py-1.5 text-xs text-[#EAE5DA] placeholder:text-[#5F6A78] focus:outline-none focus:border-[#C89B54]"
              />
            </div>

            {selectedSpec.charters && selectedSpec.charters.length > 0 && (
              <div>
                <label htmlFor="piece-charter-select" className="block text-[11px] text-[#8590A0] mb-1">
                  Infrastructure Charter
                </label>
                <select
                  id="piece-charter-select"
                  value={selectedPiece.charter || ''}
                  onChange={(e) => onUpdatePiece(selectedPiece.uid, { charter: e.target.value })}
                  className="w-full bg-[#0F1419] border border-[#27313E] rounded-md px-2.5 py-1.5 text-xs text-[#EAE5DA] focus:outline-none focus:border-[#C89B54]"
                >
                  <option value="">Tier I Base ({selectedSpec.shortLabel})</option>
                  {selectedSpec.charters.map((ch) => (
                    <option key={ch} value={ch}>
                      {ch}
                    </option>
                  ))}
                </select>
              </div>
            )}

            <div className="flex items-center gap-1.5 pt-1">
              <button
                type="button"
                onClick={onRotateSelected}
                disabled={!selectedSpec.rotatable}
                className="flex-1 flex items-center justify-center gap-1.5 py-1.5 px-2 text-xs font-medium rounded-md border border-[#2A3544] bg-[#1A222C] text-[#D7DEE8] hover:border-[#C89B54] disabled:opacity-40 disabled:cursor-not-allowed transition-colors whitespace-nowrap"
              >
                <RotateCw className="w-3.5 h-3.5" />
                Rotate
              </button>
              <button
                type="button"
                onClick={onDuplicateSelected}
                className="flex items-center justify-center gap-1.5 py-1.5 px-2.5 text-xs font-medium rounded-md border border-[#2A3544] bg-[#1A222C] text-[#D7DEE8] hover:border-[#495A70] transition-colors whitespace-nowrap"
                title="Duplicate structure"
              >
                <Copy className="w-3.5 h-3.5" />
              </button>
              <button
                type="button"
                onClick={onDeleteSelected}
                className="flex items-center justify-center gap-1.5 py-1.5 px-2.5 text-xs font-medium rounded-md border border-[#4D2A2E] bg-[#2B191B] text-[#F2B8BD] hover:border-[#A84A54] transition-colors whitespace-nowrap"
                title="Remove structure"
              >
                <Trash2 className="w-3.5 h-3.5" />
              </button>
            </div>
            <p className="text-[11px] text-[#788392]">
              Tip: Use arrow keys to nudge 8 blocks at a time.
            </p>
          </div>
        ) : (
          <p className="text-xs text-[#7D8898] leading-relaxed">
            Click any structure on the board in Select mode to drag, nudge with arrow keys, relabel,
            or rotate.
          </p>
        )}
      </div>

      {/* Hold Composition Summary */}
      <div className="p-4 border-b border-[#252E3A] space-y-2">
        <h2 className="text-xs font-semibold text-[#A4AEBA]">Layout Composition</h2>
        <dl className="divide-y divide-[#202833] text-xs">
          <div className="flex justify-between py-1.5">
            <dt className="text-[#8792A2]">Structure Area</dt>
            <dd className="font-mono tabular-nums text-[#E5E0D5]">
              {tierSpec.structureBlocks}×{tierSpec.structureBlocks}m
            </dd>
          </div>
          <div className="flex justify-between py-1.5">
            <dt className="text-[#8792A2]">Grid Resolution</dt>
            <dd className="font-mono tabular-nums text-[#E5E0D5]">
              {tierSpec.gridSize}×{tierSpec.gridSize} ({CELL_BLOCKS}m bays)
            </dd>
          </div>
          <div className="flex justify-between py-1.5">
            <dt className="text-[#8792A2]">Wall Bays</dt>
            <dd className="font-mono tabular-nums text-[#E5E0D5]">{analysis.wallCount}</dd>
          </div>
          <div className="flex justify-between py-1.5">
            <dt className="text-[#8792A2]">Towers & Gatehouses</dt>
            <dd className="font-mono tabular-nums text-[#E5E0D5]">
              {analysis.towerCount} / {analysis.gateCount}
            </dd>
          </div>
          <div className="flex justify-between py-1.5">
            <dt className="text-[#8792A2]">Keeps & Infrastructure</dt>
            <dd className="font-mono tabular-nums text-[#E5E0D5]">
              {analysis.keepCount} / {analysis.infraCount}
            </dd>
          </div>
          <div className="flex justify-between py-1.5">
            <dt className="text-[#8792A2]">Courtyard Features</dt>
            <dd className="font-mono tabular-nums text-[#E5E0D5]">{analysis.featureCount}</dd>
          </div>
          <div className="flex justify-between py-1.5">
            <dt className="text-[#8792A2]">Reserved Freebuild</dt>
            <dd className="font-mono tabular-nums text-[#7ED4B4]">{analysis.freebuildBays} bays</dd>
          </div>
          <div className="flex justify-between py-1.5">
            <dt className="text-[#8792A2]">Space Used</dt>
            <dd className="font-mono tabular-nums text-[#E5E0D5]">
              {analysis.occupiedBays} / {analysis.totalBays}
            </dd>
          </div>
        </dl>
      </div>

      {/* Structural Checks */}
      <div className="p-4 space-y-2">
        <h2 className="text-xs font-semibold text-[#A4AEBA]">Layout Checks</h2>
        <ul className="space-y-1.5">
          {analysis.notes.map((note, idx) => (
            <li
              key={idx}
              className={`text-xs leading-relaxed ${
                note.level === 'warn' ? 'text-[#E3B568]' : 'text-[#89BA9E]'
              }`}
            >
              {note.level === 'warn' ? 'Notice: ' : 'Ready: '}
              {note.text}
            </li>
          ))}
        </ul>
      </div>
    </aside>
  );
};

