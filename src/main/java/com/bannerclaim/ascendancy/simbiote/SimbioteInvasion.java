package com.bannerclaim.ascendancy.simbiote;

import com.bannerclaim.ascendancy.network.ProgressSync;
import com.bannerclaim.ascendancy.progression.Progress;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.server.level.ServerPlayer;
import java.util.*;

/** Parasitic Invasion laboratory: an interactive resistance/penetration simulation.
 * The specimen is a studied genome, never a spawned, possessed or harmed mob.
 * Each phase reveals a fictional defensive organ to counter, while failures
 * exhaust a limited probe integrity. All validation and rewards happen server-side. */
public final class SimbioteInvasion {
    private static final String KEY="RealmforgeSimbiote";
    private static final List<String> TYPES=List.of("arthropod","aquatic","predator","wildlife","other");
    private static final List<String> DEFENSES=List.of("CHITIN SHELL","IMMUNE SWARM","MOTOR REFLEX");
    private static final List<String> TOOLS=List.of("Dissolving Enzyme","False Self-Marker","Synaptic Needle");
    public record View(String activeSample,int stage,int totalStages,int integrity,String defense,
                       String clue,List<String> tools,boolean available,List<String> completed) {}
    private SimbioteInvasion(){}
    private static CompoundTag read(ServerPlayer p){return p.getPersistentData().getCompound(KEY);}
    private static void save(ServerPlayer p,CompoundTag tag){p.getPersistentData().put(KEY,tag);}
    private static Set<String> values(CompoundTag tag,String key){
        Set<String> found=new LinkedHashSet<>();
        for(var x:tag.getList(key,8))if(TYPES.contains(x.getAsString()))found.add(x.getAsString());
        return found;
    }
    private static void values(CompoundTag tag,String key,Set<String> list){
        ListTag result=new ListTag();
        for(String value:list)result.add(StringTag.valueOf(value));
        tag.put(key,result);
    }
    private static void require(ServerPlayer p){
        if(!p.isAlive()||p.isSpectator()||!"simbiote".equals(Progress.load(p).primary))
            throw new IllegalArgumentException("Only a living Simbiote may manipulate these laboratory cultures.");
    }
    private static int defense(CompoundTag state){
        String sample=state.getString("invasionSample");
        int stage=Math.max(0,Math.min(3,state.getInt("invasionStage")));
        int seed=state.getInt("invasionSeed");
        return Math.floorMod(seed+TYPES.indexOf(sample)*11+stage*7+(seed>>>(stage*4)),3);
    }
    private static String clue(int defense){
        return switch(defense){
            case 0->"Rigid tissue repels contact. Select a tool that dissolves structure.";
            case 1->"Immune cells recognize outsiders. Select a tool that mimics the host.";
            default->"Fast nerves eject intrusive tissue. Select a tool that intercepts the signal.";
        };
    }
    public static String begin(ServerPlayer p){
        require(p);
        CompoundTag state=read(p);
        if(!state.getString("invasionSample").isBlank())throw new IllegalArgumentException("A parasitic probe is already active.");
        Set<String> archived=values(state,"stabilityCompleted");
        Set<String> done=values(state,"invasionCompleted");
        String sample=archived.stream().filter(x->!done.contains(x)).findFirst().orElse(null);
        if(sample==null)throw new IllegalArgumentException("Complete Mutation Stabilization on an unfamiliar specimen first.");
        if(state.getInt("biomass")<12)throw new IllegalArgumentException("The parasite needs 12 biomass to grow the probe.");
        state.putInt("biomass",state.getInt("biomass")-12);
        state.putString("invasionSample",sample);
        state.putInt("invasionStage",0);state.putInt("invasionIntegrity",3);
        state.putInt("invasionSeed",p.getUUID().hashCode()^sample.hashCode()^(int)p.serverLevel().getGameTime());
        save(p,state);
        return "Parasitic Invasion started. Counter four host defenses before the living probe loses all three integrity.";
    }
    public static String choose(ServerPlayer p,int strategy){
        require(p);
        if(strategy<0||strategy>2)throw new IllegalArgumentException("Select one of the three biological tools.");
        CompoundTag state=read(p);
        String sample=state.getString("invasionSample");
        if(!TYPES.contains(sample))throw new IllegalArgumentException("There is no active parasitic probe.");
        if(strategy!=defense(state)){
            int health=state.getInt("invasionIntegrity")-1;
            if(health<=0){
                state.putString("invasionSample","");state.putInt("invasionIntegrity",0);
                save(p,state);
                return "The probe is rejected. Its tissue disintegrates; start a new experiment after recovering biomass.";
            }
            state.putInt("invasionIntegrity",health);
            save(p,state);
            return "Host defenses repel the wrong tool. Probe integrity falls to "+health+" / 3.";
        }
        int stage=state.getInt("invasionStage")+1;
        if(stage<4){
            state.putInt("invasionStage",stage);
            save(p,state);
            return "Defense countered. The parasite penetrates layer "+stage+" of 4.";
        }
        Set<String> completed=values(state,"invasionCompleted");
        if(completed.contains(sample))throw new IllegalArgumentException("This specimen was already mastered.");
        completed.add(sample);values(state,"invasionCompleted",completed);
        state.putString("invasionSample","");state.putInt("invasionIntegrity",0);
        save(p,state);
        Progress progress=Progress.load(p);
        if(progress.awardOnce("sim_invasion_"+sample,1)){
            progress.save(p);ProgressSync.send(p);
            return "Invasion simulated successfully for "+sample+". One Ascendancy skill point earned.";
        }
        return "Invasion pattern was already archived. No additional skill point granted.";
    }
    public static String cancel(ServerPlayer p){
        require(p);
        CompoundTag state=read(p);
        state.putString("invasionSample","");state.putInt("invasionIntegrity",0);
        save(p,state);return "The laboratory probe is retracted without a reward.";
    }
    public static View view(ServerPlayer p){
        CompoundTag state=read(p);
        String active=state.getString("invasionSample");
        boolean running=TYPES.contains(active);
        Set<String> completed=values(state,"invasionCompleted");
        boolean can=values(state,"stabilityCompleted").stream().anyMatch(x->!completed.contains(x));
        int target=running?defense(state):0;
        return new View(running?active:"",Math.max(0,Math.min(3,state.getInt("invasionStage"))),4,
                running?state.getInt("invasionIntegrity"):0,running?DEFENSES.get(target):"",
                running?clue(target):"",TOOLS,can,List.copyOf(completed));
    }
}
