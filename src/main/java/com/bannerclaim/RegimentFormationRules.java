package com.bannerclaim;

/** Immutable formation combat/march rules shared by every BannerAI regiment.
 * The virtual dice simulation can use the same numbers without loading entities. */
final class RegimentFormationRules {
    private RegimentFormationRules(){}
    static double speed(String kind){return switch(kind){
        case "shield_wall" -> .65;case "pike_hedge" -> .60;
        case "schiltron" -> .40;case "loose_order" -> 1.20;default -> 1;
    };}
    static double incoming(String kind,boolean projectile,boolean explosion,boolean frontal,
                           boolean rear,boolean eligible){
        if(!eligible)return 1;
        return switch(kind){
            case "shield_wall" -> projectile||explosion?.10:1;
            case "pike_hedge" -> projectile||explosion?1:frontal?.60:rear?1.30:1;
            case "schiltron" -> projectile||explosion?1:.70;
            case "loose_order" -> explosion?.60:projectile?1:1.25;
            case "volley_line" -> projectile?1:1.30;
            case "wedge" -> rear?1.25:1;
            default -> 1;
        };
    }
    static double outgoing(String kind,boolean projectile,boolean explosion,boolean charging){return switch(kind){
        case "wedge" -> !projectile&&!explosion&&charging?1.25:1;
        case "schiltron" -> !projectile&&!explosion?.75:1;
        case "volley_line" -> projectile?1.20:1;
        default -> 1;
    };}
}
