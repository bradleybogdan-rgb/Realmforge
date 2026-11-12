package com.bannerclaim.ascendancy.lycanthrope;

import com.bannerclaim.DiplomacyManager;
import com.bannerclaim.KingdomMobAllegiance;
import com.bannerclaim.ascendancy.network.ProgressSync;
import com.bannerclaim.ascendancy.progression.Progress;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Vector3f;

public final class Lycanthrope {
    private static final Map<UUID, Hunt> HUNTS=new HashMap<>();
    private static final DustParticleOptions ICE=new DustParticleOptions(new Vector3f(.52f,.86f,.92f),.9f);
    private static final DustParticleOptions AMBER=new DustParticleOptions(new Vector3f(1f,.66f,.24f),1f);
    private static final DustParticleOptions ASH=new DustParticleOptions(new Vector3f(.71f,.76f,.68f),.8f);

    private record Sign(UUID creature,String name,Vec3 point,Vec3 heading,long tick,boolean faint) {}
    private record Reading(List<Sign> clues,boolean backward,long until) {}
    private record Signal(UUID sender,String name,Vec3 point,Vec3 heardAt,long end,boolean answer) {}
    private record Rite(String skill,int modulation,List<Vec3> stations,int step,long expires, LycanthropeRules.Phase phase) {
        Rite advance(){return new Rite(skill,modulation,stations,step+1,expires,phase);}
    }
    private record Stance(String art,Vec3 origin,Vec3 target,long start,long end,int count) {
        Stance count(int value){return new Stance(art,origin,target,start,end,value);}
    }
    private static final class Hunt {
        final Map<String,Long> cooldowns=new HashMap<>();
        final ArrayDeque<Sign> signs=new ArrayDeque<>();
        final Map<UUID,Vec3> lastTrack=new HashMap<>();
        final Map<UUID,Long> wary=new HashMap<>();
        final Map<String,Long> credits=new HashMap<>();
        LycanthropeState state;
        List<Sign> observed=List.of();
        Rite rite;
        Reading reading;
        Stance stance;
        Signal signal;
        UUID quarry, melee;
        long quarryEnd, meleeTick, shifted, formEnd, nextShift;
        int stamina=100, form, mode;
        double stride;
        Vec3 lastHeading=Vec3.ZERO;
        Vec3 lastPosition, bearing=Vec3.ZERO;
        String fieldNote="Watch the ground for signs of passing creatures.";
        Hunt(ServerPlayer player){state=LycanthropeState.load(player);lastPosition=player.position();}
    }

    private static String dimension(ServerPlayer p){return p.level().dimension().location().toString();}
    private static long time(ServerPlayer p){return p.getServer().getTickCount();}
    private static long day(ServerPlayer p){return Math.floorDiv(p.getServer().overworld().getDayTime(),24000);}
    private static boolean night(ServerPlayer p){
        return p.level().dimension().equals(Level.OVERWORLD)&&LycanthropeRules.night(p.serverLevel().getDayTime());
    }
    private static LycanthropeRules.Phase phase(ServerPlayer p){
        return LycanthropeRules.phase(p.getServer().overworld().getMoonPhase());
    }
    private static Hunt hunt(ServerPlayer p){return HUNTS.computeIfAbsent(p.getUUID(),id->new Hunt(p));}
    private static Vec3 horizontal(Vec3 v){return new Vec3(v.x,0,v.z);}
    private static Vec3 heading(ServerPlayer p){return horizontal(p.getLookAngle()).normalize();}
    private static boolean path(ServerPlayer p,Vec3 from,Vec3 to){
        return p.serverLevel().clip(new ClipContext(from,to,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p))
                .getType()==HitResult.Type.MISS;
    }
    private static void sound(ServerPlayer p,Vec3 point,SoundEvent event,float volume,float pitch){
        p.serverLevel().playSound(null,BlockPos.containing(point),event,SoundSource.PLAYERS,volume,pitch);
    }
    private static void hint(ServerPlayer p,String message){p.displayClientMessage(Component.literal(message),true);}
    private static void dot(ServerPlayer p,Vec3 at,DustParticleOptions dust){
        p.serverLevel().sendParticles(dust,at.x,at.y,at.z,1,0,0,0,0);
    }
    private static void arc(ServerPlayer p,Vec3 at,double radius,DustParticleOptions dust,int samples){
        for(int i=0;i<samples;i++){
            double angle=i*Math.TAU/samples;
            dot(p,at.add(Math.cos(angle)*radius,.08,Math.sin(angle)*radius),dust);
        }
    }
    private static void line(ServerPlayer p,Vec3 from,Vec3 to,DustParticleOptions dust){
        double length=from.distanceTo(to);
        if(length>36)return;
        int samples=Math.clamp((int)(length*1.7),4,22);
        for(int i=0;i<=samples;i++)dot(p,from.lerp(to,(double)i/samples),dust);
    }
    private static void velocity(ServerPlayer p,Vec3 v){
        p.setDeltaMovement(v);p.hurtMarked=true;
        p.connection.send(new ClientboundSetEntityMotionPacket(p));
    }
    private static String compass(Vec3 v){
        double angle=Math.atan2(v.x,-v.z);
        return new String[]{"N","NE","E","SE","S","SW","W","NW"}[Math.floorMod((int)Math.round(angle/(Math.PI/4)),8)];
    }

    public static void clear(ServerPlayer p){
        Hunt old=HUNTS.remove(p.getUUID());
        if(old!=null&&old.form!=0)PacketDistributor.sendToPlayersTrackingEntityAndSelf(p,visual(p,old,0));
    }
    public static void reset(ServerPlayer p){clear(p);p.getPersistentData().remove(LycanthropeState.ROOT);}
    public static void copy(PlayerPair players){
        players.next().getPersistentData().put(LycanthropeState.ROOT,
                players.old().getPersistentData().getCompound(LycanthropeState.ROOT).copy());
    }
    public record PlayerPair(net.minecraft.world.entity.player.Player old,net.minecraft.world.entity.player.Player next) {}

    public record Trail(String creature,int age,String direction,boolean faint) {}
    public record Marker(int x,int y,int z,String dimension,int passages,String latest) {}
    public record TrialView(String skill,int modulation,int step,int total,int ticks,String instruction) {}
    public record View(String primary,String ascendancy,String lineage,String coat,String phase,int phaseIndex,
                       boolean night,int stamina,int form,int marks,int rites,List<String> owned,
                       Map<String,Integer> modulations,Map<String,int[]> ranks,List<Marker> range,
                       List<LycanthropeState.Note> journal,List<Trail> signs,TrialView trial,String fieldNote) {}

    public static View view(ServerPlayer p,Progress progress){
        Hunt h=HUNTS.get(p.getUUID());
        LycanthropeState state=h==null?LycanthropeState.load(p):h.state;
        List<Marker> markers=state.range.stream().map(m->new Marker((int)Math.floor(m.position().x),
                (int)Math.floor(m.position().y),(int)Math.floor(m.position().z),m.dimension(),m.passages(),m.latest())).toList();
        long now=time(p);
        List<Trail> signs=h==null?List.of():h.observed.stream().filter(s->now-s.tick()<=1600).limit(7)
                .map(s->new Trail(s.name(),(int)((now-s.tick())/20),compass(s.heading()),s.faint())).toList();
        Rite r=h==null?null:h.rite;
        TrialView trial=r==null?null:new TrialView(r.skill(),r.modulation(),r.step(),r.stations().size(),
                (int)Math.max(0,r.expires()-now),instruction(r));
        return new View(progress.primary,progress.archetype,state.lineage,state.coat,phase(p).title,
                Math.floorMod(p.getServer().overworld().getMoonPhase(),8),night(p),h==null?100:h.stamina,
                h==null?0:h.form,state.marks,state.rites,progress.unlocked.stream().filter(s->s.startsWith("lycan_")).toList(),
                Map.copyOf(state.modulations),Map.copyOf(state.ranks),markers,List.copyOf(state.journal),signs,trial,
                h==null?"Read the land in daylight. Take beast form after dusk.":h.fieldNote);
    }

