import type { LedgerThemeMode } from '../../types/ledger';

export interface ThemeClasses {
  shell: string;
  topBar: string;
  ribbon: string;
  ribbonDivider: string;
  ribbonBrand: string;
  ribbonText: string;
  ribbonMuted: string;
  ribbonChipHover: string;
  canvas: string;
  subTabBar: string;
  subTabActive: string;
  subTabInactive: string;
  sidebarRail: string;
  /** Tier 1: Dominant Hero Dossier (elevated + 2px gold crown edge + tactile grain) */
  heroCard: string;
  heroStrip: string;
  /** Tier 2: Interactive Workbench / Command Deck (distinct dotted drafting texture + header bar) */
  workbenchCard: string;
  workbenchHeader: string;
  /** Tier 3: Supporting Reference / Open Catalog (flatter, quieter surface) */
  referenceCard: string;
  card: string;
  cardHover: string;
  well: string;
  listRow: string;
  listRowSelected: string;
  divider: string;
  textPrimary: string;
  textSecondary: string;
  textMuted: string;
  heading: string;
  input: string;
  btnPrimary: string;
  btnSecondary: string;
  btnDanger: string;
  btnGhost: string;
  badgeNeutral: string;
  progressTrack: string;
}

export function getTheme(mode: LedgerThemeMode): ThemeClasses {
  if (mode === 'slate') {
    return {
      shell: 'bg-[#0C0F14] text-[#ECE6DA]',
      topBar: 'bg-[#0B0F14] border-b border-[#1E2733] text-[#F4EDE0]',
      ribbon: 'surface-slate-ribbon border-b border-[#2B3D4B] text-[#E6DFD1] shadow-[inset_0_1px_0_rgba(196,150,76,0.2)]',
      ribbonDivider: 'border-[#2D4150]',
      ribbonBrand: 'text-[#F8F1E3]',
      ribbonText: 'text-[#DBE4EC]',
      ribbonMuted: 'text-[#8FA4B5]',
      ribbonChipHover: 'hover:bg-[#243644]',
      canvas: 'bg-[#0F131A]',
      subTabBar: 'bg-[#121720] border-b border-[#222B38]',
      subTabActive: 'text-[#F7EFE0] border-b-2 border-[#C4964C]',
      subTabInactive: 'text-[#8E9CAD] border-b-2 border-transparent hover:text-[#E5DFD3]',
      sidebarRail: 'bg-[#12171F] border-[#222B37]',
      heroCard:
        'surface-slate-hero border border-[#2B3646] border-t-2 border-t-[#C4964C] shadow-[0_6px_20px_rgba(0,0,0,0.28)]',
      heroStrip: 'bg-[#10151D]/85 border-t border-[#242E3C]',
      workbenchCard:
        'surface-slate-workbench border border-[#2C3848] shadow-[inset_0_1px_0_rgba(255,255,255,0.03)]',
      workbenchHeader: 'bg-[#18202B]/95 border-b border-[#293444]',
      referenceCard: 'bg-[#141A23]/80 border border-[#212A36]',
      card: 'bg-[#161D27] border border-[#263140]',
      cardHover: 'hover:border-[#43556C]',
      well: 'bg-[#11161E] border border-[#222C3A]',
      listRow: 'bg-transparent hover:bg-[#19222E] border-b border-[#1D2531]',
      listRowSelected: 'bg-[#1D2736] border-b border-[#2A374A] shadow-[inset_3px_0_0_#C4964C]',
      divider: 'border-[#232D3B]',
      textPrimary: 'text-[#F1ECE2]',
      textSecondary: 'text-[#B2BDCB]',
      textMuted: 'text-[#7F8C9D]',
      heading: 'font-[var(--font-display)] text-[#F7EFE0]',
      input:
        'bg-[#0D1218] border border-[#2B3747] text-[#F1ECE2] placeholder:text-[#697687] focus:outline-none focus:border-[#C89B54]',
      btnPrimary:
        'bg-[#C4964C] text-[#141008] hover:bg-[#D5A85D] font-semibold shadow-xs transition-colors',
      btnSecondary:
        'bg-[#1D2633] border border-[#344356] text-[#E6E0D5] hover:border-[#C4964C] hover:text-white font-medium transition-colors',
      btnDanger:
        'bg-[#9A3333] text-[#FFF5F5] hover:bg-[#B23D3D] font-semibold transition-colors',
      btnGhost:
        'text-[#9BA8B8] hover:text-[#F1ECE2] hover:bg-[#1E2836] font-medium transition-colors',
      badgeNeutral: 'bg-[#1D2634] text-[#B8C4D2] border border-[#2E3B4D]',
      progressTrack: 'bg-[#0B0F15]',
    };
  }

  // Refined Vellum: Warm espresso crown header + bright contrasting linen ribbon + 4-tier parchment hierarchy
  return {
    shell: 'bg-[#1B1612] text-[#2B1F14]',
    topBar: 'bg-[#151210] border-b border-[#2E2720] text-[#F5ECDC]',
    ribbon: 'surface-vellum-ribbon border-b border-[#2E464F] text-[#EFE9DD] shadow-[inset_0_1px_0_rgba(196,150,76,0.24)]',
    ribbonDivider: 'border-[#314A53]',
    ribbonBrand: 'text-[#FAF3E6]',
    ribbonText: 'text-[#DCE6E9]',
    ribbonMuted: 'text-[#96AEB6]',
    ribbonChipHover: 'hover:bg-[#2B434B]',
    canvas: 'bg-[#EAE1CE]',
    subTabBar: 'bg-[#E2D7BF] border-b border-[#CCBC9B]',
    subTabActive: 'text-[#23180E] border-b-2 border-[#9A6F2E]',
    subTabInactive: 'text-[#6A553E] border-b-2 border-transparent hover:text-[#23180E]',
    sidebarRail: 'bg-[#E5DBCA] border-[#CEC0A3]',
    heroCard:
      'surface-vellum-hero border border-[#D4C5A6] border-t-2 border-t-[#A67832] shadow-[0_4px_14px_rgba(43,31,20,0.07)]',
    heroStrip: 'bg-[#F4ECDC]/90 border-t border-[#DDD0B5]',
    workbenchCard:
      'surface-vellum-workbench border border-[#CBBBA0] shadow-[inset_0_1px_0_rgba(255,255,255,0.65)]',
    workbenchHeader: 'bg-[#E7DCC4]/90 border-b border-[#CEBF9F]',
    referenceCard: 'bg-[#F7F2E6]/85 border border-[#DDD1B8]',
    card: 'bg-[#FAF6EC] border border-[#D7C9AE] shadow-[0_1px_2px_rgba(43,31,20,0.05)]',
    cardHover: 'hover:border-[#A67E3F]',
    well: 'bg-[#EFE6D4] border border-[#D5C7AA]',
    listRow: 'bg-transparent hover:bg-[#EFE6D4] border-b border-[#DBD0B8]',
    listRowSelected: 'bg-[#FAF6EC] border-b border-[#D2C2A3] shadow-[inset_3px_0_0_#A67832]',
    divider: 'border-[#D8CAAF]',
    textPrimary: 'text-[#261B11]',
    textSecondary: 'text-[#574330]',
    textMuted: 'text-[#7F6850]',
    heading: 'font-[var(--font-display)] text-[#21160C]',
    input:
      'bg-[#FCF9F2] border border-[#CBB997] text-[#261B11] placeholder:text-[#968068] focus:outline-none focus:border-[#9A6F2E]',
    btnPrimary:
      'bg-[#9A6F2E] text-[#FFF9EE] hover:bg-[#AD7E36] font-semibold shadow-xs transition-colors',
    btnSecondary:
      'bg-[#F7F1E4] border border-[#C7B694] text-[#332415] hover:border-[#9A6F2E] hover:bg-[#FCF9F2] font-medium transition-colors',
    btnDanger:
      'bg-[#96302D] text-[#FFF6F5] hover:bg-[#AE3A36] font-semibold transition-colors',
    btnGhost:
      'text-[#6B543D] hover:text-[#23180E] hover:bg-[#E5DAC2] font-medium transition-colors',
    badgeNeutral: 'bg-[#EBE2CE] text-[#53402D] border border-[#D3C4A6]',
    progressTrack: 'bg-[#DED2B8]',
  };
}
