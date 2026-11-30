import React, { useMemo, useState } from 'react';
import {
  BrickWall,
  Eraser,
  MousePointer2,
  Route,
  Search,
  SquareDashed,
} from 'lucide-react';
import { CATALOG_PIECES } from '../data/holdCatalog';
import { CELL_BLOCKS, type CatalogPiece, type PieceCategory, type ToolMode } from '../types/hold';

interface PiecePaletteProps {
  tool: ToolMode;
  activePieceId: string | null;
  onSelectTool: (tool: ToolMode) => void;
  onSelectPiece: (pieceId: string) => void;
  onDragStartPiece: (pieceId: string) => void;
  onDragEndPiece: () => void;
}

const CATEGORIES: Array<{ id: 'all' | PieceCategory; label: string }> = [
  { id: 'all', label: 'All' },
  { id: 'defenses', label: 'Defenses' },
  { id: 'keeps', label: 'Keeps' },
  { id: 'infrastructure', label: 'Infra' },
  { id: 'features', label: 'Features' },
];

const TOOLS: Array<{
  id: ToolMode;
  label: string;
  shortcut: string;
  icon: React.ComponentType<{ className?: string }>;
}> = [
  { id: 'select', label: 'Select', shortcut: 'V', icon: MousePointer2 },
  { id: 'wall', label: 'Draw Wall', shortcut: 'W', icon: BrickWall },
  { id: 'wall-rect', label: 'Wall Ring', shortcut: 'B', icon: SquareDashed },
  { id: 'road', label: 'Road', shortcut: 'P', icon: Route },
  { id: 'erase', label: 'Erase', shortcut: 'E', icon: Eraser },
];

