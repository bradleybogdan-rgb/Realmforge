package com.bannerclaim.ascendancy.lich;

import com.bannerclaim.DiplomacyManager;
import com.bannerclaim.KingdomMobAllegiance;
import com.bannerclaim.ascendancy.network.ProgressSync;
import com.bannerclaim.ascendancy.progression.Progress;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Vector3f;

/** Server-owned Lich gameplay. The Ledger sends intents and displays the resulting state. */
public final class Lich {
    private static final Map<UUID,Soul> SOULS=new HashMap<>();
    private static final String CLASS="lich";
    private static final int MAX_COHERENCE=100;
    private record Echo(Vec3 point,int kind,String creature,long expires) {}
    private record Effect(String art,Vec3 point,Vec3 vector,UUID target,long began,long until,int count) {
        Effect count(int next){return new Effect(art,point,vector,target,began,until,next);}
    }
    private static final class Soul {
        final LichState saved;
        final Map<String,Long> cooldowns=new HashMap<>();
        final List<Echo> loose=new ArrayList<>();
        final Map<String,Effect> effects=new HashMap<>();
        SoulCircuit circuit;
        long lastEcho=-120, lastHarvest=-120, circuitNumber;
        int coherence=56;
        float debt;
        long due;
        Soul(ServerPlayer p){
            saved=LichState.load(p);
            coherence=saved.coherence;
            debt=saved.debt;
            due=saved.due;
        }
    }

    public record Vessel(String dimension,int x,int y,int z,boolean nearby,boolean intact) {}
    public record Circuit(String skill,int choice,String echo,int cost,int[] rings,int[] target,boolean aligned) {}
    public record Artifact(String name,String effect) {}
    public record View(String primary,String ascendancy,String finish,Vessel vessel,int coherence,
                       int[] echoes,int reserve,int ink,int inscriptions,int returns,
                       List<String> owned,Map<String,Integer> modulations,Map<String,int[]> ranks,
                       Circuit circuit,List<LichState.Note> journal,String fieldState,int looseEchoes,
                       List<Artifact> shelf,Artifact offered,int[] plinths) {}

    public static View view(ServerPlayer p,Progress progress){
        Soul soul=SOULS.get(p.getUUID());
        LichState saved=soul==null?LichState.load(p):soul.saved;
        var anchor=saved.anchor;
        Vessel vessel=anchor==null?null:new Vessel(anchor.dimension(),anchor.pos().getX(),anchor.pos().getY(),
                anchor.pos().getZ(),near(p,saved,8),valid(p,saved));
        SoulCircuit circuit=soul==null?null:soul.circuit;
        Circuit snapshot=circuit==null?null:new Circuit(circuit.skill,circuit.choice,LichState.ECHOES[circuit.echo],
                circuit.cost,circuit.rings.clone(),circuit.target.clone(),circuit.aligned());
        String status=soul!=null&&soul.debt>0?"Debt outstanding":
                saved.fracturedUntil>worldTime(p)?"Vessel fractured":near(p,saved,20)?"Tether stable":"Away from vessel";
        return new View(progress.primary,progress.archetype,saved.finish,vessel,soul==null?saved.coherence:soul.coherence,
                saved.echoes.clone(),saved.reserve,saved.ink,saved.inscriptions,saved.returns,
                progress.unlocked.stream().filter(s->s.startsWith("lich_")).toList(),Map.copyOf(saved.modulations),
                Map.copyOf(saved.ranks),snapshot,List.copyOf(saved.journal),status,soul==null?0:soul.loose.size(),
                java.util.Arrays.stream(saved.relics).map(Lich::artifact).toList(),artifact(p.getMainHandItem()),saved.plinths.clone());
    }

    public static String manage(ServerPlayer p,String operation,String value,int index){
        Progress progress=Progress.load(p);
        if(operation.equals("choose")){
            if(!progress.primary.isBlank())throw new IllegalArgumentException("Your primary calling is already bound.");
            progress.primary=CLASS;
            progress.save(p);
            ProgressSync.send(p);
            Soul soul=soul(p);
            note(p,soul,"Awakening","Set a soul lantern on chiseled deepslate to prepare your phylactery.");
            return "The vessel awaits its keeper.";
        }
        if(!CLASS.equals(progress.primary))throw new IllegalArgumentException("Bind Lich as your primary calling first.");
        if(!p.isAlive()||p.isSpectator())throw new IllegalArgumentException("Return to your body to use the Ossuary.");
        Soul soul=soul(p);
        LichState saved=soul.saved;
        switch(operation){
            case "arrange" -> {
                if(index<0||index>=saved.plinths.length)throw new IllegalArgumentException("Choose a plinth in the Ossuary.");
                if(index==2)return "";
                boolean released=soul.circuit!=null;
                soul.circuit=null;
                int previous=saved.plinths[2];
                saved.plinths[2]=saved.plinths[index];
                saved.plinths[index]=previous;
                save(p,soul);
                return released?"Circuit released. The armillary is ready for the new object.":"";
            }
            case "display","retrieve" -> {
                requireVessel(p,saved);
                return shelf(p,soul,index,operation.equals("display"));
            }
            case "anchor" -> {
                var hit=p.pick(6,1,false);
                if(!(hit instanceof net.minecraft.world.phys.BlockHitResult block)||hit.getType()!=HitResult.Type.BLOCK)
                    throw new IllegalArgumentException("Look at a soul lantern set on chiseled deepslate.");
                BlockPos pos=block.getBlockPos();
                if(p.level().getBlockState(pos).is(Blocks.SOUL_LANTERN))pos=pos.below();
                if(!vessel(p.serverLevel(),pos))throw new IllegalArgumentException("Set a soul lantern directly on chiseled deepslate.");
                if(saved.returnPending)throw new IllegalArgumentException("Finish your return before moving the vessel.");
                boolean first=saved.anchor==null;
                saved.anchor=new LichState.Anchor(dimension(p),pos.immutable());
                soul.circuit=null;
                if(first)saved.echoes[0]=Math.max(1,saved.echoes[0]);
                note(p,soul,"Phylactery bound","The tether was sealed at "+pos.getX()+", "+pos.getY()+", "+pos.getZ()+".");
                ring(p,Vec3.atCenterOf(pos).add(0,.6,0),1.3,18,dust(soul));
                sound(p,p.position(),LichSounds.BIND,1f,1f);
                return first?"Phylactery sealed. Its first Fierce echo is ready for an inscription.":"Phylactery moved.";
            }
            case "finish" -> {
                if(LichDesign.CATALOGUE.finishes().stream().noneMatch(f->f.id().equals(value)))
                    throw new IllegalArgumentException("Unknown vessel finish.");
                saved.finish=value;
                saved.save(p);
                sync(p,soul);
                return "Vessel finish saved.";
            }
            case "cancel" -> {
                soul.circuit=null;
                return "Circuit released.";
            }
            case "reserve" -> {
                requireVessel(p,saved);
                if(saved.reserve>=2||java.util.Arrays.stream(saved.echoes).anyMatch(count->count<1))
                    throw new IllegalArgumentException("A return needs one echo of each type. The vessel holds at most two returns.");
                for(int i=0;i<3;i++)saved.echoes[i]--;
                saved.reserve++;
                note(p,soul,"Return sealed","A prepared return will reform your body at this vessel.");
                return "One return sealed.";
            }
            case "path" -> {
                requireVessel(p,saved);
                if(!progress.archetype.isBlank()||LichDesign.CATALOGUE.paths().stream().noneMatch(path->path.id().equals(value)))
                    throw new IllegalArgumentException("Choose one valid Ascendancy.");
                var core=LichDesign.CATALOGUE.skills().stream().filter(art->art.path().isBlank()).toList();
                if(!core.stream().allMatch(art->progress.unlocked.contains(art.key()))
                        ||core.stream().filter(art->saved.modulations.containsKey(art.id())).count()<2)
                    throw new IllegalArgumentException("Inscribe the five core arts and two modulations first.");
                progress.archetype=value;
                progress.save(p);
                ProgressSync.send(p);
                note(p,soul,"Ascendancy",title(value)+" sworn at the phylactery.");
                return "Ascended as "+title(value)+".";
            }
            case "start","rank" -> {
                requireVessel(p,saved);
                var art=accessible(progress,value);
                boolean owned=progress.unlocked.contains(art.key());
                int modulation=saved.modulations.getOrDefault(value,0);
                if(operation.equals("rank")){
                    if(!owned||modulation==0||index<0||index>=6)throw new IllegalArgumentException("Inscribe a modulation before training its sockets.");
                    int[] ranks=saved.ranks.computeIfAbsent(value,key->new int[6]);
                    int cost=ranks[index]+1;
                    if(cost>4||saved.ink<cost||ranks[index]==0&&java.util.Arrays.stream(ranks).filter(rank->rank>0).count()>=2)
                        throw new IllegalArgumentException("Train at most two tertiary families. Each rank costs its rank in grave ink.");
                    saved.ink-=cost;
                    ranks[index]++;
                    saved.save(p);
                    return art.tertiaries().get(index).title()+" reached rank "+ranks[index]+".";
                }
                if(soul.circuit!=null)throw new IllegalArgumentException("Complete or release the open circuit first.");
                if(index<0||index>3||index==0&&owned||index>0&&(!owned||modulation>0))
                    throw new IllegalArgumentException("Inscribe the base art, then choose one modulation.");
                int position=LichDesign.CATALOGUE.skills().indexOf(art);
                int echo=Math.floorMod(position+index,3);
                int cost=index==0?1:2;
                if(saved.echoes[echo]<cost)throw new IllegalArgumentException("Requires "+cost+" "+LichState.ECHOES[echo]+" echoes.");
                long seed=p.getUUID().getLeastSignificantBits()^((long)value.hashCode()<<21)^(index*51L)^++soul.circuitNumber;
                soul.circuit=new SoulCircuit(value,index,echo,cost,seed);
                return "Turn the armillary rings until every seal is aligned.";
            }
            case "turn" -> {
                requireVessel(p,saved);
                SoulCircuit circuit=requireCircuit(soul);
                int steps=switch(value){
                    case "cw" -> 1;
                    case "ccw" -> -1;
                    default -> {
                        if(!value.matches("-?[1-7]"))throw new IllegalArgumentException("Turn between one and seven notches.");
                        yield Integer.parseInt(value);
                    }
                };
                circuit.turn(index,steps);
                return circuit.aligned()?"All three seals aligned. Touch the phylactery crystal to inscribe.":"Ring turned.";
            }
            case "seal" -> {
                requireVessel(p,saved);
                SoulCircuit circuit=requireCircuit(soul);
                var art=accessible(progress,circuit.skill);
                boolean owned=progress.unlocked.contains(art.key());
                if(!circuit.aligned()||saved.echoes[circuit.echo]<circuit.cost)
                    throw new IllegalArgumentException("Align all three rings and keep the required echoes available.");
                if(circuit.choice==0&&owned||circuit.choice>0&&(!owned||saved.modulations.containsKey(art.id())))
                    throw new IllegalArgumentException("This inscription is already settled.");
                if(circuit.choice==0)progress.unlocked.add(art.key());
                else saved.modulations.put(art.id(),circuit.choice);
                saved.echoes[circuit.echo]-=circuit.cost;
                saved.inscriptions++;
                saved.ink=Math.min(500,saved.ink+(circuit.choice==0?2:4));
                soul.circuit=null;
                progress.save(p);
                String name=circuit.choice==0?art.title():art.modulations().get(circuit.choice-1).title();
                note(p,soul,"Inscription",name+" was bound into the armillary.");
                ProgressSync.send(p);
                ring(p,p.position(),1.5,22,dust(soul));
                sound(p,p.position(),LichSounds.BIND,.92f,1.18f);
                return name+" inscribed.";
            }
            default -> throw new IllegalArgumentException("Unknown Ossuary action.");
        }
    }

