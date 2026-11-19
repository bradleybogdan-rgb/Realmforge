package com.bannerclaim;

import java.util.HashSet;

/** Registry-free invariants for Phase 16.4 infrastructure and NPC planning. */
public final class Phase164InfrastructureAudit {
    private static void ok(boolean yes,String message){
        if(!yes)throw new AssertionError("Phase 16.4: "+message);
    }
    public static void main(String[] args){
        for(HoldingInfrastructure.Category category:HoldingInfrastructure.Category.values()){
            ok(category.branchIds.length==3,"Exactly three exclusive charters: "+category);
            var names=new HashSet<String>();
            for(String path:category.branchIds)ok(names.add(path),"Unique charter names");
            var site=new HoldingInfrastructure.Site();
            ok(site.get(category)==null,"Empty hold");
            ok(site.rejection(4,category,"build","").isEmpty(),"Basic construction");
            var cost1=site.price(category,"build");
            var cost2=site.price(category,"specialize");
            var cost3=site.price(category,"upgrade");
            ok(cost1.emeralds()>0&&cost1.growth()>0&&cost2.emeralds()>cost1.emeralds()
                &&cost3.emeralds()>cost2.emeralds(),"Real progressive investment");
            site.apply(4,category,"build","");
            ok(!site.rejection(4,category,"build","").isEmpty(),"One per category");
            ok(!site.rejection(4,category,"upgrade","").isEmpty(),"Cannot skip charter");
            for(String path:category.branchIds){
                var choice=new HoldingInfrastructure.Site();
                choice.apply(4,category,"build","");
                // Farms' extra Granary slot fits size 4 (three slots), all other paths too.
                ok(choice.rejection(4,category,"specialize",path).isEmpty(),"Charter available: "+path);
                choice.apply(4,category,"specialize",path);
                ok(path.equals(choice.charter(category)),"Charter saved");
                ok(!choice.rejection(4,category,"specialize",category.branchIds[0]).isEmpty(),
                    "Charter irreversible without demolition");
                ok(choice.maintenance()>HoldingInfrastructure.maintenance(new HoldingInfrastructure.Building(category,1,"")),
                    "Charter consumes ongoing resources");
                ok(choice.rejection(4,category,"upgrade","").isEmpty(),"Upgrade admissible");
                choice.apply(4,category,"upgrade","");
                ok(choice.level(category)==3,"Level 3 reached");
                var roundtrip=new HoldingInfrastructure.Site();
                roundtrip.deserialize(choice.serialize(),4);
                ok(roundtrip.serialize().equals(choice.serialize()),"Persist 3rd tier branch "+path);
                ok(roundtrip.effect("income")==choice.effect("income"),"Preserve effects");
                choice.apply(4,category,"demolish","");
                ok(choice.level(category)==0&&choice.effect("income")==0&&choice.maintenance()==0,
                    "Demolition clears every benefit and commitment");
                choice.apply(4,category,"build","");
                ok(choice.level(category)==1&&choice.charter(category).isEmpty(),"Rebuild from zero");
            }
        }
        var influence=new HoldingInfrastructure.Site();
        ok(HoldingInfrastructure.influenceRadius(influence)==128,"Base influence radius");
        ok(HoldingInfrastructure.maxFootprint(influence)==9,"Unfortified footprint");
        influence.apply(3,HoldingInfrastructure.Category.ADMIN,"build","");
        ok(HoldingInfrastructure.influenceRadius(influence)==256,"Administrative Offices extend influence");
        influence.apply(3,HoldingInfrastructure.Category.ADMIN,"specialize","civic");
        ok(HoldingInfrastructure.influenceRadius(influence)==512,"Civic Administration II extends influence");
        influence.apply(3,HoldingInfrastructure.Category.ADMIN,"upgrade","");
        ok(HoldingInfrastructure.influenceRadius(influence)==768,"Civic Administration III extends influence");
        influence.apply(3,HoldingInfrastructure.Category.FORT,"build","");
        ok(HoldingInfrastructure.maxFootprint(influence)==12,"Defensive Works I footprint");
        influence.apply(3,HoldingInfrastructure.Category.FORT,"specialize","outworks");
        ok(HoldingInfrastructure.maxFootprint(influence)==16,"Defensive Works II footprint");
        influence.apply(3,HoldingInfrastructure.Category.FORT,"upgrade","");
        ok(HoldingInfrastructure.maxFootprint(influence)==20,"Defensive Works III footprint");
        ok(HoldingInfrastructure.intersectsInfluence(-5,0,128,123,138,-8,7),"Influence includes touching edge");
        ok(!HoldingInfrastructure.intersectsInfluence(-5,0,128,124,139,-8,7),"Influence excludes beyond edge");
        ok(!HoldingInfrastructure.intersectsInfluence(0,0,128,100,115,100,115),"Influence uses circular corners");
        var full=new HoldingInfrastructure.Site();
        full.apply(3,HoldingInfrastructure.Category.FARMS,"build","");
        full.apply(3,HoldingInfrastructure.Category.MARKET,"build","");
        full.apply(3,HoldingInfrastructure.Category.WORKSHOP,"build","");
        ok(full.slotsAvailable(3)==3&&full.slotsAvailable(20)==3,"Fixed slots at every footprint");
        ok(!full.rejection(3,HoldingInfrastructure.Category.ADMIN,"build","").isEmpty(),
            "Limited slots force tradeoffs");
        ok(!full.rejection(3,HoldingInfrastructure.Category.FARMS,"specialize","granaries").isEmpty(),
            "Extra-slot specialization cannot overflow");
        var legacy=new HoldingInfrastructure.Site();
        legacy.deserialize("FARMS:1:;MARKET:1:;WORKSHOP:1:;ADMIN:1:",12);
        ok(legacy.slotsUsed()==4&&legacy.level(HoldingInfrastructure.Category.ADMIN)==1,
            "Existing over-cap infrastructure survives loading");
        ok(!legacy.rejection(12,HoldingInfrastructure.Category.INTELLIGENCE,"build","").isEmpty(),
            "Legacy holdings cannot build further over cap");
        var illegal=new HoldingInfrastructure.Site();
        illegal.deserialize("FARMS:3:exports;MARKET:7:bad;BARRACKS:2:quarters",4);
        ok(illegal.level(HoldingInfrastructure.Category.FARMS)==3
            &&illegal.level(HoldingInfrastructure.Category.MARKET)==0,
            "Safe migration of retired/invalid infrastructure");
        ok(HoldingInfrastructure.effect(new HoldingInfrastructure.Building(
            HoldingInfrastructure.Category.FARMS,3,"granaries"),"growthMilli")>
            HoldingInfrastructure.effect(new HoldingInfrastructure.Building(
            HoldingInfrastructure.Category.FARMS,3,"exports"),"growthMilli"),
            "Agricultural choices have distinct consequences");
        ok(HoldingInfrastructure.effect(new HoldingInfrastructure.Building(
            HoldingInfrastructure.Category.INTELLIGENCE,3,"counter"),"sabotageResist")>0,
            "Real counterintelligence adjustment");
        ok(KingdomInfrastructurePersonality.weight("mercantile","merchant","",HoldingInfrastructure.Category.MARKET,"exchange",false)
            >KingdomInfrastructurePersonality.weight("mercantile","merchant","",HoldingInfrastructure.Category.FORT,"citadel",false),
            "Mercantile priorities favor markets");
        ok(KingdomInfrastructurePersonality.weight("protective","","",HoldingInfrastructure.Category.FORT,"citadel",true)
            >KingdomInfrastructurePersonality.weight("protective","","",HoldingInfrastructure.Category.MARKET,"exchange",true),
            "Protective response favors fortification");
        ok(KingdomInfrastructurePersonality.weight("treacherous","","",HoldingInfrastructure.Category.INTELLIGENCE,"spies",false)
            >KingdomInfrastructurePersonality.weight("treacherous","","",HoldingInfrastructure.Category.FARMS,"tenants",false),
            "Treacherous behavior values spying");
        ok(HoldingInfrastructure.catalog().size()==8,"All categories available in Ledger");
        ok(HoldingInfrastructure.miasmaCasualties(0)==0&&HoldingInfrastructure.miasmaCasualties(1)==0
            &&HoldingInfrastructure.miasmaCasualties(2)==1&&HoldingInfrastructure.miasmaCasualties(3)==1
            &&HoldingInfrastructure.miasmaCasualties(4)==2&&HoldingInfrastructure.miasmaCasualties(30)==2,
            "Miasma losses require exposure and are capped per cycle");
        ok(HoldingInfrastructure.discounted(100,20)==80,"Discount applied to real purchases");
        System.out.println("Phase 16.4 infrastructure audit passed: 8 categories, 24 charter paths, " +
            "costs, exclusive decisions, slots, demolition, persistence, effects and personalities");
    }
}
