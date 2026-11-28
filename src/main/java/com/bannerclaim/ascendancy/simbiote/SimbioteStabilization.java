package com.bannerclaim.ascendancy.simbiote;

import com.bannerclaim.ascendancy.network.ProgressSync;
import com.bannerclaim.ascendancy.progression.Progress;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.server.level.ServerPlayer;
import java.util.*;

/**
 * Mutation Stabilization: an interactive, server-owned three-stage anatomy
 * load test. Unlike Neural Weaving, choices are coupled physical tradeoffs:
 * a stronger brace increases strain and reduces flexibility, while extra
 * neural tissue consumes metabolic capacity. Target constraints differ by
 * studied species and stage. The server never trusts submitted success flags.
 */
public final class SimbioteStabilization {
    private static final String ROOT="RealmforgeSimbiote";
    private static final List<String> PHASES=List.of("Resting Integrity","Pursuit Stress","Impact Recovery");
    private static final List<String> VALVES=List.of("Bone Density","Tendon Response","Nerve Control");
    private static final List<String> SAMPLES=List.of("arthropod","aquatic","predator","wildlife","other");
    private SimbioteStabilization(){}

    private record Metrics(int support,int mobility,int control,int strain){}
    public record View(String activeSample,int phase,String phaseName,
            List<String> valveNames,List<Integer> valves,
            int support,int mobility,int control,int strain,
            int requiredSupport,int requiredMobility,int requiredControl,int allowedStrain,
            boolean stable,boolean available,List<String> completed,int remaining) {}

