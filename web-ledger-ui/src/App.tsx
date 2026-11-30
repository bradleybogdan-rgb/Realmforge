import React, { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import {
  AlertTriangle,
  Award,
  Castle,
  ChevronRight,
  Coins,
  Crown,
  FastForward,
  Flame,
  Handshake,
  Layers,
  Map as MapIcon,
  Minus,
  Moon,
  Plus,
  ScrollText,
  Shield,
  Sun,
  Swords,
  Trees,
  Truck,
} from 'lucide-react';
import { HoldCustomizerStudio } from './components/HoldCustomizerStudio';
import { UnitCustomizerStudio } from './components/UnitCustomizerStudio';
import { AscendanciesMuralTab } from './components/ledger/AscendanciesMuralTab';
import { DiplomacyTab, type DiplomaticDecreeOp } from './components/ledger/DiplomacyTab';
import { EconomyTab } from './components/ledger/EconomyTab';
import { HeraldryShield } from './components/ledger/HeraldryShield';
import { MilitaryTab } from './components/ledger/MilitaryTab';
import {
  ChronicleTab,
  FaithTab,
} from './components/ledger/PactsAndChronicle';
import { RealmTab } from './components/ledger/RealmTab';
import { RenownTab } from './components/ledger/RenownTab';
import { getTheme } from './components/ledger/themeTokens';
import { XaeroWorldMapModal } from './components/ledger/XaeroWorldMapModal';
import {
  FAITHS,
  INFRASTRUCTURE_TREES,
  INITIAL_BATTALIONS,
  INITIAL_CHRONICLE,
  INITIAL_CONVOYS,
  INITIAL_HOLDINGS,
  INITIAL_KINGDOM,
  INITIAL_MARKET_STOCK,
  INITIAL_MEMBERS,
  INITIAL_PERSONAL_PROFILE,
  INITIAL_REALMS,
  INITIAL_REGIMENTS,
  INITIAL_VILLAGES,
  KINGDOM_DIRECTIVES,
  PRIMARY_TRADITIONS,
  SECONDARY_TRADITIONS,
} from './data/ledgerMockData';
import {
  INITIAL_DOCTRINE_TEMPLATES,
  INITIAL_GARRISON_TEMPLATES,
} from './data/unitGearCatalog';
import { HOLD_TIERS } from './data/holdCatalog';
import * as ledgerApi from './api/ledgerClient';
import { defaultFormationForClass } from './components/ledger/BattalionFormationCanvas';
import type {
  BattalionFormationPreset,
  BattalionRecord,
  BattalionRegimentPlacement,
  BattalionSpecializationId,
  ChronicleEntry,
  DiplomacySubTab,
  DoctrineTemplate,
  EconomySubTab,
  ForeignRealm,
  GarrisonTemplate,
  HoldingRecord,
  InfraCategoryId,
  KingdomDirectiveId,
  LedgerThemeMode,
  LedgerTopTab,
  MarketCommodity,
  MilitarySubTab,
  PersonalProfile,
  RealmSubTab,
  RegimentRecord,
  RegimentStatus,
  RibbonMetricId,
  TradeConvoy,
  VillageRecord,
} from './types/ledger';

const RIBBON_STORAGE_KEY = 'realmforge_ledger_ribbon_v1';
const DEFAULT_RIBBON: RibbonMetricId[] = [
  'treasury',
  'holds',
  'battalions',
  'regiments',
  'convoys',
  'wars',
  'renown',
];

type RibbonCategory = 'Realm' | 'Economy' | 'Military' | 'Diplomacy' | 'Personal';

const RIBBON_CATALOG: Array<{
  category: RibbonCategory;
  items: Array<{ id: RibbonMetricId; label: string; desc: string }>;
}> = [
  {
    category: 'Realm',
    items: [
      { id: 'holds', label: 'Controlled Holds', desc: 'Total owned holds' },
      { id: 'villages', label: 'Bound Villages', desc: 'Villages within 512m influence' },
    ],
  },
  {
    category: 'Economy',
    items: [
      { id: 'treasury', label: 'Treasury & Net/Cyc', desc: 'Liquid emeralds + auto-deposit rate' },
      { id: 'convoys', label: 'Active Convoys', desc: 'Dispatched trade wagons' },
    ],
  },
  {
    category: 'Military',
    items: [
      { id: 'battalions', label: 'Battalions', desc: 'Active combined-arms battalions' },
      { id: 'regiments', label: 'Regiments', desc: 'Standing regiment cap' },
      { id: 'disorganized', label: 'Disorganized Alerts', desc: 'Regiments with withdrawal stacks' },
      { id: 'wars', label: 'Active Wars', desc: 'Ongoing hostilities' },
    ],
  },
  {
    category: 'Diplomacy',
    items: [{ id: 'vassals', label: 'Sworn Vassals', desc: 'Tributary vassal realms' }],
  },
  {
    category: 'Personal',
    items: [
      { id: 'renown', label: 'Total Renown', desc: 'Personal fame & legacy score' },
      { id: 'notoriety', label: 'Notoriety / Infamy', desc: 'Infamy standing' },
      { id: 'faith', label: 'Sworn Faith', desc: 'Active religion & devotion' },
    ],
  },
];

function loadSavedRibbon(): RibbonMetricId[] {
  try {
    const raw = localStorage.getItem(RIBBON_STORAGE_KEY);
    if (raw) {
      const parsed = JSON.parse(raw) as RibbonMetricId[];
      if (Array.isArray(parsed) && parsed.length > 0) return parsed;
    }
  } catch {
    // Fallback
  }
  return DEFAULT_RIBBON;
}

/** Ribbon metric pill that reveals a subtle '-' remove button after hovering ~650ms */
const RibbonChip: React.FC<{
  id: RibbonMetricId;
  hoverClass: string;
  dividerClass: string;
  onClick: () => void;
  onRemove: () => void;
  children: React.ReactNode;
}> = ({ hoverClass, dividerClass, onClick, onRemove, children }) => {
  const [showRemove, setShowRemove] = useState(false);
  const timerRef = useRef<number | null>(null);

  const handleEnter = () => {
    timerRef.current = window.setTimeout(() => setShowRemove(true), 650);
  };
  const handleLeave = () => {
    if (timerRef.current) window.clearTimeout(timerRef.current);
    timerRef.current = null;
    setShowRemove(false);
  };

  useEffect(() => {
    return () => {
      if (timerRef.current) window.clearTimeout(timerRef.current);
    };
  }, []);

  return (
    <div
      onMouseEnter={handleEnter}
      onMouseLeave={handleLeave}
      className={`relative flex items-center pr-2.5 border-r last:border-r-0 ${dividerClass}`}
    >
      <button
        type="button"
        onClick={onClick}
        className={`flex items-center gap-1.5 px-2 py-1 rounded transition-colors font-mono tabular-nums whitespace-nowrap ${hoverClass}`}
      >
        {children}
      </button>
      {showRemove && (
        <button
          type="button"
          onClick={(e) => {
            e.stopPropagation();
            onRemove();
          }}
          title="Remove from top bar"
          className="ml-0.5 w-4 h-4 rounded-full bg-[#96302D] text-[#FFF4F4] hover:bg-[#B03A36] flex items-center justify-center transition-colors shadow-xs"
        >
          <Minus className="w-2.5 h-2.5" />
        </button>
      )}
    </div>
  );
};

export default function App() {
  const [themeMode, setThemeMode] = useState<LedgerThemeMode>('vellum');
  const [topTab, setTopTab] = useState<LedgerTopTab>('realm');
  const [realmSub, setRealmSub] = useState<RealmSubTab>('holdings');
  const [economySub, setEconomySub] = useState<EconomySubTab>('convoys');
  const [militarySub, setMilitarySub] = useState<MilitarySubTab>('battalions');
  const [diplomacySub, setDiplomacySub] = useState<DiplomacySubTab>('realms');
  const [selectedHoldId, setSelectedHoldId] = useState<string | null>(null);
  const [selectedBattalionId, setSelectedBattalionId] = useState<string | null>(null);
  const [selectedRegimentId, setSelectedRegimentId] = useState<string | null>(null);
  const [musterHoldTargetId, setMusterHoldTargetId] = useState<string | null>(null);
  const [xaeroMapOpen, setXaeroMapOpen] = useState(false);
  const [xaeroFocusTarget, setXaeroFocusTarget] = useState<{
    label: string;
    x: number;
    z: number;
  } | null>(null);

  // Customizable Ribbon state
  const [pinnedMetrics, setPinnedMetrics] = useState<RibbonMetricId[]>(loadSavedRibbon);
  const [addMenuOpen, setAddMenuOpen] = useState(false);
  const [activeMenuCat, setActiveMenuCat] = useState<RibbonCategory>('Realm');

  useEffect(() => {
    try {
      localStorage.setItem(RIBBON_STORAGE_KEY, JSON.stringify(pinnedMetrics));
    } catch {
      // Ignore storage errors
    }
  }, [pinnedMetrics]);

  // Interactive Ledger State (zero mock starter data when running embedded in Minecraft!)
  const embedded = ledgerApi.isEmbeddedLedger();
  const [hasKingdom, setHasKingdom] = useState<boolean>(!embedded);
  const [foundingCost, setFoundingCost] = useState<number>(300);
  const [kingdom, setKingdom] = useState(() =>
    embedded
      ? {
          name: 'No Kingdom Founded',
          color: '#8E9EAD',
          heraldry: {
            pattern: 'chevron' as const,
            primary: '#1F4E5F',
            secondary: '#D4AF37',
            charge: 'crown' as const,
            chargeColor: '#F8F1E3',
          },
          culture: '',
          cultureName: 'None',
          majorTraditionId: '',
          minorTraditionId: '',
          majorTradition: 'None',
          minorTradition: 'None',
          treasury: 0,
          charterSupportCount: 0,
          charterRequired: 3,
          directive: 'manual' as KingdomDirectiveId,
        }
      : INITIAL_KINGDOM,
  );
  const [members, setMembers] = useState(embedded ? [] : INITIAL_MEMBERS);
  const [holdings, setHoldings] = useState<HoldingRecord[]>(embedded ? [] : INITIAL_HOLDINGS);
  const [villages, setVillages] = useState<VillageRecord[]>(embedded ? [] : INITIAL_VILLAGES);
  const [marketStock, setMarketStock] = useState<MarketCommodity[]>(embedded ? [] : INITIAL_MARKET_STOCK);
  const [convoys, setConvoys] = useState<TradeConvoy[]>(embedded ? [] : INITIAL_CONVOYS);
  const [battalions, setBattalions] = useState<BattalionRecord[]>(embedded ? [] : INITIAL_BATTALIONS);
  const [regiments, setRegiments] = useState<RegimentRecord[]>(embedded ? [] : INITIAL_REGIMENTS);
  const [regimentTemplates, setRegimentTemplates] = useState<DoctrineTemplate[]>(
    embedded ? [] : INITIAL_DOCTRINE_TEMPLATES,
  );
  const [garrisonTemplates, setGarrisonTemplates] = useState<GarrisonTemplate[]>(
    embedded ? [] : INITIAL_GARRISON_TEMPLATES,
  );
  const [workshopUrl, setWorkshopUrl] = useState<string | null>(null);
  const [realms, setRealms] = useState<ForeignRealm[]>(embedded ? [] : INITIAL_REALMS);
  const [personalProfile, setPersonalProfile] = useState<PersonalProfile>(
    embedded
      ? {
          renown: 0,
          fame: 0,
          notoriety: 0,
          activeTitle: '',
          activeFaithId: '',
          faithPiety: 0,
          regionalRenown: [],
          deedTitles: [],
        }
      : INITIAL_PERSONAL_PROFILE,
  );
  const [chronicle, setChronicle] = useState<ChronicleEntry[]>(embedded ? [] : INITIAL_CHRONICLE);

  // Embedded Customize Hold / Regiment / Garrison Studios
  const [customizingHold, setCustomizingHold] = useState<HoldingRecord | null>(null);
  const [unitCustomizer, setUnitCustomizer] = useState<{
    mode: 'regiment' | 'garrison';
    templateId?: string;
    targetHoldId?: string;
    targetRegimentId?: string;
  } | null>(null);
  const [toast, setToast] = useState<string | null>(null);

  const notify = useCallback((msg: string) => {
    setToast(msg);
    window.setTimeout(() => {
      setToast((prev) => (prev === msg ? null : prev));
    }, 3000);
  }, []);

  const applySnapshot = useCallback((snap: any) => {
    if (!snap || typeof snap !== 'object') return;
    const coerceTier = (raw: any): 1 | 2 | 3 | 4 => {
      if (typeof raw === 'number' && raw >= 1 && raw <= 4) return raw as 1 | 2 | 3 | 4;
      if (typeof raw === 'string') {
        const m = raw.match(/[1-4]/);
        if (m) return Number(m[0]) as 1 | 2 | 3 | 4;
      }
      return 1;
    };
    const validPersonalities = new Set([
      'mercantile_hegemon',
      'iron_raider',
      'fortress_isolationist',
      'shadow_schemer',
      'feudal_suzerain',
    ]);
    const defaultHeraldry = {
      pattern: 'chevron' as const,
      primary: '#1F4E5F',
      secondary: '#D4AF37',
      charge: 'crown' as const,
      chargeColor: '#F8F1E3',
    };
    if (snap.kingdom) {
      setKingdom((prev) => ({
        ...prev,
        ...snap.kingdom,
        color: snap.kingdom.color || snap.kingdom.rgbColor || prev.color || '#C8A24A',
        cultureName:
          snap.kingdom.cultureName ||
          (snap.kingdom.culture
            ? String(snap.kingdom.culture).charAt(0).toUpperCase() + String(snap.kingdom.culture).slice(1)
            : prev.cultureName),
        heraldry:
          snap.kingdom.heraldry && typeof snap.kingdom.heraldry === 'object'
            ? { ...defaultHeraldry, ...snap.kingdom.heraldry }
            : prev.heraldry,
      }));
    }
    if (typeof snap.hasKingdom === 'boolean') setHasKingdom(snap.hasKingdom);
    if (typeof snap.foundingCost === 'number') setFoundingCost(snap.foundingCost);
    if (Array.isArray(snap.members)) setMembers(snap.members);
    if (Array.isArray(snap.holdings)) {
      setHoldings(
        snap.holdings.map((h: any, idx: number) => ({
          id: String(h?.id ?? `hold-${idx}`),
          name: String(h?.name ?? `Hold ${idx + 1}`),
          isCapital: Boolean(h?.isCapital),
          tier: coerceTier(h?.tier),
          culture: String(h?.culture || 'crownward'),
          coords: h?.coords && typeof h.coords === 'object' ? { x: Number(h.coords.x) || 0, z: Number(h.coords.z) || 0 } : { x: 0, z: 0 },
          biomeLabel: String(h?.biomeLabel || 'overworld'),
          grossIncome: Number(h?.grossIncome) || 0,
          upkeep: Number(h?.upkeep) || 0,
          garrisonStrength: Number(h?.garrisonStrength) || 0,
          garrisonCap: Number(h?.garrisonCap) || 30,
          garrisonTemplateId: h?.garrisonTemplateId,
          development: Number(h?.development) || 1,
          blockaded: Boolean(h?.blockaded),
          hasCustomBlueprint: Boolean(h?.hasCustomBlueprint),
          underConstruction: h?.underConstruction,
          infrastructure: Array.isArray(h?.infrastructure) ? h.infrastructure : [],
        })),
      );
    }
    if (Array.isArray(snap.villages)) setVillages(snap.villages);
    if (Array.isArray(snap.marketStock)) setMarketStock(snap.marketStock);
    if (Array.isArray(snap.convoys)) setConvoys(snap.convoys);
    if (Array.isArray(snap.battalions)) setBattalions(snap.battalions);
    if (Array.isArray(snap.regiments)) setRegiments(snap.regiments);
    if (Array.isArray(snap.regimentTemplates)) setRegimentTemplates(snap.regimentTemplates);
    if (Array.isArray(snap.garrisonTemplates)) setGarrisonTemplates(snap.garrisonTemplates);
    if (Array.isArray(snap.realms)) {
      setRealms(
        snap.realms.map((r: any, idx: number) => ({
          id: String(r?.id ?? `realm-${idx}`),
          name: String(r?.name ?? `Realm ${idx + 1}`),
          color: String(r?.color || '#5C7FA3'),
          heraldry: r?.heraldry && typeof r.heraldry === 'object' ? { ...defaultHeraldry, ...r.heraldry } : defaultHeraldry,
          culture: String(r?.culture || 'Crownward'),
          personalityId: validPersonalities.has(r?.personalityId) ? r.personalityId : 'feudal_suzerain',
          majorTraditionId: String(r?.majorTraditionId || 'iron_roads'),
          minorTraditionId: String(r?.minorTraditionId || 'master_masons'),
          relation: r?.relation || 'NEUTRAL',
          score: Number(r?.score) || 0,
          giftCooldownCycles: Number(r?.giftCooldownCycles) || 0,
          giftGoodwill: Number(r?.giftGoodwill) || 0,
          tradeGoodwill: Number(r?.tradeGoodwill) || 0,
          subsidyGoodwill: Number(r?.subsidyGoodwill) || 0,
          atWarWith: Array.isArray(r?.atWarWith) ? r.atWarWith : [],
          troops: Number(r?.troops) || 0,
          holdingsCount: Number(r?.holdingsCount) || 1,
          treasury: Number(r?.treasury) || 1000,
          netIncome: Number(r?.netIncome) || 100,
          warFatigue: Number(r?.warFatigue) || 0,
          capitalName: String(r?.capitalName || `${r?.name || 'Realm'} Keep`),
          capitalUnderSiege: Boolean(r?.capitalUnderSiege),
          embargoed: Boolean(r?.embargoed),
          marqueActive: Boolean(r?.marqueActive),
          subsidized: Boolean(r?.subsidized),
          intelRevealed: Boolean(r?.intelRevealed),
          blockaded: Boolean(r?.blockaded),
          allies: Array.isArray(r?.allies) ? r.allies : [],
          standings: Array.isArray(r?.standings) ? r.standings : [],
          territories: Array.isArray(r?.territories) ? r.territories : [],
        })),
      );
    }
    if (snap.personalProfile) {
      setPersonalProfile((prev) => ({
        ...prev,
        ...snap.personalProfile,
        activeFaithId: FAITHS.some((f) => f.id === snap.personalProfile.activeFaithId)
          ? snap.personalProfile.activeFaithId
          : prev.activeFaithId,
        regionalRenown: Array.isArray(snap.personalProfile.regionalRenown)
          ? snap.personalProfile.regionalRenown
          : prev.regionalRenown,
        deedTitles: Array.isArray(snap.personalProfile.deedTitles)
          ? snap.personalProfile.deedTitles
          : prev.deedTitles,
      }));
    }
    if (Array.isArray(snap.chronicle)) {
      setChronicle(
        snap.chronicle.map((c: any, idx: number) => ({
          id: String(c?.id ?? `ch-${idx}`),
          day: Number(c?.day) || 1,
          category: c?.category || 'realm',
          title: String(c?.title || 'Chronicle Entry'),
          detail: String(c?.detail || ''),
          tags: Array.isArray(c?.tags) && c.tags.length > 0 ? c.tags : [String(c?.category || 'Realm')],
          location: c?.location,
        })),
      );
    }
  }, []);

  const syncCall = useCallback(
    (action: () => Promise<any>) => {
      if (!ledgerApi.isEmbeddedLedger()) return;
      action()
        .then((res) => {
          if (res?.snapshot) applySnapshot(res.snapshot);
          if (res?.message) notify(res.message);
        })
        .catch((err) => {
          notify(err?.message || 'Ledger action failed');
        });
    },
    [applySnapshot, notify],
  );

  useEffect(() => {
    if (!ledgerApi.isEmbeddedLedger()) return;
    ledgerApi.ackReady();
    ledgerApi
      .fetchSnapshot()
      .then(applySnapshot)
      .catch(() => {
        // Fallback to initial state if server is still starting
      });
  }, [applySnapshot]);

  const addChronicle = useCallback(
    (
      category: ChronicleEntry['category'],
      title: string,
      detail: string,
      tags?: string[],
      location?: { label: string; x: number; z: number },
    ) => {
      const derivedTags =
        tags && tags.length > 0
          ? tags
          : [category.charAt(0).toUpperCase() + category.slice(1)];
      setChronicle((prev) => [
        {
          id: `ch-${Date.now()}`,
          day: 49,
          category,
          title,
          detail,
          tags: derivedTags,
          location,
        },
        ...prev,
      ]);
    },
    [],
  );

  // Derived Metrics
  const netCycle = useMemo(() => {
    const gross = holdings.reduce((s, h) => s + h.grossIncome, 0);
    const holdUpkeep = holdings.reduce((s, h) => s + h.upkeep, 0);
    const regUpkeep = regiments.reduce((s, r) => s + r.upkeepPerCycle, 0);
    const convoyEst = convoys.reduce((s, c) => s + Math.round(c.estimatedProfit * 0.45), 0);
    return gross + convoyEst - holdUpkeep - regUpkeep;
  }, [holdings, regiments, convoys]);

  const activeWarCount = useMemo(
    () => realms.filter((r) => r.relation === 'WAR').length,
    [realms],
  );
  const vassalCount = useMemo(
    () => realms.filter((r) => r.relation === 'VASSAL').length,
    [realms],
  );
  const disorganizedCount = useMemo(
    () => regiments.filter((r) => r.disorganizedStacks > 0).length,
    [regiments],
  );
  const boundVillageCount = useMemo(
    () => villages.filter((v) => v.status === 'within_influence').length,
    [villages],
  );
  const activeFaith =
    FAITHS.find((f) => f.id === personalProfile.activeFaithId) || FAITHS[0];

  // Map parity handler — opens native Xaero's World Map in-game when embedded!
  const handleLocateOnMap = useCallback(
    (label: string, x: number, z: number) => {
      if (ledgerApi.isEmbeddedLedger()) {
        ledgerApi
          .openXaeroMap({ label, x: Math.round(x), z: Math.round(z) })
          .then((res) => notify(res?.message || `Centered Xaero's World Map on ${label}`))
          .catch((err) => notify(err?.message || "Could not open Xaero's World Map"));
        return;
      }
      setXaeroFocusTarget({ label, x, z });
      setXaeroMapOpen(true);
    },
    [notify],
  );

  // Ribbon customization
  const toggleMetric = (id: RibbonMetricId) => {
    setPinnedMetrics((prev) =>
      prev.includes(id) ? prev.filter((x) => x !== id) : [...prev, id],
    );
  };

  // Handlers
  const handleBuildInfra = (holdId: string, category: InfraCategoryId) => {
    const hold = holdings.find((h) => h.id === holdId);
    const tree = INFRASTRUCTURE_TREES.find((t) => t.category === category);
    if (!hold || !tree || hold.blockaded) return;
    const maxSlots = (HOLD_TIERS[hold.tier] ?? HOLD_TIERS[1]).defaultSlots;
    if (hold.infrastructure.length >= maxSlots) {
      notify(`All ${maxSlots} infrastructure slots in ${hold.name} are occupied — deconstruct one first`);
      return;
    }
    if (hold.infrastructure.some((i) => i.category === category)) {
      notify(`${hold.name} already has ${tree.name} built`);
      return;
    }
    const cost = Math.round(tree.buildCost * 0.85); // Master Masons -15%
    if (kingdom.treasury < cost) {
      notify(`Requires ${cost} ◈ to construct ${tree.foundationName}`);
      return;
    }
    const newItem = {
      id: `inf-${Date.now()}`,
      category,
      name: tree.foundationName,
      level: 1,
      maxLevel: tree.maxLevel,
      effect: `${tree.foundationEffect} · Upgrade to Lv. 2 to pick Charter branch`,
      upgradeCost: Math.round(tree.buildCost * 1.1),
      investedCost: cost,
    };
    setKingdom((k) => ({ ...k, treasury: k.treasury - cost }));
    setHoldings((prev) =>
      prev.map((h) =>
        h.id !== holdId
          ? h
          : {
              ...h,
              grossIncome: h.grossIncome + (category === 'MARKET' || category === 'ADMIN' ? 20 : 10),
              garrisonCap: h.garrisonCap + (category === 'BARRACKS' ? 6 : 0),
              development: Math.min(100, h.development + 3),
              infrastructure: [...h.infrastructure, newItem],
            },
      ),
    );
    notify(`Constructed ${tree.foundationName} (Lv. 1) in ${hold.name} (-${cost} ◈)`);
    addChronicle(
      'realm',
      `${tree.foundationName} Built in ${hold.name}`,
      `Constructed Lv. 1 ${tree.name} foundation for ${cost} emeralds.`,
      ['Hold', hold.name, tree.name],
    );
  };

  const handleUpgradeInfra = (holdId: string, infraId: string, charterId?: string) => {
    const hold = holdings.find((h) => h.id === holdId);
    const inf = hold?.infrastructure.find((i) => i.id === infraId);
    if (!hold || !inf || inf.level >= inf.maxLevel || hold.blockaded) return;
    if (kingdom.treasury < inf.upgradeCost) {
      notify('Insufficient treasury emeralds');
      return;
    }
    const tree = INFRASTRUCTURE_TREES.find((t) => t.category === inf.category);
    const chosenCharter =
      inf.level === 1 && tree
        ? tree.charters.find((c) => c.id === charterId) || tree.charters[0]
        : tree?.charters.find((c) => c.id === inf.charterId);

    const nextLevel = inf.level + 1;
    const nextName = chosenCharter ? chosenCharter.name : inf.name;
    const nextEffect = chosenCharter
      ? `${chosenCharter.perLevelEffect} (Lv. ${nextLevel} Charter)`
      : inf.effect;

    setKingdom((k) => ({ ...k, treasury: k.treasury - inf.upgradeCost }));
    setHoldings((prev) =>
      prev.map((h) =>
        h.id !== holdId
          ? h
          : {
              ...h,
              grossIncome: h.grossIncome + 30,
              garrisonCap:
                h.garrisonCap +
                (inf.category === 'BARRACKS'
                  ? chosenCharter?.id === 'barracks_garrison'
                    ? 10
                    : 4
                  : 0),
              development: Math.min(100, h.development + 4),
              infrastructure: h.infrastructure.map((i) =>
                i.id === infraId
                  ? {
                      ...i,
                      name: nextName,
                      charterId: chosenCharter?.id ?? i.charterId,
                      charterName: chosenCharter?.name ?? i.charterName,
                      level: nextLevel,
                      effect: nextEffect,
                      upgradeCost: Math.round(i.upgradeCost * 1.35),
                      investedCost: i.investedCost + i.upgradeCost,
                    }
                  : i,
              ),
            },
      ),
    );
    notify(
      inf.level === 1 && chosenCharter
        ? `Specialized ${hold.name} ${tree?.name || inf.category} → ${chosenCharter.name} (Lv. 2)`
        : `Upgraded ${nextName} in ${hold.name} to Lv. ${nextLevel}`,
    );
    addChronicle(
      'realm',
      `${nextName} Expanded in ${hold.name}`,
      `Upgraded to level ${nextLevel} for ${inf.upgradeCost} emeralds.`,
      ['Hold', hold.name, nextName],
    );
  };

  const handleDeconstructInfra = (holdId: string, infraId: string) => {
    const hold = holdings.find((h) => h.id === holdId);
    const inf = hold?.infrastructure.find((i) => i.id === infraId);
    if (!hold || !inf || hold.blockaded) return;
    const salvage = Math.round(inf.investedCost * 0.5);
    setKingdom((k) => ({ ...k, treasury: k.treasury + salvage }));
    setHoldings((prev) =>
      prev.map((h) => {
        if (h.id !== holdId) return h;
        const garrisonLoss = inf.category === 'BARRACKS' ? Math.min(h.garrisonCap - 16, inf.level * 6) : 0;
        const nextCap = Math.max(16, h.garrisonCap - Math.max(0, garrisonLoss));
        return {
          ...h,
          grossIncome: Math.max(80, h.grossIncome - inf.level * 18),
          garrisonCap: nextCap,
          garrisonStrength: Math.min(h.garrisonStrength, nextCap),
          infrastructure: h.infrastructure.filter((i) => i.id !== infraId),
        };
      }),
    );
    notify(`Deconstructed ${inf.name} in ${hold.name} (+${salvage} ◈ salvaged · Slot freed)`);
    addChronicle(
      'realm',
      `${inf.name} Deconstructed in ${hold.name}`,
      `Cleared infrastructure slot and recovered ${salvage} emeralds in salvaged materials.`,
      ['Hold', hold.name, 'Infrastructure'],
    );
  };

  const handleReinforceHoldGarrison = (holdId: string) => {
    const hold = holdings.find((h) => h.id === holdId);
    if (!hold || hold.blockaded || hold.garrisonStrength >= hold.garrisonCap) return;
    const garTpl =
      garrisonTemplates.find((g) => g.id === hold.garrisonTemplateId) || garrisonTemplates[0];
    const cost = garTpl?.reinforceCostPer6 ?? 150;
    if (kingdom.treasury < cost) {
      notify(`Requires ${cost} ◈ to reinforce hold garrison`);
      return;
    }
    const added = Math.min(6, hold.garrisonCap - hold.garrisonStrength);
    setKingdom((k) => ({ ...k, treasury: k.treasury - cost }));
    setHoldings((prev) =>
      prev.map((h) =>
        h.id === holdId
          ? { ...h, garrisonStrength: Math.min(h.garrisonCap, h.garrisonStrength + added) }
          : h,
      ),
    );
    notify(`Reinforced ${hold.name} ${garTpl?.name || 'watch'} (+${added} defenders · -${cost} ◈)`);
  };

  const handleAssignGarrisonTemplate = (holdId: string, templateId: string) => {
    const hold = holdings.find((h) => h.id === holdId);
    const tpl = garrisonTemplates.find((g) => g.id === templateId);
    if (!hold || !tpl) return;
    setHoldings((prev) =>
      prev.map((h) => (h.id === holdId ? { ...h, garrisonTemplateId: templateId } : h)),
    );
    notify(`${hold.name} watch garrison equipped with "${tpl.name}" (+${tpl.siegeDefenseBonus}% Siege Def)`);
  };

  const handleSaveRegimentTemplate = (tpl: DoctrineTemplate, refitRegimentId?: string) => {
    setRegimentTemplates((prev) => {
      const exists = prev.some((x) => x.id === tpl.id);
      return exists ? prev.map((x) => (x.id === tpl.id ? tpl : x)) : [...prev, tpl];
    });
    if (refitRegimentId) {
      setRegiments((prev) =>
        prev.map((r) =>
          r.id === refitRegimentId
            ? {
                ...r,
                doctrine: tpl.name,
                troopClass: tpl.troopClass,
                maxStrength: tpl.soldiers,
                strength: Math.min(r.strength, tpl.soldiers),
                upkeepPerCycle: tpl.upkeep,
                combatPower: tpl.combatPower || r.combatPower,
              }
            : r,
        ),
      );
      notify(`Saved "${tpl.name}" and refitted regiment loadout`);
      setUnitCustomizer(null);
      return;
    }
    notify(`Saved regiment template: ${tpl.name}`);
  };

  const handleDeleteRegimentTemplate = (templateId: string) => {
    setRegimentTemplates((prev) => (prev.length <= 1 ? prev : prev.filter((x) => x.id !== templateId)));
    notify('Deleted regiment template');
  };

  const handleSaveGarrisonTemplate = (tpl: GarrisonTemplate, assignHoldId?: string) => {
    setGarrisonTemplates((prev) => {
      const exists = prev.some((x) => x.id === tpl.id);
      return exists ? prev.map((x) => (x.id === tpl.id ? tpl : x)) : [...prev, tpl];
    });
    if (assignHoldId) {
      setHoldings((prev) =>
        prev.map((h) => (h.id === assignHoldId ? { ...h, garrisonTemplateId: tpl.id } : h)),
      );
      const holdName = holdings.find((h) => h.id === assignHoldId)?.name || 'hold';
      notify(`Saved "${tpl.name}" and assigned to ${holdName} watch garrison`);
      setUnitCustomizer(null);
      return;
    }
    notify(`Saved garrison template: ${tpl.name}`);
  };

  const handleDeleteGarrisonTemplate = (templateId: string) => {
    setGarrisonTemplates((prev) => (prev.length <= 1 ? prev : prev.filter((x) => x.id !== templateId)));
    notify('Deleted garrison template');
  };

  const handleMusterAtHold = (holdId: string) => {
    setMusterHoldTargetId(holdId);
    setTopTab('military');
    setMilitarySub('muster');
  };

  const handleAssignRegimentToHold = (regimentId: string, holdId: string) => {
    const hold = holdings.find((h) => h.id === holdId);
    const reg = regiments.find((r) => r.id === regimentId);
    if (!hold || !reg) return;
    handleOrderRegiment(reg.id, 'garrison', hold.name, hold.id);
    setRegiments((prev) =>
      prev.map((r) => (r.id === reg.id ? { ...r, coords: { ...hold.coords } } : r)),
    );
    notify(`${reg.name} stationed to garrison ${hold.name}`);
  };

  const handleUnstationRegiment = (regimentId: string) => {
    const reg = regiments.find((r) => r.id === regimentId);
    if (!reg) return;
    const hold = holdings.find((h) => h.id === reg.atFriendlyHoldId);
    const fieldLabel = hold ? `Field Reserve · Near ${hold.name}` : 'Field Reserve';
    setRegiments((prev) =>
      prev.map((r) =>
        r.id === regimentId
          ? {
              ...r,
              status: 'idle',
              stationedAt: fieldLabel,
            }
          : r,
      ),
    );
    notify(`${reg.name} unstationed from ${hold?.name || 'hold'} and released to Field Reserve`);
  };

  const handleInspectRegiment = (regimentId: string) => {
    setSelectedRegimentId(regimentId);
    setTopTab('military');
    setMilitarySub('regiments');
  };

  const handleBoostVillage = (villageId: string) => {
    const v = villages.find((x) => x.id === villageId);
    if (!v) return;
    if (kingdom.treasury < 120) {
      notify('Requires 120 ◈ to dispatch envoy');
      return;
    }
    setKingdom((k) => ({ ...k, treasury: k.treasury - 120 }));
    setVillages((prev) =>
      prev.map((item) =>
        item.id !== villageId
          ? item
          : {
              ...item,
              localStanding: Math.min(100, item.localStanding + 12),
              influencePct: Math.min(100, item.influencePct + 8),
              supportsCharter: item.localStanding + 12 >= 40,
            },
      ),
    );
    notify(`Envoy sent to ${v.name}: +12 Local Standing`);
  };

  // Convoy Handlers
  const handleToggleConvoyThreatAware = (convoyId: string) => {
    setConvoys((prev) =>
      prev.map((c) =>
        c.id === convoyId
          ? {
              ...c,
              threatAware: !c.threatAware,
              status: !c.threatAware && c.threatWarning ? 'rerouting' : 'outbound',
            }
          : c,
      ),
    );
    notify('Updated convoy threat-aware routing');
  };

  const handleToggleConvoyAvoidRealm = (convoyId: string, realmId: string) => {
    setConvoys((prev) =>
      prev.map((c) =>
        c.id !== convoyId
          ? c
          : {
              ...c,
              avoidRealmIds: c.avoidRealmIds.includes(realmId)
                ? c.avoidRealmIds.filter((x) => x !== realmId)
                : [...c.avoidRealmIds, realmId],
            },
      ),
    );
    notify('Updated convoy kingdom avoidance rules');
  };

  const handleAddConvoyWaypoint = (convoyId: string, label: string, coords: string) => {
    setConvoys((prev) =>
      prev.map((c) =>
        c.id !== convoyId
          ? c
          : {
              ...c,
              threatWarning: undefined,
              status: 'outbound',
              waypoints: [
                ...c.waypoints,
                { id: `wp-${Date.now()}`, label, coords, kind: 'detour' },
              ],
            },
      ),
    );
    notify(`Added detour waypoint: ${label}`);
  };

  const handleRemoveConvoyWaypoint = (convoyId: string, waypointId: string) => {
    setConvoys((prev) =>
      prev.map((c) =>
        c.id !== convoyId
          ? c
          : { ...c, waypoints: c.waypoints.filter((w) => w.id !== waypointId) },
      ),
    );
  };

  const handleToggleEscort = (convoyId: string, regimentId: string) => {
    const convoy = convoys.find((c) => c.id === convoyId);
    if (!convoy) return;
    const isAttached = convoy.escortRegimentIds.includes(regimentId);
    if (!isAttached && convoy.escortRegimentIds.length >= 3) {
      notify('Convoy already has maximum 3 escort regiments (Left, Right, Rear)');
      return;
    }
    setConvoys((prev) =>
      prev.map((c) =>
        c.id !== convoyId
          ? c
          : {
              ...c,
              escortRegimentIds: isAttached
                ? c.escortRegimentIds.filter((id) => id !== regimentId)
                : [...c.escortRegimentIds, regimentId],
            },
      ),
    );
    setRegiments((prev) =>
      prev.map((r) =>
        r.id !== regimentId
          ? r
          : isAttached
            ? {
                ...r,
                status: 'idle',
                assignedConvoyId: undefined,
                stationedAt: convoy.originName,
                atFriendlyHoldId: convoy.originHoldId,
              }
            : {
                ...r,
                status: 'escort',
                assignedConvoyId: convoyId,
                stationedAt: `Escorting · ${convoy.name}`,
                atFriendlyHoldId: undefined,
              },
      ),
    );
    notify(isAttached ? 'Escort regiment detached' : 'Regiment assigned to convoy formation');
  };

  const handleDispatchConvoy = (
    originHoldId: string,
    destRealmId: string,
    escortIds: string[],
  ) => {
    const origin = holdings.find((h) => h.id === originHoldId);
    const dest = realms.find((r) => r.id === destRealmId);
    if (!origin || !dest) return;
    if (kingdom.treasury < 250) {
      notify('Requires 250 ◈ to outfit armored trotting wagon');
      return;
    }
    const newId = `cv-${Date.now()}`;
    const newConvoy: TradeConvoy = {
      id: newId,
      name: `${origin.name} → ${dest.capitalName}`,
      originHoldId: origin.id,
      originName: origin.name,
      destinationName: dest.capitalName,
      destinationRealm: dest.name,
      coords: { ...origin.coords },
      cargoOut: 'Timber, Grain & Forged Iron',
      cargoReturn: `${dest.culture} Specialty Goods (+25 Market Restock)`,
      estimatedProfit: 310 + escortIds.length * 25,
      progressPct: 8,
      status: 'outbound',
      threatAware: true,
      avoidRealmIds: realms.filter((r) => r.relation === 'WAR').map((r) => r.id),
      escortRegimentIds: escortIds,
      waypoints: [
        { id: `wp-${Date.now()}-1`, label: `${origin.name} Gate`, coords: `${origin.coords.x}, ${origin.coords.z}`, kind: 'road' },
        { id: `wp-${Date.now()}-2`, label: `${dest.capitalName} Approach`, coords: dest.territories[0]?.coords || '0, 0', kind: 'road' },
      ],
    };
    setKingdom((k) => ({ ...k, treasury: k.treasury - 250 }));
    setConvoys((prev) => [newConvoy, ...prev]);
    if (escortIds.length) {
      setRegiments((prev) =>
        prev.map((r) =>
          escortIds.includes(r.id)
            ? {
                ...r,
                status: 'escort',
                assignedConvoyId: newId,
                stationedAt: `Escorting · ${newConvoy.name}`,
                atFriendlyHoldId: undefined,
              }
            : r,
        ),
      );
    }
    notify(`Dispatched ${newConvoy.name} with ${escortIds.length} escort regiment(s)`);
    addChronicle('trade', `Trade Convoy Dispatched to ${dest.capitalName}`, `Armored wagon departed ${origin.name} with ${escortIds.length} escort regiments.`);
  };

  const handleBuyMarketItem = (commodityId: string, qty: number) => {
    const item = marketStock.find((m) => m.id === commodityId);
    if (!item || item.stock < qty) return;
    const cost = item.unitPrice * qty;
    if (kingdom.treasury < cost) {
      notify('Insufficient emeralds for market purchase');
      return;
    }
    setKingdom((k) => ({ ...k, treasury: k.treasury - cost }));
    setMarketStock((prev) =>
      prev.map((m) => (m.id === commodityId ? { ...m, stock: m.stock - qty } : m)),
    );
    notify(`Purchased ${qty}× ${item.name} for ${cost.toLocaleString()} ◈`);
  };

  // Military & Battalion Handlers
  const handleChangeDirective = (d: KingdomDirectiveId) => {
    setKingdom((k) => ({ ...k, directive: d }));
    const label = KINGDOM_DIRECTIVES.find((x) => x.id === d)?.label || d;
    notify(`Realm Military Directive set to ${label}`);
  };

  const handleCreateBattalion = () => {
    if (battalions.length >= 6) return;
    const slot = battalions.length + 1;
    const created: BattalionRecord = {
      id: `bat-${Date.now()}`,
      slot,
      name: `${slot}th Royal Battalion`,
      specialization: 'Line',
      autoCommand: true,
      regimentIds: [],
      formationPreset: 'combined_arms',
      placements: [],
      locationLabel: 'Valenhearth',
      coords: { x: 240, z: -180 },
      order: 'Garrison',
    };
    setBattalions((prev) => [...prev, created]);
    notify(`Created Battalion Slot ${slot}`);
  };

  const handleSetBattalionSpec = (
    battalionId: string,
    spec: BattalionSpecializationId,
    cost: number,
  ) => {
    if (kingdom.treasury < cost) {
      notify('Insufficient treasury emeralds');
      return;
    }
    setKingdom((k) => ({ ...k, treasury: k.treasury - cost }));
    setBattalions((prev) =>
      prev.map((b) => (b.id === battalionId ? { ...b, specialization: spec } : b)),
    );
    notify(`Battalion specialization updated to ${spec} (${cost} ◈)`);
  };

  const handleToggleBattalionAuto = (battalionId: string) => {
    setBattalions((prev) =>
      prev.map((b) => (b.id === battalionId ? { ...b, autoCommand: !b.autoCommand } : b)),
    );
    notify('Toggled Battalion Auto-Directive vs. Player-Pinned');
  };

  const handleToggleRegimentInBattalion = (battalionId: string, regimentId: string) => {
    const targetBat = battalions.find((b) => b.id === battalionId);
    if (!targetBat) return;
    const isMember = targetBat.regimentIds.includes(regimentId);
    const nextIds = isMember
      ? targetBat.regimentIds.filter((id) => id !== regimentId)
      : [...targetBat.regimentIds, regimentId];
    handleSetBattalionRegiments(battalionId, nextIds);
  };

  const handleSetBattalionRegiments = (battalionId: string, regimentIds: string[]) => {
    setBattalions((prev) =>
      prev.map((b) => {
        if (b.id === battalionId) {
          const existingMap = new Map(b.placements.map((p) => [p.regimentId, p]));
          const nextPlacements: BattalionRegimentPlacement[] = regimentIds.map((rid, idx) => {
            const kept = existingMap.get(rid);
            if (kept) return kept;
            const reg = regiments.find((r) => r.id === rid);
            return {
              regimentId: rid,
              x: ((idx % 3) - 1) * 18,
              y: -10 + Math.floor(idx / 3) * 14,
              facingDeg: 0,
              widthMeters: 15,
              formation: reg ? defaultFormationForClass(reg.troopClass) : 'LINE',
            };
          });
          return {
            ...b,
            regimentIds,
            placements: nextPlacements,
          };
        }
        // Remove any regiments reassigned into the target battalion
        return {
          ...b,
          regimentIds: b.regimentIds.filter((id) => !regimentIds.includes(id)),
          placements: b.placements.filter((p) => !regimentIds.includes(p.regimentId)),
        };
      }),
    );

    setRegiments((prev) =>
      prev.map((r) => {
        if (regimentIds.includes(r.id)) return { ...r, battalionId };
        if (r.battalionId === battalionId) return { ...r, battalionId: undefined };
        return r;
      }),
    );

    const batName = battalions.find((b) => b.id === battalionId)?.name || 'Battalion';
    notify(`Updated ${batName} roster (${regimentIds.length} regiments)`);
  };

  const handleUpdateBattalionPlacements = (
    battalionId: string,
    placements: BattalionRegimentPlacement[],
    preset: BattalionFormationPreset,
  ) => {
    setBattalions((prev) =>
      prev.map((b) =>
        b.id === battalionId ? { ...b, placements, formationPreset: preset } : b,
      ),
    );
  };

  const handleOrderBattalion = (
    battalionId: string,
    order: BattalionRecord['order'],
    holdName?: string,
  ) => {
    const bat = battalions.find((b) => b.id === battalionId);
    const targetHold = holdName ? holdings.find((h) => h.name === holdName) : undefined;
    setBattalions((prev) =>
      prev.map((b) =>
        b.id === battalionId
          ? {
              ...b,
              order,
              locationLabel: holdName || b.locationLabel,
              coords: targetHold ? { ...targetHold.coords } : b.coords,
            }
          : b,
      ),
    );
    if (bat && targetHold && order === 'Garrison') {
      setRegiments((prev) =>
        prev.map((r) =>
          bat.regimentIds.includes(r.id)
            ? {
                ...r,
                status: 'garrison',
                stationedAt: targetHold.name,
                atFriendlyHoldId: targetHold.id,
                coords: { ...targetHold.coords },
              }
            : r,
        ),
      );
      notify(`${bat.name} fell back to ${targetHold.name} — recovering Cohesion (+12%/cyc) & clearing Disorganized`);
      return;
    }
    notify(`Battalion order issued: ${order}${holdName ? ` → ${holdName}` : ''}`);
  };

  const handleAssembleBattalion = (battalionId: string) => {
    const bat = battalions.find((b) => b.id === battalionId);
    if (!bat) return;
    setRegiments((prev) =>
      prev.map((r) =>
        bat.regimentIds.includes(r.id)
          ? {
              ...r,
              coords: { x: bat.coords.x, z: bat.coords.z },
              stationedAt: `${bat.name} Assembly (${bat.locationLabel})`,
            }
          : r,
      ),
    );
    notify(`All ${bat.regimentIds.length} regiments physically assembled at ${bat.name} — formation ready to march`);
  };

  const handleDisbandBattalion = (battalionId: string) => {
    const bat = battalions.find((b) => b.id === battalionId);
    if (!bat) return;
    setRegiments((prev) =>
      prev.map((r) =>
        r.battalionId === battalionId
          ? { ...r, battalionId: undefined }
          : r,
      ),
    );
    setBattalions((prev) =>
      prev
        .filter((b) => b.id !== battalionId)
        .map((b, idx) => ({ ...b, slot: idx + 1 })),
    );
    setSelectedBattalionId(null);
    notify(`Disbanded ${bat.name} — ${bat.regimentIds.length} regiments released back to individual command`);
    addChronicle(
      'war',
      `Battalion Disbanded: ${bat.name}`,
      `Released ${bat.regimentIds.length} regiments into independent field command.`,
      ['Military', 'Battalion'],
    );
  };

  const handleOrderRegiment = (
    regId: string,
    status: RegimentStatus,
    location: string,
    holdId?: string,
  ) => {
    setRegiments((prev) =>
      prev.map((r) =>
        r.id === regId
          ? {
              ...r,
              status,
              stationedAt: location,
              atFriendlyHoldId: holdId,
              assignedConvoyId: undefined,
            }
          : r,
      ),
    );
    setConvoys((prev) =>
      prev.map((c) => ({
        ...c,
        escortRegimentIds: c.escortRegimentIds.filter((id) => id !== regId),
      })),
    );
    notify(`Orders issued: ${location} (${status})`);
  };

  const handleReinforceRegiment = (regId: string) => {
    const reg = regiments.find((r) => r.id === regId);
    if (!reg || !reg.atFriendlyHoldId) return;
    const hold = holdings.find((h) => h.id === reg.atFriendlyHoldId);
    if (hold?.blockaded) {
      notify(`${hold.name} is blockaded — cannot replenish`);
      return;
    }
    const missing = reg.maxStrength - reg.strength;
    const cost = missing * 50;
    if (kingdom.treasury < cost) {
      notify('Insufficient emeralds to replenish');
      return;
    }
    setKingdom((k) => ({ ...k, treasury: k.treasury - cost }));
    setRegiments((prev) =>
      prev.map((r) =>
        r.id === regId
          ? { ...r, strength: r.maxStrength, cohesion: Math.min(100, r.cohesion + 6) }
          : r,
      ),
    );
    notify(`${reg.name} replenished to ${reg.maxStrength}/${reg.maxStrength} (-${cost} ◈)`);
  };

  const handleMusterRegiment = (
    doctrineId: string,
    holdId: string,
    customName: string,
  ) => {
    const doc = regimentTemplates.find((d) => d.id === doctrineId) || regimentTemplates[0];
    const hold = holdings.find((h) => h.id === holdId);
    if (!doc || !hold || hold.blockaded) return;
    if (kingdom.treasury < doc.cost) {
      notify('Insufficient treasury emeralds');
      return;
    }
    const created: RegimentRecord = {
      id: `reg-${Date.now()}`,
      name: customName || `${regiments.length + 1}th ${doc.name}`,
      doctrine: doc.name,
      troopClass: doc.troopClass,
      strength: doc.soldiers,
      maxStrength: doc.soldiers,
      cohesion: 92,
      disorganizedStacks: 0,
      inCombat: false,
      atFriendlyHoldId: hold.id,
      upkeepPerCycle: doc.upkeep,
      stationedAt: hold.name,
      coords: { ...hold.coords },
      status: 'garrison',
      combatPower: doc.soldiers * 38,
      sightChunks: doc.troopClass === 'CAVALRY' ? 18 : 15,
      veteranRank: 'Recruit (Lv. 1)',
    };
    setKingdom((k) => ({ ...k, treasury: k.treasury - doc.cost }));
    setRegiments((prev) => [created, ...prev]);
    setSelectedRegimentId(created.id);
    setMilitarySub('regiments');
    notify(`Mustered ${created.name} at ${hold.name}`);
    addChronicle('war', `Regiment Mustered: ${created.name}`, `Raised ${doc.soldiers} soldiers at ${hold.name}.`);
  };

  // Unified Diplomacy & Covert Decree Handler
  const handleExecuteDecree = (
    realmId: string,
    op: DiplomaticDecreeOp,
    targetHoldName?: string,
  ) => {
    const realm = realms.find((r) => r.id === realmId);
    if (!realm) return;

    switch (op) {
      case 'defensive_alliance':
        setRealms((prev) =>
          prev.map((r) =>
            r.id === realmId
              ? { ...r, relation: 'DEFENSIVE_ALLY', score: Math.min(100, r.score + 20) }
              : r,
          ),
        );
        notify(`Defensive Alliance signed with ${realm.name}`);
        addChronicle('diplomacy', `Defensive Alliance with ${realm.name}`, 'Mutual defense pact ratified.');
        break;
      case 'trade_pact':
        setRealms((prev) =>
          prev.map((r) =>
            r.id === realmId
              ? { ...r, relation: 'TRADE', embargoed: false, score: Math.min(100, r.score + 15) }
              : r,
          ),
        );
        notify(`Trade Pact established with ${realm.name}`);
        addChronicle('diplomacy', `Trade Pact Signed with ${realm.name}`, `${realm.capitalName} opened to convoy trade.`);
        break;
      case 'nap':
        setRealms((prev) =>
          prev.map((r) =>
            r.id === realmId ? { ...r, relation: 'NAP', score: Math.min(100, r.score + 10) } : r,
          ),
        );
        notify(`Non-Aggression Pact signed with ${realm.name}`);
        break;
      case 'trade_hold':
        notify(`Hold exchange proposal sent to ${realm.name} for ${targetHoldName || realm.capitalName}`);
        break;
      case 'gift': {
        if (realm.relation === 'WAR') {
          notify(`Cannot send diplomatic gifts to ${realm.name} while at War`);
          return;
        }
        const cd = realm.giftCooldownCycles ?? 0;
        if (cd > 0) {
          notify(`Diplomatic gift to ${realm.name} on cooldown (${cd} ${cd === 1 ? 'cycle' : 'cycles'} remaining)`);
          return;
        }
        const currentGoodwill = realm.giftGoodwill ?? 0;
        if (currentGoodwill >= 30) {
          notify(`${realm.name} is already at the +30 Gift Goodwill cap (decays −3/cycle)`);
          return;
        }
        if (kingdom.treasury < 200) {
          notify('Requires 200 ◈');
          return;
        }
        const rawGain = currentGoodwill === 0 ? 15 : currentGoodwill <= 15 ? 10 : 5;
        const appliedGain = Math.min(rawGain, 30 - currentGoodwill);
        setKingdom((k) => ({ ...k, treasury: k.treasury - 200 }));
        setRealms((prev) =>
          prev.map((r) =>
            r.id === realmId
              ? {
                  ...r,
                  score: Math.min(100, r.score + appliedGain),
                  giftGoodwill: Math.min(30, currentGoodwill + appliedGain),
                  giftCooldownCycles: 3,
                }
              : r,
          ),
        );
        notify(
          `Sent 200 ◈ gift to ${realm.name} (+${appliedGain} standing · Gift Cap ${Math.min(30, currentGoodwill + appliedGain)}/30 · 3-cycle cooldown)`,
        );
        break;
      }
      case 'subsidy':
        if (!realm.subsidized && kingdom.treasury < 120) {
          notify('Requires 120 ◈ to initiate war subsidies');
          return;
        }
        if (!realm.subsidized) {
          setKingdom((k) => ({ ...k, treasury: k.treasury - 120 }));
        }
        setRealms((prev) =>
          prev.map((r) =>
            r.id === realmId
              ? {
                  ...r,
                  subsidized: !r.subsidized,
                  treasury: r.subsidized ? r.treasury : r.treasury + 120,
                  score: Math.min(100, r.score + (r.subsidized ? 0 : 10)),
                }
              : r,
          ),
        );
        notify(
          realm.subsidized
            ? `Ended war subsidies to ${realm.name}`
            : `War subsidies active for ${realm.name} (120 ◈/cyc · boosts AI mustering)`,
        );
        break;
      case 'end_treaty':
        setRealms((prev) =>
          prev.map((r) => (r.id === realmId ? { ...r, relation: 'NEUTRAL', score: Math.max(-20, r.score - 20) } : r)),
        );
        notify(`Active treaty dissolved with ${realm.name} (2-cycle cooldown · no betrayal infamy)`);
        break;
      case 'war':
        setRealms((prev) =>
          prev.map((r) => (r.id === realmId ? { ...r, relation: 'WAR', score: -80 } : r)),
        );
        notify(`War declared on ${realm.name}`);
        addChronicle('war', `War Declared on ${realm.name}`, 'Hostilities formally opened.');
        break;
      case 'peace':
        setRealms((prev) =>
          prev.map((r) =>
            r.id === realmId
              ? { ...r, relation: 'NEUTRAL', score: -10, capitalUnderSiege: false, blockaded: false, marqueActive: false, warFatigue: 10 }
              : r,
          ),
        );
        notify(`Peace treaty signed with ${realm.name}`);
        addChronicle('diplomacy', `Peace Signed with ${realm.name}`, 'Border hostilities ended.');
        break;
      case 'embargo':
        setRealms((prev) =>
          prev.map((r) =>
            r.id === realmId
              ? {
                  ...r,
                  embargoed: !r.embargoed,
                  score: r.score - (r.embargoed ? 0 : 15),
                  netIncome: r.embargoed ? r.netIncome + 40 : Math.max(40, r.netIncome - 40),
                }
              : r,
          ),
        );
        notify(
          realm.embargoed
            ? `Lifted Trade Embargo on ${realm.name} — convoys & Pooled Markets reopened`
            : `Trade Embargo imposed on ${realm.name} — convoys & Pooled Markets barred across your realm & vassals`,
        );
        addChronicle(
          'trade',
          `${realm.embargoed ? 'Embargo Lifted' : 'Trade Embargo Enacted'}: ${realm.name}`,
          realm.embargoed
            ? `Reopened Trade Convoy routes and Pooled Markets with ${realm.name}.`
            : `Barred all Trade Convoys and Pooled Market access with ${realm.name}; sworn vassals joined the embargo bloc.`,
          ['Trade', 'Embargo', realm.name],
        );
        break;
      case 'marque':
        setRealms((prev) =>
          prev.map((r) =>
            r.id === realmId
              ? {
                  ...r,
                  marqueActive: !r.marqueActive,
                  score: r.marqueActive ? r.score : Math.max(-100, r.score - 25),
                }
              : r,
          ),
        );
        if (!realm.marqueActive) {
          setPersonalProfile((p) => ({ ...p, notoriety: p.notoriety + 15 }));
        }
        notify(
          realm.marqueActive
            ? `Revoked Letter of Marque against ${realm.name}`
            : `Letter of Marque issued against ${realm.name} (+15 Notoriety · Raider battalions authorized to plunder convoys)`,
        );
        addChronicle(
          'war',
          `${realm.marqueActive ? 'Letter of Marque Revoked' : 'Letter of Marque Issued'}: ${realm.name}`,
          realm.marqueActive
            ? `Halted privateer convoy raids against ${realm.name}.`
            : `Authorized Raider & field battalions to intercept ${realm.name} trade wagons (60% plunder) without triggering Defensive Allies.`,
          ['Raiding', 'Convoys', realm.name],
        );
        break;
      case 'blockade':
        if (realm.relation !== 'WAR') {
          notify(`Must be at War with ${realm.name} to order a 12-chunk Holding Blockade`);
          return;
        }
        setRealms((prev) =>
          prev.map((r) => (r.id === realmId ? { ...r, blockaded: true } : r)),
        );
        notify(`12-chunk Blockade order issued against ${targetHoldName || realm.capitalName} — muster, replenishment & convoys frozen`);
        break;
      case 'vassalize':
        if (realm.warFatigue < 60 && realm.relation === 'WAR') {
          notify('Requires ≥60% War Fatigue to enforce vassalization');
          return;
        }
        setRealms((prev) =>
          prev.map((r) =>
            r.id === realmId
              ? {
                  ...r,
                  relation: 'VASSAL',
                  score: 55,
                  capitalUnderSiege: false,
                  blockaded: false,
                  marqueActive: false,
                  warFatigue: 0,
                  standings: ['Sworn Vassal (15% Tribute)'],
                }
              : r,
          ),
        );
        setPersonalProfile((p) => ({ ...p, renown: p.renown + 120, fame: p.fame + 90 }));
        notify(`${realm.name} swore fealty as your Vassal (+120 Renown)`);
        addChronicle('war', `${realm.name} Vassalized`, `${realm.name} bent the knee under Feudal Vassalization.`);
        break;
      default: {
        const costs: Record<string, number> = {
          intelligence: 150,
          mutiny: 240,
          open_gate: 280,
          sabotage: 260,
          unrest: 250,
        };
        const cost = costs[op] || 200;
        if (kingdom.treasury < cost) {
          notify(`Requires ${cost} ◈`);
          return;
        }
        setKingdom((k) => ({ ...k, treasury: k.treasury - cost }));
        setPersonalProfile((p) => ({ ...p, notoriety: p.notoriety + (op === 'intelligence' ? 5 : 15) }));
        const holdLabel = targetHoldName || realm.capitalName;
        if (op === 'intelligence') {
          setRealms((prev) =>
            prev.map((r) => (r.id === realmId ? { ...r, intelRevealed: true } : r)),
          );
          notify(`Watch garrison & live convoys revealed around ${holdLabel} on Xaero Map (6 cycles)`);
        } else if (op === 'mutiny') {
          notify(`Mutiny sown among enemy field regiments near ${holdLabel} (-25% Cohesion · +1 Disorganized stack)`);
        } else if (op === 'open_gate') {
          setRealms((prev) =>
            prev.map((r) =>
              r.id !== realmId
                ? r
                : {
                    ...r,
                    territories: r.territories.map((ter) =>
                      ter.name === holdLabel
                        ? { ...ter, garrison: Math.max(6, Math.round(ter.garrison * 0.75)) }
                        : ter,
                    ),
                  },
            ),
          );
          notify(`Postern gate opened at ${holdLabel} (-25% Watch Garrison · Fort Siege Defense stripped for 2 cycles)`);
        } else if (op === 'sabotage') {
          notify(`Top Infrastructure Charter disabled for 3 cycles & build stalled at ${holdLabel}`);
        } else {
          notify(`Border villages within 512m of ${holdLabel} subverted (-25 Local Standing · Pooled Market restock reduced)`);
        }
        addChronicle(
          'diplomacy',
          `Covert Op (${op.replace('_', ' ')}) at ${holdLabel}`,
          `Agents dispatched against ${realm.name} (-${cost} ◈).`,
          ['Covert', realm.name, holdLabel],
        );
      }
    }
  };

  const handleAdvanceCycle = () => {
    const deliveriesByRealm: Record<string, number> = {};
    let totalDeliveries = 0;
    let convoyPayoutTotal = 0;

    const nextConvoys: TradeConvoy[] = convoys.map((c) => {
      if (c.status === 'docked') return c;
      const nextPct = c.progressPct + 35;
      if (nextPct >= 100) {
        totalDeliveries += 1;
        convoyPayoutTotal += c.estimatedProfit;
        deliveriesByRealm[c.destinationRealm] = (deliveriesByRealm[c.destinationRealm] || 0) + 1;
        return {
          ...c,
          progressPct: 12,
          status: 'outbound',
        };
      }
      return {
        ...c,
        progressPct: nextPct,
        status: nextPct >= 65 && c.status === 'outbound' ? 'returning' : c.status,
      };
    });

    const playerWarIds = new Set(realms.filter((r) => r.relation === 'WAR').map((r) => r.id));
    const activeSubsidyCount = realms.filter((r) => r.subsidized && r.relation !== 'WAR').length;
    const subsidyOutflow = activeSubsidyCount * 120;
    const treasuryDelta = netCycle + convoyPayoutTotal - subsidyOutflow;

    setConvoys(nextConvoys);
    setKingdom((k) => ({
      ...k,
      treasury: Math.max(0, k.treasury + treasuryDelta),
    }));

    setRealms((prev) =>
      prev.map((r) => {
        const nextGiftCooldown = Math.max(0, (r.giftCooldownCycles ?? 0) - 1);
        const curGiftGw = r.giftGoodwill ?? 0;
        const giftDecay = Math.min(curGiftGw, 3);
        const nextGiftGw = curGiftGw - giftDecay;

        const curTradeGw = r.tradeGoodwill ?? 0;
        const completed = deliveriesByRealm[r.name] || 0;
        const tradeGain =
          completed > 0 && r.relation !== 'WAR' && !r.embargoed
            ? Math.min(25 - curTradeGw, completed * 3)
            : 0;
        const nextTradeGw = curTradeGw + tradeGain;

        const curSubGw = r.subsidyGoodwill ?? 0;
        let nextSubGw = curSubGw;
        let subDelta = 0;
        let nextTreasury = r.treasury;
        if (r.subsidized && r.relation !== 'WAR') {
          subDelta = Math.min(25 - curSubGw, 3);
          nextSubGw = curSubGw + subDelta;
          nextTreasury = r.treasury + 120;
        } else if (curSubGw > 0) {
          const subDecay = Math.min(curSubGw, 2);
          nextSubGw = curSubGw - subDecay;
          subDelta = -subDecay;
        }

        const treatyDrift =
          r.relation === 'ALLY' || r.relation === 'DEFENSIVE_ALLY' || r.relation === 'VASSAL'
            ? 3
            : r.relation === 'TRADE'
              ? 2
              : r.relation === 'NAP'
                ? 1
                : 0;

        const sharesEnemy =
          r.relation !== 'WAR' && (r.atWarWith || []).some((enemyId) => playerWarIds.has(enemyId));
        const sharedEnemyDrift = sharesEnemy && r.score < 85 ? 2 : 0;

        const coolingDrift =
          r.score < 0 && r.relation !== 'WAR' && !r.embargoed && !r.marqueActive
            ? Math.min(2, -r.score)
            : 0;

        const totalScoreDelta =
          -giftDecay + tradeGain + subDelta + treatyDrift + sharedEnemyDrift + coolingDrift;
        const nextScore = Math.max(-100, Math.min(100, r.score + totalScoreDelta));

        return {
          ...r,
          score: nextScore,
          treasury: nextTreasury,
          giftCooldownCycles: nextGiftCooldown,
          giftGoodwill: nextGiftGw,
          tradeGoodwill: nextTradeGw,
          subsidyGoodwill: nextSubGw,
        };
      }),
    );

    setRegiments((prev) =>
      prev.map((reg) =>
        reg.atFriendlyHoldId
          ? {
              ...reg,
              cohesion: Math.min(100, reg.cohesion + 12),
              disorganizedStacks: Math.max(0, reg.disorganizedStacks - 1),
            }
          : reg,
      ),
    );

    if (totalDeliveries > 0) {
      const deliveredNames = Object.keys(deliveriesByRealm).join(', ');
      addChronicle(
        'trade',
        `${totalDeliveries} Trade Convoy${totalDeliveries > 1 ? 's' : ''} Completed`,
        `Delivered cargo to ${deliveredNames} (+${convoyPayoutTotal} ◈ · +3 Standing per delivery).`,
        ['Trade', 'Standing'],
      );
    }

    const deltaSign = treasuryDelta >= 0 ? '+' : '';
    notify(
      `Cycle advanced · Treasury ${deltaSign}${treasuryDelta.toLocaleString()} ◈${
        totalDeliveries > 0 ? ` · ${totalDeliveries} convoy delivery (+Standing)` : ''
      } · Gift cooldowns & relations ticked`,
    );
  };

  const openReal3DWorkshop = useCallback(() => {
    ledgerApi
      .fetchDoctrineWorkshopUrl()
      .then((res) => {
        if (res?.url) setWorkshopUrl(res.url);
        else notify('3D Regiment Manager URL unavailable');
      })
      .catch((err) => notify(err?.message || 'Could not open 3D Regiment Manager'));
  }, [notify]);

  if (workshopUrl) {
    return (
      <div className="h-screen w-screen bg-[#0A1518]/90 flex items-center justify-center p-2 sm:p-3 overflow-hidden">
        <div className="w-full max-w-[1440px] h-full flex flex-col overflow-hidden rounded-lg border border-[#3A4A5C]/60 shadow-2xl bg-[#111922]">
          <div className="h-12 shrink-0 px-4 flex items-center justify-between border-b border-[#2B3B4C] bg-[#16202C]">
            <div className="text-sm font-semibold text-[#F2ECE0]">
              3D Regiment &amp; Garrison Manager (Real HYW Units &amp; Equipment)
            </div>
            <button
              type="button"
              onClick={() => {
                setWorkshopUrl(null);
                if (embedded) ledgerApi.fetchSnapshot().then(applySnapshot).catch(() => {});
              }}
              className="px-3 py-1.5 rounded text-xs font-semibold bg-[#C89B54] text-[#151A20] hover:bg-[#D9AE68]"
            >
              ← Back to Ledger
            </button>
          </div>
          <iframe title="3D Regiment Manager" src={workshopUrl} className="w-full flex-1 border-0 bg-[#0E151D]" />
        </div>
      </div>
    );
  }

  if (unitCustomizer) {
    return (
      <UnitCustomizerStudio
        initialMode={unitCustomizer.mode}
        initialTemplateId={unitCustomizer.templateId}
        targetHold={
          unitCustomizer.targetHoldId
            ? holdings.find((h) => h.id === unitCustomizer.targetHoldId) || null
            : null
        }
        targetRegiment={
          unitCustomizer.targetRegimentId
            ? regiments.find((r) => r.id === unitCustomizer.targetRegimentId) || null
            : null
        }
        kingdomName={kingdom.name}
        kingdomHeraldry={kingdom.heraldry}
        holdings={holdings}
        regimentTemplates={regimentTemplates}
        garrisonTemplates={garrisonTemplates}
        onSaveRegimentTemplate={handleSaveRegimentTemplate}
        onDeleteRegimentTemplate={handleDeleteRegimentTemplate}
        onSaveGarrisonTemplate={handleSaveGarrisonTemplate}
        onDeleteGarrisonTemplate={handleDeleteGarrisonTemplate}
        onClose={() => setUnitCustomizer(null)}
      />
    );
  }

  if (customizingHold) {
    return (
      <HoldCustomizerStudio
        initialHoldName={customizingHold.name}
        initialTier={customizingHold.tier}
        initialCulture={customizingHold.culture}
        onClose={() => setCustomizingHold(null)}
        onSaveBlueprint={(bp) => {
          setHoldings((prev) =>
            prev.map((h) =>
              h.id === customizingHold.id
                ? { ...h, name: bp.holdName, tier: bp.tier, culture: bp.culture, hasCustomBlueprint: true }
                : h,
            ),
          );
          syncCall(() => ledgerApi.saveHoldBlueprint(customizingHold.id, bp));
          addChronicle('realm', `Blueprint Saved for ${bp.holdName}`, `Updated T${bp.tier} custom 2D hold layout (${bp.pieces.length} structures).`);
        }}
      />
    );
  }

  const t = getTheme(themeMode);

  const kingdomTabs: Array<{
    id: LedgerTopTab;
    label: string;
    icon: React.FC<{ className?: string }>;
    alert?: boolean;
  }> = [
    { id: 'realm', label: 'Realm', icon: Crown },
    { id: 'economy', label: 'Economy', icon: Coins },
    { id: 'military', label: 'Military', icon: Swords, alert: activeWarCount > 0 },
    { id: 'diplomacy', label: 'Diplomacy', icon: Handshake },
  ];

  const personalTabs: Array<{
    id: LedgerTopTab;
    label: string;
    icon: React.FC<{ className?: string }>;
  }> = [
    { id: 'faith', label: 'Faith', icon: Sun },
    { id: 'ascendancies', label: 'Ascendancies', icon: Flame },
    { id: 'renown', label: 'Renown', icon: Award },
    { id: 'chronicle', label: 'Chronicle', icon: ScrollText },
  ];

  const isGothicPersonalTab = topTab === 'faith' || topTab === 'ascendancies';

  const posColor = 'text-[#5CE09B]';
  const negColor = 'text-[#F68080]';
  const warnColor = 'text-[#F6BE6A]';
  const goldIcon = 'text-[#E4BD70]';

  const renderRibbonChip = (id: RibbonMetricId) => {
    switch (id) {
      case 'treasury':
        return (
          <RibbonChip
            key={id}
            id={id}
            hoverClass={t.ribbonChipHover}
            dividerClass={t.ribbonDivider}
            onClick={() => {
              setTopTab('economy');
              setEconomySub('treasury');
            }}
            onRemove={() => toggleMetric(id)}
          >
            <Coins className={`w-3.5 h-3.5 ${goldIcon}`} />
            <span className={`font-bold ${t.ribbonBrand}`}>
              {kingdom.treasury.toLocaleString()} ◈
            </span>
            <span className={`font-semibold ${netCycle >= 0 ? posColor : negColor}`}>
              ({netCycle >= 0 ? `+${netCycle}` : netCycle}/cyc)
            </span>
          </RibbonChip>
        );
      case 'holds':
        return (
          <RibbonChip
            key={id}
            id={id}
            hoverClass={t.ribbonChipHover}
            dividerClass={t.ribbonDivider}
            onClick={() => {
              setTopTab('realm');
              setRealmSub('holdings');
            }}
            onRemove={() => toggleMetric(id)}
          >
            <Castle className={`w-3.5 h-3.5 ${goldIcon}`} />
            <span className={`font-medium ${t.ribbonText}`}>{holdings.length} Holds</span>
          </RibbonChip>
        );
      case 'villages':
        return (
          <RibbonChip
            key={id}
            id={id}
            hoverClass={t.ribbonChipHover}
            dividerClass={t.ribbonDivider}
            onClick={() => {
              setTopTab('realm');
              setRealmSub('villages');
            }}
            onRemove={() => toggleMetric(id)}
          >
            <Trees className={`w-3.5 h-3.5 ${posColor}`} />
            <span className={`font-medium ${t.ribbonText}`}>{boundVillageCount} Villages</span>
          </RibbonChip>
        );
      case 'battalions':
        return (
          <RibbonChip
            key={id}
            id={id}
            hoverClass={t.ribbonChipHover}
            dividerClass={t.ribbonDivider}
            onClick={() => {
              setTopTab('military');
              setMilitarySub('battalions');
            }}
            onRemove={() => toggleMetric(id)}
          >
            <Layers className={`w-3.5 h-3.5 ${goldIcon}`} />
            <span className={`font-medium ${t.ribbonText}`}>{battalions.length}/6 Battalions</span>
          </RibbonChip>
        );
      case 'regiments':
        return (
          <RibbonChip
            key={id}
            id={id}
            hoverClass={t.ribbonChipHover}
            dividerClass={t.ribbonDivider}
            onClick={() => {
              setTopTab('military');
              setMilitarySub('regiments');
            }}
            onRemove={() => toggleMetric(id)}
          >
            <Shield className={`w-3.5 h-3.5 ${goldIcon}`} />
            <span className={`font-medium ${t.ribbonText}`}>{regiments.length}/16 Regiments</span>
          </RibbonChip>
        );
      case 'disorganized':
        return (
          <RibbonChip
            key={id}
            id={id}
            hoverClass={t.ribbonChipHover}
            dividerClass={t.ribbonDivider}
            onClick={() => {
              setTopTab('military');
              setMilitarySub('regiments');
            }}
            onRemove={() => toggleMetric(id)}
          >
            <AlertTriangle className={`w-3.5 h-3.5 ${warnColor}`} />
            <span className={`font-semibold ${warnColor}`}>{disorganizedCount} Disorganized</span>
          </RibbonChip>
        );
      case 'convoys':
        return (
          <RibbonChip
            key={id}
            id={id}
            hoverClass={t.ribbonChipHover}
            dividerClass={t.ribbonDivider}
            onClick={() => {
              setTopTab('economy');
              setEconomySub('convoys');
            }}
            onRemove={() => toggleMetric(id)}
          >
            <Truck className={`w-3.5 h-3.5 ${goldIcon}`} />
            <span className={`font-medium ${t.ribbonText}`}>{convoys.length} Convoys</span>
          </RibbonChip>
        );
      case 'wars':
        return (
          <RibbonChip
            key={id}
            id={id}
            hoverClass={t.ribbonChipHover}
            dividerClass={t.ribbonDivider}
            onClick={() => {
              setTopTab('military');
              setMilitarySub('war');
            }}
            onRemove={() => toggleMetric(id)}
          >
            <Swords className={`w-3.5 h-3.5 ${activeWarCount > 0 ? negColor : t.ribbonMuted}`} />
            <span className={activeWarCount > 0 ? `${negColor} font-bold` : `font-medium ${t.ribbonText}`}>
              {activeWarCount} {activeWarCount === 1 ? 'War' : 'Wars'}
            </span>
          </RibbonChip>
        );
      case 'vassals':
        return (
          <RibbonChip
            key={id}
            id={id}
            hoverClass={t.ribbonChipHover}
            dividerClass={t.ribbonDivider}
            onClick={() => {
              setTopTab('diplomacy');
              setDiplomacySub('realms');
            }}
            onRemove={() => toggleMetric(id)}
          >
            <Crown className={`w-3.5 h-3.5 ${goldIcon}`} />
            <span className={`font-medium ${t.ribbonText}`}>{vassalCount} Vassals</span>
          </RibbonChip>
        );
      case 'renown':
        return (
          <RibbonChip
            key={id}
            id={id}
            hoverClass={t.ribbonChipHover}
            dividerClass={t.ribbonDivider}
            onClick={() => setTopTab('renown')}
            onRemove={() => toggleMetric(id)}
          >
            <Award className={`w-3.5 h-3.5 ${goldIcon}`} />
            <span className={`font-medium ${t.ribbonText}`}>
              Renown {personalProfile.renown.toLocaleString()}
            </span>
          </RibbonChip>
        );
      case 'notoriety':
        return (
          <RibbonChip
            key={id}
            id={id}
            hoverClass={t.ribbonChipHover}
            dividerClass={t.ribbonDivider}
            onClick={() => setTopTab('renown')}
            onRemove={() => toggleMetric(id)}
          >
            <Flame className={`w-3.5 h-3.5 ${negColor}`} />
            <span className={`font-semibold ${negColor}`}>
              Notoriety {personalProfile.notoriety}
            </span>
          </RibbonChip>
        );
      case 'faith':
        return (
          <RibbonChip
            key={id}
            id={id}
            hoverClass={t.ribbonChipHover}
            dividerClass={t.ribbonDivider}
            onClick={() => setTopTab('faith')}
            onRemove={() => toggleMetric(id)}
          >
            <span style={{ color: activeFaith.accent }}>{activeFaith.sigil}</span>
            <span className={`font-medium ${t.ribbonText}`}>{activeFaith.name}</span>
          </RibbonChip>
        );
    }
  };

  return (
    <div className="h-screen w-screen bg-[#0A1518]/90 flex items-center justify-center p-2 sm:p-3 overflow-hidden">
      <div className={`w-full max-w-[1440px] h-full flex flex-col overflow-hidden rounded-lg border border-[#3A4A5C]/60 shadow-2xl ${t.shell}`}>
      {/* 1. PROMINENT 60px TOP NAVIGATION BAR — DISTINCT DARKER SHADE ABOVE SLATE-TEAL QUICKBAR */}
      <header className={`h-[60px] shrink-0 px-5 flex items-center justify-between gap-4 ${t.topBar}`}>
        <div className="shrink-0">
          <div className="font-[var(--font-display)] text-base font-semibold tracking-wide text-[#F7EFE0] whitespace-nowrap hidden lg:block">
            Realmforge Ledger
          </div>
        </div>

        {/* Larger, Clearly Legible Top-Level Category Tabs with Faded Vertical Divider */}
        <nav className="flex items-center gap-2 overflow-x-auto h-full" aria-label="Ledger sections">
          {/* Kingdom Management Cluster */}
          <div className="flex items-center gap-1.5">
            <span className="text-[10px] uppercase tracking-[0.14em] text-[#8E8274] font-semibold pr-1 hidden 2xl:inline">
              Kingdom
            </span>
            {kingdomTabs.map(({ id, label, icon: Icon, alert }) => {
              const active = topTab === id;
              return (
                <button
                  key={id}
                  type="button"
                  onClick={() => setTopTab(id)}
                  className={`px-3.5 py-2 rounded-md text-[13.5px] font-semibold flex items-center gap-2 transition-colors whitespace-nowrap ${
                    active
                      ? 'bg-[#C4964C] text-[#171108] shadow-xs'
                      : 'text-[#DDD5C9] hover:bg-white/10 hover:text-white'
                  }`}
                >
                  <Icon className="w-4 h-4" />
                  {label}
                  {alert && (
                    <span
                      className={`w-1.5 h-1.5 rounded-full ${
                        active ? 'bg-[#171108]' : 'bg-[#E55353]'
                      }`}
                    />
                  )}
                </button>
              );
            })}
          </div>

          {/* Clean Faded Line Divider (No Non-Interactive Icon) */}
          <div
            className="w-px h-7 mx-2 shrink-0 bg-gradient-to-b from-transparent via-[#C4964C]/50 to-transparent"
            aria-hidden="true"
          />

          {/* Personal Journey Cluster */}
          <div className="flex items-center gap-1.5">
            <span className="text-[10px] uppercase tracking-[0.14em] text-[#9E8BA6] font-semibold pr-1 hidden 2xl:inline">
              Personal
            </span>
            {personalTabs.map(({ id, label, icon: Icon }) => {
              const active = topTab === id;
              return (
                <button
                  key={id}
                  type="button"
                  onClick={() => setTopTab(id)}
                  className={`px-3.5 py-2 rounded-md text-[13.5px] font-semibold flex items-center gap-2 transition-colors whitespace-nowrap ${
                    active
                      ? id === 'faith'
                        ? 'bg-[#A67832] text-[#FFF8EB]'
                        : id === 'ascendancies'
                          ? 'bg-[#863B5B] text-[#FFF2FA]'
                          : id === 'renown'
                            ? 'bg-[#C4964C] text-[#171108]'
                            : 'bg-[#7A5D96] text-[#FFF8FF]'
                      : 'text-[#D6C8DC] hover:bg-white/10 hover:text-white'
                  }`}
                >
                  <Icon className="w-4 h-4" />
                  {label}
                </button>
              );
            })}
          </div>
        </nav>

        {/* Vellum / Slate Theme Toggle */}
        <div className="flex items-center gap-1.5 shrink-0">
          <div className="flex items-center p-0.5 rounded-md bg-black/30 border border-white/12">
            <button
              type="button"
              onClick={() => setThemeMode('vellum')}
              title="Refined Vellum"
              className={`px-2.5 py-1 text-[11px] font-medium rounded flex items-center gap-1 transition-colors ${
                themeMode === 'vellum'
                  ? 'bg-[#C4964C] text-[#141008]'
                  : 'text-[#A89A88] hover:text-white'
              }`}
            >
              <Sun className="w-3 h-3" />
              <span className="hidden sm:inline">Vellum</span>
            </button>
            <button
              type="button"
              onClick={() => setThemeMode('slate')}
              title="Grand Strategy Slate"
              className={`px-2.5 py-1 text-[11px] font-medium rounded flex items-center gap-1 transition-colors ${
                themeMode === 'slate'
                  ? 'bg-[#2C3542] text-[#F5ECD9]'
                  : 'text-[#A89A88] hover:text-white'
              }`}
            >
              <Moon className="w-3 h-3" />
              <span className="hidden sm:inline">Slate</span>
            </button>
          </div>
        </div>
      </header>

      {/* 2. CLASSIC DEEP SLATE-TEAL 40px QUICK INFORMATION BAR (DISTINCT SHADE FROM TOP TABS) */}
      {!isGothicPersonalTab && (
        <div className={`h-[40px] shrink-0 px-5 flex items-center justify-between gap-3 text-xs relative ${t.ribbon}`}>
          <div className="flex items-center gap-2 overflow-x-auto">
            <div className={`flex items-center gap-2 font-semibold shrink-0 pr-3 border-r ${t.ribbonDivider} ${t.ribbonBrand}`}>
              <HeraldryShield heraldry={kingdom.heraldry} size="xs" title={`${kingdom.name} Heraldry`} />
              <span className="font-[var(--font-display)] tracking-wide">{kingdom.name}</span>
            </div>

            {pinnedMetrics.map((mId) => renderRibbonChip(mId))}

            {/* '+' Add Pinned Metric Popover Trigger */}
            <div className="relative pl-1">
              <button
                type="button"
                onClick={() => setAddMenuOpen((v) => !v)}
                title="Customize quick info metrics"
                className={`w-6 h-6 rounded border flex items-center justify-center transition-colors ${
                  addMenuOpen
                    ? 'bg-[#C4964C] border-[#D9B16A] text-[#141008]'
                    : 'bg-[#17262C] border-[#38545E] text-[#CFE0E6] hover:border-[#C4964C] hover:text-white'
                }`}
              >
                <Plus className="w-3.5 h-3.5" />
              </button>
            </div>
          </div>

          <div className="flex items-center gap-3 shrink-0">
            {toast ? (
              <span className="text-[11px] font-semibold whitespace-nowrap px-2.5 py-0.5 rounded bg-[#C4964C]/20 text-[#F7DA9B]">
                {toast}
              </span>
            ) : (
              <span className={`text-[10px] hidden xl:inline whitespace-nowrap ${t.ribbonMuted}`}>
                Hover any stat to remove · Click + to pin metrics
              </span>
            )}
            <button
              type="button"
              onClick={handleAdvanceCycle}
              title="Advance 1 cycle (updates treasury, convoys, gift cooldowns, organic relations & garrison recovery)"
              className="px-2.5 py-1 rounded text-[11px] font-semibold bg-[#1E2E26] border border-[#3E6A54] text-[#D8F3E4] hover:border-[#62B888] hover:text-white flex items-center gap-1.5 transition-colors whitespace-nowrap"
            >
              <FastForward className="w-3.5 h-3.5 text-[#67D49A]" />
              +1 Cycle
            </button>
            <button
              type="button"
              onClick={() => {
                if (embedded) {
                  ledgerApi
                    .openXaeroMap({})
                    .then((res) => notify(res?.message || "Opening Xaero's World Map…"))
                    .catch((err) => notify(err?.message || "Could not open Xaero's World Map"));
                  return;
                }
                setXaeroFocusTarget(null);
                setXaeroMapOpen(true);
              }}
              className="px-2.5 py-1 rounded text-[11px] font-semibold bg-[#15242A] border border-[#3B5964] text-[#F1E8D8] hover:border-[#C4964C] hover:text-white flex items-center gap-1.5 transition-colors whitespace-nowrap"
            >
              <MapIcon className="w-3.5 h-3.5 text-[#E4BD70]" />
              Xaero Map
            </button>
          </div>

          {/* Categorized Nested Dropdown Menu for Adding/Removing Ribbon Metrics */}
          {addMenuOpen && (
            <>
              <div
                className="fixed inset-0 z-30"
                onClick={() => setAddMenuOpen(false)}
              />
              <div className="absolute left-4 top-[40px] z-40 w-[420px] rounded-lg bg-[#141E25] border border-[#344858] shadow-2xl overflow-hidden flex text-[#ECE6DA]">
                {/* Left Categories */}
                <div className="w-36 bg-[#0F171D] border-r border-[#24323F] py-1.5">
                  <div className="px-3 py-1 text-[9px] uppercase tracking-widest text-[#7E92A4] font-bold">
                    Categories
                  </div>
                  {RIBBON_CATALOG.map((group) => {
                    const active = group.category === activeMenuCat;
                    return (
                      <button
                        key={group.category}
                        type="button"
                        onMouseEnter={() => setActiveMenuCat(group.category)}
                        onClick={() => setActiveMenuCat(group.category)}
                        className={`w-full px-3 py-2 text-xs text-left flex items-center justify-between transition-colors ${
                          active
                            ? 'bg-[#1D2B37] text-[#F5E6C8] font-semibold'
                            : 'text-[#A7B5C4] hover:text-white'
                        }`}
                      >
                        <span>{group.category}</span>
                        <ChevronRight className="w-3 h-3 opacity-60" />
                      </button>
                    );
                  })}
                </div>

                {/* Right Category Metrics */}
                <div className="flex-1 p-2.5 space-y-1">
                  <div className="px-1.5 pb-1 text-[10px] uppercase tracking-wider text-[#C4964C] font-semibold">
                    {activeMenuCat} Indicators
                  </div>
                  {(
                    RIBBON_CATALOG.find((g) => g.category === activeMenuCat)?.items || []
                  ).map((item) => {
                    const pinned = pinnedMetrics.includes(item.id);
                    return (
                      <button
                        key={item.id}
                        type="button"
                        onClick={() => toggleMetric(item.id)}
                        className={`w-full px-2.5 py-2 rounded text-left flex items-center justify-between gap-2 transition-colors ${
                          pinned
                            ? 'bg-[#C4964C]/16 border border-[#C4964C]/50'
                            : 'hover:bg-[#1D2A36] border border-transparent'
                        }`}
                      >
                        <div>
                          <div className="text-xs font-semibold text-[#F2ECE0]">
                            {item.label}
                          </div>
                          <div className="text-[10px] text-[#8E9EAD]">{item.desc}</div>
                        </div>
                        <span
                          className={`text-[10px] font-semibold px-1.5 py-0.5 rounded shrink-0 ${
                            pinned
                              ? 'bg-[#C4964C] text-[#141008]'
                              : 'bg-[#212E3B] text-[#A8B6C4]'
                          }`}
                        >
                          {pinned ? 'Pinned' : '+ Add'}
                        </span>
                      </button>
                    );
                  })}
                </div>
              </div>
            </>
          )}
        </div>
      )}

      {/* 3. MAIN WORKSPACE CANVAS */}
      <main className={`flex-1 flex flex-col min-h-0 ${isGothicPersonalTab ? 'bg-[#0D0A0E]' : t.canvas}`}>
        {topTab === 'realm' && embedded && !hasKingdom && (
          <iframe
            title="Establish Kingdom"
            src={`./legacy.html?embed=kingdom#${encodeURIComponent(ledgerApi.getSessionToken())}`}
            className="w-full flex-1 border-0 min-h-[760px]"
          />
        )}

        {topTab === 'realm' && (!embedded || hasKingdom) && (
            <RealmTab
            themeMode={themeMode}
            subTab={realmSub}
            onSubTabChange={setRealmSub}
            kingdom={kingdom}
            members={members}
            holdings={holdings}
            selectedHoldId={selectedHoldId}
            onSelectHoldId={setSelectedHoldId}
            regiments={regiments}
            villages={villages}
            traditionsLocked={embedded && hasKingdom}
            foundingCost={foundingCost}
            onEstablishHold={() =>
              ledgerApi
                .postLegacyAction({ type: 'establish_hold' })
                .then((res) => notify(res?.message || "Opening Xaero's World Map…"))
                .catch((err) => notify(err?.message || 'Cannot establish hold'))
            }
            onRenameKingdom={(name) => {
              setKingdom((k) => ({ ...k, name }));
              notify(`Realm renamed to ${name}`);
            }}
            onChangeColor={(color) => {
              setKingdom((k) => ({ ...k, color }));
              notify(`Banner RGB color updated to ${color}`);
            }}
            onChangeTraditions={(majorId, minorId) => {
              const maj = PRIMARY_TRADITIONS.find((x) => x.id === majorId);
              const min = SECONDARY_TRADITIONS.find((x) => x.id === minorId);
              setKingdom((k) => ({
                ...k,
                majorTraditionId: majorId,
                minorTraditionId: minorId,
                majorTradition: maj ? `${maj.name} (${maj.playstyle})` : k.majorTradition,
                minorTradition: min ? `${min.name} (${min.playstyle})` : k.minorTradition,
              }));
              notify(`Culture traditions updated: ${maj?.name || majorId} + ${min?.name || minorId}`);
            }}
            onBuildInfra={handleBuildInfra}
            onUpgradeInfra={handleUpgradeInfra}
            onDeconstructInfra={handleDeconstructInfra}
            garrisonTemplates={garrisonTemplates}
            onAssignGarrisonTemplate={handleAssignGarrisonTemplate}
            onCustomizeGarrison={(hold) => {
              if (embedded) {
                openReal3DWorkshop();
                return;
              }
              setUnitCustomizer({
                mode: 'garrison',
                templateId: hold.garrisonTemplateId,
                targetHoldId: hold.id,
              });
            }}
            onOpenCustomizer={(hold) => setCustomizingHold(hold)}
            onMusterAtHold={handleMusterAtHold}
            onReinforceHoldGarrison={handleReinforceHoldGarrison}
            onAssignRegimentToHold={handleAssignRegimentToHold}
            onUnstationRegiment={handleUnstationRegiment}
            onInspectRegiment={handleInspectRegiment}
            onBoostVillageStanding={handleBoostVillage}
            onLocateOnMap={handleLocateOnMap}
            onJumpToConvoys={() => {
              setTopTab('economy');
              setEconomySub('convoys');
            }}
            onNotify={notify}
          />
        )}

        {topTab === 'economy' && (
          <EconomyTab
            themeMode={themeMode}
            subTab={economySub}
            onSubTabChange={setEconomySub}
            treasury={kingdom.treasury}
            holdings={holdings}
            convoys={convoys}
            regiments={regiments}
            marketStock={marketStock}
            realms={realms}
            onToggleConvoyThreatAware={handleToggleConvoyThreatAware}
            onToggleConvoyAvoidRealm={handleToggleConvoyAvoidRealm}
            onAddConvoyWaypoint={handleAddConvoyWaypoint}
            onRemoveConvoyWaypoint={handleRemoveConvoyWaypoint}
            onToggleEscort={handleToggleEscort}
            onDispatchConvoy={handleDispatchConvoy}
            onBuyMarketItem={handleBuyMarketItem}
            onLocateOnMap={handleLocateOnMap}
            onNotify={notify}
          />
        )}

        {topTab === 'military' && (
          <MilitaryTab
            themeMode={themeMode}
            subTab={militarySub}
            onSubTabChange={setMilitarySub}
            directive={kingdom.directive}
            onChangeDirective={handleChangeDirective}
            treasury={kingdom.treasury}
            holdings={holdings}
            battalions={battalions}
            regiments={regiments}
            regimentTemplates={regimentTemplates}
            convoys={convoys}
            realms={realms}
            selectedBattalionId={selectedBattalionId}
            onSelectBattalionId={setSelectedBattalionId}
            selectedRegimentId={selectedRegimentId}
            onSelectRegimentId={setSelectedRegimentId}
            preselectedMusterHoldId={musterHoldTargetId}
            onCreateBattalion={handleCreateBattalion}
            onSetBattalionSpec={handleSetBattalionSpec}
            onToggleBattalionAuto={handleToggleBattalionAuto}
            onToggleRegimentInBattalion={handleToggleRegimentInBattalion}
            onSetBattalionRegiments={handleSetBattalionRegiments}
            onUpdateBattalionPlacements={handleUpdateBattalionPlacements}
            onOrderBattalion={handleOrderBattalion}
            onAssembleBattalion={handleAssembleBattalion}
            onDisbandBattalion={handleDisbandBattalion}
            onOrderRegiment={handleOrderRegiment}
            onReinforceRegiment={handleReinforceRegiment}
            onMusterRegiment={handleMusterRegiment}
            onCustomizeRegiment={(templateId, targetRegimentId) => {
              if (embedded) {
                openReal3DWorkshop();
                return;
              }
              setUnitCustomizer({
                mode: 'regiment',
                templateId,
                targetRegimentId,
              });
            }}
            onPressVassalization={(id) => handleExecuteDecree(id, 'vassalize')}
            onSeekPeace={(id) => handleExecuteDecree(id, 'peace')}
            onLocateOnMap={handleLocateOnMap}
            onNotify={notify}
          />
        )}

        {topTab === 'diplomacy' && (
          <DiplomacyTab
            themeMode={themeMode}
            subTab={diplomacySub}
            onSubTabChange={setDiplomacySub}
            realms={realms}
            playerSummary={{
              name: kingdom.name,
              heraldry: kingdom.heraldry,
              holdingsCount: holdings.length,
              troops: regiments.reduce((s, r) => s + r.strength, 0),
              treasury: kingdom.treasury,
              netIncome: netCycle,
              wars: activeWarCount,
            }}
            onExecuteDecree={handleExecuteDecree}
            onLocateOnMap={handleLocateOnMap}
          />
        )}

        {topTab === 'faith' &&
          (embedded ? (
            <iframe
              title="Faith"
              src={`./legacy.html?embed=faith#${encodeURIComponent(ledgerApi.getSessionToken())}`}
              className="w-full flex-1 border-0 min-h-[760px] bg-[#0D0A0E]"
            />
          ) : (
            <FaithTab
              profile={personalProfile}
              onSelectFaith={(faithId) => {
                const f = FAITHS.find((x) => x.id === faithId);
                setPersonalProfile((p) => ({ ...p, activeFaithId: faithId, faithPiety: 25 }));
                notify(`Pledged faith to ${f?.name || 'new faith'}`);
                addChronicle(
                  'personal',
                  `Pledged Faith to ${f?.name}`,
                  'Personal devotion and piety path updated under Faith.',
                  ['Faith', f?.name || 'Religion', 'Piety'],
                );
              }}
            />
          ))}

        {topTab === 'ascendancies' &&
          (embedded ? (
            <iframe
              title="Panoramic Aptitude Web"
              src={`./legacy.html?embed=pacts#${encodeURIComponent(ledgerApi.getSessionToken())}`}
              className="w-full flex-1 border-0 min-h-[760px] bg-[#0D0A0E]"
            />
          ) : (
            <AscendanciesMuralTab onNotify={notify} />
          ))}

        {topTab === 'renown' && (
          <RenownTab
            themeMode={themeMode}
            profile={personalProfile}
            onEquipTitle={(titleName) => {
              setPersonalProfile((p) => ({ ...p, activeTitle: titleName }));
              notify(`Equipped title: ${titleName}`);
              addChronicle(
                'personal',
                `Title Equipped: ${titleName}`,
                `Your public heraldry now announces you as "${titleName}".`,
                ['Renown', 'Title', titleName],
              );
            }}
            onLocateOnMap={handleLocateOnMap}
          />
        )}

        {topTab === 'chronicle' && (
          <ChronicleTab
            themeMode={themeMode}
            entries={chronicle}
            onLocateOnMap={handleLocateOnMap}
          />
        )}
      </main>

      {/* Interactive Xaero World Map Overlay with Grouped Formed Battalions */}
      {xaeroMapOpen && (
        <XaeroWorldMapModal
          themeMode={themeMode}
          focusTarget={xaeroFocusTarget}
          kingdomHeraldry={kingdom.heraldry}
          holdings={holdings}
          battalions={battalions}
          regiments={regiments}
          convoys={convoys}
          realms={realms}
          onOpenBattalionInLedger={(batId) => {
            setSelectedBattalionId(batId);
            setTopTab('military');
            setMilitarySub('battalions');
            setXaeroMapOpen(false);
          }}
          onOpenRegimentInLedger={(regId) => {
            setSelectedRegimentId(regId);
            setTopTab('military');
            setMilitarySub('regiments');
            setXaeroMapOpen(false);
          }}
          onOpenHoldInLedger={(holdId) => {
            setSelectedHoldId(holdId);
            setTopTab('realm');
            setRealmSub('holdings');
            setXaeroMapOpen(false);
          }}
          onOrderBattalion={handleOrderBattalion}
          onToggleBattalionAuto={handleToggleBattalionAuto}
          onClose={() => setXaeroMapOpen(false)}
        />
      )}
      </div>
    </div>
  );
}
