package com.bannerclaim;

/** Infrastructure construction utility in real decision scoring. A personality
 * is a preference, not a fixed build queue; emergency need and affordability
 * remain authoritative in NpcKingdomManager.reviewInfrastructure. */
final class KingdomInfrastructurePersonality {
    private KingdomInfrastructurePersonality() {}
    static double weight(String personality,String primary,String secondary,
                         HoldingInfrastructure.Category category,String charter,boolean threatened){
        String p=personality==null?"":personality.toLowerCase(java.util.Locale.ROOT);
        double score=switch(p){
            case "mercantile" -> switch(category){case MARKET,ROADS->26;case FARMS->9;default->-5;};
            case "militarist","aggressive" -> switch(category){case WORKSHOP,BARRACKS->25;case FORT->9;default->-3;};
            case "expansionist","ambitious" -> switch(category){case ROADS,BARRACKS,FARMS->16;case ADMIN->10;default->0;};
            case "protective","cautious" -> switch(category){case FORT,BARRACKS->24;case ADMIN->9;default->0;};
            case "patient","frugal" -> switch(category){case FARMS,ADMIN->22;case MARKET->11;default->-3;};
            case "treacherous","vengeful" -> switch(category){case INTELLIGENCE,WORKSHOP->24;case FORT->9;default->-2;};
            case "diplomatic" -> switch(category){case MARKET,ROADS,INTELLIGENCE->17;default->0;};
            case "pragmatic" -> switch(category){case FARMS,ADMIN,WORKSHOP->12;default->3;};
            case "isolationist" -> switch(category){case FORT,FARMS,INTELLIGENCE->17;case MARKET->-10;default->0;};
            default -> 0;
        };
        if(threatened&&(category==HoldingInfrastructure.Category.FORT||category==HoldingInfrastructure.Category.BARRACKS))score+=15;
        if(charter.equals("exports")||charter.equals("exchange")||charter.equals("merchant")){
            if(p.equals("mercantile")||p.equals("diplomatic"))score+=13;
        }
        if(charter.equals("citadel")||charter.equals("outworks")||charter.equals("quarters")){
            if(p.equals("protective")||p.equals("cautious"))score+=14;
        }
        if(charter.equals("chancery")||charter.equals("granaries")||charter.equals("civic")){
            if(p.equals("patient")||p.equals("frugal"))score+=14;
        }
        if(charter.equals("spies")||charter.equals("counter")){
            if(p.equals("treacherous")||p.equals("vengeful"))score+=15;
        }
        // Kingdom TYPE remains a second independent source of specialization.
        String types=(primary==null?"":primary)+":"+(secondary==null?"":secondary);
        if(types.contains("merchant")||types.contains("trader"))
            if(category==HoldingInfrastructure.Category.MARKET)score+=5;
        if(types.contains("war")||types.contains("military"))
            if(category==HoldingInfrastructure.Category.BARRACKS)score+=5;
        return score;
    }
}
