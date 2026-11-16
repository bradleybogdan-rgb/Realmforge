package com.bannerclaim;

import java.util.*;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.Commands;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.SimpleMenuProvider;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** Server-authoritative, virtualized patrol roster. No free respawns after a soldier dies. */
public final class PatrolManager {
    /** Only called for the politics standings snapshot, not during soldier ticking. */
    static int kingdomStandingArmy(MinecraftServer server,String kingdom){
        if(kingdom==null||kingdom.isBlank())return 0;
        int total=0;
        for(Patrol p:state(server).patrols)
            if(kingdom.equals(DiplomacyManager.kingdomForOwner(server,p.owner)))total+=count(p);
        return total;
    }
    /** Count actual player-owned regiments in an unclaimed NPC construction area.
     * This intentionally doesn't materialize troops or keep terrain chunks loaded.
     * Both virtual saved regiments and physically deployed regiments qualify. */
    static int constructionRegimentsNear(MinecraftServer server,String dimension,int x,int z,
            String npcRealm,boolean defenders,long radiusSq){
        int total=0;
        for(Patrol p:state(server).patrols){
            if(count(p)==0||!dimension.equals(p.dimension))continue;
            String realm=DiplomacyManager.kingdomForOwner(server,p.owner);
            if(realm.isBlank())continue;
            boolean supports=realm.equals(npcRealm)||
                DiplomacyManager.hasFormalAlliance(server,realm,npcRealm);
            boolean hostile=DiplomacyManager.isAtWar(server,realm,npcRealm);
            if(defenders?!supports:!hostile)continue;
            // Refresh cached position using the existing patrol controller; no spawn.
            position(server,p);
            long dx=(long)p.x-x,dz=(long)p.z-z;
            if(dx*dx+dz*dz<=radiusSq)total++;
        }
        return total;
    }
    /** Server-only lookup for the experimental commander; never creates/deploys a company. */
    static boolean regimentOwnedBy(ServerPlayer viewer,UUID company){
        for(Patrol p:state(viewer.server).patrols)
            if(p.deployed && p.id.equals(company) && p.owner.equals(viewer.getUUID()))return true;
        return false;
    }
    /** Target orders are owner-validated on the server, never trusted client-side. */
    static boolean targetCommand(ServerPlayer player,RegimentCommandPayload order){
        String action=order.action();
        if(action==null || !action.startsWith("tg:"))return false;
        if(action.length()>180)return true;
        State state=state(player.server);
        Patrol selected=null;
        for(Patrol patrol:state.patrols)if(patrol.id.equals(order.company())
            && patrol.owner.equals(player.getUUID()) && count(patrol)>0){
            selected=patrol;break;
        }
        if(selected==null)return true;
        if(action.startsWith("tg:set:")){
            String mode=action.substring(7);
            if(!RegimentTargetPolicy.validMode(mode))return true;
            selected.targetMode=mode;
            for(String key:new ArrayList<>(selected.targetOverrides.getAllKeys()))
                selected.targetOverrides.remove(key);
            state.setDirty();
            player.displayClientMessage(Component.literal("Regiment targets: "+mode),true);
            return true;
        }
        if(!action.startsWith("tg:rule|") || !"custom".equals(selected.targetMode))return true;
        String[] parts=action.split("\\|",3);
        if(parts.length!=3 || !RegimentTargetPolicy.validRule(parts[2]))return true;
        ResourceLocation key=ResourceLocation.tryParse(parts[1]);
        if(key==null || !BuiltInRegistries.ENTITY_TYPE.containsKey(key)
            || BuiltInRegistries.ENTITY_TYPE.get(key).getCategory()==net.minecraft.world.entity.MobCategory.MISC)
            return true;
        if(selected.targetOverrides.getAllKeys().size()<2048
            || selected.targetOverrides.contains(parts[1])){
            selected.targetOverrides.putString(parts[1],parts[2]);state.setDirty();
        }
        return true;
    }
    /** Null means no policy (legacy behavior). Kingdom diplomacy remains authoritative. */
    static Boolean targetPolicyDecision(Mob actor,LivingEntity enemy){
        if(enemy==null || !(actor.level() instanceof ServerLevel level)
            || !actor.getPersistentData().hasUUID(ENTITY_PATROL))return null;
        UUID owner=MobUnitBridge.owner(actor);
        if(owner==null)return null;
        UUID patrolId=actor.getPersistentData().getUUID(ENTITY_PATROL);
        for(Patrol patrol:state(level.getServer()).patrols){
            if(!patrol.id.equals(patrolId) || !owner.equals(patrol.owner))continue;
            if(!RegimentTargetPolicy.validMode(patrol.targetMode))return null;
            if(enemy instanceof net.minecraft.world.entity.player.Player
                || enemy instanceof net.minecraft.world.entity.OwnableEntity pet
                   && pet.getOwnerUUID()!=null)return Boolean.FALSE;
            ResourceLocation key=BuiltInRegistries.ENTITY_TYPE.getKey(enemy.getType());
            boolean monster=enemy.getType().getCategory()==net.minecraft.world.entity.MobCategory.MONSTER;
            boolean defending=actor.getLastHurtByMob()==enemy || actor.getLastHurtMob()==enemy;
            return RegimentTargetPolicy.allows(patrol.targetMode,key.toString(),monster,
                patrol.targetOverrides.getString(key.toString()),defending,false);
        }
        return null;
    }
    /** Engage a persistent server-authoritative follow order only for your regiment.
     * The client's destination is never used: the target is always the online owner.
     * This interrupts old route/attack orders, not the roster or soldier identities. */
    static boolean commanderFollowOwner(ServerPlayer player,UUID regiment){
        State saved=state(player.server);
        for(Patrol p:saved.patrols)if(p.id.equals(regiment)
            && player.getUUID().equals(p.owner) && count(p)>0
            && p.dimension.equals(player.serverLevel().dimension().location().toString())){
            // Live battle groups retain authority over movement and retreat.
            if(inCombat(player.server,saved,p))return false;
            if(p.deployed)refreshPhysicalPosition(player.server,p);
            else position(player.server,p);
            BattalionManager.stopFollowingRegiment(player.server,p.id);
            p.patrolRoute.clear();p.patrolIndex=-1;p.patrolLoop=false;
            p.followOwner=true;p.attackMove=false;
            p.order=p.role==Role.RAIDER?Order.FORCE_MARCH:Order.MOVE;
            p.stationedAt="";
            if(p.behavior==RegimentBehavior.HOLD)p.behavior=RegimentBehavior.DEFENSIVE;
            // Do not inherit the last commanded waypoint or old manual override.
            p.marching=false;p.durationTicks=0;
            p.remainderX=p.remainderY=p.remainderZ=0;
            p.targetX=p.x;p.targetY=p.y;p.targetZ=p.z;
            p.departureTick=player.server.overworld().getGameTime();
            saved.setDirty();
            String key="player:"+p.id;
            if(BannerAI.manages(key)){
                BannerAI.order(key,new BlockPos(p.x,p.y,p.z),"hold");
                BannerAI.setBehavior(key,p.behavior);
            }
            maintainOwnerFollow(player.server,saved,p);
            return true;
        }
        return false;
    }

    /** Applied at the existing 40-tick strategic cadence. Physical regiments
     * use BannerAI; virtual regiments use the same smooth saved travel state.
     * Owner absence, dimension changes and long-distance teleporting suspend
     * movement without teleporting soldiers or losing the follow preference.
     */
    private static void maintainOwnerFollow(MinecraftServer server,State saved,Patrol p){
        if(!p.followOwner || count(p)==0)return;
        if(p.deployed)refreshPhysicalPosition(server,p);
        else position(server,p);
        ServerPlayer owner=server.getPlayerList().getPlayer(p.owner);
        boolean present=owner!=null && p.dimension.equals(
            owner.serverLevel().dimension().location().toString());
        BlockPos destination=present?owner.blockPosition():null;
        boolean valid=present && owner.serverLevel().getWorldBorder().isWithinBounds(destination);
        double separationSq=Double.POSITIVE_INFINITY,driftSq=Double.POSITIVE_INFINITY;
        if(present){
            double dx=(double)destination.getX()-p.x,dz=(double)destination.getZ()-p.z;
            separationSq=dx*dx+dz*dz;
            dx=(double)destination.getX()-p.targetX;
            dz=(double)destination.getZ()-p.targetZ;
            driftSq=dx*dx+dz*dz;
        }
        RegimentFollowRules.Action decision=RegimentFollowRules.decide(
            present,valid,p.marching,separationSq,driftSq);
        if(decision==RegimentFollowRules.Action.KEEP)return;
        // An active battlefield controls combat movement until the battle ends.
        if(inCombat(server,saved,p))return;
        String key="player:"+p.id;
        if(decision==RegimentFollowRules.Action.STOP){
            if(!p.marching && p.targetX==p.x && p.targetZ==p.z)return;
            p.marching=false;p.durationTicks=0;p.attackMove=false;
            p.targetX=p.x;p.targetY=p.y;p.targetZ=p.z;
            p.remainderX=p.remainderY=p.remainderZ=0;
            p.departureTick=server.overworld().getGameTime();
            saved.setDirty();
            if(p.deployed && BannerAI.manages(key))
                BannerAI.order(key,new BlockPos(p.x,p.y,p.z),"hold");
            return;
        }
        if(p.deployed && BannerAI.routed(key))return;
        p.order=p.role==Role.RAIDER?Order.FORCE_MARCH:Order.MOVE;
        p.attackMove=false;
        setRouteDestination(server,p,destination);
        if(p.deployed && BannerAI.manages(key))
            BannerAI.order(key,destination,"move");
    }

    /** Read-only player-owned company coordinates for Battalion creation.
     * The server is authoritative; client-supplied names never supply positions.
     * Virtual movement is reconciled without forcing terrain or soldier spawns. */
    record BattalionRegiment(UUID id,String name,String dimension,int x,int y,int z,
                            int targetX,int targetZ){}
    static List<BattalionRegiment> battalionSelection(ServerPlayer player,List<String> names){
        Set<String> selected=new LinkedHashSet<>(names);
        List<BattalionRegiment> result=new ArrayList<>();
        for(Patrol p:state(player.server).patrols)if(p.owner.equals(player.getUUID())
            && selected.contains(p.name)&&count(p)>0&&result.size()<64){
            if(p.deployed)refreshPhysicalPosition(player.server,p);
            else position(player.server,p);
            result.add(new BattalionRegiment(p.id,p.name,p.dimension,
                p.x,p.y,p.z,p.targetX,p.targetZ));
        }
        return result;
    }
    static List<BattalionRegiment> battalionPositions(ServerPlayer player,List<UUID> ids){
        Set<UUID> selected=new HashSet<>(ids);
        List<BattalionRegiment> result=new ArrayList<>();
        for(Patrol p:state(player.server).patrols)if(p.owner.equals(player.getUUID())
            && selected.contains(p.id)&&count(p)>0){
            if(p.deployed)refreshPhysicalPosition(player.server,p);
            else position(player.server,p);
            result.add(new BattalionRegiment(p.id,p.name,p.dimension,
                p.x,p.y,p.z,p.targetX,p.targetZ));
        }
        return result;
    }
    /** Each battalion order becomes an ordinary independently routed movement
     * order. It is not a teleport or a single shared formation path search.
     * The persistent route survives physical/virtual transitions. */
    static boolean orderBattalionRegiment(ServerPlayer player,UUID regiment,BlockPos goal){
        State state=state(player.server);
        for(Patrol p:state.patrols)if(p.id.equals(regiment)
            &&p.owner.equals(player.getUUID())&&count(p)>0){
            if(!p.dimension.equals(player.serverLevel().dimension().location().toString()))
                return false;
            if(!player.serverLevel().getWorldBorder().isWithinBounds(goal))
                return false;
            p.order=Order.MOVE;p.stationedAt="";
            beginPatrolRoute(player.server,p,goal,false);
            String key="player:"+p.id;
            if(BannerAI.manages(key)){
                BannerAI.order(key,goal,"move");
                syncPhysicalAttackMove(p);
            }
            state.setDirty();
            return true;
        }
        return false;
    }

