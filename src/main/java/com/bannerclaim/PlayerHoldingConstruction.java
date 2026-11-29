package com.bannerclaim;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import java.util.*;

/** Player holdings participate in the NPC virtual construction clock, with no chunk tickets.
 * Saved records are authoritative, not spawned builders, map markers or white banner blocks.
 * Completed holdings are still real ClaimEvents claims; this storage holds their roster
 * detachments and the deferred NBT structure/cleanup until naturally loaded. */
@EventBusSubscriber(modid=BannerClaim.MODID)
public final class PlayerHoldingConstruction {
    private static final String DATA="bannerclaim_player_hold_construction";
    private static final int STARTING_GUARDS=10;
    private static final int GUARD_COST=5;
    private static final String DEFAULT_TROOP="hundred_years_war:scroll_warrior";
    private static final SavedData.Factory<State> FACTORY=new SavedData.Factory<>(State::new,State::load,null);
    private PlayerHoldingConstruction(){}

    static final class Detachment {
        String name;final ArrayList<String> units=new ArrayList<>();final ArrayList<Boolean> living=new ArrayList<>();
        final ArrayList<MilitaryGarrisonRoster.Soldier> soldiers=new ArrayList<>();
        Detachment(int tier,boolean filled){name="Garrison "+tier;
            for(int i=0;i<10;i++){
                units.add(DEFAULT_TROOP);living.add(filled);
                soldiers.add(filled?MilitaryGarrisonRoster.Soldier.legacy(DEFAULT_TROOP):null);
            }}
        int strength(){int n=0;for(Boolean alive:living)if(alive)n++;return n;}
        CompoundTag save(net.minecraft.core.HolderLookup.Provider registries){
            CompoundTag t=new CompoundTag();t.putString("name",name);
            ListTag list=new ListTag();for(int i=0;i<10;i++){
                CompoundTag s=new CompoundTag();s.putString("unit",units.get(i));s.putBoolean("alive",living.get(i));
                if(living.get(i)){
                    MilitaryGarrisonRoster.Soldier soldier=soldiers.get(i);
                    if(soldier==null){soldier=MilitaryGarrisonRoster.Soldier.legacy(units.get(i));soldiers.set(i,soldier);}
                    s.put("soldier",soldier.save(registries));
                }list.add(s);
            }t.put("soldiers",list);return t;}
        static Detachment load(CompoundTag n,int index,net.minecraft.core.HolderLookup.Provider registries){
            Detachment d=new Detachment(index,false);
            d.name=n.getString("name");ListTag troops=n.getList("soldiers",Tag.TAG_COMPOUND);
            for(int i=0;i<Math.min(10,troops.size());i++){
                CompoundTag slot=troops.getCompound(i);
                d.units.set(i,slot.getString("unit"));d.living.set(i,slot.getBoolean("alive"));
                if(d.living.get(i))d.soldiers.set(i,slot.contains("soldier",Tag.TAG_COMPOUND)
                    ?MilitaryGarrisonRoster.Soldier.load(slot.getCompound("soldier"),registries)
                    :MilitaryGarrisonRoster.Soldier.legacy(d.units.get(i)));
            }
            return d;}
    }
    static final class Project {
        UUID owner;boolean complete,instant;int workIndex;long started;
        String requestedTemplate="";
        NpcKingdomManager.ConstructionSite site;
        NpcKingdomManager.Territory tower;
        final ArrayList<Detachment> garrisons=new ArrayList<>();
        Project(UUID owner,String name,String dimension,int x,int z,long now,boolean instant,String culture){
            this.owner=owner;this.instant=instant;started=now;
            this.site=new NpcKingdomManager.ConstructionSite(name,dimension,x,z,
                now+HoldingConstructionMath.constructionDuration());
            this.site.startedAt=now;
            String style=HoldingCatalogue.isCulture(culture)?culture:"crownward";
            this.site.template=HoldingCatalogue.choose(style,1,owner+":"+dimension+":"+x+":"+z,"");
            this.tower=new NpcKingdomManager.Territory(name,dimension,x,z);
            this.tower.towerTemplate=this.site.template;this.tower.garrisonSoldiers=STARTING_GUARDS;
            garrisons.add(new Detachment(1,true));
        }
        String id(){return owner+"|"+site.dimension+"|"+site.x+"|"+site.z;}
        int strength(){int n=0;for(Detachment d:garrisons)n+=d.strength();return n;}
        int capacity(){return garrisons.size()*10;}
        CompoundTag save(net.minecraft.core.HolderLookup.Provider registries){CompoundTag n=new CompoundTag();n.putUUID("owner",owner);n.putBoolean("complete",complete);
            n.putBoolean("instant",instant);n.putLong("started",started);n.putString("requestedTemplate",requestedTemplate);
            n.put("site",site.save());n.put("tower",tower.save());
            ListTag detachments=new ListTag();for(Detachment d:garrisons)detachments.add(d.save(registries));
            n.put("detachments",detachments);return n;}
        static Project load(CompoundTag t,net.minecraft.core.HolderLookup.Provider registries){NpcKingdomManager.ConstructionSite site=NpcKingdomManager.ConstructionSite.load(t.getCompound("site"));
            Project p=new Project(t.getUUID("owner"),site.name,site.dimension,site.x,site.z,site.startedAt,t.getBoolean("instant"),"crownward");
            p.site=site;p.complete=t.getBoolean("complete");p.started=t.getLong("started");p.requestedTemplate=t.getString("requestedTemplate");
            if(t.contains("tower",Tag.TAG_COMPOUND))p.tower=NpcKingdomManager.Territory.load(t.getCompound("tower"));
            p.garrisons.clear();ListTag detachments=t.getList("detachments",Tag.TAG_COMPOUND);
            for(int i=0;i<Math.min(5,detachments.size());i++)p.garrisons.add(Detachment.load(detachments.getCompound(i),i+1,registries));
            if(p.garrisons.isEmpty())p.garrisons.add(new Detachment(1,true));
            return p;}
    }
    static final class State extends SavedData {
        final ArrayList<Project> projects=new ArrayList<>();
        State(){}
        static State load(CompoundTag n,net.minecraft.core.HolderLookup.Provider registries){State state=new State();
            for(Tag item:n.getList("projects",Tag.TAG_COMPOUND)){
                try{state.projects.add(Project.load((CompoundTag)item,registries));}
                catch(RuntimeException ex){BannerClaim.LOGGER.warn("Skipping damaged player construction entry",ex);}
            }return state;}
        @Override public CompoundTag save(CompoundTag n,net.minecraft.core.HolderLookup.Provider registries){
            ListTag list=new ListTag();for(Project p:projects)list.add(p.save(registries));n.put("projects",list);return n;}
    }
    private static State state(MinecraftServer server){return server.overworld().getDataStorage().computeIfAbsent(FACTORY,DATA);}
    static Collection<Project> projects(MinecraftServer server){return Collections.unmodifiableList(state(server).projects);}
    static boolean activeSite(MinecraftServer server,String id){return state(server).projects.stream().anyMatch(p->!p.complete&&p.id().equals(id));}
    /** Real, currently living soldiers at the managed holding; no troops are created. */
    static int stationedStrength(MinecraftServer server,String dimension,int x,int z){
        Project p=find(server,dimension,x,z);
        return p==null||!p.complete?0:p.strength();
    }
    static boolean isManaged(MinecraftServer server,UUID owner,String dimension,int x,int z){
        return find(server,owner,dimension,x,z)!=null;
    }
    static void addConstructionWorksites(MinecraftServer server,List<ConstructionCrew.Worksite> sites){
        for(Project p:state(server).projects)if(!p.complete)
            sites.add(new ConstructionCrew.Worksite(p.id(),p.site.dimension,p.site.x,p.site.z,
                DiplomacyManager.kingdomName(server,p.owner),p.owner));
    }

