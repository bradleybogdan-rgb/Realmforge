package com.bannerclaim;

import java.util.*;

/** Gameplay identity independent of visual culture. Every listed rule is consumed by
 * NpcKingdomManager; values are additive percentage points or flat dice bonuses.
 * New mechanics can add a key and its real consumer without rewriting save data. */
final class KingdomIdentity {
    private KingdomIdentity(){}
    record Kind(String id,String name,String description,String rules){}
    private static Kind k(String id,String name,String lore,String rules){return new Kind(id,name,lore,rules);}
    static final Kind[] PRIMARY={
        k("merchant_republic","Merchant Republic","Commercial councils value profitable exchange and small professional forces.","trade=30;upkeep=20;income=5"),
        k("military_dictatorship","Military Dictatorship","A centralized army state that recruits rapidly at the expense of commerce.","recruit=-20;attack=2;trade=-20"),
        k("feudal_monarchy","Feudal Monarchy","Hereditary lords support resilient castles but mobilize slowly.","garrison=2;upgrade=-15;speed=-15;reclaim=15"),
        k("imperial_dominion","Imperial Dominion","A territorial bureaucracy extracts wealth from holdings but requires costly administration.","income=20;upkeep=15;expansion=-10"),
        k("warrior_confederacy","Warrior Confederacy","Independent warbands travel quickly and are difficult to maintain behind walls.","speed=20;recruit=-15;garrison=-2"),
        k("theocracy","Theocracy","A zealous ruling order maintains morale but struggles to build profitable trade.","fatigue=-20;defense=2;trade=-15"),
        k("aristocratic_oligarchy","Aristocratic Oligarchy","Wealthy nobles field capable but costly professional regiments.","income=15;regiment=2;recruit=25"),
        k("tribal_coalition","Tribal Coalition","Loose clans raise soldiers cheaply but collect fewer taxes.","recruit=-25;speed=10;income=-15"),
        k("free_cities_league","Free Cities League","Independent cities favor commerce and investment over aggressive warfare.","trade=25;upgrade=-15;attack=-2"),
        k("militant_order","Militant Order","A disciplined military brotherhood excels in direct battles but needs expensive supplies.","regiment=2;garrison=1;upkeep=25"),
        k("expansionist_empire","Expansionist Empire","A conquering state converts territory into revenue but exhausts its people.","income=15;attack=1;fatigue=25;reclaim=10"),
        k("isolationist_realm","Isolationist Realm","A self-reliant polity defends its homeland and mistrusts foreign commerce.","income=15;garrison=2;trade=-30;reclaim=20")
    };
    static final Kind[] SECONDARY={
        k("oathbreakers","Oathbreakers","Exiled warrior orders defend their new masters, but inspire little trust.","garrison=2;goodwill=-15;reclaim=10"),
        k("conquerors","Conquerors","Veterans of expansion take holdings aggressively but suffer from attrition.","attack=2;fatigue=20"),
        k("merchant_princes","Merchant Princes","Powerful merchants improve route profitability while raising military costs.","trade=25;recruit=15"),
        k("iron_legion","Iron Legion","Professional drilled regiments win engagements but cost more to raise.","regiment=2;recruit=20"),
        k("marauders","Marauders","Mobile raiders extract more emeralds from defeated enemies but neglect trade.","speed=15;loot=50;trade=-20"),
        k("stonewardens","Stonewardens","Fortress specialists defend holdings but field slow armies.","garrison=3;speed=-15"),
        k("nomads","Nomads","Roaming warbands travel quickly with minimal upkeep but tax fewer holdings.","speed=25;upkeep=-15;income=-20"),
        k("zealots","Zealots","Fanatics fight harder and tolerate longer wars at the expense of commerce.","attack=1;fatigue=-20;trade=-20"),
        k("diplomats","Diplomats","Envoys cultivate shared-enemy cooperation and trade but avoid pitched offensives.","goodwill=25;trade=15;attack=-1"),
        k("isolationists","Isolationists","Self-sufficient houses resist foreign influence and protect domestic revenue.","income=20;trade=-25"),
        k("necromancers","Necromancers","Unorthodox recruitment lowers soldier costs but reduces diplomatic goodwill.","recruit=-20;goodwill=-25"),
        k("imperial_bureaucrats","Imperial Bureaucrats","Tax administrators maximize domestic income and streamline construction.","income=20;upgrade=-10;recruit=10"),
        k("warlords","Warlords","Military chieftains favor hard-hitting assaults over economical forces.","attack=2;upkeep=20"),
        k("shadow_court","Shadow Court","Secretive rulers favor profitable raids and influence but neglect static defenses.","loot=50;goodwill=15;garrison=-2"),
        k("free_traders","Free Traders","Independent caravans produce income but rely on expensive protection.","trade=30;upkeep=10"),
        k("frontier_clans","Frontier Clans","Border settlements maintain sturdy defenses and raise soldiers locally.","garrison=2;recruit=-15;trade=-15;reclaim=20")
    };
    static final Kind[] PERSONALITY={
        k("aggressive","Aggressive","Accepts thinner odds and prioritizes attacks on weaker neighbors.","risk=-15;opportunity=-20"),
        k("cautious","Cautious","Requires more superiority before attacking and withdraws sooner.","risk=25;retreat=-20"),
        k("opportunistic","Opportunistic","Gives more weight to exposed enemy holdings and favorable invasion windows.","opportunity=-25;risk=-5"),
        k("mercantile","Mercantile","Values trade partners and retains more treasury before recruiting.","trade_bias=30;reserve=25"),
        k("expansionist","Expansionist","Accepts smaller invasion advantages and prefers larger field armies.","opportunity=-15;army=25"),
        k("isolationist","Isolationist","Prefers a smaller field army and requires better odds for invasions.","army=-20;risk=20;reclaim=15"),
        k("diplomatic","Diplomatic","Values trade relationships and seeks fatigue-driven peace sooner.","trade_bias=30;peace=-15;reclaim=-20"),
        k("militarist","Militarist","Keeps a larger standing army even during peace.","army=35;reserve=-10"),
        k("frugal","Frugal","Disbands surplus regiments sooner and saves a larger treasury reserve.","army=-30;reserve=40"),
        k("vengeful","Vengeful","More readily attacks a hostile rival and resists fatigue-driven peace.","opportunity=-20;peace=20;reclaim=35"),
        k("pragmatic","Pragmatic","Withdraws sooner from losing battles and seeks peace earlier.","retreat=-15;peace=-15;reclaim=-10"),
        k("stubborn","Stubborn","Maintains campaigns longer and delays voluntary withdrawal.","commit=35;retreat=25"),
        k("ambitious","Ambitious","Takes greater military risks and maintains more troops.","risk=-15;army=20"),
        k("protective","Protective","Withdraws threatened regiments sooner and tolerates fewer offensive risks.","retreat=-20;risk=15;reclaim=25"),
        k("treacherous","Treacherous","Values existing trade less when considering conquest.","trade_bias=-40;opportunity=-15"),
        k("patient","Patient","Builds a larger treasury before military spending and commits longer to plans.","reserve=35;commit=20")
    };
    private static final Map<String,String> RULES=Map.ofEntries(
        Map.entry("income","holding income per 30-minute economic cycle"),
        Map.entry("trade","emeralds from each virtual trade route per 30-minute cycle"),
        Map.entry("upkeep","total regiment and garrison upkeep per 30-minute cycle"),
        Map.entry("recruit","emerald cost of regiment recruitment and replacement soldiers"),
        Map.entry("upgrade","emerald cost of holding and garrison upgrades"),
        Map.entry("fatigue","proportional weariness per destroyed regiment (25 / active regiments) and captured holding (45 / holdings), not a flat point bonus"),
        Map.entry("speed","virtual regiment movement speed"),
        Map.entry("goodwill","positive relation points from trade and shared enemies"),
        Map.entry("loot","emerald reward when defeating enemy regiments or capturing holdings"),
        Map.entry("garrison","flat bonus to 1d20 garrison defense rolls"),
        Map.entry("company","flat bonus to 1d20 regiment combat rolls"),
        Map.entry("attack","flat bonus to 1d20 offensive regiment combat rolls"),
        Map.entry("defense","flat bonus to 1d20 defensive regiment combat rolls"),
        Map.entry("expansion","growth points required to establish a new holding"),
        Map.entry("risk","strategic attack-margin multiplier (negative = more aggressive)"),
        Map.entry("retreat","withdrawal enemy-to-friendly ratio threshold (negative = retreats sooner)"),
        Map.entry("opportunity","local conquest odds and hostility threshold for an exposed border holding (negative = more opportunistic)"),
        Map.entry("reclaim","ancestral reclamation opportunity score: +18 for targeting a founded holding, +8 per occupied founded holding (capped at +40 for the per-holding portion)"),
        Map.entry("trade_bias","trade income lost if conquest breaks a route, as scored by the AI"),
        Map.entry("reserve","minimum treasury reserve before discretionary spending"),
        Map.entry("army","desired peacetime and wartime standing-company count"),
        Map.entry("peace","war fatigue points needed for negotiated peace (negative = sooner)"),
        Map.entry("commit","minimum strategic campaign commitment duration")
    );
    static Kind get(Kind[] pool,String id){for(Kind k:pool)if(k.id().equals(id))return k;return pool[0];}
    static String defaultId(Kind[] pool,UUID uuid,int salt){long mixed=uuid.getMostSignificantBits() ^ Long.rotateLeft(uuid.getLeastSignificantBits(),salt&63);
        mixed^=salt*0x9e3779b97f4a7c15L;
        mixed^=(mixed>>>33);mixed*=0xff51afd7ed558ccdL;
        mixed^=(mixed>>>33);
        return pool[Math.floorMod((int)mixed,pool.length)].id();}
    static String randomId(Kind[] pool){return pool[java.util.concurrent.ThreadLocalRandom.current().nextInt(pool.length)].id();}
    private static Map<String,Integer> parse(String rules){Map<String,Integer> values=new LinkedHashMap<>();for(String s:rules.split(";")){String[] a=s.split("=");values.put(a[0],Integer.parseInt(a[1]));}return values;}
    private static final Map<Kind,Map<String,Integer>> CACHED_RULES=new HashMap<>();
    static {
        for(Kind k:PRIMARY)CACHED_RULES.put(k,Map.copyOf(parse(k.rules())));
        for(Kind k:SECONDARY)CACHED_RULES.put(k,Map.copyOf(parse(k.rules())));
        for(Kind k:PERSONALITY)CACHED_RULES.put(k,Map.copyOf(parse(k.rules())));
    }
    static int modifier(String primary,String secondary,String key){return CACHED_RULES.get(get(PRIMARY,primary)).getOrDefault(key,0)+CACHED_RULES.get(get(SECONDARY,secondary)).getOrDefault(key,0);}
    static int personality(String id,String key){return CACHED_RULES.get(get(PERSONALITY,id)).getOrDefault(key,0);}
    static int applyPercent(int base,int percent){return Math.max(0,(int)Math.round(base*(100.0+percent)/100.0));}
    static int applyPercentCeil(int base,int percent){return Math.max(1,(int)Math.ceil(base*(100.0+percent)/100.0));}
    /** Dashboard presentation: decision personality before primary and secondary types. */
    static List<String> profile(String primary,String secondary,String personality){
        List<String> lines=new ArrayList<>();
        Kind ai=get(PERSONALITY,personality),p=get(PRIMARY,primary),s=get(SECONDARY,secondary);
        lines.add("PERSONALITY PROFILE: "+ai.description());
        add(lines,ai.rules(),"AI PREFERENCE");
        lines.add("PRIMARY PROFILE: "+p.description());
        add(lines,p.rules(),"PRIMARY EFFECT");
        lines.add("SECONDARY PROFILE: "+s.description());
        add(lines,s.rules(),"SECONDARY EFFECT");
        return lines;
    }
    /** Explain active, numerically defined trait effects using the same rules as the NPC dashboard. */
    static List<String> effectDetails(Kind kind){
        List<String> lines=new ArrayList<>();
        add(lines,kind.rules(),"ACTIVE MODIFIER");
        return lines;
    }
    static List<String> details(String primary,String secondary,String personality){
        List<String> lines=new ArrayList<>();
        Kind p=get(PRIMARY,primary),s=get(SECONDARY,secondary),ai=get(PERSONALITY,personality);
        lines.add("PRIMARY TYPE: "+p.name()+" - "+p.description());
        add(lines,p.rules(),"Primary");
        lines.add("SECONDARY TYPE: "+s.name()+" - "+s.description());
        add(lines,s.rules(),"Secondary");
        lines.add("COMBINED ACTIVE TYPE MODIFIERS (primary + secondary):");
        Set<String> combinedKeys=new LinkedHashSet<>(CACHED_RULES.get(p).keySet());
        combinedKeys.addAll(CACHED_RULES.get(s).keySet());
        for(String key:combinedKeys){
            int value=modifier(primary,secondary,key);
            String unit=Set.of("garrison","company","attack","defense").contains(key)?" roll points":"%";
            lines.add("Net "+(value>=0?"+":"")+value+unit+" "+RULES.getOrDefault(key,key)+".");
        }
        lines.add("PERSONALITY: "+ai.name()+" - "+ai.description());
        add(lines,ai.rules(),"Personality (AI preference)");
        lines.add("STRATEGIC PREFERENCE: These are decision score weights, not combat modifiers. The highest-value actual opportunity still determines spending.");
        for(ForeignPolicyMath.Focus focus:ForeignPolicyMath.Focus.values()){
            int personalityWeight=ForeignPolicyMath.preference(personality,"","",focus);
            int primaryWeight=ForeignPolicyMath.preference("",primary,"",focus);
            int secondaryWeight=ForeignPolicyMath.preference("","",secondary,focus);
            int total=personalityWeight+primaryWeight+secondaryWeight;
            if(total!=0)lines.add("DECISION WEIGHT: "+focus.name().replace('_',' ')+" +"+total+
                " priority points (personality +"+personalityWeight+", primary +"+primaryWeight+
                ", secondary +"+secondaryWeight+"). Actual situation scores shown on Politics tab.");
        }
        return lines;
    }
    private static void add(List<String> lines,String rules,String source){
        for(var e:parse(rules).entrySet()){
            String key=e.getKey();int value=e.getValue();
            String unit=Set.of("garrison","company","attack","defense").contains(key)?" roll points":
                key.equals("peace")?" points":"%";
            if(key.equals("fatigue"))
                lines.add(source+": "+(value>=0?"+":"")+value+
                    "% of the size-adjusted weariness caused by each destroyed regiment or lost holding (not per soldier).");
            else lines.add(source+": "+(value>=0?"+":"")+value+unit+" "+RULES.getOrDefault(key,key)+".");
        }
    }
}
