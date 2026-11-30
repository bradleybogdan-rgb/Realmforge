import React, { useState } from 'react';
import { Check, Copy, Download, Upload } from 'lucide-react';
import { CULTURES, HOLD_PRESETS, HOLD_TIERS } from '../data/holdCatalog';
import type { HoldBlueprint } from '../types/hold';

interface PresetsViewProps {
  activeCulture: string;
  onLoadPreset: (blueprint: HoldBlueprint) => void;
  onSelectCulture: (cultureId: string) => void;
}

export const PresetsView: React.FC<PresetsViewProps> = ({
  activeCulture,
  onLoadPreset,
  onSelectCulture,
}) => {
  return (
    <div className="flex-1 overflow-y-auto p-8">
      <div className="max-w-5xl mx-auto space-y-10">
        {/* Starter Hold Templates */}
        <section>
          <div className="mb-5">
            <h1 className="font-[var(--font-display)] text-2xl font-semibold text-[#F4ECE0]">
              Starter Hold Layouts
            </h1>
            <p className="text-sm text-[#8E99A8] mt-1">
              Load a complete Tier 1–4 preset onto the drafting board, then customize walls, towers,
              buildings, and freebuild zones.
            </p>
          </div>
          <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-4">
            {HOLD_PRESETS.map((preset) => {
              const tier = HOLD_TIERS[preset.tier];
              const culture = CULTURES.find((c) => c.id === preset.culture);
              return (
                <div
                  key={preset.id}
                  className="bg-[#151C24] border border-[#26303D] rounded-lg p-5 flex flex-col justify-between gap-4"
                >
                  <div>
                    <div className="text-xs text-[#9AA5B4] tabular-nums">
                      Tier {preset.tier} {tier.name} · {tier.structureChunks}×{tier.structureChunks} chunks ·{' '}
                      {culture?.name || preset.culture}
                    </div>
                    <h2 className="text-base font-semibold text-[#F2ECE0] mt-1.5">{preset.name}</h2>
                    <p className="text-xs text-[#8C97A7] leading-relaxed mt-2">{preset.summary}</p>
                  </div>
                  <button
                    type="button"
                    onClick={() => onLoadPreset(preset.build())}
                    className="w-full py-2 px-4 text-xs font-semibold rounded-md bg-[#222C38] border border-[#364457] text-[#F2E9D8] hover:border-[#C89B54] hover:bg-[#C89B54]/15 transition-colors whitespace-nowrap"
                  >
                    Load into Designer
                  </button>
                </div>
              );
            })}
          </div>
        </section>

        {/* 22 Realmforge Cultures */}
        <section className="pt-6 border-t border-[#232C38]">
          <div className="mb-5">
            <h2 className="font-[var(--font-display)] text-xl font-semibold text-[#F4ECE0]">
              22 Realmforge Architectural Cultures
            </h2>
            <p className="text-sm text-[#8E99A8] mt-1">
              Select a culture to preview its masonry palette and tag exported blueprints for
              Realmforge&apos;s `.rfhold` catalogue.
            </p>
          </div>
          <div className="grid grid-cols-2 sm:grid-cols-3 lg:grid-cols-4 gap-3">
            {CULTURES.map((culture) => {
              const active = culture.id === activeCulture;
              return (
                <button
                  key={culture.id}
                  type="button"
                  onClick={() => onSelectCulture(culture.id)}
                  className={`text-left p-3.5 rounded-lg border transition-colors ${
                    active
                      ? 'bg-[#C89B54]/14 border-[#C89B54]'
                      : 'bg-[#151C24] border-[#252E3B] hover:border-[#3E4C60]'
                  }`}
                >
                  <div className="flex items-center justify-between gap-2">
                    <span className="text-xs font-semibold text-[#F0E9DC]">{culture.name}</span>
                    <span className="flex items-center gap-1 shrink-0">
                      <span
                        className="w-3 h-3 rounded-[2px] border border-white/20"
                        style={{ backgroundColor: culture.wallFill }}
                      />
                      <span
                        className="w-3 h-3 rounded-[2px] border border-white/20"
                        style={{ backgroundColor: culture.accent }}
                      />
                    </span>
                  </div>
                  <div className="text-[11px] text-[#838E9E] mt-1.5 leading-snug">
                    {culture.motif}
                  </div>
                </button>
              );
            })}
          </div>
        </section>
      </div>
    </div>
  );
};

interface BlueprintJsonViewProps {
  blueprint: HoldBlueprint;
  onImportBlueprint: (bp: HoldBlueprint) => void;
}