    private static LichDesign.Skill accessible(Progress progress,String id){
        var art=LichDesign.skill(id);
        if(art==null||!art.path().isBlank()&&!art.path().equals(progress.archetype))
            throw new IllegalArgumentException("That art belongs to another Ascendancy.");
        return art;
    }
    private static SoulCircuit requireCircuit(Soul soul){
        if(soul.circuit==null)throw new IllegalArgumentException("Open an inscription circuit first.");
        return soul.circuit;
    }
    private static void requireVessel(ServerPlayer p,LichState saved){
        if(!near(p,saved,8))throw new IllegalArgumentException("Stand within eight blocks of your intact phylactery.");
    }

    private static Artifact artifact(ItemStack stack){
        String effect=stack.is(Items.ECHO_SHARD)?"Recover one extra grave ink per captured echo.":
                stack.is(Items.HEART_OF_THE_SEA)?"Recover one extra coherence per pulse near the vessel.":
                stack.is(Items.RECOVERY_COMPASS)?"Reform with 75% health after a sealed return.":null;
        return effect==null?null:new Artifact(stack.getHoverName().getString(),effect);
    }

    private static boolean displays(LichState saved,net.minecraft.world.item.Item item){
        return java.util.Arrays.stream(saved.relics).anyMatch(stack->stack.is(item));
    }

    public static boolean interactWithShelf(ServerPlayer p,BlockPos clicked){
        Soul soul=SOULS.get(p.getUUID());
        if(soul==null||!near(p,soul.saved,8))return false;
        BlockPos anchor=soul.saved.anchor.pos();
        if(!clicked.equals(anchor)&&!clicked.equals(anchor.above()))return false;
        ItemStack held=p.getMainHandItem();
        boolean deposit=artifact(held)!=null;
        if(!deposit&&(!p.isShiftKeyDown()||!held.isEmpty()))return false;
        int slot=0;
        if(deposit&& !soul.saved.relics[0].isEmpty()||!deposit&&!soul.saved.relics[1].isEmpty())slot=1;
        try{
            hint(p,shelf(p,soul,slot,deposit));
            sound(p,Vec3.atCenterOf(anchor),LichSounds.BIND,.55f,deposit?1.12f:.86f);
        }catch(IllegalArgumentException error){hint(p,error.getMessage());}
        return true;
    }

    private static String shelf(ServerPlayer p,Soul soul,int slot,boolean display){
        var relics=soul.saved.relics;
        if(slot<0||slot>=relics.length)throw new IllegalArgumentException("Choose a shelf alcove.");
        if(display){
            if(!relics[slot].isEmpty())throw new IllegalArgumentException("Retrieve the current artifact first.");
            ItemStack held=p.getMainHandItem();
            if(artifact(held)==null)throw new IllegalArgumentException("Hold an Echo Shard, Heart of the Sea, or Recovery Compass.");
            if(displays(soul.saved,held.getItem()))throw new IllegalArgumentException("That artifact is already displayed.");
            relics[slot]=held.copyWithCount(1);
            held.shrink(1);
            String name=relics[slot].getHoverName().getString();
            note(p,soul,"Artifact displayed",name+" was placed in an Ossuary alcove.");
            return name+" displayed.";
        }
        ItemStack stored=relics[slot];
        if(stored.isEmpty())throw new IllegalArgumentException("That alcove is empty.");
        ItemStack returned=stored.copy();
        if(!p.getInventory().add(returned))throw new IllegalArgumentException("Make room in your inventory first.");
        relics[slot]=ItemStack.EMPTY;
        save(p,soul);
        return stored.getHoverName().getString()+" retrieved.";
    }

    public static void death(ServerPlayer p){
        if(!CLASS.equals(Progress.load(p).primary))return;
        Soul soul=soul(p);
        LichState saved=soul.saved;
        soul.debt=0;
        if(saved.reserve>0&&saved.anchor!=null&&!saved.returnPending){
            saved.reserve--;
            saved.returnPending=true;
        }
        save(p,soul);
    }