    public static String manage(ServerPlayer p,String operation,String value,int choice){
        Progress progress=Progress.load(p);
        if(operation.equals("choose")){
            if(!progress.primary.isBlank())throw new IllegalArgumentException("A primary calling is already bound.");
            progress.primary="lycanthrope";
            progress.save(p);ProgressSync.send(p);
            Hunt h=hunt(p);
            journal(p,h,"Awakening","The first signs of the hunt are yours to read.");
            return "You awakened as a Lycanthrope.";
        }
        if(!"lycanthrope".equals(progress.primary))throw new IllegalArgumentException("Bind Lycanthrope as your calling first.");
        Hunt h=hunt(p);
        var state=h.state;
        switch(operation){
            case "lineage" -> {
                if(LycanthropeDesign.CATALOGUE.forms().stream().noneMatch(f->f.id().equals(value)))
                    throw new IllegalArgumentException("Choose a known beast lineage.");
                if(h.form!=0)throw new IllegalArgumentException("Return to human form before changing your lineage.");
                state.lineage=value;
                state.save(p);
                return "Lineage bound to "+value+".";
            }
            case "coat" -> {
                if(LycanthropeDesign.CATALOGUE.coats().stream().noneMatch(coat->coat.id().equals(value)))
                    throw new IllegalArgumentException("Unknown coat.");
                state.coat=value;state.save(p);broadcast(p,h);
                return "Coat saved.";
            }
            case "path" -> {
                if(!progress.archetype.isEmpty())throw new IllegalArgumentException("Your Ascendancy has already been chosen.");
                if(LycanthropeDesign.CATALOGUE.paths().stream().noneMatch(a->a.id().equals(value)))
                    throw new IllegalArgumentException("Unknown Lycanthrope Ascendancy.");
                boolean core=LycanthropeDesign.CATALOGUE.skills().stream().filter(a->a.path().isEmpty())
                        .allMatch(a->progress.unlocked.contains(a.key()));
                long advanced=LycanthropeDesign.CATALOGUE.skills().stream().filter(a->a.path().isEmpty()&&state.mod(a.id())>0).count();
                if(!core||advanced<2)throw new IllegalArgumentException("Complete the five core rites and two modulation rites first.");
                progress.archetype=value;progress.save(p);ProgressSync.send(p);
                journal(p,h,"Ascendancy","You swore to "+title(value)+".");
                return "You ascended as "+title(value)+".";
            }
            case "cancel" -> {h.rite=null;return "Moon rite put aside.";}
            case "trial","rank" -> {
                var skill=LycanthropeDesign.skill(value);
                if(skill==null||!skill.path().isEmpty()&&!progress.archetype.equals(skill.path()))
                    throw new IllegalArgumentException("This art belongs to another Ascendancy.");
                if(operation.equals("rank")){
                    int[] ranks=state.ranks.computeIfAbsent(skill.id(),key->new int[6]);
                    if(!progress.unlocked.contains(skill.key())||state.mod(skill.id())==0
                            ||!LycanthropeRules.rankAvailable(ranks,choice,state.marks))
                        throw new IllegalArgumentException("Choose a modulation and train at most two tertiary families. Each rank costs its rank in marks.");
                    state.marks-=++ranks[choice];state.save(p);
                    return skill.tertiaries().get(choice).title()+" advanced to rank "+ranks[choice]+".";
                }
                if(choice<0||choice>3||choice==0&&progress.unlocked.contains(skill.key())
                        ||choice>0&&(!progress.unlocked.contains(skill.key())||state.mod(skill.id())!=0))
                    throw new IllegalArgumentException("Complete the base rite before choosing a single modulation.");
                if(h.rite!=null)throw new IllegalArgumentException("Finish or put aside the active rite.");
                if(!p.level().dimension().equals(Level.OVERWORLD)||!p.onGround()||p.isPassenger())
                    throw new IllegalArgumentException("Start your rite on open footing in the Overworld.");
                var moon=phase(p);
                List<Vec3> points=stations(p,moon,choice);
                if(points.size()<3)throw new IllegalArgumentException("Move to a clear trail with room to walk before starting.");
                h.rite=new Rite(value,choice,points,0,time(p)+1600,moon);
                sound(p,p.position(),SoundEvents.AMETHYST_BLOCK_CHIME,.8f,.77f);
                return "Rite begun. Close the Ledger and follow the moonlit stones. "+instruction(h.rite);
            }
            default -> throw new IllegalArgumentException("Unknown Lycanthrope action.");
        }
    }

    private static List<Vec3> stations(ServerPlayer p,LycanthropeRules.Phase phase,int choice){
        List<Vec3> result=new ArrayList<>();
        Vec3 at=p.position();
        Vec3 forward=heading(p);
        if(forward.lengthSqr()<.1)forward=new Vec3(0,0,1);
        Vec3 side=new Vec3(-forward.z,0,forward.x);
        for(int i=0;i<phase.stations;i++){
            Vec3 found=null;
            for(double bend:new double[]{0,2,-2,4,-4}){
                Vec3 center=at.add(forward.scale(phase.trailSpacing)).add(side.scale(bend+(i%2==0?choice*.5:-choice*.5)));
                found=surface(p,center);
                if(found!=null&&path(p,at.add(0,1,0),found.add(0,1,0)))break;
                found=null;
            }
            if(found==null)break;
            result.add(found);at=found;
        }
        return List.copyOf(result);
    }

    private static Vec3 surface(ServerPlayer p,Vec3 near){
        var level=p.serverLevel();
        BlockPos start=BlockPos.containing(near);
        if(!level.hasChunkAt(start)||!level.getWorldBorder().isWithinBounds(start))return null;
        for(int delta:new int[]{0,1,-1,2,-2,3,-3}){
            BlockPos pos=start.offset(0,delta,0);
            if(level.getBlockState(pos.below()).getCollisionShape(level,pos.below()).isEmpty()
                    ||!level.getFluidState(pos).isEmpty())continue;
            Vec3 point=Vec3.atBottomCenterOf(pos);
            if(level.noCollision(p,p.getBoundingBox().move(point.subtract(p.position()))))return point;
        }
        return null;
    }

    private static String instruction(Rite rite){
        if(rite.step()==0)return "Reach the first silver stone.";
        if(rite.step()<rite.stations().size()-1){
            return switch(rite.phase()){
                case NEW -> "Crouch and read the silver tracks at this stone.";
                case WAXING -> "Run through the silver sparks at the next stone.";
                case FULL -> "Stand at the stone and look up to catch the moonlight.";
                case WANING -> "At the stone, turn to face the stretch you just walked.";
            };
        }
        return switch(rite.skill()){
            case "transform","second_skin","limbcraft" -> "Stand at the final stone and look up.";
            case "clawwork","last_stride","drop_claw" -> "Sprint through the final stone.";
            case "howl","rendezvous","relay_run" -> "Face away from the trail and crouch at the final stone.";
            default -> "Crouch and inspect the final stone.";
        };
    }

