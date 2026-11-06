package com.bannerclaim;

import java.util.*;

/** Explicit player-facing kingdom choices. Every listed effect is resolved at the server-side
 * transaction it describes, never in a display-only or client-controlled calculation.
 * The three choices stack, with a maximum aggregate discount of 60% or surcharge of 100%.
 */
final class PlayerKingdomIdentity {
    private PlayerKingdomIdentity() {}
    record Trait(String id, String name, String lore, String boon, String bane,
                 String cheaper, int discount, String dearer, int surcharge, int revenue, int regard) {}
    private static Trait t(String id,String name,String lore,String good,String bad,
                           String cheap,int discount,String expensive,int surcharge,int revenue,int regard){
        return new Trait(id,name,lore,good,bad,cheap,discount,expensive,surcharge,revenue,regard);
    }
    static final Trait[] PRIMARY={
        t("merchant_republic","Merchant Republic","Guilds hold the purse strings.","Tribute costs 30% fewer emeralds.","Regiment mustering costs 25% more.","tribute",30,"patrol",25,0,4),
        t("military_dictatorship","Military Dictatorship","The army governs the realm.","Muster regiments for 25% less.","Estate Administration costs 30% more.","patrol",25,"administration",30,0,-5),
        t("feudal_monarchy","Feudal Monarchy","Landholding nobles maintain old obligations.","Fortifications cost 30% less.","Regiment specialization costs 30% more.","fortifications",30,"role",30,0,2),
        t("imperial_dominion","Imperial Dominion","A demanding, ambitious bureaucracy.","Estate Administration costs 30% less.","Holding founding costs 25% more.","administration",30,"founding",25,15,-3),
        t("warrior_confederacy","Warrior Confederacy","Free captains rally when called.","Regiment specialization costs 35% less.","Fortifications cost 40% more.","role",35,"fortifications",40,0,-2),
        t("theocracy","Theocracy","Faith governs law and war.","Siege Provisions cost 35% less.","Bribery costs 35% more.","provisions",35,"bribe",35,0,-1),
        t("aristocratic_oligarchy","Aristocratic Oligarchy","Great houses finance the realm.","Owned holding emerald income increases by 15%.","Regiment mustering costs 35% more.","income",0,"patrol",35,15,1),
        t("tribal_coalition","Tribal Coalition","Many clans, one loose allegiance.","Holding founding costs 30% less.","Owned holding emerald income decreases by 15%.","founding",30,"income",0,-15,-2),
        t("free_cities_league","Free Cities League","Chartered towns defend their freedom.","Estate Administration costs 25% less.","Bulwark upgrades cost 35% more.","administration",25,"bulwark",35,10,5),
        t("militant_order","Militant Order","Knightly houses live by martial discipline.","Bulwark upgrades cost 30% less.","Tribute costs 40% more.","bulwark",30,"tribute",40,0,-4),
        t("expansionist_empire","Expansionist Empire","Conquests feed the court.","Holding founding costs 35% less.","Sapping Counterworks costs 35% more.","founding",35,"counterworks",35,-10,-6),
        t("isolationist_realm","Isolationist Realm","The borders keep the outside world at bay.","Border Watch costs 40% less.","Tribute costs 40% more.","border_watch",40,"tribute",40,10,-6)
    };
    static final Trait[] SECONDARY={
        t("oathbreakers","Oathbreakers","Exiles serve under disputed oaths.","Last Stand upgrades cost 30% less.","Tribute costs 35% more.","last_stand",30,"tribute",35,0,-9),
        t("conquerors","Conquerors","Veterans prize new territory.","Holding founding costs 20% less.","Siege Provisions costs 25% more.","founding",20,"provisions",25,0,-5),
        t("merchant_princes","Merchant Princes","Caravan lords bargain with the crown.","Tribute costs 20% less.","Regiment specialization costs 25% more.","tribute",20,"role",25,10,5),
        t("iron_legion","Iron Legion","A strict, standardized army.","Regiment specialization costs 30% less.","Regiment mustering costs 20% more.","role",30,"patrol",20,0,-1),
        t("marauders","Marauders","Fierce bands plunder enemy lands.","Sabotage costs 35% less.","Owned holding emerald income decreases by 10%.","sabotage",35,"income",0,-10,-7),
        t("stonewardens","Stonewardens","Fortress engineers guard every stone.","Sapping Counterworks costs 35% less.","Regiment mustering costs 20% more.","counterworks",35,"patrol",20,0,2),
        t("nomads","Nomads","Moving camps outrun settled borders.","Regiment mustering costs 20% less.","Owned holding emerald income decreases by 20%.","patrol",20,"income",0,-20,-2),
        t("zealots","Zealots","Certainty inspires self-sacrifice.","Siege Provisions costs 25% less.","Tribute costs 25% more.","provisions",25,"tribute",25,0,-5),
        t("diplomats","Diplomats","Envoys prize accommodation.","Tribute costs 35% less.","Sabotage costs 40% more.","tribute",35,"sabotage",40,0,7),
        t("isolationists","Isolationists","Self-reliance is a point of pride.","Border Watch costs 30% less.","Bribery costs 30% more.","border_watch",30,"bribe",30,5,-4),
        t("necromancers","Necromancers","Forbidden rites unsettle neighbors.","Contamination intrigue costs 35% less.","Tribute costs 50% more.","contamination",35,"tribute",50,0,-12),
        t("imperial_bureaucrats","Imperial Bureaucrats","Surveyors and clerks account for all.","Estate Administration costs 25% less.","Unrest intrigue costs 30% more.","administration",25,"unrest",30,10,1),
        t("warlords","Warlords","Captains compete to prove their worth.","Regiment mustering costs 20% less.","Estate Administration costs 30% more.","patrol",20,"administration",30,0,-4),
        t("shadow_court","Shadow Court","Informants and secret councils reign.","Intelligence intrigue costs 40% less.","Border Watch costs 25% more.","intelligence",40,"border_watch",25,0,-8),
        t("free_traders","Free Traders","Merchants reject tariffs and restrictions.","Owned holding emerald income increases by 10%.","Bulwark upgrades cost 30% more.","income",0,"bulwark",30,10,4),
        t("frontier_clans","Frontier Clans","Frontier families muster for defense.","Garrison upgrades cost 35% less.","Tribute costs 25% more.","garrison",35,"tribute",25,0,-2)
    };
    static final Trait[] PERSONALITY={
        t("aggressive","Aggressive","Act first, settle afterward.","Sabotage costs 25% less.","Tribute costs 30% more.","sabotage",25,"tribute",30,0,-6),
        t("cautious","Cautious","Prepare defenses before venturing out.","Border Watch costs 25% less.","Regiment mustering costs 20% more.","border_watch",25,"patrol",20,0,3),
        t("opportunistic","Opportunistic","Take openings as they appear.","Bribery costs 25% less.","Fortifications cost 30% more.","bribe",25,"fortifications",30,0,-2),
        t("mercantile","Mercantile","Every pledge has its price.","Tribute costs 25% less.","Last Stand costs 25% more.","tribute",25,"last_stand",25,5,4),
        t("expansionist","Expansionist","No frontier should stay empty.","Holding founding costs 25% less.","Border Watch costs 35% more.","founding",25,"border_watch",35,0,-4),
        t("isolationist","Isolationist","Safe behind familiar walls.","Sapping Counterworks costs 25% less.","Tribute costs 35% more.","counterworks",25,"tribute",35,5,-4),
        t("diplomatic","Diplomatic","Words are often cheaper than blood.","Tribute costs 25% less.","Unrest intrigue costs 30% more.","tribute",25,"unrest",30,0,6),
        t("militarist","Militarist","A standing army earns respect.","Regiment mustering costs 25% less.","Estate Administration costs 30% more.","patrol",25,"administration",30,0,-3),
        t("frugal","Frugal","Save for the lean years.","Estate Administration costs 20% less.","Regiment specialization costs 25% more.","administration",20,"role",25,5,1),
        t("vengeful","Vengeful","Old insults are never forgotten.","Unrest intrigue costs 30% less.","Tribute costs 35% more.","unrest",30,"tribute",35,0,-6),
        t("pragmatic","Pragmatic","Retreat from lost causes.","Intelligence intrigue costs 25% less.","Last Stand costs 30% more.","intelligence",25,"last_stand",30,0,2),
        t("stubborn","Stubborn","Hold fast whatever the cost.","Last Stand costs 35% less.","Regiment specialization costs 25% more.","last_stand",35,"role",25,0,-3),
        t("ambitious","Ambitious","Prestige demands grand designs.","Holding founding costs 20% less.","Sapping Counterworks costs 30% more.","founding",20,"counterworks",30,0,-4),
        t("protective","Protective","Guard those under your banner.","Garrison upgrades cost 25% less.","Sabotage costs 35% more.","garrison",25,"sabotage",35,0,4),
        t("treacherous","Treacherous","Private bargains trump sworn loyalties.","Bribery costs 30% less.","Tribute costs 40% more.","bribe",30,"tribute",40,0,-8),
        t("patient","Patient","Wait until the odds are right.","Intelligence intrigue costs 20% less.","Regiment mustering costs 25% more.","intelligence",20,"patrol",25,5,2)
    };
    static Trait[] pool(String group){return switch(group){case "primary"->PRIMARY;case "secondary"->SECONDARY;default->PERSONALITY;};}
    static Trait find(String group,String id){for(Trait t:pool(group))if(t.id.equals(id))return t;return pool(group)[0];}
    static String name(String group,String id){return find(group,id).name;}
    static int finalCost(String primary,String secondary,String personality,String category,int base){
        int change=0;
        for(Trait t:new Trait[]{find("primary",primary),find("secondary",secondary),find("personality",personality)}){
            if(t.cheaper.equals(category))change-=t.discount;
            if(t.dearer.equals(category))change+=t.surcharge;
        }
        return Math.max(1,(int)Math.round(base*(100+Math.max(-60,Math.min(100,change)))/100.0));
    }
    static long income(String primary,String secondary,String personality,long base){
        int pct=0;
        for(Trait t:new Trait[]{find("primary",primary),find("secondary",secondary),find("personality",personality)})pct+=t.revenue;
        return Math.max(0,Math.round(base*(100+Math.max(-60,Math.min(100,pct)))/100.0));
    }
    /** Real siege-only bonuses to make cultural identity visible in active play. */
    static String siegeBenefit(String group,String id){
        return switch(group+":"+id){
            case "primary:military_dictatorship","primary:militant_order","secondary:oathbreakers",
                "secondary:conquerors","personality:aggressive","personality:militarist",
                "personality:vengeful" -> "Strength I during active sieges ("+
                    (id.equals("militant_order")||id.equals("oathbreakers")||id.equals("militarist")?"defense":"assault")+").";
            case "primary:feudal_monarchy","primary:isolationist_realm","secondary:stonewardens",
                "personality:cautious" -> "Resistance I while defending a besieged holding.";
            case "secondary:iron_legion" -> "Resistance I while assaulting a besieged holding.";
            case "primary:theocracy","personality:stubborn","personality:protective" -> "Regeneration I while defending a besieged holding.";
            case "secondary:zealots" -> "Regeneration I while assaulting a besieged holding.";
            case "primary:warrior_confederacy","secondary:marauders","secondary:nomads",
                "personality:opportunistic","personality:pragmatic" -> "Speed I while assaulting a besieged holding.";
            case "secondary:frontier_clans" -> "Speed I while defending a besieged holding.";
            case "secondary:shadow_court","personality:treacherous" -> "Invisibility while sneaking during a siege assault.";
            case "secondary:necromancers" -> "Night Vision during siege assaults.";
            case "personality:patient" -> "Night Vision while defending a besieged holding.";
            default -> "";
        };
    }
    static void siegePassives(net.minecraft.server.level.ServerPlayer player,boolean defending){
        var server=player.getServer();
        if(!DiplomacyManager.hasKingdom(server,player.getUUID()))return;
        for(String group:new String[]{"primary","secondary","personality"}){
            String id=DiplomacyManager.identity(server,player.getUUID(),group);
            String code=group+":"+id;
            String effect=switch(code){
                case "primary:military_dictatorship","secondary:conquerors","personality:aggressive",
                    "personality:vengeful" -> defending?"":"strength";
                case "primary:militant_order","secondary:oathbreakers","personality:militarist" -> defending?"strength":"";
                case "primary:feudal_monarchy","primary:isolationist_realm","secondary:stonewardens",
                    "personality:cautious" -> defending?"resistance":"";
                case "secondary:iron_legion" -> defending?"":"resistance";
                case "primary:theocracy","personality:stubborn","personality:protective" -> defending?"regeneration":"";
                case "secondary:zealots" -> defending?"":"regeneration";
                case "primary:warrior_confederacy","secondary:marauders","secondary:nomads",
                    "personality:opportunistic","personality:pragmatic" -> defending?"":"speed";
                case "secondary:frontier_clans" -> defending?"speed":"";
                case "secondary:shadow_court","personality:treacherous" -> !defending&&player.isShiftKeyDown()?"invisibility":"";
                case "secondary:necromancers" -> defending?"":"night_vision";
                case "personality:patient" -> defending?"night_vision":"";
                default -> "";
            };
            var mobEffect=switch(effect){
                case "strength" -> net.minecraft.world.effect.MobEffects.DAMAGE_BOOST;
                case "resistance" -> net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE;
                case "regeneration" -> net.minecraft.world.effect.MobEffects.REGENERATION;
                case "speed" -> net.minecraft.world.effect.MobEffects.MOVEMENT_SPEED;
                case "invisibility" -> net.minecraft.world.effect.MobEffects.INVISIBILITY;
                case "night_vision" -> net.minecraft.world.effect.MobEffects.NIGHT_VISION;
                default -> null;
            };
            if(mobEffect!=null)player.addEffect(new net.minecraft.world.effect.MobEffectInstance(mobEffect,60,0,true,false));
        }
    }
    static int disposition(String primary,String secondary,String personality,NpcKingdomManager.Kingdom npc){
        Trait a=find("primary",primary),b=find("secondary",secondary),c=find("personality",personality);
        int affinity=a.regard+b.regard+c.regard;
        if(npc.personality.equals(personality))affinity+=7;
        if(npc.primaryType.equals(primary))affinity+=6;
        if(npc.secondaryType.equals(secondary))affinity+=4;
        if(npc.personality.equals("diplomatic")||npc.personality.equals("mercantile"))affinity+=4;
        if(npc.personality.equals("cautious")&&(primary.equals("military_dictatorship")||primary.equals("expansionist_empire")))affinity-=6;
        return Math.max(-22,Math.min(22,affinity));
    }
}