    public static void respawn(ServerPlayer p){
        clear(p);
        if(!CLASS.equals(Progress.load(p).primary))return;
        Soul soul=soul(p);
        LichState saved=soul.saved;
        if(!saved.returnPending)return;
        saved.returnPending=false;
        var anchor=saved.anchor;
        ServerLevel level=anchor==null?null:anchorLevel(p,anchor);
        if(level!=null){
            level.getChunkAt(anchor.pos());
            Vec3 arrival=vessel(level,anchor.pos())?arrival(level,p,anchor.pos()):null;
            if(arrival!=null){
                saved.returns++;
                saved.fracturedUntil=worldTime(p)+500;
                saved.save(p);
                p.teleportTo(level,arrival.x,arrival.y,arrival.z,p.getYRot(),p.getXRot());
                float health=displays(saved,Items.RECOVERY_COMPASS)?.75f:.55f;
                p.setHealth(Math.min(p.getMaxHealth(),Math.max(2,p.getMaxHealth()*health)));
                ring(p,p.position(),1.8,26,dust(soul));
                sound(p,p.position(),LichSounds.RETURN,.95f,.82f);
                note(p,soul,"Reformation","The vessel rebuilt your body. The tether will stabilize shortly.");
                return;
            }
        }
        note(p,soul,"Broken return","The sealed echo was spent. The vessel was broken or had no clear footing.");
    }

    private static Vec3 arrival(ServerLevel level,ServerPlayer p,BlockPos anchor){
        for(int distance=1;distance<=2;distance++){
            for(var dir:net.minecraft.core.Direction.Plane.HORIZONTAL){
                for(int dy:new int[]{0,1,-1}){
                    BlockPos point=anchor.relative(dir,distance).above(dy);
                    Vec3 at=Vec3.atBottomCenterOf(point);
                    if(safe(level,p,at))return at;
                }
            }
        }
        return null;
    }

    public static void copy(net.minecraft.world.entity.player.Player old,net.minecraft.world.entity.player.Player next){
        if(old.getPersistentData().contains(LichState.KEY))
            next.getPersistentData().put(LichState.KEY,old.getPersistentData().getCompound(LichState.KEY).copy());
    }
    public static void clear(ServerPlayer p){SOULS.remove(p.getUUID());}
    public static void reset(ServerPlayer p){clear(p);p.getPersistentData().remove(LichState.KEY);}

    public static void fallen(ServerPlayer p,LivingEntity victim){
        Soul soul=SOULS.get(p.getUUID());
        if(soul==null||soul.saved.anchor==null||victim.level()!=p.level()||p.distanceToSqr(victim)>34*34)return;
        long now=time(p);
        boolean enemy=hostile(p,victim);
        if(!enemy&&(!(victim instanceof Animal)||victim instanceof TamableAnimal pet&&pet.isTame()))return;
        int kind=victim.getType().is(EntityTypeTags.UNDEAD)?2:enemy?0:1;
        if(now>=soul.lastEcho+65){
            soul.lastEcho=now;
            if(soul.loose.size()>=4)soul.loose.removeFirst();
            soul.loose.add(new Echo(victim.position(),kind,victim.getName().getString(),now+300));
        }
        Effect verdict=soul.effects.get("epitaph");
        if(verdict!=null&&verdict.until()>now&&victim.getUUID().equals(verdict.target())
                &&soul.saved.modulations.getOrDefault("epitaph",0)==3){
            soul.effects.remove("epitaph");
            pulse(p,soul,victim.position(),3+soul.saved.rank("epitaph",5)*.5,2.5+soul.saved.rank("epitaph",2)*.5);
        }
    }

    private static boolean harvest(ServerPlayer p,Soul soul,Echo echo){
        int kind=echo.kind();
        if(soul.saved.echoes[kind]>=LichState.CAPACITY)return false;
        soul.loose.remove(echo);
        soul.saved.echoes[kind]++;
        int ink=displays(soul.saved,Items.ECHO_SHARD)?2:1;
        soul.saved.ink=Math.min(500,soul.saved.ink+ink);
        soul.coherence=Math.min(MAX_COHERENCE,soul.coherence+13);
        soul.lastHarvest=time(p);
        note(p,soul,LichState.ECHOES[kind]+" echo",echo.creature()+" was bound to the vessel.");
        ring(p,echo.point(),.9,12,dust(soul));
        line(p,echo.point().add(0,.6,0),p.getEyePosition(),dust(soul),12);
        sound(p,echo.point(),LichSounds.ECHO,.74f,.84f+.17f*kind);
        hint(p,LichState.ECHOES[kind]+" echo recovered · +"+ink+" grave ink");
        return true;
    }

    public static void tick(ServerPlayer p){
        Soul soul=SOULS.get(p.getUUID());
        if(soul==null){
            if(p.tickCount%20!=0||!CLASS.equals(Progress.load(p).primary))return;
            soul=soul(p);
        }
        if(!p.isAlive())return;
        if(p.tickCount%100==0&&!CLASS.equals(Progress.load(p).primary)){clear(p);return;}
        long now=time(p);
        if(p.tickCount%5==0){
            soul.loose.removeIf(echo->echo.expires()<now);
            for(Echo echo:List.copyOf(soul.loose)){
                if(p.isShiftKeyDown()&&p.onGround()&&p.distanceToSqr(echo.point())<5.8&&now-soul.lastHarvest>=15){
                    if(harvest(p,soul,echo))break;
                }
                if(p.tickCount%10==0){
                    Vec3 at=echo.point().add(0,.55+Math.sin(now*.13)*.14,0);
                    dot(p,at,echoDust(echo.kind()));
                    dot(p,at.add(.2,0,.1),echoDust(echo.kind()));
                }
            }
            if(soul.debt>0){
                if(worldTime(p)>=soul.due){
                    float debt=soul.debt;
                    soul.debt=0;
                    if(p.hurt(p.damageSources().magic(),debt)){
                        sound(p,p.position(),LichSounds.RETURN,.48f,.55f);
                        hint(p,"The surety came due.");
                    }else soul.debt=debt;
                }else if(near(p,soul.saved,5+soul.saved.rank("exchange",0)*2)){
                    settle(p,soul);
                }
            }
            if(near(p,soul.saved,20)&&p.tickCount%10==0){
                int gain=soul.saved.fracturedUntil>worldTime(p)?1:3;
                if(displays(soul.saved,Items.HEART_OF_THE_SEA))gain++;
                soul.coherence=Math.min(MAX_COHERENCE,soul.coherence+gain);
            }
        }
        tickEffects(p,soul,now);
        if(p.tickCount%20==0){
            if(soul.saved.anchor!=null){
                Vec3 at=p.position().add(0,1.45,0);
                double spin=now*.10;
                dot(p,at.add(Math.cos(spin)*.48,.5,Math.sin(spin)*.48),dust(soul));
                dot(p,at.add(-Math.cos(spin)*.48,.45,-Math.sin(spin)*.48),dust(soul));
            }
            if(near(p,soul.saved,8)){
                Vec3 at=Vec3.atCenterOf(soul.saved.anchor.pos()).add(0,1,0);
                dot(p,at,dust(soul));
            }
            save(p,soul);
            sync(p,soul);
        }
    }

    public static String cast(ServerPlayer p,String key){
        String id=key.startsWith("lich_")?key.substring(5):key;
        Progress progress=Progress.load(p);
        var art=LichDesign.skill(id);
        if(!CLASS.equals(progress.primary)||art==null||!progress.unlocked.contains(art.key())
                ||!art.path().isEmpty()&&!progress.archetype.equals(art.path()))return "Inscribe that art at your vessel first.";
        if(!p.isAlive()||p.isSpectator()||p.isPassenger())return "Find your footing before casting.";
        Soul soul=soul(p);
        if(soul.saved.anchor==null)return "Seal a phylactery first.";
        long now=time(p);
        var previous=soul.effects.get(id);
        boolean recast=previous!=null&&previous.until()>now
                &&List.of("ossuary","unmoor","relay","salvo","threshold","vacate").contains(id);
        int mode=soul.saved.modulations.getOrDefault(id,0);
        int surcharge=id.equals("junction")&&mode==1||id.equals("threshold")&&mode==2?4:0;
        int cost=recast?4+surcharge:Math.max(3,baseCost(id)+surcharge-soul.saved.rank(id,3));
        if(!recast&&soul.cooldowns.getOrDefault(id,0L)>now)return "The inscription is still cooling.";
        if(soul.coherence<cost)return "Recover coherence at the vessel or collect an echo.";
        if(soul.saved.fracturedUntil>worldTime(p)&&!near(p,soul.saved,20)&&!id.equals("unmoor"))
            return "The vessel is fractured. Stabilize near the phylactery before casting this art.";
        String result=perform(p,soul,id,mode,now,recast?previous:null);
        if(result.startsWith("!"))return result.substring(1);
        soul.coherence=Math.max(0,soul.coherence-cost);
        soul.cooldowns.put(id,now+Math.max(16,54-7*soul.saved.rank(id,4)));
        save(p,soul);
        sync(p,soul);
        return result;
    }