    static List<Mob> regimentMembers(MinecraftServer server,UUID company){
        for(Patrol p:state(server).patrols)if(p.deployed&&p.id.equals(company)){
            var key=ResourceLocation.tryParse(p.dimension);
            ServerLevel level=key==null?null:server.getLevel(ResourceKey.create(Registries.DIMENSION,key));
            if(level==null)return List.of();
            List<Mob> units=new ArrayList<>();
            for(UUID id:p.active.values()){
                Entity entity=level.getEntity(id);
                if(entity instanceof Mob mob && mob.isAlive())units.add(mob);
            }
            return units;
        }
        return List.of();
    }
    static List<RegimentSyncPayload.Entry> regimentEntries(ServerPlayer player){
        List<RegimentSyncPayload.Entry> entries=new ArrayList<>();
        for(Patrol p:state(player.server).patrols){
            if(!p.deployed||!p.owner.equals(player.getUUID())||entries.size()>=128)continue;
            List<Mob> mobs=regimentMembers(player.server,p.id);
            if(mobs.isEmpty()||mobs.get(0).level()!=player.level())continue;
            double x=0,y=0,z=0;
            for(Mob mob:mobs){x+=mob.getX();y+=mob.getY();z+=mob.getZ();}
            x/=mobs.size();y/=mobs.size();z/=mobs.size();
            if(player.distanceToSqr(x,y,z)>256*256)continue;
            String key="player:"+p.id;
            Vec3 virtual=BannerAI.center(key);
            if(virtual!=null){x=virtual.x;y=virtual.y;z=virtual.z;}
            int cols=Math.max(1,BannerAI.columns(key));
            int rows=Math.max(1,BannerAI.rows(key));
            List<String> rosterIds=new ArrayList<>();
            for(ItemStack item:p.troops)if(!item.isEmpty())rosterIds.add(BuiltInRegistries.ITEM.getKey(item.getItem()).toString());
            String category=p.deploymentDesignation.isBlank()
                ?RegimentTypes.dominant(rosterIds).name():p.deploymentDesignation;
            entries.add(new RegimentSyncPayload.Entry(p.id,p.name,x,y,z,mobs.size(),
                RegimentCommandBridge.isShared(p.id),RegimentCommandBridge.heading(p.id),cols,rows,
                category,BannerAI.formation(key),
                DiplomacyManager.identity(player.server,p.owner,"heraldry")));
        }
        return entries;
    }
    /** Reserve is a deployment designation; it does not alter troop equipment. */
    static void setReserveDesignation(MinecraftServer server,UUID regiment,boolean reserve){
        for(Patrol p:state(server).patrols)if(p.id.equals(regiment)){
            p.deploymentDesignation=reserve?"SPECIAL":"";
            state(server).setDirty();return;
        }
    }
    /** Persistence adapter only. BannerAI remains the exclusive physical controller. */
    static void saveRegimentGeometry(MinecraftServer server,UUID regiment,String formation,int columns){
        for(Patrol p:state(server).patrols)if(p.id.equals(regiment)){
            if(formation!=null&&!formation.isBlank())p.formation=formation;
            if(columns>0)p.formationColumns=columns;
            state(server).setDirty();return;
        }
    }
    /** Operator command creates a real player-owned, saved regiment. It is NOT
     * a third Regiment Lab military simulation and bypasses payment only for operators. */
    static String spawnAdminPreset(ServerPlayer player,RegimentTypes.Role role){
        return spawnAdminPreset(player,role.name());
    }
    static String spawnAdminPreset(ServerPlayer player,String composition){
        RegimentTypes.Role role=RegimentTypes.dominant(RegimentTypes.defaultItems(composition,"springald"));
        List<String> oldPreset=RegimentTypes.defaultItems(composition,"springald");
        List<String> items=oldPreset.subList(0,Math.min(10,oldPreset.size()));
        List<ItemStack> scrolls=new ArrayList<>();
        for(String id:items)scrolls.add(doctrineScroll(id,player.serverLevel()));
        State data=state(player.server);
        if(data.patrols.stream().filter(p->p.owner.equals(player.getUUID())).count()>=64)
            throw new IllegalArgumentException("Admin regiment cap (64) reached");
        Patrol p=new Patrol(player.getUUID(),"Admin "+composition+" "+UUID.randomUUID().toString().substring(0,6));
        p.troops.clear();p.troops.addAll(scrolls);
        Vec3 forward=player.getLookAngle();double length=Math.hypot(forward.x,forward.z);
        double ux=length>.01?forward.x/length:0,uz=length>.01?forward.z/length:1;
        int x=(int)Math.floor(player.getX()+ux*27),z=(int)Math.floor(player.getZ()+uz*27);
        int y=player.serverLevel().getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,x,z);
        p.dimension=player.serverLevel().dimension().location().toString();
        p.x=p.originX=p.targetX=x;p.y=p.originY=p.targetY=y;p.z=p.originZ=p.targetZ=z;
        p.marching=false;p.formation=role==RegimentTypes.Role.ARTILLERY?"battery":"square";
        if(composition.equalsIgnoreCase("RESERVE")||composition.equalsIgnoreCase("SPECIAL"))
            p.deploymentDesignation="SPECIAL";
        data.patrols.add(p);data.setDirty();
        spawn(player.server,p);
        snapshot(player);
        return "Created player-owned "+composition+" regiment ("+count(p)+" HYW troops, "+p.active.size()+" physical).";
    }
    /** Check that a recruited entity still occupies a living, deployed roster slot. */
    static boolean isActiveRecruitedUnit(MinecraftServer server,UUID id,UUID owner){
        for(Patrol company:state(server).patrols){
            if(company.deployed && owner.equals(company.owner) && company.active.containsValue(id))return true;
        }
        return false;
    }
    static List<SpyPosition> spyPositions(MinecraftServer server,String realm){
        List<SpyPosition> result=new ArrayList<>();
        for(Patrol p:state(server).patrols){
            if(!realm.equals(DiplomacyManager.kingdomForOwner(server,p.owner))||count(p)==0)continue;
            position(server,p);int x=p.x,y=p.y,z=p.z;
            var dim=ResourceLocation.tryParse(p.dimension);var level=dim==null?null:server.getLevel(ResourceKey.create(Registries.DIMENSION,dim));
            if(level!=null&&p.deployed){
                double sx=0,sy=0,sz=0;int live=0;
                for(UUID id:p.active.values()){var e=level.getEntity(id);if(e!=null&&e.isAlive()){sx+=e.getX();sy+=e.getY();sz+=e.getZ();live++;}}
                if(live>0){x=(int)Math.round(sx/live);y=(int)Math.round(sy/live);z=(int)Math.round(sz/live);}
            }
            result.add(new SpyPosition(SpyRules.limited(p.name,120),p.dimension,x,y,z));if(result.size()>=256)break;
        }
        return List.copyOf(result);
    }
    static List<String> spyIntelligence(MinecraftServer server,String realm,SpyRules.Topic topic) {
        List<String> lines=new ArrayList<>();int companies=0,soldiers=0;
        for(Patrol p:state(server).patrols) {
            if(!realm.equals(DiplomacyManager.kingdomForOwner(server,p.owner))||count(p)==0)continue;
            companies++;soldiers+=count(p);position(server,p);
            if(topic==SpyRules.Topic.POSITIONS){
                int x=p.x,z=p.z;
                var dim=ResourceLocation.tryParse(p.dimension);
                var level=dim==null?null:server.getLevel(ResourceKey.create(Registries.DIMENSION,dim));
                if(level!=null&&p.deployed){
                    double sx=0,sz=0;int live=0;
                    for(UUID id:p.active.values()){var e=level.getEntity(id);if(e!=null&&e.isAlive()){sx+=e.getX();sz+=e.getZ();live++;}}
                    if(live>0){x=(int)Math.round(sx/live);z=(int)Math.round(sz/live);}
                }
                lines.add(p.name+": "+p.dimension+" at "+x+", "+z+"; "+count(p)+" soldiers; "+p.order+"; destination "+p.targetX+", "+p.targetZ+"; "+(p.combatPaused?"in combat":p.marching?"marching":"stationary")+".");
            }else lines.add(p.name+": "+count(p)+" soldiers; role "+p.role+"; "+composition(p)+"; crewed artillery "+operationalArtillery(p)+".");
        }
        lines.add(0,"Registered field regiments: "+companies+"; soldiers: "+soldiers+". Independently recruited mobs are outside the regiment register.");
        return lines;
    }

    /** Lightweight physical regiment locations for the optional OP LOD test.
     * This does not create entities or chunkload anything by itself. */
    static void appendVirtualLOD(MinecraftServer server,ServerPlayer viewer,List<RegimentVirtualLODTransfer.Company> out,int radius){
        String dimension=viewer.level().dimension().location().toString();
        for(Patrol p:state(server).patrols){
            if(p.dimension==null||!dimension.equals(p.dimension))continue;
            if((double)(p.x-viewer.getX())*(p.x-viewer.getX())+(double)(p.z-viewer.getZ())*(p.z-viewer.getZ())>(double)radius*radius)continue;
            // Keep a formation-level proxy for an orphaned deployed patrol
            // while its physical soldiers are missing from the active world.
            if(p.deployed){
                var level=viewer.serverLevel();boolean physical=false;
                for(UUID soldier:p.active.values()){
                    var entity=level.getEntity(soldier);
                    if(entity!=null&&!entity.isRemoved()&&entity.isAlive()){physical=true;break;}
                }
                if(physical)continue;
            }
            int count=0;for(ItemStack stack:p.troops)if(!stack.isEmpty())count+=stack.getCount();
            if(count==0||out.size()>=RegimentVirtualLODTransfer.MAX)continue;
            float yaw=(float)Math.toDegrees(Math.atan2(p.targetX-p.x,p.targetZ-p.z));
            int variant=p.role==Role.ARTILLERY?3:0;
            // Inspect the actual virtual inventory when known; modded item
            // identifiers are a safe fallback for broad silhouette families.
            for(ItemStack stack:p.troops)if(!stack.isEmpty()){
                String item=BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
                if(item.contains("cannon")||item.contains("artillery")||item.contains("trebuchet")||item.contains("ballista")){variant=3;break;}
                if(item.contains("horse")||item.contains("cavalry")){variant=2;break;}
                if(item.contains("bow")||item.contains("rifle")||item.contains("musket")||item.contains("archer")||item.contains("gun"))variant=1;
            }
            List<String> unitIds=new ArrayList<>();
            for(ItemStack stack:p.troops)if(!stack.isEmpty()){
                var mobType=MobUnitCatalog.type(stack);
                String id=mobType!=null?mobType.toString():BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
                for(int n=0;n<stack.getCount();n++)unitIds.add(id);
            }
            out.add(new RegimentVirtualLODTransfer.Company("player:"+p.id,p.x,p.y,p.z,yaw,Math.min(256,count),variant,
                RegimentVirtualLODTransfer.roster(unitIds)));
        }
    }

    /** UUID -> recruitment identity for physically loaded player soldiers. */
    static void appendLODAliases(MinecraftServer server,java.util.Map<UUID,String> aliases){
        for(Patrol patrol:state(server).patrols)if(patrol.deployed){
            for(var e:patrol.active.entrySet()){
                int slot=e.getKey();
                if(slot<0||slot>=patrol.troops.size())continue;
                ItemStack stack=patrol.troops.get(slot);
                if(stack.isEmpty())continue;
                var mobType=MobUnitCatalog.type(stack);
                aliases.put(e.getValue(),mobType!=null?mobType.toString():BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
            }
        }
    }

    static List<RegimentChunkloadTest.Candidate> chunkloadTestCandidates(MinecraftServer server){
        List<RegimentChunkloadTest.Candidate> list=new ArrayList<>();
        for(Patrol p:state(server).patrols)if(p.deployed && !p.active.isEmpty()
            &&p.dimension!=null && !p.dimension.isBlank())
            list.add(new RegimentChunkloadTest.Candidate("player:"+p.id,p.dimension,p.x,p.z,
                List.copyOf(p.active.values())));
        return list;
    }

    static void clearSession() {
        HeroNames.clear();
        MobUnitBridge.clearSession();
        RegimentCommandBridge.clearSession();
        KNOWN_CONTACTS.clear();NPC_CONTACTS.clear();REVEAL_ALL.clear();
        BATTLE_ROLLS.clear();NPC_BATTLE_ROLLS.clear();
        BATTLE_LOGS.clear();BATTLE_TITLES.clear();BATTLE_FACTIONS.clear();
        BATTLE_LOG_TICKS.clear();MARKER_REPORTS.clear();BATTLE_ZONES.clear();
        DEPLOYED_BATTLEZONES.clear();ENGAGEMENTS.clear();
        NPC_BATTLEZONE_MEMBERS.clear();PLAYER_BATTLEZONE_MEMBERS.clear();
        BATTLE_DEPLOY_RETRY.clear();physicalBattleServer=null;battleLogTick=0L;
        battleServer=null;lastBattleRefresh=Long.MIN_VALUE;
        LAST_SENT_SNAPSHOTS.clear();LAST_SENT_SNAPSHOT_TICK.clear();
        LAST_F4_ROSTERS.clear();LAST_F4_TICKS.clear();
        f4PacketsSkipped=visibilityCandidatesSkipped=0;
        targetedVirtualizations=globalVirtualizationSweepsAvoided=0;
    }

    private static final int COST = 500;
    private enum Order { MOVE, FORCE_MARCH, RECON, ENCAMP }
    private enum Role { LINE, STEALTH, SCOUT, STRIKE, ARTILLERY, SENTINEL, RAIDER, SUPPORT, RANGER }
    private static final int ROLE_COST = 100;
    // Global virtual company mobility and reconnaissance adjustment.
    // 16 blocks / 200 ticks * 3.75 = 0.30 blocks per tick, matching
    // player regiments' loaded BannerAI MOVE pace. NPC virtual marching
    // remains independently governed by NpcKingdomManager.
    private static final double COMPANY_SPEED_MULTIPLIER = 3.75;
    private static final double COMPANY_DETECTION_MULTIPLIER = 1.25;
    private static int baseSight(Role role) {
        return switch(role) {
            case SCOUT -> 16;
            case STRIKE -> 8;
            case ARTILLERY -> 6;
            default -> 12;
        };
    }
    private static int engagementChunks(Patrol p) {
        return p.role == Role.ARTILLERY ? 16 : p.role == Role.STEALTH ? 4 : 8;
    }
    private static boolean detectedBySide(MinecraftServer server, State state, Patrol observer, Patrol target) {
        for (Patrol ally : state.patrols) {
            if (count(ally)>0 && friendly(server,observer,ally) && spotted(ally,target)) return true;
        }
        return false;
    }
    private static boolean canEngage(MinecraftServer server, State state, Patrol a, Patrol b) {
        if (a==b || count(a)==0 || count(b)==0 || !a.dimension.equals(b.dimension) || !DiplomacyManager.hostileOwners(server,a.owner,b.owner)) return false;
        // Existing battlezones supersede ordinary company-to-company engagement ranges.
        // A company locked to a zone cannot initiate a remote encounter.
        if (zoneOf(a)!=null || zoneOf(b)!=null || insideAnyBattleZone(a) || insideAnyBattleZone(b)) return false;
        double distance=Math.hypot(a.x-b.x,a.z-b.z);
        if ((a.role==Role.STEALTH || b.role==Role.STEALTH) && distance>64.0) return false;
        // An attacker must know its target and be in its own weapon engagement range.
        return (distance <= engagementChunks(a)*16.0 && detectedBySide(server,state,a,b))
            || (distance <= engagementChunks(b)*16.0 && detectedBySide(server,state,b,a));
    }
    // Categories verified against the HYW 0.7.1r-fix1 item and entity registry names.
    // Ranked scrolls share the same troop category; the rank suffix is stripped.
    private enum TroopKind { MILITIA, WARRIOR, ELITE, SHIELD, SPEAR, ARCHER, CROSSBOW,
        GUNNER, CAVALRY, LANCER, MOUNTED_ARCHER, MOUNTED_GUNNER, ELVEN,
        MAGE, GIANT, ENGINEER, HOUND, PRIEST, BEASTMASTER,
        LIGHT_SIEGE, FIELD_SIEGE, HEAVY_SIEGE, GREAT_BOMBARD, BATTERING_RAM,
        TRANSPORT, OTHER }
    private static String troopId(ItemStack stack) {
        if(stack.isEmpty()) return "";
        var key=BuiltInRegistries.ITEM.getKey(stack.getItem());
        if(key==null || !"hundred_years_war".equals(key.getNamespace()))return "";
        String id=key.getPath().toLowerCase(java.util.Locale.ROOT);
        if(id.startsWith("scroll_"))id=id.substring(7);
        return id.replaceFirst("_[0-9]+$", "");
    }
    private static TroopKind troopKind(ItemStack stack) {
        String id=troopId(stack);
        if(id.isEmpty())return TroopKind.OTHER;
        if(id.contains("great_bombard"))return TroopKind.GREAT_BOMBARD;
        if(id.contains("battering_ram"))return TroopKind.BATTERING_RAM;
        if(id.contains("bombard"))return TroopKind.HEAVY_SIEGE;
        if(id.contains("cannon") || id.contains("culverin") || id.contains("mangonel") || id.contains("trebuchet") || id.contains("nest_of_bees") || id.contains("ribauldequin"))return TroopKind.FIELD_SIEGE;
        if(id.contains("springald") || id.equals("rocket"))return TroopKind.LIGHT_SIEGE;
        if(id.contains("siege_tower"))return TroopKind.BATTERING_RAM;
        if(id.contains("giant"))return TroopKind.GIANT;
        if(id.contains("mage") || id.contains("wizard"))return TroopKind.MAGE;
        if(id.contains("priest"))return TroopKind.PRIEST;
        if(id.contains("siege_engineer") || id.contains("demolitionist"))return TroopKind.ENGINEER;
        if(id.contains("beastmaster"))return TroopKind.BEASTMASTER;
        if(id.contains("hound"))return TroopKind.HOUND;
        if(id.contains("horse") || id.equals("camel") || id.equals("hyw_camel"))return TroopKind.TRANSPORT;
        if(id.contains("mounted_matchlock"))return TroopKind.MOUNTED_GUNNER;
        if(id.contains("mounted_archer") || id.contains("camel_archer"))return TroopKind.MOUNTED_ARCHER;
        if(id.contains("lancer"))return TroopKind.LANCER;
        if(id.contains("cavalry") || id.equals("desert_raider"))return TroopKind.CAVALRY;
        if(id.contains("wood_elf_archer"))return TroopKind.ARCHER;
        if(id.contains("wood_elf_warrior"))return TroopKind.ELVEN;
        if(id.contains("crossbow"))return TroopKind.CROSSBOW;
        if(id.contains("archer") || id.contains("bow_puppet"))return TroopKind.ARCHER;
        if(id.contains("matchlock") || id.contains("handgonne"))return TroopKind.GUNNER;
        if(id.contains("spear") || id.contains("pike"))return TroopKind.SPEAR;
        if(id.contains("shield"))return TroopKind.SHIELD;
        if(id.contains("executioner") || id.contains("soldier_elite") || id.contains("commander") || id.contains("assassin_chief") || id.contains("raider_boss"))return TroopKind.ELITE;
        if(id.contains("knife_thrower"))return TroopKind.ARCHER;
        if(id.contains("militia") || id.contains("zombie") || id.equals("skeleton") || id.equals("hyw_skeleton") || id.contains("fast_zombie"))return TroopKind.MILITIA;
        if(id.contains("warrior") || id.contains("soldier") || id.contains("mercenary") || id.contains("bandit") || id.contains("guard") || id.contains("raider") || id.contains("assassin") || id.contains("sand_dancer") || id.contains("wither_skeleton") || id.contains("melee_puppet") || id.equals("tacz_ct") || id.equals("tacz_t"))return TroopKind.WARRIOR;
        return TroopKind.OTHER;
    }
    private static java.util.EnumMap<TroopKind,Integer> troopCounts(Patrol p) {
        var counts=new java.util.EnumMap<TroopKind,Integer>(TroopKind.class);
        for(ItemStack item:p.troops)if(!item.isEmpty())counts.merge(troopKind(item),1,Integer::sum);
        return counts;
    }
    private static int amount(java.util.Map<TroopKind,Integer> m,TroopKind kind) {return m.getOrDefault(kind,0);}
    private static java.util.EnumMap<TroopKind,Integer> enemyCounts(Patrol self,java.util.Collection<Patrol> enemies) {
        var enemy=new java.util.EnumMap<TroopKind,Integer>(TroopKind.class);
        for(Patrol p:enemies)if(p!=self && p.dimension.equals(self.dimension))
            for(var e:troopCounts(p).entrySet())enemy.merge(e.getKey(),e.getValue(),Integer::sum);
        return enemy;
    }
    private static int troopContribution(TroopKind kind,int own,java.util.Map<TroopKind,Integer> enemy) {
        int light=amount(enemy,TroopKind.MILITIA)+amount(enemy,TroopKind.WARRIOR)+amount(enemy,TroopKind.ELVEN);
        int infantry=light+amount(enemy,TroopKind.ELITE)+amount(enemy,TroopKind.SHIELD)+amount(enemy,TroopKind.SPEAR);
        int heavy=amount(enemy,TroopKind.ELITE)+amount(enemy,TroopKind.SHIELD);
        int ranged=amount(enemy,TroopKind.ARCHER)+amount(enemy,TroopKind.CROSSBOW)+amount(enemy,TroopKind.GUNNER);
        int mounted=amount(enemy,TroopKind.CAVALRY)+amount(enemy,TroopKind.LANCER)+amount(enemy,TroopKind.MOUNTED_ARCHER)+amount(enemy,TroopKind.MOUNTED_GUNNER);
        int siege=amount(enemy,TroopKind.LIGHT_SIEGE)+amount(enemy,TroopKind.FIELD_SIEGE)+amount(enemy,TroopKind.HEAVY_SIEGE)+amount(enemy,TroopKind.GREAT_BOMBARD)+amount(enemy,TroopKind.BATTERING_RAM);
        return switch(kind) {
            case WARRIOR,ELVEN,PRIEST -> own;
            case ELITE,MAGE -> 2*own;
            case GIANT -> 3*own;
            case LIGHT_SIEGE -> 2*own;
            case FIELD_SIEGE -> 3*own;
            case HEAVY_SIEGE -> 4*own;
            case GREAT_BOMBARD -> 5*own;
            case BATTERING_RAM -> own;
            case SHIELD -> Math.min(own,ranged);
            case SPEAR -> Math.min(own,mounted);
            case ARCHER -> Math.min(own,light);
            case CROSSBOW -> Math.min(own,heavy);
            case GUNNER -> Math.min(own,heavy+mounted);
            case CAVALRY -> Math.min(own,ranged);
            case LANCER -> Math.min(own,heavy+siege);
            case MOUNTED_ARCHER -> Math.min(own,light);
            case MOUNTED_GUNNER -> Math.min(own,heavy+mounted);
            case ENGINEER -> Math.min(own,siege);
            case HOUND -> Math.min(own,ranged);
            case BEASTMASTER -> Math.min(own,mounted);
            default -> 0;
        };
    }
    private static int troopBonus(Patrol self,java.util.Collection<Patrol> enemies) {
        var own=troopCounts(self);var enemy=enemyCounts(self,enemies);
        int bonus=0;
        for(var e:own.entrySet())bonus+=troopContribution(e.getKey(),e.getValue(),enemy);
        return Math.min(10,bonus);
    }
    private static java.util.List<Patrol> opponents(MinecraftServer server,State state,Patrol p) {
        var group=groupOf(battleGroups(server,state),p);
        var result=new java.util.ArrayList<Patrol>();
        if(group!=null)for(Patrol other:group)if(other!=p && count(other)>0 && DiplomacyManager.hostileOwners(server,p.owner,other.owner))result.add(other);
        return result;
    }
    private static String troopBreakdown(MinecraftServer server,State state,Patrol p) {
        var own=troopCounts(p);var enemy=enemyCounts(p,opponents(server,state,p));
        var lines=new java.util.ArrayList<String>();
        int uncapped=0;
        for(var e:own.entrySet()) {
            int n=e.getValue();if(n==0)continue;
            int bonus=troopContribution(e.getKey(),n,enemy);
            uncapped+=bonus;
            lines.add(n+" "+e.getKey().name().replace('_',' ')+": "+signed(bonus));
        }
        if(uncapped>10)lines.add("Composition cap: -"+(uncapped-10));
        return String.join("|",lines);
    }
    private static boolean isEncamped(Patrol p) {
        return p.order == Order.ENCAMP && !p.marching && !p.combatPaused;
    }
    private static int roleModifier(Patrol p) {
        return switch(p.role) {
            case SCOUT,RANGER -> -5;
            case STRIKE -> 4;
            case ARTILLERY -> -4;
            case SENTINEL -> isEncamped(p)?6:0;
            case RAIDER -> p.order==Order.FORCE_MARCH?6:0;
            default -> 0;
        };
    }
    private static int supportModifier(MinecraftServer server,State state,Patrol p) {
        int result=0;
        var group=groupOf(battleGroups(server,state),p);
        if(group!=null)for(Patrol ally:group)if(ally!=p && ally.role==Role.SUPPORT && count(ally)>0 && friendly(server,p,ally))result++;
        return result;
    }
    private static int totalModifier(MinecraftServer server,State state,Patrol p) {
        return p.veterans.commandLevel()+roleModifier(p)+(isEncamped(p)?2:0)+troopBonus(p,opponents(server,state,p))+supportModifier(server,state,p);
    }
    private static String combatInfo(MinecraftServer server,State state,Patrol p) {
        int die=(p.role==Role.STEALTH || p.role==Role.SUPPORT)?10:20;
        int troop=troopBonus(p,opponents(server,state,p));
        int support=supportModifier(server,state,p);
        int stance=isEncamped(p)?2:0;
        int role=roleModifier(p);
        return "1d"+die+" "+(totalModifier(server,state,p)>=0?"+":"")+totalModifier(server,state,p)
            +"|"+p.veterans.details().replace('\n','|')+"|DETECTION / VISION"
            +"|Effective detection: "+effectiveSightChunks(p)+" chunks ("+(effectiveSightChunks(p)*16)+" blocks)"
            +"|Base role sight: "+baseSight(p.role)+" chunks ("+(baseSight(p.role)*16)+" blocks)"
            +"|Movement order ("+p.order.name()+"): "+signed(orderSightBonus(p.order))+" chunks"
            +"|Detection calculation: max(1, role sight + order modifier) x 1.25"
            +"|Hidden targets: Recon or Stealth cap detection at 5 chunks (80 blocks)"
            +"|Encamped observers ignore that concealment cap."
            +"|COMBAT"
            +"|Role: "+signed(role)+"|Stance ("+p.order.name()+"): "+signed(stance)
            +"|Troop composition: "+signed(troop)+" / +10 max|Allied Support: "+signed(support)
            +"|Disorganized: "+p.disorganizedStacks+" withdrawals ("+signed(-2*p.disorganizedStacks)+" rolls)"
            +"|Siege eligible: "+(p.disorganizedStacks==0)
            +"|TROOP BONUS BREAKDOWN|"+troopBreakdown(server,state,p)
            +"|Counters are matched against the opposing regiments in the current battle."
            +"|Outside combat, situational counters are not yet active.";
    }
    private static String signed(int v) {return v>=0?"+"+v:Integer.toString(v);}
    private static String rollBreakdown(MinecraftServer server, State state, Patrol p, int total) {
        int sides=(p.role==Role.STEALTH || p.role==Role.SUPPORT)?10:20;
        int role=roleModifier(p), stance=isEncamped(p)?2:0;
        int troops=troopBonus(p,opponents(server,state,p));
        int support=supportModifier(server,state,p);
        int raw=total-role-stance-troops-support-p.veterans.level
            +BattlefieldMath.PENALTY_PER_WITHDRAWAL*p.disorganizedStacks;
        return p.name+" | Roll "+total+" (1d"+sides+"="+raw
            +", role "+signed(role)+", encamped "+signed(stance)
            +", troop counters "+signed(troops)+", allied support "+signed(support)+", veteran +"+p.veterans.level
            +", Disorganized "+signed(-BattlefieldMath.PENALTY_PER_WITHDRAWAL*p.disorganizedStacks)+")";
    }
    private static int combatRoll(MinecraftServer server, State state, Patrol p) {
        int sides = (p.role == Role.STEALTH || p.role == Role.SUPPORT) ? 10 : 20;
        int result = 1 + server.overworld().random.nextInt(sides);
        result += totalModifier(server,state,p)-BattlefieldMath.PENALTY_PER_WITHDRAWAL*p.disorganizedStacks;
        return result;
    }
    private static long travelTicks(double blocks, Order order, Role role) {
        double factor = (order == Order.FORCE_MARCH ? 0.5 : order == Order.RECON ? 2.0 : 1.0) * (role == Role.RANGER ? 0.5 : 1.0);
        return Math.max(1, (long)Math.ceil(blocks / 16.0 * 200.0 * factor / COMPANY_SPEED_MULTIPLIER));
    }
    // Role and movement order are independent additive sight modifiers, in chunks.
    // Force March's old flat 6-chunk sight becomes a -6 chunk modifier to the
    // normal 12-chunk role; Recon grants +2 chunks to every role.
    private static int orderSightBonus(Order order) {
        return switch (order) {
            case RECON -> 2;
            case FORCE_MARCH -> -6;
            default -> 0;
        };
    }
    private static double effectiveSightChunks(Patrol observer) {
        return Math.max(1, baseSight(observer.role) + orderSightBonus(observer.order)) * COMPANY_DETECTION_MULTIPLIER*(observer.veterans.has("Pathfinder")?1.25:1);
    }
    private static double sight(Patrol observer, Patrol target) {
        double range = effectiveSightChunks(observer) * 16.0;
        // Stealth and Recon are target concealment effects, separate from the
        // observer's additive sight bonuses. Encamped observers pierce them.
        if ((target.order == Order.RECON || target.role == Role.STEALTH)
                && !isEncamped(observer)) range = Math.min(range, 64.0 * COMPANY_DETECTION_MULTIPLIER);
        return target.veterans.has("Pathfinder")?range*.8:range;
    }
    private static boolean spotted(Patrol observer, Patrol target) {
        return observer.dimension.equals(target.dimension)
                && Math.hypot(observer.x-target.x, observer.z-target.z) <= sight(observer,target);
    }
    private static final Map<UUID, Set<UUID>> KNOWN_CONTACTS = new HashMap<>();
    private static void notifyContacts(MinecraftServer server, State state) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            Set<UUID> visible = new HashSet<>();
            for (Patrol enemy : state.patrols) {
                if (count(enemy)==0 || !hostileTo(server,enemy,player)) continue;
                Patrol spotter = null;
                for (Patrol own : state.patrols) {
                    if (!own.owner.equals(player.getUUID()) || count(own)==0) continue;
                    if (spotted(own,enemy)) { spotter=own; break; }
                }
                if (spotter == null) continue;
                visible.add(enemy.id);
                if (!KNOWN_CONTACTS.getOrDefault(player.getUUID(),Set.of()).contains(enemy.id)) {
                    int distance = (int)Math.ceil(Math.hypot(spotter.x-enemy.x,spotter.z-enemy.z)/16.0);
                    player.sendSystemMessage(Component.literal("Enemy patrol spotted! " + spotter.name + " detected "
                        + enemy.name + " (" + count(enemy) + " troops), " + distance + " chunks away."));
                }
            }
            KNOWN_CONTACTS.put(player.getUUID(),visible);
        }
    }
    private static final long BATTLE_INTERVAL = 1200L;
    // Engagement links expire after 30 seconds without a valid target.
    // Physicalization uses 8-chunk entry / 12-chunk exit hysteresis.
    private static final Map<String, Long> BATTLE_ROLLS = new HashMap<>();
    private static final Map<String, java.util.ArrayDeque<String>> BATTLE_LOGS = new LinkedHashMap<>();
    private static final Map<String, String> BATTLE_TITLES = new HashMap<>();
    // Report-only ownership at the time of battle. Captures and casualties must not
    // recolour historical combatant names when a live roster changes.
    private static final Map<String, Map<String, String>> BATTLE_FACTIONS = new HashMap<>();
    // Timestamp metadata follows the corresponding log line, including when logs are trimmed.
    private static final Map<String, java.util.ArrayDeque<Long>> BATTLE_LOG_TICKS = new HashMap<>();
    private static long battleLogTick = 0L;

    private static final Map<String, String> MARKER_REPORTS = new HashMap<>();
    static void logNpcWarfare(String key,String title,String line){battleLog(key,title,line);}
    static void logBattlefieldNpcRound(MinecraftServer server,
            NpcKingdomManager.NpcPatrol a,NpcKingdomManager.NpcPatrol b,
            int rollA,int rollB){
        BattleZone zone=zoneOf(a);
        if(zone==null||zone!=zoneOf(b))return;
        battleLogTick=server.overworld().getGameTime();
        battleLog(zone.id,"Battlefield at "+zone.x+", "+zone.z,
            "NPC round: "+a.id+" rolled "+rollA+" vs "+b.id+" rolled "+rollB
            +"; survivors "+a.strength+" / "+b.strength);
    }

    static void registerBattleFaction(String key, String combatant, String kingdom) {
        if (key == null || combatant == null || kingdom == null
                || combatant.isBlank() || kingdom.isBlank()) return;
        BATTLE_FACTIONS.computeIfAbsent(key, ignored -> new LinkedHashMap<>())
            .putIfAbsent(combatant, kingdom);
    }
    private static void registerPlayerBattleFaction(String key, Patrol patrol) {
        // Preserve the existing player-company display-name convention.
        registerBattleFaction(key, patrol.name,
            patrol.name.replaceFirst("\\s+\\d+(?:st|nd|rd|th)$", "").trim());
    }
    static void registerBattleMarker(String label,String key){MARKER_REPORTS.put(PatrolSnapshot.markerLabel(label),key);}
    private static void battleLog(String key, String title, String line) {
        BATTLE_TITLES.put(key,title);
        var lines=BATTLE_LOGS.computeIfAbsent(key,k->new java.util.ArrayDeque<>());
        lines.addLast(line);
        var ticks=BATTLE_LOG_TICKS.computeIfAbsent(key,k->new java.util.ArrayDeque<>());
        ticks.addLast(battleLogTick);
        while(lines.size()>600){lines.removeFirst();if(!ticks.isEmpty())ticks.removeFirst();}
        while(BATTLE_LOGS.size()>80) {
            String oldest=BATTLE_LOGS.keySet().iterator().next();
            BATTLE_LOGS.remove(oldest);BATTLE_TITLES.remove(oldest);
            BATTLE_LOG_TICKS.remove(oldest);BATTLE_FACTIONS.remove(oldest);
        }
    }
    private record TimedReportLine(long tick,String line) {}
    // Snapshot each unique force once, regardless of how many pairwise engagements it has.
    // Report-only metadata: never changes rolls, casualties, movement or target selection.
    private static java.util.List<String> battleForceSummary(MinecraftServer server,
            java.util.Set<String> engagementTitles, Map<String,String> historicalOwners) {
        java.util.Set<String> names=new java.util.LinkedHashSet<>();
        for(String title:engagementTitles) {
            String[] sides=title.split(" vs ",2);
            if(sides.length==2){names.add(sides[0].trim());names.add(sides[1].trim());}
        }
        java.util.List<String> lines=new java.util.ArrayList<>();
        State st=state(server);
        for(String name:names) {
            String kingdom=name.replaceFirst("\\s+\\d+(?:st|nd|rd|th)$","").trim();
            int soldiers=-1, modifier=0, sides=20;
            for(Patrol p:st.patrols) if(p.name.equals(name)) {
                soldiers=count(p);
                modifier=totalModifier(server,st,p);
                sides=(p.role==Role.STEALTH||p.role==Role.SUPPORT)?10:20;
                break;
            }
            if(soldiers<0)for(NpcKingdomManager.Kingdom k:NpcKingdomManager.state(server).kingdoms.values()){
                for(NpcKingdomManager.NpcPatrol npc:k.patrols)
                    if(NpcKingdomManager.battleDisplayName(npc.id).equals(name)
                        &&k.name.equalsIgnoreCase(historicalOwners.getOrDefault(name,k.name))){
                        kingdom=k.name;soldiers=npc.strength;modifier=Math.min(10,soldiers)+NpcKingdomManager.npcCompanyBonus(k,npc);break;
                    }
                if(soldiers>=0)break;
                for(NpcKingdomManager.Territory t:k.territories)
                    if((t.name.equals(name)|| (t.name+" garrison").equals(name))
                        &&k.name.equalsIgnoreCase(historicalOwners.getOrDefault(name,k.name))){
                        kingdom=k.name;soldiers=t.garrisonSoldiers;modifier=Math.min(10,soldiers)+NpcKingdomManager.npcGarrisonBonus(k)+NpcKingdomManager.fortificationBonus(t);break;
                    }
                if(soldiers>=0)break;
            }
            if(soldiers<0)continue; // Historical or no-longer-existing units have no live strength.
            lines.add("@UNIT|"+kingdom+"|"+name+"|"+Math.max(0,soldiers)+"|"+sides+"|"+modifier);
        }
        return lines;
    }

    private static java.util.List<String> buildBattleReport(MinecraftServer server,String key) {
        // All battles, including one-on-one and Hold engagements, use the same
        // group report formatter. A singleton is still a Battle Group.
        if(key!=null && !key.startsWith("group:")) key="group:"+key;
        if(key!=null && key.startsWith("group:")) {
            // Use a shared 1200-tick clock anchored to the earliest logged event.
            // The timestamp is recorded when the server resolves the attack; combat itself
            // is not rescheduled or rerolled.
            java.util.Map<Integer,java.util.List<TimedReportLine>> rounds=new java.util.TreeMap<>();
            java.util.List<String> introduction=new java.util.ArrayList<>();
            java.util.List<String> keys=java.util.Arrays.asList(key.substring(6).split("\\|"));
            java.util.LinkedHashSet<String> participants=new java.util.LinkedHashSet<>();
            long startTick=Long.MAX_VALUE;
            for(String part:keys) {
                var ts=BATTLE_LOG_TICKS.get(part);
                if(ts!=null)for(Long tick:ts)if(tick!=null && tick>0)startTick=Math.min(startTick,tick);
            }
            if(startTick==Long.MAX_VALUE)startTick=0;
            for(String part:keys) {
                java.util.ArrayDeque<String> log=BATTLE_LOGS.get(part);
                if(log==null)continue;
                String title=BATTLE_TITLES.getOrDefault(part,part);
                participants.add(title);
                java.util.Iterator<Long> tickIterator=BATTLE_LOG_TICKS.getOrDefault(part,new java.util.ArrayDeque<>()).iterator();
                int fallbackRound=0;
                for(String line:log) {
                    long tick=tickIterator.hasNext()?tickIterator.next():0L;
                    if(line.startsWith("ROUND ")) {
                        try {fallbackRound=Integer.parseInt(line.substring(6).split(" ")[0]);}
                        catch(NumberFormatException ignored) {fallbackRound=0;}
                        continue;
                    }
                    if(line.contains(" | Roll ") || line.contains(" | Remaining:")
                            || line.contains(" | Casualty:") || line.contains(" | Draw")
                            || line.startsWith("Remaining:") || line.startsWith("Casualty:")
                            || line.startsWith("Draw") || line.contains(" | Draw |")) {
                        int round=tick>0 && startTick>0
                            ?(int)Math.max(1,(tick-startTick)/BATTLE_INTERVAL+1)
                            :Math.max(1,fallbackRound);
                        rounds.computeIfAbsent(round,r->new java.util.ArrayList<>())
                            .add(new TimedReportLine(tick,title+" | "+line));
                    } else if(fallbackRound==0) {
                        introduction.add(title+" | "+line);
                    }
                }
            }
            java.util.List<String> combined=new java.util.ArrayList<>();
            combined.add("Participants / engagements: "+participants.size());
            combined.addAll(participants);
            // Exact names and faction colours are metadata, never visible report prose.
            Map<String,String> historicalOwners=new LinkedHashMap<>();
            for (String part : keys) {
                Map<String,String> factions = BATTLE_FACTIONS.get(part);
                if (factions == null) continue;
                for (var entry : factions.entrySet()) {
                    historicalOwners.putIfAbsent(entry.getKey(),entry.getValue());
                    combined.add("@FACTION|" + entry.getValue() + "|" + entry.getKey());
                }
            }
            // A captured holding belongs to its new owner in live state; do not
            // misattribute its current garrison to the old side of this battle.
            combined.addAll(battleForceSummary(server,participants,historicalOwners));
            combined.addAll(introduction);
            for(var entry:rounds.entrySet()) {
                combined.add("ROUND "+entry.getKey()+" ("+(entry.getKey()-1)+":00 - "+entry.getKey()+":00)");
                entry.getValue().sort(java.util.Comparator.comparingLong(TimedReportLine::tick));
                for(var event:entry.getValue())combined.add(event.line());
            }
            if(combined.size()>300) {
                java.util.List<String> header=new java.util.ArrayList<>();
                java.util.List<String> history=new java.util.ArrayList<>();
                for(String line:combined) {
                    if(line.startsWith("@UNIT|") || line.startsWith("@FACTION|")
                            || line.startsWith("Participants / engagements:")
                            || (line.contains(" vs ") && !line.contains(" | "))) header.add(line);
                    else history.add(line);
                }
                int capacity=Math.max(0,300-header.size());
                java.util.List<String> limited=new java.util.ArrayList<>(header);
                limited.addAll(history.subList(Math.max(0,history.size()-capacity),history.size()));
                combined=limited;
            }
            return combined.isEmpty()?java.util.List.of("No combat history available yet."):combined;
        }
        return java.util.List.of("No combat history available yet.");
    }
    // Server-authoritative moving Battlefields. The inner border admits reinforcements;
    // the 12-chunk departure border only applies to regiments already involved.
    private static void sendBattleReport(ServerPlayer player,String marker) {
        java.util.List<String> lines=buildBattleReport(player.server,MARKER_REPORTS.get(marker));
        PacketDistributor.sendToPlayer(player,new BattleReportPayload(marker,lines));
    }
    private static final double BATTLE_ZONE_RADIUS = BattlefieldMath.ENTRY_RADIUS;
    private static final Map<String, BattleZone> BATTLE_ZONES = new LinkedHashMap<>();
    private static MinecraftServer battleServer;
    private static long lastBattleRefresh=Long.MIN_VALUE;
    private static final class BattleZone {
        final String id, dimension;
        int x,z;
        double smoothX,smoothZ;
        final Set<UUID> members=new LinkedHashSet<>();
        final Set<String> npcMembers=new LinkedHashSet<>();
        // Track the actual initial fighting strength even after subsequent losses.
        final Set<String> countedNpcMembers=new HashSet<>();
        final Map<String,Integer> startingKingdomStrength=new HashMap<>();
        BattleZone(String dimension,int x,int z){this(dimension,x,z,UUID.randomUUID().toString());}
        BattleZone(String dimension,int x,int z,String id){
            this.dimension=dimension;this.x=x;this.z=z;this.smoothX=x;this.smoothZ=z;this.id=id;
        }
        boolean contains(Patrol p){return dimension.equals(p.dimension)
            &&BattlefieldMath.inside(x,z,p.x,p.z,BattlefieldMath.ENTRY_RADIUS);}
        boolean contains(NpcKingdomManager.NpcPatrol p){return dimension.equals(p.dimension)
            &&BattlefieldMath.inside(x,z,p.x,p.z,BattlefieldMath.ENTRY_RADIUS);}
        boolean departure(int px,int pz){return !BattlefieldMath.inside(x,z,px,pz,BattlefieldMath.DEPARTURE_RADIUS);}
    }
    private static BattleZone zoneOf(Patrol p){
        for(BattleZone z:BATTLE_ZONES.values())if(z.members.contains(p.id))return z;
        return null;
    }
    private static BattleZone zoneOf(NpcKingdomManager.NpcPatrol p){
        for(BattleZone z:BATTLE_ZONES.values())if(z.npcMembers.contains(p.id))return z;
        return null;
    }
    static boolean sameBattlefield(MinecraftServer server,NpcKingdomManager.NpcPatrol a,
            NpcKingdomManager.NpcPatrol b){
        refreshBattlefields(server,state(server));
        BattleZone z=zoneOf(a);return z!=null&&z==zoneOf(b);
    }
    static boolean sameBattlefield(MinecraftServer server,Patrol a,NpcKingdomManager.NpcPatrol b){
        refreshBattlefields(server,state(server));
        BattleZone z=zoneOf(a);return z!=null&&z==zoneOf(b);
    }
    static int physicalDisorganization(MinecraftServer server,net.minecraft.world.entity.Entity attacker){
        var tag=attacker.getPersistentData();
        if(tag.hasUUID(ENTITY_PATROL)){
            UUID id=tag.getUUID(ENTITY_PATROL);
            for(Patrol p:state(server).patrols)if(p.id.equals(id))return p.disorganizedStacks;
        }
        String npcId=tag.getString("BannerClaimNpcPatrol");
        if(!npcId.isBlank())for(var k:NpcKingdomManager.state(server).kingdoms.values())
            for(var p:k.patrols)if(p.id.equals(npcId))return p.disorganizedStacks;
        return 0;
    }
    /** Siege eligibility for player-led regiments; no army present preserves
     * independent red-banner sieges for existing saved worlds. */
    static boolean hasOrganizedSiegeRegiment(MinecraftServer server,UUID owner,
            String dimension,int x,int z){
        boolean disorganizedNearby=false;
        for(Patrol p:state(server).patrols)if(p.owner.equals(owner)&&count(p)>0
            &&dimension.equals(p.dimension)
            &&BattlefieldMath.inside(x,z,p.x,p.z,BattlefieldMath.ENTRY_RADIUS)){
            if(p.disorganizedStacks==0)return true;
            disorganizedNearby=true;
        }
        return !disorganizedNearby;
    }
    static boolean inBattlefield(MinecraftServer server,NpcKingdomManager.NpcPatrol p){
        refreshBattlefields(server,state(server));return zoneOf(p)!=null;
    }
    private static boolean insideAnyBattleZone(Patrol p){
        for(BattleZone z:BATTLE_ZONES.values())if(z.contains(p))return true;
        return false;
    }
    private static boolean insideAnyBattleZone(NpcKingdomManager.NpcPatrol p){
        for(BattleZone z:BATTLE_ZONES.values())if(z.contains(p))return true;
        return false;
    }
    private static boolean zoneHostile(MinecraftServer server,BattleZone z,
            Map<UUID,Patrol> player,Map<String,NpcKingdomManager.NpcPatrol> npc,
            Map<String,UUID> npcOwners){
        List<UUID> sides=new ArrayList<>();
        for(UUID id:z.members){Patrol p=player.get(id);if(p!=null)sides.add(p.owner);}
        for(String id:z.npcMembers){if(npc.containsKey(id))sides.add(npcOwners.get(id));}
        for(int i=0;i<sides.size();i++)for(int j=i+1;j<sides.size();j++)
            if(DiplomacyManager.hostileOwners(server,sides.get(i),sides.get(j)))return true;
        return false;
    }
    private static boolean zoneWelcomes(MinecraftServer server,BattleZone z,UUID owner,
            Map<UUID,Patrol> players,Map<String,NpcKingdomManager.NpcPatrol> npcs,
            Map<String,UUID> npcOwners){
        for(UUID id:z.members){Patrol p=players.get(id);if(p!=null &&
            (DiplomacyManager.hostileOwners(server,owner,p.owner)
             ||DiplomacyManager.alliedOwners(server,owner,p.owner)))return true;}
        for(String id:z.npcMembers){UUID other=npcOwners.get(id);if(other!=null &&
            (DiplomacyManager.hostileOwners(server,owner,other)
             ||DiplomacyManager.alliedOwners(server,owner,other)))return true;}
        return false;
    }
    private static double[] sideStrength(MinecraftServer server,BattleZone z,UUID owner,
            Map<UUID,Patrol> players,Map<String,NpcKingdomManager.NpcPatrol> npcs,
            Map<String,UUID> npcOwners){
        double own=0,enemy=0;
        for(UUID id:z.members){Patrol p=players.get(id);if(p==null)continue;
            if(DiplomacyManager.hostileOwners(server,owner,p.owner))enemy+=playerCombatStrength(p);
            else if(DiplomacyManager.alliedOwners(server,owner,p.owner))own+=playerCombatStrength(p);
        }
        for(String id:z.npcMembers){NpcKingdomManager.NpcPatrol p=npcs.get(id);if(p==null)continue;
            UUID other=npcOwners.get(id);
            if(DiplomacyManager.hostileOwners(server,owner,other))enemy+=npcCombatStrength(p);
            else if(DiplomacyManager.alliedOwners(server,owner,other))own+=npcCombatStrength(p);
        }
        return new double[]{own,enemy};
    }
    private static double playerCombatStrength(Patrol p){
        return Math.max(1,count(p))*(1.0+Math.min(10,p.veterans.level)*.05);
    }
    private static double npcCombatStrength(NpcKingdomManager.NpcPatrol p){
        return Math.max(1,p.strength)*(1.0+Math.min(10,p.veterans.level)*.05);
    }
    private static void addDisorganization(MinecraftServer server,Patrol p,double enemies,double friends){
        p.disorganizedStacks++;
        p.disorganizationWork+=BattlefieldMath.recoveryTicks(enemies,friends);
        p.recoveryLastTick=server.overworld().getGameTime();
        state(server).setDirty();
    }
    private static void addDisorganization(MinecraftServer server,NpcKingdomManager.NpcPatrol p,
            double enemies,double friends){
        p.disorganizedStacks++;
        p.disorganizationWork+=BattlefieldMath.recoveryTicks(enemies,friends);
        p.recoveryLastTick=server.overworld().getGameTime();
        p.battlefieldRetreating=false;
        // The battlefield-specific route is complete; let existing campaign
        // muster logic choose a nearby organized army or a safe holding.
        p.order="REORG_PENDING";
        NpcKingdomManager.state(server).setDirty();
    }
    /** A deliberate march OUT of the central fight cannot drag the boundary
     * in the direction of the bypass, otherwise departure becomes impossible. */
    private static boolean playerLeavingBattlefield(Patrol p,BattleZone z){
        if(!p.marching)return false;
        double dx=p.x-z.x,dz=p.z-z.z;
        if(dx*dx+dz*dz<=BattlefieldMath.ENTRY_RADIUS*BattlefieldMath.ENTRY_RADIUS)return false;
        double tx=p.targetX-p.x,tz=p.targetZ-p.z;
        return dx*tx+dz*tz>0 && !BattlefieldMath.inside(z.x,z.z,p.targetX,p.targetZ,
            BattlefieldMath.DEPARTURE_RADIUS);
    }
    /** Called from player ticking, NPC movement, and map snapshots. At most one
     * membership/center update per 40 game ticks, regardless of call frequency. */
    private static void refreshBattlefields(MinecraftServer server,State state){
        if(battleServer!=server){BATTLE_ZONES.clear();battleServer=server;
            lastBattleRefresh=Long.MIN_VALUE;
            for(BattleZone zone:state.savedZones)BATTLE_ZONES.put(zone.id,zone);
        }
        long now=NpcKingdomManager.simulationNow(server);
        if(lastBattleRefresh!=Long.MIN_VALUE && now>=lastBattleRefresh && now-lastBattleRefresh<40)return;
        lastBattleRefresh=now;
        Map<UUID,Patrol> players=new LinkedHashMap<>();
        for(Patrol p:state.patrols)if(count(p)>0 && !p.dimension.isBlank()){
            position(server,p);players.put(p.id,p);
        }
        Map<String,NpcKingdomManager.NpcPatrol> npcs=new LinkedHashMap<>();
        Map<String,UUID> npcOwners=new HashMap<>();
        for(NpcKingdomManager.Kingdom k:NpcKingdomManager.state(server).kingdoms.values())
            for(NpcKingdomManager.NpcPatrol p:k.patrols)if(p.strength>0){
                npcs.put(p.id,p);npcOwners.put(p.id,ClaimEvents.npcOwnerId(k.name));
            }
        // Existing engagements move with ACTIVE fighters. A declared retreat
        // does not pull the Battlefield along with the withdrawing army.
        for(BattleZone z:BATTLE_ZONES.values()){
            z.members.removeIf(id->!players.containsKey(id));
            z.npcMembers.removeIf(id->!npcs.containsKey(id));
            double xx=0,zz=0;int n=0;
            for(UUID id:z.members){Patrol p=players.get(id);
                if(p!=null&&!playerLeavingBattlefield(p,z)){xx+=p.x;zz+=p.z;n++;}}
            for(String id:z.npcMembers){NpcKingdomManager.NpcPatrol p=npcs.get(id);
                if(p!=null&&!p.battlefieldRetreating){xx+=p.x;zz+=p.z;n++;}}
            if(n>0){
                z.smoothX=BattlefieldMath.ease(z.smoothX,xx/n,BattlefieldMath.MAX_CENTER_STEP);
                z.smoothZ=BattlefieldMath.ease(z.smoothZ,zz/n,BattlefieldMath.MAX_CENTER_STEP);
                z.x=(int)Math.round(z.smoothX);z.z=(int)Math.round(z.smoothZ);
            }
            // Exit threshold is based on the MOVING current center. Penalize
            // only while an unresolved opposing force is still participating.
            for(UUID id:new ArrayList<>(z.members)){
                Patrol p=players.get(id);if(p==null||!z.departure(p.x,p.z))continue;
                double[] sides=sideStrength(server,z,p.owner,players,npcs,npcOwners);
                if(sides[1]>0)addDisorganization(server,p,sides[1],sides[0]);
                z.members.remove(id);
            }
            for(String id:new ArrayList<>(z.npcMembers)){
                NpcKingdomManager.NpcPatrol p=npcs.get(id);if(p==null||!z.departure(p.x,p.z))continue;
                double[] sides=sideStrength(server,z,npcOwners.get(id),players,npcs,npcOwners);
                if(sides[1]>0)addDisorganization(server,p,sides[1],sides[0]);
                p.battlefieldRetreating=false;
                z.npcMembers.remove(id);
            }
        }
        for(BattleZone zone:new ArrayList<>(BATTLE_ZONES.values()))
            if(!zoneHostile(server,zone,players,npcs,npcOwners)){
                battleLogTick=now;
                battleLog(zone.id,"Battlefield at "+zone.x+", "+zone.z,
                    "Battlefield resolved: no opposing forces remain in the engagement.");
                BATTLE_ZONES.remove(zone.id);
            }
        // Anyone entering the inner 8-chunk boundary can reinforce either side;
        // they do not need an explicit order targeting the Battlefield center.
        for(BattleZone z:BATTLE_ZONES.values()){
            for(Patrol p:players.values())if(zoneOf(p)==null && z.contains(p)
                &&zoneWelcomes(server,z,p.owner,players,npcs,npcOwners))z.members.add(p.id);
            for(NpcKingdomManager.NpcPatrol p:npcs.values())if(zoneOf(p)==null && z.contains(p)
                &&zoneWelcomes(server,z,npcOwners.get(p.id),players,npcs,npcOwners))z.npcMembers.add(p.id);
        }
        // Create a new battlefield ONLY when hostile regiments make contact.
        // Existing members cannot seed a duplicate encounter elsewhere.
        List<String> ids=new ArrayList<>();
        for(Patrol p:players.values())if(zoneOf(p)==null)ids.add("p:"+p.id);
        for(NpcKingdomManager.NpcPatrol p:npcs.values())if(zoneOf(p)==null)ids.add("n:"+p.id);
        for(int i=0;i<ids.size();i++){
            String first=ids.get(i);
            Patrol pa=first.startsWith("p:")?players.get(UUID.fromString(first.substring(2))):null;
            NpcKingdomManager.NpcPatrol na=pa==null?npcs.get(first.substring(2)):null;
            if(pa!=null&&zoneOf(pa)!=null || na!=null&&zoneOf(na)!=null)continue;
            String dim=pa!=null?pa.dimension:na.dimension;
            int ax=pa!=null?pa.x:na.x,az=pa!=null?pa.z:na.z;
            UUID owner=pa!=null?pa.owner:npcOwners.get(na.id);
            for(int j=i+1;j<ids.size();j++){
                String second=ids.get(j);
                Patrol pb=second.startsWith("p:")?players.get(UUID.fromString(second.substring(2))):null;
                NpcKingdomManager.NpcPatrol nb=pb==null?npcs.get(second.substring(2)):null;
                if(pb!=null&&zoneOf(pb)!=null || nb!=null&&zoneOf(nb)!=null)continue;
                String otherDim=pb!=null?pb.dimension:nb.dimension;
                int bx=pb!=null?pb.x:nb.x,bz=pb!=null?pb.z:nb.z;
                UUID otherOwner=pb!=null?pb.owner:npcOwners.get(nb.id);
                if(!dim.equals(otherDim)||!DiplomacyManager.hostileOwners(server,owner,otherOwner)
                    ||!BattlefieldMath.inside(ax,az,bx,bz,BattlefieldMath.ENTRY_RADIUS))continue;
                // Player stealth/detection rules remain authoritative for
                // player-only initial contact; NPCs use their 8-chunk ZOC.
                if(pa!=null&&pb!=null&&!canEngage(server,state,pa,pb))continue;
                BattleZone zone=new BattleZone(dim,(ax+bx)/2,(az+bz)/2);
                if(pa!=null)zone.members.add(pa.id);else zone.npcMembers.add(na.id);
                if(pb!=null)zone.members.add(pb.id);else zone.npcMembers.add(nb.id);
                BATTLE_ZONES.put(zone.id,zone);
                battleLogTick=now;
                battleLog(zone.id,"Battlefield at "+zone.x+", "+zone.z,
                    "Hostile forces entered contact; 8-chunk boundary, 12-chunk withdrawal.");
                break;
            }
        }
        // Capture baseline strength only ONCE per arriving NPC company.
        for(BattleZone z:BATTLE_ZONES.values())for(String id:z.npcMembers){
            NpcKingdomManager.NpcPatrol p=npcs.get(id);if(p==null||!z.countedNpcMembers.add(id))continue;
            String owner=npcOwners.get(id).toString();
            z.startingKingdomStrength.merge(owner,p.strength,Integer::sum);
        }
        state.savedZones.clear();state.savedZones.addAll(BATTLE_ZONES.values());state.setDirty();
    }
    private static List<List<Patrol>> battleGroups(MinecraftServer server,State state){
        refreshBattlefields(server,state);
        List<List<Patrol>> result=new ArrayList<>();
        for(BattleZone z:BATTLE_ZONES.values()){
            List<Patrol> group=new ArrayList<>();
            for(Patrol p:state.patrols)if(z.members.contains(p.id)&&count(p)>0)group.add(p);
            if(!group.isEmpty())result.add(group);
        }
        return result;
    }
    /** NPC morale is assessed at the Battlefield/kingdom level, not by individual
     * physical troop fallback AI. This runs with the existing 60-second rounds. */
    /** Drives the same server-authoritative Battlefield graph during fast-forward
     * using virtual military ticks, not the number of real ticks it took to run. */
    static void refreshBattlefieldsForSimulation(MinecraftServer server){
        refreshBattlefields(server,state(server));
    }
    static void assessBattlefieldMorale(MinecraftServer server){
        refreshBattlefields(server,state(server));
        var kingdomState=NpcKingdomManager.state(server);
        Map<String,NpcKingdomManager.NpcPatrol> npcs=new HashMap<>();
        Map<String,NpcKingdomManager.Kingdom> owners=new HashMap<>();
        for(var kingdom:kingdomState.kingdoms.values())for(var p:kingdom.patrols){
            npcs.put(p.id,p);owners.put(p.id,kingdom);
        }
        Map<UUID,Patrol> players=new HashMap<>();
        for(Patrol p:state(server).patrols)players.put(p.id,p);
        for(BattleZone z:BATTLE_ZONES.values()){
            Map<NpcKingdomManager.Kingdom,List<NpcKingdomManager.NpcPatrol>> sides=new LinkedHashMap<>();
            for(String id:z.npcMembers){
                var p=npcs.get(id);var owner=owners.get(id);
                if(p!=null&&owner!=null&&p.strength>0&&!p.battlefieldRetreating)
                    sides.computeIfAbsent(owner,ignored->new ArrayList<>()).add(p);
            }
            for(var entry:sides.entrySet()){
                var kingdom=entry.getKey();var forces=entry.getValue();
                UUID owner=ClaimEvents.npcOwnerId(kingdom.name);
                int remaining=forces.stream().mapToInt(p->p.strength).sum();
                int starting=z.startingKingdomStrength.getOrDefault(owner.toString(),remaining);
                int enemies=0;
                for(String id:z.npcMembers){var p=npcs.get(id);var opponent=owners.get(id);
                    if(p!=null&&opponent!=null&&DiplomacyManager.hostileOwners(server,owner,
                        ClaimEvents.npcOwnerId(opponent.name)))enemies+=p.strength;
                }
                for(UUID id:z.members){Patrol p=players.get(id);
                    if(p!=null&&DiplomacyManager.hostileOwners(server,owner,p.owner))enemies+=count(p);
                }
                if(!BattlefieldMath.shouldWithdraw(starting,remaining,enemies,1.0))continue;
                NpcKingdomManager.withdrawBattlefieldForce(server,kingdom,forces,z.x,z.z);
            }
        }
    }
    /** Map tooltip explains why an engagement may persist beyond its entry ring. */
    private static String battlefieldDescription(BattleZone z){
        return "Moving Battlefield at "+z.x+", "+z.z
            +"\nInner pale circle: 8-chunk entry boundary"
            +"\nOuter amber dashed circle: 12-chunk withdrawal boundary"
            +"\nHostile regiments still inside the outer boundary remain in the battle."
            +"\nPlayer regiments: "+z.members.size()+"; NPC regiments: "+z.npcMembers.size();
    }
    private static List<Patrol> groupOf(List<List<Patrol>> groups, Patrol p) {
        for(List<Patrol> group:groups) if(group.contains(p)) return group;
        return null;
    }
    private static String groupKey(List<Patrol> group) {
        for(Patrol p:group) { BattleZone zone=zoneOf(p); if(zone!=null)return zone.id; }
        List<String> ids=new ArrayList<>();for(Patrol p:group)ids.add(p.id.toString());
        Collections.sort(ids);return String.join(":",ids);
    }
    private static void announce(MinecraftServer server, String message) {
        server.getPlayerList().broadcastSystemMessage(Component.literal(message), false);
    }
    private static void disbandDefeated(MinecraftServer server, State s, Patrol loser, Patrol victor) {
        if (!s.patrols.contains(loser)) return;
        if(victor!=null)rewardVictory(server,s,victor);
        if (loser.deployed) virtualize(server, loser);
        s.patrols.remove(loser);s.setDirty();
        // Combat history is available from the map; routine casualties do not flood chat.
    }
    private static void rewardVictory(MinecraftServer server,State state,Patrol victor){
        if(victor.adminTest)return;
        List<Patrol> winners=new ArrayList<>();
        for(Patrol p:state.patrols)if(!p.adminTest&&count(p)>0&&p.dimension.equals(victor.dimension)
            &&friendly(server,p,victor)&&Math.hypot(p.x-victor.x,p.z-victor.z)<=128)winners.add(p);
        if(winners.isEmpty())return;
        int share=RegimentVeterancy.POINTS_PER_LEVEL/winners.size();
        for(Patrol p:winners){
            if(p.veterans.has("Field Surgeon")&&!p.veterans.fallenStack.isEmpty()){
                for(int i=0;i<p.troops.size();i++)if(p.troops.get(i).isEmpty()){
                    p.troops.set(i,ItemStack.parseOptional(server.registryAccess(),p.veterans.fallenStack));break;
                }
            }
            p.veterans.fallenStack=new CompoundTag();
            int slot=-1;for(int i=0;i<p.troops.size();i++)if(!p.troops.get(i).isEmpty()){slot=i;break;}
            int experienceBonus=ClaimEvents.infrastructureEffectAt(server,p.dimension,p.originX,p.originZ,"heroExperience");
            boolean emerged=p.veterans.awardShared(RegimentVeterancy.POINTS_PER_LEVEL*
                (100+experienceBonus)/100,winners.size(),server.overworld().random,slot,"player");
            if(p.veterans.has("Pursuer"))p.veterans.pursuitUntil=server.overworld().getGameTime()+6000;
            String realm=DiplomacyManager.displayName(server,DiplomacyManager.socialIdentity(server,p.owner));
            if(emerged)WorldChronicle.publish(server,"Military",realm,"",p.dimension,p.x,p.z,
                "A hero emerges in "+realm,p.veterans.heroName+" has distinguished themselves in "+p.name+".",
                p.veterans.heroName+" is known as a "+p.veterans.heroTrait+" after victory in battle.",2);
            else if(p.veterans.heroAlive())WorldChronicle.publish(server,"Military",realm,"",p.dimension,p.x,p.z,
                p.veterans.heroName+" wins a battle",p.veterans.heroName+" has returned victorious with "+p.name+".",
                "The regiment fought and defeated an enemy regiment.",1);
            var dim=ResourceLocation.tryParse(p.dimension);
            ServerLevel level=dim==null?null:server.getLevel(ResourceKey.create(Registries.DIMENSION,dim));
            if(level!=null)for(var entry:p.active.entrySet()){
                Entity unit=level.getEntity(entry.getValue());if(unit!=null)p.veterans.apply(unit,entry.getKey());
            }
        }
        state.setDirty();
    }
    static void physicalVictory(MinecraftServer server,Entity killer,UUID defeatedOwner){
        if(killer==null)return;
        var tag=killer.getPersistentData();
        if(tag.hasUUID(ENTITY_PATROL))for(Patrol p:state(server).patrols)
            if(p.id.equals(tag.getUUID(ENTITY_PATROL))&&count(p)>0&&DiplomacyManager.hostileOwners(server,p.owner,defeatedOwner)){
                KingdomDistinctions.record(server,DiplomacyManager.kingdomForOwner(server,p.owner),"BATTLE_WIN");
                rewardVictory(server,state(server),p);return;
            }
        String npcId=tag.getString("BannerClaimNpcPatrol");
        if(!npcId.isEmpty())for(var k:NpcKingdomManager.state(server).kingdoms.values())for(var p:k.patrols)
            if(p.id.equals(npcId)&&p.strength>0&&DiplomacyManager.hostileOwners(server,ClaimEvents.npcOwnerId(k.name),defeatedOwner)){
                NpcKingdomManager.rewardVictory(server,k,p);return;
            }
    }
    private static int traitRoll(MinecraftServer server,State state,Patrol p,String key){
        int friends=1,enemies=0;
        for(Patrol other:state.patrols)if(other!=p&&count(other)>0&&p.dimension.equals(other.dimension)&&Math.hypot(p.x-other.x,p.z-other.z)<=128){
            if(friendly(server,p,other))friends++;
            else if(DiplomacyManager.hostileOwners(server,p.owner,other.owner))enemies++;
        }
        for(var k:NpcKingdomManager.state(server).kingdoms.values())if(DiplomacyManager.hostileOwners(server,p.owner,ClaimEvents.npcOwnerId(k.name)))
            for(var other:k.patrols)if(other.strength>0&&p.dimension.equals(other.dimension)&&Math.hypot(p.x-other.x,p.z-other.z)<=128)enemies++;
        ServerPlayer owner=server.getPlayerList().getPlayer(p.owner);
        boolean home=ClaimEvents.isFriendlyRegimentTerritory(server,p.owner,p.dimension,p.x,p.z);
        int result=p.veterans.rollBonus(key,enemies,friends,home);
        for(Patrol ally:state.patrols)if(ally!=p&&count(ally)>0&&friendly(server,p,ally)&&p.dimension.equals(ally.dimension)&&Math.hypot(p.x-ally.x,p.z-ally.z)<=128){
            int rally=ally.veterans.rally(key);if(rally>0){result+=rally;break;}
        }
        return result;
    }
    static int hostileCompanyCount(MinecraftServer server,UUID owner,String dimension,int x,int z){
        int result=0;
        for(Patrol p:state(server).patrols)if(count(p)>0&&dimension.equals(p.dimension)
            &&DiplomacyManager.hostileOwners(server,owner,p.owner)&&Math.hypot(x-p.x,z-p.z)<=128)result++;
        return result;
    }
    private static void processBattles(MinecraftServer server, State s, long now) {
        battleLogTick=now;
        Set<String> current=new HashSet<>();
        for(List<Patrol> group:battleGroups(server,s)) {
            if(group.size()<2)continue;
            String key=groupKey(group);current.add(key);
            for (Patrol p : group) registerPlayerBattleFaction(key, p);
            if(!BATTLE_ROLLS.containsKey(key)) {
                BATTLE_ROLLS.put(key,now);
                battleLog(key,"Patrol battle near "+group.get(0).x+", "+group.get(0).z,
                    "Engagement started: "+group.size()+" regiments.");
            }
            for(Patrol p:group)pauseForCombat(server,p);
            // Virtual rounds remain independent within the same Battlefield.
            // A physical engagement suppresses only its own pairs.
            if(now-BATTLE_ROLLS.get(key)<BATTLE_INTERVAL)continue;
            BATTLE_ROLLS.put(key,now);
            long roundNumber=BATTLE_LOGS.getOrDefault(key,new java.util.ArrayDeque<>()).stream()
                .filter(line->line.startsWith("ROUND ")).count()+1;
            battleLog(key,"Battle", "ROUND "+roundNumber+" | "+group.size()+" regiments engaged");
            // Resolve every hostile pair once per round. A defender facing several
            // attackers gets a separate defensive roll against each one.
            for(int i=0;i<group.size();i++)for(int j=i+1;j<group.size();j++) {
                Patrol attacker=group.get(i),defender=group.get(j);
                if(!s.patrols.contains(attacker)||!s.patrols.contains(defender)
                        ||count(attacker)==0||count(defender)==0
                        ||!DiplomacyManager.hostileOwners(server,attacker.owner,defender.owner))continue;
                if(attacker.deployed||defender.deployed
                    ||!ENGAGEMENTS.linked("p:"+attacker.id,"p:"+defender.id,now))continue;
                double limit=Math.min(128.0,Math.max(engagementChunks(attacker),engagementChunks(defender))*16.0);
                if(Math.hypot(attacker.x-defender.x,attacker.z-defender.z)>limit)continue;
                int attackRoll=combatRoll(server,s,attacker);
                int defenseRoll=combatRoll(server,s,defender);
                attackRoll+=traitRoll(server,s,attacker,key);defenseRoll+=traitRoll(server,s,defender,key);
                battleLog(key,attacker.name+" vs "+defender.name,
                    rollBreakdown(server,s,attacker,attackRoll));
                battleLog(key,attacker.name+" vs "+defender.name,
                    rollBreakdown(server,s,defender,defenseRoll));
                if(attackRoll==defenseRoll){
                    battleLog(key,attacker.name+" vs "+defender.name,
                        "Draw | Remaining: "+attacker.name+" "+count(attacker)+"; "+defender.name+" "+count(defender));
                    continue;
                }
                Patrol loser=attackRoll<defenseRoll?attacker:defender;
                Patrol victor=loser==attacker?defender:attacker;
                if(loser.veterans.preventVirtualCasualty(key,count(loser))){s.setDirty();continue;}
                List<Integer> slots=new ArrayList<>();
                for(int slot=0;slot<loser.troops.size();slot++)if(!loser.troops.get(slot).isEmpty())slots.add(slot);
                if(slots.isEmpty())continue;
                int casualtySlot=slots.get(server.overworld().random.nextInt(slots.size()));
                if(casualtySlot!=loser.veterans.heroSlot)loser.veterans.fallenStack=(CompoundTag)loser.troops.get(casualtySlot).save(server.registryAccess());
                heroCasualty(server,loser,casualtySlot);
                loser.veterans.lostSlot(casualtySlot,false);loser.troops.set(casualtySlot,ItemStack.EMPTY);
                if(victor==defender&&count(loser)>0&&victor.veterans.counterLoss(key)>0){
                    for(int extra=0;extra<loser.troops.size();extra++)if(!loser.troops.get(extra).isEmpty()){
                        if(!loser.veterans.preventVirtualCasualty(key,count(loser))){heroCasualty(server,loser,extra);loser.veterans.lostSlot(extra,false);loser.troops.set(extra,ItemStack.EMPTY);}break;
                    }
                }
                battleLog(key,attacker.name+" vs "+defender.name,
                    "Casualty: "+loser.name+" | Remaining: "+attacker.name+" "+count(attacker)
                    +"; "+defender.name+" "+count(defender));
                s.setDirty();if(count(loser)==0)disbandDefeated(server,s,loser,victor);
            }
        }
        BATTLE_ROLLS.keySet().retainAll(current);
    }

    // One roll per minute per hostile virtual NPC/player encounter; admin toggle defaults ON.
    private static final Map<String,Long> NPC_BATTLE_ROLLS=new HashMap<>();
    private static void processNpcSkirmishes(MinecraftServer server,State s,long now){
        if(!NpcKingdomManager.skirmishesEnabled(server)){NPC_BATTLE_ROLLS.clear();return;}
        Set<String> current=new HashSet<>();
        for(Patrol playerPatrol:new ArrayList<>(s.patrols)){
            if(playerPatrol.deployed||count(playerPatrol)==0||playerPatrol.dimension.isBlank())continue;
            position(server,playerPatrol);
            for(NpcKingdomManager.NpcPatrol npc:NpcKingdomManager.nearbyEnemyPatrols(server,playerPatrol.dimension,playerPatrol.x,playerPatrol.z,128)){
                // NPC patrol IDs are prefixed by their kingdom name; use the
                // persistent kingdom owner, not an arbitrary foreign-patrol rule.
                NpcKingdomManager.Kingdom npcKingdom=null;
                for(var candidate:NpcKingdomManager.state(server).kingdoms.values())
                    if(candidate.patrols.contains(npc)){npcKingdom=candidate;break;}
                if(npc.deployed)continue; // never roll virtual damage against physical troops
                if(npcKingdom==null || !DiplomacyManager.hostileOwners(server,playerPatrol.owner,ClaimEvents.npcOwnerId(npcKingdom.name))
                    ||!sameBattlefield(server,playerPatrol,npc))continue;
                double distance=Math.hypot(playerPatrol.x-npc.x,playerPatrol.z-npc.z);
                if(distance>effectiveSightChunks(playerPatrol)*16.0)continue;
                String key=playerPatrol.id+"/"+npc.id;
                registerPlayerBattleFaction(key, playerPatrol);
                registerBattleFaction(key, NpcKingdomManager.battleDisplayName(npc.id), npcKingdom.name);
                current.add(key);
                Long previous=NPC_BATTLE_ROLLS.putIfAbsent(key,now);
                if(previous==null){battleLog(key,playerPatrol.name+" vs "+NpcKingdomManager.battleDisplayName(npc.id),
                    "Engagement started. "+count(playerPatrol)+" vs "+npc.strength+" troops.");continue;}
                if(now-previous<1200L)continue;
                NPC_BATTLE_ROLLS.put(key,now);
                // Reuse the existing player's composition-aware combat roll.
                int friendlyRoll=combatRoll(server,s,playerPatrol)+traitRoll(server,s,playerPatrol,key);
                int npcBonus=NpcKingdomManager.npcCompanyBonus(npcKingdom,npc);
                int npcRoll=1+server.overworld().random.nextInt(20)+Math.min(10,npc.roster.size())+npcBonus
                    +NpcKingdomManager.playerEncounterBonus(server,npcKingdom,npc,key)
                    -BattlefieldMath.PENALTY_PER_WITHDRAWAL*npc.disorganizedStacks;
                battleLog(key,playerPatrol.name+" vs "+NpcKingdomManager.battleDisplayName(npc.id),
                    rollBreakdown(server,s,playerPatrol,friendlyRoll));
                battleLog(key,playerPatrol.name+" vs "+NpcKingdomManager.battleDisplayName(npc.id),
                    NpcKingdomManager.battleDisplayName(npc.id)+" | Roll "+npcRoll
                    +" (1d20="+(npcRoll-Math.min(10,npc.roster.size())-npcBonus)
                    +", roster +"+Math.min(10,npc.roster.size())+", identity "+npcBonus+")");
                if(friendlyRoll==npcRoll){
                    battleLog(key,playerPatrol.name+" vs "+NpcKingdomManager.battleDisplayName(npc.id),
                        "Draw | Remaining: "+playerPatrol.name+" "+count(playerPatrol)+"; "+NpcKingdomManager.battleDisplayName(npc.id)+" "+npc.strength);
                    continue;
                }
                if(friendlyRoll>npcRoll){
                    NpcKingdomManager.casualty(server,npcKingdom,npc);
                    if(npc.strength<=0)rewardVictory(server,s,playerPatrol);
                    if(npc.strength<=0)
                        DiplomacyManager.recordHostileAction(server,playerPatrol.owner,
                            "npc:"+npcKingdom.name.toLowerCase(java.util.Locale.ROOT),
                            DiplomacyManager.companyLossPenalty(npcKingdom,npc.dimension,npc.x,npc.z));
                    battleLog(key,playerPatrol.name+" vs "+NpcKingdomManager.battleDisplayName(npc.id),
                        NpcKingdomManager.battleDisplayName(npc.id)+" lost 1 troop; "+npc.strength+" remaining.");
                }else{
                    List<Integer> slots=new ArrayList<>();
                    for(int i=0;i<playerPatrol.troops.size();i++)if(!playerPatrol.troops.get(i).isEmpty())slots.add(i);
                    if(slots.isEmpty())continue;
                    if(playerPatrol.veterans.preventVirtualCasualty(key,count(playerPatrol))){s.setDirty();continue;}
                    int casualtySlot=slots.get(server.overworld().random.nextInt(slots.size()));
                    if(casualtySlot!=playerPatrol.veterans.heroSlot)playerPatrol.veterans.fallenStack=(CompoundTag)playerPatrol.troops.get(casualtySlot).save(server.registryAccess());
                    heroCasualty(server,playerPatrol,casualtySlot);
                    playerPatrol.veterans.lostSlot(casualtySlot,false);playerPatrol.troops.set(casualtySlot,ItemStack.EMPTY);
                    s.setDirty();
                    battleLog(key,playerPatrol.name+" vs "+NpcKingdomManager.battleDisplayName(npc.id),
                        playerPatrol.name+" lost 1 troop; "+count(playerPatrol)+" remaining.");
                    if(count(playerPatrol)==0){
                        NpcKingdomManager.rewardVictory(server,npcKingdom,npc);
                        s.patrols.remove(playerPatrol);s.setDirty();
                        battleLog(key,playerPatrol.name+" vs "+NpcKingdomManager.battleDisplayName(npc.id),
                            playerPatrol.name+" defeated. Battle over.");
                    }
                }
                battleLog(key,playerPatrol.name+" vs "+NpcKingdomManager.battleDisplayName(npc.id),
                    "Remaining: "+playerPatrol.name+" "+count(playerPatrol)+"; "+NpcKingdomManager.battleDisplayName(npc.id)+" "+npc.strength);
                BattleZone field=zoneOf(playerPatrol);
                if(field!=null){
                    battleLogTick=now;
                    battleLog(field.id,"Mixed Battlefield",
                        playerPatrol.name+" rolled "+friendlyRoll+" vs "+npc.id+" rolled "+npcRoll
                        +"; survivors "+count(playerPatrol)+" / "+npc.strength);
                }
            }
        }
        NPC_BATTLE_ROLLS.keySet().retainAll(current);
    }

    // NPC companies are stored separately from player companies. Include them
    // in battle visibility as well as in virtual casualty resolution.
    private static java.util.List<NpcKingdomManager.NpcPatrol> engagedNpcPatrols(MinecraftServer server, Patrol patrol) {
        java.util.List<NpcKingdomManager.NpcPatrol> result=new java.util.ArrayList<>();
        if(count(patrol)==0)return result;
        for(NpcKingdomManager.Kingdom kingdom:NpcKingdomManager.state(server).kingdoms.values()) {
            if(!DiplomacyManager.hostileOwners(server,patrol.owner,ClaimEvents.npcOwnerId(kingdom.name)))continue;
            for(NpcKingdomManager.NpcPatrol npc:kingdom.patrols) {
                if(npc.strength<=0||!patrol.dimension.equals(npc.dimension))continue;
                if(Math.hypot((double)patrol.x-npc.x,(double)patrol.z-npc.z)>128.0)continue;
                if(Math.hypot((double)patrol.x-npc.x,(double)patrol.z-npc.z)>effectiveSightChunks(patrol)*16.0)continue;
                result.add(npc);
            }
        }
        return result;
    }
    static boolean npcEngaged(MinecraftServer server,NpcKingdomManager.NpcPatrol npc) {
        for(Patrol p:state(server).patrols)
            if(count(p)>0 && engagedNpcPatrols(server,p).contains(npc))return true;
        return false;
    }

    /** Virtual player-owned armies can blockade an NPC holding's recruitment.
     * Read saved patrol positions; never load chunks or create physical troops. */
    static int hostilePlayerStrengthNear(MinecraftServer server,UUID npcOwner,
                                         String dimension,int x,int z,long radiusSq) {
        int soldiers=0;
        for(Patrol p:state(server).patrols) {
            if(!dimension.equals(p.dimension)||!DiplomacyManager.hostileOwners(server,p.owner,npcOwner))continue;
            if(count(p)==0)continue;
            position(server,p);
            long dx=(long)p.x-x,dz=(long)p.z-z;
            if(dx*dx+dz*dz<=radiusSq)soldiers+=count(p);
        }
        return soldiers;
    }
    private static boolean inCombat(MinecraftServer server, State state, Patrol patrol) {
        if (count(patrol)==0) return false;
        if(!engagedNpcPatrols(server,patrol).isEmpty())return true;
        if(zoneOf(patrol)!=null)return true;
        for (Patrol other : state.patrols) {
            if (other==patrol || count(other)==0 || !patrol.dimension.equals(other.dimension) || !DiplomacyManager.hostileOwners(server,patrol.owner,other.owner)) continue;
            if (canEngage(server,state,patrol,other)) return true;
        }
        return false;
    }
    private static void pauseForCombat(MinecraftServer server, Patrol p) {
        // No movement lock. A Battlefield organizes combat, not marching orders.
        // Migrate old saved battle anchors instead of snapping back to an old position.
        if(p.battleAnchored||p.combatPaused){p.battleAnchored=false;p.combatPaused=false;state(server).setDirty();}
    }
    private static void resumeAfterCombat(MinecraftServer server, Patrol p) {
        if(p.battleAnchored||p.combatPaused){p.battleAnchored=false;p.combatPaused=false;state(server).setDirty();}
    }
    private static final double DETECTION_RADIUS = 192.0; // Twelve chunks: spotting only, no pursuit or combat
    private static final double ZOC_RADIUS = 128.0; // Eight chunks; patrol centers engage within this distance (not overlapping radii)
    private static final int ACTIVATE_DISTANCE = 128; // Eight chunks for approaching players, including marching companies
    private static final int DEACTIVATE_DISTANCE = 192; // Twelve chunks prevents boundary flicker.
    static final String ENTITY_PATROL = "BannerClaimPatrolId";
    private static final SavedData.Factory<State> FACTORY = new SavedData.Factory<>(State::new, State::load, null);
    private static State state(MinecraftServer server) { return server.overworld().getDataStorage().computeIfAbsent(FACTORY, "bannerclaim_patrols"); }
    /** Virtual Great Work attrition for player-owned companies; uses the same
     * world work, range and exposed-cycle thresholds as NPC forces. A deployed
     * unit's saved roster slot remains authoritative and its loaded entity is
     * discarded when possible, preventing ghost reinforcements. */
    static void applyGreatWorkExposure(MinecraftServer server){
        if(GreatWorks164.get(server,GreatWorks164.CRUCIBLE)==null)return;
        State s=state(server);
        for(Patrol p:new ArrayList<>(s.patrols)){
            if(count(p)==0)continue;
            String realm=DiplomacyManager.socialIdentity(server,p.owner);
            boolean exposed=GreatWorks164.activeFor(server,p.dimension,p.x,p.z,realm);
            p.miasmaExposureCycles=exposed?Math.min(32,p.miasmaExposureCycles+1):Math.max(0,p.miasmaExposureCycles-2);
            if(!exposed)continue;
            int lost=Math.min(count(p),GreatWorks164.casualties(p.miasmaExposureCycles));
            for(int n=0;n<lost;n++){
                int slot=-1;
                for(int i=0;i<p.troops.size();i++)if(!p.troops.get(i).isEmpty()){slot=i;break;}
                if(slot<0)break;
                java.util.UUID activeId=p.active.remove(slot);
                if(activeId!=null){
                    net.minecraft.resources.ResourceLocation dimension=net.minecraft.resources.ResourceLocation.tryParse(p.dimension);
                    if(dimension!=null){
                        net.minecraft.server.level.ServerLevel world=server.getLevel(
                            net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION,dimension));
                        if(world!=null){var entity=world.getEntity(activeId);if(entity!=null)entity.discard();}
                    }
                }
                heroCasualty(server,p,slot);
                p.veterans.lostSlot(slot,false);p.troops.set(slot,ItemStack.EMPTY);
            }
            if(lost>0){
                battleLog("miasma:"+p.id,"Pestilent Crucible",p.name+" loses "+lost+
                    " troops after "+p.miasmaExposureCycles+" exposure cycles");
                s.setDirty();
            }
            if(count(p)==0){s.patrols.remove(p);s.setDirty();}
        }
    }

    private static final class Patrol {
        UUID id = UUID.randomUUID();
        UUID owner;
        String name, dimension = "";
        int x,y,z;
        int miasmaExposureCycles;
        double remainderX,remainderY,remainderZ;
        boolean deployed;
        /** Old saves did not persist physical UUIDs; adopt their saved mobs once. */
        boolean legacyNeedsAdoption;
        int targetX, targetY, targetZ;
        int originX,originY,originZ;
        long departureTick, durationTicks;
        boolean marching;
        /** Optional on old saves; owns no target UUID or dimension transfer. */
        boolean followOwner;
        /** Persistent route survives physicalization, virtualization and restart.
         * Index zero records the initial position; later points are waypoints.
         * When looping, arrival at the last point sends troops back to zero. */
        final List<BlockPos> patrolRoute=new ArrayList<>();
        int patrolIndex=-1;
        boolean patrolLoop,attackMove;
        RegimentBehavior behavior=RegimentBehavior.OFFENSIVE;
        /** Unset on older worlds, so legacy AI stays in force. */
        String targetMode="";
        final CompoundTag targetOverrides=new CompoundTag();
        boolean combatPaused;
        boolean battleAnchored;
        int battleX, battleY, battleZ;
        int disorganizedStacks;
        double disorganizationWork;
        long recoveryLastTick;
        boolean adminTest;
        Order order = Order.MOVE;
        Role role = Role.LINE;
        String doctrine = "";
        String formation="square";
        String deploymentDesignation="";
        int formationColumns=0;
        final List<FactionBlueprints.UnitSpec> unitSpecs = new ArrayList<>();
        boolean ledgerEquipped;
        RegimentVeterancy veterans=new RegimentVeterancy();

        final List<UUID> soldierIds=new ArrayList<>();
        // Individual provenance survives transfers even though the existing
        // regiment's battle veterancy is still evaluated company-wide.
        final List<Integer> soldierVeteranLevels=new ArrayList<>(),soldierVeteranExperience=new ArrayList<>();
        void reconcileSoldierIds(){
            while(soldierIds.size()>troops.size())soldierIds.remove(soldierIds.size()-1);
            while(soldierIds.size()<troops.size())soldierIds.add(UUID.randomUUID());
            while(soldierVeteranLevels.size()>troops.size())soldierVeteranLevels.remove(soldierVeteranLevels.size()-1);
            while(soldierVeteranExperience.size()>troops.size())soldierVeteranExperience.remove(soldierVeteranExperience.size()-1);
            while(soldierVeteranLevels.size()<troops.size())soldierVeteranLevels.add(veterans.level);
            while(soldierVeteranExperience.size()<troops.size())soldierVeteranExperience.add(veterans.experience);
        }
        String stationedAt="";
        final List<ItemStack> troops = new ArrayList<>();
        final Map<Integer,UUID> active = new HashMap<>();
        Patrol(UUID owner,String name) { this.owner=owner; this.name=name; for(int i=0;i<10;i++) troops.add(ItemStack.EMPTY); }
    }
    /** Snapshot a single soldier's identity and editable equipment BEFORE a
     * roster casualty removes it. No effect on ordinary unit deaths. */
    private static void heroCasualty(MinecraftServer server,Patrol patrol,int slot){
        if(slot<0||slot>=patrol.troops.size()||!patrol.veterans.heroAlive()
            ||patrol.veterans.heroSlot!=slot)return;
        patrol.reconcileSoldierIds();
        FactionBlueprints.UnitSpec spec=slot<patrol.unitSpecs.size()
            ?patrol.unitSpecs.get(slot):null;
        if(spec==null){
            ItemStack stack=patrol.troops.get(slot);
            String id=stack.isEmpty()?"hundred_years_war:scroll_warrior":
                BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
            spec=new FactionBlueprints.UnitSpec(id);
        }
        HeroRecovery.fall(server,patrol.veterans,slot,patrol.owner,"",
            patrol.dimension,patrol.x,patrol.z,spec,patrol.soldierIds.get(slot),
            patrol.troops.get(slot));
    }

    /** Returning heroes are real, individually identified survivors: one
     * soldier in a new stationed company, never free rank replenishment. */
    static boolean returnHero(MinecraftServer server,CompoundTag entry){
        if(!entry.hasUUID("owner")||!entry.hasUUID("soldier"))return true;
        PlayerHoldingConstruction.Project destination=null;
        double nearest=Double.MAX_VALUE;
        for(PlayerHoldingConstruction.Project project:PlayerHoldingConstruction.projects(server)){
            if(!project.complete||!project.owner.equals(entry.getUUID("owner"))
                ||!project.site.dimension.equals(entry.getString("dimension")))continue;
            try{MilitaryHoldingSecurity.requireSecure(server,project.owner,
                project.site.dimension,project.site.x,project.site.z);}
            catch(RuntimeException unsafe){continue;}
            double distance=Math.hypot(project.site.x-entry.getInt("x"),
                project.site.z-entry.getInt("z"));
            if(distance<nearest){nearest=distance;destination=project;}
        }
        if(destination==null)return false;
        State state=state(server);
        int owned=0;
        for(Patrol patrol:state.patrols)if(patrol.owner.equals(destination.owner))owned++;
        if(owned>=64)return false;
        RegimentVeterancy hero=RegimentVeterancy.load(entry.getCompound("hero"));
        FactionBlueprints.UnitSpec spec;
        try{spec=FactionBlueprints.GSON.fromJson(entry.getString("spec"),FactionBlueprints.UnitSpec.class);}
        catch(RuntimeException malformed){spec=null;}
        if(spec==null||spec.item==null||spec.item.isBlank())
            spec=new FactionBlueprints.UnitSpec("hundred_years_war:scroll_warrior");
        Patrol returned=new Patrol(destination.owner,"Recovered "+hero.heroName);
        returned.dimension=destination.site.dimension;
        returned.x=destination.site.x;returned.z=destination.site.z;
        returned.y=server.overworld().getSeaLevel();
        returned.targetX=returned.x;returned.targetY=returned.y;returned.targetZ=returned.z;
        returned.order=Order.ENCAMP;
        returned.stationedAt=stationKey(returned.dimension,returned.x,returned.z);
        for(int i=0;i<10;i++)returned.unitSpecs.add(spec.copy());
        ItemStack preserved=entry.contains("stack",Tag.TAG_COMPOUND)
            ?ItemStack.parseOptional(server.registryAccess(),entry.getCompound("stack"))
            :doctrineScroll(spec.item,server.overworld());
        if(preserved.isEmpty())return false;
        returned.troops.set(0,preserved.copyWithCount(1));
        returned.reconcileSoldierIds();returned.soldierIds.set(0,entry.getUUID("soldier"));
        returned.veterans=hero;hero.heroSlot=0;hero.rebuilding=true;
        returned.ledgerEquipped=true;
        state.patrols.add(returned);state.setDirty();
        return true;
    }

    private static final class State extends SavedData {
        final List<Patrol> patrols = new ArrayList<>();
        final List<BattleZone> savedZones = new ArrayList<>();
        static State load(CompoundTag tag, HolderLookup.Provider registries) {
            State state = new State();
            ListTag list = tag.getList("patrols",Tag.TAG_COMPOUND);
            for(int i=0;i<list.size();i++) {
                CompoundTag t=list.getCompound(i);
                if(!t.hasUUID("owner") || !t.hasUUID("id")) continue;
                Patrol p = new Patrol(t.getUUID("owner"),t.getString("name"));
                p.id=t.getUUID("id");p.miasmaExposureCycles=Math.max(0,t.getInt("miasmaExposureCycles"));p.doctrine=t.getString("doctrine");
                p.formation=t.contains("formation")?t.getString("formation"):"square";
                p.formationColumns=t.getInt("formationColumns");
                p.deploymentDesignation=t.getString("deploymentDesignation");p.ledgerEquipped=t.getBoolean("ledgerEquipped");
                p.stationedAt=t.getString("stationedAt");
                p.unitSpecs.addAll(FactionBlueprints.readUnits(t.getString("ledgerUnitSpecs")));while(p.troops.size()<p.unitSpecs.size()&&p.troops.size()<50)p.troops.add(ItemStack.EMPTY);p.dimension=t.getString("dimension");p.x=t.getInt("x");p.y=t.getInt("y");p.z=t.getInt("z");p.originX=t.contains("originX")?t.getInt("originX"):p.x;p.originY=t.contains("originY")?t.getInt("originY"):p.y;p.originZ=t.contains("originZ")?t.getInt("originZ"):p.z;p.targetX=t.contains("targetX")?t.getInt("targetX"):p.x;p.targetY=t.contains("targetY")?t.getInt("targetY"):p.y;p.targetZ=t.contains("targetZ")?t.getInt("targetZ"):p.z;
                for(Tag waypoint:t.getList("patrolRoute",Tag.TAG_COMPOUND)){
                    if(p.patrolRoute.size()>=RegimentRouteMath.MAX_WAYPOINTS)break;
                    CompoundTag routePoint=(CompoundTag)waypoint;
                    p.patrolRoute.add(new BlockPos(routePoint.getInt("x"),routePoint.getInt("y"),routePoint.getInt("z")));
                }
                p.patrolIndex=p.patrolRoute.isEmpty()?-1:
                    Math.clamp(t.getInt("patrolIndex"),0,p.patrolRoute.size()-1);
                p.patrolLoop=p.patrolRoute.size()>=2 && t.getBoolean("patrolLoop");
                p.attackMove=t.getBoolean("attackMove");
                p.followOwner=t.getBoolean("rfFollowOwner");
                String savedMode=t.getString("rfTargetMode");
                if(RegimentTargetPolicy.validMode(savedMode))p.targetMode=savedMode;
                if(t.contains("rfTargetRules",Tag.TAG_COMPOUND)){
                    CompoundTag saved=t.getCompound("rfTargetRules");
                    for(String entityId:saved.getAllKeys()){
                        if(p.targetOverrides.getAllKeys().size()>=2048)break;
                        if(ResourceLocation.tryParse(entityId)!=null
                            && RegimentTargetPolicy.validRule(saved.getString(entityId)))
                            p.targetOverrides.putString(entityId,saved.getString(entityId));
                    }
                }
                p.behavior=RegimentBehavior.read(t.getString("regimentBehavior"));
                p.departureTick=t.getLong("departureTick");p.durationTicks=t.getLong("durationTicks");p.marching=t.getBoolean("marching");p.combatPaused=t.getBoolean("combatPaused");p.adminTest=t.getBoolean("adminTest");try {p.role=Role.valueOf(t.getString("role"));} catch (IllegalArgumentException ignored) {p.role=Role.LINE;}try { p.order=Order.valueOf(t.getString("order")); } catch (IllegalArgumentException ignored) { p.order=Order.MOVE; }p.battleAnchored=t.getBoolean("battleAnchored");p.battleX=t.getInt("battleX");p.battleY=t.getInt("battleY");p.battleZ=t.getInt("battleZ");p.disorganizedStacks=t.getInt("disorganizedStacks");
                p.disorganizationWork=Math.max(0,t.getDouble("disorganizationWork"));
                p.recoveryLastTick=t.getLong("recoveryLastTick");
                p.remainderX=t.getDouble("remainderX");p.remainderY=t.getDouble("remainderY");p.remainderZ=t.getDouble("remainderZ");
                // Physical UUIDs used to be omitted from SavedData. That made a
                // restart materialize an entirely new regiment on top of mobs
                // which Minecraft had correctly saved in the entity chunks.
                if(t.contains("veterancy",Tag.TAG_COMPOUND))p.veterans=RegimentVeterancy.load(t.getCompound("veterancy"));
                for(Tag e:t.getList("troops",Tag.TAG_COMPOUND)) {
                    CompoundTag entry=(CompoundTag)e; int slot=entry.getInt("slot");
                    if(slot>=0&&slot<50){
                        while(p.troops.size()<=slot)p.troops.add(ItemStack.EMPTY);
                        p.troops.set(slot,ItemStack.parseOptional(registries,entry.getCompound("stack")));
                    }
                }
                for(Tag unit:t.getList("soldierIds",Tag.TAG_COMPOUND)){
                    CompoundTag unitId=(CompoundTag)unit;
                    if(unitId.hasUUID("id"))p.soldierIds.add(unitId.getUUID("id"));
                }
                for(int n:t.getIntArray("soldierVeteranLevels"))p.soldierVeteranLevels.add(n);
                for(int n:t.getIntArray("soldierVeteranExperience"))p.soldierVeteranExperience.add(n);
                p.reconcileSoldierIds();
                // Read entity UUIDs only AFTER restoring equipped troop slots.
                p.legacyNeedsAdoption=!t.contains("activeSoldiers",Tag.TAG_LIST);
                for(Tag physical:t.getList("activeSoldiers",Tag.TAG_COMPOUND)){
                    CompoundTag soldier=(CompoundTag)physical;
                    int slot=soldier.getInt("slot");
                    if(slot>=0&&slot<p.troops.size()&&soldier.hasUUID("uuid")
                        && !p.troops.get(slot).isEmpty())p.active.put(slot,soldier.getUUID("uuid"));
                }
                p.deployed=t.getBoolean("deployed") && !p.active.isEmpty();
                state.patrols.add(p);
            }
            for(Tag entry:tag.getList("battleZones",Tag.TAG_COMPOUND)) {
                CompoundTag zt=(CompoundTag)entry;
                BattleZone z=new BattleZone(zt.getString("dimension"),zt.getInt("x"),zt.getInt("z"),zt.getString("id"));
                z.smoothX=zt.contains("smoothX")?zt.getDouble("smoothX"):z.x;
                z.smoothZ=zt.contains("smoothZ")?zt.getDouble("smoothZ"):z.z;
                for(Tag member:zt.getList("npcMembers",Tag.TAG_STRING))
                    z.npcMembers.add(member.getAsString());
                for(Tag member:zt.getList("countedNpcMembers",Tag.TAG_STRING))
                    z.countedNpcMembers.add(member.getAsString());
                CompoundTag baselines=zt.getCompound("startingKingdomStrength");
                for(String key:baselines.getAllKeys())z.startingKingdomStrength.put(key,baselines.getInt(key));
                for(Tag member:zt.getList("members",Tag.TAG_COMPOUND)) {
                    CompoundTag mt=(CompoundTag)member;
                    if(mt.hasUUID("id"))z.members.add(mt.getUUID("id"));
                }
                state.savedZones.add(z);
            }
            return state;
        }
        @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
            ListTag list=new ListTag();
            for(Patrol p:patrols) {
                p.reconcileSoldierIds();
                CompoundTag t=new CompoundTag();t.putUUID("id",p.id);t.putUUID("owner",p.owner);t.putString("name",p.name);t.putString("dimension",p.dimension);t.putInt("x",p.x);t.putInt("y",p.y);t.putInt("z",p.z);t.putInt("originX",p.originX);t.putInt("originY",p.originY);t.putInt("originZ",p.originZ);t.putInt("targetX",p.targetX);t.putInt("targetY",p.targetY);t.putInt("targetZ",p.targetZ);t.putLong("departureTick",p.departureTick);t.putLong("durationTicks",p.durationTicks);t.putBoolean("marching",p.marching);t.putBoolean("combatPaused",p.combatPaused);t.putBoolean("adminTest",p.adminTest);t.putString("order",p.order.name());t.putString("role",p.role.name());t.putString("doctrine",p.doctrine);t.putString("formation",p.formation);
                ListTag patrolRoute=new ListTag();
                for(BlockPos routePoint:p.patrolRoute){
                    CompoundTag waypoint=new CompoundTag();
                    waypoint.putInt("x",routePoint.getX());
                    waypoint.putInt("y",routePoint.getY());
                    waypoint.putInt("z",routePoint.getZ());
                    patrolRoute.add(waypoint);
                }
                t.put("patrolRoute",patrolRoute);
                t.putInt("patrolIndex",p.patrolIndex);
                t.putBoolean("patrolLoop",p.patrolLoop);
                t.putBoolean("attackMove",p.attackMove);
                if(p.followOwner)t.putBoolean("rfFollowOwner",true);
                if(RegimentTargetPolicy.validMode(p.targetMode)){
                    t.putString("rfTargetMode",p.targetMode);
                    if(!p.targetOverrides.getAllKeys().isEmpty())
                        t.put("rfTargetRules",p.targetOverrides.copy());
                }
                t.putString("regimentBehavior",p.behavior.name());
                t.putInt("formationColumns",p.formationColumns);
                t.putString("deploymentDesignation",p.deploymentDesignation);
                t.putBoolean("ledgerEquipped",p.ledgerEquipped);
                t.putString("stationedAt",p.stationedAt);t.putInt("miasmaExposureCycles",p.miasmaExposureCycles);
                ListTag soldierIds=new ListTag();
                for(UUID soldierId:p.soldierIds){CompoundTag id=new CompoundTag();id.putUUID("id",soldierId);soldierIds.add(id);}
                t.put("soldierIds",soldierIds);
                t.putIntArray("soldierVeteranLevels",p.soldierVeteranLevels.stream().mapToInt(Integer::intValue).toArray());
                t.putIntArray("soldierVeteranExperience",p.soldierVeteranExperience.stream().mapToInt(Integer::intValue).toArray());
                t.putString("ledgerUnitSpecs",FactionBlueprints.GSON.toJson(p.unitSpecs));t.putBoolean("battleAnchored",p.battleAnchored);t.putInt("battleX",p.battleX);t.putInt("battleY",p.battleY);t.putInt("battleZ",p.battleZ);t.putInt("disorganizedStacks",p.disorganizedStacks);
                t.putDouble("disorganizationWork",p.disorganizationWork);
                t.putLong("recoveryLastTick",p.recoveryLastTick);
                t.putDouble("remainderX",p.remainderX);t.putDouble("remainderY",p.remainderY);t.putDouble("remainderZ",p.remainderZ);
                t.putBoolean("deployed",p.deployed);
                ListTag physical=new ListTag();
                if(p.deployed)for(var entry:p.active.entrySet()){
                    CompoundTag soldier=new CompoundTag();soldier.putInt("slot",entry.getKey());
                    soldier.putUUID("uuid",entry.getValue());physical.add(soldier);
                }
                t.put("activeSoldiers",physical);
                t.put("veterancy",p.veterans.save());
                ListTag troops=new ListTag();for(int i=0;i<p.troops.size();i++) if(!p.troops.get(i).isEmpty()) {CompoundTag entry=new CompoundTag();entry.putInt("slot",i);entry.put("stack",p.troops.get(i).save(registries));troops.add(entry);}t.put("troops",troops);list.add(t);
            }
            tag.put("patrols",list);
            ListTag zones=new ListTag();
            for(BattleZone z:savedZones) {
                CompoundTag zt=new CompoundTag();zt.putString("id",z.id);
                zt.putString("dimension",z.dimension);zt.putInt("x",z.x);zt.putInt("z",z.z);
                zt.putDouble("smoothX",z.smoothX);zt.putDouble("smoothZ",z.smoothZ);
                ListTag npcMembers=new ListTag();for(String id:z.npcMembers)
                    npcMembers.add(net.minecraft.nbt.StringTag.valueOf(id));
                zt.put("npcMembers",npcMembers);
                ListTag counted=new ListTag();for(String id:z.countedNpcMembers)
                    counted.add(net.minecraft.nbt.StringTag.valueOf(id));
                zt.put("countedNpcMembers",counted);
                CompoundTag strength=new CompoundTag();z.startingKingdomStrength.forEach(strength::putInt);
                zt.put("startingKingdomStrength",strength);
                ListTag members=new ListTag();
                for(UUID id:z.members){CompoundTag mt=new CompoundTag();mt.putUUID("id",id);members.add(mt);}
                zt.put("members",members);zones.add(zt);
            }
            tag.put("battleZones",zones);return tag;
        }
    }
    private static Patrol get(State state, UUID owner, String name) {
        for(Patrol p:state.patrols) if(p.owner.equals(owner)&&p.name.equalsIgnoreCase(name)) return p;
        return null;
    }
    private static int count(Patrol p) {int n=0;for(ItemStack s:p.troops) if(!s.isEmpty()) n++;return n;}
    /** Used for truthful player-kingdom gossip, never a new force simulation. */
    static int countKingdomCompanies(MinecraftServer server,String kingdom){
        if(kingdom==null||kingdom.isBlank())return 0;
        int total=0;
        for(Patrol p:state(server).patrols)
            if(count(p)>0&&kingdom.equals(DiplomacyManager.socialIdentity(server,p.owner)))total++;
        return total;
    }
    private static int operationalArtillery(Patrol p) {
        java.util.List<String> ids=new java.util.ArrayList<>(p.troops.size());
        for(ItemStack scroll:p.troops)if(!scroll.isEmpty())
            ids.add(BuiltInRegistries.ITEM.getKey(scroll.getItem()).toString());
        return NpcStrategicMath.operationalArtillery(ids);
    }
    private static String composition(Patrol p) {
        java.util.Map<String,Integer> types = new java.util.LinkedHashMap<>();
        for (ItemStack scroll : p.troops) {
            if (scroll.isEmpty()) continue;
            String name = scroll.getHoverName().getString();
            types.merge(name, 1, Integer::sum);
        }
        if (types.isEmpty()) return "No surviving troops";
        java.util.List<String> parts = new java.util.ArrayList<>();
        types.forEach((name, amount) -> parts.add(amount + "x " + name));
        return String.join(", ", parts);
    }
    private static final java.util.Map<java.util.UUID,java.util.Set<String>> NPC_CONTACTS=new java.util.HashMap<>();
    private static void notifyNewNpcContacts(ServerPlayer player,java.util.List<PatrolSnapshot.Marker> markers){
        java.util.Set<String> current=new java.util.HashSet<>();
        for(PatrolSnapshot.Marker marker:markers)if(marker.name().startsWith("NPC "))
            current.add(marker.dimension()+"|"+marker.name());
        java.util.Set<String> previous=NPC_CONTACTS.put(player.getUUID(),current);
        if(previous==null)return; // Initial snapshot establishes the baseline without spam.
        for(String contact:current)if(!previous.contains(contact)){
            String label=contact.substring(contact.indexOf('|')+1);
            player.sendSystemMessage(Component.literal("Enemy patrol spotted: "+label));
        }
    }
    // Admin-only map reveal is per-player and temporary (clears on server restart).
    private static final java.util.Set<UUID> REVEAL_ALL = java.util.concurrent.ConcurrentHashMap.newKeySet();
    private static boolean revealAll(ServerPlayer player) {
        return player.hasPermissions(2) && REVEAL_ALL.contains(player.getUUID());
    }
    private static int toggleRevealAll(ServerPlayer player) {
        boolean enabled;
        if(REVEAL_ALL.remove(player.getUUID()))enabled=false;
        else {REVEAL_ALL.add(player.getUUID());enabled=true;}
        snapshot(player);
        ClaimEvents.sendMapSnapshot(player); // Refresh completed AND pending holdings immediately.
        player.sendSystemMessage(Component.literal("Regiments and holdings reveal all: "+(enabled?"ON":"OFF")));
        return 1;
    }
    /** Reuse company detection radii for the holding map; a parked player sees
     * locally, while deployed/scouting regiments discover distant locations. */
    static java.util.List<HoldingMapVisibility.Observer> holdingObservers(ServerPlayer player) {
        java.util.List<HoldingMapVisibility.Observer> observers = new java.util.ArrayList<>();
        if (player.level() != null)
            observers.add(new HoldingMapVisibility.Observer(
                player.level().dimension().location().toString(), player.getBlockX(), player.getBlockZ(), 128));
        for (Patrol patrol : state(player.server).patrols) {
            if (!patrol.owner.equals(player.getUUID()) || count(patrol) <= 0) continue;
            observers.add(new HoldingMapVisibility.Observer(patrol.dimension, patrol.x, patrol.z,
                (int) Math.round(effectiveSightChunks(patrol) * 16)));
        }
        return observers;
    }

    static boolean revealAllHoldings(ServerPlayer viewer) { return revealAll(viewer); }

    // Presentation-only grouping. Combat, AI, casualties and individual company markers are untouched.
    private static java.util.List<PatrolSnapshot.Marker> groupNearbyBattleMarkers(
            java.util.List<PatrolSnapshot.Marker> markers) {
        java.util.List<PatrolSnapshot.Marker> result=new java.util.ArrayList<>();
        java.util.List<java.util.List<PatrolSnapshot.Marker>> groups=new java.util.ArrayList<>();
        for(PatrolSnapshot.Marker marker:markers) {
            if(!marker.name().startsWith("BATTLE:")) {result.add(marker);continue;}
            java.util.List<PatrolSnapshot.Marker> chosen=null;
            for(var group:groups) {
                var center=group.get(0);
                long dx=(long)marker.x()-center.x(),dz=(long)marker.z()-center.z();
                if(marker.dimension().equals(center.dimension()) && dx*dx+dz*dz<=128L*128L) {
                    chosen=group;break;
                }
            }
            if(chosen==null){chosen=new java.util.ArrayList<>();groups.add(chosen);}
            chosen.add(marker);
        }
        int index=0;
        for(var group:groups) {
            var first=group.get(0);
            java.util.LinkedHashSet<String> keys=new java.util.LinkedHashSet<>();
            for(var marker:group){String key=MARKER_REPORTS.get(marker.name());if(key!=null)keys.add(key);}
            String label="SIEGE CLUSTER "+(++index)+": "+group.size()+" engagement"+(group.size()==1?"":"s");
            String reportKey="group:"+String.join("|",keys);
            MARKER_REPORTS.put(PatrolSnapshot.markerLabel(label),reportKey);
            StringBuilder details=new StringBuilder("Grouped engagements (128-block fixed radius):");
            for(var marker:group)details.append("\n").append(marker.name());
            result.add(new PatrolSnapshot.Marker(label,first.dimension(),first.x(),first.z(),
                0xFFFFBB33,details.substring(0,Math.min(details.length(),1024))));
        }
        return result;
    }
    /** A bounded, viewer-owned company list for the embedded Ledger. */
    static com.google.gson.JsonArray webCompanies(ServerPlayer player) {
        com.google.gson.JsonArray rows = new com.google.gson.JsonArray();
        for (Patrol patrol : state(player.server).patrols) {
            if (!patrol.owner.equals(player.getUUID())) continue;
            position(player.server, patrol);
            com.google.gson.JsonObject row = new com.google.gson.JsonObject();
            row.addProperty("name", patrol.name);
            row.addProperty("strength", count(patrol));
            row.addProperty("disorganizedStacks",patrol.disorganizedStacks);
            row.addProperty("disorganizedCombatPenalty",-2*patrol.disorganizedStacks);
            row.addProperty("disorganizationRecoverySeconds",(long)Math.ceil(patrol.disorganizationWork/20));
            row.addProperty("canSiege",patrol.disorganizedStacks==0);
            row.addProperty("composition", composition(patrol));
            row.addProperty("role", patrol.role.name());
            row.addProperty("doctrine", patrol.doctrine);
            row.addProperty("veteranLevel", patrol.veterans.level);
            row.addProperty("veteranExperience", patrol.veterans.experience / 100.0);
            row.addProperty("veteranRank", RegimentVeterancy.rank(patrol.veterans.level));
            row.addProperty("hero", patrol.veterans.heroName);
            row.addProperty("heroTrait", patrol.veterans.heroTrait);
            row.addProperty("heroAbility", patrol.veterans.traitDescription());
            row.addProperty("veteranRollBonus", patrol.veterans.commandLevel());
            row.addProperty("soldierHealthBonus", patrol.veterans.level * 2);
            row.addProperty("soldierDamageBonus", patrol.veterans.level);
            row.addProperty("roleRollBonus", roleModifier(patrol));
            row.addProperty("encampRollBonus", isEncamped(patrol)?2:0);
            row.addProperty("baseSightChunks", baseSight(patrol.role));
            row.addProperty("effectiveSightChunks", effectiveSightChunks(patrol));
            row.addProperty("marching", patrol.marching);
            row.addProperty("inCombat", inCombat(player.server,state(player.server),patrol));
            row.addProperty("targetX", patrol.targetX);
            row.addProperty("targetZ", patrol.targetZ);
            row.addProperty("originX", patrol.originX);
            row.addProperty("originZ", patrol.originZ);
            row.addProperty("artillery", operationalArtillery(patrol));
            row.addProperty("combatBreakdown", combatInfo(player.server,state(player.server),patrol));
            row.addProperty("order", patrol.order.name());
            row.addProperty("dimension", patrol.dimension);
            row.addProperty("x", patrol.x);
            row.addProperty("y", patrol.y);
            row.addProperty("z", patrol.z);
            row.addProperty("deployed", patrol.deployed);
            row.addProperty("stationedAt",patrol.stationedAt);
            // Workshop roster display; no scroll-inventory transactions are exposed.
            com.google.gson.JsonArray slots = new com.google.gson.JsonArray();
            for(int i=0;i<patrol.troops.size();i++){
                ItemStack item=i<patrol.troops.size()?patrol.troops.get(i):ItemStack.EMPTY;
                slots.add(item.isEmpty()?"":BuiltInRegistries.ITEM.getKey(item.getItem()).toString());
            }
            row.add("slots",slots);
            ensureWorkshopRoster(patrol,state(player.server));
            row.addProperty("ledgerEquipped",patrol.ledgerEquipped);
            row.addProperty("canRefit",patrol.ledgerEquipped&&!patrol.stationedAt.isBlank()&&!patrol.marching&&
                !inCombat(player.server,state(player.server),patrol)&&
                ClaimEvents.ownsHoldingAt(player,patrol.dimension,patrol.x,patrol.y,patrol.z));
            rows.add(row);
            if (rows.size() >= 16) break;
        }
        return rows;
    }

    /** The regular map refresh is a best-effort keepalive. Avoid serializing and
     * sending identical payloads every five seconds; user actions always force
     * their snapshots immediately through snapshot(player). */
    static boolean SKIP_UNCHANGED_SNAPSHOTS=true;
    static boolean FAST_VISIBILITY_MARKERS=true;
    // F4 roster is also a full per-player packet. The 30s keepalive handles
    // client reconnect/stale state without sending identical UUID arrays each refresh.
    private static final Map<UUID,List<UUID>> LAST_F4_ROSTERS=new HashMap<>();
    private static final Map<UUID,Long> LAST_F4_TICKS=new HashMap<>();
    private static long f4PacketsSkipped,visibilityCandidatesSkipped;
    private static void sendF4Roster(ServerPlayer player,List<UUID> ids,long now){
        UUID viewer=player.getUUID();
        Long last=LAST_F4_TICKS.get(viewer);
        if(!RegimentPerformanceMath.shouldSendRoster(SKIP_UNCHANGED_SNAPSHOTS,
            ids,LAST_F4_ROSTERS.get(viewer),last,now)){f4PacketsSkipped++;return;}
        PacketDistributor.sendToPlayer(player,new MobF4SyncPayload(ids));
        LAST_F4_ROSTERS.put(viewer,List.copyOf(ids));LAST_F4_TICKS.put(viewer,now);
    }
    private static final Map<UUID,PatrolSnapshot> LAST_SENT_SNAPSHOTS=new HashMap<>();
    private static final Map<UUID,Long> LAST_SENT_SNAPSHOT_TICK=new HashMap<>();
    static void setSkipUnchangedSnapshots(boolean enabled){
        SKIP_UNCHANGED_SNAPSHOTS=enabled;
        LAST_SENT_SNAPSHOTS.clear();
        LAST_SENT_SNAPSHOT_TICK.clear();
        LAST_F4_ROSTERS.clear();LAST_F4_TICKS.clear();
    }
    static String extraPerformanceStatus(){
        return ",f4_packets_skipped="+f4PacketsSkipped
            +",visibility_candidates_skipped="+visibilityCandidatesSkipped
            +",targeted_virtualizations="+targetedVirtualizations
            +",global_virtualization_sweeps_avoided="+globalVirtualizationSweepsAvoided;
    }
    /** Owner-relative visibility; dimensions and distance cull before diplomacy.
     * Only used for map-marker construction, never for contact/combat rules. */
    private static boolean visibleToOwner(ServerPlayer viewer,List<Patrol> spotters,Patrol target){
        for(Patrol own:spotters){
            if(!own.dimension.equals(target.dimension))continue;
            double reach=sight(own,target);
            if(!RegimentPerformanceMath.withinSight(own.x,own.z,target.x,target.z,reach)){
                visibilityCandidatesSkipped++;continue;
            }
            if(DiplomacyManager.hostileOwners(viewer.server,own.owner,target.owner))return true;
        }
        return false;
    }
    private static void periodicSnapshot(ServerPlayer player){snapshot(player,true);}
    public static void snapshot(ServerPlayer player){snapshot(player,false);}
    private static void snapshot(ServerPlayer player,boolean periodic) {
        List<PatrolSnapshot.Entry> entries=new ArrayList<>();
        for(Patrol p:state(player.server).patrols) if(p.owner.equals(player.getUUID())) {
            position(player.server,p);
            long remaining=p.marching?Math.max(0,(p.durationTicks+19)/20):0;
            entries.add(new PatrolSnapshot.Entry(p.name,p.dimension,p.x,p.y,p.z,count(p),p.deployed,remaining,composition(p),inCombat(player.server,state(player.server),p),p.role.name(),p.order.name(),p.originX,p.originY,p.originZ,p.targetX,p.targetY,p.targetZ,combatInfo(player.server,state(player.server),p)));
        }
        List<PatrolSnapshot.Marker> markers=new ArrayList<>();
        State s=state(player.server);
        boolean reveal=revealAll(player);
        List<Patrol> ownedSpotters=new ArrayList<>();
        if(FAST_VISIBILITY_MARKERS && !reveal)
            for(Patrol own:s.patrols)if(own.owner.equals(player.getUUID()) && count(own)>0)
                ownedSpotters.add(own);
        for(Patrol p:s.patrols) if(count(p)>0 && (reveal || p.owner.equals(player.getUUID())
                || (FAST_VISIBILITY_MARKERS
                    ? visibleToOwner(player,ownedSpotters,p)
                    : s.patrols.stream().anyMatch(own -> own.owner.equals(player.getUUID())
                        && count(own)>0 && own.dimension.equals(p.dimension)
                        && DiplomacyManager.hostileOwners(player.server,own.owner,p.owner)
                        && spotted(own,p))))) {
            markers.add(new PatrolSnapshot.Marker(p.name+" ["+p.role.name().replace('_',' ')+" | "+p.order.name().replace('_',' ')+"] ("+count(p)+")",p.dimension,p.x,p.z,p.owner.equals(player.getUUID())?0xFF36D65A:0xFFE95B5B,p.veterans.details()+"\nCompany: "+p.name+"\nTroops: "+count(p)+"\nComposition: "+composition(p)+"\nCrewed artillery: "+operationalArtillery(p)+"\nRole: "+p.role+"\nOrders: "+p.order+"\nTarget: "+p.targetX+", "+p.targetZ+"\nMoving: "+p.marching+"\nIn combat: "+inCombat(player.server,state(player.server),p)
                +"\nDisorganized: "+p.disorganizedStacks+" ("+(-2*p.disorganizedStacks)+" combat rolls)"
                +"\nSiege eligible: "+(p.disorganizedStacks==0)
                +"\nRecovery work: "+Math.round(p.disorganizationWork/20.0)+" seconds at 100% support"));
        }
        // A single Battlefield marker at its EASED MOVING center. All field
        // encounters (NPC, player and mixed) use the same persisted identity.
        refreshBattlefields(player.server,s);
        for(BattleZone zone:BATTLE_ZONES.values()){
            if(!zone.dimension.equals(player.level().dimension().location().toString()))continue;
            boolean visible=reveal;
            for(Patrol p:s.patrols)if(zone.members.contains(p.id)
                &&(p.owner.equals(player.getUUID())||nearby(player.server,p,96)))visible=true;
            for(var k:NpcKingdomManager.state(player.server).kingdoms.values())for(var p:k.patrols)
                if(zone.npcMembers.contains(p.id)&&BattlefieldMath.inside(player.getBlockX(),
                    player.getBlockZ(),p.x,p.z,128))visible=true;
            if(!visible)continue;
            String label="BATTLEFIELD: "+zone.id.substring(0,Math.min(8,zone.id.length()));
            MARKER_REPORTS.put(PatrolSnapshot.markerLabel(label),zone.id);
            markers.add(new PatrolSnapshot.Marker(label,zone.dimension,zone.x,zone.z,
                0xFFFFBB33,battlefieldDescription(zone)));
        }
        // Detection is scoped to the viewing player. A patrol belonging to
        // another side never contributes sight to this player's map.
        java.util.List<int[]> observers=new java.util.ArrayList<>();
        if(player.level()!=null)observers.add(new int[]{player.getBlockX(),player.getBlockZ(),128});
        for(Patrol own:s.patrols)if(own.owner.equals(player.getUUID())&&count(own)>0
                && own.dimension.equals(player.level().dimension().location().toString()))
            observers.add(new int[]{own.x,own.z,(int)Math.round(effectiveSightChunks(own)*16)});
        NpcKingdomManager.addWarfareMarkers(player.server,player,markers,reveal);
        NpcKingdomManager.addDetectedPatrolMarkers(player,markers,observers,reveal);
        PlayerHoldingConstruction.addMarkers(player,markers,observers,reveal);
        markers=groupNearbyBattleMarkers(markers);
        notifyNewNpcContacts(player,markers);
        PatrolSnapshot payload=new PatrolSnapshot(entries,markers);
        UUID viewer=player.getUUID();
        long now=player.serverLevel().getGameTime();
        Long lastTick=LAST_SENT_SNAPSHOT_TICK.get(viewer);
        if(periodic && SKIP_UNCHANGED_SNAPSHOTS
            && payload.equals(LAST_SENT_SNAPSHOTS.get(viewer))
            && lastTick!=null && now>=lastTick && now-lastTick<600L)return;
        PacketDistributor.sendToPlayer(player,payload);
        LAST_SENT_SNAPSHOTS.put(viewer,payload);
        LAST_SENT_SNAPSHOT_TICK.put(viewer,now);
    }
    private static ItemStack doctrineScroll(String item,ServerLevel level){
        ResourceLocation id=ResourceLocation.tryParse(item);
        if(id==null)throw new IllegalArgumentException("Invalid recruit: "+item);
        if("minecraft".equals(id.getNamespace())){
            if(!MobUnitCatalog.isVanillaMob(id,level))throw new IllegalArgumentException("Not a vanilla mob: "+item);
            ItemStack scroll=new ItemStack(LedgerItems.MOB_CONTRACT.get());
            MobUnitCatalog.setType(scroll,id);return scroll;
        }
        if(!BuiltInRegistries.ITEM.containsKey(id))throw new IllegalArgumentException("Unknown HYW recruit: "+item);
        ItemStack scroll=new ItemStack(BuiltInRegistries.ITEM.get(id));
        if(!HywTroopItems.isUnit(scroll))throw new IllegalArgumentException("Not a HYW recruit: "+item);
        return scroll;
    }
    /** A single server-authoritative recruitment transaction using an existing saved doctrine. */
    static String musterDoctrine(ServerPlayer player, String doctrine, String requestedName,
                                 String dimension, int x, int y, int z) {
        com.google.gson.JsonArray template=DiplomacyManager.companyPlanForMuster(player,doctrine);
        String name=requestedName.isBlank()?doctrine:requestedName.trim();
        if(name.isBlank() || name.length()>32 || !name.matches("[A-Za-z0-9][A-Za-z0-9 _'-]{0,31}"))
            throw new IllegalArgumentException("Regiment name must be 1-32 valid characters");
        State s=state(player.server);
        if(get(s,player.getUUID(),name)!=null)throw new IllegalArgumentException("You already have a regiment named "+name);
        if(s.patrols.stream().filter(p->p.owner.equals(player.getUUID())).count()>=16)
            throw new IllegalArgumentException("Maximum sixteen regiments per player");
        if(!ClaimEvents.ownsPatrolOrigin(player,dimension,x,y,z))
            throw new IllegalArgumentException("Muster at one of your eligible holdings");
        MilitaryHoldingSecurity.requireSecure(player.server,player.getUUID(),dimension,x,z);
        int localCompanyLimit=3+ClaimEvents.infrastructureEffectAt(player.server,dimension,x,z,"deployment");
        long companiesHere=s.patrols.stream().filter(p->p.owner.equals(player.getUUID())
            &&p.dimension.equals(dimension)&&p.originX==x&&p.originZ==z).count();
        if(companiesHere>=localCompanyLimit)
            throw new IllegalArgumentException("Holding mustering limit reached ("+localCompanyLimit+")");
        int filled=0;
        for(var entry:template){
            String item=entry.isJsonObject()?entry.getAsJsonObject().get("item").getAsString():entry.getAsString();
            if(!item.isEmpty())filled++;
        }
        if(template.size()!=10)throw new IllegalArgumentException("New regiments use ten slots. Convert the saved doctrine to ten soldiers before mustering; existing 50-soldier regiments are preserved.");
        if(filled==0)throw new IllegalArgumentException("Cannot muster an empty regiment");
        Role outfitRole=roleFromOutfit(template);
        if(outfitRole==Role.ARTILLERY||outfitRole==Role.RANGER){
            Patrol check=new Patrol(player.getUUID(),name);
            for(int i=0;i<template.size();i++){
                var entry=template.get(i);
                String item=entry.isJsonObject()?entry.getAsJsonObject().get("item").getAsString():entry.getAsString();
                if(!item.isEmpty()){while(check.troops.size()<=i)check.troops.add(ItemStack.EMPTY);check.troops.set(i,doctrineScroll(item,player.serverLevel()));}
            }
            if(roleEligibleTroops(check,outfitRole)<3)
                throw new IllegalArgumentException(outfitRole+" requires at least three qualifying HYW soldiers in the doctrine");
        }
        int discount=ClaimEvents.infrastructureEffectAt(player.server,dimension,x,z,"recruitDiscount")+
            (outfitRole==Role.ARTILLERY?ClaimEvents.infrastructureEffectAt(player.server,dimension,x,z,"artilleryDiscount"):0);
        int charge=HoldingInfrastructure.discounted(filled*50,discount)
            +(outfitRole==Role.LINE?0:ROLE_COST);
        if(ClaimEvents.countEmeralds(player)<charge)
            throw new IllegalArgumentException("Muster requires "+charge+" emeralds (50 per recruited soldier plus any field-role cost)");
        ClaimEvents.consumeEmeralds(player,charge);
        Patrol created=new Patrol(player.getUUID(),name);
        created.doctrine=doctrine;
        created.role=outfitRole;
        created.ledgerEquipped=true;
        for(int i=0;i<template.size();i++){
            com.google.gson.JsonElement entry=template.get(i);
            FactionBlueprints.UnitSpec unit=entry.isJsonObject()
                ? entry.getAsJsonObject().get("item").getAsString().isEmpty()
                    ? new FactionBlueprints.UnitSpec("")
                    : FactionBlueprints.validateUnit(entry.getAsJsonObject())
                : new FactionBlueprints.UnitSpec(entry.getAsString());
            created.unitSpecs.add(unit.copy());
            while(created.troops.size()<=i)created.troops.add(ItemStack.EMPTY);
            if(!unit.item.isEmpty())created.troops.set(i,doctrineScroll(unit.item,player.serverLevel()));
        }
        created.dimension=dimension;created.x=x;created.y=y;created.z=z;
        created.originX=x;created.originY=y;created.originZ=z;
        created.targetX=x;created.targetY=y;created.targetZ=z;
        s.patrols.add(created);s.setDirty();
        snapshot(player);
        return "Mustered "+name+" with the complete doctrine outfit ("+outfitRole+") for "+charge+" emeralds.";
    }

    /** Role metadata lives in the first doctrine slot, alongside the ten existing unit specs. */
    private static Role roleFromOutfit(com.google.gson.JsonArray roster){
        if(roster==null||roster.size()==0||!roster.get(0).isJsonObject())return Role.LINE;
        var unit=roster.get(0).getAsJsonObject();
        if(!unit.has("fieldRole"))return Role.LINE;
        try{return Role.valueOf(unit.get("fieldRole").getAsString().toUpperCase(java.util.Locale.ROOT));}
        catch(IllegalArgumentException exception){throw new IllegalArgumentException("Invalid doctrine field role");}
    }

    /** Upgrade old scroll-era regiments in place without replacing soldier roster slots.
     *  Existing item stacks stay in SavedData; all further edits use the War Council workshop. */
    private static void ensureWorkshopRoster(Patrol p,State saved){
        if(p.ledgerEquipped && p.unitSpecs.size()==p.troops.size())return;
        if(!p.unitSpecs.isEmpty() && p.unitSpecs.size()==p.troops.size()){
            p.ledgerEquipped=true;saved.setDirty();return;
        }
        for(int i=p.unitSpecs.size();i<p.troops.size();i++){
            ItemStack stack=p.troops.get(i);
            String item="";
            if(!stack.isEmpty()){
                ResourceLocation mobType=MobUnitCatalog.type(stack);
                item=mobType==null?BuiltInRegistries.ITEM.getKey(stack.getItem()).toString():mobType.toString();
            }
            p.unitSpecs.add(new FactionBlueprints.UnitSpec(item));
        }
        p.ledgerEquipped=true;
        saved.setDirty();
    }

    private static String stationKey(String dimension,int x,int z){
        return dimension+"|"+x+"|"+z;
    }
    private static Patrol secureStation(ServerPlayer player,String name,
            PlayerHoldingConstruction.Project holding){
        State s=state(player.server);
        Patrol p=get(s,player.getUUID(),name);
        if(p==null)throw new IllegalArgumentException("Regiment not found");
        position(player.server,p);
        if(!holding.complete)throw new IllegalArgumentException("Cannot station in an unfinished holding");
        if(!p.dimension.equals(holding.site.dimension)
            ||Math.abs(p.x-holding.site.x)>Math.max(3,holding.tower.sizeChunks)*8
            ||Math.abs(p.z-holding.site.z)>Math.max(3,holding.tower.sizeChunks)*8)
            throw new IllegalArgumentException("Move the regiment into this holding before stationing");
        if(p.marching||inCombat(player.server,s,p))
            throw new IllegalArgumentException("The regiment must be stationary and out of combat");
        // Loaded regiments are only a view of this same saved roster. Fold the
        // physical soldier state back into it before an administrative transfer.
        if(p.deployed){
            virtualize(player.server,p);
            position(player.server,p);
            if(!p.dimension.equals(holding.site.dimension)
                ||Math.abs(p.x-holding.site.x)>Math.max(3,holding.tower.sizeChunks)*8
                ||Math.abs(p.z-holding.site.z)>Math.max(3,holding.tower.sizeChunks)*8)
                throw new IllegalArgumentException("Regiment moved outside the holding");
        }
        MilitaryHoldingSecurity.requireSecure(player.server,holding.owner,
            holding.site.dimension,holding.site.x,holding.site.z);
        ensureWorkshopRoster(p,s);
        return p;
    }
    static String stationRegiment(ServerPlayer player,String name,String dim,int x,int z){
        PlayerHoldingConstruction.Project h=PlayerHoldingConstruction.find(player.server,player.getUUID(),dim,x,z);
        if(h==null)throw new IllegalArgumentException("This holding has no managed garrison");
        Patrol p=secureStation(player,name,h);
        p.stationedAt=stationKey(dim,x,z);
        state(player.server).setDirty();snapshot(player);
        return "Stationed "+name+" at "+h.site.name+" for replenishment and roster transfers";
    }
    static String unstationRegiment(ServerPlayer player,String name){
        Patrol p=get(state(player.server),player.getUUID(),name);
        if(p==null)throw new IllegalArgumentException("Regiment not found");
        p.stationedAt="";state(player.server).setDirty();snapshot(player);
        return "Released "+name+" from its holding station";
    }
    private static PlayerHoldingConstruction.Project verifiedStation(ServerPlayer player,Patrol p){
        if(p.stationedAt.isBlank())throw new IllegalArgumentException("Station this regiment at a holding first");
        String[] parts=p.stationedAt.split("\\|",3);
        if(parts.length!=3)throw new IllegalArgumentException("Invalid station assignment. Re-station the regiment");
        int x,z;
        try{x=Integer.parseInt(parts[1]);z=Integer.parseInt(parts[2]);}
        catch(NumberFormatException error){throw new IllegalArgumentException("Invalid holding station coordinates");}
        PlayerHoldingConstruction.Project holding=PlayerHoldingConstruction.find(
            player.server,player.getUUID(),parts[0],x,z);
        if(holding==null)throw new IllegalArgumentException("The regiment is no longer stationed at an owned holding");
        secureStation(player,p.name,holding);
        return holding;
    }
    /** Selected soldiers move between two saved rosters as one server-thread
     * transaction. A soldier is removed from its source before it is written to
     * the destination; every copy includes its ID, scroll and full UnitSpec. */
    static String transferWithGarrison(ServerPlayer player,String name,String dim,int x,int z,
            int tier,int requested,boolean intoGarrison,int selectedSlot){
        PlayerHoldingConstruction.Project h=PlayerHoldingConstruction.find(player.server,player.getUUID(),dim,x,z);
        if(h==null||tier<1||tier>h.garrisons.size())
            throw new IllegalArgumentException("Unknown holding garrison detachment");
        Patrol p=secureStation(player,name,h);
        if(!p.stationedAt.equals(stationKey(dim,x,z)))
            throw new IllegalArgumentException("Station this regiment at the holding first");
        if(requested<1||requested>50)throw new IllegalArgumentException("Transfer 1–50 soldiers at a time");
        PlayerHoldingConstruction.Detachment d=h.garrisons.get(tier-1);
        p.reconcileSoldierIds();
        List<Integer> source=new ArrayList<>(),destination=new ArrayList<>();
        if(intoGarrison){
            for(int i=0;i<p.troops.size();i++)if(!p.troops.get(i).isEmpty()
                &&i!=p.veterans.heroSlot)source.add(i);
            for(int i=0;i<10;i++)if(!d.living.get(i))destination.add(i);
        }else{
            for(int i=0;i<10;i++)if(d.living.get(i))source.add(i);
            for(int i=0;i<p.troops.size();i++)if(p.troops.get(i).isEmpty())destination.add(i);
        }
        if(selectedSlot>0){
            if(requested!=1)throw new IllegalArgumentException("Select exactly one soldier for a slot-specific transfer");
            int from=selectedSlot-1;
            if(!source.contains(from))throw new IllegalArgumentException("The selected source slot has no living soldier");
            source.clear();source.add(from);
        }
        int count=Math.min(requested,Math.min(source.size(),destination.size()));
        if(count<=0)throw new IllegalArgumentException("No eligible soldiers or free destination slots");
        // Resolve every withdrawn scroll before changing either roster, so a
        // bad legacy item cannot leave a half-completed transaction.
        List<ItemStack> prepared=new ArrayList<>();
        if(!intoGarrison)for(int i=0;i<count;i++){
            MilitaryGarrisonRoster.Soldier soldier=d.soldiers.get(source.get(i));
            if(soldier==null)throw new IllegalArgumentException("Garrison has an invalid soldier roster entry");
            prepared.add(soldier.scroll==null||soldier.scroll.isEmpty()
                ?doctrineScroll(soldier.item(),player.serverLevel()):soldier.scroll.copyWithCount(1));
        }
        // All validation completes before mutation. The living count is invariant.
        if(intoGarrison){
            for(int i=0;i<count;i++){
                int from=source.get(i),to=destination.get(i);
                ItemStack stack=p.troops.get(from);
                FactionBlueprints.UnitSpec unit=from<p.unitSpecs.size()?p.unitSpecs.get(from).copy()
                    :new FactionBlueprints.UnitSpec(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
                if(unit.item.isBlank())unit.item=net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
                MilitaryGarrisonRoster.Soldier soldier=new MilitaryGarrisonRoster.Soldier(
                    p.soldierIds.get(from),unit,stack,
                    Math.max(p.veterans.level,p.soldierVeteranLevels.get(from)),
                    Math.max(p.veterans.experience,p.soldierVeteranExperience.get(from)));
                d.soldiers.set(to,soldier);d.units.set(to,soldier.item());d.living.set(to,true);
                p.troops.set(from,ItemStack.EMPTY);p.soldierIds.set(from,UUID.randomUUID());
                p.soldierVeteranLevels.set(from,0);p.soldierVeteranExperience.set(from,0);
            }
        }else{
            for(int i=0;i<count;i++){
                int from=source.get(i),to=destination.get(i);
                MilitaryGarrisonRoster.Soldier soldier=d.soldiers.get(from);
                ItemStack scroll=prepared.get(i);
                p.troops.set(to,scroll);p.soldierIds.set(to,soldier.id);
                p.soldierVeteranLevels.set(to,soldier.veteranLevel);
                p.soldierVeteranExperience.set(to,soldier.veteranExperience);
                while(p.unitSpecs.size()<=to)p.unitSpecs.add(new FactionBlueprints.UnitSpec(""));
                p.unitSpecs.set(to,soldier.spec.copy());
                d.soldiers.set(from,null);d.living.set(from,false);
            }
        }
        state(player.server).setDirty();PlayerHoldingConstruction.markRosterChanged(player.server);
        snapshot(player);
        return (intoGarrison?"Transferred to garrison: ":"Returned to regiment: ")+count+
            " individual soldier(s) between "+name+" and "+h.site.name+" (Garrison "+tier+")";
    }
    /** Field-regiment soldier transfers use the same persisted individual
     * identities, scroll stacks, editable UnitSpecs and veterancy as garrisons.
     * The two owned companies must be co-located, idle and unthreatened. */
    static String transferBetweenRegiments(ServerPlayer player,String fromName,String toName,
                                           int requested,int selectedSlot){
        if(fromName.equals(toName))throw new IllegalArgumentException("Choose two different regiments");
        if(requested<1||requested>50)throw new IllegalArgumentException("Transfer 1–50 soldiers at a time");
        if(selectedSlot<0||selectedSlot>50)throw new IllegalArgumentException("Source slot must be 0–50");
        State saved=state(player.server);
        Patrol donor=get(saved,player.getUUID(),fromName);
        Patrol recipient=get(saved,player.getUUID(),toName);
        if(donor==null||recipient==null)throw new IllegalArgumentException("Both regiments must be yours");
        for(Patrol patrol:java.util.List.of(donor,recipient)){
            position(player.server,patrol);
            if(patrol.marching||inCombat(player.server,saved,patrol))
                throw new IllegalArgumentException("Both regiments must be stationary and out of combat");
            if(MilitaryHoldingSecurity.isBlockaded(player.server,player.getUUID(),
                patrol.dimension,patrol.x,patrol.z))
                throw new IllegalArgumentException("Cannot transfer while enemies are within 12 chunks");
            if(patrol.deployed){
                virtualize(player.server,patrol);
                position(player.server,patrol);
                if(patrol.marching||inCombat(player.server,saved,patrol))
                    throw new IllegalArgumentException("Regiment became engaged during transfer");
            }
            ensureWorkshopRoster(patrol,saved);
            patrol.reconcileSoldierIds();
        }
        long dx=(long)donor.x-recipient.x,dz=(long)donor.z-recipient.z;
        if(!donor.dimension.equals(recipient.dimension)||dx*dx+dz*dz>32L*32L)
            throw new IllegalArgumentException("Move both regiments within 32 blocks of one another");
        java.util.List<Integer> source=new java.util.ArrayList<>();
        java.util.List<Integer> vacant=new java.util.ArrayList<>();
        for(int i=0;i<donor.troops.size();i++)
            if(!donor.troops.get(i).isEmpty()&&i!=donor.veterans.heroSlot)source.add(i);
        for(int i=0;i<recipient.troops.size();i++)
            if(recipient.troops.get(i).isEmpty())vacant.add(i);
        if(selectedSlot>0){
            if(requested!=1)throw new IllegalArgumentException("Choose one soldier for a slot transfer");
            int slot=selectedSlot-1;
            if(!source.contains(slot))throw new IllegalArgumentException("Source soldier slot is empty or reserved for a hero");
            source.clear();source.add(slot);
        }
        int count=Math.min(requested,Math.min(source.size(),vacant.size()));
        if(count==0)throw new IllegalArgumentException("No eligible soldiers or empty destination slots");
        for(int i=0;i<count;i++){
            int from=source.get(i),to=vacant.get(i);
            recipient.troops.set(to,donor.troops.get(from));
            recipient.soldierIds.set(to,donor.soldierIds.get(from));
            recipient.soldierVeteranLevels.set(to,donor.soldierVeteranLevels.get(from));
            recipient.soldierVeteranExperience.set(to,donor.soldierVeteranExperience.get(from));
            recipient.unitSpecs.set(to,donor.unitSpecs.get(from).copy());
            donor.troops.set(from,ItemStack.EMPTY);
            donor.soldierIds.set(from,UUID.randomUUID());
            donor.soldierVeteranLevels.set(from,0);
            donor.soldierVeteranExperience.set(from,0);
            // Keep donor's doctrine template for future paid replacements.
        }
        saved.setDirty();snapshot(player);
        return "Transferred "+count+" existing soldier(s) from "+fromName+" to "+toName+
            "; equipment, identity, customization and experience preserved";
    }

    /** Purchase replacements at a friendly holding. Refit never resurrects fallen soldiers. */
    static String resupplyRegiment(ServerPlayer player,String name){
        State saved=state(player.server);
        Patrol p=get(saved,player.getUUID(),name);
        if(p==null)throw new IllegalArgumentException("Regiment not found");
        verifiedStation(player,p);
        ensureWorkshopRoster(p,saved);
        int missing=0;
        for(int i=0;i<p.troops.size()&&i<p.unitSpecs.size();i++)
            if(p.troops.get(i).isEmpty()&&!p.unitSpecs.get(i).item.isEmpty())missing++;
        if(missing==0)return "Regiment "+name+" is already at its authorized roster strength.";
        int charge=missing*50;
        if(ClaimEvents.countEmeralds(player)<charge)
            throw new IllegalArgumentException("Reinforcing "+missing+" soldiers costs "+charge+" emeralds");
        // Validate all replacement items before charging or modifying any roster slot.
        java.util.Map<Integer,ItemStack> replacements=new java.util.HashMap<>();
        for(int i=0;i<p.troops.size()&&i<p.unitSpecs.size();i++)
            if(p.troops.get(i).isEmpty()&&!p.unitSpecs.get(i).item.isEmpty())
                replacements.put(i,doctrineScroll(p.unitSpecs.get(i).item,player.serverLevel()));
        ClaimEvents.consumeEmeralds(player,charge);
        p.reconcileSoldierIds();
        for(int slot:replacements.keySet())p.soldierIds.set(slot,UUID.randomUUID());
        replacements.forEach(p.troops::set);
        saved.setDirty();snapshot(player);
        return "Reinforced "+name+" with "+missing+" replacements for "+charge+" emeralds at your holding.";
    }

    static com.google.gson.JsonObject refitRosterForWeb(ServerPlayer player){
        com.google.gson.JsonObject result=new com.google.gson.JsonObject();
        for(Patrol p:state(player.server).patrols)if(p.owner.equals(player.getUUID())){
            ensureWorkshopRoster(p,state(player.server));
            com.google.gson.JsonObject entry=new com.google.gson.JsonObject();
            entry.add("units",FactionBlueprints.GSON.toJsonTree(p.unitSpecs));
            entry.addProperty("fieldRole",p.role.name().toLowerCase(java.util.Locale.ROOT));
            com.google.gson.JsonArray living=new com.google.gson.JsonArray();
            for(ItemStack troop:p.troops)living.add(!troop.isEmpty());
            entry.add("survivors",living);
            result.add(p.name,entry);
        }
        return result;
    }

    /** Refit is restricted to a friendly holding, with no deployed or engaged units.
     *  The company keeps its identity and veterancy; dead soldiers are not resurrected. */
    static String refitCompany(ServerPlayer player,String name,com.google.gson.JsonArray roster){
        State state=state(player.server);
        Patrol p=get(state,player.getUUID(),name);
        if(p==null)throw new IllegalArgumentException("Regiment not found");
        verifiedStation(player,p);
        ensureWorkshopRoster(p,state);
        if(roster==null||roster.size()!=p.troops.size())throw new IllegalArgumentException("Refit requires exactly "+p.troops.size()+" unit slots");
        List<FactionBlueprints.UnitSpec> updated=new ArrayList<>();
        for(int i=0;i<p.troops.size();i++){
            if(!roster.get(i).isJsonObject())throw new IllegalArgumentException("Invalid refit soldier");
            var spec=roster.get(i).getAsJsonObject();
            if(spec.has("item")&&spec.get("item").getAsString().isEmpty()&&!p.troops.get(i).isEmpty())
                throw new IllegalArgumentException("Refit cannot clear an existing living soldier; edit the doctrine template instead");
            updated.add(spec.has("item")&&spec.get("item").getAsString().isEmpty()?new FactionBlueprints.UnitSpec(""):FactionBlueprints.validateUnit(spec));
        }
        Role desiredRole=roleFromOutfit(roster);
        if((desiredRole==Role.ARTILLERY||desiredRole==Role.RANGER)){
            Patrol check=new Patrol(player.getUUID(),name);
            for(int i=0;i<p.troops.size();i++)if(!p.troops.get(i).isEmpty())
                if(!updated.get(i).item.isEmpty())check.troops.set(i,doctrineScroll(updated.get(i).item,player.serverLevel()));
            if(roleEligibleTroops(check,desiredRole)<3)
                throw new IllegalArgumentException(desiredRole+" requires three living qualifying HYW soldiers");
        }
        if(desiredRole!=p.role && desiredRole!=Role.LINE){
            if(ClaimEvents.countEmeralds(player)<ROLE_COST)
                throw new IllegalArgumentException("Changing field role costs 100 emeralds");
            ClaimEvents.consumeEmeralds(player,ROLE_COST);
        }
        p.role=desiredRole;
        // Refit surviving soldiers only. Fallen slots remain empty; no resurrection.
        for(int i=0;i<p.troops.size();i++)if(!p.troops.get(i).isEmpty()){
            if(!updated.get(i).item.isEmpty())p.troops.set(i,doctrineScroll(updated.get(i).item,player.serverLevel()));
        }
        p.unitSpecs.clear();p.unitSpecs.addAll(updated);
        state.setDirty();snapshot(player);
        return "Refitted surviving soldiers of "+name+" at your holding; fallen slots remain fallen.";
    }

    public static void action(ServerPlayer player, PatrolPacket packet) {
        State s=state(player.server);String name=packet.name().trim();
        if(packet.action().equals("list")) {snapshot(player);return;}
        if(packet.action().equals("battle_report")) {sendBattleReport(player,packet.name());return;}
        if(packet.action().equals("hold_found")){
            try{player.sendSystemMessage(Component.literal(PlayerHoldingConstruction.establish(player,name,
                packet.dimension(),packet.x(),packet.z())));}
            catch(IllegalArgumentException ex){player.sendSystemMessage(Component.literal("Construction refused: "+ex.getMessage()));}
            return;
        }
        if(name.isBlank()||name.length()>32) {player.sendSystemMessage(Component.literal("Patrol name must be 1-32 characters."));return;}
        Patrol p=get(s,player.getUUID(),name);
        switch(packet.action()) {
            case "behavior_hold", "behavior_defensive", "behavior_offensive" -> {
                if(p==null)return;
                RegimentBehavior selected=RegimentBehavior.read(
                    packet.action().substring("behavior_".length()));
                setRegimentBehavior(player,p,selected);
                player.sendSystemMessage(Component.literal(
                    p.name+": "+selected.name()+" behavior"
                    +(selected==RegimentBehavior.HOLD?" — holds current position"
                    :selected==RegimentBehavior.DEFENSIVE
                        ?" — defends itself and nearby allies"
                        :" — seeks detected enemies and returns to its rally point")));
            }
            case "create" -> {
                if(p!=null) {player.sendSystemMessage(Component.literal("You already have a patrol with that name."));return;}
                if(s.patrols.stream().filter(q->q.owner.equals(player.getUUID())).count()>=16) {player.sendSystemMessage(Component.literal("Maximum 16 patrols per player."));return;}
                // Native War Council musters a complete standard infantry regiment.
                // The workshop handles further specializations, refitting and reinforcement.
                java.util.List<String> original=RegimentTypes.defaultItems("INFANTRY","springald");
                java.util.List<String> preset=original.subList(0,Math.min(10,original.size()));
                int musterCost=preset.size()*50;
                if(ClaimEvents.countEmeralds(player)<musterCost) {player.sendSystemMessage(Component.literal("Mustering infantry costs "+musterCost+" emeralds."));return;}
                java.util.List<ItemStack> mustered=new java.util.ArrayList<>();
                try{for(String troop:preset)mustered.add(doctrineScroll(troop,player.serverLevel()));}
                catch(IllegalArgumentException ex){player.sendSystemMessage(Component.literal(ex.getMessage()));return;}
                if(!ClaimEvents.ownsPatrolOrigin(player,packet.dimension(),packet.x(),packet.y(),packet.z())) {
                    player.sendSystemMessage(Component.literal("Select one of your Holdings to create this patrol."));return;
                }
                ClaimEvents.consumeEmeralds(player,musterCost);
                Patrol created=new Patrol(player.getUUID(),name);
                created.troops.clear();created.troops.addAll(mustered);
                created.ledgerEquipped=true;
                created.doctrine="Standard Infantry";
                for(String unit:preset)created.unitSpecs.add(new FactionBlueprints.UnitSpec(unit));
                created.dimension=packet.dimension();created.x=packet.x();created.y=packet.y();created.z=packet.z();
                created.originX=created.x;created.originY=created.y;created.originZ=created.z;created.targetX=created.x;created.targetY=created.y;created.targetZ=created.z;
                s.patrols.add(created);s.setDirty();
                player.sendSystemMessage(Component.literal("Infantry regiment mustered at its holding: "+name));
            }
            case "inventory" -> {
                player.sendSystemMessage(Component.literal("Regiment inventories are retired. Use the Regiment Manager at a friendly holding."));return;
            }
            case "resupply" -> {
                try {player.sendSystemMessage(Component.literal(resupplyRegiment(player,name)));}
                catch(IllegalArgumentException failure){player.sendSystemMessage(Component.literal(failure.getMessage()));}
                return;
            }
            case "formation_line", "formation_column", "formation_square",
                "formation_wedge", "formation_shield_wall", "formation_loose_order",
                "formation_volley_line", "formation_box", "formation_split",
                "formation_circle", "formation_pike_hedge", "formation_schiltron" -> {
                if(p==null)return;
                String formation=packet.action().substring("formation_".length());
                String key="player:"+p.id;
                boolean requiresEquipment=Set.of("shield_wall","volley_line",
                    "pike_hedge","schiltron").contains(formation);
                if(requiresEquipment && !BannerAI.manages(key)){
                    player.sendSystemMessage(Component.literal(
                        "Specialized formations require a physical regiment for equipment validation."));
                    return;
                }
                if(BannerAI.manages(key) && !BannerAI.canSelectFormation(key,formation)){
                    player.sendSystemMessage(Component.literal(
                        p.name+" lacks the equipment for "+formation.replace('_',' ')+"."));
                    return;
                }
                p.formation=formation;
                if(BannerAI.manages(key))BannerAI.labFormation(key,formation);
                s.setDirty();
            }
            case "role_line", "role_stealth", "role_scout", "role_strike", "role_artillery", "role_sentinel", "role_raider", "role_support", "role_ranger" -> {
                if(p==null) return;
                // Validate the patrol's current location on the server, not the player's
                // position or the client UI. Never charge emeralds on a rejected change.
                position(player.server,p);
                if(!ClaimEvents.ownsHoldingAt(player,p.dimension,p.x,p.y,p.z)) {
                    player.sendSystemMessage(Component.literal("Regiment roles can only be changed while the patrol is inside one of your own Holdings."));
                    return;
                }
                if(inCombat(player.server,s,p)) {player.sendSystemMessage(Component.literal("Cannot change regiment roles during combat."));return;}
                try{MilitaryHoldingSecurity.requireSecure(player.server,p.owner,p.dimension,p.x,p.z);}
                catch(IllegalArgumentException ex){player.sendSystemMessage(Component.literal(ex.getMessage()));return;}
                Role next=Role.valueOf(packet.action().substring(5).toUpperCase(java.util.Locale.ROOT));
                if(next==p.role) return;
                if(next==Role.ARTILLERY || next==Role.RANGER) {
                    int eligible=roleEligibleTroops(p,next);
                    if(eligible<3) {
                        String type=next==Role.ARTILLERY
                            ? "siege weapons (excluding battering rams)"
                            : "cavalry or elf units";
                        player.sendSystemMessage(Component.literal(
                            next.name()+" requires at least 3 Hundred Years War "+type+
                            " in this patrol. Currently: "+eligible+"/3."));
                        return;
                    }
                }
                if(next!=Role.LINE && ClaimEvents.countEmeralds(player)<DiplomacyManager.playerCost(player,"role",ROLE_COST)) {
                    player.sendSystemMessage(Component.literal("Specializing a regiment costs 100 emeralds."));return;
                }
                if(next!=Role.LINE) ClaimEvents.consumeEmeralds(player,DiplomacyManager.playerCost(player,"role",ROLE_COST));
                p.role=next;
                if(p.marching) {
                    p.durationTicks=travelTicks(Math.hypot(p.targetX-p.x,p.targetZ-p.z),p.order,p.role);
                    p.departureTick=player.server.overworld().getGameTime();
                }
                if(next==Role.RAIDER && p.order!=Order.FORCE_MARCH) {
                    p.order=Order.FORCE_MARCH;
                    if(p.marching) p.durationTicks=travelTicks(Math.hypot(p.targetX-p.x,p.targetZ-p.z),p.order,p.role);
                }
                if(next==Role.SENTINEL && (p.order==Order.FORCE_MARCH || p.order==Order.RECON)) {
                    p.order=Order.MOVE;
                    if(p.marching) p.durationTicks=travelTicks(Math.hypot(p.targetX-p.x,p.targetZ-p.z),p.order,p.role);
                }
                s.setDirty();
                player.sendSystemMessage(Component.literal(p.name+" role: "+next.name()+" ("+(next==Role.LINE?"free":"100 emeralds")+")."));
            }
            case "encamp" -> {
                if(p==null || inCombat(player.server,s,p)) return;
                BattalionManager.stopFollowingRegiment(player.server,p.id);
                p.patrolRoute.clear();p.patrolIndex=-1;p.patrolLoop=false;p.attackMove=false;
                position(player.server,p);
                if(p.role==Role.RAIDER) {player.sendSystemMessage(Component.literal("Raider regiments can only Force March."));return;}
                // Encamp is a destination order: travel there at normal MOVE speed,
                // then receive encamp bonuses only after movement finishes.
                ResourceLocation encampDim=ResourceLocation.tryParse(packet.dimension());
                if(encampDim==null || !p.dimension.equals(packet.dimension())) return;
                ServerLevel encampLevel=player.server.getLevel(ResourceKey.create(Registries.DIMENSION,encampDim));
                if(encampLevel==null || Math.abs(packet.x())>29999984 || Math.abs(packet.z())>29999984) return;
                p.followOwner=false;
                p.order=Order.ENCAMP;
                p.targetX=packet.x();
                p.targetZ=packet.z();
                // Xaero's map sends y=0; retain the patrol's actual height.
                p.targetY=p.y;
                double encampDistance=Math.hypot((double)p.targetX-p.x,(double)p.targetZ-p.z);
                p.durationTicks=encampDistance>0.01?travelTicks(encampDistance,Order.MOVE,p.role):0;
                p.departureTick=player.server.overworld().getGameTime();
                p.marching=encampDistance>0.01;
                p.combatPaused=false;
                s.setDirty();
            }
            case "waypoint", "force_march", "recon", "attack_move",
                "patrol_waypoint", "patrol_close" -> {
                if(p==null) return;
                // Regiments can be ordered to march, flank, advance or withdraw while fighting.
                ResourceLocation dim=ResourceLocation.tryParse(packet.dimension());
                if(dim==null || player.server.getLevel(ResourceKey.create(Registries.DIMENSION,dim))==null) return;
                ServerLevel level=player.server.getLevel(ResourceKey.create(Registries.DIMENSION,dim));
                if(Math.abs(packet.x())>29999984||Math.abs(packet.z())>29999984||packet.y()<level.getMinBuildHeight()||packet.y()>=level.getMaxBuildHeight())return;
                if(!p.dimension.equals(packet.dimension())) {
                    player.sendSystemMessage(Component.literal("Patrol movement between dimensions is not supported."));return;
                }
                position(player.server,p);
                Order newOrder = packet.action().equals("force_march") ? Order.FORCE_MARCH
                        : packet.action().equals("recon") ? Order.RECON : Order.MOVE;
                if(p.role==Role.RAIDER && newOrder!=Order.FORCE_MARCH) {
                    player.sendSystemMessage(Component.literal("Raider regiments can only Force March."));return;
                }
                if(p.role==Role.SENTINEL && (newOrder==Order.FORCE_MARCH || newOrder==Order.RECON)) {
                    player.sendSystemMessage(Component.literal("Sentinel regiments cannot Force March or Recon."));return;
                }
                String action=packet.action().equals("patrol_waypoint")
                    ?"queue":packet.action();
                if(action.equals("patrol_close")){
                    if(!routeCommand(player.server,p,action,
                        new BlockPos(packet.x(),packet.y(),packet.z()))){
                        player.sendSystemMessage(Component.literal(
                            "Close a patrol loop near its first waypoint, after adding at least one stop."));
                        return;
                    }
                }else{
                    p.order=newOrder;p.stationedAt="";
                    if(!routeCommand(player.server,p,action,
                        new BlockPos(packet.x(),packet.y(),packet.z()))){
                        player.sendSystemMessage(Component.literal("Patrol route full (maximum 32 points)."));
                        return;
                    }
                }
                BattalionManager.stopFollowingRegiment(player.server,p.id);
                syncPhysicalAttackMove(p);
                s.setDirty();
            }
            case "disband" -> {
                if(p==null)return;
                if(p.deployed) virtualize(player.server,p);
                for(ItemStack stack:p.troops) if(!stack.isEmpty() && !p.ledgerEquipped) {
                    ItemStack refund=stack.copy(); if(!player.getInventory().add(refund)) player.drop(refund,false);
                }
                s.patrols.remove(p);s.setDirty();
                player.sendSystemMessage(Component.literal(p.ledgerEquipped ?
                    "Regiment disbanded. Doctrine-equipped units were retired." :
                    "Patrol disbanded; surviving troop scrolls returned."));
            }
        }
        snapshot(player);
    }
    /** Check actual HYW unit entity IDs, not user-renamable scroll labels. */
    private static int roleEligibleTroops(Patrol patrol, Role role) {
        int eligible=0;
        for (ItemStack stack : patrol.troops) {
            if (!HywTroopItems.isUnit(stack)) continue;
            try {
                Object raw=stack.getItem().getClass().getMethod("getEntityType").invoke(stack.getItem());
                if (!(raw instanceof EntityType<?> entityType)) continue;
                ResourceLocation id=BuiltInRegistries.ENTITY_TYPE.getKey(entityType);
                if (id==null || !"hundred_years_war".equals(id.getNamespace())) continue;
                String key=id.getPath().toLowerCase(java.util.Locale.ROOT);
                boolean qualifies=switch(role) {
                    case ARTILLERY -> !key.contains("ram") &&
                        (key.contains("cannon") || key.contains("trebuchet") ||
                         key.contains("catapult") || key.contains("ballista") ||
                         key.contains("mangonel") || key.contains("bombard") ||
                         key.contains("mortar") || key.contains("siege"));
                    case RANGER -> key.contains("cavalry") || key.contains("horse") ||
                        key.contains("mounted") || key.contains("rider") ||
                        key.contains("knight") || key.contains("elf") ||
                        key.contains("elven");
                    default -> false;
                };
                if (qualifies) eligible++;
            } catch (ReflectiveOperationException | RuntimeException ignored) {}
        }
        return eligible;
    }

    private static boolean validScroll(ItemStack stack) {
        return HywTroopItems.isUnit(stack)||MobUnitCatalog.isContract(stack);
    }
    /** All map and F6 waypoints use one saved route authority. Each regiment
     * advances independently; no forced formation redeployment or extra AI.
     * Changing the active destination cancels/recalculates its existing path. */
    private static void setRouteDestination(MinecraftServer server,Patrol p,BlockPos destination){
        p.targetX=destination.getX();p.targetY=destination.getY();p.targetZ=destination.getZ();
        p.departureTick=server.overworld().getGameTime();
        double distance=Math.hypot((double)p.targetX-p.x,(double)p.targetZ-p.z);
        p.durationTicks=distance>.01?travelTicks(distance,p.order,p.role):0;
        p.marching=distance>.01;
        p.combatPaused=false;
        state(server).setDirty();
    }
    private static void beginPatrolRoute(MinecraftServer server,Patrol p,BlockPos destination,
                                         boolean attackMove){
        p.followOwner=false;
        p.patrolRoute.clear();
        p.patrolRoute.add(new BlockPos(p.x,p.y,p.z));
        p.patrolRoute.add(destination);
        p.patrolIndex=1;p.patrolLoop=false;p.attackMove=attackMove;
        setRouteDestination(server,p,destination);
    }
    private static boolean routeCommand(MinecraftServer server,Patrol p,String action,BlockPos destination){
        String verb=action.contains("@")?action.substring(0,action.indexOf('@')):action;
        if(verb.equals("patrol_close")){
            if(p.patrolRoute.size()<2
                || !RegimentRouteMath.isLoopClosure(
                    p.patrolRoute.get(0).getX(),p.patrolRoute.get(0).getZ(),
                    destination.getX(),destination.getZ(),p.patrolRoute.size()))return false;
            p.followOwner=false;
            p.patrolLoop=true;
            if(!p.marching)advancePatrolRoute(server,p);
            state(server).setDirty();
            return true;
        }
        if(verb.equals("queue")){
            if(p.patrolRoute.size()<2){
                BlockPos current=new BlockPos(p.targetX,p.targetY,p.targetZ);
                p.patrolRoute.add(new BlockPos(p.x,p.y,p.z));
                p.patrolRoute.add(current);
                p.patrolIndex=1;
            }
            if(p.patrolRoute.size()>=RegimentRouteMath.MAX_WAYPOINTS)return false;
            p.followOwner=false;
            p.patrolRoute.add(destination);p.patrolLoop=false;
            if(!p.marching){
                p.patrolIndex=p.patrolRoute.size()-1;
                setRouteDestination(server,p,destination);
            }
            state(server).setDirty();
            return true;
        }
        if(!verb.equals("move")&&!verb.equals("attack_move")
            &&!verb.equals("waypoint")&&!verb.equals("force_march")
            &&!verb.equals("recon"))return false;
        if(verb.equals("attack_move")&&p.behavior==RegimentBehavior.HOLD)
            p.behavior=RegimentBehavior.OFFENSIVE;
        beginPatrolRoute(server,p,destination,verb.equals("attack_move"));
        return true;
    }
    private static void advancePatrolRoute(MinecraftServer server,Patrol p){
        int next=RegimentRouteMath.next(p.patrolIndex,p.patrolRoute.size(),p.patrolLoop);
        if(next<0){
            p.marching=false;p.durationTicks=0;p.attackMove=false;
            state(server).setDirty();return;
        }
        p.patrolIndex=next;
        setRouteDestination(server,p,p.patrolRoute.get(next));
    }
    private static void advanceRouteIfArrived(MinecraftServer server,Patrol p){
        if(!p.marching||p.patrolRoute.size()<2)return;
        if(RegimentRouteMath.reached(p.x,p.z,p.targetX,p.targetZ,
            RegimentRouteMath.WAYPOINT_RADIUS))advancePatrolRoute(server,p);
    }
    /** F6 commander movement is also persisted for the virtual campaign.
     * Preview width/facing still belong to BannerAI; future waypoints are
     * delivered one by one when their previous destination is reached. */
    static boolean commanderRoute(ServerPlayer player,UUID regiment,String action,BlockPos target){
        Patrol p=null;
        for(Patrol found:state(player.server).patrols)
            if(found.id.equals(regiment)&&found.owner.equals(player.getUUID())){p=found;break;}
        if(p==null)return false;
        boolean movingBefore=p.marching;
        int previousX=p.targetX,previousZ=p.targetZ;
        if(!routeCommand(player.server,p,action,target))return false;
        BattalionManager.stopFollowingRegiment(player.server,p.id);
        String key="player:"+regiment;
        String verb=action.contains("@")?action.substring(0,action.indexOf('@')):action;
        boolean moved=previousX!=p.targetX||previousZ!=p.targetZ
            ||(!movingBefore&&p.marching);
        if(verb.equals("move")||verb.equals("attack_move")||moved){
            // A queued waypoint must not prematurely replace the currently
            // executing BannerPath destination.
            String formationAction=action.contains("@")
                &&(verb.equals("move")||verb.equals("attack_move"))
                ?"move"+action.substring(action.indexOf('@')):"move";
            BannerAI.order(key,new BlockPos(p.targetX,p.targetY,p.targetZ),formationAction);
        }
        syncPhysicalAttackMove(p);
        return true;
    }
    /** Cancel the saved patrol so a Hold/Reform order cannot be silently
     * replaced by a previous virtual waypoint after materialization. */
    static void cancelCommanderRoute(ServerPlayer player,UUID regiment){
        for(Patrol p:state(player.server).patrols)
            if(p.id.equals(regiment)&&p.owner.equals(player.getUUID())){
                p.followOwner=false;
                p.patrolRoute.clear();p.patrolIndex=-1;p.patrolLoop=false;p.attackMove=false;
                BattalionManager.stopFollowingRegiment(player.server,p.id);
                p.marching=false;p.durationTicks=0;p.targetX=p.x;p.targetY=p.y;p.targetZ=p.z;
                state(player.server).setDirty();return;
            }
    }
    private static void setRegimentBehavior(ServerPlayer player,Patrol p,
                                             RegimentBehavior selected){
        if(selected==RegimentBehavior.HOLD){
            if(p.deployed)refreshPhysicalPosition(player.server,p);
            else position(player.server,p);
            cancelCommanderRoute(player,p.id);
        }
        p.behavior=selected;
        state(player.server).setDirty();
        BannerAI.setBehavior("player:"+p.id,selected);
        if(selected==RegimentBehavior.HOLD)
            BannerAI.order("player:"+p.id,
                new BlockPos(p.x,p.y,p.z),"hold");
    }
    static boolean commanderBehavior(ServerPlayer player,UUID regiment,
                                     RegimentBehavior selected){
        for(Patrol p:state(player.server).patrols)
            if(p.id.equals(regiment)&&p.owner.equals(player.getUUID())){
                setRegimentBehavior(player,p,selected);
                return true;
            }
        return false;
    }
    static void commanderAttackMode(ServerPlayer player,UUID regiment,boolean attacking){
        for(Patrol p:state(player.server).patrols)
            if(p.id.equals(regiment)&&p.owner.equals(player.getUUID())){
                if(attacking && p.followOwner)cancelCommanderRoute(player,p.id);
                p.attackMove=attacking;
                BattalionManager.stopFollowingRegiment(player.server,p.id);
                state(player.server).setDirty();return;
            }
    }
    private static void syncPhysicalAttackMove(Patrol p){
        String key="player:"+p.id;
        if(!BannerAI.manages(key))return;
        BannerAI.setBehavior(key,p.behavior);
        if(BannerAI.attackMoving(key)!=p.attackMove)
            BannerAI.order(key,new BlockPos(p.targetX,p.targetY,p.targetZ),
                p.attackMove?"attack":"peace");
    }

    /** Resolve virtual position from world game time (server-offline time is excluded). */
    private static void position(MinecraftServer server,Patrol p) {
        if(!p.marching || p.deployed)return;
        long now=server.overworld().getGameTime();
        long elapsed=Math.max(0,now-p.departureTick);
        if(elapsed<=0)return;
        // Recalculate remaining travel on old saved marches using the faster
        // current rules, without resetting their destination or elapsed time.
        double oldX=p.x+p.remainderX,oldY=p.y+p.remainderY,oldZ=p.z+p.remainderZ;
        long currentSpeedDuration=travelTicks(Math.hypot(p.targetX-oldX,p.targetZ-oldZ),p.order,p.role);
        currentSpeedDuration=Math.max(1,(long)Math.ceil(currentSpeedDuration/p.veterans.movement(server.overworld().getGameTime())));
        // The military/frontier road charter supports expeditions provisioned
        // from their home holding; virtual player regiments actually travel faster.
        int roadBonus=ClaimEvents.infrastructureEffectAt(server,p.dimension,p.originX,p.originZ,"movementPercent");
        if(roadBonus>0)currentSpeedDuration=Math.max(1,(long)Math.ceil(
            currentSpeedDuration*100.0/(100.0+Math.min(80,roadBonus))));
        p.durationTicks=Math.min(p.durationTicks,currentSpeedDuration);
        double x=PatrolTravel.advance(oldX,p.targetX,elapsed,p.durationTicks);
        double y=PatrolTravel.advance(oldY,p.targetY,elapsed,p.durationTicks);
        double z=PatrolTravel.advance(oldZ,p.targetZ,elapsed,p.durationTicks);
        p.x=(int)Math.round(x);p.y=(int)Math.round(y);p.z=(int)Math.round(z);
        p.remainderX=x-p.x;p.remainderY=y-p.y;p.remainderZ=z-p.z;
        p.durationTicks=Math.max(0,p.durationTicks-elapsed);
        p.departureTick=now;
        if(p.durationTicks==0) {
            p.x=p.targetX;p.y=p.targetY;p.z=p.targetZ;p.marching=false;
            p.remainderX=p.remainderY=p.remainderZ=0;
            if(p.patrolRoute.size()>=2){
                p.marching=true; // Advance via the same saved route as physical regiments.
                advancePatrolRoute(server,p);
            }else p.attackMove=false;
        }
        state(server).setDirty();
    }
    private static boolean nearby(MinecraftServer server,Patrol p,int radius) {
        ServerLevel level=server.getLevel(ResourceKey.create(Registries.DIMENSION,ResourceLocation.parse(p.dimension)));
        if(level==null)return false;
        double r2=(double)radius*radius;
        for(ServerPlayer player:level.players()){
            double dx=player.getX()-p.x,dz=player.getZ()-p.z;
            if(dx*dx+dz*dz<=r2)return true;
        }
        return false;
    }
    /** Find pre-migration physical bodies in already loaded chunks only. */
    private static void recoverLoadedSoldiers(ServerLevel level,Patrol p){
        // Do not discard entities while iterating the live entity lookup. Its
        // fastutil iterator can be invalidated by removal, crashing the server.
        List<Entity> matching=new ArrayList<>();
        for(Entity entity:level.getAllEntities()){
            if(entity==null || entity.isRemoved())continue;
            CompoundTag tag=entity.getPersistentData();
            if(entity.isAlive() && tag.hasUUID(ENTITY_PATROL)
                && p.id.equals(tag.getUUID(ENTITY_PATROL)))matching.add(entity);
        }
        boolean changed=false;
        for(Entity entity:matching){
            if(entity.isRemoved())continue;
            CompoundTag tag=entity.getPersistentData();
            int slot=tag.getInt("BannerClaimPatrolSlot");
            if(slot<0||slot>=p.troops.size()||p.troops.get(slot).isEmpty()){
                entity.discard();continue;
            }
            UUID assigned=p.active.get(slot);
            if(assigned==null){p.active.put(slot,entity.getUUID());changed=true;}
            else if(!assigned.equals(entity.getUUID()))entity.discard();
        }
        if(!p.active.isEmpty()&&!p.deployed){p.deployed=true;changed=true;}
        if(changed)state(level.getServer()).setDirty();
    }

    /** Recover original chunk-saved soldiers and reject stale duplicate bodies.
     * The roster slot UUID is authoritative once recorded. This also handles
     * old saves that contained no deployed map at all. */
    @SubscribeEvent public static void onPatrolEntityJoin(EntityJoinLevelEvent event){
        if(!(event.getLevel() instanceof ServerLevel level))return;
        Entity entity=event.getEntity();
        CompoundTag tag=entity.getPersistentData();
        if(!tag.hasUUID(ENTITY_PATROL))return;
        UUID patrolId=tag.getUUID(ENTITY_PATROL);
        int slot=tag.getInt("BannerClaimPatrolSlot");
        for(Patrol p:state(level.getServer()).patrols)if(p.id.equals(patrolId)){
            if(!p.dimension.equals(level.dimension().location().toString())
                ||slot<0||slot>=p.troops.size()||p.troops.get(slot).isEmpty()){
                event.setCanceled(true);return;
            }
            UUID saved=p.active.get(slot);
            if(saved!=null && !saved.equals(entity.getUUID())){
                // A previous version already spawned an extra unmanaged soldier.
                event.setCanceled(true);return;
            }
            if(saved==null){
                if(!p.deployed && !p.legacyNeedsAdoption){
                    event.setCanceled(true);return;
                }
                p.active.put(slot,entity.getUUID());p.deployed=true;
                state(level.getServer()).setDirty();
            }
            return;
        }
        // An orphan from an army that no longer exists must not linger forever.
        event.setCanceled(true);
    }

    /** Periodic loaded-chunk cleanup also removes duplicate entities that
     * were already in the world when the fix was installed (no join event).
     * Never loads chunks or fabricates replacement soldiers. */
    // Full loaded-world duplicate sweeps are expensive with hundreds of entities.
    // Join events always validate new bodies; this safety sweep is on first tick
    // after server startup, then every ten minutes, never every ten seconds.
    static boolean RARE_DUPLICATE_SWEEPS=true;
    private static final Map<MinecraftServer,Long> LAST_DUPLICATE_SWEEP=
        new WeakHashMap<>();
    private static void maybePruneDuplicatePatrolBodies(MinecraftServer server,State state,long now){
        Long last=LAST_DUPLICATE_SWEEP.get(server);
        if(last==null || now<last || now-last>=(RARE_DUPLICATE_SWEEPS?12000L:200L)){
            LAST_DUPLICATE_SWEEP.put(server,now);
            pruneDuplicatePatrolBodies(server,state);
        }
    }
    private static void pruneDuplicatePatrolBodies(MinecraftServer server,State state){
        Map<UUID,Patrol> byPatrol=new HashMap<>();
        for(Patrol p:state.patrols)byPatrol.put(p.id,p);
        boolean dirty=false;
        // A live ServerLevel#getAllEntities() iterator is NOT a snapshot.
        // Removing a body in that loop corrupts fastutil's iteration state.
        // Stage only our tagged bodies, then discard/adopt after enumeration.
        List<Map.Entry<ServerLevel,Entity>> candidates=new ArrayList<>();
        for(ServerLevel level:server.getAllLevels())for(Entity entity:level.getAllEntities()){
            if(entity==null || entity.isRemoved())continue;
            if(entity.getPersistentData().hasUUID(ENTITY_PATROL))
                candidates.add(Map.entry(level,entity));
        }
        for(var candidate:candidates){
            ServerLevel level=candidate.getKey();
            Entity entity=candidate.getValue();
            if(entity.isRemoved())continue;
            CompoundTag tag=entity.getPersistentData();
            Patrol p=byPatrol.get(tag.getUUID(ENTITY_PATROL));
            int slot=tag.getInt("BannerClaimPatrolSlot");
            if(p==null || !p.dimension.equals(level.dimension().location().toString())
                ||slot<0||slot>=p.troops.size()||p.troops.get(slot).isEmpty()){
                MobUnitBridge.release(entity);entity.discard();continue;
            }
            UUID active=p.active.get(slot);
            if(active==null && p.legacyNeedsAdoption){
                p.active.put(slot,entity.getUUID());p.deployed=true;dirty=true;
            }else if(active==null || !p.deployed || !active.equals(entity.getUUID())){
                MobUnitBridge.release(entity);entity.discard();
            }
        }
        if(dirty)state.setDirty();
    }

    private static void spawn(MinecraftServer server,Patrol p) {
        spawn(server,p,p.x,p.y,p.z,1,0,0,1);
    }
    private static void spawn(MinecraftServer server,Patrol p,int baseX,int baseY,int baseZ,
                              double acrossX,double acrossZ,double frontX,double frontZ) {
        ServerLevel level=server.getLevel(ResourceKey.create(Registries.DIMENSION,ResourceLocation.parse(p.dimension)));
        if(level==null)return;
        // All player-owned and admin-test companies obey the same ocean rule.
        // Both the virtual position and every physical formation slot must be on land.
        if(RegimentBiomeRules.isOceanBiome(level,p.x,p.z)
            ||RegimentBiomeRules.isOceanBiome(level,baseX,baseZ))return;
        // Spawn into the exact slots the live regiment controller will command.
        // The old 5-wide / 2x3-block grid made a 50-soldier company reorganize
        // while it was already attempting to climb its first ledge.
        int deployedSlots=0;
        for(int i=0;i<p.troops.size();i++)if(!p.troops.get(i).isEmpty())deployedSlots=i+1;
        if(deployedSlots==0)return;
        int formationColumns=RegimentFormationKernel.columns(deployedSlots);
        int formationRows=RegimentFormationKernel.rows(deployedSlots,formationColumns);
        double marchingX=p.targetX-(baseX+.5),marchingZ=p.targetZ-(baseZ+.5);
        double marchingDistance=Math.hypot(marchingX,marchingZ);
        double formationForwardX=frontX,formationForwardZ=frontZ;
        if(p.marching && marchingDistance>2.0 && !p.battleAnchored){
            formationForwardX=marchingX/marchingDistance;
            formationForwardZ=marchingZ/marchingDistance;
        }
        double formationSideX=formationForwardZ,formationSideZ=-formationForwardX;
        for(int i=0;i<p.troops.size();i++){
            if(p.troops.get(i).isEmpty())continue;
            double[] offset=RegimentFormationKernel.slotOffset(p.formation,i,i/formationColumns,
                formationColumns,formationRows,deployedSlots);
            int x=(int)Math.floor(baseX+.5+formationSideX*offset[0]-formationForwardX*offset[1]);
            int z=(int)Math.floor(baseZ+.5+formationSideZ*offset[0]-formationForwardZ*offset[1]);
            if(RegimentBiomeRules.isOceanBiome(level,x,z))return;
        }
        // Compatible with worlds created before physical UUID persistence:
        // adopt any already-loaded, saved regiment bodies before spawning.
        // Missing bodies can be in unloaded chunks; do not create replacements
        // for an existing deployed regiment on a chunk boundary.
        recoverLoadedSoldiers(level,p);
        if(p.deployed && !p.active.isEmpty()){
            boolean already=BannerAI.manages("player:"+p.id);
            BannerAI.ensure("player:"+p.id,level,p.active.values(),p.targetX,p.targetZ);
            if(!already){BannerAI.labFormation("player:"+p.id,p.formation);
                if(p.formationColumns>0)BannerAI.restoreFrontage("player:"+p.id,p.formationColumns);}
            syncPhysicalAttackMove(p);
            return;
        }
        p.active.clear();p.deployed=true;p.legacyNeedsAdoption=false;
        for(int i=0;i<p.troops.size();i++) {
            ItemStack scroll=p.troops.get(i);if(scroll.isEmpty())continue;
            try {
                if(p.adminTest) {
                    EntityType<?> militiaType=BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.fromNamespaceAndPath("hundred_years_war","militia"));
                    Entity entity=militiaType.create(level);
                    if(entity==null)continue;
                    double[] offset=RegimentFormationKernel.slotOffset(p.formation,i,i/formationColumns,
                        formationColumns,formationRows,deployedSlots);
                    int x=(int)Math.floor(baseX+.5+formationSideX*offset[0]-formationForwardX*offset[1]);
                    int z=(int)Math.floor(baseZ+.5+formationSideZ*offset[0]-formationForwardZ*offset[1]);
                    int y=level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,x,z);
                    entity.moveTo(x+0.5,y,z+0.5,0,0);
                    // Test patrols have paper placeholders, not HYW scrolls.
                    // Give the militia its HYW equipment tier before deployment.
                    try {
                        entity.getClass().getMethod("setEquipment", int.class).invoke(entity, 1);
                    } catch (ReflectiveOperationException ignored) { }
                    // Fallback if this HYW version does not equip the main hand.
                    if (entity instanceof Mob testMob && testMob.getMainHandItem().isEmpty()) {
                        testMob.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND,
                                new ItemStack(net.minecraft.world.item.Items.IRON_SWORD));
                    }
                    KingdomMobAllegiance.markOwnerRealm(level.getServer(),entity,p.owner);
                    entity.getPersistentData().putUUID(ENTITY_PATROL,p.id);
                    entity.getPersistentData().putInt("BannerClaimPatrolSlot",i);
                    p.veterans.apply(entity,i);
                    if(level.addFreshEntity(entity)) {
                        p.active.put(i,entity.getUUID());

                    }
                    continue;
                }
                Object item=scroll.getItem();
                Entity entity;
                if(MobUnitCatalog.type(scroll)!=null) {
                    entity=MobUnitCatalog.create(scroll,level);
                } else {
                    Object type=item.getClass().getMethod("getEntityType").invoke(item);
                    if(!(type instanceof EntityType<?> entityType))continue;
                    entity=entityType.create(level);
                }
                if(entity==null)continue;
                double[] offset=RegimentFormationKernel.slotOffset(p.formation,i,i/formationColumns,
                    formationColumns,formationRows,deployedSlots);
                int x=(int)Math.floor(baseX+.5+formationSideX*offset[0]-formationForwardX*offset[1]);
                int z=(int)Math.floor(baseZ+.5+formationSideZ*offset[0]-formationForwardZ*offset[1]);
                int y=level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,x,z);
                entity.moveTo(x+0.5,y,z+0.5,0,0);
                if(entity instanceof TamableAnimal t) {t.setOwnerUUID(p.owner);t.setTame(true,true);}
                else try {entity.getClass().getMethod("setOwnerUUID",UUID.class).invoke(entity,p.owner);}catch(ReflectiveOperationException ignored){}
                try {int tier=((Number)item.getClass().getMethod("getEquipmentLevel").invoke(item)).intValue();entity.getClass().getMethod("setEquipment",int.class).invoke(entity,tier);}catch(ReflectiveOperationException ignored){}
                KingdomMobAllegiance.markOwnerRealm(level.getServer(),entity,p.owner);
                entity.getPersistentData().putUUID(ENTITY_PATROL,p.id);
                entity.getPersistentData().putInt("BannerClaimPatrolSlot",i);
                if(entity instanceof Mob mob && MobUnitCatalog.type(scroll)!=null)
                    MobUnitBridge.enlist(level,mob,p.owner);
                if(p.ledgerEquipped && i<p.unitSpecs.size()) {
                    if(MobUnitBridge.owner(entity)!=null)FactionBlueprints.applyMob(entity,p.unitSpecs.get(i));
                    else FactionBlueprints.apply(entity,p.unitSpecs.get(i));
                }
                if(MobUnitBridge.owner(entity)==null)p.veterans.apply(entity,i);
                else if(entity instanceof Mob mob)MobUnitCatalog.restoreHealth(scroll,mob);
                if(level.addFreshEntity(entity)) {
                    p.active.put(i,entity.getUUID());
                }
            }catch(ReflectiveOperationException ignored){}
        }
        p.deployed=!p.active.isEmpty();
        if(p.deployed){
            if("battery".equals(p.formation))RegimentArtilleryCrew.assign(level,p.active);
            // Even stationary/engaged deployed troops are real regiments. The
            // production controller holds rear ranks while HYW handles attacks.
            BannerAI.register("player:"+p.id,level,p.active.values(),p.targetX,p.targetZ,
                new Vec3(baseX+.5,level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                    baseX,baseZ),baseZ+.5),Math.atan2(formationForwardX,formationForwardZ));
            BannerAI.labFormation("player:"+p.id,p.formation);
            if(p.formationColumns>0)BannerAI.restoreFrontage("player:"+p.id,p.formationColumns);
            BannerAI.refresh("player:"+p.id,p.targetX,p.targetZ,p.marching);
            syncPhysicalAttackMove(p);
        }
    }
    static boolean TARGETED_VIRTUALIZATION=true;
    private static long targetedVirtualizations,globalVirtualizationSweepsAvoided;
    private static void virtualize(MinecraftServer server,Patrol p) {
        boolean returningFromFight=BannerAI.pursuing("player:"+p.id);
        MobUnitBridge.clearCompanyOrder(p.id);
        var regimentLevel=server.getLevel(ResourceKey.create(Registries.DIMENSION,ResourceLocation.parse(p.dimension)));
        if(regimentLevel!=null)RegimentCommandBridge.detach(p.id,regimentLevel);
        BannerAI.unregister("player:"+p.id);
        // Preserve the surviving group's actual location on virtualization.
        double sumX=0,sumZ=0;
        int survivors=0;
        // Stage physical bodies BEFORE removing them. Minecraft's underlying
        // fastutil entity map does not support removals during iteration.
        // Normal regiments only query their saved UUID roster (O(regiment size));
        // legacy saves scan loaded entities to adopt pre-migration bodies.
        boolean targeted=TARGETED_VIRTUALIZATION && !p.legacyNeedsAdoption && !p.active.isEmpty()
            && regimentLevel!=null;
        List<Entity> bodies=new ArrayList<>();
        if(targeted){
            targetedVirtualizations++;globalVirtualizationSweepsAvoided++;
            // Snapshot UUIDs in case native entity release changes roster state.
            for(var entry:new ArrayList<>(p.active.entrySet())){
                Entity entity=regimentLevel.getEntity(entry.getValue());
                if(entity==null || entity.isRemoved())continue;
                var data=entity.getPersistentData();
                if(!data.hasUUID(ENTITY_PATROL) || !p.id.equals(data.getUUID(ENTITY_PATROL))
                    ||data.getInt("BannerClaimPatrolSlot")!=entry.getKey())continue;
                bodies.add(entity);
            }
        }else{
            // CRASH FIX: only collect matching entities during enumeration.
            // Calling Entity#discard() in this loop can corrupt the live entity
            // map iterator (ArrayIndexOutOfBoundsException in fastutil).
            for(ServerLevel level:server.getAllLevels())for(Entity entity:level.getAllEntities()){
                if(entity==null || entity.isRemoved())continue;
                var data=entity.getPersistentData();
                if(data.hasUUID(ENTITY_PATROL) && p.id.equals(data.getUUID(ENTITY_PATROL)))
                    bodies.add(entity);
            }
        }
        for(Entity entity:bodies){
            if(entity.isRemoved())continue;
            if(entity.isAlive()){
                sumX+=entity.getX();sumZ+=entity.getZ();survivors++;
                int slot=entity.getPersistentData().getInt("BannerClaimPatrolSlot");
                if(slot>=0&&slot<p.troops.size()&&entity instanceof Mob mob)
                    MobUnitCatalog.saveSurvivor(p.troops.get(slot),mob);
            }
            MobUnitBridge.release(entity);
            entity.discard();
        }
        if(survivors>0) {
            p.x=(int)Math.round(sumX/survivors);
            p.z=(int)Math.round(sumZ/survivors);
            ServerLevel level=server.getLevel(ResourceKey.create(Registries.DIMENSION,ResourceLocation.parse(p.dimension)));
            if(level!=null) p.y=level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,p.x,p.z);
        }
        // Virtualization retains the actual last loaded position, even in a
        // Battlefield. Old anchored saves migrate to free movement above.
        p.active.clear();p.deployed=false;p.legacyNeedsAdoption=false;
        p.remainderX=p.remainderY=p.remainderZ=0;
        // If a stationary offensive/defensive regiment is virtualized mid-
        // pursuit, the actual last soldier position becomes its virtual
        // starting point and its saved rally point remains the destination.
        // This avoids leaving a virtual regiment stranded at an enemy's camp.
        if(returningFromFight && !p.marching
            &&p.behavior!=RegimentBehavior.HOLD
            &&Math.hypot((double)p.targetX-p.x,(double)p.targetZ-p.z)>3.5)
            p.marching=true;
        if(p.marching) {
            double remainingBlocks=Math.hypot((double)p.targetX-p.x,(double)p.targetZ-p.z);
            p.durationTicks=travelTicks(remainingBlocks,p.order,p.role);
            p.marching=p.durationTicks>0;
            if(!p.marching) {p.x=p.targetX;p.y=p.targetY;p.z=p.targetZ;}
            p.departureTick=server.overworld().getGameTime();
        }
        state(server).setDirty();
    }
    @SubscribeEvent public static void onDeath(LivingDeathEvent event) {
        LivingEntity entity=event.getEntity();
        if(entity.level().isClientSide() || !(entity.level() instanceof ServerLevel level))return;
        MobUnitBridge.release(entity);
        CompoundTag tag=entity.getPersistentData();if(!tag.hasUUID(ENTITY_PATROL))return;
        UUID id=tag.getUUID(ENTITY_PATROL);int slot=tag.getInt("BannerClaimPatrolSlot");
        State state=state(level.getServer());
        for(Patrol p:new ArrayList<>(state.patrols)) if(p.id.equals(id)&&slot>=0&&slot<p.troops.size()) {
            if(!entity.getUUID().equals(p.active.get(slot)))return;
            boolean heroFell=p.veterans.heroAlive()&&slot==p.veterans.heroSlot;
            if(slot!=p.veterans.heroSlot)p.veterans.fallenStack=(CompoundTag)p.troops.get(slot).save(level.getServer().registryAccess());
            heroCasualty(level.getServer(),p,slot);
            p.veterans.lostSlot(slot,false);
            p.troops.set(slot,ItemStack.EMPTY);p.active.remove(slot);state.setDirty();
            if(heroFell)for(var survivor:p.active.entrySet()){
                Entity unit=level.getEntity(survivor.getValue());if(unit!=null&&MobUnitBridge.owner(unit)==null)p.veterans.apply(unit,survivor.getKey());
            }
            for(List<Patrol> group:battleGroups(level.getServer(),state))
                if(group.contains(p))battleLog(groupKey(group),"Physical battle",
                    "Physical casualty: "+p.name+" | "+count(p)+" troops remaining.");
            if(count(p)==0) {
                if(!p.adminTest){
                    String lost= DiplomacyManager.kingdomForOwner(level.getServer(),p.owner);
                    KingdomDistinctions.record(level.getServer(),lost,"ARMY_LOSS");
                    physicalVictory(level.getServer(),event.getSource().getEntity(),p.owner);
                }
                Patrol victor=null;
                for(Patrol other:state.patrols) if(other!=p && other.dimension.equals(p.dimension)
                    && DiplomacyManager.hostileOwners(level.getServer(),p.owner,other.owner) && count(other)>0
                    && Math.hypot(other.x-p.x,other.z-p.z)<=ZOC_RADIUS) {victor=other;break;}
                if(victor!=null)battleLog(groupKey(java.util.List.of(p,victor)),"Physical battle",
                    "Regiment defeated: "+p.name+" by "+victor.name+".");
                else battleLog("loss:"+p.id,"Physical battle","Regiment lost: "+p.name+".");
                state.patrols.remove(p);state.setDirty();
            }
            break;
        }
    }
    /** One lightweight physicalization unit: a connected combat engagement, not
     * an entire Battlefield. Groups do not change battlefield membership. */
    private static final class PhysicalBattlezone {
        final String key, dimension;
        final int x,z;
        final List<Patrol> players=new ArrayList<>();
        final List<NpcKingdomManager.NpcPatrol> npcs=new ArrayList<>();
        final List<NpcKingdomManager.Kingdom> npcOwners=new ArrayList<>();
        PhysicalBattlezone(String key,String dimension,int x,int z){
            this.key=key;this.dimension=dimension;this.x=x;this.z=z;
        }
        String rosterKey(){
            List<String> ids=new ArrayList<>();
            for(Patrol p:players)ids.add("p:"+p.id);
            for(NpcKingdomManager.NpcPatrol p:npcs)ids.add("n:"+p.id);
            Collections.sort(ids);
            return String.join("|",ids);
        }
    }
    private static final Map<String,PhysicalBattlezone> DEPLOYED_BATTLEZONES=new LinkedHashMap<>();
    private static final RegimentEngagementGraph ENGAGEMENTS=new RegimentEngagementGraph();
    private static final Set<String> NPC_BATTLEZONE_MEMBERS=new HashSet<>();
    private static final Set<UUID> PLAYER_BATTLEZONE_MEMBERS=new HashSet<>();
    private static final Map<String,Long> BATTLE_DEPLOY_RETRY=new HashMap<>();
    private static MinecraftServer physicalBattleServer;
    static boolean isNpcBattlezoneParticipant(String id){return NPC_BATTLEZONE_MEMBERS.contains(id);}
    private static boolean hostile(MinecraftServer server,UUID a,UUID b){
        return DiplomacyManager.hostileOwners(server,a,b);
    }
    private static UUID ownerOf(NpcKingdomManager.Kingdom kingdom){
        return ClaimEvents.npcOwnerId(kingdom.name);
    }
    private static boolean withinBattleRadius(int x,int z,int ox,int oz){
        return Math.hypot((double)x-ox,(double)z-oz)<=BATTLE_ZONE_RADIUS;
    }
    private static void addPlayer(PhysicalBattlezone z,Patrol p,Set<UUID> assigned){
        if(assigned.add(p.id))z.players.add(p);
    }
    private static void addNpc(PhysicalBattlezone z,NpcKingdomManager.NpcPatrol p,
            NpcKingdomManager.Kingdom kingdom,Set<String> assigned){
        if(assigned.add(p.id)){z.npcs.add(p);z.npcOwners.add(kingdom);}
    }
    private static boolean enemyOfZone(MinecraftServer server,PhysicalBattlezone z,UUID owner,int x,int y){
        for(Patrol p:z.players)if(hostile(server,owner,p.owner)
            &&withinBattleRadius(x,y,p.x,p.z))return true;
        for(int i=0;i<z.npcs.size();i++)if(hostile(server,owner,ownerOf(z.npcOwners.get(i)))
            &&withinBattleRadius(x,y,z.npcs.get(i).x,z.npcs.get(i).z))return true;
        return false;
    }
    private static void addBattleReinforcements(MinecraftServer server,PhysicalBattlezone zone,
            State state,List<NpcKingdomManager.NpcPatrol> npcCompanies,
            Map<NpcKingdomManager.NpcPatrol,NpcKingdomManager.Kingdom> owners,
            Set<UUID> assignedPlayers,Set<String> assignedNpcs){
        // A company belongs to exactly one battlefield. Joining an existing
        // zone does not absorb or merge another zone, even if circles overlap.
        boolean changed;
        do{
            changed=false;
            for(NpcKingdomManager.NpcPatrol npc:npcCompanies){
                if(npc.strength<=0||assignedNpcs.contains(npc.id)
                    ||!zone.dimension.equals(npc.dimension)
                    ||!withinBattleRadius(zone.x,zone.z,npc.x,npc.z))continue;
                NpcKingdomManager.Kingdom k=owners.get(npc);
                if(k!=null&&enemyOfZone(server,zone,ownerOf(k),npc.x,npc.z)){
                    addNpc(zone,npc,k,assignedNpcs);changed=true;
                }
            }
            for(Patrol p:state.patrols){
                if(count(p)<=0||assignedPlayers.contains(p.id)
                    ||!zone.dimension.equals(p.dimension)
                    ||!withinBattleRadius(zone.x,zone.z,p.x,p.z))continue;
                if(enemyOfZone(server,zone,p.owner,p.x,p.z)){
                    addPlayer(zone,p,assignedPlayers);changed=true;
                }
            }
        }while(changed);
    }
    private static List<PhysicalBattlezone> availableBattlezones(MinecraftServer server,
            State state,List<List<Patrol>> playerBattles){
        List<PhysicalBattlezone> zones=new ArrayList<>();
        Set<UUID> assignedPlayers=new HashSet<>();
        Set<String> assignedNpcs=new HashSet<>();
        List<NpcKingdomManager.NpcPatrol> npcCompanies=new ArrayList<>();
        Map<NpcKingdomManager.NpcPatrol,NpcKingdomManager.Kingdom> owners=new IdentityHashMap<>();
        NpcKingdomManager.State npcState=NpcKingdomManager.state(server);
        if(NpcKingdomManager.simulationEnabled())
            for(NpcKingdomManager.Kingdom kingdom:npcState.kingdoms.values())
                for(NpcKingdomManager.NpcPatrol p:kingdom.patrols)if(p.strength>0){
                npcCompanies.add(p);owners.put(p,kingdom);
            }
        // Authoritative, saved moving Battlefields are the SINGLE source for
        // player-vs-player, NPC-vs-NPC and mixed combat materialization.
        for(BattleZone original:BATTLE_ZONES.values()){
            PhysicalBattlezone zone=new PhysicalBattlezone("field:"+original.id,
                original.dimension,original.x,original.z);
            for(Patrol p:state.patrols)if(count(p)>0&&original.members.contains(p.id))
                addPlayer(zone,p,assignedPlayers);
            for(NpcKingdomManager.NpcPatrol p:npcCompanies)if(original.npcMembers.contains(p.id))
                addNpc(zone,p,owners.get(p),assignedNpcs);
            if(zone.players.size()+zone.npcs.size()>=2)zones.add(zone);
        }
        // Siege fronts take precedence over generic pairwise skirmishes. All
        // companies actively fighting at one holding belong to ONE physical zone.
        // Participants are not filtered by distance from the zone's center after
        // their battle assignment has been established.
        for(NpcKingdomManager.NpcPatrol first:npcCompanies){
            if(assignedNpcs.contains(first.id)||first.disorganizedStacks>0)continue;
            NpcKingdomManager.Kingdom invading=owners.get(first);
            boolean created=false;
            for(NpcKingdomManager.Kingdom defender:npcState.kingdoms.values()){
                if(!hostile(server,ownerOf(invading),ownerOf(defender)))continue;
                for(NpcKingdomManager.Territory holding:defender.territories){
                    if((holding.garrisonSoldiers<=0&&holding.npcSiegeAttacker.isEmpty())
                        ||!first.dimension.equals(holding.dimension)
                        ||!withinBattleRadius(first.x,first.z,holding.x,holding.z)
                        ||(!holding.npcSiegeAttacker.isEmpty()
                            &&!holding.npcSiegeAttacker.equals(invading.name)))continue;
                    PhysicalBattlezone zone=new PhysicalBattlezone(
                        "hold:"+holding.dimension+":"+holding.x+":"+holding.z+":"+invading.name,
                        holding.dimension,holding.x,holding.z);
                    addNpc(zone,first,invading,assignedNpcs);
                    for(NpcKingdomManager.NpcPatrol p:npcCompanies){
                        if(assignedNpcs.contains(p.id)||p.strength<=0
                            ||(owners.get(p)==invading&&p.disorganizedStacks>0)
                            ||!holding.dimension.equals(p.dimension)
                            ||!withinBattleRadius(p.x,p.z,holding.x,holding.z))continue;
                        NpcKingdomManager.Kingdom owner=owners.get(p);
                        if(owner==invading||owner==defender)
                            addNpc(zone,p,owner,assignedNpcs);
                    }
                    addBattleReinforcements(server,zone,state,npcCompanies,owners,assignedPlayers,assignedNpcs);
                    zones.add(zone);created=true;break;
                }
                if(created)break;
            }
        }
        // Unrelated NPC skirmishes and mixed combats must not create
        // ad-hoc fixed zones. All field combat comes from saved Battlefields.
        NPC_BATTLEZONE_MEMBERS.clear();PLAYER_BATTLEZONE_MEMBERS.clear();
        for(PhysicalBattlezone z:zones){
            for(Patrol p:z.players)PLAYER_BATTLEZONE_MEMBERS.add(p.id);
            for(NpcKingdomManager.NpcPatrol p:z.npcs)NPC_BATTLEZONE_MEMBERS.add(p.id);
        }
        return zones;
    }
    private static boolean canDeployBattlePlayer(MinecraftServer server,Patrol p,int baseX,int baseZ){
        ResourceLocation dim=ResourceLocation.tryParse(p.dimension);
        if(dim==null||count(p)<=0)return false;
        ServerLevel level=server.getLevel(ResourceKey.create(Registries.DIMENSION,dim));
        if(level==null||RegimentBiomeRules.isOceanBiome(level,p.x,p.z)
            ||RegimentBiomeRules.isOceanBiome(level,baseX,baseZ))return false;
        int deployedSlots=0;
        for(int i=0;i<p.troops.size();i++)if(!p.troops.get(i).isEmpty())deployedSlots=i+1;
        if(deployedSlots==0)return false;
        int width=RegimentFormationKernel.columns(deployedSlots);
        int depth=RegimentFormationKernel.rows(deployedSlots,width);
        for(int i=0;i<p.troops.size();i++){
            ItemStack scroll=p.troops.get(i);if(scroll.isEmpty())continue;
            double[] offset=RegimentFormationKernel.slotOffset(p.formation,i,i/width,width,depth,deployedSlots);
            int x=(int)Math.floor(baseX+.5+offset[0]);
            int z=(int)Math.floor(baseZ+.5-offset[1]);
            if(!level.hasChunk(x>>4,z>>4)||RegimentBiomeRules.isOceanBiome(level,x,z))return false;
            if(p.adminTest){
                if(!BuiltInRegistries.ENTITY_TYPE.containsKey(
                    ResourceLocation.fromNamespaceAndPath("hundred_years_war","militia")))return false;
            }else{
                try{
                    Object type=scroll.getItem().getClass().getMethod("getEntityType").invoke(scroll.getItem());
                    if(!(type instanceof EntityType<?>))return false;
                }catch(ReflectiveOperationException|IllegalArgumentException ex){return false;}
            }
        }
        return true;
    }
    private static void virtualizeWholeBattle(MinecraftServer server,PhysicalBattlezone zone){
        for(Patrol p:zone.players)if(p.deployed){
            pauseForCombat(server,p); // Preserve the actual position the formation reached.
            virtualize(server,p);
        }
        for(NpcKingdomManager.NpcPatrol p:zone.npcs)
            if(p.deployed)NpcKingdomManager.virtualizeBattleCompany(server,p);
    }
    private static boolean deployWholeBattle(MinecraftServer server,PhysicalBattlezone zone){
        if(zone.players.isEmpty() && zone.npcs.isEmpty())return false;
        // A Battlefield is not an arena: each company materializes where its
        // campaign/battlefield movement actually brought it. Never place forces
        // on artificial sides of a holding or teleport existing physical soldiers.
        // Preflight only virtual companies. Live formations keep their entity UUIDs,
        // coordinates and orders when reinforcements join the same battle.
        for(Patrol p:zone.players)if(!p.deployed
            &&!canDeployBattlePlayer(server,p,p.x,p.z)){
            virtualizeWholeBattle(server,zone);return false;
        }
        for(NpcKingdomManager.NpcPatrol p:zone.npcs)if(!p.deployed
            &&!NpcKingdomManager.canDeployBattleCompany(server,p,p.x,p.z)){
            virtualizeWholeBattle(server,zone);return false;
        }
        for(Patrol p:zone.players)if(!p.deployed){
            ServerLevel level=server.getLevel(ResourceKey.create(Registries.DIMENSION,
                ResourceLocation.parse(p.dimension)));
            if(level==null){virtualizeWholeBattle(server,zone);return false;}
            pauseForCombat(server,p);
            int y=level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,p.x,p.z);
            spawn(server,p,p.x,y,p.z,1,0,0,1);
            if(!p.deployed||p.active.size()!=count(p)){
                virtualizeWholeBattle(server,zone);return false;
            }
        }
        for(int i=0;i<zone.npcs.size();i++){
            NpcKingdomManager.NpcPatrol p=zone.npcs.get(i);
            if(p.deployed)continue;
            if(!NpcKingdomManager.deployBattleCompany(server,zone.npcOwners.get(i),p,p.x,p.z)){
                virtualizeWholeBattle(server,zone);return false;
            }
        }
        // Keep physical/virtual combat mutually exclusive until the battlefield
        // commander supports mixed materialization safely.
        if(!wholeBattleDeployed(server,zone)){
            virtualizeWholeBattle(server,zone);return false;
        }
        return true;
    }
    private static boolean wholeBattleDeployed(MinecraftServer server,PhysicalBattlezone zone){
        ResourceLocation dim=ResourceLocation.tryParse(zone.dimension);
        if(dim==null)return false;
        ServerLevel level=server.getLevel(ResourceKey.create(Registries.DIMENSION,dim));
        if(level==null)return false;
        // Membership is based on saved, slot-indexed physical rosters. A
        // soldier UUID disappearing temporarily from Minecraft's loaded
        // entity lookup does NOT justify despawning every linked regiment.
        // Death handlers reconcile real casualties; chunk unloading is not
        // a death or an instruction to rebuild the battle.
        for(Patrol p:zone.players)
            if(!p.deployed||p.active.size()!=count(p)
                ||RegimentBiomeRules.isOceanBiome(level,p.x,p.z))return false;
        for(NpcKingdomManager.NpcPatrol p:zone.npcs)
            if(!p.deployed||p.deployedUnits.size()!=p.strength
                ||RegimentBiomeRules.isOceanBiome(level,p.x,p.z))return false;
        return true;
    }
    /**
     * Native targeting declares physical engagement links. Virtual combat needs
     * no soldier-level targets: it declares lightweight links from the same
     * combat ranges used to resolve virtual casualties. NPC-to-NPC virtual
     * targeting uses each company's nearest hostile regiment, just as the
     * virtual kingdom combat resolver does.
     */
    private static List<PhysicalBattlezone> engagementGroups(MinecraftServer server,
            List<PhysicalBattlezone> battlezones,long now){
        Map<String,Patrol> players=new LinkedHashMap<>();
        Map<String,NpcKingdomManager.NpcPatrol> npcs=new LinkedHashMap<>();
        Map<String,NpcKingdomManager.Kingdom> npcOwners=new HashMap<>();
        Map<String,UUID> owners=new HashMap<>();
        Map<String,String> dimensions=new HashMap<>();
        Map<String,int[]> positions=new HashMap<>();
        Map<UUID,String> soldierCompany=new HashMap<>();
        for(PhysicalBattlezone zone:battlezones){
            for(Patrol p:zone.players){
                String key="p:"+p.id;
                players.put(key,p);owners.put(key,p.owner);
                dimensions.put(key,p.dimension);positions.put(key,new int[]{p.x,p.z});
                if(p.deployed)for(UUID soldier:p.active.values())soldierCompany.put(soldier,key);
            }
            for(int i=0;i<zone.npcs.size();i++){
                NpcKingdomManager.NpcPatrol p=zone.npcs.get(i);
                NpcKingdomManager.Kingdom kingdom=zone.npcOwners.get(i);
                String key="n:"+p.id;
                npcs.put(key,p);npcOwners.put(key,kingdom);
                owners.put(key,ownerOf(kingdom));
                dimensions.put(key,p.dimension);positions.put(key,new int[]{p.x,p.z});
                if(p.deployed)for(UUID soldier:p.deployedUnits.values())soldierCompany.put(soldier,key);
            }
        }
        Map<String,String> nearestNpc=new HashMap<>();
        Map<String,Double> nearestNpcDistance=new HashMap<>();
        for(PhysicalBattlezone zone:battlezones){
            List<String> participants=new ArrayList<>();
            for(Patrol p:zone.players)participants.add("p:"+p.id);
            for(NpcKingdomManager.NpcPatrol p:zone.npcs)participants.add("n:"+p.id);
            for(int i=0;i<participants.size();i++)for(int j=i+1;j<participants.size();j++){
                String a=participants.get(i),b=participants.get(j);
                if(!dimensions.get(a).equals(dimensions.get(b))
                    ||!hostile(server,owners.get(a),owners.get(b)))continue;
                int[] aa=positions.get(a),bb=positions.get(b);
                double dx=(double)aa[0]-bb[0],dz=(double)aa[1]-bb[1];
                double distanceSq=dx*dx+dz*dz;
                Patrol pa=players.get(a),pb=players.get(b);
                NpcKingdomManager.NpcPatrol na=npcs.get(a),nb=npcs.get(b);
                boolean physicalA=pa!=null?pa.deployed:na.deployed;
                boolean physicalB=pb!=null?pb.deployed:nb.deployed;
                // Native AI can temporarily lose a target. Keep an existing
                // link while its regiments still meet the relevant combat
                // commitment range; otherwise a physical pair would split,
                // immediately become a virtual/physical pair, and re-link.
                // New links between physical groups still require native
                // targeting or actual close combat, not mere spotting.
                if(physicalA&&physicalB){
                    double activeRange=128.0;
                    if(pa!=null&&pb!=null)
                        activeRange=Math.min(128.0,Math.max(engagementChunks(pa),engagementChunks(pb))*16.0);
                    else if(pa!=null||pb!=null)
                        activeRange=Math.min(128.0,effectiveSightChunks(pa!=null?pa:pb)*16.0);
                    if(distanceSq<=32.0*32.0
                        ||(ENGAGEMENTS.linked(a,b,now)&&distanceSq<=activeRange*activeRange))
                        ENGAGEMENTS.observe(a,b,now);
                    continue;
                }
                if(na!=null&&nb!=null){
                    if(distanceSq>128.0*128.0)continue;
                    if(distanceSq<nearestNpcDistance.getOrDefault(a,Double.MAX_VALUE)){
                        nearestNpc.put(a,b);nearestNpcDistance.put(a,distanceSq);
                    }
                    if(distanceSq<nearestNpcDistance.getOrDefault(b,Double.MAX_VALUE)){
                        nearestNpc.put(b,a);nearestNpcDistance.put(b,distanceSq);
                    }
                    continue;
                }
                double range;
                if(pa!=null&&pb!=null){
                    range=Math.min(128.0,Math.max(engagementChunks(pa),engagementChunks(pb))*16.0);
                    if(!spotted(pa,pb)&&!spotted(pb,pa))continue;
                }else{
                    Patrol p=pa!=null?pa:pb;
                    range=Math.min(128.0,effectiveSightChunks(p)*16.0);
                }
                if(distanceSq<=range*range)ENGAGEMENTS.observe(a,b,now);
            }
        }
        for(var entry:nearestNpc.entrySet())ENGAGEMENTS.observe(entry.getKey(),entry.getValue(),now);
        // Read native targets only from registered soldier UUIDs. No entity
        // world scans, new targeting AI, or forced movement orders.
        Map<String,ServerLevel> levels=new HashMap<>();
        for(var entry:soldierCompany.entrySet()){
            String attacker=entry.getValue();
            String dimension=dimensions.get(attacker);
            ServerLevel level=levels.get(dimension);
            if(level==null){
                ResourceLocation dim=ResourceLocation.tryParse(dimension);
                level=dim==null?null:server.getLevel(ResourceKey.create(Registries.DIMENSION,dim));
                if(level==null)continue;
                levels.put(dimension,level);
            }
            Entity entity=level.getEntity(entry.getKey());
            if(!(entity instanceof Mob mob)||!mob.isAlive())continue;
            LivingEntity target=mob.getTarget();
            if(target==null||!target.isAlive())continue;
            String defender=soldierCompany.get(target.getUUID());
            if(defender!=null&&!attacker.equals(defender)
                &&dimensions.get(attacker).equals(dimensions.get(defender))
                &&hostile(server,owners.get(attacker),owners.get(defender)))
                ENGAGEMENTS.observe(attacker,defender,now);
        }
        Set<String> active=new LinkedHashSet<>(players.keySet());
        active.addAll(npcs.keySet());
        List<PhysicalBattlezone> groups=new ArrayList<>();
        for(Set<String> component:ENGAGEMENTS.components(active,now)){
            String first=component.iterator().next();
            int[] at=positions.get(first);
            String id="engagement:"+UUID.nameUUIDFromBytes(String.join("|",component)
                .getBytes(java.nio.charset.StandardCharsets.UTF_8));
            PhysicalBattlezone group=new PhysicalBattlezone(id,dimensions.get(first),at[0],at[1]);
            for(String member:component){
                Patrol player=players.get(member);
                if(player!=null)group.players.add(player);
                else{
                    group.npcs.add(npcs.get(member));
                    group.npcOwners.add(npcOwners.get(member));
                }
            }
            groups.add(group);
        }
        return groups;
    }
    private static boolean engagementObserverNearby(MinecraftServer server,
            PhysicalBattlezone group,int radius){
        ResourceLocation dim=ResourceLocation.tryParse(group.dimension);
        ServerLevel level=dim==null?null:server.getLevel(ResourceKey.create(Registries.DIMENSION,dim));
        if(level==null)return false;
        double radiusSq=(double)radius*radius;
        for(ServerPlayer viewer:level.players()){
            for(Patrol p:group.players){
                double dx=viewer.getX()-p.x,dz=viewer.getZ()-p.z;
                if(dx*dx+dz*dz<=radiusSq)return true;
            }
            for(NpcKingdomManager.NpcPatrol p:group.npcs){
                double dx=viewer.getX()-p.x,dz=viewer.getZ()-p.z;
                if(dx*dx+dz*dz<=radiusSq)return true;
            }
        }
        return false;
    }
    private static boolean engagementPinned(PhysicalBattlezone group){
        for(Patrol p:group.players)
            if(RegimentChunkloadTest.isPinned("player:"+p.id))return true;
        for(NpcKingdomManager.NpcPatrol p:group.npcs)
            if(RegimentChunkloadTest.isPinned("npc:"+p.id))return true;
        return false;
    }
    private static boolean anyPhysical(PhysicalBattlezone group){
        for(Patrol p:group.players)if(p.deployed)return true;
        for(NpcKingdomManager.NpcPatrol p:group.npcs)if(p.deployed)return true;
        return false;
    }
    private static void updatePhysicalBattlezones(MinecraftServer server,State state,List<List<Patrol>> battles){
        if(physicalBattleServer!=server){
            DEPLOYED_BATTLEZONES.clear();ENGAGEMENTS.clear();
            NPC_BATTLEZONE_MEMBERS.clear();PLAYER_BATTLEZONE_MEMBERS.clear();
            BATTLE_DEPLOY_RETRY.clear();physicalBattleServer=server;
        }
        List<PhysicalBattlezone> available=availableBattlezones(server,state,battles);
        long now=server.overworld().getGameTime();
        List<PhysicalBattlezone> groups=engagementGroups(server,available,now);
        DEPLOYED_BATTLEZONES.clear();
        Set<String> current=new HashSet<>();
        for(PhysicalBattlezone group:groups){
            current.add(group.key);
            boolean active=anyPhysical(group);
            // Physicalization is measured from actual regiment locations,
            // NOT from the moving Battlefield's eight-chunk center.
            int distance=active?DEACTIVATE_DISTANCE:ACTIVATE_DISTANCE;
            if(!engagementPinned(group)&&!engagementObserverNearby(server,group,distance)){
                if(active)virtualizeWholeBattle(server,group);
                BATTLE_DEPLOY_RETRY.remove(group.key);
                continue;
            }
            if(wholeBattleDeployed(server,group)){
                DEPLOYED_BATTLEZONES.put(group.key,group);
                BATTLE_DEPLOY_RETRY.remove(group.key);
                continue;
            }
            if(now<BATTLE_DEPLOY_RETRY.getOrDefault(group.key,0L)){
                // No physical-versus-virtual pair while a linked participant
                // is waiting for its terrain/roster to be spawnable.
                if(active)virtualizeWholeBattle(server,group);
                continue;
            }
            if(deployWholeBattle(server,group)){
                DEPLOYED_BATTLEZONES.put(group.key,group);
                BATTLE_DEPLOY_RETRY.remove(group.key);
            }else BATTLE_DEPLOY_RETRY.put(group.key,now+100L);
        }
        BATTLE_DEPLOY_RETRY.keySet().retainAll(current);
    }

    private static void recoverPlayerRegiments(MinecraftServer server,State state){
        long now=server.overworld().getGameTime();
        for(Patrol p:state.patrols){
            if(p.disorganizedStacks<=0)continue;
            long delta=p.recoveryLastTick<=0?0:Math.max(0,Math.min(200,now-p.recoveryLastTick));
            p.recoveryLastTick=now;
            if(p.marching||p.deployed&&isPhysicalMarching(p)||zoneOf(p)!=null)continue;
            // A linked player can reorganize on their own holding. This lookup
            // uses saved holding data, even if the owner is offline.
            boolean home=ClaimEvents.isFriendlyRegimentTerritory(server,p.owner,p.dimension,p.x,p.z);
            double support=0;int recovering=1;
            for(Patrol friend:state.patrols)if(friend!=p&&friend.dimension.equals(p.dimension)
                &&DiplomacyManager.alliedOwners(server,p.owner,friend.owner)
                &&BattlefieldMath.inside(p.x,p.z,friend.x,friend.z,BattlefieldMath.SUPPORT_RADIUS)){
                if(friend.disorganizedStacks==0)support+=playerCombatStrength(friend);
                else recovering++;
            }
            support/=recovering; // share scarce organized support among the recovering regiments
            double rate=BattlefieldMath.recoveryRate(home,support);
            if(rate<=0||delta<=0)continue;
            p.disorganizationWork=Math.max(0,p.disorganizationWork-delta*rate);
            if(p.disorganizationWork<.01){p.disorganizationWork=0;p.disorganizedStacks=0;}
            state.setDirty();
        }
    }
    private static boolean isPhysicalMarching(Patrol p){return p.marching;}
    private static void refreshPhysicalPosition(MinecraftServer server,Patrol p){
        var dim=ResourceLocation.tryParse(p.dimension);
        if(dim==null)return;
        var level=server.getLevel(ResourceKey.create(Registries.DIMENSION,dim));
        if(level==null)return;
        double x=0,z=0;int n=0;
        for(UUID id:p.active.values()){Entity entity=level.getEntity(id);
            if(entity!=null&&entity.isAlive()){x+=entity.getX();z+=entity.getZ();n++;}}
        if(n>0){int nx=(int)Math.round(x/n),nz=(int)Math.round(z/n);
            if(p.x!=nx||p.z!=nz){p.x=nx;p.z=nz;state(server).setDirty();}}
    }
    @SubscribeEvent public static void onTick(ServerTickEvent.Post event) {
        long benchmarkStart=RegimentBenchmarkServer.beginTask();
        try {
        MinecraftServer server=event.getServer();
        // Actual recruited-flyer orders must steer every tick. The company
        // simulation below intentionally retains its low-cost 40-tick cadence.
        MobUnitBridge.tickFlight(server);
        if(server.overworld().getGameTime()%40!=0)return;
        State s=state(server);
        maybePruneDuplicatePatrolBodies(server,s,server.overworld().getGameTime());
        for(Patrol p:s.patrols)if(p.deployed){
            refreshPhysicalPosition(server,p);
            advanceRouteIfArrived(server,p);
            syncPhysicalAttackMove(p);
        }
        // A follow session does not request chunk loads or materialization.
        // Update just once at this existing strategic cadence.
        for(Patrol p:s.patrols)if(p.followOwner)maintainOwnerFollow(server,s,p);
        List<List<Patrol>> battles=battleGroups(server,s);
        updatePhysicalBattlezones(server,s,battles);
        if(server.overworld().getGameTime()%200==0)recoverPlayerRegiments(server,s);
        for(Patrol p:new ArrayList<>(s.patrols)) {
            if(p.dimension.isBlank())continue;
            if (inCombat(server,s,p)) pauseForCombat(server,p);
            else resumeAfterCombat(server,p);
            position(server,p);
            // Battlefield participants follow their linked engagement groups;
            // unrelated regiments may stay virtual while this company fights.
            if(PLAYER_BATTLEZONE_MEMBERS.contains(p.id)){
                // The physical formation obeys normal marching/retreat orders;
                // Battlefield membership does not anchor or immobilize it.
                if(p.deployed){
                    ServerLevel activeLevel=server.getLevel(ResourceKey.create(Registries.DIMENSION,ResourceLocation.parse(p.dimension)));
                    if(activeLevel!=null){
                        BannerAI.ensure("player:"+p.id,activeLevel,p.active.values(),p.targetX,p.targetZ);
                        BannerAI.refresh("player:"+p.id,p.targetX,p.targetZ,p.marching);
                        syncPhysicalAttackMove(p);
                    }
                }else BannerAI.unregister("player:"+p.id);
                continue;
            }
            if(p.marching && !p.deployed) {
                for(Patrol other:s.patrols) {
                    if(other==p || other.dimension.isBlank() || !p.dimension.equals(other.dimension) || !DiplomacyManager.hostileOwners(server,p.owner,other.owner))continue;
                    position(server,other);
                    if(canEngage(server,s,p,other)) {
                        pauseForCombat(server,p);
                        s.setDirty();break;
                    }
                }
            }
            if(p.deployed) {
                ServerLevel activeLevel=server.getLevel(ResourceKey.create(Registries.DIMENSION,ResourceLocation.parse(p.dimension)));
                if(activeLevel!=null) {
                    double xx=0,zz=0;int live=0;
                    for(UUID uuid:p.active.values()) {
                        Entity entity=activeLevel.getEntity(uuid);
                        if(entity!=null && entity.isAlive()) {xx+=entity.getX();zz+=entity.getZ();live++;}
                    }
                    if(live>0){
                        p.x=(int)Math.round(xx/live);p.z=(int)Math.round(zz/live);
                        p.remainderX=p.remainderY=p.remainderZ=0;
                    }
                }
                // Physical companies that enter an ocean biome return to the
                // virtual simulation; their existing roster and orders survive.
                if(activeLevel!=null && RegimentBiomeRules.isOceanBiome(activeLevel,p.x,p.z)){
                    virtualize(server,p);s.setDirty();
                    continue;
                }
                boolean combat = inCombat(server,s,p);
                if(!combat&&!p.veterans.encounter.isEmpty())p.veterans.encounter("");
                // Shared production regiment formation remains active during
                // combat; native HYW targets and attack goals remain authoritative.
                if(activeLevel!=null){
                    BannerAI.ensure("player:"+p.id,activeLevel,p.active.values(),p.targetX,p.targetZ);
                    BannerAI.refresh("player:"+p.id,p.targetX,p.targetZ,p.marching);
                    syncPhysicalAttackMove(p);
                }else BannerAI.unregister("player:"+p.id);
                if(!RegimentChunkloadTest.isPinned("player:"+p.id)
                    && !nearby(server,p,DEACTIVATE_DISTANCE)){
                    virtualize(server,p);s.setDirty();
                }
            } else if(count(p)>0 && groupOf(battles,p)==null && nearby(server,p,ACTIVATE_DISTANCE)) {
                spawn(server,p);
                s.setDirty();
            }
        }
        // Company movement is now driven each server tick by Realmforge own regiment controller.
        for(Patrol company:s.patrols)if(company.deployed&&!company.active.isEmpty()){
            var dim=ResourceLocation.tryParse(company.dimension);
            ServerLevel level=dim==null?null:server.getLevel(ResourceKey.create(Registries.DIMENSION,dim));
            if(level!=null)MobUnitBridge.tick(level,company.owner,company.active.values(),
                company.targetX,company.targetZ,company.marching);
        }
        processBattles(server,s,server.overworld().getGameTime());
        processNpcSkirmishes(server,s,server.overworld().getGameTime());
        if(server.overworld().getGameTime()%100==0) notifyContacts(server,s);
        if(server.overworld().getGameTime()%100==0) {
            for(ServerPlayer player:server.getPlayerList().getPlayers()) {
                // Synchronize only currently deployed recruited vanilla mob UUIDs to their owner.
                // HYW F4 can render/select them locally without ever casting them to a HYW soldier.
                List<UUID> playerMobIds=new ArrayList<>();
                for(Patrol own:s.patrols) {
                    if(!own.deployed||!own.owner.equals(player.getUUID())||playerMobIds.size()>=512)continue;
                    var loc=ResourceLocation.tryParse(own.dimension);
                    ServerLevel active=loc==null?null:server.getLevel(ResourceKey.create(Registries.DIMENSION,loc));
                    if(active==null||active!=player.serverLevel())continue;
                    for(UUID id:own.active.values()){
                        Entity recruited=active.getEntity(id);
                        if(recruited instanceof Mob && player.getUUID().equals(MobUnitBridge.owner(recruited)))
                            playerMobIds.add(id);
                        if(playerMobIds.size()>=512)break;
                    }
                }
                sendF4Roster(player,playerMobIds,server.overworld().getGameTime());
                periodicSnapshot(player);
            }
        }
    
        } finally {RegimentBenchmarkServer.finishTask("patrol",benchmarkStart);}
    }
    private static boolean friendly(MinecraftServer server, Patrol a, Patrol b) {
        return DiplomacyManager.alliedOwners(server,a.owner,b.owner);
    }
    private static boolean hostileTo(MinecraftServer server, Patrol p, ServerPlayer player) {
        return p.adminTest || DiplomacyManager.hostileOwners(server,p.owner,player.getUUID());
    }
    private static Patrol controlling(ServerPlayer player) {
        State s=state(player.server);
        for(Patrol p:s.patrols) {
            if(count(p)==0 || !p.dimension.equals(player.level().dimension().location().toString()) || !hostileTo(player.server,p,player))continue;
            if(Math.hypot(player.getX()-p.x,player.getZ()-p.z)<=ZOC_RADIUS)return p;
        }
        return null;
    }
    @SubscribeEvent public static void preventBreak(BlockEvent.BreakEvent event) {
        if(event.getPlayer() instanceof ServerPlayer player && controlling(player)!=null)event.setCanceled(true);
    }
    @SubscribeEvent public static void preventPlace(BlockEvent.EntityPlaceEvent event) {
        if(event.getEntity() instanceof ServerPlayer player && controlling(player)!=null)event.setCanceled(true);
    }
    @SubscribeEvent public static void preventUse(PlayerInteractEvent.RightClickBlock event) {
        if(event.getEntity() instanceof ServerPlayer player && controlling(player)!=null)event.setCanceled(true);
    }
    private static int showPhysicalBattlezones(ServerPlayer player){
        player.sendSystemMessage(Component.literal("Physical engagement groups: "
            +DEPLOYED_BATTLEZONES.size()+" active; "+ENGAGEMENTS.linkCount()
            +" target/virtual links (30s grace, 8/12 chunk transition)"));
        for(PhysicalBattlezone group:DEPLOYED_BATTLEZONES.values())
            player.sendSystemMessage(Component.literal("  "+group.key+" @ "
                +group.x+","+group.z+" | player regiments="+group.players.size()
                +" NPC regiments="+group.npcs.size()));
        return 1;
    }
    @SubscribeEvent public static void commands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("bannerclaimpatrol")
            .requires(src->src.hasPermission(2))
            .then(Commands.literal("revealall").executes(ctx->toggleRevealAll(ctx.getSource().getPlayerOrException())))
            .then(Commands.literal("battlezones").executes(ctx->showPhysicalBattlezones(ctx.getSource().getPlayerOrException())))
            .then(Commands.literal("spawn")
                .then(Commands.literal("enemy").then(Commands.argument("count",IntegerArgumentType.integer(1,10)).executes(ctx->testSpawn(ctx.getSource().getPlayerOrException(),true,IntegerArgumentType.getInteger(ctx,"count")))))
                .then(Commands.literal("friendly").then(Commands.argument("count",IntegerArgumentType.integer(1,10)).executes(ctx->testSpawn(ctx.getSource().getPlayerOrException(),false,IntegerArgumentType.getInteger(ctx,"count"))))))
            .then(Commands.literal("list").executes(ctx->{ServerPlayer player=ctx.getSource().getPlayerOrException();for(Patrol p:state(player.server).patrols)if(p.adminTest)player.sendSystemMessage(Component.literal(p.name+" ["+p.id+"] "+p.x+","+p.z+" troops="+count(p)));return 1;}))
            .then(Commands.literal("info").then(Commands.argument("id",StringArgumentType.word()).executes(ctx->{ServerPlayer player=ctx.getSource().getPlayerOrException();String id=StringArgumentType.getString(ctx,"id");for(Patrol p:state(player.server).patrols)if(p.adminTest && (p.id.toString().equals(id)||p.name.equals(id))){position(player.server,p);player.sendSystemMessage(Component.literal(p.name+" at "+p.x+","+p.y+","+p.z+" destination "+p.targetX+","+p.targetZ+" remaining="+(p.durationTicks/20)+"s soldiers="+count(p)+" active="+p.deployed+" marching="+p.marching));return 1;}return 0;})))
            .then(Commands.literal("remove").then(Commands.argument("id",StringArgumentType.word()).executes(ctx->{ServerPlayer player=ctx.getSource().getPlayerOrException();String id=StringArgumentType.getString(ctx,"id");State s=state(player.server);for(Patrol p:new ArrayList<>(s.patrols))if(p.adminTest && (p.id.toString().equals(id)||p.name.equals(id))){if(p.deployed)virtualize(player.server,p);s.patrols.remove(p);s.setDirty();return 1;}return 0;})))
            .then(Commands.literal("clear").executes(ctx->{ServerPlayer player=ctx.getSource().getPlayerOrException();State s=state(player.server);for(Patrol p:new ArrayList<>(s.patrols))if(p.adminTest){if(p.deployed)virtualize(player.server,p);s.patrols.remove(p);}s.setDirty();return 1;}))
            .then(Commands.literal("move").then(Commands.argument("id",StringArgumentType.word()).then(Commands.argument("x",IntegerArgumentType.integer(-29999984,29999984)).then(Commands.argument("z",IntegerArgumentType.integer(-29999984,29999984)).executes(ctx->{ServerPlayer player=ctx.getSource().getPlayerOrException();String id=StringArgumentType.getString(ctx,"id");for(Patrol p:state(player.server).patrols)if(p.adminTest && (p.id.toString().equals(id)||p.name.equals(id))){position(player.server,p);if(inCombat(player.server,state(player.server),p)) return 0;p.targetX=IntegerArgumentType.getInteger(ctx,"x");p.targetZ=IntegerArgumentType.getInteger(ctx,"z");p.targetY=p.y;p.durationTicks=travelTicks(Math.hypot(p.targetX-p.x,p.targetZ-p.z),p.order,p.role);p.departureTick=player.server.overworld().getGameTime();p.marching=p.durationTicks>0;state(player.server).setDirty();return 1;}return 0;}))))));
    }
    private static int testSpawn(ServerPlayer player,boolean enemy,int n) {
        State s=state(player.server);
        Patrol p=new Patrol(enemy?UUID.randomUUID():player.getUUID(),"TestPatrol"+(s.patrols.size()+1));
        p.adminTest=true;p.dimension=player.level().dimension().location().toString();p.x=player.getBlockX();p.y=player.getBlockY();p.z=player.getBlockZ();
        p.targetX=p.x;p.targetY=p.y;p.targetZ=p.z;
        ItemStack marker=new ItemStack(net.minecraft.world.item.Items.PAPER);
        for(int i=0;i<n;i++)p.troops.set(i,marker.copy());
        s.patrols.add(p);s.setDirty();
        player.sendSystemMessage(Component.literal("Spawned "+p.name+" ID "+p.id+" ("+n+" militia)."));return 1;
    }

}