export const BlueprintJsonView: React.FC<BlueprintJsonViewProps> = ({
  blueprint,
  onImportBlueprint,
}) => {
  const [copied, setCopied] = useState(false);
  const [importText, setImportText] = useState('');
  const [importError, setImportError] = useState<string | null>(null);
  const [importSuccess, setImportSuccess] = useState(false);

  const formatted = JSON.stringify(blueprint, null, 2);

  const handleCopy = async () => {
    try {
      await navigator.clipboard.writeText(formatted);
      setCopied(true);
      setTimeout(() => setCopied(false), 1800);
    } catch {
      setCopied(false);
    }
  };

  const handleDownload = () => {
    const blob = new Blob([formatted], { type: 'application/json' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = `${blueprint.holdName.toLowerCase().replace(/[^a-z0-9]+/g, '_') || 'hold'}_t${blueprint.tier}_blueprint.json`;
    a.click();
    URL.revokeObjectURL(url);
  };

  const handleImport = () => {
    setImportError(null);
    setImportSuccess(false);
    try {
      const parsed = JSON.parse(importText) as HoldBlueprint;
      if (
        !parsed ||
        (parsed.version !== 2 && (parsed.version as number) !== 1) ||
        ![1, 2, 3, 4].includes(parsed.tier) ||
        !Array.isArray(parsed.walls) ||
        !Array.isArray(parsed.pieces)
      ) {
        setImportError('Invalid Hold Blueprint JSON (expected version 2 with tier 1–4, walls, and pieces).');
        return;
      }
      onImportBlueprint({
        ...parsed,
        version: 2,
        cellSizeBlocks: parsed.cellSizeBlocks || 8,
        roads: Array.isArray(parsed.roads) ? parsed.roads : [],
      });
      setImportSuccess(true);
      setImportText('');
    } catch (err) {
      setImportError(err instanceof Error ? err.message : 'Unable to parse JSON.');
    }
  };

  return (
    <div className="flex-1 overflow-y-auto p-8">
      <div className="max-w-4xl mx-auto space-y-6">
        <div className="flex flex-wrap items-center justify-between gap-4">
          <div>
            <h1 className="font-[var(--font-display)] text-2xl font-semibold text-[#F4ECE0]">
              Hold Blueprint JSON
            </h1>
            <p className="text-sm text-[#8E99A8] mt-1">
              Portable layout schema ready for Realmforge&apos;s Web Ledger (`/api/action`) and
              modular hold builder.
            </p>
          </div>
          <div className="flex items-center gap-2">
            <button
              type="button"
              onClick={handleCopy}
              className="flex items-center gap-2 px-4 py-2 text-xs font-medium rounded-md border border-[#313E4F] bg-[#1A222C] text-[#EAE5DA] hover:border-[#C89B54] transition-colors whitespace-nowrap"
            >
              {copied ? <Check className="w-3.5 h-3.5 text-[#68D391]" /> : <Copy className="w-3.5 h-3.5" />}
              {copied ? 'Copied' : 'Copy JSON'}
            </button>
            <button
              type="button"
              onClick={handleDownload}
              className="flex items-center gap-2 px-4 py-2 text-xs font-semibold rounded-md bg-[#C89B54] text-[#14110B] hover:bg-[#D8AD66] transition-colors whitespace-nowrap"
            >
              <Download className="w-3.5 h-3.5" />
              Download File
            </button>
          </div>
        </div>

        <pre className="bg-[#0B0F14] border border-[#242E3B] rounded-lg p-5 font-mono text-xs text-[#D3DAE4] overflow-x-auto max-h-[420px] leading-relaxed">
          {formatted}
        </pre>

        {/* Import JSON */}
        <div className="pt-6 border-t border-[#232C38] space-y-3">
          <h2 className="text-sm font-semibold text-[#F0E9DC]">Import Blueprint JSON</h2>
          <textarea
            value={importText}
            onChange={(e) => setImportText(e.target.value)}
            rows={5}
            placeholder="Paste a saved HoldBlueprint JSON payload here to load it into the designer..."
            className="w-full bg-[#0B0F14] border border-[#27313E] rounded-lg p-3.5 font-mono text-xs text-[#EAE5DA] placeholder:text-[#5F6A78] focus:outline-none focus:border-[#C89B54]"
          />
          {importError && <p className="text-xs text-[#F28B94]">{importError}</p>}
          {importSuccess && <p className="text-xs text-[#7ED4B4]">Blueprint imported into the Layout board.</p>}
          <button
            type="button"
            onClick={handleImport}
            disabled={!importText.trim()}
            className="flex items-center gap-2 px-4 py-2 text-xs font-medium rounded-md border border-[#313E4F] bg-[#1A222C] text-[#EAE5DA] hover:border-[#C89B54] disabled:opacity-40 transition-colors whitespace-nowrap"
          >
            <Upload className="w-3.5 h-3.5" />
            Import & Open on Board
          </button>
        </div>
      </div>
    </div>
  );
};

export const AntigravitySpecView: React.FC = () => {
  const [copied, setCopied] = useState(false);

  const specText = `# Antigravity Spec — Modular 2D Hold Customizer (Web Ledger -> PlayerHoldingConstruction)

## 1. Web Ledger Integration (assets/bannerclaim/web-ledger/)
- Add lazy-loaded module \`hold-customizer.js\` + \`hold-customizer.css\` via \`ensureModule(['hold-customizer.css'], ['hold-customizer.js'])\`.
- Mount inside \`mykingdom -> Holdings\` subtab (\`renderHoldings\`) as a "Customize Hold Layout" drawer/panel available for any player hold (Capital or Outer Hold).
- Submit layout via \`POST /api/action\` with \`{ action: "save_hold_blueprint", holdId, blueprint }\` where \`blueprint\` uses the exact \`HoldBlueprint v1\` schema (\`tier\`, \`culture\`, \`walls[]\`, \`roads[]\`, \`pieces[]\`).

## 2. Server Persistence & Validation (LedgerV94Ext / ClaimEvents)
- Store \`HoldBlueprint\` per player hold in \`SavedData\` (compact NBT: \`walls\` int-packed chunk offsets, \`roads\` int-packed offsets, \`pieces\` list of \`{pieceId, x, z, rotation, charter}\`).
- Validate server-side against \`HoldingFootprintPolicy\` structure width (\`9, 12, 16, 20\` chunks for T1-T4), non-overlapping footprints, and \`256\`-block minimum village buffer.
- Never require or force-place a white claim banner on customized/freebuild holds.

## 3. Modular 3-Phase Construction (PlayerHoldingConstruction / NpcHoldTower)
- Phase 1 (\`preparePlayerSite\`): Optional terrain flattening (skip untouched \`freebuild_zone\` chunks if player opts to preserve terrain).
- Phase 2 (\`reconcileConstruction\`) & Phase 3 (\`finishPlayerHold\`):
  - Assemble wall segments using N/S/E/W neighbor bitmask from \`walls[]\` + \`canReplaceWall\` structures (\`watch_tower\`, \`bastion_tower\`, \`main_gatehouse\`, \`postern_gate\`).
  - Stamp modular culture pieces (\`culture + pieceId + rotation\`) for keeps, towers, gatehouses, infrastructure buildings, and courtyard features, respecting the strict RFH1 7-block-entity rule.
  - Strictly skip all chunks covered by \`freebuild_zone\` (and untouched open interior chunks) during upgrades so custom player builds are never overwritten.

## 4. NPC Parity
- NPC kingdoms continue spawning their fast preset layouts from the 22-culture \`.rfhold\` catalogue (or equivalent default \`HoldBlueprint\` templates), while player holds built from custom blueprints use the same siege, KOTH, breach-dismantling, and infrastructure rules.`;

  const handleCopy = async () => {
    try {
      await navigator.clipboard.writeText(specText);
      setCopied(true);
      setTimeout(() => setCopied(false), 1800);
    } catch {
      setCopied(false);
    }
  };

  return (
    <div className="flex-1 overflow-y-auto p-8">
      <div className="max-w-4xl mx-auto space-y-5">
        <div className="flex items-center justify-between gap-4">
          <div>
            <h1 className="font-[var(--font-display)] text-2xl font-semibold text-[#F4ECE0]">
              Antigravity Integration Spec
            </h1>
            <p className="text-sm text-[#8E99A8] mt-1">
              Exact hook points to port this Hold Customizer into Realmforge&apos;s WebGUI 2 Ledger
              and 3-Phase Hold Builder.
            </p>
          </div>
          <button
            type="button"
            onClick={handleCopy}
            className="flex items-center gap-2 px-4 py-2 text-xs font-semibold rounded-md bg-[#C89B54] text-[#14110B] hover:bg-[#D8AD66] transition-colors whitespace-nowrap"
          >
            {copied ? <Check className="w-3.5 h-3.5" /> : <Copy className="w-3.5 h-3.5" />}
            {copied ? 'Copied Spec' : 'Copy Spec'}
          </button>
        </div>

        <pre className="bg-[#0B0F14] border border-[#242E3B] rounded-lg p-6 font-mono text-xs text-[#D5DCE6] whitespace-pre-wrap leading-relaxed">
          {specText}
        </pre>
      </div>
    </div>
  );
};
