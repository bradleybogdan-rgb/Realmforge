import React, { useMemo, useState } from 'react';
import {
  Compass,
  Flame,
  MapPin,
  Palette,
  ScrollText,
  Search,
  Shield,
  Sparkles,
  Sun,
  Swords,
  X,
} from 'lucide-react';
import { ASCENDANCIES, FAITHS } from '../../data/ledgerMockData';
import type {
  ChronicleEntry,
  LedgerThemeMode,
  PersonalProfile,
} from '../../types/ledger';
import { getTheme } from './themeTokens';

/* ============================================================================
 * 1. FAITH TAB (Standalone Master–Detail in Isolated Gothic Dark Theme)
 * ============================================================================ */
export const FaithTab: React.FC<{
  profile: PersonalProfile;
  onSelectFaith: (faithId: string) => void;
}> = ({ profile, onSelectFaith }) => {
  const [inspectFaithId, setInspectFaithId] = useState<string>(
    profile.activeFaithId || FAITHS[0].id,
  );

  const inspectedFaith = FAITHS.find((f) => f.id === inspectFaithId) || FAITHS[0];
  const isSwornFaith = inspectedFaith.id === profile.activeFaithId;

  return (
    <div className="flex-1 flex flex-col min-h-0 bg-[#0D0A0E] text-[#EAE0EA]">
      {/* Isolated Gothic Header */}
      <div className="px-6 py-3.5 shrink-0 flex flex-wrap items-center justify-between gap-4 border-b border-[#2C2030] bg-[#120D14]">
        <div>
          <div className="text-[10px] uppercase tracking-[0.2em] text-[#C5A57E] font-semibold">
            Personal Journey · Devotion &amp; Living Patrons
          </div>
          <h2 className="font-[var(--font-display)] text-xl text-[#F8EDF7] mt-0.5 flex items-center gap-2">
            <Sun className="w-5 h-5 text-[#E2B45A]" />
            Faiths of the Realm ({FAITHS.length})
          </h2>
        </div>

        <div className="flex items-center gap-3 text-xs bg-[#18111B] border border-[#312236] rounded-md px-3.5 py-2">
          <span className="text-[#9E88A0]">Sworn Faith:</span>
          <span className="font-semibold text-[#F8EDF7]">
            {FAITHS.find((f) => f.id === profile.activeFaithId)?.name}
          </span>
          <span className="text-[#4B3652]">|</span>
          <span className="font-mono text-[#E2B45A] font-bold">
            Piety {profile.faithPiety}/100
          </span>
        </div>
      </div>

      {/* Master–Detail Layout */}
      <div className="flex-1 flex min-h-0">
        {/* Left Rail: All 8 Faiths */}
        <aside className="w-72 shrink-0 border-r border-[#2B1F2F] bg-[#110C13] overflow-y-auto">
          {FAITHS.map((f) => {
            const selected = f.id === inspectedFaith.id;
            const sworn = f.id === profile.activeFaithId;
            return (
              <button
                key={f.id}
                type="button"
                onClick={() => setInspectFaithId(f.id)}
                className={`w-full text-left px-3.5 py-3 border-b border-[#211725] border-l-[3px] transition-colors flex items-center gap-3 ${
                  selected
                    ? 'bg-[#1D1521] border-l-[#C4964C]'
                    : 'hover:bg-[#17111A] border-l-transparent'
                }`}
              >
                <img
                  src={f.patronImg}
                  alt={f.name}
                  className="w-10 h-10 rounded object-cover border border-[#3B2B41] shrink-0"
                />
                <div className="min-w-0 flex-1">
                  <div className="flex items-center justify-between gap-1.5">
                    <span className="text-xs font-semibold text-[#F6ECF5] truncate">
                      {f.name}
                    </span>
                    <span className="text-sm shrink-0" style={{ color: f.accent }}>
                      {f.sigil}
                    </span>
                  </div>
                  <div className="text-[10px] text-[#9E88A0] truncate mt-0.5">
                    {sworn ? `Sworn · Piety ${profile.faithPiety}` : f.type}
                  </div>
                </div>
              </button>
            );
          })}
        </aside>

        {/* Right Faith Dossier */}
        <div className="flex-1 overflow-y-auto p-6">
          <div className="max-w-4xl space-y-5">
            <div className="rounded-lg overflow-hidden border border-[#35263A] bg-[#161019]">
              <div className="grid grid-cols-1 md:grid-cols-2 border-b border-[#2C1F31]">
                <div className="relative h-52 overflow-hidden">
                  <img
                    src={inspectedFaith.patronImg}
                    alt={`${inspectedFaith.name} patron`}
                    className="w-full h-full object-cover"
                  />
                  <div className="absolute inset-0 bg-gradient-to-t from-[#161019] via-transparent to-transparent" />
                  <span className="absolute bottom-2.5 left-3 text-[10px] uppercase tracking-widest font-semibold text-[#EADCE9] bg-black/55 px-2 py-0.5 rounded">
                    Patron · {inspectedFaith.patron}
                  </span>
                </div>
                <div className="relative h-52 overflow-hidden border-t md:border-t-0 md:border-l border-[#2C1F31]">
                  <img
                    src={inspectedFaith.interventionImg}
                    alt={`${inspectedFaith.name} intervention`}
                    className="w-full h-full object-cover"
                  />
                  <div className="absolute inset-0 bg-gradient-to-t from-[#161019] via-transparent to-transparent" />
                  <span className="absolute bottom-2.5 left-3 text-[10px] uppercase tracking-widest font-semibold text-[#EADCE9] bg-black/55 px-2 py-0.5 rounded">
                    Intervention · {inspectedFaith.boons[3]?.title}
                  </span>
                </div>
              </div>

              <div className="p-5 space-y-4">
                <div className="flex flex-wrap items-start justify-between gap-4">
                  <div>
                    <div className="text-[10px] uppercase tracking-widest text-[#C5A57E] font-semibold">
                      {inspectedFaith.type} · {inspectedFaith.patron}
                    </div>
                    <h3 className="font-[var(--font-display)] text-2xl text-[#F8EDF7] mt-0.5 flex items-center gap-2">
                      <span style={{ color: inspectedFaith.accent }}>{inspectedFaith.sigil}</span>
                      {inspectedFaith.name}
                    </h3>
                    <p className="text-xs italic text-[#D9C2D8] mt-1">
                      “{inspectedFaith.doctrine}”
                    </p>
                  </div>

                  <div className="flex items-center gap-3">
                    {isSwornFaith && (
                      <div className="text-right">
                        <div className="text-[10px] uppercase text-[#B59EB5]">Your Piety</div>
                        <div className="font-mono text-base font-bold text-[#E2B45A] tabular-nums">
                          {profile.faithPiety} / 100
                        </div>
                      </div>
                    )}
                    <button
                      type="button"
                      disabled={isSwornFaith}
                      onClick={() => onSelectFaith(inspectedFaith.id)}
                      className={`px-4 py-2 text-xs font-semibold rounded-md transition-colors ${
                        isSwornFaith
                          ? 'bg-[#2C2131] text-[#A28FA2] cursor-default'
                          : 'bg-[#8E6530] text-[#FFF8EB] hover:bg-[#A6783A]'
                      }`}
                    >
                      {isSwornFaith ? 'Sworn Faith' : 'Pledge Faith'}
                    </button>
                  </div>
                </div>

                <p className="text-xs text-[#C9B6C9] leading-relaxed">{inspectedFaith.lore}</p>

                <div className="grid grid-cols-1 md:grid-cols-2 gap-3">
                  <div className="rounded-md bg-[#110C14] border border-[#2A1E2F] p-3.5">
                    <div className="text-[10px] uppercase tracking-wider font-semibold text-[#C5A57E]">
                      Deity Agenda &amp; Piety Favor
                    </div>
                    <p className="text-xs text-[#D5C3D5] mt-1 leading-relaxed">
                      {inspectedFaith.favor}
                    </p>
                  </div>
                  <div className="rounded-md bg-[#110C14] border border-[#2A1E2F] p-3.5">
                    <div className="text-[10px] uppercase tracking-wider font-semibold text-[#B58DA8]">
                      Omen When the Deity Acts
                    </div>
                    <p className="text-xs text-[#D5C3D5] mt-1 leading-relaxed">
                      {inspectedFaith.omen}
                    </p>
                  </div>
                </div>
              </div>
            </div>

            {/* Piety Progression Track */}
            <section className="rounded-lg border border-[#2E2033] bg-[#150F18] p-5">
              <div className="flex flex-wrap items-center justify-between gap-2 mb-3">
                <h4 className="font-[var(--font-display)] text-sm font-semibold text-[#F8EDF7] flex items-center gap-2">
                  <Sparkles className="w-4 h-4 text-[#E2B45A]" />
                  Piety Relationship &amp; Divine Responses
                </h4>
                <span className="text-[11px] text-[#9E88A0]">
                  Subtle cultural shaping &amp; divine tasks when a patron acts
                </span>
              </div>

              <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
                {inspectedFaith.boons.map((b) => {
                  const unlocked = isSwornFaith && profile.faithPiety >= b.threshold;
                  return (
                    <div
                      key={b.title}
                      className={`rounded-md p-3.5 border ${
                        unlocked
                          ? 'bg-[#201725] border-[#C4964C]/65'
                          : 'bg-[#100B12] border-[#261B2A]'
                      }`}
                    >
                      <div className="flex items-center justify-between gap-2">
                        <span className="text-[10px] uppercase tracking-wider font-semibold text-[#C5A57E]">
                          {b.scope}
                        </span>
                        <span
                          className={`font-mono text-[10px] px-1.5 py-0.5 rounded ${
                            unlocked
                              ? 'bg-[#C4964C] text-[#141008] font-bold'
                              : 'bg-[#211725] text-[#9E88A0]'
                          }`}
                        >
                          Piety {b.threshold}
                        </span>
                      </div>
                      <div className="text-xs font-semibold text-[#F6ECF5] mt-1">{b.title}</div>
                      <p className="text-[11px] text-[#B9A4B9] mt-1">{b.detail}</p>
                    </div>
                  );
                })}
              </div>
            </section>
          </div>
        </div>
      </div>
    </div>
  );
};

