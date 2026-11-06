package com.bannerclaim;

import java.util.*;
/** One troop classification and establishment table for player, NPC and Regiment Lab.
 * Roles are identified from real HYW recruitment-item IDs, never client-provided names. */
final class RegimentTypes {
    enum Role { INFANTRY, SHIELD, PIKE, ARCHER, GUNNER, CAVALRY, ARTILLERY, SPECIAL }
    private RegimentTypes(){}
    /** Ten slots for every newly formed player/NPC company. Existing saved
     * patrols retain their original roster and strength on deserialization. */
    static int strength(Role role){return 10;}
    static Role category(String name){
        String s=name==null?"":name.toLowerCase(Locale.ROOT);
        if(s.contains("siege_engineer")||s.contains("trebuchet")||s.contains("mangonel")||s.contains("cannon")||s.contains("culverin")||s.contains("bombard")||s.contains("springald")||s.contains("ribauldequin")||s.contains("nest_of_bees"))return Role.ARTILLERY;
        if(s.contains("mounted")||s.contains("cavalry")||s.contains("lancer")||s.contains("horseman")||s.contains("knight"))return Role.CAVALRY;
        if(s.contains("matchlock")||s.contains("handgonne")||s.contains("musket")||s.contains("rifle")||s.contains("arquebus")||s.contains("handgun"))return Role.GUNNER;
        if(s.contains("archer")||s.contains("crossbow")||s.contains("longbow"))return Role.ARCHER;
        if(s.contains("pike")||s.contains("spear_man")||s.contains("spearman")||s.contains("halberd")||s.contains("polearm"))return Role.PIKE;
        if(s.contains("shield"))return Role.SHIELD;
        if(s.contains("elite")||s.contains("hero")||s.contains("champion"))return Role.SPECIAL;
        return Role.INFANTRY;
    }
    static Role dominant(Collection<String> units){
        EnumMap<Role,Integer> counts=new EnumMap<>(Role.class);
        for(String item:units)if(item!=null&&!item.isBlank())counts.merge(category(item),1,Integer::sum);
        if(counts.isEmpty())return Role.INFANTRY;
        if(counts.getOrDefault(Role.ARTILLERY,0)>0 && counts.getOrDefault(Role.ARTILLERY,0)>=units.size()/2)return Role.ARTILLERY;
        return counts.entrySet().stream().max(Comparator.<Map.Entry<Role,Integer>>comparingInt(Map.Entry::getValue)
            .thenComparingInt(e->-e.getKey().ordinal())).orElseThrow().getKey();
    }
    static List<String> defaultItems(String composition,String artilleryType){
        Role role=switch(composition.toUpperCase(Locale.ROOT)){
            case "SHIELD","HEAVY" -> Role.SHIELD;
            case "PIKE","PIKES" -> Role.PIKE;
            case "ARCHERS","ARCHER","CROSSBOW" -> Role.ARCHER;
            case "MATCHLOCK","RIFLE","GUNNER" -> Role.GUNNER;
            case "CAVALRY" -> Role.CAVALRY;
            case "ARTILLERY" -> Role.ARTILLERY;
            case "ELITE","SPECIAL","RESERVE" -> Role.SPECIAL;
            default -> Role.INFANTRY;
        };
        int count=strength(role);
        ArrayList<String> roster=new ArrayList<>(count);
        for(int i=0;i<count;i++){
            String unit=switch(role){
                case SHIELD -> "shieldman";case PIKE -> "spear_man";
                case ARCHER -> composition.equalsIgnoreCase("CROSSBOW")?"crossbowman":"archer";case GUNNER -> composition.equalsIgnoreCase("RIFLE")?"handgonne_man":"matchlock_man_2";
                case CAVALRY -> "mounted_lancer";case SPECIAL -> "warrior";
                case ARTILLERY -> i%2==0?artilleryType:"siege_engineer";
                default -> "warrior";
            };
            roster.add((role==Role.ARTILLERY&&i%2==0?"hundred_years_war:":"hundred_years_war:scroll_")+unit);
        }
        return roster;
    }
    static String canonical(String category){return switch(category.toUpperCase(Locale.ROOT)){
        case "MILITIA","MIXED" -> "INFANTRY";
        case "HEAVY" -> "SHIELD";
        case "ELITE" -> "SPECIAL";
        default -> category.toUpperCase(Locale.ROOT);
    };}
    static String recommendedFormation(String composition){return switch(canonical(composition)){
        case "SHIELD" -> "shield_wall";
        case "PIKE" -> "pike_hedge";
        case "ARCHERS","MATCHLOCK","RIFLE" -> "volley_line";
        case "CAVALRY" -> "wedge";
        case "ARTILLERY" -> "battery";
        default -> "square";
    };}
    static int plannedCount(String composition){return defaultItems(canonical(composition),"springald").size();}
}