    private static void tickRite(ServerPlayer p,Hunt h,long now){
        Rite r=h.rite;
        if(r==null)return;
        if(now>=r.expires()){h.rite=null;hint(p,"The rite ended. You can attempt it again at the Ledger.");return;}
        Vec3 target=r.stations().get(r.step());
        if(now%7==0){
            arc(p,target,.72,AMBER,10);
            dot(p,target.add(0,.9+Math.sin(now*.24)*.2,0),ICE);
            Vec3 delta=target.subtract(p.position());
            if(delta.length()>4)dot(p,p.position().add(delta.normalize().scale(3)).add(0,.25,0),ICE);
            hint(p,instruction(r)+"  "+(r.step()+1)+"/"+r.stations().size()+"  ·  "+compass(delta));
        }
        if(p.distanceToSqr(target)>2.6||p.isPassenger())return;
        if(r.step()>0&&r.step()<r.stations().size()-1){
            boolean followed=switch(r.phase()){
                case NEW -> p.isShiftKeyDown()&&p.getXRot()>12;
                case WAXING -> p.isSprinting();
                case FULL -> p.onGround()&&p.getXRot()<-23;
                case WANING -> heading(p).dot(horizontal(r.stations().get(r.step()-1).subtract(target)).normalize())>.55;
            };
            if(!followed)return;
        }
        if(r.step()==r.stations().size()-1){
            Vec3 previous=r.stations().get(r.step()-1);
            boolean ready=switch(r.skill()){
                case "transform","second_skin","limbcraft" -> p.onGround()&&p.getXRot()<-28;
                case "clawwork","last_stride","drop_claw" -> p.isSprinting();
                case "howl","rendezvous","relay_run" -> p.isShiftKeyDown()
                        &&heading(p).dot(horizontal(target.subtract(previous)).normalize())>.35;
                default -> p.isShiftKeyDown()&&p.getXRot()>12;
            };
            if(!ready)return;
            var skill=LycanthropeDesign.skill(r.skill());
            Progress progress=Progress.load(p);
            h.rite=null;
            if(!"lycanthrope".equals(progress.primary)
                    ||!skill.path().isEmpty()&&!skill.path().equals(progress.archetype))return;
            if(r.modulation()==0){
                if(!progress.unlocked.add(skill.key()))return;
                progress.save(p);ProgressSync.send(p);
            }else{
                if(!progress.unlocked.contains(skill.key())||h.state.mod(skill.id())>0)return;
                h.state.modulations.put(skill.id(),r.modulation());
            }
            String title=r.modulation()==0?skill.title():skill.modulations().get(r.modulation()-1).title();
            h.state.rites++;h.state.award(r.modulation()==0?3:6);
            journal(p,h,"Moon rite",title+" carved under the "+r.phase().title+".");
            sound(p,target,SoundEvents.AMETHYST_BLOCK_CHIME,1f,1.18f);
            sound(p,target,LycanthropeSounds.RITE,.9f,.88f);
            arc(p,target,2.5,ICE,24);
            hint(p,title+" learned. Your marks are ready to spend in the Ledger.");
        }else{
            h.rite=r.advance();
            sound(p,target,SoundEvents.AMETHYST_BLOCK_CHIME,.45f,.92f+r.step()*.14f);
        }
    }

    private static String title(String id){
        var skill=LycanthropeDesign.skill(id);
        if(skill!=null)return skill.title();
        return LycanthropeDesign.CATALOGUE.paths().stream().filter(path->path.id().equals(id)).findFirst()
                .map(LycanthropeDesign.Path::title).orElse(id);
    }

    private static void journal(ServerPlayer p,Hunt h,String kind,String note){
        h.fieldNote=note;
        h.state.note(kind,note,day(p));h.state.save(p);
    }

    private static void credit(ServerPlayer p,Hunt h,String kind,int amount){
        long now=time(p);
        if(now<h.credits.getOrDefault(kind,-900L)+900)return;
        h.credits.put(kind,now);
        h.state.award(amount);h.state.save(p);
    }

    public static String cast(ServerPlayer p,String key){
        String skillId=key.startsWith("lycan_")?key.substring(6):key;
        Progress progress=Progress.load(p);
        var skill=LycanthropeDesign.skill(skillId);
        if(!"lycanthrope".equals(progress.primary)||skill==null||!progress.unlocked.contains(skill.key())
                ||!skill.path().isEmpty()&&!skill.path().equals(progress.archetype))return "Learn this art at a moon rite first.";
        Hunt h=hunt(p);
        if(!p.isAlive()||p.isSpectator()||p.isPassenger())return "Find your footing before using this art.";
        int mod=h.state.mod(skillId);
        long now=time(p);
        if(skillId.equals("transform")&&h.form!=0){reform(p,h);return "Human form restored.";}
        if(skillId.equals("second_skin")&&h.form!=0&&h.mode==4){shift(p,h,form(h.state.lineage),h.state.mod("transform"),now,0);return "Your chosen lineage returns.";}
        if(skillId.equals("moon_dance")&&active(h,"moon_dance",now)){
            Vec3 aim=heading(p);
            double stored=horizontal(h.stance.target()).length();
            h.stance=null;
            velocity(p,aim.scale(Math.min(.95,stored*(.93+.08*h.state.rank(skillId,3)))).add(0,.09,0));
            sound(p,p.position(),LycanthropeSounds.SHIFT,.47f,1.26f);
            line(p,p.position(),p.position().add(aim.scale(2.6)),ICE);
            return "Moon Dance: stored step released.";
        }
        if(h.cooldowns.getOrDefault(skillId,0L)>now)return "Recover your breath before using "+skill.title()+" again.";
        int cost=cost(h,skillId);
        if(h.stamina<cost)return "Catch your breath before trying "+skill.title()+".";
        String result=switch(skillId){
            case "read_sign" -> readSign(p,h,mod,now);
            case "transform" -> transform(p,h,mod,now);
            case "clawwork" -> {ready(h,"clawwork",p.position(),Vec3.ZERO,now,45+6*h.state.rank(skillId,1));yield "Set your feet, take the flank, then strike.";}
            case "mark_territory" -> mark(p,h,mod);
            case "howl" -> howl(p,h,mod,now);
            default -> advanced(p,h,skillId,mod,now);
        };
        if(result.startsWith("!"))return result.substring(1);
        h.stamina-=cost;
        int rank=h.state.rank(skillId,switch(skillId){case "read_sign" -> 3;case "transform" -> 2;case "clawwork","howl" -> 4;default -> 5;});
        h.cooldowns.put(skillId,now+Math.max(14,46-rank*5));
        h.fieldNote=result;
        return result;
    }

    private static int cost(Hunt h,String id){
        return switch(id){
            case "read_sign" -> 2;
            case "transform" -> Math.max(1,6-h.state.rank(id,0)-(h.state.mod(id)==3?2:0));
            case "clawwork" -> 9-h.state.rank(id,2);
            case "mark_territory" -> h.state.mod(id)==3?0:5-h.state.rank(id,4);
            case "howl" -> 7-h.state.rank(id,3);
            default -> 10-h.state.rank(id,4);
        };
    }

    private static void ready(Hunt h,String art,Vec3 origin,Vec3 target,long now,int duration){
        h.stance=new Stance(art,origin,target,now,now+duration,0);
    }
    private static boolean active(Hunt h,String art,long now){return h.stance!=null&&h.stance.art().equals(art)&&h.stance.end()>now;}

    private static String transform(ServerPlayer p,Hunt h,int mod,long now){
        if(!night(p))return "!Full and partial shifts open after dusk in the Overworld.";
        if(h.state.lineage.isBlank())return "!Choose Wolf, Bear, or Lynx in the Ledger first.";
        if(now<h.nextShift)return "!Your footing is still settling after the last shift.";
        shift(p,h,form(h.state.lineage),mod,now,mod==3?70+14*h.state.rank("transform",5):0);
        return "Shifted into "+h.state.lineage+". "+(mod==2?"Crouch to use your hybrid gait.":"Recast to return.");
    }

    private static int form(String id){return switch(id){case "bear" -> 2;case "lynx" -> 3;default -> 1;};}
    private static void shift(ServerPlayer p,Hunt h,int form,int mode,long now,int duration){
        h.form=form;h.mode=mode;h.shifted=now;h.formEnd=duration==0?0:now+duration;
        h.stride=0;
        arc(p,p.position(),1.5,ICE,24);
        p.serverLevel().sendParticles(ParticleTypes.CLOUD,p.getX(),p.getY()+.45,p.getZ(),15,.55,.26,.55,.025);
        sound(p,p.position(),form==2?SoundEvents.POLAR_BEAR_WARNING:form==3?SoundEvents.CAT_HISS:SoundEvents.WOLF_HOWL,.83f,form==2?.78f:1.06f);
        sound(p,p.position(),LycanthropeSounds.SHIFT,.86f,form==2?.81f:form==3?1.22f:1f);
        broadcast(p,h);
    }
    private static void reform(ServerPlayer p,Hunt h){
        h.form=0;h.mode=0;h.formEnd=0;
        h.nextShift=time(p)+Math.max(12,42-h.state.rank("transform",2)*6);
        arc(p,p.position(),.9,ASH,12);
        sound(p,p.position(),SoundEvents.WOLF_PANT,.45f,.84f);
        broadcast(p,h);
    }