/* ============================================================================
 * 2. ASCENDANCIES TAB (Standalone Master–Detail matching FaithTab)
 * ============================================================================ */
export const AscendanciesTab: React.FC<{
  onNotify: (msg: string) => void;
}> = ({ onNotify }) => {
  const [selectedAscId, setSelectedAscId] = useState<string>(ASCENDANCIES[0].id);
  const [selectedLookIdx, setSelectedLookIdx] = useState<number>(0);

  const activeAsc = ASCENDANCIES.find((a) => a.id === selectedAscId) || ASCENDANCIES[0];

  return (
    <div className="flex-1 flex flex-col min-h-0 bg-[#0D0A0E] text-[#EAE0EA]">
      {/* Isolated Gothic Header */}
      <div className="px-6 py-3.5 shrink-0 flex flex-wrap items-center justify-between gap-4 border-b border-[#2C2030] bg-[#120D14]">
        <div>
          <div className="text-[10px] uppercase tracking-[0.2em] text-[#D18AB2] font-semibold">
            Personal Journey · Supernatural Transformations
          </div>
          <h2 className="font-[var(--font-display)] text-xl text-[#F8EDF7] mt-0.5 flex items-center gap-2">
            <Flame className="w-5 h-5 text-[#D16B8A]" />
            Ascendancies ({ASCENDANCIES.length})
          </h2>
        </div>

        <span className="text-[11px] text-[#A892AA]">
          Select an Ascendancy on the left to inspect builds, questline, and mantles
        </span>
      </div>

      {/* Master–Detail Layout (Matches FaithTab) */}
      <div className="flex-1 flex min-h-0">
        {/* Left Rail: All 8 Ascendancies */}
        <aside className="w-72 shrink-0 border-r border-[#2B1F2F] bg-[#110C13] overflow-y-auto">
          {ASCENDANCIES.map((asc) => {
            const selected = asc.id === activeAsc.id;
            return (
              <button
                key={asc.id}
                type="button"
                onClick={() => {
                  setSelectedAscId(asc.id);
                  setSelectedLookIdx(0);
                }}
                className={`w-full text-left px-3.5 py-3 border-b border-[#211725] border-l-[3px] transition-colors flex items-center gap-3 ${
                  selected
                    ? 'bg-[#1D1521] border-l-[#B5547E]'
                    : 'hover:bg-[#17111A] border-l-transparent'
                }`}
              >
                <img
                  src={asc.img}
                  alt={asc.name}
                  className="w-10 h-10 rounded object-cover border border-[#3B2B41] shrink-0"
                />
                <div className="min-w-0 flex-1">
                  <div className="flex items-center justify-between gap-1.5">
                    <span className="text-xs font-semibold text-[#F6ECF5] truncate">
                      {asc.name}
                    </span>
                    <span className="text-sm shrink-0" style={{ color: asc.accent }}>
                      {asc.mark}
                    </span>
                  </div>
                  <div className="text-[10px] text-[#9E88A0] truncate mt-0.5">
                    {asc.role}
                  </div>
                </div>
              </button>
            );
          })}
        </aside>

        {/* Right Expanded Ascendancy Page */}
        <div className="flex-1 overflow-y-auto p-6">
          <div className="max-w-4xl space-y-5">
            {/* Hero Banner */}
            <div className="rounded-lg overflow-hidden border border-[#35263A] bg-[#161019] grid grid-cols-1 md:grid-cols-12">
              <div className="md:col-span-5 relative min-h-[220px]">
                <img
                  src={activeAsc.img}
                  alt={activeAsc.name}
                  className="w-full h-full object-cover"
                />
                <div className="absolute inset-0 bg-gradient-to-t md:bg-gradient-to-r from-transparent via-transparent to-[#161019]/85" />
                <span
                  className="absolute top-3 left-3 w-8 h-8 rounded-full bg-black/65 border border-white/15 flex items-center justify-center text-base"
                  style={{ color: activeAsc.accent }}
                >
                  {activeAsc.mark}
                </span>
              </div>

              <div className="md:col-span-7 p-5 flex flex-col justify-between gap-4">
                <div>
                  <div className="flex flex-wrap items-center justify-between gap-2">
                    <span className="text-[10px] uppercase tracking-widest font-semibold text-[#C5A57E]">
                      {activeAsc.role} · {activeAsc.mechanic}
                    </span>
                    {activeAsc.moduleHint && (
                      <span className="text-[10px] font-mono px-2 py-0.5 rounded bg-[#231828] text-[#C2A8C2]">
                        {activeAsc.moduleHint}
                      </span>
                    )}
                  </div>

                  <h3 className="font-[var(--font-display)] text-2xl text-[#F8EDF7] mt-1 flex items-center gap-2">
                    <span style={{ color: activeAsc.accent }}>{activeAsc.mark}</span>
                    {activeAsc.name}
                  </h3>

                  <p className="text-xs text-[#CBB7CB] mt-2 leading-relaxed">
                    {activeAsc.premise}
                  </p>
                </div>

                <div className="flex flex-wrap items-center justify-between gap-3 pt-3 border-t border-[#2A1E2F]">
                  <span className="text-[11px] text-[#9E88A0]">
                    Core System: <strong className="text-[#EADCE9]">{activeAsc.mechanic}</strong>
                  </span>
                  <button
                    type="button"
                    onClick={() =>
                      onNotify(
                        `Opened ${activeAsc.name} Ascendancy${
                          activeAsc.moduleHint ? ` (${activeAsc.moduleHint})` : ''
                        }`,
                      )
                    }
                    className="px-4 py-2 text-xs font-semibold rounded-md text-white transition-colors"
                    style={{ backgroundColor: activeAsc.accent }}
                  >
                    Enter {activeAsc.name} Path
                  </button>
                </div>
              </div>
            </div>

            {/* Build Paths */}
            <section className="rounded-lg border border-[#2E2033] bg-[#150F18] p-5">
              <h4 className="font-[var(--font-display)] text-sm font-semibold text-[#F8EDF7] flex items-center gap-2 mb-3">
                <Swords className="w-4 h-4" style={{ color: activeAsc.accent }} />
                Build Paths &amp; Disciplines
              </h4>
              <div className="grid grid-cols-1 md:grid-cols-3 gap-3">
                {activeAsc.builds.map((b) => (
                  <div
                    key={b.name}
                    className="rounded-md bg-[#100B12] border border-[#261B2A] p-3.5"
                  >
                    <div className="flex items-center justify-between gap-2">
                      <span className="text-xs font-semibold text-[#F6ECF5]">{b.name}</span>
                      <span
                        className="text-[10px] font-semibold px-1.5 py-0.5 rounded bg-[#1E1524]"
                        style={{ color: activeAsc.accent }}
                      >
                        {b.focus}
                      </span>
                    </div>
                    <p className="text-[11px] text-[#B9A4B9] mt-1.5 leading-relaxed">{b.desc}</p>
                  </div>
                ))}
              </div>
            </section>

            {/* Questline & Visual Mantles side by side */}
            <div className="grid grid-cols-1 lg:grid-cols-12 gap-4">
              {/* Questline */}
              <section className="lg:col-span-7 rounded-lg border border-[#2E2033] bg-[#150F18] p-5">
                <h4 className="font-[var(--font-display)] text-sm font-semibold text-[#F8EDF7] flex items-center gap-2 mb-3">
                  <Compass className="w-4 h-4 text-[#E2B45A]" />
                  Ascendancy Questline
                </h4>
                <div className="space-y-2.5">
                  {activeAsc.quests.map((q, idx) => (
                    <div
                      key={q.title}
                      className="rounded-md bg-[#100B12] border border-[#261B2A] p-3 flex items-start gap-3"
                    >
                      <span
                        className="w-6 h-6 rounded-full flex items-center justify-center text-[11px] font-mono font-bold shrink-0 mt-0.5"
                        style={{
                          backgroundColor: `${activeAsc.accent}24`,
                          color: activeAsc.accent,
                        }}
                      >
                        {idx + 1}
                      </span>
                      <div className="min-w-0 flex-1">
                        <div className="flex items-center justify-between gap-2">
                          <span className="text-xs font-semibold text-[#F6ECF5]">{q.title}</span>
                          <span className="text-[10px] text-[#E2B45A] font-medium shrink-0">
                            Reward: {q.reward}
                          </span>
                        </div>
                        <p className="text-[11px] text-[#B9A4B9] mt-0.5">{q.objective}</p>
                      </div>
                    </div>
                  ))}
                </div>
              </section>

              {/* Appearance / Looks */}
              <section className="lg:col-span-5 rounded-lg border border-[#2E2033] bg-[#150F18] p-5">
                <h4 className="font-[var(--font-display)] text-sm font-semibold text-[#F8EDF7] flex items-center gap-2 mb-3">
                  <Palette className="w-4 h-4 text-[#D18AB2]" />
                  Unlockable Mantles &amp; Looks
                </h4>
                <div className="space-y-2.5">
                  {activeAsc.looks.map((look, idx) => {
                    const chosen = idx === selectedLookIdx;
                    return (
                      <button
                        key={look.name}
                        type="button"
                        onClick={() => setSelectedLookIdx(idx)}
                        className={`w-full text-left rounded-md p-3 border transition-colors flex items-center gap-3 ${
                          chosen
                            ? 'bg-[#201626] border-[#C4964C]/70'
                            : 'bg-[#100B12] border-[#261B2A] hover:border-[#493452]'
                        }`}
                      >
                        <div
                          className="w-9 h-9 rounded-md border border-white/20 flex items-center justify-center text-sm shrink-0 shadow-inner"
                          style={{ backgroundColor: look.swatch, color: '#140E16' }}
                        >
                          {look.mark}
                        </div>
                        <div className="min-w-0">
                          <div className="text-xs font-semibold text-[#F6ECF5]">{look.name}</div>
                          <div className="text-[11px] text-[#B9A4B9] mt-0.5">{look.desc}</div>
                        </div>
                      </button>
                    );
                  })}
                </div>
              </section>
            </div>
          </div>
        </div>
      </div>
    </div>
  );
};