export const PiecePalette: React.FC<PiecePaletteProps> = ({
  tool,
  activePieceId,
  onSelectTool,
  onSelectPiece,
  onDragStartPiece,
  onDragEndPiece,
}) => {
  const [category, setCategory] = useState<'all' | PieceCategory>('all');
  const [query, setQuery] = useState('');

  const filtered = useMemo(() => {
    const q = query.trim().toLowerCase();
    return CATALOG_PIECES.filter((item) => {
      if (category !== 'all' && item.category !== category) return false;
      if (!q) return true;
      return (
        item.name.toLowerCase().includes(q) ||
        item.shortLabel.toLowerCase().includes(q) ||
        item.description.toLowerCase().includes(q)
      );
    });
  }, [category, query]);

  const handleDragStart = (e: React.DragEvent, piece: CatalogPiece) => {
    e.dataTransfer.setData('application/x-realmforge-piece', piece.id);
    e.dataTransfer.effectAllowed = 'copy';
    onDragStartPiece(piece.id);
  };

  return (
    <aside className="w-[280px] shrink-0 bg-[#141A21] border-r border-[#252E3A] flex flex-col min-h-0">
      {/* Drawing Tools */}
      <div className="p-4 border-b border-[#252E3A]">
        <div className="flex items-center justify-between mb-2.5">
          <h2 className="text-xs font-semibold text-[#A4AEBA]">Drafting Tools</h2>
          <span className="text-[11px] text-[#788392] font-mono tabular-nums">R to rotate</span>
        </div>
        <div className="grid grid-cols-2 gap-1.5">
          {TOOLS.map((item) => {
            const Icon = item.icon;
            const active = tool === item.id;
            return (
              <button
                key={item.id}
                type="button"
                onClick={() => onSelectTool(item.id)}
                className={`flex items-center justify-between gap-2 px-3 py-2 text-xs font-medium rounded-md border transition-colors whitespace-nowrap ${
                  active
                    ? 'bg-[#C89B54]/15 border-[#C89B54] text-[#F7E8CC]'
                    : 'bg-[#1A222C] border-[#27313E] text-[#C6CED8] hover:border-[#3D4B5E] hover:text-white'
                }`}
              >
                <span className="flex items-center gap-2 min-w-0">
                  <Icon className="w-3.5 h-3.5 shrink-0" />
                  <span className="truncate">{item.label}</span>
                </span>
                <span className="font-mono text-[10px] text-[#838E9E]">{item.shortcut}</span>
              </button>
            );
          })}
        </div>
      </div>

      {/* Building & Feature Catalog */}
      <div className="p-4 pb-2.5 border-b border-[#252E3A] space-y-2.5">
        <div className="flex items-center justify-between">
          <h2 className="text-xs font-semibold text-[#A4AEBA]">Structures & Features</h2>
          <span className="text-[11px] text-[#788392] tabular-nums">{filtered.length} shapes</span>
        </div>

        <div className="relative">
          <Search className="w-3.5 h-3.5 text-[#788392] absolute left-3 top-1/2 -translate-y-1/2 pointer-events-none" />
          <input
            type="text"
            value={query}
            onChange={(e) => setQuery(e.target.value)}
            placeholder="Search buildings, towers, gardens..."
            aria-label="Search building catalog"
            className="w-full bg-[#0F1419] border border-[#27313E] rounded-md pl-8 pr-3 py-1.5 text-xs text-[#EAE5DA] placeholder:text-[#667180] focus:outline-none focus:border-[#C89B54]"
          />
        </div>

        <div className="flex items-center gap-1 p-0.5 bg-[#0F1419] rounded-md border border-[#232C38]">
          {CATEGORIES.map((cat) => {
            const active = category === cat.id;
            return (
              <button
                key={cat.id}
                type="button"
                onClick={() => setCategory(cat.id)}
                className={`flex-1 py-1 text-[11px] font-medium rounded transition-colors whitespace-nowrap ${
                  active
                    ? 'bg-[#232D3B] text-[#F5ECD9]'
                    : 'text-[#8792A2] hover:text-[#D5DCE6]'
                }`}
              >
                {cat.label}
              </button>
            );
          })}
        </div>
      </div>

      {/* Scrollable Shape List */}
      <div className="flex-1 overflow-y-auto p-3 space-y-1.5">
        {filtered.length === 0 ? (
          <p className="text-xs text-[#7E8999] text-center py-8">
            No matching structures found.
          </p>
        ) : (
          filtered.map((piece) => {
            const isSelected = tool === 'place' && activePieceId === piece.id;
            return (
              <div
                key={piece.id}
                draggable
                onDragStart={(e) => handleDragStart(e, piece)}
                onDragEnd={onDragEndPiece}
                onClick={() => onSelectPiece(piece.id)}
                role="button"
                tabIndex={0}
                onKeyDown={(e) => {
                  if (e.key === 'Enter' || e.key === ' ') {
                    e.preventDefault();
                    onSelectPiece(piece.id);
                  }
                }}
                className={`group flex items-center gap-3 px-3 py-2 rounded-md border cursor-grab active:cursor-grabbing transition-colors ${
                  isSelected
                    ? 'bg-[#C89B54]/14 border-[#C89B54]'
                    : 'bg-[#182029] border-[#252F3C] hover:border-[#3D4B5E] hover:bg-[#1D2631]'
                }`}
              >
                {/* Mini footprint proportion swatch */}
                <div className="w-9 h-9 shrink-0 rounded bg-[#0F1419] border border-[#252E3A] flex items-center justify-center">
                  <div
                    style={{
                      width: `${Math.min(28, 6 + piece.width * 3.2)}px`,
                      height: `${Math.min(28, 6 + piece.height * 3.2)}px`,
                      backgroundColor: piece.colorFill,
                      borderColor: piece.colorBorder,
                    }}
                    className="border rounded-[2px]"
                  />
                </div>

                <div className="min-w-0 flex-1">
                  <div className="flex items-center justify-between gap-2">
                    <span className="text-xs font-medium text-[#EAE5DA] truncate">
                      {piece.name}
                    </span>
                    <span className="font-mono text-[11px] text-[#9BA6B6] tabular-nums shrink-0">
                      {piece.width * CELL_BLOCKS}×{piece.height * CELL_BLOCKS}m
                    </span>
                  </div>
                  <div className="text-[11px] text-[#7D8898] truncate mt-0.5">
                    {piece.category === 'infrastructure'
                      ? 'Infrastructure'
                      : piece.category === 'defenses'
                        ? piece.canReplaceWall
                          ? 'Defense · Snaps to wall'
                          : 'Defense'
                        : piece.category === 'keeps'
                          ? 'Keep / Core'
                          : 'Courtyard feature'}
                  </div>
                </div>
              </div>
            );
          })
        )}
      </div>

      <div className="px-4 py-2.5 border-t border-[#252E3A] text-[11px] text-[#7C8797]">
        Drag any shape onto the board or click to stamp.
      </div>
    </aside>
  );
};