    private static String readSign(ServerPlayer p,Hunt h,int mod,long now){
        if(!p.isShiftKeyDown())return "!Crouch to read sign and look in the direction you want to investigate.";
        double reach=phase(p).trailSpacing+4+h.state.rank("read_sign",0)*2;
        long maxAge=520+h.state.rank("read_sign",1)*150+(phase(p)==LycanthropeRules.Phase.WANING?220:0);
        boolean exposed=p.serverLevel().canSeeSky(p.blockPosition());
        Vec3 look=heading(p);
        UUID quarry=h.quarryEnd>now?h.quarry:null;
        var signs=h.signs.stream().filter(s->now-s.tick()<maxAge)
                .filter(s->s.point().distanceToSqr(p.position())<reach*reach)
                .filter(s->s.point().distanceToSqr(p.position())<4||look.dot(horizontal(s.point().subtract(p.position())).normalize())>
                        -.12-h.state.rank("read_sign",2)*.12)
                .filter(s->!s.faint()||p.distanceToSqr(s.point())<9||exposed||mod==1)
                .sorted(Comparator.<Sign>comparingInt(s->s.creature().equals(quarry)?0:1)
                        .thenComparingDouble(s->s.point().distanceToSqr(p.position()))).toList();
        if(signs.isEmpty())return "!No fresh signs in that direction. Try soft ground or follow a crossing.";
        Sign first=signs.getFirst();
        var creatures=new java.util.HashSet<UUID>();
        List<Sign> read=mod==2?signs.stream()
                .filter(sign->creatures.add(sign.creature())).limit(7).toList():h.signs.stream()
                .filter(s->s.creature().equals(first.creature())&&s.tick()>=now-maxAge)
                .filter(s->p.distanceToSqr(s.point())<Math.pow(reach+(mod==1?7:0)+h.state.rank("read_sign",4)*2,2))
                .sorted(mod==3?Comparator.comparingLong(Sign::tick):Comparator.comparingLong(Sign::tick).reversed())
                .limit(mod==3?9:mod==1?7:4).toList();
        h.bearing=mod==3?first.heading().scale(-1):read.getFirst().heading();
        for(Sign s:read){
            dot(p,s.point().add(0,.11,0),AMBER);
            line(p,s.point().add(0,.1,0),s.point().add(s.heading().scale(.8)).add(0,.1,0),ICE);
        }
        sound(p,first.point(),LycanthropeSounds.SPOOR,.68f,1f);
        h.observed=read;
        var clues=read.stream().filter(sign->p.distanceToSqr(sign.point())>3).toList();
        if(clues.isEmpty())clues=read;
        if(mod!=2)clues=List.of(clues.getFirst());
        h.reading=new Reading(clues,mod==3,now+95+h.state.rank("read_sign",5)*30);
        String note=mod==2?"Crossing read: "+read.stream().map(Sign::creature).distinct().count()+" animals passed here."
                :first.name()+" · "+(mod==3?"arrived from ":"headed ")+compass(h.bearing)+
                  " · "+Math.max(0,(now-first.tick())/20)+"s ago.";
        journal(p,h,"Sign",note);
        return note+" Crouch at the marked print and face "+(mod==3?"where it came from.":"along the tracks.");
    }

    private static String mark(ServerPlayer p,Hunt h,int mod){
        long worldTime=p.getServer().overworld().getGameTime();
        if(p.isShiftKeyDown()){
            if(!p.onGround())return "!Stand on firm ground to lay a scent mark.";
            Vec3 at=p.position();
            if(h.state.range.stream().anyMatch(m->m.dimension().equals(dimension(p))&&m.position().distanceToSqr(at)<16))
                return "!There is already a marker at this crossing.";
            int capacity=Math.min(7,3+(mod==1?2:0)+h.state.rank("mark_territory",2)/2);
            while(h.state.range.size()>=capacity)h.state.range.removeLast();
            h.state.range.addFirst(new LycanthropeState.Mark(dimension(p),at,0,"Fresh marker",worldTime));
            sound(p,at,LycanthropeSounds.MARKER,.74f,.97f);
            arc(p,at,.9,ASH,12);
            journal(p,h,"Range","Marked a crossing near "+p.getBlockX()+", "+p.getBlockZ()+".");
            return "Crossing marked. Return here to read what passed.";
        }
        double reach=5+h.state.rank("mark_territory",0)*2;
        var nearest=h.state.range.stream().filter(m->m.dimension().equals(dimension(p))&&p.distanceToSqr(m.position())<=reach*reach)
                .min(Comparator.comparingDouble(m->p.distanceToSqr(m.position()))).orElse(null);
        if(nearest==null)return "!Crouch-cast on solid ground to mark a crossing, or stand near one to read it.";
        if(mod==3&&worldTime-nearest.visited()>400&&h.stride>.1){
            h.stamina=Math.min(100,h.stamina+14+h.state.rank("mark_territory",3)*4);
            int index=h.state.range.indexOf(nearest);
            h.state.range.set(index,new LycanthropeState.Mark(nearest.dimension(),nearest.position(),nearest.passages(),nearest.latest(),worldTime));
            h.state.save(p);
        }
        if(mod==1)h.state.range.stream().filter(m->m!=nearest&&m.dimension().equals(nearest.dimension()))
                .findFirst().ifPresent(other->line(p,nearest.position().add(0,.25,0),other.position().add(0,.25,0),ICE));
        arc(p,nearest.position(),1.0,ICE,14);
        if(nearest.passages()>0)credit(p,h,"patrol",1);
        String detail=nearest.passages()+" passages · "+nearest.latest();
        h.fieldNote=detail;
        return detail;
    }

    private static boolean pack(ServerPlayer a,ServerPlayer b){
        return a.isAlliedTo(b)||DiplomacyManager.allied(a.getServer(),a.getUUID(),b.getUUID());
    }

    private static int signal(ServerPlayer p,Hunt h,Vec3 source,Vec3 point,double reach,int hold,
                              boolean reply,boolean aroundCover){
        int heard=0;
        Vec3 facing=heading(p);
        for(ServerPlayer other:p.serverLevel().players()){
            if(other==p||!other.isAlive()||!pack(p,other))continue;
            Vec3 direction=other.position().subtract(source);
            double radius=reach*(path(p,source.add(0,1.1,0),other.getEyePosition())||aroundCover?1:.62)
                    *(facing.dot(horizontal(direction).normalize())>.45?1.08:1);
            if(direction.lengthSqr()>radius*radius)continue;
            if("lycanthrope".equals(Progress.load(other).primary))
                hunt(other).signal=new Signal(p.getUUID(),p.getGameProfile().getName(),point,other.position(),time(p)+hold,reply);
            hint(other,"Howl from "+p.getGameProfile().getName()+" · "+compass(point.subtract(other.position()))+
                    " · "+Math.round(point.distanceTo(other.position()))+" blocks");
            heard++;
        }
        sound(p,source,LycanthropeSounds.HOWL,1f,.87f);
        arc(p,source,2.5,ICE,20);
        return heard;
    }

    private static int guideWolves(ServerPlayer p,Vec3 point){
        int moved=0;
        for(Wolf wolf:p.serverLevel().getEntitiesOfClass(Wolf.class,p.getBoundingBox().inflate(16),
                w->p.getUUID().equals(w.getOwnerUUID())&&!w.isInSittingPose())){
            if(wolf.getNavigation().moveTo(point.x,point.y,point.z,1.15))moved++;
            if(moved>=4)break;
        }
        return moved;
    }

    private static String howl(ServerPlayer p,Hunt h,int mod,long now){
        double reach=28+5*h.state.rank("howl",0)+h.state.rank("howl",2)*2;
        int memory=260+h.state.rank("howl",1)*50;
        Signal incoming=h.signal;
        boolean heard=incoming!=null&&incoming.end()>now;
        if(p.isShiftKeyDown()&&heard){
            h.signal=null;
            if(mod==2){
                int count=signal(p,h,p.position(),incoming.point(),reach+8,memory,false,true);
                if(count>0)credit(p,h,"signal",1);
                return "Signal relayed to "+count+" packmates.";
            }
            ServerPlayer sender=p.getServer().getPlayerList().getPlayer(incoming.sender());
            if(sender==null||sender.level()!=p.level()||!pack(p,sender)||sender.distanceToSqr(p)>72*72)
                return "!The original caller has moved out of reach.";
            hint(sender,"Answer from "+p.getGameProfile().getName()+" · "+compass(p.position().subtract(sender.position())));
            if(incoming.answer()&&"lycanthrope".equals(Progress.load(sender).primary))
                hunt(sender).signal=new Signal(p.getUUID(),p.getGameProfile().getName(),p.position(),sender.position(),now+memory,false);
            credit(p,h,"signal",1);
            sound(p,p.position(),SoundEvents.WOLF_HOWL,.67f,1.18f);
            return "You answered "+incoming.name()+".";
        }
        Vec3 point=mod==1?p.position().add(heading(p).scale(8)):p.position();
        int count=signal(p,h,p.position(),point,reach,memory,mod==3,h.state.rank("howl",5)>=3);
        if(mod==1)count+=guideWolves(p,point);
        if(count>0)credit(p,h,"signal",1);
        return count==0?"Your call travelled the ridge. No packmate answered within earshot.":"Howl heard by "+count+" packmates.";
    }

