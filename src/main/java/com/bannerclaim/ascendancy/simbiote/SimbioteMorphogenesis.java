package com.bannerclaim.ascendancy.simbiote;

import com.bannerclaim.ascendancy.progression.Progress;
import com.bannerclaim.ascendancy.network.ProgressSync;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.server.level.ServerPlayer;
import java.util.*;

/**
 * Morphogenesis: a second, mechanically distinct Living Laboratory minigame.
 * The player assembles three biological components and balances structural
 * support, mobility and tissue strain against sample-specific constraints.
 *
 * All design state, validation and one-time rewards are server-authoritative.
 * No organ is equipped merely by solving the puzzle. Stable blueprints unlock
 * access to the second skill in the player's exclusive evolution path.
 */
public final class SimbioteMorphogenesis {
    private static final String TAG="RealmforgeSimbiote";
    public static final List<String> FRAMES=List.of("Light Lattice","Balanced Skeleton","Chitin Brace","Heavy Bone");
    public static final List<String> TENDONS=List.of("Rapid Fiber","Elastic Coil","Anchor Tendon","Dense Muscle");
    public static final List<String> MEMBRANES=List.of("Porous Skin","Streamlined Skin","Adhesive Skin","Insulated Hide");

    public record View(List<String> completed,String activeSample,
                       List<Integer> choices,int support,int mobility,int strain,
                       int requiredSupport,int requiredMobility,int maximumStrain,
                       String specialRule,boolean stable,boolean available) {}

    private record Metrics(int support,int mobility,int strain) {}
    private record Target(int support,int mobility,int strain,String special) {}
    private SimbioteMorphogenesis(){}

