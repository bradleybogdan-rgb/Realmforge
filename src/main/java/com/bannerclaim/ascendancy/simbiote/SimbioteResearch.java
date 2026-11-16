package com.bannerclaim.ascendancy.simbiote;

import com.bannerclaim.ascendancy.network.ProgressSync;
import com.bannerclaim.ascendancy.progression.Progress;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.Spider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import java.util.*;

/** Server-authored genetic impressions and a small playable synaptic-weaving puzzle.
 * No browser-supplied answer, target, item reward, species or coordinates are trusted.
 * State is part of RealmforgeSimbiote so the normal Calling clone/reset lifecycle applies. */
public final class SimbioteResearch {
    private static final String[] TYPES={"arthropod","aquatic","predator","wildlife","other"};
    private static final String[] ICONS={"◆","⬡","✣","◈"};
    private SimbioteResearch(){}
    public record View(List<String> observed,List<String> completed,String activeSample,
                       List<Integer> signal,List<Integer> output,List<String> glyphs,
                       int discoveriesNeeded,boolean canEvolve,String currentPath) {}
    private static CompoundTag tag(ServerPlayer player){return player.getPersistentData().getCompound("RealmforgeSimbiote");}
    private static void save(ServerPlayer player,CompoundTag tag){player.getPersistentData().put("RealmforgeSimbiote",tag);}
    private static Set<String> strings(CompoundTag tag,String key){
        Set<String> out=new LinkedHashSet<>();
        for(var entry:tag.getList(key,8))if(entry.getAsString().length()<32)out.add(entry.getAsString());
        return out;
    }
    private static void strings(CompoundTag tag,String key,Set<String> values) {
        ListTag list=new ListTag();
        for(String value:values)list.add(StringTag.valueOf(value));
        tag.put(key,list);
    }
    private static void require(ServerPlayer player){
        if(!"simbiote".equals(Progress.load(player).primary)||!player.isAlive()||player.isSpectator())
            throw new IllegalArgumentException("A living Simbiote host is required.");
    }
    private static String type(LivingEntity entity){
        if(entity instanceof Spider)return "arthropod";
        if(entity.isInWater())return "aquatic";
        if(entity instanceof Enemy)return "predator";
        if(entity instanceof Animal)return "wildlife";
        return "other";
    }
    public static String observe(ServerPlayer player){
        require(player);
        CompoundTag state=tag(player);
        long now=player.serverLevel().getGameTime();
        if(now<state.getLong("nextObserve"))throw new IllegalArgumentException("Sensory tissue is recovering from the previous observation.");
        Vec3 eye=player.getEyePosition(),looking=player.getLookAngle();
        LivingEntity target=null;
        double best=-1;
        for(LivingEntity entity:player.serverLevel().getEntitiesOfClass(LivingEntity.class,
                player.getBoundingBox().inflate(9),candidate->candidate!=player && !(candidate instanceof Player)
                        && candidate.isAlive() && !candidate.isSpectator())) {
            Vec3 direction=entity.getEyePosition().subtract(eye);
            if(direction.lengthSqr()>64||direction.lengthSqr()<1||!player.hasLineOfSight(entity))continue;
            double alignment=direction.normalize().dot(looking);
            if(alignment>.94d && alignment>best){best=alignment;target=entity;}
        }
        if(target==null)throw new IllegalArgumentException("Look directly at a visible living creature within eight blocks.");
        String category=type(target);
        Set<String> observed=strings(state,"observed");
        observed.add(category);
        strings(state,"observed",observed);
        state.putLong("nextObserve",now+60);
        save(player,state);
        return "Observed "+target.getName().getString()+": "+category+" tissue impression recorded in the Living Laboratory.";
    }
    private static int goal(CompoundTag state,int index){
        int seed=state.getInt("puzzleSeed");
        return Math.floorMod(seed*31+(index+3)*17+(seed>>>((index*5)%21)),4);
    }
    public static String start(ServerPlayer player){
        require(player);
        CompoundTag state=tag(player);
        Set<String> seen=strings(state,"observed"),completed=strings(state,"completed");
        String category=seen.stream().filter(c->!completed.contains(c)).findFirst().orElse(null);
        if(category==null)throw new IllegalArgumentException("Observe an unfamiliar type of creature before starting a new neural weave.");
        long now=player.serverLevel().getGameTime();
        int seed=player.getUUID().hashCode() ^ category.hashCode() ^ (int)now;
        state.putString("activeSample",category);
        state.putInt("puzzleSeed",seed);
        for(int i=0;i<3;i++)state.putInt("ring"+i,0);
        save(player,state);
        return "Neural weaving initiated for "+category+" tissue. Align the three signal gates with their output sigils.";
    }
    public static String rotate(ServerPlayer player,int ring){
        require(player);
        if(ring<0||ring>2)throw new IllegalArgumentException("Unknown synaptic gate.");
        CompoundTag state=tag(player);
        if(state.getString("activeSample").isBlank())throw new IllegalArgumentException("No active specimen. Begin neural weaving first.");
        state.putInt("ring"+ring,(Math.floorMod(state.getInt("ring"+ring),4)+1)%4);
        save(player,state);
        return "Neural gate "+(ring+1)+" rotated.";
    }
    public static String seal(ServerPlayer player){
        require(player);
        CompoundTag state=tag(player);
        String sample=state.getString("activeSample");
        if(sample.isBlank())throw new IllegalArgumentException("No neural pattern is active.");
        for(int i=0;i<3;i++)if(state.getInt("ring"+i)!=goal(state,i))
            throw new IllegalArgumentException("The neural output is unstable. Align all three gates.");
        Set<String> seen=strings(state,"observed"),completed=strings(state,"completed");
        if(!seen.contains(sample)||completed.contains(sample))
            throw new IllegalArgumentException("Specimen is no longer eligible.");
        completed.add(sample);
        strings(state,"completed",completed);
        state.putString("activeSample","");
        save(player,state);
        Progress progress=Progress.load(player);
        progress.points=Math.min(100000,progress.points+1);
        progress.save(player);
        ProgressSync.send(player);
        return "Neural weave stabilized: "+sample+" imprint integrated. One Ascendancy skill point earned.";
    }
    public static boolean canEvolve(ServerPlayer player){
        return strings(tag(player),"completed").size()>=2;
    }
    public static View view(ServerPlayer player){
        CompoundTag state=tag(player);
        String active=state.getString("activeSample");
        List<Integer> signal=new ArrayList<>(),output=new ArrayList<>();
        if(!active.isBlank())for(int i=0;i<3;i++){
            signal.add(Math.floorMod(state.getInt("ring"+i),4));
            output.add(goal(state,i));
        }
        Progress progress=Progress.load(player);
        Set<String> observed=strings(state,"observed"),completed=strings(state,"completed");
        return new View(List.copyOf(observed),List.copyOf(completed),active,
                        List.copyOf(signal),List.copyOf(output),List.of(ICONS),
                        Math.max(0,2-completed.size()),completed.size()>=2,
                        "simbiote".equals(progress.primary)?progress.archetype:"");
    }
}