    private static LivingEntity aimed(ServerPlayer p,double distance,boolean hostileOnly){
        Vec3 eye=p.getEyePosition(), end=eye.add(p.getLookAngle().scale(distance));
        var hit=p.serverLevel().clip(new ClipContext(eye,end,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p));
        if(hit.getType()!=HitResult.Type.MISS)end=hit.getLocation();
        Vec3 limit=end;
        return p.serverLevel().getEntitiesOfClass(Mob.class,new AABB(eye,end).inflate(.55),
                mob->mob.isAlive()&&p.hasLineOfSight(mob)&&(hostileOnly?hostile(p,mob):trackable(mob))
                        &&(mob.getBoundingBox().inflate(.34).contains(eye)||mob.getBoundingBox().inflate(.34).clip(eye,limit).isPresent()))
                .stream().min(Comparator.comparingDouble(p::distanceToSqr)).orElse(null);
    }

    private static boolean trackable(Mob mob){
        return mob.isAlive()&&(!(mob instanceof TamableAnimal animal)||!animal.isTame());
    }

    private static boolean hostile(ServerPlayer p,LivingEntity e){
        if(!(e instanceof Mob mob)||!trackable(mob)||p.isAlliedTo(e)
                ||e instanceof net.minecraft.world.entity.boss.wither.WitherBoss)return false;
        String realm=KingdomMobAllegiance.kingdom(p.getServer(),e);
        if(realm.isBlank())return e instanceof Enemy;
        String ours=KingdomMobAllegiance.kingdom(p.getServer(),p);
        return !ours.isBlank()&&"HOSTILE".equals(DiplomacyManager.kingdomStatus(p.getServer(),ours,realm));
    }

    private static LivingEntity quarry(ServerPlayer p,Hunt h,long now){
        if(h.quarry==null||h.quarryEnd<=now)return null;
        var e=p.serverLevel().getEntity(h.quarry);
        return e instanceof Mob mob&&trackable(mob)?mob:null;
    }

    private static String advanced(ServerPlayer p,Hunt h,String id,int mod,long now){
        int a=h.state.rank(id,0), b=h.state.rank(id,1), c=h.state.rank(id,2), d=h.state.rank(id,3);
        Vec3 at=p.position(), aim=heading(p);
        return switch(id){
            case "rendezvous" -> {
                Vec3 point=mod==2&&h.signal!=null&&h.signal.end()>now?h.signal.point():surface(p,at.add(aim.scale(5+a)));
                if(point==null)yield "!Aim along a walkable approach.";
                int heard=signal(p,h,at,point,32+c*4+(mod==1&&p.serverLevel().canSeeSky(p.blockPosition())?10+d:0),
                        240+b*30,false,false);
                if(mod==3)heard+=guideWolves(p,point);
                line(p,at,point,ICE);if(heard>0)credit(p,h,"ascendancy",2);
                yield "Rendezvous set "+compass(point.subtract(at))+" · "+heard+" allies heard.";
            }
            case "relay_run" -> {
                Signal heard=h.signal;
                if(heard==null||heard.end()+b*20<=now)yield "!Wait for a packmate's call before relaying it.";
                double travel=Math.max(3,8-a-(mod==1?3:0));
                if(p.distanceToSqr(heard.heardAt())<travel*travel)yield "!Carry the call at least "+(int)travel+" blocks from where you heard it.";
                h.signal=null;
                int count=signal(p,h,at,heard.point(),30+c*5+(mod==2?15:0),240,false,mod==3||d>=3);
                if(count>0)credit(p,h,"ascendancy",2);
                yield "You carried the call across the terrain to "+count+" listeners.";
            }
            case "rear_guard" -> {
                Vec3 point=mod==2?h.state.range.stream().filter(m->m.dimension().equals(dimension(p)))
                        .map(LycanthropeState.Mark::position).findFirst().orElse(at):at;
                signal(p,h,at,point,26+d*4,210+b*30,false,false);
                ready(h,id,at,point,now,170+b*22);
                yield "Retreat sign set. Move out of the area to finish the withdrawal.";
            }
            case "claim_quarry" -> {
                LivingEntity target=aimed(p,12+a*2,false);
                if(target==null)yield "!Look at an untamed creature you can actually see.";
                h.quarry=target.getUUID();h.quarryEnd=now+480+b*100+(mod==2?220:0);
                h.bearing=horizontal(target.position().subtract(at)).normalize();
                int copies=0;
                for(Sign sign:h.signs){
                    if(!sign.creature().equals(h.quarry)||p.distanceToSqr(sign.point())>
                            Math.pow(18+d*2+(mod==1?7:0),2))continue;
                    dot(p,sign.point().add(0,.14,0),AMBER);
                    if(++copies>=4+c)break;
                }
                if(mod==3&&target instanceof Animal animal&&p.distanceToSqr(animal)<36)
                    animal.getNavigation().moveTo(animal.getX()+h.bearing.x*4,animal.getY(),animal.getZ()+h.bearing.z*4,1.22);
                journal(p,h,"Quarry",target.getName().getString()+" picked out of the trail.");
                yield "Quarry read. Future sign reads prefer this creature.";
            }
            case "crossing_cut" -> {
                LivingEntity target=quarry(p,h,now);
                if(target==null)target=aimed(p,12+c*2,false);
                if(target==null||!p.hasLineOfSight(target))yield "!Read a visible moving quarry before choosing a cutoff.";
                Vec3 motion=horizontal(target.getDeltaMovement());
                if(motion.lengthSqr()<.005)yield "!The quarry is still. Wait for it to move.";
                double lead=mod==1?3:mod==2?8:5;
                Vec3 point=surface(p,target.position().add(motion.normalize().scale(lead+a*.6)));
                if(point==null)yield "!The next crossing is hidden or obstructed.";
                ready(h,id,at,point,now,110+b*16+(mod==3?60:0));
                arc(p,point,.9,AMBER,14);
                yield "Cutoff marked "+compass(point.subtract(at))+". Reach it on foot.";
            }
            case "last_stride" -> {
                var target=quarry(p,h,now);
                if(target==null)target=aimed(p,12,true);
                if(target==null||!hostile(p,target))yield "!Choose an eligible hostile quarry first.";
                h.quarry=target.getUUID();h.quarryEnd=now+240;
                ready(h,id,at,target.position(),now,105+b*16+(mod==2?65:0));
                Vec3 approach=horizontal(target.position().subtract(at)).normalize();
                Vec3 side=new Vec3(-approach.z,0,approach.x);
                for(double offset:new double[]{.75,1.45,2.15}){
                    Vec3 tip=at.add(approach.scale(offset)).add(0,.1,0);
                    line(p,tip.add(approach.scale(-.32)).add(side.scale(.28)),tip,ICE);
                    line(p,tip.add(approach.scale(-.32)).add(side.scale(-.28)),tip,ICE);
                }
                sound(p,at,LycanthropeSounds.CLAW,.42f,.67f);
                yield "Build pace, close the gap, and land a melee strike on the quarry.";
            }
            case "foothold" -> {
                if(!p.onGround())yield "!Find solid footing first.";
                ready(h,id,at,Vec3.ZERO,now,185+b*24+(mod==3?80:0));
                arc(p,at,2+a*.24+(mod==1?.8:0),ASH,22);
                yield "Footing marked. Crouch within it to resist displacement.";
            }
            case "whitewater" -> {
                if(!p.isInWater())yield "!Enter water first.";
                ready(h,id,at,Vec3.ZERO,now,130+b*18);
                p.serverLevel().sendParticles(ParticleTypes.SPLASH,p.getX(),p.getY()+.4,p.getZ(),13,.30,.20,.30,.08);
                sound(p,at,SoundEvents.PLAYER_SWIM,.68f,.72f);
                yield "Whitewater ready. Use gaze to set the stroke; crouch to use a quiet ford.";
            }
            case "stone_gate" -> {
                if(!p.onGround())yield "!Set the gate while standing on solid ground.";
                ready(h,id,at,aim,now,150+b*25);
                arc(p,at,1.7+a*.15+(mod==2?.85:0),ASH,16);
                yield "Gate set. Face the pressure and hold your footing.";
            }
            case "second_skin" -> {
                if(!night(p)||h.state.lineage.isBlank())yield "!Bind a lineage and wait for dusk.";
                if(h.stamina<17-a)yield "!You need more breath for a second skin.";
                int form=mod==0?form(h.state.lineage)%3+1:mod;
                Vec3 motion=p.getDeltaMovement();
                shift(p,h,form,4,now,140+b*26);
                velocity(p,motion.scale(1+.04*d));
                yield "Second skin borrowed. Recast to return to your lineage.";
            }
            case "limbcraft" -> {
                if(!night(p))yield "!Limbcraft answers after dusk.";
                ready(h,id,at,Vec3.ZERO,now,85+b*14);
                if(mod==1||mod==0)velocity(p,aim.scale(.32+a*.045).add(0,.09,0));
                arc(p,at,.75,ICE,12);
                yield mod==2?"Crouch to plant borrowed paws.":mod==3?"Look up and press into a wall to use borrowed claws.":"Borrowed hindlegs carry your stride.";
            }
            case "moon_dance" -> {
                if(!night(p))yield "!Moon Dance answers after dusk.";
                Vec3 motion=p.getDeltaMovement();
                double speed=horizontal(motion).length();
                if(speed<.18-c*.018)yield "!Build movement before cutting into a new line.";
                if(mod==2){
                    ready(h,id,at,motion,now,45+b*10);
                    velocity(p,new Vec3(motion.x*.25,motion.y,motion.z*.25));
                    yield "Speed banked. Recast into the new line.";
                }
                if(mod==3&&!p.isShiftKeyDown())yield "!Crouch to take the diagonal step.";
                Vec3 dir=mod==3?aim.add(-aim.z*.65,0,aim.x*.65).normalize():aim;
                double keep=mod==1?1.1:.86;
                velocity(p,dir.scale(Math.min(.93,speed*(keep+a*.07))).add(0,motion.y,0));
                line(p,at,at.add(dir.scale(2)),ICE);
                yield "Moon Dance carries your movement into the turn.";
            }
            case "still_watch" -> {
                if(!p.isShiftKeyDown())yield "!Crouch at your lookout first.";
                ready(h,id,at,mod==2?aim.scale(-1):aim,now,100+b*15+(mod==3?70:0));
                Vec3 direction=mod==2?aim.scale(-1):aim;
                Vec3 side=new Vec3(-direction.z,0,direction.x);
                for(int i=-2;i<=2;i++)dot(p,at.add(direction.scale(1.7-Math.abs(i)*.24)).add(side.scale(i*.31)).add(0,.14,0),ASH);
                sound(p,at,LycanthropeSounds.SPOOR,.40f,.82f);
                yield "Hold still and watch. Signs resolve while you stay crouched.";
            }
            case "drop_claw" -> {
                LivingEntity target=aimed(p,11,true);
                if(target==null||p.getY()-target.getY()<1.8-a*.14)yield "!Aim at an eligible hostile below you.";
                h.quarry=target.getUUID();h.quarryEnd=now+140;
                ready(h,id,at,target.position(),now,100+b*15);
                Vec3 fall=target.position().add(0,target.getBbHeight()*.85,0);
                line(p,fall.add(0,Math.min(4,p.getY()-target.getY()),0),fall,ICE);
                sound(p,at,LycanthropeSounds.CLAW,.43f,1.4f);
                yield "Drop Claw ready. Descend under your own movement and strike on contact.";
            }
            case "broken_cover" -> {
                ready(h,id,at,Vec3.ZERO,now,185+b*20+(mod==2?65:0));
                p.serverLevel().sendParticles(ParticleTypes.SMOKE,p.getX(),p.getY()+.18,p.getZ(),9,.26,.10,.26,.013);
                yield "Keep moving between cover. Your breath returns after breaking sight through several patches.";
            }
            default -> "!Unknown Lycanthrope technique.";
        };
    }

