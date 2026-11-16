package com.bannerclaim.ascendancy.simbiote;

import com.bannerclaim.ascendancy.network.ProgressSync;
import com.bannerclaim.ascendancy.progression.Progress;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.server.level.ServerPlayer;
import java.util.*;

/**
 * Host Reconstruction: a genuine limited-resource tissue repair puzzle.
 * Six interventions on three interconnected bodily systems. Improving one
 * system weakens another, so successful repairs require a balanced sequence.
 * The original host must be wounded and remains physically vulnerable.
 */
public final class SimbioteReconstruction {
    private static final String KEY="RealmforgeSimbiote";
    private static final List<String> TYPES=List.of("arthropod","aquatic","predator","wildlife","other");
    private static final List<String> PROCEDURES=List.of("Suture Tissue","Brace Skeleton","Reconnect Nerves");
    public record View(String activeSample,int integrity,int mobility,int coherence,
                       int interventionsLeft,boolean viable,boolean available,
                       List<String> procedures,List<String> completed) {}
    private SimbioteReconstruction(){}
    private static CompoundTag read(ServerPlayer p){return p.getPersistentData().getCompound(KEY);}
    private static void save(ServerPlayer p,CompoundTag state){p.getPersistentData().put(KEY,state);}
    private static Set<String> strings(CompoundTag state,String key){
        Set<String> found=new LinkedHashSet<>();
        for(var x:state.getList(key,8))if(TYPES.contains(x.getAsString()))found.add(x.getAsString());
        return found;
    }
    private static void strings(CompoundTag state,String key,Set<String> list){
        ListTag out=new ListTag();
        for(String value:list)out.add(StringTag.valueOf(value));
        state.put(key,out);
    }
    private static void require(ServerPlayer p){
        if(!p.isAlive()||p.isSpectator()||!"simbiote".equals(Progress.load(p).primary))
            throw new IllegalArgumentException("A living embodied Simbiote host is required.");
    }
    public static String begin(ServerPlayer p){
        require(p);
        CompoundTag state=read(p);
        if(!state.getString("reconSample").isBlank())throw new IllegalArgumentException("A body reconstruction is already active.");
        if(!p.onGround()||p.getHealth()>p.getMaxHealth()-2f)
            throw new IllegalArgumentException("Host Reconstruction must begin grounded with an actual injury of at least two health.");
        if(state.getInt("biomass")<18)
            throw new IllegalArgumentException("At least 18 biomass is needed to weave a repair plan.");
        Set<String> mimic=strings(state,"mimicCompleted"),invasion=strings(state,"invasionCompleted"),
                    completed=strings(state,"reconCompleted");
        String sample=mimic.stream().filter(x->invasion.contains(x)&&!completed.contains(x)).findFirst().orElse(null);
        if(sample==null)throw new IllegalArgumentException(
            "Finish Mimicry Calibration and Parasitic Invasion for the same specimen before reconstruction.");
        state.putInt("biomass",state.getInt("biomass")-18);
        state.putString("reconSample",sample);
        state.putInt("reconIntegrity",1);state.putInt("reconMobility",1);state.putInt("reconCoherence",1);
        state.putInt("reconRemaining",6);
        save(p,state);
        return "Host Reconstruction begins: balance bodily integrity, mobility and neural coherence with six interventions.";
    }
    public static String intervene(ServerPlayer p,int procedure){
        require(p);
        if(procedure<0||procedure>2)throw new IllegalArgumentException("Choose a valid anatomical procedure.");
        CompoundTag state=read(p);
        if(!TYPES.contains(state.getString("reconSample")))throw new IllegalArgumentException("No host reconstruction is active.");
        if(state.getInt("reconRemaining")<=0)throw new IllegalArgumentException("No repair interventions remain. Seal a viable body or abort this attempt.");
        if(!p.onGround())throw new IllegalArgumentException("Remain grounded while reconstructing vulnerable tissue.");
        int integrity=state.getInt("reconIntegrity"),
            mobility=state.getInt("reconMobility"),coherence=state.getInt("reconCoherence");
        switch(procedure){
            case 0->{integrity+=2;mobility=Math.max(0,mobility-1);}
            case 1->{mobility+=2;coherence=Math.max(0,coherence-1);}
            case 2->{coherence+=2;integrity=Math.max(0,integrity-1);}
            default->throw new IllegalArgumentException("Unknown repair procedure.");
        }
        state.putInt("reconIntegrity",Math.min(10,integrity));
        state.putInt("reconMobility",Math.min(10,mobility));
        state.putInt("reconCoherence",Math.min(10,coherence));
        state.putInt("reconRemaining",state.getInt("reconRemaining")-1);
        save(p,state);
        return PROCEDURES.get(procedure)+" applied. "+state.getInt("reconRemaining")+" repair interventions remain.";
    }
    private static boolean stable(CompoundTag state){
        return state.getInt("reconIntegrity")>=3&&state.getInt("reconMobility")>=3
            &&state.getInt("reconCoherence")>=3;
    }
    public static String seal(ServerPlayer p){
        require(p);
        CompoundTag state=read(p);
        String sample=state.getString("reconSample");
        if(!TYPES.contains(sample))throw new IllegalArgumentException("No repair plan exists.");
        if(!p.onGround())throw new IllegalArgumentException("Finish the reconstruction from stable ground.");
        if(!stable(state))throw new IllegalArgumentException("The anatomy cannot survive: stabilize all three systems above level two.");
        Set<String> completed=strings(state,"reconCompleted");
        if(completed.contains(sample))throw new IllegalArgumentException("This specimen was already reconstructed.");
        completed.add(sample);
        strings(state,"reconCompleted",completed);
        state.putString("reconSample","");
        state.putInt("reconRemaining",0);
        save(p,state);
        p.heal(6f);
        Progress progress=Progress.load(p);
        if(progress.awardOnce("sim_recon_"+sample,1)){
            progress.save(p);ProgressSync.send(p);
            return "Host reconstructed. The intact organism heals and one Ascendancy point is earned.";
        }
        return "The body was repaired, but this specimen has already earned its research reward.";
    }
    public static String cancel(ServerPlayer p){
        require(p);
        CompoundTag state=read(p);
        state.putString("reconSample","");
        state.putInt("reconRemaining",0);
        save(p,state);
        return "Unstable external tissue dissolves. No progression reward was granted.";
    }
    public static View view(ServerPlayer p){
        CompoundTag state=read(p);
        String sample=state.getString("reconSample");
        Set<String> done=strings(state,"reconCompleted");
        Set<String> mimic=strings(state,"mimicCompleted"),invasion=strings(state,"invasionCompleted");
        boolean available=mimic.stream().anyMatch(x->invasion.contains(x)&&!done.contains(x));
        return new View(TYPES.contains(sample)?sample:"",
            state.getInt("reconIntegrity"),state.getInt("reconMobility"),state.getInt("reconCoherence"),
            Math.max(0,state.getInt("reconRemaining")),TYPES.contains(sample)&&stable(state),
            available,PROCEDURES,List.copyOf(done));
    }
}