    static boolean locationReserved(MinecraftServer server,String dim,int x,int z){
        for(Project p:state(server).projects)if(!p.complete&&p.site.dimension.equals(dim)
            &&Math.abs((p.site.x>>4)-(x>>4))<35&&Math.abs((p.site.z>>4)-(z>>4))<35)return true;
        return false;
    }
    private static Project find(MinecraftServer server,String dim,int x,int z){
        for(Project p:state(server).projects)if(p.site.dimension.equals(dim)&&p.site.x==x&&p.site.z==z)return p;
        return null;
    }
    static Project find(MinecraftServer server,UUID owner,String dim,int x,int z){
        Project p=find(server,dim,x,z);return p!=null&&DiplomacyManager.ownsHolding(server,owner,p.owner)?p:null;
    }
    /** Queue the next visual tier only for managed player constructions. Manual legacy claims are not overwritten. */
    static void requestTier(MinecraftServer server,UUID owner,String dim,int x,int z,int next){
        Project p=find(server,owner,dim,x,z);if(p==null||!p.complete)return;
        p.tower.sizeChunks=next;p.tower.legacyFootprint=false;p.tower.bufferedFootprint=true;
        int tier=HoldingFootprintPolicy.visualTier(next,false,true);
        var previous=HoldingCatalogue.get(p.tower.towerTemplate);
        if(previous!=null){p.requestedTemplate=HoldingCatalogue.choose(previous.culture(),tier,owner+":"+dim+":"+x+":"+z,p.tower.towerTemplate);}
        else{String suffix=switch(tier){case 1->"outpost";case 2->"fort";case 3->"castle";default->"citadel";};p.requestedTemplate="bannerclaim_rohan_keep72_tier"+tier+"_"+suffix;}
        state(server).setDirty();
    }
    private static ServerLevel level(MinecraftServer server,String dim){
        ResourceLocation id=ResourceLocation.tryParse(dim);
        return id==null?null:server.getLevel(ResourceKey.create(Registries.DIMENSION,id));
    }
    private static void checkLocation(MinecraftServer server,UUID owner,String dim,int x,int z){
        if(Math.abs(x)>29999984||Math.abs(z)>29999984||level(server,dim)==null)
            throw new IllegalArgumentException("Invalid world map dimension or coordinates");
        if(!ClaimEvents.foundingInfluenceClear(level(server,dim),owner,x,z,HoldingFootprintPolicy.BASE))
            throw new IllegalArgumentException("Construction enters foreign holding influence");
        if(!ClaimEvents.npcLocationSeparated(server,dim,x,z,HoldingFootprintPolicy.BASE)||locationReserved(server,dim,x,z)
            ||NpcKingdomManager.nearConstructionSite(server,dim,x,z))
            throw new IllegalArgumentException("Construction overlaps a holding or another reserved construction site (32-chunk clearance)");
    }
    private static void checkName(MinecraftServer server,UUID owner,String name){
        if(ClaimEvents.playerHoldingNameTaken(server,owner,name))
            throw new IllegalArgumentException("Your kingdom already has a holding called "+name);
        for(Project p:state(server).projects)if(p.site.name.equalsIgnoreCase(name)
                &&DiplomacyManager.ownsHolding(server,owner,p.owner)
                &&(!p.complete||ClaimEvents.hasRegisteredPlayerHolding(server,p.owner,p.site.dimension,p.site.x,p.site.z)))
            throw new IllegalArgumentException("A holding or construction project named "+name+" already exists");
    }
    static int foundingCost(ServerPlayer player){
        return DiplomacyManager.playerCost(player,"founding",250)+STARTING_GUARDS*GUARD_COST;
    }
    static String establish(ServerPlayer player,String name,String dim,int x,int z){
        if(!DiplomacyManager.isKingdomLeader(player.server,player.getUUID()))
            throw new IllegalArgumentException("Only your kingdom leader can establish a holding");
        if(name==null||!name.matches("[A-Za-z0-9][A-Za-z0-9 _'-]{0,31}"))
            throw new IllegalArgumentException("Holding names must be 1-32 characters");
        checkLocation(player.server,player.getUUID(),dim,x,z);checkName(player.server,player.getUUID(),name);
        int cost=foundingCost(player);
        if(ClaimEvents.countEmeralds(player)<cost)
            throw new IllegalArgumentException("Founding with the initial ten guards costs "+cost+" emeralds");
        ClaimEvents.consumeEmeralds(player,cost);
        long now=NpcKingdomManager.simulationNow(player.server);
        String culture=LedgerV94Ext.cultureForOwner(player.server,player.getUUID());
        Project project=new Project(player.getUUID(),name,dim,x,z,now,false,culture);
        state(player.server).projects.add(0,project);state(player.server).setDirty();
        WorldChronicle.publish(player.server,"Expansion",DiplomacyManager.kingdomName(player.server,player.getUUID()),"",dim,x,z,
            name+" construction begun", "A player kingdom establishes a frontier worksite.",
            name+" began construction at "+x+", "+z+".",2);
        for(ServerPlayer viewer:player.server.getPlayerList().getPlayers()){
            PatrolManager.snapshot(viewer);ClaimEvents.sendMapSnapshot(viewer);
        }
        return "Construction started: "+name+" at "+x+", "+z+" (3 economic cycles, "+cost+" emeralds including the ten-soldier founding garrison).";
    }
    /** Operator bypasses time and cost, but never overwrites an occupied claim. */
    static String adminInstant(MinecraftServer server,UUID owner,String name,String dim,int x,int z){
        if(!DiplomacyManager.hasKingdom(server,owner))throw new IllegalArgumentException("Player must belong to a kingdom");
        if(!name.matches("[A-Za-z0-9][A-Za-z0-9 _'-]{0,31}"))throw new IllegalArgumentException("Invalid holding name");
        checkLocation(server,owner,dim,x,z);checkName(server,owner,name);
        String culture=LedgerV94Ext.cultureForOwner(server,owner);
        Project p=new Project(owner,name,dim,x,z,NpcKingdomManager.simulationNow(server),true,culture);
        if(!ClaimEvents.registerPlayerHolding(server,owner,dim,x,z,name,p.tower.sizeChunks))
            throw new IllegalArgumentException("Could not register player claim");
        p.complete=true;state(server).projects.add(0,p);state(server).setDirty();
        for(ServerPlayer viewer:server.getPlayerList().getPlayers()){
            PatrolManager.snapshot(viewer);ClaimEvents.sendMapSnapshot(viewer);
        }
        return "Instantly established "+name+" for "+owner+" at "+x+", "+z;
    }
    /** NPC and player regiments are real battlefield assets at an unclaimed
     * worksite. A guard detachment only delays attacks; it confers no land
     * protection and never spawns phantom military entities. */
    private static int hostileAt(MinecraftServer server,Project p){
        int total=NpcKingdomManager.hostileConstructionCompaniesForPlayer(server,p.owner,
            p.site.dimension,p.site.x,p.site.z);
        String realm=DiplomacyManager.kingdomForOwner(server,p.owner);
        if(!realm.isBlank())total+=PatrolManager.constructionRegimentsNear(server,p.site.dimension,
            p.site.x,p.site.z,realm,false,160L*160L);
        return total;
    }
    private static int alliesAt(MinecraftServer server,Project p){
        String realm=DiplomacyManager.kingdomForOwner(server,p.owner);
        return realm.isBlank()?0:PatrolManager.constructionRegimentsNear(server,p.site.dimension,
            p.site.x,p.site.z,realm,true,160L*160L);
    }
    private static void removeProject(MinecraftServer server,State state,Project p,String reason){
        p.complete=true;p.tower.claimed=false;state.setDirty();
        ConstructionCrew.retire(server,p.id());
        WorldChronicle.publish(server,"Warfare",DiplomacyManager.kingdomName(server,p.owner),"",
            p.site.dimension,p.site.x,p.site.z,p.site.name+" project abandoned",
            "An unfinished holding was lost.",reason,2);
        ServerPlayer owner=server.getPlayerList().getPlayer(p.owner);
        if(owner!=null)owner.sendSystemMessage(Component.literal(reason));
    }
    static void finishCycle(MinecraftServer server){
        State s=state(server);long now=NpcKingdomManager.simulationNow(server);boolean changed=false;
        for(Project p:s.projects)if(!p.complete){
            // The site remains unclaimed; losing its soldiers makes it vulnerable
            // to enemy field regiments during the next 30-minute economic review.
            int attackers=hostileAt(server,p),defenders=alliesAt(server,p);
            int unopposed=Math.max(0,attackers-defenders);
            if(unopposed>0){
                int casualties=Math.min(p.strength(),unopposed*5);
                for(Detachment d:p.garrisons)for(int slot=0;slot<10&&casualties>0;slot++)
                    if(d.living.get(slot)){d.living.set(slot,false);casualties--;}
                changed=true;
                if(p.strength()==0){
                    removeProject(server,s,p,p.site.name+" construction was overrun by "+attackers+" enemy regiment(s).");
                    continue;
                }
                ServerPlayer owner=server.getPlayerList().getPlayer(p.owner);
                if(owner!=null)owner.sendSystemMessage(Component.literal(p.site.name+": construction guards attacked; "+p.strength()+" survive."));
            }
            if(!HoldingConstructionMath.cycleCompleted(now,p.site.readyAt))continue;
            if(ClaimEvents.registerPlayerHolding(server,p.owner,p.site.dimension,p.site.x,p.site.z,p.site.name,p.tower.sizeChunks)){
                p.complete=true;changed=true;ConstructionCrew.retire(server,p.id());
                WorldChronicle.publish(server,"Expansion",DiplomacyManager.kingdomName(server,p.owner),"",
                    p.site.dimension,p.site.x,p.site.z,p.site.name+" completed",
                    "A new player holding is established.",p.site.name+" finished construction.",2);
                ServerPlayer owner=server.getPlayerList().getPlayer(p.owner);
                if(owner!=null)owner.sendSystemMessage(Component.literal(p.site.name+" completed construction; its "+p.strength()+" garrison soldiers remain."));
            }else{
                // An unexpected claim race cancels the project. The safe rollback
                // is queued until its original schematic footprint loads naturally.
                removeProject(server,s,p,"Construction at "+p.site.x+", "+p.site.z+" could not register its claim and was abandoned.");changed=true;
            }
        }
        if(changed){s.setDirty();for(ServerPlayer viewer:server.getPlayerList().getPlayers()){
            PatrolManager.snapshot(viewer);ClaimEvents.sendMapSnapshot(viewer);
        }}
    }
    static boolean hasPendingPhysicalWork(MinecraftServer server){
        
        for(Project p:state(server).projects){
            if(p.complete&&(!p.tower.towerPlaced||!p.requestedTemplate.isBlank()))return true;
        }
        return false;
    }
    /** Bounded physical stages and post-completion schematics; no forced chunk loads.
     * Player builds are processed with 1st priority and built layer-by-layer for performance. */
    private static void physicalTick(MinecraftServer server){
        State s=state(server);if(s.projects.isEmpty())return;
        // First pass: prioritize completed player holdings awaiting layered placement or tier upgrade.
        for(Project p:s.projects){
            if(!p.complete||(p.tower.towerPlaced&&p.requestedTemplate.isBlank()))continue;
            ServerLevel level=level(server,p.site.dimension);
            if(level==null)continue;
            if(!p.requestedTemplate.isBlank()){
                if(p.requestedTemplate.equals(p.tower.towerTemplate)){p.requestedTemplate="";s.setDirty();}
                else {
                    if(!NpcHoldTower.footprintLoadedFor(level,p.tower,p.requestedTemplate)||!NpcHoldTower.footprintLoaded(level,p.tower))continue;
                    if(!p.site.writtenIndices.isEmpty()&&!NpcHoldTower.revertConstruction(level,p.site,128)){s.setDirty();continue;}
                    if(p.tower.towerPlaced&&HoldingCatalogue.get(p.requestedTemplate)!=null&&!NpcHoldTower.canReplace(level,p.tower,p.requestedTemplate))continue;
                    if(p.tower.towerPlaced&&!NpcHoldTower.remove(level,p.tower))continue;
                    p.site.template=p.requestedTemplate;p.site.baseY=0;p.tower.towerTemplate=p.requestedTemplate;p.requestedTemplate="";s.setDirty();
                }
            }
            if(!NpcHoldTower.constructionFootprintLoaded(level,p.site))continue;
            if(p.tower.claimed || ClaimEvents.hasRegisteredPlayerHolding(server,p.owner,p.site.dimension,p.site.x,p.site.z)){
                if(LedgerV94Ext.finishPlayerHold(level,p.tower,p.site)){
                    ClaimEvents.moveRegisteredPlayerBanner(level,p.owner,p.site.dimension,p.site.x,p.site.z,
                        NpcHoldTower.core(level,p.tower));s.setDirty();
                }
                return;
            }
        }
        int count=s.projects.size(),start=Math.floorMod(server.getTickCount()/2,count);
        for(int i=0;i<count;i++){
            Project p=s.projects.get((start+i)%count);
            ServerLevel level=level(server,p.site.dimension);
            if(level==null)continue;
            if(!NpcHoldTower.constructionFootprintLoaded(level,p.site))continue;
            if(!p.complete){
                if(LedgerV94Ext.preparePlayerSite(level,p.tower,p.site)&&NpcHoldTower.reconcileConstruction(level,p.site,NpcKingdomManager.simulationNow(server),256))s.setDirty();
            }else if(p.tower.claimed || ClaimEvents.hasRegisteredPlayerHolding(server,p.owner,p.site.dimension,p.site.x,p.site.z)){
                if(p.tower.towerPlaced&&p.tower.towerBuildRevision<NpcHoldTower.revisionFor(p.tower)){
                    if(NpcHoldTower.repair(level,p.tower,DiplomacyManager.kingdomName(server,p.owner)))s.setDirty();
                    else continue;
                }
            }else if(!p.site.writtenIndices.isEmpty()){
                // Only a truly abandoned/unregistered worksite is dismantled.
                if(NpcHoldTower.revertConstruction(level,p.site,128)||p.site.cleanupDirty)s.setDirty();
            }
            return;
        }
    }
    @SubscribeEvent public static void tick(ServerTickEvent.Post event){
        MinecraftServer server=event.getServer();
        if(server.getTickCount()%2==0)physicalTick(server);
        if(server.getTickCount()%200==0){
            State s=state(server);
            for(Project p:s.projects)if(p.complete&& !ClaimEvents.hasRegisteredPlayerHolding(server,p.owner,p.site.dimension,p.site.x,p.site.z)
                    &&p.tower.towerPlaced){
                ServerLevel level=level(server,p.site.dimension);
                if(level!=null&&NpcHoldTower.remove(level,p.tower))s.setDirty();
            }
        }
    }
    /** One-time, no-cost compatibility migration of old banner-era holdings.
     * A preexisting fort and the troops it actually already had are retained;
     * no new structure is built and no extra five or ten soldiers are granted. */
    static void adoptLegacyHoldings(ServerPlayer viewer){
        State s=state(viewer.server);boolean changed=false;
        for(ClaimEvents.LegacyHolding claim:ClaimEvents.legacyGarrisonsForPlayer(viewer)){
            // An old claim without the paid Garrison upgrade must not gain a
            // free managed detachment merely by opening the Ledger.
            if(!claim.hasGarrison())continue;
            if(find(viewer.server,claim.owner(),claim.dimension(),claim.x(),claim.z())!=null)continue;
            Project site=new Project(claim.owner(),claim.name(),claim.dimension(),
                claim.x(),claim.z(),NpcKingdomManager.simulationNow(viewer.server),true,"crownward");
            site.complete=true;site.tower.claimed=false;site.tower.towerPlaced=true;
            site.garrisons.clear();
            Detachment old=new Detachment(1,false);old.name="Legacy Garrison";
            boolean anyTemplate=claim.templates().stream().anyMatch(stack->!stack.isEmpty());
            int initial=claim.hasGarrison()&&(!claim.configured()||anyTemplate)?5:0;
            for(int slot=0;slot<initial;slot++){
                ItemStack stack=claim.templates().get(slot);
                if(stack.isEmpty()){
                    for(ItemStack alternative:claim.templates())if(!alternative.isEmpty()){
                        stack=alternative;break;
                    }
                }
                String item=stack.isEmpty()?DEFAULT_TROOP:
                    BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
                old.units.set(slot,item);old.living.set(slot,true);
                old.soldiers.set(slot,new MilitaryGarrisonRoster.Soldier(UUID.randomUUID(),
                    new FactionBlueprints.UnitSpec(item),stack));
            }
            site.garrisons.add(old);s.projects.add(site);changed=true;
        }
        if(changed)s.setDirty();
    }
    static JsonArray forWeb(ServerPlayer viewer){
        adoptLegacyHoldings(viewer);
        JsonArray out=new JsonArray();
        for(Project p:state(viewer.server).projects)if(DiplomacyManager.ownsHolding(viewer.server,viewer.getUUID(),p.owner)){
            if(p.complete&&!ClaimEvents.hasRegisteredPlayerHolding(viewer.server,p.owner,p.site.dimension,p.site.x,p.site.z))continue;
            com.google.gson.JsonObject entry=new com.google.gson.JsonObject();
            entry.addProperty("name",p.site.name);entry.addProperty("dimension",p.site.dimension);
            entry.addProperty("x",p.site.x);entry.addProperty("z",p.site.z);
            entry.addProperty("completed",p.complete);entry.addProperty("progress",p.complete?100:p.site.completionPercent(NpcKingdomManager.simulationNow(viewer.server)));
            entry.addProperty("cycleCount",HoldingConstructionMath.BUILD_CYCLES);
            entry.addProperty("garrisonStrength",p.strength());entry.addProperty("garrisonCapacity",p.capacity());
            entry.addProperty("blockaded",MilitaryHoldingSecurity.isBlockaded(viewer.server,p.owner,
                p.site.dimension,p.site.x,p.site.z));
            entry.addProperty("workers",p.complete?0:ConstructionCrew.countFor(p.id()));
            JsonArray detachments=new JsonArray();
            for(int tier=0;tier<p.garrisons.size();tier++){
                Detachment d=p.garrisons.get(tier);com.google.gson.JsonObject info=new com.google.gson.JsonObject();
                info.addProperty("tier",tier+1);info.addProperty("name",d.name);info.addProperty("strength",d.strength());
                JsonArray roster=new JsonArray();for(int slot=0;slot<10;slot++){
                    com.google.gson.JsonObject soldier=new com.google.gson.JsonObject();
                    soldier.addProperty("item",d.units.get(slot));soldier.addProperty("alive",d.living.get(slot));
                    if(d.living.get(slot)&&d.soldiers.get(slot)!=null){
                        soldier.addProperty("id",d.soldiers.get(slot).id.toString());
                        soldier.add("unitSpec",FactionBlueprints.GSON.toJsonTree(d.soldiers.get(slot).spec));
                    }roster.add(soldier);
                }info.add("roster",roster);detachments.add(info);
            }entry.add("detachments",detachments);out.add(entry);
        }return out;
    }
    static void addMarkers(ServerPlayer viewer,List<PatrolSnapshot.Marker> markers,
            List<int[]> observers,boolean revealAll){
        String dim=viewer.serverLevel().dimension().location().toString();
        for(Project p:state(viewer.server).projects)if(!p.complete&&p.site.dimension.equals(dim)){
            boolean owner=DiplomacyManager.ownsHolding(viewer.server,viewer.getUUID(),p.owner);
            boolean detected=false;
            for(int[] eye:observers){
                long dx=(long)p.site.x-eye[0],dz=(long)p.site.z-eye[1];
                if(dx*dx+dz*dz<=(long)eye[2]*eye[2]){detected=true;break;}
            }
            if(!owner&&!revealAll&&!HoldingDiscoveryData.get(viewer.server).knowsOrDetects(
                viewer.getUUID(),p.site.dimension,p.site.x,p.site.z,detected))continue;
            int progress=p.site.completionPercent(NpcKingdomManager.simulationNow(viewer.server));
            markers.add(new PatrolSnapshot.Marker("CONSTRUCTION: "+p.site.name,
                p.site.dimension,p.site.x,p.site.z,owner?0xFF54B86C:0xFFE9B65B,
                "Player kingdom: "+DiplomacyManager.kingdomName(viewer.server,p.owner)+"\nProgress: "+progress+"%\nGarrison: "+p.strength()+"/"+p.capacity()+
                "\nWorkers: "+ConstructionCrew.countFor(p.id())+"\nUnclaimed until completion"));
        }
    }
    /** The detached garrison is authoritative; it survives construction completion. */
    static List<GarrisonSlot> defenders(MinecraftServer server,UUID owner,String dim,int x,int z){
        Project p=find(server,owner,dim,x,z);if(p==null||!p.complete)return List.of();
        ArrayList<GarrisonSlot> result=new ArrayList<>();
        for(int tier=0;tier<p.garrisons.size();tier++)for(int slot=0;slot<10;slot++){
            Detachment d=p.garrisons.get(tier);
            if(d.living.get(slot))result.add(new GarrisonSlot(p.id(),tier,slot,d.units.get(slot),d.soldiers.get(slot)));
        }return result;
    }
    record GarrisonSlot(String id,int tier,int slot,String item,MilitaryGarrisonRoster.Soldier soldier){}
    static void markRosterChanged(MinecraftServer server){state(server).setDirty();}
    static String upgrade(ServerPlayer player,String dim,int x,int z){
        Project p=find(player.server,player.getUUID(),dim,x,z);
        if(p==null)throw new IllegalArgumentException("This is not your holding or construction site");
        MilitaryHoldingSecurity.requireSecure(player.server,p.owner,dim,x,z);
        int level=p.garrisons.size();int max=5+Math.max(0,ClaimEvents.infrastructureEffectAt(player.server,dim,x,z,"garrisonCapacity")/10);
        if(level>=max)throw new IllegalArgumentException("Maximum "+max+" ten-soldier garrisons with current infrastructure");
        int cost=DiplomacyManager.playerCost(player,"upgrade",level*100);
        if(ClaimEvents.countEmeralds(player)<cost)throw new IllegalArgumentException("Requires "+cost+" emeralds for tier "+(level+1));
        ClaimEvents.consumeEmeralds(player,cost);p.garrisons.add(new Detachment(level+1,false));state(player.server).setDirty();
        return "Unlocked Garrison "+(level+1)+" at "+p.site.name+" for "+cost+" emeralds (0/10; recruit separately).";
    }
    static String recruit(ServerPlayer player,String dim,int x,int z,int tier,int requested){
        Project p=find(player.server,player.getUUID(),dim,x,z);
        if(p==null||tier<1||tier>p.garrisons.size())throw new IllegalArgumentException("Invalid garrison detachment");
        MilitaryHoldingSecurity.requireSecure(player.server,p.owner,dim,x,z);
        Detachment d=p.garrisons.get(tier-1);int missing=10-d.strength();int count=Math.min(Math.max(1,requested),missing);
        if(count<=0)throw new IllegalArgumentException("This detachment is already at full strength");
        int charge=DiplomacyManager.playerCost(player,"recruit",HoldingInfrastructure.discounted(GUARD_COST*count,
            ClaimEvents.infrastructureEffectAt(player.server,dim,x,z,"recruitDiscount")));
        if(ClaimEvents.countEmeralds(player)<charge)throw new IllegalArgumentException("Requires "+charge+" emeralds");
        ClaimEvents.consumeEmeralds(player,charge);
        for(int i=0;i<10&&count>0;i++)if(!d.living.get(i)){
            d.living.set(i,true);d.soldiers.set(i,MilitaryGarrisonRoster.Soldier.legacy(d.units.get(i)));count--;
        }
        state(player.server).setDirty();return "Recruited defenders for "+d.name+" at "+p.site.name+" ("+d.strength()+"/10) for "+charge+" emeralds.";
    }
    static String configure(ServerPlayer player,String dim,int x,int z,int tier,String doctrine){
        Project p=find(player.server,player.getUUID(),dim,x,z);
        if(p==null||tier<1||tier>p.garrisons.size())throw new IllegalArgumentException("Invalid garrison detachment");
        MilitaryHoldingSecurity.requireSecure(player.server,p.owner,dim,x,z);
        JsonArray planned=DiplomacyManager.companyPlanForMuster(player,doctrine);
        if(planned.size()!=10)throw new IllegalArgumentException("Select a ten-soldier regiment doctrine for this garrison");
        Detachment d=p.garrisons.get(tier-1);ArrayList<String> updated=new ArrayList<>();
        for(JsonElement e:planned){
            String id=e.isJsonObject()?e.getAsJsonObject().get("item").getAsString():e.getAsString();
            if(id.isBlank())id=DEFAULT_TROOP;
            if(ResourceLocation.tryParse(id)==null || !HywTroopItems.isUnit(new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(id)))))
                throw new IllegalArgumentException("Garrison composition requires a valid Hundred Years War soldier: "+id);
            updated.add(id);
        }
        for(int i=0;i<10;i++){
            d.units.set(i,updated.get(i));
            if(d.living.get(i)){
                MilitaryGarrisonRoster.Soldier old=d.soldiers.get(i);
                UUID id=old==null?UUID.randomUUID():old.id;
                FactionBlueprints.UnitSpec spec=planned.get(i).isJsonObject()
                    ?FactionBlueprints.validateUnit(planned.get(i).getAsJsonObject())
                    :new FactionBlueprints.UnitSpec(updated.get(i));
                d.soldiers.set(i,new MilitaryGarrisonRoster.Soldier(id,spec,ItemStack.EMPTY,
                    old==null?0:old.veteranLevel,old==null?0:old.veteranExperience));
            }
        }
        d.name=doctrine;state(player.server).setDirty();
        return "Equipped "+p.site.name+" Garrison "+tier+" with the "+doctrine+" doctrine; survivors unchanged.";
    }
    @SubscribeEvent public static void soldierDeath(LivingDeathEvent event){
        var tag=event.getEntity().getPersistentData();
        if(!tag.contains("BannerClaimPlayerGarrisonSite")||!(event.getEntity().level() instanceof ServerLevel level))return;
        String id=tag.getString("BannerClaimPlayerGarrisonSite");
        int tier=tag.getInt("BannerClaimPlayerGarrisonTier"),slot=tag.getInt("BannerClaimPlayerGarrisonSlot");
        State s=state(level.getServer());
        for(Project p:s.projects)if(p.id().equals(id)&&tier>=0&&tier<p.garrisons.size()&&slot>=0&&slot<10){
            p.garrisons.get(tier).living.set(slot,false);
            p.garrisons.get(tier).soldiers.set(slot,null);s.setDirty();break;
        }
    }
    @SubscribeEvent public static void commands(RegisterCommandsEvent event){
        event.getDispatcher().register(Commands.literal("bannerclaimhold").requires(source->source.hasPermission(2))
            .then(Commands.literal("instant")
                .then(Commands.argument("player",EntityArgument.player())
                    .then(Commands.argument("name",StringArgumentType.word())
                        .executes(c->{ServerPlayer target=EntityArgument.getPlayer(c,"player");
                            return instantCmd(c.getSource().getServer(),target,StringArgumentType.getString(c,"name"),
                                target.serverLevel().dimension().location().toString(),target.getBlockX(),target.getBlockZ(),c.getSource());})
                        .then(Commands.argument("x",IntegerArgumentType.integer(-29999984,29999984))
                            .then(Commands.argument("z",IntegerArgumentType.integer(-29999984,29999984))
                                .executes(c->{ServerPlayer target=EntityArgument.getPlayer(c,"player");
                                    return instantCmd(c.getSource().getServer(),target,StringArgumentType.getString(c,"name"),
                                        target.serverLevel().dimension().location().toString(),IntegerArgumentType.getInteger(c,"x"),
                                        IntegerArgumentType.getInteger(c,"z"),c.getSource());})))))));
    }
    private static int instantCmd(MinecraftServer server,ServerPlayer player,String name,String dim,int x,int z,net.minecraft.commands.CommandSourceStack src){
        try{String message=adminInstant(server,player.getUUID(),name,dim,x,z);src.sendSuccess(()->Component.literal(message),true);return 1;}
        catch(IllegalArgumentException ex){src.sendFailure(Component.literal(ex.getMessage()));return 0;}
    }
}