    private static int baseCost(String art){
        return switch(art){
            case "epitaph","seal","unmoor" -> 10;
            case "ossuary","exchange","relay","salvo","hinge","appeal","vacate","suspend" -> 14;
            case "bond" -> 24;
            default -> 16;
        };
    }

    private static String perform(ServerPlayer p,Soul soul,String id,int mod,long now,Effect prev){
        int reach=soul.saved.rank(id,0);
        int hold=soul.saved.rank(id,1);
        int force=soul.saved.rank(id,2);
        int detail=soul.saved.rank(id,5);
        Vec3 at=p.position(), aim=heading(p);
        DustParticleOptions dust=dust(soul);
        switch(id){
            case "ossuary" -> {
                Vec3 point=mod==1?at:floor(p,13+2*reach);
                if(point==null)return "!Aim at clear ground for your servitor.";
                set(soul,id,point,aim,null,now,210+hold*32);
                ring(p,point,1,14,dust);
                sound(p,point,LichSounds.BONE,.81f,mod==1?.72f:1.06f);
                return mod==3?"Pallbearer searching for an echo.":mod==1?"Carapace bound to your shoulder.":"Ossuary established. Recast to move the servitor.";
            }
            case "epitaph","appeal","witness","stay" -> {
                LivingEntity target=aimed(p,12+2*reach);
                if(target==null)return "!Aim at a visible hostile creature.";
                set(soul,id,at,aim,target.getUUID(),now,150+hold*22-(id.equals("appeal")&&mod==3?40:0));
                line(p,p.getEyePosition(),target.getEyePosition(),dust,16);
                sound(p,target.position(),LichSounds.INK,.76f,id.equals("witness")?.83f:1f);
                return switch(id){
                    case "epitaph" -> switch(mod){
                        case 1 -> "Repeat an attack type after a short pause.";
                        case 2 -> "Let the marked enemy hit you, then answer.";
                        case 3 -> "Kill the marked enemy to release its last word.";
                        default -> "Open with a melee hit, finish with a projectile.";
                    };
                    case "appeal" -> "Break line of sight before returning to strike.";
                    case "witness" -> "Strike another enemy near your witness.";
                    default -> "Hold the creature's attention without attacking it.";
                };
            }
            case "seal","hinge","colonnade" -> {
                Vec3 point=floor(p,10+2*reach);
                if(point==null)return "!Aim at a clear floor.";
                set(soul,id,point,aim,null,now,165+hold*25);
                if(id.equals("colonnade")){
                    Vec3 side=new Vec3(-aim.z,0,aim.x).scale(mod==3?1.0:1.7);
                    line(p,point.add(side),point.add(side).add(aim.scale(7+detail)),dust,20);
                    line(p,point.subtract(side),point.subtract(side).add(aim.scale(7+detail)),dust,20);
                }else ring(p,point,id.equals("seal")?2.1:1.6,22,dust);
                sound(p,point,LichSounds.SEAL,.85f,mod==3?.77f:1f);
                return title(id)+" inscribed on the floor.";
            }
            case "exchange" -> {
                if(soul.debt>0)return "!Settle your current debt first.";
                set(soul,id,at,aim,null,now,145+hold*25);
                ring(p,at,1.1,12,dust);
                sound(p,at,LichSounds.SEAL,.65f,1.22f);
                return "Surety open. Your next hostile hit can become a debt.";
            }
            case "unmoor" -> {
                if(prev!=null){
                    if(!blink(p,soul,prev.point(),14+2*reach,force))return "!The tether is obstructed or out of reach.";
                    soul.effects.remove(id);
                    return "Returned along the tether.";
                }
                Vec3 destination=mod==1?floor(p,6+detail+reach):mod==2?nearAlly(p,9+detail+reach,true):null;
                if(mod==1||mod==2){
                    if(destination==null||!blink(p,soul,destination,10+detail+reach,force))
                        return "!Aim at clear footing or a nearby ally.";
                }
                set(soul,id,at,aim,null,now,160+hold*30);
                ring(p,at,1,14,dust);
                return mod==3?"Last Exit tether set.":"Tether set. Recast to return.";
            }
            case "relay" -> {
                Vec3 point=floor(p,10+reach*2);
                if(point==null)return "!Aim at a clear relay surface.";
                if(prev==null){
                    set(soul,id,point,Vec3.ZERO,null,now,200+hold*30);
                    ring(p,point,.65,10,dust);
                    return "First relay set. Cast on another point.";
                }
                if(!prev.vector().equals(Vec3.ZERO))return "!The current relay is already connected.";
                if(prev.point().distanceToSqr(point)<9||prev.point().distanceToSqr(point)>Math.pow(17+detail,2)
                        ||!clearPath(p,prev.point().add(0,.6,0),point.add(0,.6,0)))return "!Set a clear second point three or more blocks from the first.";
                set(soul,id,prev.point(),point,null,now,230+hold*30);
                line(p,prev.point(),point,dust,20);
                sound(p,point,LichSounds.BONE,.82f,1.14f);
                return "Relay linked. Its next crossing triggers a pulse.";
            }
            case "salvo" -> {
                if(prev==null){
                    set(soul,id,at,aim,null,now,100+hold*16);
                    ring(p,at,.7,10,dust);
                    return "Salvo forming. Hold your ground and recast when the teeth rise.";
                }
                int minimum=mod==3?32:18;
                if(now-prev.began()<minimum||p.distanceToSqr(prev.point())>2.4)return "!Hold the assembly position until the shards rise.";
                double radius=9+reach+detail*.4+(mod==1?4:0);
                double cone=mod==2?.65:mod==1?.92:.8;
                soul.effects.remove(id);
                int hits=0;
                for(Mob mob:targets(p,at,radius)){
                    Vec3 vector=flat(mob.position().subtract(at)).normalize();
                    if(aim.dot(vector)<cone||!p.hasLineOfSight(mob))continue;
                    damage(p,mob,(float)((mod==3?6:mod==2?3:4)+force*.7));
                    line(p,p.getEyePosition(),mob.getEyePosition(),dust,14);
                    if(++hits>=3+detail/2)break;
                }
                sound(p,at,LichSounds.BONE,.91f,.68f);
                return "Ivory Salvo struck "+hits+" hostiles.";
            }
            case "escort" -> {
                set(soul,id,at,aim,null,now,140+hold*23);
                sound(p,at,LichSounds.BONE,.63f,1.35f);
                return "Escort formed. Keep moving to hold the formation.";
            }
            case "junction" -> {
                if(!near(p,soul.saved,6+reach))return "!Stand near the vessel to tune it.";
                Vec3 point=Vec3.atCenterOf(soul.saved.anchor.pos());
                set(soul,id,point,aim,null,now,180+hold*25);
                ring(p,point,mod==1?4.4:3.1,26,dust);
                sound(p,point,LichSounds.BIND,.85f,.74f);
                return "The junction is carrying the vessel's wake.";
            }
            case "bond" -> {
                set(soul,id,at,aim,null,now,(mod==1?60:mod==2?170:110)+hold*8);
                sound(p,at,LichSounds.INK,.6f,.76f);
                return "Bond opened. Avoid hostile hits until settlement.";
            }
            case "redemption" -> {
                if(!near(p,soul.saved,10+reach*2)||soul.saved.echoes[0]<1)return "!Redemption needs a Fierce echo and the vessel's reach.";
                LivingEntity target=mod==2?ally(p,8+reach+detail,true):p;
                if(target==null)return "!Aim at an ally in sight.";
                soul.saved.echoes[0]--;
                soul.saved.save(p);
                if(mod==1){
                    var harmful=target.getActiveEffects().stream()
                            .filter(effect->effect.getEffect().value().getCategory()==net.minecraft.world.effect.MobEffectCategory.HARMFUL)
                            .max(Comparator.comparingInt(MobEffectInstance::getDuration));
                    if(harmful.isPresent())target.removeEffect(harmful.get().getEffect());
                    target.heal(1+force*.5f);
                }
                else if(mod==3)set(soul,id,at,aim,p.getUUID(),now,76+hold*12);
                else target.heal(4+force);
                ring(p,target.position(),1.3,15,dust);
                sound(p,target.position(),LichSounds.BIND,.72f,1.36f);
                return "Redemption drawn from the vessel.";
            }
            case "foreclose" -> {
                if(soul.debt<=0)return "!Open a Grave Exchange debt first.";
                Vec3 center=mod==2?floor(p,8+reach*2):at;
                if(center==null)return "!Aim at a visible surface for the lien.";
                float debt=soul.debt;
                soul.debt=0;
                if(mod==3)p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE,35+hold*13+(int)(debt*7),0));
                else{
                    int hits=pulse(p,soul,center,3.2+reach*.5+detail*.25,debt+force*.65);
                    if(mod==1&&hits>=2)soul.coherence=Math.min(MAX_COHERENCE,soul.coherence+12);
                }
                sound(p,center,LichSounds.SEAL,.96f,.68f);
                return "Grave Exchange debt discharged.";
            }
            case "threshold" -> {
                if(prev!=null&&prev.count()==1){
                    if(!blink(p,soul,prev.point(),18+reach*2,force))return "!The return line is obstructed.";
                    soul.effects.remove(id);
                    return "Switchback complete.";
                }
                if(prev==null){
                    set(soul,id,at,aim,null,now,105+hold*20);
                    ring(p,at,.8,14,dust);
                    return "Crossing set. Crouch and cast at the far landing.";
                }
                if(!p.isShiftKeyDown()||p.distanceToSqr(prev.point())>9)return "!Crouch within three blocks of departure.";
                int limit=9+reach+detail+(mod==2?6:0);
                Vec3 point=floor(p,limit);
                if(point==null||!blink(p,soul,point,limit+1,mod==3?4:force))return "!Find an open landing.";
                if(mod==1)soul.effects.put(id,prev.count(1));
                else soul.effects.remove(id);
                if(mod==3)p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING,45+hold*12,0));
                return "Threshold crossed.";
            }
            case "suspend" -> {
                if(p.onGround()||p.getDeltaMovement().y>=-.06)return "!Cast while descending.";
                set(soul,id,at,aim,null,now,25+hold*8);
                if(mod==3)pulse(p,soul,at,2+reach*.3,0);
                sound(p,at,LichSounds.RETURN,.56f,1.22f);
                return "Descent suspended.";
            }
            case "vacate" -> {
                if(prev!=null){
                    if(!blink(p,soul,prev.point(),11+reach,force))return "!Your exit is obstructed.";
                    soul.effects.remove(id);
                    if(mod==2)pulse(p,soul,at,2.5+detail*.4,0);
                    return "Exit taken.";
                }
                Vec3 direction=mod==1?new Vec3(-aim.z,0,aim.x):aim.scale(-1);
                Vec3 point=nearSurface(p,at.add(direction.scale(4+reach+detail*.4)));
                if(point==null)return "!Find clear footing along your exit line.";
                set(soul,id,point,aim,null,now,125+hold*19);
                ring(p,point,.8,14,dust);
                return mod==3?"Emergency exit set.":"Exit set. Recast to take it.";
            }
            default -> {return "!Unknown Lich art.";}
        }
    }

    public static float incoming(ServerPlayer p,Entity source,float amount){
        Soul soul=SOULS.get(p.getUUID());
        if(soul==null||!(source instanceof LivingEntity living)||!hostile(p,living)||amount<=0)return amount;
        long now=time(p);
        var epitaph=active(soul,"epitaph",now);
        if(epitaph!=null&&source.getUUID().equals(epitaph.target())&&mode(soul,"epitaph")==2)
            soul.effects.put("epitaph",epitaph.count(1));
        var bond=active(soul,"bond",now);
        if(bond!=null&&amount>soul.saved.rank("bond",0)*.55f){
            soul.effects.remove("bond");
            if(mode(soul,"bond")==3)soul.coherence=Math.min(MAX_COHERENCE,soul.coherence+12+soul.saved.rank("bond",5));
            hint(p,"Soul Bond broken.");
        }
        for(String art:List.of("unmoor","vacate")){
            var escape=active(soul,art,now);
            if(escape!=null&&mode(soul,art)==3){
                soul.effects.remove(art);
                if(blink(p,soul,escape.point(),14+soul.saved.rank(art,0)*2,soul.saved.rank(art,2)))break;
            }
        }
        var ward=active(soul,"exchange",now);
        if(ward!=null&&soul.debt==0){
            int mod=mode(soul,"exchange"), force=soul.saved.rank("exchange",2);
            float protectedDamage=Math.min(amount*(mod==1?.73f:mod==3?.36f:.52f),5+force+(mod==1?4:0));
            soul.debt=protectedDamage;
            soul.due=worldTime(p)+(mod==1?90:160)+soul.saved.rank("exchange",5)*25;
            soul.effects.remove("exchange");
            save(p,soul);
            ring(p,p.position(),1.15,14,dust(soul));
            sound(p,p.position(),LichSounds.SEAL,.71f,.92f);
            hint(p,"Debt held · "+Math.round(protectedDamage)+" damage");
            return amount-protectedDamage;
        }
        var guard=active(soul,"ossuary",now);
        if(guard!=null&&mode(soul,"ossuary")==1&&heading(p).dot(flat(source.position().subtract(p.position())).normalize())>.25){
            soul.effects.put("ossuary",new Effect(guard.art(),guard.point(),guard.vector(),guard.target(),guard.began(),
                    Math.max(now+1,guard.until()-22),guard.count()));
            return amount*(.81f-.035f*soul.saved.rank("ossuary",2));
        }
        var escort=active(soul,"escort",now);
        if(escort!=null&&escort.count()>0&&mode(soul,"escort")!=2
                &&(mode(soul,"escort")!=3||heading(p).dot(flat(source.position().subtract(p.position())).normalize())<0))
            return amount*(.88f-.025f*soul.saved.rank("escort",2));
        return amount;
    }

    public static float strike(ServerPlayer p,LivingEntity victim,Entity direct,float amount){
        Soul soul=SOULS.get(p.getUUID());
        if(soul==null||!hostile(p,victim)||amount<=0)return amount;
        long now=time(p);
        boolean ranged=direct instanceof Projectile;
        if(soul.debt>0&&mode(soul,"exchange")==2&&!ranged&&direct==p){
            soul.debt=Math.max(0,soul.debt-Math.max(1,amount*.46f));
            if(soul.debt==0)hint(p,"Surety settled in combat.");
            save(p,soul);
        }
        var stay=active(soul,"stay",now);
        if(stay!=null&&victim.getUUID().equals(stay.target()))soul.effects.remove("stay");
        if(direct!=p&&!ranged)return amount;
        var epitaph=active(soul,"epitaph",now);
        if(epitaph!=null&&victim.getUUID().equals(epitaph.target())){
            int mod=mode(soul,"epitaph"), attack=ranged?2:1;
            boolean release=mod==0&&epitaph.count()==1&&ranged
                    ||mod==1&&epitaph.count()==attack&&now-epitaph.began()>=8
                    ||mod==2&&epitaph.count()==1;
            if(release)return amount+verdict(p,soul,victim,"epitaph",3.5f);
            if(mod==0&&!ranged||mod==1&&epitaph.count()!=attack)
                soul.effects.put("epitaph",new Effect(epitaph.art(),epitaph.point(),epitaph.vector(),epitaph.target(),
                        now,epitaph.until()+soul.saved.rank("epitaph",5)*3,attack));
        }
        var appeal=active(soul,"appeal",now);
        if(appeal!=null&&victim.getUUID().equals(appeal.target())){
            int mod=mode(soul,"appeal");
            if(appeal.count()>=(mod==1?3:1)&&(mod==2?ranged:!ranged))
                return amount+verdict(p,soul,victim,"appeal",mod==3?5.5f:3.3f);
        }
        var witness=active(soul,"witness",now);
        if(witness!=null&&!victim.getUUID().equals(witness.target())&&p.serverLevel().getEntity(witness.target()) instanceof LivingEntity judge){
            int mod=mode(soul,"witness");
            double reach=(mod==1?3:mod==3?8:5)+soul.saved.rank("witness",5)*.65;
            if(hostile(p,judge)&&judge.distanceToSqr(victim)<reach*reach&&p.hasLineOfSight(judge)){
                if(mod!=2||witness.count()>0){
                    float extra=verdict(p,soul,judge,"witness",mod==1?5:3);
                    damage(p,judge,extra);
                }else soul.effects.put("witness",witness.count(1));
            }
        }
        return amount;
    }

    private static float verdict(ServerPlayer p,Soul soul,LivingEntity target,String art,float base){
        soul.effects.remove(art);
        Vec3 at=target.position().add(0,target.getBbHeight()*.55,0);
        Vec3 side=new Vec3(-heading(p).z,0,heading(p).x).scale(.55);
        line(p,at.add(side).add(0,.5,0),at.subtract(side).add(0,-.5,0),dust(soul),12);
        line(p,at.subtract(side).add(0,.5,0),at.add(side).add(0,-.5,0),dust(soul),12);
        sound(p,at,LichSounds.INK,.84f,1.42f);
        return base+soul.saved.rank(art,2)*.7f;
    }

    private static void tickEffects(ServerPlayer p,Soul soul,long now){
        for(Effect effect:List.copyOf(soul.effects.values())){
            String art=effect.art();
            if(soul.effects.get(art)!=effect)continue;
            int mod=mode(soul,art), reach=soul.saved.rank(art,0), force=soul.saved.rank(art,2), fine=soul.saved.rank(art,5);
            if(now>=effect.until()){
                soul.effects.remove(art);
                if(art.equals("bond")){
                    soul.coherence=Math.min(MAX_COHERENCE,soul.coherence+(mod==1?31:mod==2?49:38)+force*2+fine);
                    sound(p,p.position(),LichSounds.ECHO,.65f,1.25f);
                    hint(p,"Soul Bond settled.");
                }
                continue;
            }
            Vec3 point=effect.point();
            switch(art){
                case "ossuary" -> {
                    Vec3 body=mod==1?p.position().add(heading(p).scale(-.48)).add(0,1.35,0):point.add(0,1,0);
                    if(now%5==0)drawServitor(p,soul,body,now);
                    if(mod==1||now%18!=0)break;
                    if(mod==3){
                        var echo=soul.loose.stream().filter(e->e.point().distanceToSqr(point)<Math.pow(5+fine,2)
                                &&clearPath(p,body,e.point().add(0,.4,0))).findFirst().orElse(null);
                        if(echo!=null)harvest(p,soul,echo);
                        break;
                    }
                    var foes=targets(p,point,5+fine*.75).stream().filter(m->clearPath(p,body,m.getEyePosition())).limit(mod==2?2:1).toList();
                    Vec3 last=body;
                    for(Mob foe:foes){
                        if(last!=body&&!clearPath(p,last,foe.getEyePosition()))continue;
                        damage(p,foe,(float)(2+force*.5));
                        line(p,last,foe.getEyePosition(),dust(soul),12);
                        last=foe.getEyePosition();
                    }
                    if(!foes.isEmpty())sound(p,point,LichSounds.BONE,.4f,1.34f);
                }
                case "seal","hinge","colonnade" -> {
                    if(now%8!=0)break;
                    if(art.equals("colonnade")){
                        Vec3 aim=effect.vector(), side=new Vec3(-aim.z,0,aim.x);
                        for(Mob foe:targets(p,point,8+fine)){
                            Vec3 delta=flat(foe.position().subtract(point));
                            if(delta.dot(aim)<0||delta.dot(aim)>7+fine||Math.abs(delta.dot(side))>(mod==3?.8:1.65))continue;
                            shove(foe,aim.scale((mod==2?-1:1)*(.24+force*.036+(mod==3?.1:0))),.03);
                            dot(p,foe.position().add(0,.12,0),dust(soul));
                        }
                        break;
                    }
                    double radius=(art.equals("hinge")?1.6:mod==3?1.45:2.15)+fine*.28;
                    if(now%16==0)ring(p,point,radius,13,dust(soul));
                    for(Mob foe:targets(p,point,radius)){
                        if(!foe.onGround()||!clearPath(p,point.add(0,.55,0),foe.getEyePosition()))continue;
                        Vec3 radial=flat(foe.position().subtract(point)).normalize();
                        Vec3 direction=art.equals("hinge")?switch(mod){
                            case 1 -> radial.scale(-1);
                            case 2 -> radial;
                            default -> new Vec3(-effect.vector().z,0,effect.vector().x);
                        }:switch(mod){
                            case 1 -> radial;
                            case 2 -> new Vec3(-radial.z,0,radial.x);
                            default -> Vec3.ZERO;
                        };
                        if(art.equals("hinge")&&mod==3||direction.equals(Vec3.ZERO)){
                            if(mod!=3||art.equals("hinge")||flat(foe.getDeltaMovement()).length()>.075)
                                slow(foe,32+force*6,mod==3?2:0);
                        }else shove(foe,direction.scale(.27+force*.045),.05);
                    }
                }
                case "epitaph","appeal","witness","stay" -> {
                    if(now%5!=0||!(p.serverLevel().getEntity(effect.target()) instanceof Mob marked)||!hostile(p,marked))break;
                    if(now%10==0)dot(p,marked.position().add(0,marked.getBbHeight()+.28,0),dust(soul));
                    if(art.equals("appeal")){
                        boolean hidden=!p.hasLineOfSight(marked);
                        if(effect.count()<3&&hidden==(effect.count()%2==0))
                            soul.effects.put(art,new Effect(art,effect.point(),effect.vector(),effect.target(),
                                    effect.began(),effect.until()+fine*4,effect.count()+1));
                    }else if(art.equals("stay")&&marked.getTarget()==p){
                        int threshold=mod==3?9:mod==1&&p.isShiftKeyDown()?3:5;
                        if(effect.count()>=threshold){
                            soul.effects.remove(art);
                            slow(marked,35+force*7+fine*4,mod==3?3:2);
                            if(mod==2)shove(marked,flat(p.position().subtract(marked.position())).normalize().scale(.42),.02);
                            sound(p,marked.position(),LichSounds.INK,.67f,.64f);
                        }else soul.effects.put(art,effect.count(effect.count()+1));
                    }
                }
                case "relay" -> {
                    if(now%8!=0||effect.vector().equals(Vec3.ZERO))break;
                    Vec3 other=effect.vector();
                    double width=mod==1?.46:.85+fine*.08;
                    Vec3 center=point.lerp(other,.5);
                    for(Mob foe:targets(p,center,point.distanceTo(other)*.5+1.75)){
                        if(foe.position().distanceToSqr(point)<1.6&&mod==2||foe.position().distanceToSqr(other)<1.6&&mod==2
                                ||segmentDistance(foe.position(),point,other)<width*width){
                            if(mod==3&&effect.count()==0){soul.effects.put(art,effect.count(1));break;}
                            soul.effects.remove(art);
                            line(p,point.add(0,.24,0),other.add(0,.24,0),dust(soul),27);
                            pulse(p,soul,foe.position(),1.7+fine*.25,(mod==1||mod==3?5:3)+force*.7);
                            sound(p,point,LichSounds.BONE,.77f,.72f);
                            break;
                        }
                    }
                }
                case "salvo" -> {
                    if(now%6==0){
                        double angle=now*.33;
                        dot(p,point.add(Math.cos(angle)*.72,Math.min(1.6,.15+(now-effect.began())*.065),Math.sin(angle)*.72),dust(soul));
                    }
                }
                case "escort" -> {
                    if(now%5!=0)break;
                    boolean moving=flat(p.position().subtract(point)).lengthSqr()>.16;
                    if(mod==1&&p.isSprinting())moving=true;
                    int momentum=moving?Math.min(6,effect.count()+1):Math.max(0,effect.count()-1);
                    soul.effects.put(art,new Effect(art,p.position(),heading(p),null,effect.began(),effect.until(),momentum));
                    ServerPlayer companion=mod==2&&p.isShiftKeyDown()?ally(p,7+reach+fine*.5,false):p;
                    if(companion==null||momentum==0)break;
                    Vec3 side=new Vec3(-heading(p).z,0,heading(p).x);
                    drawServitor(p,soul,companion.position().add(side.scale(.8)).add(0,.9,0),now);
                    if(companion!=p&&now%10==0)
                        companion.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE,24+fine*4,0,false,false));
                }
                case "junction" -> {
                    if(now%15!=0||!near(p,soul.saved,8+reach))break;
                    double radius=(mod==1?10:6)+reach*.7+fine*.35;
                    ring(p,point.add(0,.3,0),radius*.52,17,dust(soul));
                    for(ServerPlayer ally:p.serverLevel().players()){
                        if(ally==p||ally.distanceToSqr(point)>radius*radius||!friendly(p,ally))continue;
                        if(mod==2)ally.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
                        Soul other=SOULS.get(ally.getUUID());
                        if(other!=null)other.coherence=Math.min(MAX_COHERENCE,other.coherence+2+force);
                        else ally.addEffect(new MobEffectInstance(MobEffects.REGENERATION,42+force*8,0,false,false));
                    }
                    if(mod==3)for(Mob foe:targets(p,point,radius))slow(foe,25+force*5,0);
                }
                case "redemption" -> {
                    if(!near(p,soul.saved,10+reach*2))soul.effects.remove(art);
                    else if(now%20==0){p.heal(.9f+force*.35f+fine*.10f);dot(p,p.position().add(0,.8,0),dust(soul));}
                }
                case "suspend" -> {
                    if(mod==2&&p.isShiftKeyDown()||p.onGround()){soul.effects.remove(art);break;}
                    if(now%3==0){
                        Vec3 motion=p.getDeltaMovement();
                        Vec3 drift=mod==1?heading(p).scale(.09+fine*.015):Vec3.ZERO;
                        velocity(p,new Vec3(motion.x*.74,Math.max(-.026+reach*.005,motion.y),motion.z*.74).add(drift));
                        p.fallDistance=Math.max(0,p.fallDistance-.36f-force*.15f);
                        dot(p,p.position().add(0,.08,0),dust(soul));
                    }
                }
                case "unmoor","vacate","threshold" -> {
                    if(now%16==0&&p.distanceToSqr(point)<38*38)ring(p,point,.78,10,dust(soul));
                }
                default -> { }
            }
        }
    }

    private static int mode(Soul soul,String art){return soul.saved.modulations.getOrDefault(art,0);}
    private static Soul soul(ServerPlayer p){return SOULS.computeIfAbsent(p.getUUID(),ignored->new Soul(p));}
    private static long time(ServerPlayer p){return p.getServer().getTickCount();}
    private static long worldTime(ServerPlayer p){return p.getServer().overworld().getGameTime();}
    private static String dimension(ServerPlayer p){return p.level().dimension().location().toString();}
    private static String title(String id){
        var art=LichDesign.skill(id);
        return art==null?LichDesign.CATALOGUE.paths().stream().filter(path->path.id().equals(id))
                .map(LichDesign.Path::title).findFirst().orElse(id):art.title();
    }
    private static void note(ServerPlayer p,Soul soul,String title,String message){
        soul.saved.note(title,message);
        save(p,soul);
    }
    private static void save(ServerPlayer p,Soul soul){
        soul.saved.coherence=soul.coherence;
        soul.saved.debt=soul.debt;
        soul.saved.due=soul.due;
        soul.saved.save(p);
    }
    private static void settle(ServerPlayer p,Soul soul){
        soul.debt=0;
        if(mode(soul,"exchange")==3)soul.coherence=Math.min(MAX_COHERENCE,soul.coherence+15);
        save(p,soul);
        sound(p,p.position(),LichSounds.ECHO,.54f,1.32f);
        hint(p,"The phylactery settled your surety.");
    }
    private static void set(Soul soul,String art,Vec3 point,Vec3 vector,UUID target,long now,int duration){
        soul.effects.put(art,new Effect(art,point,vector,target,now,now+duration,0));
    }
    private static Effect active(Soul soul,String art,long now){
        Effect effect=soul.effects.get(art);
        return effect!=null&&effect.until()>now?effect:null;
    }
    private static ServerLevel anchorLevel(ServerPlayer p,LichState.Anchor anchor){
        ResourceLocation id=ResourceLocation.tryParse(anchor.dimension());
        return id==null?null:p.getServer().getLevel(ResourceKey.create(Registries.DIMENSION,id));
    }
    private static boolean vessel(ServerLevel level,BlockPos at){
        return level.hasChunkAt(at)&&level.getBlockState(at).is(Blocks.CHISELED_DEEPSLATE)
                &&level.getBlockState(at.above()).is(Blocks.SOUL_LANTERN);
    }
    private static boolean valid(ServerPlayer p,LichState state){
        var anchor=state.anchor;
        if(anchor==null)return false;
        var level=anchorLevel(p,anchor);
        return level!=null&&vessel(level,anchor.pos());
    }
    private static boolean near(ServerPlayer p,LichState state,double range){
        var anchor=state.anchor;
        return anchor!=null&&dimension(p).equals(anchor.dimension())
                &&p.distanceToSqr(Vec3.atCenterOf(anchor.pos()))<=range*range&&vessel(p.serverLevel(),anchor.pos());
    }
    private static Vec3 flat(Vec3 v){return new Vec3(v.x,0,v.z);}
    private static Vec3 heading(ServerPlayer p){return flat(p.getLookAngle()).normalize();}
    private static boolean clearPath(ServerPlayer p,Vec3 from,Vec3 to){
        return p.serverLevel().clip(new ClipContext(from,to,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p))
                .getType()==HitResult.Type.MISS;
    }
    private static boolean safe(ServerLevel level,ServerPlayer p,Vec3 at){
        BlockPos pos=BlockPos.containing(at);
        if(!level.hasChunkAt(pos)||!level.getWorldBorder().isWithinBounds(pos)
                ||!level.getFluidState(pos).isEmpty()||!level.getFluidState(pos.above()).isEmpty())return false;
        BlockPos below=pos.below();
        return level.getBlockState(below).isFaceSturdy(level,below,net.minecraft.core.Direction.UP)
                &&level.noCollision(p,p.getBoundingBox().move(at.subtract(p.position())));
    }
    private static Vec3 floor(ServerPlayer p,double reach){
        var hit=p.pick(reach,1,false);
        if(hit.getType()!=HitResult.Type.BLOCK||!(hit instanceof net.minecraft.world.phys.BlockHitResult block))return null;
        return nearSurface(p,Vec3.atBottomCenterOf(block.getBlockPos().relative(block.getDirection())));
    }
    private static Vec3 nearSurface(ServerPlayer p,Vec3 around){
        BlockPos base=BlockPos.containing(around);
        for(int offset:new int[]{0,1,-1,2,-2}){
            Vec3 point=Vec3.atBottomCenterOf(base.above(offset));
            if(safe(p.serverLevel(),p,point))return point;
        }
        return null;
    }
    private static boolean blink(ServerPlayer p,Soul soul,Vec3 destination,double reach,int care){
        Vec3 from=p.position();
        if(from.distanceToSqr(destination)>reach*reach||!safe(p.serverLevel(),p,destination)
                ||!clearPath(p,from.add(0,1.0,0),destination.add(0,1.0,0)))return false;
        line(p,from.add(0,.7,0),destination.add(0,.7,0),dust(soul),20);
        p.connection.teleport(destination.x,destination.y,destination.z,p.getYRot(),p.getXRot());
        p.fallDistance=Math.max(0,p.fallDistance-(1+care*2));
        sound(p,destination,LichSounds.RETURN,.66f,1.12f);
        return true;
    }
    private static void velocity(ServerPlayer p,Vec3 motion){
        p.setDeltaMovement(motion);
        p.hurtMarked=true;
        p.connection.send(new ClientboundSetEntityMotionPacket(p));
    }
    private static boolean friendly(ServerPlayer p,ServerPlayer ally){
        return p.isAlliedTo(ally)||DiplomacyManager.allied(p.getServer(),p.getUUID(),ally.getUUID());
    }
    private static ServerPlayer ally(ServerPlayer p,double radius,boolean aim){
        return p.serverLevel().players().stream().filter(other->other!=p&&other.isAlive()&&friendly(p,other)
                &&p.distanceToSqr(other)<radius*radius&&p.hasLineOfSight(other)
                &&(!aim||p.getLookAngle().dot(other.getEyePosition().subtract(p.getEyePosition()).normalize())>.86))
                .min(Comparator.comparingDouble(p::distanceToSqr)).orElse(null);
    }
    private static Vec3 nearAlly(ServerPlayer p,double reach,boolean aim){
        ServerPlayer other=ally(p,reach,aim);
        if(other==null)return null;
        for(var dir:net.minecraft.core.Direction.Plane.HORIZONTAL){
            Vec3 point=nearSurface(p,other.position().add(dir.getStepX()*1.3,0,dir.getStepZ()*1.3));
            if(point!=null)return point;
        }
        return null;
    }
    private static boolean hostile(ServerPlayer p,LivingEntity victim){
        if(!(victim instanceof Mob mob)||p.isAlliedTo(victim)
                ||mob instanceof TamableAnimal pet&&pet.isTame())return false;
        String realm=KingdomMobAllegiance.kingdom(p.getServer(),victim);
        if(realm.isBlank())return victim instanceof Enemy;
        String ours=KingdomMobAllegiance.kingdom(p.getServer(),p);
        return !ours.isBlank()&&"HOSTILE".equals(DiplomacyManager.kingdomStatus(p.getServer(),ours,realm));
    }
    private static List<Mob> targets(ServerPlayer p,Vec3 center,double reach){
        if(p.distanceToSqr(center)>48*48)return List.of();
        return p.serverLevel().getEntitiesOfClass(Mob.class,new AABB(center,center).inflate(reach),
                mob->mob.isAlive()&&mob.distanceToSqr(center)<=reach*reach&&hostile(p,mob));
    }
    private static LivingEntity aimed(ServerPlayer p,double reach){
        Vec3 eye=p.getEyePosition(), end=eye.add(p.getLookAngle().scale(reach));
        return p.serverLevel().getEntitiesOfClass(Mob.class,new AABB(eye,end).inflate(.6),
                mob->mob.isAlive()&&hostile(p,mob)&&p.hasLineOfSight(mob)&&mob.getBoundingBox().inflate(.28).clip(eye,end).isPresent())
                .stream().min(Comparator.comparingDouble(p::distanceToSqr)).orElse(null);
    }
    private static double segmentDistance(Vec3 point,Vec3 a,Vec3 b){
        Vec3 direction=b.subtract(a);
        if(direction.lengthSqr()<.01)return point.distanceToSqr(a);
        double along=Math.clamp(point.subtract(a).dot(direction)/direction.lengthSqr(),0,1);
        return point.distanceToSqr(a.add(direction.scale(along)));
    }
    private static void damage(ServerPlayer p,LivingEntity mob,float amount){mob.hurt(p.damageSources().indirectMagic(null,p),amount);}
    private static void slow(Mob mob,int ticks,int strength){
        mob.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,ticks,strength,false,false));
    }
    private static void shove(Mob mob,Vec3 force,double rise){mob.push(force.x,rise,force.z);}
    private static int pulse(ServerPlayer p,Soul soul,Vec3 at,double radius,double amount){
        ring(p,at,radius,22,dust(soul));
        int hits=0;
        for(Mob foe:targets(p,at,radius)){
            if(!clearPath(p,at.add(0,.35,0),foe.getEyePosition()))continue;
            if(amount>0)damage(p,foe,(float)amount);
            else slow(foe,46,1);
            if(++hits>=12)break;
        }
        return hits;
    }
    private static void drawServitor(ServerPlayer p,Soul soul,Vec3 at,long tick){
        DustParticleOptions dust=dust(soul);
        double turn=tick*.075;
        Vec3 axis=new Vec3(Math.cos(turn),0,Math.sin(turn));
        Vec3 floatAt=at.add(0,Math.sin(tick*.13)*.12,0);
        double[][] bones={{-.25,.13},{-.17,.28},{0,.32},{.17,.28},{.25,.13},
                {-.20,-.01},{-.13,-.18},{0,-.22},{.13,-.18},{.20,-.01}};
        for(double[] bone:bones)dot(p,floatAt.add(axis.scale(bone[0])).add(0,bone[1],0),dust);
        for(int eye:new int[]{-1,1})
            dot(p,floatAt.add(axis.scale(eye*.105)).add(-axis.z*.07,.115,axis.x*.07),echoDust(1));
        dot(p,floatAt.add(Math.cos(tick*.21)*.40,-.24,Math.sin(tick*.21)*.40),dust);
    }
    private static final DustParticleOptions[] ECHO_COLOR={
            dust(1,.68f,.35f,.95f),dust(.58f,1,.82f,.94f),dust(.73f,.53f,1,.93f)};
    private static final DustParticleOptions[] VESSEL_COLOR={
            dust(.32f,.96f,.80f,.92f),dust(1,.85f,.55f,.94f),dust(.73f,.53f,1,.93f)};
    private static DustParticleOptions dust(float r,float g,float b,float size){return new DustParticleOptions(new Vector3f(r,g,b),size);}
    private static int finish(Soul soul){return switch(soul.saved.finish){case "ivory" -> 1;case "amethyst" -> 2;default -> 0;};}
    private static DustParticleOptions dust(Soul soul){return VESSEL_COLOR[finish(soul)];}
    private static DustParticleOptions echoDust(int kind){return ECHO_COLOR[kind];}
    private static void dot(ServerPlayer p,Vec3 at,DustParticleOptions dust){
        p.serverLevel().sendParticles(dust,at.x,at.y,at.z,1,0,0,0,0);
    }
    private static void ring(ServerPlayer p,Vec3 at,double radius,int count,DustParticleOptions dust){
        for(int i=0;i<count;i++){
            double angle=i*Math.TAU/count;
            dot(p,at.add(Math.cos(angle)*radius,.11,Math.sin(angle)*radius),dust);
        }
    }
    private static void line(ServerPlayer p,Vec3 from,Vec3 to,DustParticleOptions dust,int count){
        if(from.distanceToSqr(to)>48*48)return;
        for(int i=0;i<=count;i++)dot(p,from.lerp(to,(double)i/count),dust);
    }
    private static void sound(ServerPlayer p,Vec3 point,SoundEvent event,float volume,float pitch){
        p.serverLevel().playSound(null,BlockPos.containing(point),event,SoundSource.PLAYERS,volume,pitch);
    }
    private static void hint(ServerPlayer p,String message){p.displayClientMessage(Component.literal(message),true);}
    private static void sync(ServerPlayer p,Soul soul){
        PacketDistributor.sendToPlayer(p,new LichHudPayload(soul.coherence,finish(soul),soul.saved.reserve,
                soul.loose.size(),soul.debt,near(p,soul.saved,20),soul.saved.fracturedUntil>worldTime(p)));
    }
    private Lich(){}
}
