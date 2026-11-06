package com.bannerclaim;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;

/** Read-only reports sampled when a mission completes, separate from public rumors. */
final class SpyIntelligence {
    private SpyIntelligence() {}
    static List<SpyPosition> positions(MinecraftServer server,SpyManager.Target target){
        if(target.npc()==null)return PatrolManager.spyPositions(server,target.realm());
        List<SpyPosition> result=new ArrayList<>();
        for(var p:target.npc().patrols){
            if(p.strength<=0)continue;
            int x=p.x,y=64,z=p.z;
            var dim=ResourceLocation.tryParse(p.dimension);
            var level=dim==null?null:server.getLevel(ResourceKey.create(Registries.DIMENSION,dim));
            if(level!=null&&p.deployed){
                double sx=0,sy=0,sz=0;int count=0;
                for(UUID id:p.deployedUnits.values()){var e=level.getEntity(id);if(e!=null&&e.isAlive()){sx+=e.getX();sy+=e.getY();sz+=e.getZ();count++;}}
                if(count>0){x=(int)Math.round(sx/count);y=(int)Math.round(sy/count);z=(int)Math.round(sz/count);}
            }
            result.add(new SpyPosition(SpyRules.limited(p.id,120),p.dimension,x,y,z));
            if(result.size()>=256)break;
        }
        return List.copyOf(result);
    }
    static List<String> collect(MinecraftServer server,UUID owner,SpyManager.Target target,SpyRules.Topic topic,long now){
        List<String> lines=new ArrayList<>();
        lines.add(topic.label.toUpperCase(java.util.Locale.ROOT)+" — "+target.name());
        lines.add("Observed on day "+now/24000+", tick "+now%24000+". This is an archived observation, not live tracking.");
        if(target.npc()!=null)npc(server,target,topic,lines);
        else player(server,target,topic,lines);
        if(topic==SpyRules.Topic.POLITICS){
            String mine=DiplomacyManager.socialIdentity(server,owner);
            lines.add("Relations with your current faction: "+DiplomacyManager.score(server,target.realm(),mine)+"; "+relation(server,target.realm(),mine));
            for(var other:SpyManager.targets(server))if(!other.id().equals(target.id()))
                lines.add(other.name()+": "+DiplomacyManager.score(server,target.realm(),other.realm())+"; "+relation(server,target.realm(),other.realm())+
                    (DiplomacyManager.truceRemaining(server,target.realm(),other.realm())>0?"; protected truce "+(DiplomacyManager.truceRemaining(server,target.realm(),other.realm())+19)/20+"s":""));
        }
        boolean truncated=lines.size()>SpyRules.MAX_LINES;
        List<String> result=new ArrayList<>();
        for(int i=0;i<Math.min(lines.size(),SpyRules.MAX_LINES);i++)result.add(SpyRules.limited(lines.get(i),512));
        if(truncated)result.set(SpyRules.MAX_LINES-1,"Report limit reached: additional entries are not shown. This report is not an exhaustive list.");
        return List.copyOf(result);
    }
    private static String relation(MinecraftServer server,String a,String b){
        return a.equals(b)?"Same faction":DiplomacyManager.isAtWar(server,a,b)?"At war":DiplomacyManager.kingdomStatus(server,a,b);
    }
    private static String words(String id){return id.isBlank()?"Not assigned":id.startsWith("npc:")||id.matches("bc_[0-9a-fA-F]{12}")?id:id.replace('_',' ');}
    private static void npc(MinecraftServer server,SpyManager.Target target,SpyRules.Topic topic,List<String> lines){
        var k=target.npc();
        if(!NpcKingdomManager.simulationEnabled()||!k.ai)lines.add("The kingdom's strategic simulation is paused; plans may not advance.");
        switch(topic){
            case ECONOMY -> {
                int income=NpcKingdomManager.chronicleHoldingIncome(k),upkeep=NpcKingdomManager.chronicleUpkeep(k);
                int trade=NpcKingdomManager.chronicleTradeIncome(NpcKingdomManager.state(server),k);
                lines.add("Treasury: "+k.treasury+" emeralds.");
                lines.add("Per 30-minute economy cycle: holdings +"+income+", trade +"+trade+", upkeep -"+upkeep+", net "+(income+trade-upkeep)+" emeralds.");
                lines.add("Holding count: "+k.territories.size()+"; growth progress: "+k.growthProgress+"/100.");
                lines.add("Economic directive: "+k.economicDirective);
                lines.add("Development: "+k.developmentAssessment);
                lines.add("Next decision: "+k.nextDecision);
            }
            case MILITARY -> {
                int soldiers=k.patrols.stream().mapToInt(p->Math.max(0,p.strength)).sum();
                int garrisons=k.territories.stream().mapToInt(t->Math.max(0,t.garrisonSoldiers)).sum();
                int reserves=k.territories.stream().mapToInt(t->Math.max(0,t.reserve)).sum();
                lines.add("Field regiments: "+k.patrols.size()+"; field soldiers: "+soldiers+"; garrison soldiers: "+garrisons+"; reserve strength: "+reserves+".");
                lines.add("War weariness: "+k.warWeariness+"/100. Current posture: "+words(k.grandPosture));
                for(var p:k.patrols){
                    lines.add(p.id+": "+p.strength+" soldiers; "+words(p.composition)+"; crewed artillery: "+NpcStrategicMath.operationalArtillery(p.roster)+".");
                    Map<String,Integer> units=new LinkedHashMap<>();for(String unit:p.roster)units.merge(unit.replace("hundred_years_war:","").replace("scroll_","").replace('_',' '),1,Integer::sum);
                    lines.add("Roster: "+units);
                }
                for(var t:k.territories)lines.add(t.name+": garrison level "+t.garrisonLevel+", "+t.garrisonSoldiers+" soldiers, "+t.reserve+" reserves; fortification bonus +"+NpcKingdomManager.fortificationBonus(t)+".");
            }
            case POLITICS -> {
                lines.add("War weariness: "+k.warWeariness+"/100; last change: "+k.lastWearinessEvent+".");
                lines.add("Political/economic decision: "+k.nextDecision);
                lines.add("Pressure target: "+words(k.pressureTarget));
            }
            case INTENT -> {
                lines.add("Current posture: "+words(k.grandPosture)+". Reason: "+k.grandReason);
                lines.add("Next decision: "+k.nextDecision);
                lines.add("Campaign target: "+words(k.campaignTarget));
                lines.add("Expansion pressure target: "+words(k.pressureTarget)+"; pressure "+k.expansionPressure+"; blocked cycles "+k.blockedExpansionCycles+".");
                lines.add("Opportunity target: "+words(k.opportunityTarget));
                lines.add("Economic priority: "+k.economicDirective);
                lines.add("These are recorded plans at observation time. Events can cause the kingdom to change them.");
            }
            case CULTURE -> {
                lines.add("Culture: "+words(k.culture));
                lines.add("Personality: "+KingdomIdentity.get(KingdomIdentity.PERSONALITY,k.personality).name());
                lines.add("Primary type: "+KingdomIdentity.get(KingdomIdentity.PRIMARY,k.primaryType).name());
                lines.add("Secondary type: "+KingdomIdentity.get(KingdomIdentity.SECONDARY,k.secondaryType).name());
                lines.addAll(KingdomIdentity.profile(k.primaryType,k.secondaryType,k.personality));
            }
            case STRATEGY -> {
                lines.add("Grand strategy: "+words(k.grandPosture)+". Reason: "+k.grandReason);
                lines.add("Military plan: "+k.militaryPlan);
                lines.add("Campaign target: "+words(k.campaignTarget));
                lines.add("Campaign assessment: "+k.campaignAnalysis);
                lines.add("Battle assessment: "+k.battleAssessment);
                lines.add("Local opportunities: "+k.localOpportunityAssessment);
                lines.add("Personality: "+KingdomIdentity.get(KingdomIdentity.PERSONALITY,k.personality).description());
            }
            case POSITIONS -> {
                lines.add("Field regiments: "+k.patrols.size()+"; holdings: "+k.territories.size()+". Coordinates are X, Z.");
                for(var p:k.patrols){
                    int x=p.x,z=p.z;String source="strategic position";
                    ResourceLocation dim=ResourceLocation.tryParse(p.dimension);
                    var level=dim==null?null:server.getLevel(ResourceKey.create(Registries.DIMENSION,dim));
                    if(level!=null&&p.deployed){
                        double sx=0,sz=0;int count=0;
                        for(UUID id:p.deployedUnits.values()){
                            var e=level.getEntity(id);if(e!=null&&e.isAlive()){sx+=e.getX();sz+=e.getZ();count++;}
                        }
                        if(count>0){x=(int)Math.round(sx/count);z=(int)Math.round(sz/count);source="observed regiment center";}
                    }
                    lines.add(p.id+": "+p.dimension+" at "+x+", "+z+" ("+source+"); "+p.strength+" soldiers; "+words(p.order)+"; destination "+p.targetX+", "+p.targetZ+".");
                }
                for(var t:k.territories)lines.add(t.name+": "+t.dimension+" at "+t.x+", "+t.z+"; garrison "+t.garrisonSoldiers+"; "+(t.claimed?"established holding":"planned site")+".");
            }
        }
    }
    private static void player(MinecraftServer server,SpyManager.Target target,SpyRules.Topic topic,List<String> lines){
        switch(topic){
            case ECONOMY,MILITARY,POSITIONS -> {
                lines.addAll(ClaimEvents.spyIntelligence(server,target.realm(),topic));
                if(topic!=SpyRules.Topic.ECONOMY)lines.addAll(PatrolManager.spyIntelligence(server,target.realm(),topic));
            }
            case POLITICS -> lines.add("Player-run kingdom. Diplomatic standings below are the current recorded relations.");
            case INTENT,STRATEGY -> {
                lines.add("This kingdom is led by players. Private thoughts and future plans cannot be verified by the simulation.");
                lines.add("Observed regiment orders and destinations:");
                lines.addAll(PatrolManager.spyIntelligence(server,target.realm(),SpyRules.Topic.POSITIONS));
            }
            case CULTURE -> lines.add("Player-run kingdom. No NPC culture, AI personality or automatic doctrine is assigned to its human leaders.");
        }
    }
}
