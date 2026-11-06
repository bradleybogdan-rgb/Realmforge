package com.bannerclaim;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import net.minecraft.server.level.*;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.animal.*;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.*;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Causal attribution: never blames the nearest player for an environmental incident. */
public final class EnvironmentalResponsibility {
    public enum Kind { ACTION, FIRE, EXPLOSION, PROJECTILE }
    private record Cause(UUID actor,Kind kind) {}
    private record Owner(UUID actor) {}
    private record Key(ServerLevel level,BlockPos pos) {}
    private record Change(Key key,BlockState before,BlockState after,Cause cause,boolean ownTnt) {}
    private record Debt(UUID actor,BlockPos pos,String realm,String criterion,String reason,int count,int local,long tenths,int deedCount) {
        Debt(UUID actor,BlockPos pos,String realm,String criterion,String reason,int count,int local,long tenths){
            this(actor,pos,realm,criterion,reason,count,local,tenths,count);
        }
    }
    private static final String ACTOR="BannerClaimResponsiblePlayer",BURN_ACTOR="BannerClaimBurnActor",BURN_UNTIL="BannerClaimBurnUntil";
    private static final ThreadLocal<ArrayDeque<Cause>> CAUSES=ThreadLocal.withInitial(ArrayDeque::new);
    private static final Map<Key,Change> CHANGES=new LinkedHashMap<>();
    private static final Map<ServerLevel,State> LIVE_STATES=new IdentityHashMap<>();
    private static final SavedData.Factory<State> FACTORY=new SavedData.Factory<>(State::new,State::load,null);
    static final class State extends SavedData {
        final Map<Long,Owner> owners=new LinkedHashMap<>();final Map<String,Debt> debts=new LinkedHashMap<>();
        static State load(CompoundTag tag,net.minecraft.core.HolderLookup.Provider ignored){
            State s=new State();for(Tag raw:tag.getList("owners",Tag.TAG_COMPOUND)){
                if(s.owners.size()>=8192)break;CompoundTag n=(CompoundTag)raw;if(n.hasUUID("actor"))s.owners.put(n.getLong("pos"),new Owner(n.getUUID("actor")));
            }
            for(Tag raw:tag.getList("debts",Tag.TAG_COMPOUND)){
                if(s.debts.size()>=1024)break;CompoundTag n=(CompoundTag)raw;if(!n.hasUUID("actor"))continue;
                Debt d=new Debt(n.getUUID("actor"),BlockPos.of(n.getLong("pos")),n.getString("realm"),n.getString("criterion"),n.getString("reason"),Math.max(0,n.getInt("count")),Math.max(0,Math.min(100,n.getInt("local"))),Math.max(0,Math.min(1000000,n.getLong("tenths"))),
                    n.contains("deedCount")?Math.max(0,n.getInt("deedCount")):Math.max(0,n.getInt("count")));s.debts.put(debtKey(d),d);
            }return s;
        }
        @Override public CompoundTag save(CompoundTag tag,net.minecraft.core.HolderLookup.Provider ignored){
            ListTag ownersTag=new ListTag();owners.forEach((pos,owner)->{CompoundTag n=new CompoundTag();n.putLong("pos",pos);n.putUUID("actor",owner.actor);ownersTag.add(n);});tag.put("owners",ownersTag);
            ListTag debtsTag=new ListTag();for(Debt d:debts.values()){CompoundTag n=new CompoundTag();n.putUUID("actor",d.actor);n.putLong("pos",d.pos.asLong());n.putString("realm",d.realm);n.putString("criterion",d.criterion);n.putString("reason",d.reason);n.putInt("count",d.count);n.putInt("local",d.local);n.putLong("tenths",d.tenths);n.putInt("deedCount",d.deedCount);debtsTag.add(n);}tag.put("debts",debtsTag);return tag;
        }
    }
    private static State state(ServerLevel level){return LIVE_STATES.computeIfAbsent(level,l->l.getDataStorage().computeIfAbsent(FACTORY,"bannerclaim_environment_v1"));}
    private static Cause current(){return CAUSES.get().peek();}
    public static void begin(UUID actor,Kind kind){CAUSES.get().push(new Cause(actor,kind));}
    public static void end(){if(!CAUSES.get().isEmpty())CAUSES.get().pop();}
    public static UUID actor(Entity entity){return actor(entity,0);}
    private static UUID actor(Entity entity,int depth){
        if(entity==null||depth>4)return null;
        if(entity instanceof ServerPlayer player)return player instanceof net.neoforged.neoforge.common.util.FakePlayer?null:player.getUUID();
        if(entity.getPersistentData().hasUUID("BannerClaimDetonator")&&entity.level().getGameTime()<=entity.getPersistentData().getLong("BannerClaimDetonatorUntil"))return entity.getPersistentData().getUUID("BannerClaimDetonator");
        UUID direct=null;
        if(entity instanceof Projectile projectile)direct=actor(projectile.getOwner(),depth+1);
        else if(entity instanceof PrimedTnt tnt)direct=actor(tnt.getOwner(),depth+1);
        else if(entity instanceof LightningBolt bolt)direct=actor(bolt.getCause(),depth+1);
        else if(entity instanceof AreaEffectCloud cloud)direct=actor(cloud.getOwner(),depth+1);
        if(direct!=null)return direct;
        if(entity.getPersistentData().hasUUID(ACTOR)&&(!entity.getPersistentData().contains("BannerClaimActorUntil")||entity.level().getGameTime()<=entity.getPersistentData().getLong("BannerClaimActorUntil")))return entity.getPersistentData().getUUID(ACTOR);
        if(entity instanceof OwnableEntity pet){UUID owner=pet.getOwnerUUID();var server=entity.getServer();return owner!=null&&server!=null&&(server.getPlayerList().getPlayer(owner)!=null||server.getProfileCache()!=null&&server.getProfileCache().get(owner).isPresent())?owner:null;}return null;
    }
    public static void beginExplosion(Explosion explosion){
        Cause current=current();UUID id=current==null?null:current.actor;
        if(id==null)id=actor(explosion.getIndirectSourceEntity());if(id==null)id=actor(explosion.getDirectSourceEntity());
        if(id==null&&current()!=null)id=current().actor;begin(id,Kind.EXPLOSION);
    }
    public static void beginProjectile(Projectile projectile){begin(actor(projectile),Kind.PROJECTILE);}
    public static void beginLightning(LightningBolt bolt){begin(actor(bolt),Kind.FIRE);}
    public static void beginTnt(Level level,BlockPos pos,LivingEntity igniter){
        UUID id=actor(igniter);if(id==null&&current()!=null)id=current().actor;
        if(id==null&&level instanceof ServerLevel server)id=ownerAt(server,pos);begin(id,Kind.EXPLOSION);
    }
    private static boolean tracked(BlockState state){return state.getBlock() instanceof BaseFireBlock||state.is(Blocks.TNT)||state.getFluidState().is(net.minecraft.tags.FluidTags.LAVA);}
    private static UUID ownerAt(ServerLevel level,BlockPos pos){
        State s=state(level);Owner owner=s.owners.get(pos.asLong());if(owner==null)return null;
        if(!level.hasChunkAt(pos))return null;
        if(!tracked(level.getBlockState(pos))){s.owners.remove(pos.asLong());s.setDirty();return null;}
        return owner.actor;
    }
    public static void beginFire(Level level,BlockPos pos){
        UUID id=level instanceof ServerLevel server?ownerAt(server,pos):null;begin(id,Kind.FIRE);
    }
    public static Object beforeBlock(Level level,BlockPos pos,BlockState after){
        Cause cause=current();if(!(level instanceof ServerLevel server))return null;
        if(cause==null||cause.actor==null){
            State existing=LIVE_STATES.get(server);
            if(existing!=null&&existing.owners.containsKey(pos.asLong())&&server.hasChunkAt(pos)){
                BlockState before=server.getBlockState(pos);
                if(!tracked(after)||!tracked(before)||before.getBlock()!=after.getBlock()){existing.owners.remove(pos.asLong());existing.setDirty();}
            }return null;
        }
        BlockState before=server.getBlockState(pos);Owner previous=state(server).owners.get(pos.asLong());
        return new Change(new Key(server,pos.immutable()),before,after,cause,before.is(Blocks.TNT)&&previous!=null&&previous.actor.equals(cause.actor));
    }
    public static void afterBlock(Object token,boolean success){
        if(!(token instanceof Change captured)||!success)return;
        Change change=new Change(captured.key,captured.before,captured.key.level.getBlockState(captured.key.pos),captured.cause,captured.ownTnt);
        if(change.before.equals(change.after))return;Cause cause=change.cause;
        State s=state(change.key.level);long pos=change.key.pos.asLong();
        if(tracked(change.after)){
            if(!s.owners.containsKey(pos)&&s.owners.size()>=8192)s.owners.remove(s.owners.keySet().iterator().next());
            s.owners.put(pos,new Owner(cause.actor));s.setDirty();
        }else if(s.owners.remove(pos)!=null)s.setDirty();
        Change prior=CHANGES.get(change.key);
        if(prior==null&&!damaging(change))return;
        if(prior!=null)change=new Change(change.key,prior.before,change.after,cause,prior.ownTnt);
        if(CHANGES.containsKey(change.key)||CHANGES.size()<8192)CHANGES.put(change.key,change);
    }
    static boolean countsAsDamage(BlockState before,BlockState after,Kind kind,boolean ownTnt,boolean attributed){
        if(!attributed)return false;boolean newFire=after.getBlock() instanceof BaseFireBlock||after.getFluidState().is(net.minecraft.tags.FluidTags.LAVA);
        boolean oldFire=before.getBlock() instanceof BaseFireBlock||before.getFluidState().is(net.minecraft.tags.FluidTags.LAVA);
        return EnvironmentalRules.damage(before.isAir(),oldFire,newFire,before.getBlock()==after.getBlock(),kind==Kind.ACTION,ownTnt,attributed);
    }
    private static boolean damaging(Change c){return countsAsDamage(c.before,c.after,c.cause.kind,c.ownTnt,c.cause.actor!=null);
    }
    @SubscribeEvent public void onJoin(EntityJoinLevelEvent event){
        if(!(event.getLevel() instanceof ServerLevel level))return;Entity entity=event.getEntity();
        if(!(entity instanceof Projectile)&&!(entity instanceof PrimedTnt)&&!(entity instanceof LightningBolt)&&!(entity instanceof AreaEffectCloud)
            &&!(entity instanceof net.minecraft.world.entity.vehicle.MinecartTNT)&&!(entity instanceof net.minecraft.world.entity.boss.enderdragon.EndCrystal))return;
        UUID id=actor(entity);if(id==null&&current()!=null)id=current().actor;
        if(id==null&&entity instanceof PrimedTnt)id=ownerAt(level,entity.blockPosition());
        if(id!=null)entity.getPersistentData().putUUID(ACTOR,id);
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public void onAttack(AttackEntityEvent event){
        if(!event.isCanceled()&&event.getEntity() instanceof ServerPlayer player&&event.getTarget() instanceof net.minecraft.world.entity.boss.enderdragon.EndCrystal){
            event.getTarget().getPersistentData().putUUID("BannerClaimDetonator",player.getUUID());event.getTarget().getPersistentData().putLong("BannerClaimDetonatorUntil",player.level().getGameTime()+2);
        }
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public void onImpact(ProjectileImpactEvent event){
        UUID id=actor(event.getProjectile());if(event.isCanceled()||id==null)return;
        if(event.getRayTraceResult() instanceof net.minecraft.world.phys.EntityHitResult hit&&hit.getEntity() instanceof net.minecraft.world.entity.boss.enderdragon.EndCrystal){hit.getEntity().getPersistentData().putUUID("BannerClaimDetonator",id);hit.getEntity().getPersistentData().putLong("BannerClaimDetonatorUntil",hit.getEntity().level().getGameTime()+2);}
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public void onInteract(net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.EntityInteract event){
        if(event.isCanceled()||!(event.getEntity() instanceof ServerPlayer player)||!(event.getTarget() instanceof net.minecraft.world.entity.monster.Creeper))return;
        if(player.getItemInHand(event.getHand()).is(net.minecraft.world.item.Items.FLINT_AND_STEEL)||player.getItemInHand(event.getHand()).is(net.minecraft.world.item.Items.FIRE_CHARGE))event.getTarget().getPersistentData().putUUID(ACTOR,player.getUUID());
    }
    private static UUID contactOwner(Entity victim){
        if(!(victim.level() instanceof ServerLevel level))return null;
        var box=victim.getBoundingBox().intersect(new net.minecraft.world.phys.AABB(victim.blockPosition()).inflate(2));
        if(box.getXsize()<=0||box.getYsize()<=0||box.getZsize()<=0)return null;
        for(BlockPos pos:BlockPos.betweenClosed(BlockPos.containing(box.minX,box.minY,box.minZ),BlockPos.containing(box.maxX-0.000001,box.maxY-0.000001,box.maxZ-0.000001))){
            if(!level.hasChunkAt(pos))continue;var state=level.getBlockState(pos);if(!(state.getBlock() instanceof BaseFireBlock)&&!state.getFluidState().is(net.minecraft.tags.FluidTags.LAVA))continue;
            UUID id=ownerAt(level,pos);if(id!=null)return id;
        }return null;
    }
    public static void recordIgnition(Entity entity,float seconds){
        if(!(entity.level() instanceof ServerLevel level))return;
        UUID id=current()==null?null:current().actor;if(id==null)id=contactOwner(entity);if(id==null)return;
        if(entity instanceof net.minecraft.world.entity.vehicle.MinecartTNT)entity.getPersistentData().putUUID(ACTOR,id);
        if(!(entity instanceof LivingEntity))return;
        entity.getPersistentData().putUUID(BURN_ACTOR,id);entity.getPersistentData().putLong(BURN_UNTIL,level.getGameTime()+Math.min(1200,Math.max(1,(int)(seconds*20)))+40);
    }
    static UUID responsible(LivingEntity victim,DamageSource source){
        UUID id=actor(source.getEntity());if(id==null)id=actor(source.getDirectEntity());if(id!=null)return id;
        if(!source.is(DamageTypeTags.IS_FIRE)||!(victim.level() instanceof ServerLevel level))return null;
        id=contactOwner(victim);if(id!=null){victim.getPersistentData().putUUID(BURN_ACTOR,id);victim.getPersistentData().putLong(BURN_UNTIL,level.getGameTime()+240);return id;}
        CompoundTag tag=victim.getPersistentData();return tag.hasUUID(BURN_ACTOR)&&tag.getLong(BURN_UNTIL)>=level.getGameTime()?tag.getUUID(BURN_ACTOR):null;
    }
    private static String victimKind(LivingEntity victim,UUID id){
        if(TerritoryConduct.military(victim))return "";
        if(victim instanceof Villager)return "civilian";
        if(victim instanceof IronGolem golem&&!golem.isPlayerCreated())return "golem";
        if((victim instanceof TamableAnimal||victim instanceof net.minecraft.world.entity.animal.horse.AbstractHorse)&&victim instanceof OwnableEntity pet&&pet.getOwnerUUID()!=null&&!id.equals(pet.getOwnerUUID()))return "pet";
        return victim instanceof Cow||victim instanceof Sheep||victim instanceof Pig||victim instanceof Chicken?"livestock":"";
    }
    private static boolean settlement(ServerLevel level,BlockPos pos){return level.isVillage(pos)||!WorldChronicle.knownVillageNear(level,pos).isBlank()||!level.getEntitiesOfClass(Villager.class,new net.minecraft.world.phys.AABB(pos).inflate(48),Villager::isAlive).isEmpty();}
    private static String realm(ServerLevel level,BlockPos pos){String claim=ClaimEvents.claimKingdomNear(level,pos,0);return claim.isBlank()?ClaimEvents.villageAllegianceNear(level,pos):claim;}
    @SubscribeEvent public void onHurt(LivingDamageEvent.Post event){
        if(event.getNewDamage()<=0||!(event.getEntity().level() instanceof ServerLevel level))return;
        LivingEntity victim=event.getEntity();if(!victim.isAlive())return; // Death is a full offense, not an additional lethal-hit charge.
        UUID id=responsible(victim,event.getSource());if(id==null)return;
        CompoundTag tag=victim.getPersistentData();if(tag.hasUUID("BannerClaimHarmActor")&&id.equals(tag.getUUID("BannerClaimHarmActor"))&&level.getGameTime()<tag.getLong("BannerClaimHarmUntil"))return;
        if(victimKind(victim,id).isBlank()||!settlement(level,victim.blockPosition())&&!TerritoryConduct.inNpcHolding(level,victim.blockPosition()))return;
        tag.putUUID("BannerClaimHarmActor",id);tag.putLong("BannerClaimHarmUntil",level.getGameTime()+20);
        queue(level,new Debt(id,victim.blockPosition(),realm(level,victim.blockPosition()),"assault","Harmed settlement residents",1,5,5,
            id.equals(PersonalCombatDeeds.directKiller(event.getSource()))?1:0));
    }
    @SubscribeEvent public void onDeath(LivingDeathEvent event){
        if(!(event.getEntity().level() instanceof ServerLevel level))return;
        UUID id=responsible(event.getEntity(),event.getSource());if(id==null)return;
        String kind=victimKind(event.getEntity(),id);if(kind.isBlank())return;
        if(kind.equals("civilian")&&level.getServer().getPlayerList().getPlayer(id)!=null)return; // Chronicle handles online resident deaths.
        BlockPos pos=kind.equals("civilian")?WorldChronicle.registerResidentCrime(level,(Villager)event.getEntity()):event.getEntity().blockPosition();
        if(!kind.equals("civilian")&&!settlement(level,pos)&&!TerritoryConduct.inNpcHolding(level,pos))return;
        int local=switch(kind){case "civilian"->60;case "golem"->40;case "pet"->30;default->10;};
        int tenths=switch(kind){case "civilian"->80;case "golem"->50;case "pet"->30;default->10;};
        queue(level,new Debt(id,pos,realm(level,pos),kind,"Killed settlement "+kind,1,local,tenths,
            id.equals(PersonalCombatDeeds.directKiller(event.getSource()))?1:0));
    }
    private static String debtKey(Debt d){return d.actor+"@"+d.realm+"@"+(d.pos.getX()>>7)+":"+(d.pos.getZ()>>7)+"@"+d.criterion+"@"+d.reason;}
    private static void queue(ServerLevel level,Debt debt){
        WorldChronicle.registerCrimeScene(level,debt.pos);State s=state(level);String key=debtKey(debt);Debt old=s.debts.get(key);
        if(old==null&&s.debts.size()>=1024)return;
        if(old!=null)debt=new Debt(debt.actor,old.pos,debt.realm,debt.criterion,debt.reason,(int)Math.min(Integer.MAX_VALUE,(long)old.count+debt.count),Math.min(100,old.local+debt.local),Math.min(1000000,old.tenths+debt.tenths),
            Math.min(Integer.MAX_VALUE,old.deedCount+debt.deedCount));
        s.debts.put(key,debt);s.setDirty();
    }
    @SubscribeEvent public void onTick(ServerTickEvent.Post event){
        CAUSES.get().clear();Map<String,Debt> batches=new LinkedHashMap<>();Map<String,ServerLevel> levels=new HashMap<>();
        record Scene(String realm,boolean village) {}
        Map<Key,Scene> scenes=new HashMap<>();
        for(Change change:CHANGES.values()){
            ServerLevel level=change.key.level;BlockPos pos=change.key.pos;
            if(!damaging(change)||!level.hasChunkAt(pos)||!level.getBlockState(pos).equals(change.after))continue;
            Key chunk=new Key(level,new BlockPos(pos.getX()>>4,0,pos.getZ()>>4));Scene scene=scenes.computeIfAbsent(chunk,key->new Scene(realm(level,pos),settlement(level,pos)));
            // On a player's actual claimed land, surrounding NPC influence
            // does not turn accidental building fire or explosions into crimes.
            String actualClaim=ClaimEvents.claimKingdomNear(level,pos,0);
            if(!actualClaim.isBlank()&&!actualClaim.startsWith("npc:"))continue;
            String realm=scene.realm;if(realm.isBlank()&&!scene.village)continue;
            if(realm.equals(DiplomacyManager.socialIdentity(level.getServer(),change.cause.actor))&&!scene.village)continue;
            String reason=change.cause.kind==Kind.EXPLOSION?"Player-caused explosion damage":change.cause.kind==Kind.PROJECTILE?"Player-caused projectile damage":"Player-caused fire or lava damage";
            Debt debt=new Debt(change.cause.actor,pos,realm,"vandalism",reason,1,2,1);String key=level.dimension().location()+"@"+debtKey(debt);Debt old=batches.get(key);
            if(old!=null)debt=new Debt(debt.actor,old.pos,realm,debt.criterion,reason,old.count+1,Math.min(100,old.local+2),old.tenths+1);
            batches.put(key,debt);levels.put(key,level);
        }
        CHANGES.clear();batches.forEach((key,debt)->queue(levels.get(key),debt));
        for(ServerLevel level:event.getServer().getAllLevels()){
            State s=state(level);var iterator=s.debts.entrySet().iterator();while(iterator.hasNext()){
                Debt d=iterator.next().getValue();ServerPlayer player=event.getServer().getPlayerList().getPlayer(d.actor);if(player==null)continue;
                TerritoryConduct.crime(player,level,d.pos,d.realm,d.criterion,d.reason,d.count,d.local,d.tenths,d.deedCount);iterator.remove();s.setDirty();
            }
        }
    }
    static void clearSession(){CAUSES.remove();CHANGES.clear();LIVE_STATES.clear();}
}