    public static void beginMelee(ServerPlayer p,Entity victim){
        Hunt h=HUNTS.get(p.getUUID());
        if(h!=null&&victim instanceof LivingEntity e&&hostile(p,e)){
            h.melee=e.getUUID();h.meleeTick=time(p);
        }
    }

    public static float incoming(ServerPlayer p,Entity source,float damage){
        Hunt h=HUNTS.get(p.getUUID());
        if(h==null||!(source instanceof LivingEntity e)||!hostile(p,e))return damage;
        Vec3 direction=horizontal(e.position().subtract(p.position())).normalize();
        if(heading(p).dot(direction)<.25)return damage;
        long now=time(p);
        if(active(h,"stone_gate",now)){
            int mod=h.state.mod("stone_gate");
            double radius=1.7+h.state.rank("stone_gate",0)*.15+(mod==2?.85:mod==1?-.35:0);
            if(p.onGround()&&p.distanceToSqr(h.stance.origin())<radius*radius
                    &&h.stance.target().dot(direction)>.1){
                arc(p,p.position(),1.05,ASH,13);
                sound(p,p.position(),SoundEvents.SHIELD_BLOCK,.65f,.65f);
                if(mod==3&&p.isShiftKeyDown())velocity(p,new Vec3(-direction.z,.08,direction.x)
                        .scale(.32+.05*h.state.rank("stone_gate",3)));
                credit(p,h,"ascendancy",1);
                return damage*(float)Math.max(.44,(mod==1?.64:.77)-.04*h.state.rank("stone_gate",2));
            }
        }
        if(h.form==2&&p.isShiftKeyDown()&&p.onGround()&&h.stamina>=4){
            h.stamina-=4;
            return damage*(float)(.85-.025*h.state.rank("transform",4)-(h.mode==1?.08:0));
        }
        return damage;
    }

    public static float strike(ServerPlayer p,LivingEntity victim,float damage){
        Hunt h=HUNTS.get(p.getUUID());
        long now=time(p);
        if(h==null||h.meleeTick!=now||!victim.getUUID().equals(h.melee)||!hostile(p,victim))return damage;
        h.melee=null;
        if(h.stance==null||h.stance.end()<=now)return damage;
        var stance=h.stance;
        String art=stance.art();
        int mod=h.state.mod(art);
        Vec3 direction=horizontal(p.position().subtract(victim.position())).normalize();
        double facing=horizontal(victim.getLookAngle()).normalize().dot(direction);
        if(art.equals("clawwork")){
            if(!p.onGround()||p.distanceToSqr(victim)>Math.pow(3.15+h.state.rank(art,5)*.17,2)
                    ||!LycanthropeRules.flank(facing,h.state.rank(art,0)))return damage;
            h.stance=null;
            int force=h.state.rank(art,3);
            if(mod==1&&victim.onGround()){
                Vec3 side=new Vec3(-direction.z,0,direction.x);
                victim.push(side.x*(.46+.045*force),.06,side.z*(.46+.045*force));
                if(victim instanceof Mob mob)mob.getNavigation().stop();
            }else if(mod==2){
                ready(h,"opened",p.position(),victim.position(),now,34+force*4);
                h.quarry=victim.getUUID();h.quarryEnd=now+60;
            }else if(mod==3){
                Vec3 side=new Vec3(-direction.z,0,direction.x);
                velocity(p,side.scale(.46+.04*force).add(0,.08,0));
            }
            credit(p,h,"clawwork",1);
            clawFx(p,victim);
            return damage+1.4f+force*.27f;
        }
        if(art.equals("opened")&&victim.getUUID().equals(h.quarry)){
            h.stance=null;clawFx(p,victim);return damage+2.2f;
        }
        if(art.equals("last_stride")&&victim.getUUID().equals(h.quarry)){
            double need=Math.max(3,7-h.state.rank(art,0)*.55-(mod==1?2:0));
            if(p.distanceToSqr(stance.origin())<need*need||h.stride<.42-h.state.rank(art,2)*.055)return damage;
            h.stance=null;clawFx(p,victim);credit(p,h,"ascendancy",2);
            if(mod==3)velocity(p,p.getDeltaMovement().scale(1.15+h.state.rank(art,3)*.07));
            return damage+3;
        }
        if(art.equals("drop_claw")&&victim.getUUID().equals(h.quarry)){
            double drop=stance.origin().y-p.getY();
            double need=(mod==1?.85:mod==2?2.5:1.55)-h.state.rank(art,0)*.10;
            if(drop<need||p.getDeltaMovement().y>-.10)return damage;
            h.stance=null;clawFx(p,victim);credit(p,h,"ascendancy",2);
            if(mod==1)p.fallDistance=Math.min(2,p.fallDistance);
            if(mod==3)velocity(p,horizontal(p.getDeltaMovement()).scale(.86+h.state.rank(art,3)*.06).add(0,.06,0));
            return damage+(float)Math.min(6,1.6+drop*(mod==2?.7:.5)+h.state.rank(art,2)*.25);
        }
        return damage;
    }

