package com.bannerclaim.ascendancy.ability;

import com.bannerclaim.KingdomMobAllegiance;
import com.bannerclaim.DiplomacyManager;
import com.bannerclaim.ascendancy.network.ProgressSync;
import com.bannerclaim.ascendancy.progression.Progress;
import com.bannerclaim.ascendancy.progression.VampireAugments;
import com.bannerclaim.ascendancy.progression.VampireMasteryRules;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import java.util.*;

/** Real, server-owned Vampire specialization mechanics. No ownership changes, PvP
 * mind control, new equipment, global time manipulation or permanent world edits.
 * Transient combat state is deliberately discarded on logout / death / transfer.
 */
public final class VampireMasteryRuntime {
    private record Court(long expires, UUID willingAlly, Vec3 throne) { }
    private record Prediction(UUID target, Vec3 stance, long expires) { }
    private record SiegeStance(long expires, Vec3 footing, int charge) { }
    private record Hour(net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> dimension,
                        Vec3 position, Vec3 velocity, float health, long expires) { }
    private static final Map<UUID,Court> COURTS=new HashMap<>();
    private static final Map<UUID,UUID> COVENANTS=new HashMap<>();
    private static final Map<UUID,SiegeStance> CORONATIONS=new HashMap<>();
    private static final Map<UUID,Long> BLADES=new HashMap<>();
    private static final Map<UUID,Long> ABERRATIONS=new HashMap<>();
    private static final Map<UUID,Prediction> THREADS=new HashMap<>();
    private static final Map<UUID,Hour> HOURS=new HashMap<>();
    private static final Map<UUID,Long> LAST_AMBUSH=new HashMap<>();
    private static final Map<UUID,Long> LAST_PARRY=new HashMap<>();
    private static final Map<UUID,Long> LAST_COVENANT_SAVE=new HashMap<>();
    private static final Set<String> POWERS=Set.of(
        "ns_evasion_2","ns_no_witnesses","bs_covenant_2","bs_throne_of_veins",
        "dl_siege_2","dl_black_coronation","ca_mutation_2","ca_perfect_aberration",
        "so_threads_2","so_unwritten_hour");
    private static void effect(LivingEntity e, net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect> type,
                               int duration,int amplifier){
        e.addEffect(new MobEffectInstance(type,duration,amplifier,false,true));
    }
    public static boolean isPower(String id){return POWERS.contains(id);}
    public static boolean isCoronated(ServerPlayer player){
        SiegeStance stance=CORONATIONS.get(player.getUUID());
        return stance!=null&&stance.expires()>player.getServer().getTickCount();
    }
    public static boolean vulnerableToSun(ServerPlayer player){return VampireSurvival.sunlight(player);}
    public static void clear(ServerPlayer player){
        UUID id=player.getUUID();COURTS.remove(id);COVENANTS.remove(id);CORONATIONS.remove(id);
        BLADES.remove(id);ABERRATIONS.remove(id);THREADS.remove(id);HOURS.remove(id);
        LAST_AMBUSH.remove(id);LAST_PARRY.remove(id);LAST_COVENANT_SAVE.remove(id);
    }
    private static boolean enemy(ServerPlayer player,LivingEntity e){
        // Base eligible() also permits wild passive creatures so Vampires can feed.
        // Combat masteries must not reinterpret feeding eligibility as hostility.
        if(!VampireAbilities.eligible(player,e))return false;
        String allegiance=KingdomMobAllegiance.kingdom(player.getServer(),e);
        if(allegiance.isEmpty())return e instanceof net.minecraft.world.entity.monster.Enemy;
        String ours=KingdomMobAllegiance.kingdom(player.getServer(),player);
        return !ours.isEmpty()&&"HOSTILE".equals(DiplomacyManager.kingdomStatus(player.getServer(),ours,allegiance));
    }
    private static List<LivingEntity> nearby(ServerPlayer player,double reach,int limit){
        return player.serverLevel().getEntitiesOfClass(LivingEntity.class,
            player.getBoundingBox().inflate(reach),e->enemy(player,e)&&player.hasLineOfSight(e))
            .stream().limit(limit).toList();
    }
    private static boolean isolated(ServerPlayer player,LivingEntity victim){
        return player.serverLevel().getEntitiesOfClass(LivingEntity.class,
            victim.getBoundingBox().inflate(5),e->e!=victim&&enemy(player,e)).isEmpty();
    }
    private static void commit(ServerPlayer player, Progress p){p.save(player);ProgressSync.send(player);}
    private static boolean chosen(Progress p,String archetype){return archetype.equals(p.archetype);}
    private static int tier(Progress p,String key){return VampireMasteryRules.tier(p.unlocked,key);}
    private static boolean allied(ServerPlayer a,ServerPlayer b){
        if(a.isAlliedTo(b))return true;
        String ka=KingdomMobAllegiance.kingdom(a.getServer(),a);
        String kb=KingdomMobAllegiance.kingdom(a.getServer(),b);
        return !ka.isEmpty()&&!kb.isEmpty() &&
            (ka.equals(kb)||"ALLY".equals(DiplomacyManager.kingdomStatus(a.getServer(),ka,kb)));
    }
    private static ServerPlayer willingBond(ServerPlayer player){
        ServerPlayer candidate=null;double best=49;
        for(ServerPlayer other:player.serverLevel().players()){
            if(other==player||!other.isAlive()||!other.isShiftKeyDown()||
                    !allied(other,player) || !"vampire".equals(Progress.load(other).primary))continue;
            double distance=player.distanceToSqr(other);
            if(distance<best&&player.hasLineOfSight(other)&&player.getLookAngle()
                    .dot(other.getEyePosition().subtract(player.getEyePosition()).normalize())>.72){best=distance;candidate=other;}
        }
        return candidate;
    }
    /** Validate every target and resource before charging a cast. */
    public static String cast(ServerPlayer player,Progress p,String id,long now){
        VampireAdvancedBalance.Power power=VampireAdvancedBalance.get(id);
        if(power==null||!POWERS.contains(id))return "Unknown mastery power.";
        if(!"vampire".equals(p.primary)||!p.unlocked.contains(id)||!chosen(p,power.archetype()))
            return "This power belongs to another bloodline or has not been unlocked.";
        // Recast Unwritten Hour during an existing snapshot: manually request the return.
        if("so_unwritten_hour".equals(id) && HOURS.containsKey(player.getUUID()))
            return triggerHour(player,p,"You return to the Unwritten Hour.");
        if("bs_covenant_2".equals(id)&&COVENANTS.remove(player.getUUID())!=null){
            COURTS.remove(player.getUUID());
            return "Blood Covenant released. Upkeep ends.";
        }
        if("dl_black_coronation".equals(id)&&isCoronated(player))return releaseSiege(player);
        if(!VampireAdvancedBalance.ready(now,p.signatureCooldowns.getOrDefault(id,-1000000L),
                VampireAugments.cooldown(p.unlocked,id,power.cooldownTicks())))
            return "This mastery power is still recovering.";
        int bloodCost=VampireAugments.bloodCost(p.unlocked,id,power.bloodCost());
        if(p.blood < bloodCost)return "Insufficient blood to invoke this mastery.";
        LivingEntity target=null;ServerPlayer ally=null;
        switch(id){
            case "ns_no_witnesses" -> {
                target=VampireAbilities.aimedAt(player,8);
                if(target==null||!enemy(player,target)||!isolated(player,target)||target.getHealth()>target.getMaxHealth()*.40f)
                    return "No Witnesses needs a wounded, isolated, visible hostile within eight blocks.";
                if(p.focus<65)return "The Hunt needs at least 65 Focus.";
            }
            case "ns_evasion_2" -> {if(p.focus<18)return "Shadow Double needs 18 Focus.";}
            case "bs_covenant_2" -> {
                ally=willingBond(player);
                if(ally==null)return "A nearby allied Vampire must crouch to consent to a blood covenant.";
            }
            case "bs_throne_of_veins" -> {
                if(!COVENANTS.containsKey(player.getUUID()))return "Establish a willing blood covenant before founding a court.";
            }
            case "dl_black_coronation" -> {
                if(p.resolve<65)return "Black Coronation requires 65 Resolve built by holding ground.";
                if(!player.onGround())return "Black Coronation must begin while standing on solid ground.";
            }
            case "dl_siege_2" -> {
                if(!player.onGround()||p.resolve<20)return "Crimson Cataclysm requires solid footing and 20 Resolve.";
            }
            case "so_threads_2" -> {
                target=VampireAbilities.aimedAt(player,12);
                if(target==null||!enemy(player,target))return "Aim at a visible hostile creature to weave the Red Thread.";
            }
            case "so_unwritten_hour" -> {
                if(p.fateDebt>70 || player.isPassenger())return "Your Fate Debt is too high, or you must dismount.";
            }
            case "ca_perfect_aberration" -> {
                if(p.instability>80)return "Instability is too high for a controlled Aberration.";
            }
            default -> { }
        }
        p.blood-=bloodCost;
        p.signatureCooldowns.put(id,now);
        String result="Bloodline power awakened.";
        switch(id){
            case "ns_evasion_2" -> {
                p.focus=Math.max(0,p.focus-18);
                VampireManeuvers.start(player,p,VampireManeuvers.Art.DOUBLE,id,null,95);
                effect(player,MobEffects.INVISIBILITY,24,0);
                if(p.unlocked.contains("ns_between_shadows"))p.focus=Math.min(100,p.focus+8);
                result="Shadow Double: move away to lure pursuers to the decoy. Crouch and recast to switch places.";
            }
            case "ns_no_witnesses" -> {
                p.focus-=65;
                VampireManeuvers.start(player,p,VampireManeuvers.Art.EXECUTION,id,target,92);
                result="No Witnesses: circle behind the isolated quarry and close in while crouched.";
            }
            case "bs_covenant_2" -> {
                COVENANTS.put(player.getUUID(),ally.getUUID());
                COURTS.remove(player.getUUID());
                result="Blood Covenant established with "+ally.getName().getString()+". Upkeep applies while bonded.";
            }
            case "bs_throne_of_veins" -> {
                COURTS.put(player.getUUID(),new Court(now+300,COVENANTS.get(player.getUUID()),player.position()));
                result="Throne of Veins: position your ally across an approach to draw a blood barrier. Stay near the throne.";
            }
            case "dl_siege_2" -> {
                p.resolve-=20;
                VampireManeuvers.start(player,p,VampireManeuvers.Art.BREACH,id,null,23);
                result="Crimson Cataclysm: a fault runs forward until it hits solid terrain.";
            }
            case "dl_black_coronation" -> {
                p.resolve-=65;
                CORONATIONS.put(player.getUUID(),new SiegeStance(now+220,player.position(),0));
                result="Black Coronation: stand your ground and bank incoming impacts. Recast to drive them forward.";
            }
            case "ca_mutation_2" -> {
                p.instability=VampireMasteryRules.clamp(p.instability+18);
                BLADES.put(player.getUUID(),now+VampireAugments.duration(p.unlocked,id,180));
                VampireManeuvers.start(player,p,VampireManeuvers.Art.BLADES,id,null,180);
                result="Sanguine Blades: cut distinct hostiles to seed the rake. Aim and recast to release it at an Instability cost.";
            }
            case "ca_perfect_aberration" -> {
                p.instability=VampireMasteryRules.clamp(p.instability+45);
                ABERRATIONS.put(player.getUUID(),now+VampireAugments.duration(p.unlocked,id,160));
                VampireManeuvers.start(player,p,VampireManeuvers.Art.ABERRATION,id,null,160);
                effect(player,MobEffects.ABSORPTION,180,2);
                result="Perfect Aberration: build pressure on distinct enemies, then recast to shed it and take exhaustion.";
            }
            case "so_threads_2" -> {
                THREADS.put(player.getUUID(),new Prediction(target.getUUID(),player.position(),now+180+
                    (p.unlocked.contains("so_threads_3")?40:0) + tier(p,"so_omens")*10));
                effect(target,MobEffects.GLOWING,175,0);
                result="Red Thread: step off your casting spot, then face the named attacker and crouch to catch its next strike.";
            }
            case "so_unwritten_hour" -> {
                HOURS.put(player.getUUID(),new Hour(player.level().dimension(),player.position(),
                        player.getDeltaMovement(),player.getHealth(),now+140));
                result="Unwritten Hour: a personal snapshot persists seven seconds. Recast to return.";
            }
            default -> { }
        }
        commit(player,p);
        if(!"so_unwritten_hour".equals(id)&&!"ns_no_witnesses".equals(id))VampireBloodwebRuntime.afterCast(player,p,id,target,player.position());
        return result;
    }
    private static String triggerHour(ServerPlayer player,Progress p,String success){
        Hour hour=HOURS.get(player.getUUID());
        if(hour==null)return "No Unwritten Hour is waiting.";
        if(hour.dimension()!=player.level().dimension()||!player.isAlive()||
                player.getServer().getTickCount()>=hour.expires())return "The Unwritten Hour has already ended.";
        if(player.isPassenger()||player.distanceToSqr(hour.position())>32*32||!VampireManeuvers.safeRecall(player,hour.position()))
            return "The remembered location is obstructed; time cannot carry you there.";
        HOURS.remove(player.getUUID());
        Vec3 departure=player.position();
        player.teleportTo(hour.position().x,hour.position().y,hour.position().z);
        VampireManeuvers.launch(player,hour.velocity().scale(.7));
        VampireArtFx.technique(player,"omen",departure,hour.position(),1.2,true);
        VampireBloodwebRuntime.onHourReturned(player,departure);
        // Never duplicate inventory, reset mana/cooldowns, resurrect players or affect the world.
        player.setHealth(Math.min(player.getMaxHealth(),Math.max(player.getHealth(),Math.min(hour.health(),player.getHealth()+6f))));
        int debt=18+(int)Math.min(17,Math.sqrt(departure.distanceToSqr(hour.position())));
        p.fateDebt=VampireMasteryRules.clamp(p.fateDebt+debt);
        commit(player,p);
        return success+" Fate Debt rises by "+debt+".";
    }
    /** One scan/sec per player. Cached meters are persistent across relogs; temporary bonds are not. */
    public static void tick(ServerPlayer player){
        SiegeStance stance=CORONATIONS.get(player.getUUID());
        if(stance!=null&&(player.getServer().getTickCount()>=stance.expires()
                ||player.distanceToSqr(stance.footing())>3.24))CORONATIONS.remove(player.getUUID());
        if(player.tickCount%20!=0 || !player.isAlive())return;
        Progress p=Progress.load(player);
        if(!"vampire".equals(p.primary)||p.archetype.isEmpty())return;
        long now=player.getServer().getTickCount();boolean changed=false;
        switch(p.archetype){
            case "nightstalker" -> {
                boolean exposed=vulnerableToSun(player);
                boolean observed=nearby(player,9,8).stream().anyMatch(e->e instanceof Mob mob && mob.getTarget()==player);
                int shift=exposed?-10:observed?-5:player.isShiftKeyDown()?4+tier(p,"ns_ambush"): -3;
                if(!observed&&!exposed && p.unlocked.contains("ns_evasion_1") && shift<0)shift=-1;
                if(!observed&&!exposed && p.unlocked.contains("ns_pursuit_1") &&
                    nearby(player,9,8).stream().anyMatch(e->e.getHealth()<e.getMaxHealth()*.6f))shift+=2;
                int next=VampireMasteryRules.clamp(p.focus+shift);
                changed=next!=p.focus;p.focus=next;
                if(observed && p.unlocked.contains("ns_between_shadows") && p.focus<15)
                    effect(player,MobEffects.WEAKNESS,25,0);
                if(exposed&&p.unlocked.contains("ns_no_witnesses"))effect(player,MobEffects.WEAKNESS,30,1);
            }
            case "blood_sovereign" -> {
                UUID allyId=COVENANTS.get(player.getUUID());
                if(allyId!=null){
                    ServerPlayer ally=player.getServer().getPlayerList().getPlayer(allyId);
                    boolean valid=ally!=null&&ally.isAlive()&&ally.level()==player.level()&&
                            allied(ally,player)&&player.distanceToSqr(ally)<20*20;
                    if(!valid){
                        COVENANTS.remove(player.getUUID());COURTS.remove(player.getUUID());
                        p.blood=VampireMasteryRules.clamp(p.blood-10);changed=true;
                        effect(player,MobEffects.WEAKNESS,80,0);
                    }else{
                        int upkeep=p.unlocked.contains("bs_court_1")?1:2;
                        if(p.blood>upkeep){
                            p.blood-=upkeep;changed=true;
                            if(player.hasLineOfSight(ally)){
                                VampireArtFx.technique(player,"court",player.getEyePosition(),ally.getEyePosition(),.58,false);
                                if(player.isShiftKeyDown()&&player.distanceToSqr(ally)<=36){
                                    for(LivingEntity foe:nearby(player,9,8)){
                                        if(!(foe instanceof Mob mob)||mob.getTarget()!=ally||mob.distanceToSqr(ally)>16)continue;
                                        if(mob.hasLineOfSight(player)&&p.blood>=4){
                                            p.blood-=2;mob.setTarget(player);
                                            VampireArtFx.technique(player,"court",ally.position(),player.position(),.65,true);
                                            break;
                                        }
                                    }
                                }
                            }
                        }
                        else {COVENANTS.remove(player.getUUID());COURTS.remove(player.getUUID());}
                    }
                }
                Court court=COURTS.get(player.getUUID());
                if(court!=null){
                    if(now>=court.expires()||p.blood<3 || player.distanceToSqr(court.throne())>49 || !COVENANTS.containsKey(player.getUUID()))
                        COURTS.remove(player.getUUID());
                    else {
                        p.blood-=3;changed=true;
                        if(player.distanceToSqr(court.throne())>49)COURTS.remove(player.getUUID());
                        else weaveCourt(player,court,p);
                        if(p.unlocked.contains("bs_crimson_legion")) {
                            String ours=KingdomMobAllegiance.kingdom(player.getServer(),player);
                            if(!ours.isEmpty())for(LivingEntity friend:player.serverLevel().getEntitiesOfClass(
                                LivingEntity.class,player.getBoundingBox().inflate(7),e->e!=player)){
                                if(ours.equals(KingdomMobAllegiance.kingdom(player.getServer(),friend)))
                                    effect(friend,MobEffects.DAMAGE_RESISTANCE,30,0);
                            }
                        }
                    }
                }
            }
            case "dreadlord" -> {
                boolean rooted=player.onGround() && player.getDeltaMovement().horizontalDistanceSqr()<.01;
                boolean pressured=!nearby(player,12,3).isEmpty();
                int growth=(rooted&&pressured)?2+tier(p,"dl_siege")+tier(p,"dl_bulwark"): -5;
                // Resolve is power gained from commitment to ground, not free armor.
                if(p.resolve>35)effect(player,MobEffects.MOVEMENT_SLOWDOWN,30,0);
                p.resolve=VampireMasteryRules.clamp(p.resolve+growth);changed=true;
                if(isCoronated(player)){
                    if(player.distanceToSqr(stance.footing())>3.24 || !player.onGround())CORONATIONS.remove(player.getUUID());
                    else{
                        effect(player,MobEffects.DAMAGE_RESISTANCE,30,1);
                        effect(player,MobEffects.MOVEMENT_SLOWDOWN,30,3);
                        if(now%40==0 && p.blood>=3)p.blood-=3;
                        VampireArtFx.technique(player,"terror",stance.footing(),null,1.1+stance.charge()*.12,false);
                        if(p.blood<3)CORONATIONS.remove(player.getUUID());
                    }
                }else if(p.unlocked.contains("dl_unbroken_throne") && rooted && p.resolve>=60){
                    effect(player,MobEffects.DAMAGE_RESISTANCE,30,0);
                    effect(player,MobEffects.MOVEMENT_SLOWDOWN,30,1);
                }
            }
            case "crimson_alchemist" -> {
                if(ABERRATIONS.getOrDefault(player.getUUID(),0L)<=now &&
                    ABERRATIONS.remove(player.getUUID())!=null){
                    VampireBloodwebRuntime.onAberrationExpired(player);
                    effect(player,MobEffects.WEAKNESS,180,1);
                    effect(player,MobEffects.MOVEMENT_SLOWDOWN,100,1);
                }
                if(p.instability>=70){
                    effect(player,MobEffects.WEAKNESS,40,p.instability>=90?2:0);
                    if(p.instability>=90 && now%100==0)
                        player.hurt(player.damageSources().magic(),2.0f);
                }
                int purge=(player.isShiftKeyDown()&&!vulnerableToSun(player))?3:1;
                if(p.unlocked.contains("ca_transmute_3") && player.isShiftKeyDown() && p.blood>=45 && p.instability>=25 && now%100==0){
                    p.blood-=3;purge+=6;
                }
                if(p.unlocked.contains("ca_transmute_2") && p.instability<=60 &&
                        player.hasEffect(MobEffects.POISON) && now%100==0){
                    player.removeEffect(MobEffects.POISON);p.instability+=12;
                }
                if(p.unlocked.contains("ca_construct_3") && VampireAdvanced.hasWard(player) && now%60==0)
                    p.instability=VampireMasteryRules.clamp(p.instability+2);
                p.instability=VampireMasteryRules.clamp(p.instability-purge);changed=true;
                if(p.unlocked.contains("ca_red_elixir") && p.instability>=70 && p.blood>=30){
                    p.blood-=25;p.instability=Math.max(35,p.instability-25);
                    effect(player,MobEffects.WEAKNESS,75,0);
                }
            }
            case "sanguine_oracle" -> {
                Prediction thread=THREADS.get(player.getUUID());
                if(thread!=null && now>thread.expires()){
                    THREADS.remove(player.getUUID());p.fateDebt=VampireMasteryRules.clamp(p.fateDebt+10);
                    changed=true;
                }
                Hour hour=HOURS.get(player.getUUID());
                if(hour!=null&&now>hour.expires())HOURS.remove(player.getUUID());
                if(p.fateDebt>=45)effect(player,MobEffects.MOVEMENT_SLOWDOWN,30,p.fateDebt>=80?1:0);
                if(p.fateDebt>=80 && now%100==0) {
                    p.blood=Math.max(0,p.blood-4);changed=true;
                }
                if(p.fateDebt>0 && !vulnerableToSun(player) && player.isShiftKeyDown()) {
                    p.fateDebt=Math.max(0,p.fateDebt-1-tier(p,"so_omens")/2);changed=true;
                }
            }
            default -> { }
        }
        if(changed){p.save(player);if(player.tickCount%100==0)ProgressSync.send(player);}
    }
    /** Reaction triggers against eligible hostiles only; post-damage means no invulnerability loop. */
    public static void onDamaged(ServerPlayer player, Entity attacker){
        Progress p=Progress.load(player);
        if(!"vampire".equals(p.primary)||p.archetype.isEmpty()||!(attacker instanceof LivingEntity enemy)||
                !enemy(player,enemy))return;
        long now=player.getServer().getTickCount();boolean changed=false;
        switch(p.archetype){
            case "nightstalker" -> {p.focus=Math.max(0,p.focus-25);changed=true;}
            case "dreadlord" -> {
                p.resolve=VampireMasteryRules.clamp(p.resolve+12+tier(p,"dl_terror")*2);changed=true;
                if(isCoronated(player)){
                    SiegeStance stance=CORONATIONS.get(player.getUUID());
                    if(player.distanceToSqr(stance.footing())<=3.24){
                        int charge=Math.min(6,stance.charge()+1);
                        CORONATIONS.put(player.getUUID(),new SiegeStance(stance.expires(),stance.footing(),charge));
                        VampireManeuvers.say(player,"Coronation impact stored · "+charge+" / 6");
                    }
                }
                if(p.unlocked.contains("dl_bulwark_3") && player.onGround() &&
                        player.getDeltaMovement().horizontalDistanceSqr()<.012 &&
                        now>=LAST_PARRY.getOrDefault(player.getUUID(),-99999L)+40){
                    LAST_PARRY.put(player.getUUID(),now);
                    Vec3 away=enemy.position().subtract(player.position());
                    if(away.horizontalDistanceSqr()>.01){away=away.normalize();enemy.push(away.x*.4,.1,away.z*.4);}
                }
            }
            case "sanguine_oracle" -> {
                Prediction prediction=THREADS.get(player.getUUID());
                if(prediction!=null && prediction.target().equals(enemy.getUUID()) && now<=prediction.expires()
                        &&player.isShiftKeyDown()&&player.distanceToSqr(prediction.stance())>1
                        &&player.getLookAngle().dot(enemy.getEyePosition().subtract(player.getEyePosition()).normalize())>.45){
                    THREADS.remove(player.getUUID());
                    VampireArtFx.technique(player,"omen",enemy.position(),player.position(),.7,true);
                    p.fateDebt=Math.max(0,p.fateDebt-12-tier(p,"so_omens")*3);
                    if(p.unlocked.contains("so_fated_snare"))effect(enemy,MobEffects.MOVEMENT_SLOWDOWN,120,3);
                    if(p.unlocked.contains("so_second_sight"))p.blood=VampireMasteryRules.clamp(p.blood+4);
                    if(p.unlocked.contains("so_reversal_1"))effect(player,MobEffects.ABSORPTION,40,0);
                    if(p.unlocked.contains("so_reversal_3"))effect(player,MobEffects.ABSORPTION,75,0);
                    if(p.unlocked.contains("so_omens_3"))p.blood=VampireMasteryRules.clamp(p.blood+1);
                    changed=true;
                }else{
                    if(prediction!=null&&prediction.target().equals(enemy.getUUID()))THREADS.remove(player.getUUID());
                    p.fateDebt=VampireMasteryRules.clamp(p.fateDebt+6+(p.unlocked.contains("so_second_sight")?3:0));changed=true;
                }
                if(HOURS.containsKey(player.getUUID()) && player.getHealth()<player.getMaxHealth()*.3f)
                    triggerHour(player,p,"Unwritten Hour intercepts a near-fatal future.");
            }
            default -> { }
        }
        if(changed)commit(player,p);
    }
    /** Protect a consenting court ally only; protected players can opt out by breaking distance. */
    public static void onAllyDamaged(ServerPlayer victim){
        long now=victim.getServer().getTickCount();
        for(ServerPlayer sovereign:victim.serverLevel().players()){
            if(sovereign==victim || !victim.getUUID().equals(COVENANTS.get(sovereign.getUUID())) ||
                sovereign.distanceToSqr(victim)>20*20 || !allied(victim,sovereign))continue;
            Progress p=Progress.load(sovereign);
            if(!"blood_sovereign".equals(p.archetype)||!p.unlocked.contains("bs_covenant_3")||p.blood<5||
                now<LAST_COVENANT_SAVE.getOrDefault(sovereign.getUUID(),-99999L)+100)continue;
            LAST_COVENANT_SAVE.put(sovereign.getUUID(),now);
            p.blood-=5;commit(sovereign,p);
            effect(victim,MobEffects.ABSORPTION,85,p.unlocked.contains("bs_living_covenant")?1:0);
        }
    }
    /** Mastery attacks require real combat events, unlike permanent potion buffs. */
    public static void onStrike(ServerPlayer player,LivingEntity victim){
        if(!enemy(player,victim))return;
        Progress p=Progress.load(player);
        if(!"vampire".equals(p.primary))return;
        long now=player.getServer().getTickCount();boolean changed=false;
        switch(p.archetype){
            case "nightstalker" -> {
                if(isolated(player,victim) && p.focus>=10 &&
                    now>=LAST_AMBUSH.getOrDefault(player.getUUID(),-99999L)+50 &&
                    (player.isShiftKeyDown()||player.hasEffect(MobEffects.INVISIBILITY))){
                    LAST_AMBUSH.put(player.getUUID(),now);
                    p.focus-=10;
                    effect(victim,MobEffects.MOVEMENT_SLOWDOWN,35+tier(p,"ns_ambush")*10,1);
                    if(p.unlocked.contains("ns_ambush_3"))p.focus=VampireMasteryRules.clamp(p.focus+3);
                    if(p.unlocked.contains("ns_endless_hunt"))p.blood=VampireMasteryRules.clamp(p.blood+2);
                    changed=true;
                }
            }
            case "dreadlord" -> {
                if(isCoronated(player)){
                    Vec3 push=victim.position().subtract(player.position());
                    if(push.horizontalDistanceSqr()>.01){push=push.normalize();victim.push(push.x*.55,.16,push.z*.55);}
                    effect(victim,MobEffects.MOVEMENT_SLOWDOWN,45,1);
                }
            }
            case "crimson_alchemist" -> {
                if(BLADES.getOrDefault(player.getUUID(),0L)>now || ABERRATIONS.getOrDefault(player.getUUID(),0L)>now){
                    effect(victim,MobEffects.WITHER,55+tier(p,"ca_mutation")*10,
                            ABERRATIONS.getOrDefault(player.getUUID(),0L)>now?1:0);
                    p.instability=VampireMasteryRules.clamp(p.instability+4-(p.unlocked.contains("ca_mutation_3")?1:0));changed=true;
                }
            }
            case "sanguine_oracle" -> {
                if(p.unlocked.contains("so_reversal_2") && THREADS.containsKey(player.getUUID()) &&
                   THREADS.get(player.getUUID()).target().equals(victim.getUUID())){
                    p.fateDebt=Math.max(0,p.fateDebt-2);changed=true;
                }
            }
            default -> { }
        }
        if(changed)commit(player,p);
    }
    public static void onKill(ServerPlayer player,LivingEntity victim){
        Progress p=Progress.load(player);if(!"vampire".equals(p.primary))return;
        if("nightstalker".equals(p.archetype) && p.unlocked.contains("ns_pursuit_1"))
            p.focus=VampireMasteryRules.clamp(p.focus+6+tier(p,"ns_pursuit")*2);
        if("dreadlord".equals(p.archetype) && p.unlocked.contains("dl_dread_harvest"))
            p.resolve=VampireMasteryRules.clamp(p.resolve+14);
        if("crimson_alchemist".equals(p.archetype) && p.unlocked.contains("ca_transmute_1"))
            p.instability=Math.max(0,p.instability-6);
        p.save(player);
    }
    static void releaseBlades(ServerPlayer player){BLADES.remove(player.getUUID());}
    static void releaseAberration(ServerPlayer player){
        if(ABERRATIONS.remove(player.getUUID())==null)return;
        VampireBloodwebRuntime.onAberrationExpired(player);
        effect(player,MobEffects.WEAKNESS,180,1);
        effect(player,MobEffects.MOVEMENT_SLOWDOWN,100,1);
    }
    private static String releaseSiege(ServerPlayer player){
        SiegeStance stance=CORONATIONS.remove(player.getUUID());
        if(stance.charge()==0||!player.onGround()||player.distanceToSqr(stance.footing())>3.24)
            return "Black Coronation ends without a discharge.";
        double radius=3.0+stance.charge()*.55;
        Vec3 aim=player.getLookAngle();
        for(LivingEntity enemy:nearby(player,radius,8)){
            Vec3 delta=enemy.position().subtract(player.position());
            if(delta.lengthSqr()>radius*radius||aim.dot(delta.normalize())<.5)continue;
            VampireManeuvers.push(enemy,delta,.45+stance.charge()*.14,.24);
            effect(enemy,MobEffects.MOVEMENT_SLOWDOWN,25+stance.charge()*4,1);
        }
        VampireArtFx.technique(player,"terror",player.position(),player.position().add(aim.scale(radius)),1.3,true);
        return "Black Coronation: stored impacts drive the line back.";
    }
    private static void weaveCourt(ServerPlayer player,Court court,Progress progress){
        ServerPlayer ally=player.getServer().getPlayerList().getPlayer(court.willingAlly());
        if(ally==null||ally.level()!=player.level()||!ally.isAlive())return;
        Vec3 start=court.throne().add(0,.65,0), end=ally.position().add(0,.65,0);
        Vec3 line=end.subtract(start);
        double length=line.lengthSqr();
        if(length<4||length>144||!VampireManeuvers.clearPath(player,start,end))return;
        VampireArtFx.technique(player,"court",start,end,.8,false);
        double width=1.15+VampireAugments.level(progress.unlocked,"bs_throne_of_veins","control")*.11;
        for(LivingEntity e:VampireBloodwebRuntime.foesNear(player,start,13,16)){
            Vec3 body=e.position().add(0,e.getBbHeight()*.5,0);
            double t=body.subtract(start).dot(line)/length;
            if(t<0||t>1||body.distanceToSqr(start.add(line.scale(t)))>width*width)continue;
            VampireManeuvers.push(e,body.subtract(start.add(line.scale(t))),.62,.12);
            effect(e,MobEffects.MOVEMENT_SLOWDOWN,30,1);
        }
    }
    private VampireMasteryRuntime(){}
}