    private static CompoundTag read(ServerPlayer p){return p.getPersistentData().getCompound(ROOT);}
    private static void save(ServerPlayer p,CompoundTag state){p.getPersistentData().put(ROOT,state);}
    private static void require(ServerPlayer p){
        if(!p.isAlive()||p.isSpectator()||!"simbiote".equals(Progress.load(p).primary))
            throw new IllegalArgumentException("A living Simbiote host is required.");
    }
    private static Set<String> list(CompoundTag state,String key){
        Set<String> values=new LinkedHashSet<>();
        for(var entry:state.getList(key,8)){
            String value=entry.getAsString();
            if(SAMPLES.contains(value))values.add(value);
        }
        return values;
    }
    private static void list(CompoundTag state,String key,Set<String> values){
        ListTag out=new ListTag();
        for(String value:values)out.add(StringTag.valueOf(value));
        state.put(key,out);
    }
    private static int sampleIndex(String sample){
        int index=SAMPLES.indexOf(sample);
        return index<0?0:index;
    }
    private static int phase(CompoundTag state){
        return Math.max(0,Math.min(2,state.getInt("stabilityStage")));
    }
    private static int valve(CompoundTag state,int slot){
        return Math.floorMod(state.getInt("stabilityValve"+slot),4);
    }
    private static Metrics evaluate(int hard,int flex,int nerve){
        return new Metrics(
            2*hard+nerve,
            2*flex+3-hard,
            2*nerve+flex,
            hard+flex+nerve+Math.max(0,hard-flex));
    }
    private static Metrics goal(String sample,int stage){
        int index=sampleIndex(sample);
        // Each target is generated from a genuinely reachable organ configuration.
        int hard=1+Math.floorMod(index+stage,3);
        int flex=1+Math.floorMod(index+stage*2+1,3);
        int nerve=1+Math.floorMod(index*2+stage,3);
        return evaluate(hard,flex,nerve);
    }
    private static Metrics output(CompoundTag state){
        return evaluate(valve(state,0),valve(state,1),valve(state,2));
    }
    private static boolean stable(String sample,CompoundTag state){
        if(!SAMPLES.contains(sample))return false;
        Metrics target=goal(sample,phase(state)),actual=output(state);
        return actual.support>=target.support
            &&actual.mobility>=target.mobility
            &&actual.control>=target.control
            &&actual.strain<=target.strain+1;
    }
    public static String begin(ServerPlayer player){
        require(player);
        CompoundTag state=read(player);
        if(!state.getString("stabilitySample").isBlank())
            throw new IllegalArgumentException("An anatomy stress test is already in progress.");
        Set<String> engineered=list(state,"morphCompleted");
        Set<String> completed=list(state,"stabilityCompleted");
        String sample=engineered.stream().filter(s->!completed.contains(s)).findFirst().orElse(null);
        if(sample==null)throw new IllegalArgumentException(
            "First archive a new Morphogenesis body plan; completed plans cannot be rewarded again.");
        state.putString("stabilitySample",sample);
        state.putInt("stabilityStage",0);
        for(int i=0;i<3;i++)state.putInt("stabilityValve"+i,0);
        save(player,state);
        return "Mutation Stabilization begins for "+sample+
            ". Balance three real organ controls across resting, pursuit and impact load tests.";
    }
    public static String tune(ServerPlayer player,int slot){
        require(player);
        if(slot<0||slot>2)throw new IllegalArgumentException("Choose anatomy valve 0, 1 or 2.");
        CompoundTag state=read(player);
        if(state.getString("stabilitySample").isBlank())
            throw new IllegalArgumentException("No Mutation Stabilization experiment is active.");
        state.putInt("stabilityValve"+slot,(valve(state,slot)+1)%4);
        save(player,state);
        return VALVES.get(slot)+" adjusted. Load constraints recalculated.";
    }
    public static String advance(ServerPlayer player){
        require(player);
        CompoundTag state=read(player);
        String sample=state.getString("stabilitySample");
        if(!SAMPLES.contains(sample))throw new IllegalArgumentException("No active specimen is available.");
        if(!list(state,"morphCompleted").contains(sample))
            throw new IllegalArgumentException("The specimen no longer has a stabilized Morphogenesis blueprint.");
        if(!stable(sample,state))
            throw new IllegalArgumentException("Anatomy remains unstable: balance support, mobility, neural control and metabolic strain.");
        int stage=phase(state);
        if(stage<2){
            state.putInt("stabilityStage",stage+1);
            for(int i=0;i<3;i++)state.putInt("stabilityValve"+i,0);
            save(player,state);
            return "The organism survives "+PHASES.get(stage)+". Reconfigure its tissue for "+PHASES.get(stage+1)+".";
        }
        Set<String> completed=list(state,"stabilityCompleted");
        if(completed.contains(sample))throw new IllegalArgumentException("This body plan is already archived.");
        completed.add(sample);
        list(state,"stabilityCompleted",completed);
        state.putString("stabilitySample","");
        state.putInt("stabilityStage",0);
        save(player,state);
        Progress progress=Progress.load(player);
        if(progress.awardOnce("sim_stability_"+sample,1)){
            progress.save(player);
            ProgressSync.send(player);
            return "Mutation Stabilization complete. The "+sample+
                " body plan survived all three loads and earned one Ascendancy skill point.";
        }
        return "A previously rewarded anatomical strain test was archived without another point.";
    }
    public static View view(ServerPlayer player){
        CompoundTag state=read(player);
        String sample=state.getString("stabilitySample");
        boolean active=SAMPLES.contains(sample);
        int stage=phase(state);
        Metrics result=output(state),target=goal(sample,stage);
        Set<String> completed=list(state,"stabilityCompleted");
        Set<String> engineered=list(state,"morphCompleted");
        boolean available=engineered.stream().anyMatch(s->!completed.contains(s));
        return new View(active?sample:"",stage,PHASES.get(stage),VALVES,
            List.of(valve(state,0),valve(state,1),valve(state,2)),
            result.support,result.mobility,result.control,result.strain,
            active?target.support:0,active?target.mobility:0,active?target.control:0,
            active?target.strain+1:0,active&&stable(sample,state),available,
            List.copyOf(completed),Math.max(0,3-completed.size()));
    }
}