    private static void clawFx(ServerPlayer p,LivingEntity victim){
        Vec3 at=victim.position().add(0,victim.getBbHeight()*.58,0), look=heading(p);
        Vec3 cross=new Vec3(-look.z,0,look.x);
        for(int i=-1;i<=1;i++){
            Vec3 from=at.add(cross.scale(-.50)).add(0,.45+i*.21,0);
            Vec3 to=at.add(cross.scale(.53)).add(0,-.32+i*.21,0);
            line(p,from,to,i==0?ICE:ASH);
        }
        sound(p,at,LycanthropeSounds.CLAW,.9f,.98f);
    }

    public static void tick(ServerPlayer p){
        Hunt h=HUNTS.get(p.getUUID());
        if(h==null){
            if(p.tickCount%20!=0||!"lycanthrope".equals(Progress.load(p).primary))return;
            h=hunt(p);
        }
        if(!p.isAlive()){clear(p);return;}
        long now=time(p);
        if(p.tickCount%20==0&&!"lycanthrope".equals(Progress.load(p).primary)){clear(p);return;}
        Vec3 travel=horizontal(p.position().subtract(h.lastPosition));
        double pace=travel.length();
        Vec3 movement=travel.normalize();
        h.stride=LycanthropeRules.stride(h.stride,pace,h.lastHeading.dot(movement));
        h.lastHeading=movement;h.lastPosition=p.position();
        tickRite(p,h,now);
        tickReading(p,h,now);
        if(p.tickCount%12==0)sampleSigns(p,h,now);
        if(p.tickCount%30==0)sampleMarkers(p,h,now);
        if(h.form!=0)tickForm(p,h,now,pace);
        else if(p.tickCount%12==0&&!p.isSprinting())h.stamina=Math.min(100,h.stamina+(p.isShiftKeyDown()?4:2));
        if(h.stance!=null)tickStance(p,h,now,pace);
        if(h.signal!=null&&h.signal.end()<=now)h.signal=null;
        if(p.tickCount%20==0){
            if(h.form!=0)broadcast(p,h);
            else PacketDistributor.sendToPlayer(p,visual(p,h,0));
        }
    }

    private static void tickReading(ServerPlayer p,Hunt h,long now){
        Reading reading=h.reading;
        if(reading==null)return;
        if(now>=reading.until()){h.reading=null;return;}
        for(Sign clue:reading.clues()){
            if(now%13==0)arc(p,clue.point(),.52,AMBER,6);
            if(!p.isShiftKeyDown()||p.distanceToSqr(clue.point())>2.9)continue;
            Vec3 direction=reading.backward()?clue.heading().scale(-1):clue.heading();
            if(heading(p).dot(direction)<.55)continue;
            h.reading=null;
            credit(p,h,"tracks",1);
            sound(p,clue.point(),LycanthropeSounds.SPOOR,.47f,1.4f);
            hint(p,"Trail confirmed · "+clue.name()+" · "+compass(direction));
            return;
        }
    }

    private static void sampleSigns(ServerPlayer p,Hunt h,long now){
        Map<UUID,Vec3> nearby=new HashMap<>();
        int sampled=0;
        for(Mob e:p.serverLevel().getEntitiesOfClass(Mob.class,p.getBoundingBox().inflate(23,8,23),Lycanthrope::trackable)){
            if(++sampled>28)break;
            Vec3 at=e.position(), before=h.lastTrack.get(e.getUUID());
            nearby.put(e.getUUID(),at);
            if(before==null||!e.onGround()||horizontal(at.subtract(before)).lengthSqr()<.31)continue;
            var terrain=p.serverLevel().getBlockState(e.blockPosition().below());
            boolean faint=terrain.is(net.minecraft.tags.BlockTags.BASE_STONE_OVERWORLD)||e.isInWater();
            h.signs.addFirst(new Sign(e.getUUID(),e.getName().getString(),at,
                    horizontal(at.subtract(before)).normalize(),now,faint));
        }
        h.lastTrack.clear();h.lastTrack.putAll(nearby);
        while(h.signs.size()>96||!h.signs.isEmpty()&&now-h.signs.getLast().tick()>1400)h.signs.removeLast();
    }

    private static void sampleMarkers(ServerPlayer p,Hunt h,long now){
        boolean changed=false;
        int capacity=12+6*h.state.rank("mark_territory",1)+(h.state.mod("mark_territory")==2?12:0);
        for(int i=0;i<h.state.range.size();i++){
            var marker=h.state.range.get(i);
            if(!marker.dimension().equals(dimension(p))||p.distanceToSqr(marker.position())>32*32)continue;
            var recent=h.signs.stream().filter(s->now-s.tick()<30&&s.point().distanceToSqr(marker.position())<=16)
                    .findFirst().orElse(null);
            if(recent==null)continue;
            String latest=recent.name()+" passed "+compass(recent.heading());
            if(latest.equals(marker.latest())&&h.state.mod("mark_territory")!=2)continue;
            h.state.range.set(i,new LycanthropeState.Mark(marker.dimension(),marker.position(),
                    Math.min(capacity,marker.passages()+1),latest,marker.visited()));
            changed=true;
        }
        if(changed)h.state.save(p);
    }

    private static void tickForm(ServerPlayer p,Hunt h,long now,double pace){
        if(!night(p)||p.isPassenger()||h.stamina<=0||h.formEnd>0&&now>=h.formEnd){
            reform(p,h);hint(p,"The beast gives way to your human shape.");return;
        }
        int footing=h.state.rank("transform",1);
        if(h.mode==4)footing=Math.max(footing,h.state.rank("second_skin",2));
        if(now-h.shifted<(h.mode==3?4:8))return;
        Vec3 motion=p.getDeltaMovement(), aim=heading(p);
        if(h.form==1&&p.isSprinting()&&p.onGround()&&p.tickCount%4==0){
            double strength=(.045+footing*.009)*(h.mode==1?1.45:1);
            Vec3 move=horizontal(motion).add(aim.scale(strength*h.stride));
            double cap=h.mode==1?.68:.58;
            if(move.length()>cap)move=move.normalize().scale(cap);
            velocity(p,new Vec3(move.x,motion.y,move.z));
        }else if(h.form==2&&p.isInWater()&&p.isSprinting()&&p.tickCount%5==0){
            velocity(p,motion.scale(.72).add(aim.scale(.13+footing*.02+(h.mode==1?.075:0))));
        }else if(h.form==2&&h.mode==2&&p.isShiftKeyDown()&&!p.onGround()&&motion.y<-.19&&p.tickCount%3==0){
            velocity(p,new Vec3(motion.x*.91,Math.max(-.23-footing*.012,motion.y*.67),motion.z*.91));
            p.fallDistance=Math.min(2.8f,p.fallDistance);
        }else if(h.form==3&&p.isShiftKeyDown()&&p.horizontalCollision&&p.getXRot()<-24&&p.tickCount%4==0){
            velocity(p,motion.scale(.45).add(0,.18+footing*.025+(h.mode==2?.07:h.mode==1?.045:0),0));
            if(p.tickCount%8==0)h.stamina=Math.max(0,h.stamina-1);
        }
        if(p.tickCount%6==0&&pace>.08){
            Vec3 side=new Vec3(-h.lastHeading.z,0,h.lastHeading.x);
            Vec3 step=p.position().add(side.scale((p.tickCount%12==0?1:-1)*.21)).add(0,.08,0);
            dot(p,step,h.form==2?ASH:ICE);
            if(!p.isShiftKeyDown()&&p.onGround()&&p.tickCount%(h.form==2?12:6)==0)
                sound(p,step,SoundEvents.WOLF_STEP,h.form==2?.62f:.32f,h.form==2?.6f:h.form==3?1.35f:.93f);
        }
        int interval=12+h.state.rank("transform",3)*4;
        if(p.tickCount%interval==0){
            int drain=p.isSprinting()?3:pace>.07?2:1;
            if(h.mode==1&&p.isSprinting())drain++;
            if(h.form==3&&p.isShiftKeyDown()&&!p.horizontalCollision)drain=Math.max(0,drain-1);
            h.stamina=Math.max(0,h.stamina-drain);
        }
        if(p.tickCount%20==0&&h.mode!=3)presence(p,h,now,pace);
    }

