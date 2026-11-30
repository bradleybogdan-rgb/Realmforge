import React, { useMemo, useState } from 'react';
import {
  Award,
  Check,
  Compass,
  Crown,
  Flame,
  MapPin,
  Shield,
  Skull,
  Sparkles,
  Swords,
} from 'lucide-react';
import type {
  DeedTitleRecord,
  LedgerThemeMode,
  PersonalProfile,
  RegionalRecognition,
} from '../../types/ledger';
import { getTheme } from './themeTokens';

type HeatmapMode = 'combined' | 'fame' | 'notoriety';
type TitleFilter = 'all' | DeedTitleRecord['category'];

const MAP_ROADS: Array<[string, string]> = [
  ['reg-valen', 'reg-solis'],
  ['reg-valen', 'reg-redwood'],
  ['reg-valen', 'reg-frost'],
  ['reg-redwood', 'reg-greymoor'],
  ['reg-valen', 'reg-qadir'],
  ['reg-solis', 'reg-qadir'],
];

export const RenownTab: React.FC<{
  themeMode: LedgerThemeMode;
  profile: PersonalProfile;
  onEquipTitle: (titleName: string) => void;
  onLocateOnMap: (label: string, x: number, z: number) => void;
}> = ({ themeMode, profile, onEquipTitle, onLocateOnMap }) => {
  const t = getTheme(themeMode);
  const [selectedRegionId, setSelectedRegionId] = useState<string>(
    profile.regionalRenown[0]?.id || '',
  );
  const [heatmapMode, setHeatmapMode] = useState<HeatmapMode>('combined');
  const [titleFilter, setTitleFilter] = useState<TitleFilter>('all');

  const selectedRegion: RegionalRecognition | undefined = useMemo(
    () =>
      profile.regionalRenown.find((r) => r.id === selectedRegionId) ||
      profile.regionalRenown[0],
    [profile.regionalRenown, selectedRegionId],
  );

  const regionById = useMemo(() => {
    const map = new Map<string, RegionalRecognition>();
    profile.regionalRenown.forEach((r) => map.set(r.id, r));
    return map;
  }, [profile.regionalRenown]);

  const totalStanding = Math.max(1, profile.fame + profile.notoriety);
  const famePct = Math.round((profile.fame / totalStanding) * 100);
  const notorietyPct = 100 - famePct;

  const visibleTitles = useMemo(
    () =>
      profile.deedTitles.filter((dt) =>
        titleFilter === 'all' ? true : dt.category === titleFilter,
      ),
    [profile.deedTitles, titleFilter],
  );

  const isSlate = themeMode === 'slate';

  const getHeatVisual = (reg: RegionalRecognition) => {
    const notorietyDominant = reg.notoriety >= reg.renown * 0.55 && reg.notoriety > 25;

    if (heatmapMode === 'fame') {
      const intensity = Math.min(1, reg.renown / 650);
      return {
        color: '#2E8555',
        accent: '#52C48A',
        radius: 5 + intensity * 12,
        opacity: 0.14 + intensity * 0.44,
        badge: `${reg.renown} Fame`,
      };
    }

    if (heatmapMode === 'notoriety') {
      const intensity = Math.min(1, reg.notoriety / 120);
      return {
        color: '#B83A3A',
        accent: '#F06A6A',
        radius: reg.notoriety === 0 ? 3.5 : 5.5 + intensity * 12,
        opacity: reg.notoriety === 0 ? 0.08 : 0.18 + intensity * 0.5,
        badge: `${reg.notoriety} Infamy`,
      };
    }

    const total = reg.renown + reg.notoriety * 2.5;
    const intensity = Math.min(1, total / 700);
    return {
      color: notorietyDominant ? '#B83A3A' : reg.renown >= 350 ? '#C4964C' : '#2E8555',
      accent: notorietyDominant ? '#F06A6A' : reg.renown >= 350 ? '#E4BC6E' : '#52C48A',
      radius: 5.5 + intensity * 12,
      opacity: 0.18 + intensity * 0.45,
      badge: notorietyDominant ? 'Infamous' : reg.tier.split('·')[1]?.trim() || reg.tier,
    };
  };

  return (
    <div className="flex-1 flex flex-col min-h-0">
      {/* Sub-header Bar */}
      <div className={`px-5 h-10 shrink-0 flex items-center justify-between gap-3 ${t.subTabBar}`}>
        <div className="flex items-center gap-2">
          <Award className="w-4 h-4 text-[#C4964C]" />
          <span className={`text-xs font-semibold ${t.textPrimary}`}>
            Personal Renown, Regional Standing &amp; Deed Titles
          </span>
        </div>
        <div className="flex items-center gap-2 text-[11px]">
          <span className={t.textMuted}>Equipped Title:</span>
          <span className="font-semibold text-[#C4964C]">{profile.activeTitle}</span>
        </div>
      </div>

      <div className="flex-1 overflow-y-auto p-5">
        <div className="max-w-6xl mx-auto space-y-5">
          {/* TIER 1: Crown Hero Renown Summary + Flush 4-Metric KPI Strip */}
          <section className={`rounded-lg overflow-hidden ${t.heroCard}`}>
            <div className="px-5 py-4">
              <div className="flex flex-wrap items-center justify-between gap-3 mb-3">
                <div>
                  <div className={`text-[10px] uppercase tracking-widest font-semibold ${t.textMuted}`}>
                    Public Standing &amp; Reputation Balance
                  </div>
                  <h2 className={`text-xl font-semibold mt-0.5 flex items-center gap-2 ${t.heading}`}>
                    <Crown className="w-4 h-4 text-[#C4964C]" />
                    {profile.activeTitle}
                  </h2>
                </div>
                <span className={`text-[11px] ${t.textMuted}`}>
                  Deed-earned recognition · {profile.regionalRenown.filter((r) => r.renown >= 100).length} of {profile.regionalRenown.length} regions aware of your name
                </span>
              </div>

              {/* Fame vs. Notoriety Alignment Bar */}
              <div className="flex items-center justify-between text-[11px] mb-1.5">
                <span className="font-semibold text-[#2E8555] flex items-center gap-1">
                  <Shield className="w-3.5 h-3.5" />
                  Heroic Fame ({famePct}%)
                </span>
                <span className="font-semibold text-[#B83A3A] flex items-center gap-1">
                  Notoriety / Infamy ({notorietyPct}%)
                  <Flame className="w-3.5 h-3.5" />
                </span>
              </div>
              <div className={`h-2.5 rounded-full overflow-hidden flex ${t.progressTrack}`}>
                <div
                  className="bg-gradient-to-r from-[#2E8555] to-[#52B87D] transition-all"
                  style={{ width: `${famePct}%` }}
                />
                <div
                  className="bg-gradient-to-r from-[#D45B5B] to-[#9E2B2B] transition-all"
                  style={{ width: `${notorietyPct}%` }}
                />
              </div>
            </div>

            {/* Flush Bottom KPI Band (Single-Elevation) */}
            <div className={`grid grid-cols-2 lg:grid-cols-4 divide-y sm:divide-y-0 sm:divide-x ${t.divider} ${t.heroStrip}`}>
              <div className="px-5 py-3.5">
                <div className={`text-[10px] uppercase tracking-wider font-semibold ${t.textMuted}`}>
                  Total Renown
                </div>
                <div className="text-xl font-bold font-mono tabular-nums text-[#C4964C] mt-0.5">
                  {profile.renown.toLocaleString()}
                </div>
                <div className={`text-[10px] mt-0.5 ${t.textMuted}`}>
                  Combined realm recognition
                </div>
              </div>

              <div className="px-5 py-3.5">
                <div className={`text-[10px] uppercase tracking-wider font-semibold ${t.textMuted}`}>
                  Heroic Fame
                </div>
                <div className="text-xl font-bold font-mono tabular-nums text-[#2E8555] mt-0.5">
                  {profile.fame.toLocaleString()}
                </div>
                <div className={`text-[10px] mt-0.5 ${t.textMuted}`}>
                  Defense, treaties &amp; civic works
                </div>
              </div>

              <div className="px-5 py-3.5">
                <div className={`text-[10px] uppercase tracking-wider font-semibold ${t.textMuted}`}>
                  Notoriety / Infamy
                </div>
                <div className="text-xl font-bold font-mono tabular-nums text-[#B83A3A] mt-0.5">
                  {profile.notoriety.toLocaleString()}
                </div>
                <div className={`text-[10px] mt-0.5 ${t.textMuted}`}>
                  Sieges, blockades &amp; covert ops
                </div>
              </div>

              <div className="px-5 py-3.5">
                <div className={`text-[10px] uppercase tracking-wider font-semibold ${t.textMuted}`}>
                  Unlocked Titles
                </div>
                <div className={`text-xl font-bold font-mono tabular-nums mt-0.5 ${t.textPrimary}`}>
                  {profile.deedTitles.length}
                </div>
                <div className={`text-[10px] mt-0.5 ${t.textMuted}`}>
                  Cosmetic regional &amp; deed tracks
                </div>
              </div>
            </div>
          </section>

          {/* 2. INTERACTIVE WORLD RENOWN WORKBENCH ATLAS + SELECTED REGION DOSSIER */}
          <section className="grid grid-cols-1 lg:grid-cols-12 gap-5">
            {/* Regional Recognition List (Renown Atlas map removed for now) */}
            {profile.regionalRenown.length === 0 && (
              <div className={`lg:col-span-12 rounded-lg p-6 text-center text-xs ${t.card} ${t.textSecondary}`}>
                No regional renown recorded yet. Deeds and diplomacy across the world will build your standing.
              </div>
            )}
            {/* Right: Selected Region Crown Dossier */}
            {selectedRegion && (
              <div className={`lg:col-span-12 rounded-lg overflow-hidden flex flex-col justify-between ${t.heroCard}`}>
                <div className="p-5 space-y-4">
                  <div className="flex items-start justify-between gap-3">
                    <div>
                      <div className={`text-[10px] uppercase tracking-widest font-semibold flex items-center gap-1.5 ${t.textMuted}`}>
                        <span>{selectedRegion.realmName}</span>
                        <span>·</span>
                        <span
                          className={
                            selectedRegion.notoriety >= selectedRegion.renown * 0.55 &&
                            selectedRegion.notoriety > 25
                              ? 'text-[#D15656]'
                              : 'text-[#C4964C]'
                          }
                        >
                          {selectedRegion.tier}
                        </span>
                      </div>
                      <h3 className={`text-xl font-semibold mt-0.5 ${t.heading}`}>
                        {selectedRegion.region}
                      </h3>
                    </div>

                    <button
                      type="button"
                      onClick={() =>
                        onLocateOnMap(
                          selectedRegion.region,
                          selectedRegion.worldCoords.x,
                          selectedRegion.worldCoords.z,
                        )
                      }
                      className={`px-3 py-1.5 text-xs rounded-md flex items-center gap-1.5 shrink-0 ${t.btnPrimary}`}
                    >
                      <MapPin className="w-3.5 h-3.5" />
                      Jump on Map
                    </button>
                  </div>

                  {/* Known Locally As */}
                  <div className={`pt-3 border-t ${t.divider}`}>
                    <div className="flex items-center justify-between gap-2">
                      <span className={`text-[10px] uppercase tracking-wider font-semibold ${t.textMuted}`}>
                        Known Locally As
                      </span>
                      <button
                        type="button"
                        onClick={() => onEquipTitle(selectedRegion.title)}
                        disabled={profile.activeTitle === selectedRegion.title}
                        className={`text-[10px] font-semibold px-2 py-0.5 rounded transition-colors ${
                          profile.activeTitle === selectedRegion.title
                            ? 'text-[#2E8555] cursor-default'
                            : 'bg-[#C4964C]/20 text-[#C4964C] hover:bg-[#C4964C] hover:text-[#141008]'
                        }`}
                      >
                        {profile.activeTitle === selectedRegion.title ? '✓ Equipped' : 'Equip Title'}
                      </button>
                    </div>
                    <div className={`text-base font-semibold mt-0.5 ${t.heading}`}>
                      “{selectedRegion.title}”
                    </div>
                    <p className={`text-xs mt-1 leading-relaxed ${t.textSecondary}`}>
                      {selectedRegion.perception}
                    </p>
                  </div>

                  {/* Regional Renown vs. Notoriety Bars */}
                  <div className="space-y-2.5">
                    <div>
                      <div className="flex items-center justify-between text-xs mb-1">
                        <span className={`font-medium ${t.textSecondary}`}>Regional Fame</span>
                        <span className="font-mono font-bold text-[#2E8555] tabular-nums">
                          {selectedRegion.renown}
                        </span>
                      </div>
                      <div className={`h-2 rounded-full overflow-hidden ${t.progressTrack}`}>
                        <div
                          className="h-full bg-[#2E8555] rounded-full transition-all"
                          style={{ width: `${Math.min(100, Math.round((selectedRegion.renown / 700) * 100))}%` }}
                        />
                      </div>
                    </div>

                    <div>
                      <div className="flex items-center justify-between text-xs mb-1">
                        <span className={`font-medium ${t.textSecondary}`}>Regional Infamy</span>
                        <span className="font-mono font-bold text-[#B83A3A] tabular-nums">
                          {selectedRegion.notoriety}
                        </span>
                      </div>
                      <div className={`h-2 rounded-full overflow-hidden ${t.progressTrack}`}>
                        <div
                          className="h-full bg-[#B83A3A] rounded-full transition-all"
                          style={{ width: `${Math.min(100, Math.round((selectedRegion.notoriety / 150) * 100))}%` }}
                        />
                      </div>
                    </div>
                  </div>

                  {/* Notable Regional Deeds */}
                  <div>
                    <div className={`text-[10px] uppercase tracking-wider font-semibold mb-1.5 ${t.textMuted}`}>
                      Deeds Remembered Here
                    </div>
                    <ul className="space-y-1.5">
                      {selectedRegion.notableDeeds.map((deed) => (
                        <li
                          key={deed}
                          className={`text-xs flex items-start gap-2 ${t.textPrimary}`}
                        >
                          <Sparkles className="w-3.5 h-3.5 text-[#C4964C] shrink-0 mt-0.5" />
                          <span>{deed}</span>
                        </li>
                      ))}
                    </ul>
                  </div>
                </div>

                {/* Flush Bottom Quick Region Switcher */}
                <div className={`px-5 py-3 ${t.heroStrip}`}>
                  <div className={`text-[10px] uppercase tracking-wider font-semibold mb-2 ${t.textMuted}`}>
                    Quick-Switch Region
                  </div>
                  <div className="flex flex-wrap gap-1.5">
                    {profile.regionalRenown.map((reg) => {
                      const active = reg.id === selectedRegion.id;
                      return (
                        <button
                          key={reg.id}
                          type="button"
                          onClick={() => setSelectedRegionId(reg.id)}
                          className={`px-2 py-1 text-[11px] rounded font-medium transition-colors ${
                            active
                              ? 'bg-[#C4964C] text-[#141008] font-semibold'
                              : `${t.badgeNeutral} hover:border-[#C4964C]`
                          }`}
                        >
                          {reg.region}
                        </button>
                      );
                    })}
                  </div>
                </div>
              </div>
            )}
          </section>

          {/* TIER 3: Quiet Supporting Catalog — DEED-QUALIFIED TITLES */}
          <section className={`rounded-lg overflow-hidden ${t.referenceCard}`}>
            <div className={`px-5 py-3.5 flex flex-wrap items-center justify-between gap-3 border-b ${t.divider}`}>
              <div>
                <h3 className={`text-sm font-semibold flex items-center gap-2 ${t.heading}`}>
                  <Award className="w-4 h-4 text-[#C4964C]" />
                  Deed-Qualified Titles Catalog
                </h3>
                <p className={`text-[11px] mt-0.5 ${t.textMuted}`}>
                  Earned purely from recorded world deeds across heroic, slayer, and infamy tracks (no hidden combat bonuses).
                </p>
              </div>

              <div className={`flex items-center gap-1 p-0.5 rounded-md ${t.well}`}>
                {(
                  [
                    ['all', 'All Tracks'],
                    ['heroic', 'Heroic'],
                    ['slayer', 'Slayer'],
                    ['criminal', 'Infamy'],
                  ] as const
                ).map(([cat, label]) => (
                  <button
                    key={cat}
                    type="button"
                    onClick={() => setTitleFilter(cat)}
                    className={`px-2.5 py-1 text-[11px] font-semibold rounded transition-colors ${
                      titleFilter === cat
                        ? 'bg-[#C4964C] text-[#141008]'
                        : `${t.textSecondary} opacity-80 hover:opacity-100`
                    }`}
                  >
                    {label}
                  </button>
                ))}
              </div>
            </div>

            <div className={`grid grid-cols-1 md:grid-cols-2 divide-y md:divide-y-0 ${t.divider}`}>
              {visibleTitles.map((dt, idx) => {
                const isEquipped = profile.activeTitle === dt.name;
                const pct = Math.min(100, Math.round((dt.progress / dt.nextThreshold) * 100));
                const Icon =
                  dt.category === 'heroic'
                    ? Shield
                    : dt.category === 'slayer'
                      ? Swords
                      : Skull;
                const accent =
                  dt.category === 'heroic'
                    ? '#2E8555'
                    : dt.category === 'slayer'
                      ? '#C4964C'
                      : '#B83A3A';

                return (
                  <div
                    key={dt.id}
                    className={`p-4 transition-colors border-b ${t.divider} ${
                      idx % 2 === 0 ? 'md:border-r' : ''
                    } ${isEquipped ? 'bg-[#C4964C]/8' : ''}`}
                  >
                    <div className="flex items-start justify-between gap-3">
                      <div className="flex items-start gap-2.5 min-w-0">
                        <div
                          className="w-8 h-8 rounded-md flex items-center justify-center shrink-0 mt-0.5"
                          style={{ backgroundColor: `${accent}20`, color: accent }}
                        >
                          <Icon className="w-4 h-4" />
                        </div>
                        <div className="min-w-0">
                          <div className="flex items-center gap-2 flex-wrap">
                            <h4 className={`text-sm font-semibold ${t.textPrimary}`}>
                              {dt.name}
                            </h4>
                            <span className={`text-[10px] font-mono tabular-nums ${t.textMuted}`}>
                              Rank {dt.rank}/{dt.maxRank}
                            </span>
                          </div>
                          <div className={`text-[11px] mt-0.5 ${t.textMuted}`}>
                            {dt.criterion}
                          </div>
                        </div>
                      </div>

                      <button
                        type="button"
                        disabled={isEquipped}
                        onClick={() => onEquipTitle(dt.name)}
                        className={`px-3 py-1.5 text-xs rounded-md flex items-center gap-1 shrink-0 transition-colors ${
                          isEquipped
                            ? 'bg-[#2E8555] text-white font-semibold cursor-default'
                            : t.btnSecondary
                        }`}
                      >
                        {isEquipped ? (
                          <>
                            <Check className="w-3.5 h-3.5" />
                            Equipped
                          </>
                        ) : (
                          'Equip Title'
                        )}
                      </button>
                    </div>

                    <p className={`text-xs mt-2.5 ${t.textSecondary}`}>{dt.description}</p>

                    <div className="mt-3">
                      <div className="flex items-center justify-between text-[11px] mb-1">
                        <span className={t.textMuted}>
                          Next Rank:{' '}
                          <span className={`font-semibold ${t.textPrimary}`}>
                            {dt.nextRankName || 'Max Rank'}
                          </span>
                        </span>
                        <span className="font-mono tabular-nums font-semibold" style={{ color: accent }}>
                          {dt.progress.toLocaleString()} / {dt.nextThreshold.toLocaleString()}
                        </span>
                      </div>
                      <div className={`h-1.5 rounded-full overflow-hidden ${t.progressTrack}`}>
                        <div
                          className="h-full rounded-full transition-all"
                          style={{ width: `${pct}%`, backgroundColor: accent }}
                        />
                      </div>
                    </div>
                  </div>
                );
              })}
            </div>
          </section>
        </div>
      </div>
    </div>
  );
};