    private static CompoundTag read(ServerPlayer player){return player.getPersistentData().getCompound(TAG);}
    private static void write(ServerPlayer player,CompoundTag tag){player.getPersistentData().put(TAG,tag);}
    private static Set<String> set(CompoundTag tag,String key){
        Set<String> values=new LinkedHashSet<>();
        for(var value:tag.getList(key,8))if(value.getAsString().length()<32)values.add(value.getAsString());
        return values;
    }
    private static void saveSet(CompoundTag tag,String key,Set<String> values){
        ListTag list=new ListTag();
        for(String value:values)list.add(StringTag.valueOf(value));
        tag.put(key,list);
    }
    private static void require(ServerPlayer player){
        if(!player.isAlive()||player.isSpectator()||!"simbiote".equals(Progress.load(player).primary))
            throw new IllegalArgumentException("A living Simbiote host is required.");
    }
    private static int choice(CompoundTag tag,int slot){return Math.floorMod(tag.getInt("morphChoice"+slot),4);}
    private static Metrics metrics(CompoundTag state){
        int frame=choice(state,0),tendon=choice(state,1),membrane=choice(state,2);
        int support=1+frame*2+(tendon==2?2:0)+(membrane==3?1:0);
        int mobility=9-frame+(tendon==0?3:tendon==1?2:tendon==2?0:-1)+(membrane==1?1:0);
        int strain=frame*2+(tendon==3?2:0)+(membrane==3?1:0)+(membrane==2?1:0);
        return new Metrics(support,mobility,strain);
    }
    private static Target target(String sample){
        return switch(sample){
            case "arthropod"->new Target(5,8,6,"Adhesive Skin required");
            case "aquatic"->new Target(3,10,5,"Streamlined Skin required");
            case "predator"->new Target(5,9,7,"Elastic Coil or Rapid Fiber required");
            case "wildlife"->new Target(3,9,4,"Porous or Streamlined Skin required");
            default->new Target(5,8,7,"Reinforced or chitin frame required");
        };
    }
    private static boolean special(String sample,CompoundTag state){
        int frame=choice(state,0),tendon=choice(state,1),membrane=choice(state,2);
        return switch(sample){
            case "arthropod"->membrane==2;
            case "aquatic"->membrane==1;
            case "predator"->tendon<=1;
            case "wildlife"->membrane<=1;
            default->frame>=2;
        };
    }
    private static boolean complete(String sample,CompoundTag tag){
        Metrics m=metrics(tag);
        Target t=target(sample);
        return m.support()>=t.support()&&m.mobility()>=t.mobility()
                &&m.strain()<=t.strain()&&special(sample,tag);
    }
    public static String begin(ServerPlayer player){
        require(player);
        CompoundTag state=read(player);
        Set<String> neural=set(state,"completed");
        Set<String> done=set(state,"morphCompleted");
        String sample=neural.stream().filter(value->!done.contains(value)).findFirst().orElse(null);
        if(sample==null)throw new IllegalArgumentException(
                "Complete neural weaving for a new creature category before engineering a body design.");
        state.putString("morphSample",sample);
        for(int i=0;i<3;i++)state.putInt("morphChoice"+i,0);
        write(player,state);
        return "Morphogenesis started for "+sample+" biology. Select a frame, tendon and membrane; meet all structural constraints.";
    }
    public static String change(ServerPlayer player,int slot){
        require(player);
        if(slot<0||slot>=3)throw new IllegalArgumentException("Unknown anatomical slot.");
        CompoundTag state=read(player);
        if(state.getString("morphSample").isEmpty())
            throw new IllegalArgumentException("Start a Morphogenesis experiment first.");
        state.putInt("morphChoice"+slot,(choice(state,slot)+1)%4);
        write(player,state);
        return "Anatomical component "+(slot+1)+" changed. Structural predictions updated.";
    }
    public static String test(ServerPlayer player){
        require(player);
        CompoundTag state=read(player);
        String sample=state.getString("morphSample");
        if(sample.isEmpty())throw new IllegalArgumentException("No anatomy is being engineered.");
        Metrics m=metrics(state);
        Target t=target(sample);
        return "Load test · Support "+m.support()+"/"+t.support()
                +" · Mobility "+m.mobility()+"/"+t.mobility()
                +" · Strain "+m.strain()+" (maximum "+t.strain()+") · "+t.special()
                +". "+(complete(sample,state)?"Stable design: ready to preserve.":"Design unstable: revise the organs.");
    }
    public static String seal(ServerPlayer player){
        require(player);
        CompoundTag state=read(player);
        String sample=state.getString("morphSample");
        if(sample.isEmpty())throw new IllegalArgumentException("No Morphogenesis design is active.");
        Set<String> done=set(state,"morphCompleted");
        if(done.contains(sample))throw new IllegalArgumentException("That body plan has already been archived.");
        if(!set(state,"completed").contains(sample))throw new IllegalArgumentException("The neural imprint is not stabilized.");
        if(!complete(sample,state))throw new IllegalArgumentException("The anatomy still fails the engineering constraints.");
        done.add(sample);
        saveSet(state,"morphCompleted",done);
        state.putString("morphSample","");
        write(player,state);
        Progress progress=Progress.load(player);
        if(progress.awardOnce("sim_morph_"+sample,1)){
            progress.save(player);
            ProgressSync.send(player);
            return "Morphogenesis archived: "+sample+" body plan. One skill point earned; advanced biological organs can now be integrated.";
        }
        return "Morphogenesis archived; this body plan had already granted its progression reward.";
    }
    public static View view(ServerPlayer player){
        CompoundTag state=read(player);
        String sample=state.getString("morphSample");
        boolean active=!sample.isEmpty();
        Metrics metrics=metrics(state);
        Target target=target(sample);
        Set<String> done=set(state,"morphCompleted");
        Set<String> neural=set(state,"completed");
        boolean available=neural.stream().anyMatch(type->!done.contains(type));
        return new View(List.copyOf(done),sample,
                List.of(choice(state,0),choice(state,1),choice(state,2)),
                metrics.support(),metrics.mobility(),metrics.strain(),
                target.support(),target.mobility(),target.strain(),target.special(),
                active&&complete(sample,state),available);
    }
}