    private static void presence(ServerPlayer p,Hunt h,long now,double pace){
        h.wary.entrySet().removeIf(e->e.getValue()<=now);
        double radius=phase(p).presence+(h.form==2?2:0)+(h.mode==1?2:0);
        if(p.isShiftKeyDown())radius*=h.form==3||h.mode==2?.35:.55;
        if(!p.serverLevel().canSeeSky(p.blockPosition()))radius*=.75;
        int reacted=0;
        for(Mob mob:p.serverLevel().getEntitiesOfClass(Mob.class,p.getBoundingBox().inflate(radius),Lycanthrope::trackable)){
            if(p.distanceToSqr(mob)>radius*radius||!mob.hasLineOfSight(p)||h.wary.containsKey(mob.getUUID()))continue;
            if(mob instanceof Animal){
                if(pace<.09&&p.distanceToSqr(mob)>16)continue;
                Vec3 direction=horizontal(mob.position().subtract(p.position())).normalize();
                Vec3 escape=mob.position().add(direction.scale(h.form==2?6:4.5));
                mob.getNavigation().moveTo(escape.x,escape.y,escape.z,1.33);
            }else if(hostile(p,mob)&&p.distanceToSqr(mob)>9&&mob.getTarget()==p&&phase(p)==LycanthropeRules.Phase.FULL){
                mob.getNavigation().stop();
            }else continue;
            h.wary.put(mob.getUUID(),now+110);
            if(++reacted>=4)break;
        }
    }

    private static void tickStance(ServerPlayer p,Hunt h,long now,double pace){
        Stance s=h.stance;
        if(s.end()<=now){h.stance=null;return;}
        String art=s.art();
        int mod=h.state.mod(art);
        int a=h.state.rank(art,0), c=h.state.rank(art,2), d=h.state.rank(art,3);
        Vec3 motion=p.getDeltaMovement();
        switch(art){
            case "crossing_cut" -> {
                if(now%9==0&&p.distanceToSqr(s.target())<32*32)arc(p,s.target(),.65,AMBER,8);
                if(p.distanceToSqr(s.target())<Math.pow(1.3+d*.16,2)){
                    h.stance=null;h.stamina=Math.min(100,h.stamina+14);
                    credit(p,h,"ascendancy",2);hint(p,"Crossing cut reached. Breath restored.");
                }
            }
            case "rear_guard" -> {
                if(p.distanceToSqr(s.origin())>Math.pow(12-a*.9-(mod==1?3:0),2)){
                    h.stance=null;h.stamina=Math.min(100,h.stamina+12+c*3+(mod==3?7:0));
                    credit(p,h,"ascendancy",2);hint(p,"Withdrawal completed.");
                }
            }
            case "foothold" -> {
                double radius=2+a*.24+(mod==1?.8:0);
                if(p.isShiftKeyDown()&&p.distanceToSqr(s.origin())<radius*radius&&now%5==0){
                    if(mod==2&&p.horizontalCollision&&p.getXRot()<-25)
                        velocity(p,motion.scale(.5).add(0,.17+.03*d,0));
                    else if(p.onGround())velocity(p,new Vec3(motion.x*(.62-c*.035),motion.y,motion.z*(.62-c*.035)));
                }
            }
            case "whitewater" -> {
                if(!p.isInWater()){h.stance=null;break;}
                if(now%6!=0)break;
                Vec3 aim=heading(p);
                if(mod==1)aim=aim.add(-aim.z*.8,0,aim.x*.8).normalize();
                double strength=.12+a*.013+c*.015+(mod==2?.06:0);
                if(mod==3&&p.isShiftKeyDown()){
                    strength*=.58;h.stamina=Math.min(100,h.stamina+1+d/2);
                }
                velocity(p,motion.scale(.63).add(aim.scale(strength)));
                dot(p,p.position().add(0,.2,0),ICE);
            }
            case "limbcraft" -> {
                if(now%5!=0)break;
                if(mod==3&&p.horizontalCollision&&p.getXRot()<-22)
                    velocity(p,motion.scale(.38+d*.02).add(0,.19+a*.026,0));
                else if(mod==2&&p.isShiftKeyDown()&&p.onGround())
                    velocity(p,new Vec3(motion.x*(.55-a*.04),motion.y,motion.z*(.55-a*.04)));
                else if(mod<=1&&p.isSprinting())
                    velocity(p,motion.add(heading(p).scale(.036+.008*a)));
            }
            case "still_watch" -> {
                if(!p.isShiftKeyDown()||p.distanceToSqr(s.origin())>.70){h.stance=null;break;}
                if(now%15==0){
                    double reach=16+a*3+(mod==1?10:0);
                    var found=h.signs.stream().filter(sign->now-sign.tick()<480+d*100+(mod==3?300:0)
                            &&p.distanceToSqr(sign.point())<reach*reach
                            &&s.target().dot(horizontal(sign.point().subtract(p.position())).normalize())>.35-c*.12)
                            .findFirst().orElse(null);
                    if(found!=null){
                        dot(p,found.point().add(0,.28,0),AMBER);
                        hint(p,"Still Watch · "+found.name()+" · "+compass(found.point().subtract(p.position())));
                        if(now-s.start()>35)credit(p,h,"ascendancy",1);
                    }
                }
            }
            case "broken_cover" -> {
                if(now%(16+d*2)!=0||pace<.045)break;
                if(path(p,p.getEyePosition(),s.origin().add(0,1.3,0))
                        ||p.distanceToSqr(s.target())<Math.pow(2.1-a*.24,2))break;
                int count=s.count()+1;
                if(count>=(mod==1?2:3)){
                    h.stance=null;h.stamina=Math.min(100,h.stamina+11+c*3+(mod==3?9:0));
                    credit(p,h,"ascendancy",2);hint(p,"Cover broken. Breath restored.");
                }else{
                    h.stance=new Stance(art,s.origin(),p.position(),s.start(),s.end(),count);
                    hint(p,"Broken Cover · "+count+" crossings");
                }
            }
            default -> { }
        }
    }

    public static void track(ServerPlayer observer,ServerPlayer subject){
        Hunt h=HUNTS.get(subject.getUUID());
        if(h!=null&&h.form!=0)PacketDistributor.sendToPlayer(observer,visual(subject,h,h.form));
    }

    private static LycanthropeVisual visual(ServerPlayer p,Hunt h,int form){
        int coat=switch(h.state.coat){case "frost" -> 1;case "ember" -> 2;case "ink" -> 3;default -> 0;};
        return new LycanthropeVisual(p.getId(),(byte)form,(byte)h.mode,(byte)coat,(byte)h.stamina,
                (byte)Math.floorMod(p.getServer().overworld().getMoonPhase(),8),night(p));
    }
    private static void broadcast(ServerPlayer p,Hunt h){
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(p,visual(p,h,h.form));
    }
    private Lycanthrope(){}


}
