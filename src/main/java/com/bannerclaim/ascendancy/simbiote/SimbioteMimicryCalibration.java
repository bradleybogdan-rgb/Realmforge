package com.bannerclaim.ascendancy.simbiote;

import com.bannerclaim.ascendancy.network.ProgressSync;
import com.bannerclaim.ascendancy.progression.Progress;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import java.util.*;

/** Mimicry Calibration is a genuine in-world motor imitation challenge:
 * run, crouch, leap and swim according to a specimen's recorded reflex pattern.
 * Server tick observes actual movement; browser clicks cannot complete the trial. */
public final class SimbioteMimicryCalibration {
    private static final String KEY="RealmforgeSimbiote";
    private static final List<String> TYPES=List.of("arthropod","aquatic","predator","wildlife","other");
    private static final List<String> MOTIONS=List.of("CROUCH","SPRINT","LEAP","SWIM");
    public record View(String sample,int stage,int stages,int hold,int requiredHold,
                       String instruction,List<String> completed,boolean available) {}
    private SimbioteMimicryCalibration(){}
    private static CompoundTag read(ServerPlayer p){return p.getPersistentData().getCompound(KEY);}
    private static void save(ServerPlayer p,CompoundTag state){p.getPersistentData().put(KEY,state);}
    private static Set<String> values(CompoundTag state,String key){
        Set<String> found=new LinkedHashSet<>();
        for(var entry:state.getList(key,8)){
            String value=entry.getAsString();
            if(TYPES.contains(value))found.add(value);
        }
        return found;
    }
    private static void values(CompoundTag state,String key,Set<String> list){
        ListTag out=new ListTag();
        for(String value:list)out.add(StringTag.valueOf(value));
        state.put(key,out);
    }
    private static void require(ServerPlayer p){
        if(!p.isAlive()||p.isSpectator()||!"simbiote".equals(Progress.load(p).primary))
            throw new IllegalArgumentException("Awaken Simbiote with a living host first.");
    }
    private static String action(String sample,int stage){
        int index=TYPES.indexOf(sample);
        if(index<0)return "CROUCH";
        if("aquatic".equals(sample)&&stage==3)return "SWIM";
        return MOTIONS.get(Math.floorMod(index+stage*3+1,3));
    }
    private static String instruction(String action){
        return switch(action){
            case "CROUCH"->"Crouch and hold position for 8 game ticks";
            case "SPRINT"->"Sprint across solid ground for 8 game ticks";
            case "LEAP"->"Jump and remain airborne for 5 game ticks";
            case "SWIM"->"Swim through water for 8 game ticks";
            default->"Stand by";
        };
    }
    private static boolean performed(ServerPlayer p,String action){
        return switch(action){
            case "CROUCH"->p.isCrouching()&&p.onGround();
            case "SPRINT"->p.isSprinting()&&p.onGround();
            case "LEAP"->!p.onGround()&&!p.isInWater();
            case "SWIM"->p.isInWater()&&p.isSwimming();
            default->false;
        };
    }
    public static String begin(ServerPlayer p){
        require(p);
        CompoundTag state=read(p);
        if(!state.getString("mimicSample").isBlank())throw new IllegalArgumentException("A mimicry test is already active.");
        Set<String> done=values(state,"mimicCompleted");
        String sample=values(state,"morphCompleted").stream().filter(s->!done.contains(s)).findFirst().orElse(null);
        if(sample==null)throw new IllegalArgumentException("Stabilize a new Morphogenesis specimen before calibrating its gait.");
        state.putString("mimicSample",sample);
        state.putInt("mimicStage",0);state.putInt("mimicHold",0);
        save(p,state);
        return "Mimicry Calibration: reproduce the host's learned motions in the real world. "+instruction(action(sample,0))+".";
    }
    public static String cancel(ServerPlayer p){
        require(p);CompoundTag state=read(p);
        state.putString("mimicSample","");state.putInt("mimicHold",0);
        save(p,state);return "Mimicry challenge aborted without a progression reward.";
    }
    public static void tick(ServerPlayer p){
        // Avoid deserializing any Calling progress on idle players every game tick.
        if(!p.getPersistentData().contains(KEY))return;
        CompoundTag state=read(p);
        String sample=state.getString("mimicSample");
        if(!TYPES.contains(sample))return;
        if(!"simbiote".equals(Progress.load(p).primary))return;
        if(!TYPES.contains(sample)||!p.isAlive()||p.isSpectator())return;
        int stage=Math.max(0,Math.min(3,state.getInt("mimicStage")));
        String target=action(sample,stage);
        int needed="LEAP".equals(target)?5:8;
        int held=performed(p,target)?state.getInt("mimicHold")+1:0;
        if(held<needed){
            if(held!=state.getInt("mimicHold")){
                state.putInt("mimicHold",held);save(p,state);
            }
            if(p.tickCount%30==0)
                p.displayClientMessage(Component.literal("Mimicry "+(stage+1)+"/4: "+instruction(target)),true);
            return;
        }
        if(stage<3){
            state.putInt("mimicStage",stage+1);state.putInt("mimicHold",0);
            save(p,state);
            p.displayClientMessage(Component.literal("Mimicry matched · Next: "+instruction(action(sample,stage+1))),true);
            return;
        }
        Set<String> done=values(state,"mimicCompleted");
        done.add(sample);
        values(state,"mimicCompleted",done);
        state.putString("mimicSample","");state.putInt("mimicHold",0);state.putInt("mimicStage",0);
        save(p,state);
        Progress progress=Progress.load(p);
        boolean first=progress.awardOnce("sim_mimic_"+sample,1);
        if(first){progress.save(p);ProgressSync.send(p);}
        p.displayClientMessage(Component.literal("Mimicry calibrated: "+sample+
            (first?" · One Ascendancy point earned.":" · Already rewarded.")),false);
    }
    public static View view(ServerPlayer p){
        CompoundTag state=read(p);
        Set<String> done=values(state,"mimicCompleted");
        String sample=state.getString("mimicSample");
        int stage=Math.max(0,Math.min(3,state.getInt("mimicStage")));
        String move=action(sample,stage);
        boolean available=values(state,"morphCompleted").stream().anyMatch(x->!done.contains(x));
        return new View(TYPES.contains(sample)?sample:"",stage,4,state.getInt("mimicHold"),
            "LEAP".equals(move)?5:8,instruction(move),List.copyOf(done),available);
    }
}