/* ============================================================================
 * 3. CHRONICLE TAB (Live Instant-Search + Match Highlighting + Map Jump)
 * ============================================================================ */
function highlightMatches(text: string, query: string): React.ReactNode {
  const trimmed = query.trim();
  if (!trimmed) return text;
  const escaped = trimmed.replace(/[.*+?^${}()|[\]\\]/g, '\\$&');
  const parts = text.split(new RegExp(`(${escaped})`, 'gi'));
  return parts.map((part, i) =>
    part.toLowerCase() === trimmed.toLowerCase() ? (
      <mark
        key={i}
        className="bg-[#C4964C]/35 text-inherit rounded px-0.5 font-semibold"
      >
        {part}
      </mark>
    ) : (
      <React.Fragment key={i}>{part}</React.Fragment>
    ),
  );
}

const QUICK_KEYWORDS = [
  'Greymoor',
  'Valenhearth',
  'Solis',
  'Convoy',
  'Siege',
  'Millbrook',
  'Dawn Covenant',
];

export const ChronicleTab: React.FC<{
  themeMode: LedgerThemeMode;
  entries: ChronicleEntry[];
  onLocateOnMap: (label: string, x: number, z: number) => void;
}> = ({ themeMode, entries, onLocateOnMap }) => {
  const t = getTheme(themeMode);
  const [filter, setFilter] = useState<'all' | ChronicleEntry['category']>('all');
  const [query, setQuery] = useState<string>('');

  const normalizedQuery = query.trim().toLowerCase();

  const visible = useMemo(() => {
    const terms = normalizedQuery ? normalizedQuery.split(/\s+/).filter(Boolean) : [];
    return entries.filter((e) => {
      if (filter !== 'all' && e.category !== filter) return false;
      if (terms.length === 0) return true;
      const haystack = [
        e.title,
        e.detail,
        e.category,
        `day ${e.day}`,
        ...(e.tags || []),
        e.location?.label || '',
      ]
        .join(' ')
        .toLowerCase();
      return terms.every((term) => haystack.includes(term));
    });
  }, [entries, filter, normalizedQuery]);

  const catStyle: Record<ChronicleEntry['category'], { dot: string; text: string }> = {
    war: { dot: 'bg-[#B23B3B]', text: 'text-[#B23B3B]' },
    trade: { dot: 'bg-[#C4964C]', text: 'text-[#C4964C]' },
    diplomacy: { dot: 'bg-[#3B7FA6]', text: 'text-[#3B7FA6]' },
    realm: { dot: 'bg-[#2E8555]', text: 'text-[#2E8555]' },
    personal: { dot: 'bg-[#8B5CA8]', text: 'text-[#8B5CA8]' },
  };

  return (
    <div className="flex-1 flex flex-col min-h-0">
      {/* Architectural Underline Category Sub-bar */}
      <div className={`px-5 h-10 shrink-0 flex items-center justify-between gap-3 ${t.subTabBar}`}>
        <div className="flex items-center gap-5 h-full overflow-x-auto">
          {(
            [
              ['all', 'All Events'],
              ['personal', 'Personal'],
              ['war', 'War'],
              ['trade', 'Trade'],
              ['diplomacy', 'Diplomacy'],
              ['realm', 'Realm'],
            ] as const
          ).map(([id, label]) => (
            <button
              key={id}
              type="button"
              onClick={() => setFilter(id)}
              className={`h-full px-1 text-xs font-semibold whitespace-nowrap transition-colors flex items-center ${
                filter === id ? t.subTabActive : t.subTabInactive
              }`}
            >
              {label}
            </button>
          ))}
        </div>

        <span className={`text-[11px] font-mono tabular-nums shrink-0 ${t.textMuted}`}>
          Showing {visible.length} of {entries.length} records
        </span>
      </div>

      <div className="flex-1 overflow-y-auto p-5">
        <div className="max-w-5xl mx-auto space-y-5">
          {/* TIER 2: Interactive Workbench — Live Keyword Search & Entity Filter */}
          <section className={`rounded-lg overflow-hidden ${t.workbenchCard}`}>
            <div className={`px-4 py-2.5 flex items-center justify-between gap-2 ${t.workbenchHeader}`}>
              <span className={`text-xs font-semibold flex items-center gap-1.5 ${t.heading}`}>
                <Search className="w-3.5 h-3.5 text-[#C4964C]" />
                Chronicle Search &amp; Entity Index
              </span>
              <span className={`text-[11px] ${t.textMuted}`}>
                Live multi-term filtering across titles, locations, days &amp; tags
              </span>
            </div>

            <div className="p-4 space-y-3">
              <div className="relative">
                <Search className={`w-4 h-4 absolute left-3.5 top-1/2 -translate-y-1/2 ${t.textMuted}`} />
                <input
                  type="text"
                  value={query}
                  onChange={(e) => setQuery(e.target.value)}
                  placeholder="Type any keyword to filter live — e.g. Greymoor, Solis, Convoy, Siege, Millbrook..."
                  className={`w-full pl-10 pr-10 py-2.5 text-sm rounded-md ${t.input}`}
                />
                {query && (
                  <button
                    type="button"
                    onClick={() => setQuery('')}
                    aria-label="Clear search"
                    className={`absolute right-2.5 top-1/2 -translate-y-1/2 p-1 rounded ${t.btnGhost}`}
                  >
                    <X className="w-4 h-4" />
                  </button>
                )}
              </div>

              <div className="flex flex-wrap items-center gap-1.5">
                <span className={`text-[10px] uppercase tracking-wider font-semibold mr-1 ${t.textMuted}`}>
                  Quick Filter:
                </span>
                {QUICK_KEYWORDS.map((kw) => {
                  const active = normalizedQuery === kw.toLowerCase();
                  return (
                    <button
                      key={kw}
                      type="button"
                      onClick={() => setQuery(active ? '' : kw)}
                      className={`px-2.5 py-0.5 text-[11px] rounded font-medium transition-colors ${
                        active
                          ? 'bg-[#C4964C] text-[#141008] font-semibold'
                          : `${t.badgeNeutral} hover:border-[#C4964C]`
                      }`}
                    >
                      {kw}
                    </button>
                  );
                })}
              </div>
            </div>
          </section>

          {/* TIER 3: Quiet Supporting Ledger Feed — Filtered Chronicle Timeline */}
          {visible.length === 0 ? (
            <div className={`rounded-lg p-10 text-center ${t.referenceCard}`}>
              <ScrollText className={`w-8 h-8 mx-auto mb-2 opacity-50 ${t.textMuted}`} />
              <div className={`text-sm font-semibold ${t.textPrimary}`}>
                No chronicle records match “{query}”
              </div>
              <p className={`text-xs mt-1 ${t.textMuted}`}>
                Try clearing the search term or switching back to All Events.
              </p>
              <button
                type="button"
                onClick={() => {
                  setQuery('');
                  setFilter('all');
                }}
                className={`mt-3 px-3.5 py-1.5 text-xs rounded-md ${t.btnSecondary}`}
              >
                Reset Filters
              </button>
            </div>
          ) : (
            <div className={`rounded-lg overflow-hidden divide-y ${t.divider} ${t.referenceCard}`}>
              {visible.map((entry) => (
                <article
                  key={entry.id}
                  className="px-5 py-4 flex flex-col sm:flex-row sm:items-start justify-between gap-3 transition-colors"
                >
                  <div className="min-w-0 flex-1">
                    <div className="flex flex-wrap items-center gap-2">
                      <span className="inline-flex items-center gap-1.5">
                        <span className={`w-1.5 h-1.5 rounded-full ${catStyle[entry.category].dot}`} />
                        <span
                          className={`text-[10px] uppercase tracking-wider font-bold ${
                            catStyle[entry.category].text
                          }`}
                        >
                          {entry.category}
                        </span>
                      </span>
                      <span className={`text-[11px] font-mono tabular-nums ${t.textMuted}`}>
                        · Day {entry.day}
                      </span>
                      {entry.tags?.map((tag) => (
                        <button
                          key={tag}
                          type="button"
                          onClick={() => setQuery(tag)}
                          className={`text-[10px] px-1.5 py-0.5 rounded transition-colors ${t.badgeNeutral} hover:border-[#C4964C]`}
                        >
                          #{highlightMatches(tag, query)}
                        </button>
                      ))}
                    </div>

                    <h3
                      className={`text-sm font-semibold mt-1 flex items-center gap-1.5 ${t.textPrimary}`}
                    >
                      {entry.category === 'realm' ? (
                        <Shield className="w-3.5 h-3.5 text-[#2E8555] shrink-0" />
                      ) : (
                        <ScrollText className="w-3.5 h-3.5 text-[#C4964C] shrink-0" />
                      )}
                      <span>{highlightMatches(entry.title, query)}</span>
                    </h3>
                    <p className={`text-xs mt-1 leading-relaxed ${t.textSecondary}`}>
                      {highlightMatches(entry.detail, query)}
                    </p>
                  </div>

                  {entry.location && (
                    <button
                      type="button"
                      onClick={() =>
                        onLocateOnMap(
                          entry.location!.label,
                          entry.location!.x,
                          entry.location!.z,
                        )
                      }
                      className={`px-2.5 py-1.5 text-[11px] rounded-md flex items-center gap-1.5 shrink-0 self-start ${t.btnSecondary}`}
                    >
                      <MapPin className="w-3.5 h-3.5 text-[#C4964C]" />
                      {highlightMatches(entry.location.label, query)}
                    </button>
                  )}
                </article>
              ))}
            </div>
          )}
        </div>
      </div>
    </div>
  );
};
