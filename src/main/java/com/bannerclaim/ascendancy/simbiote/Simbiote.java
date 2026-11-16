package com.bannerclaim.ascendancy.simbiote;

import com.bannerclaim.ascendancy.progression.Progress;
import com.bannerclaim.ascendancy.network.ProgressSync;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import java.util.List;

/** Server-authoritative, non-territorial Simbiote foundation.
 * Does not alter world blocks, create permanent colonies, or grant unimplemented skill powers. */
public final class Simbiote {
    public static final String CLASS="simbiote";
    private static final String KEY="RealmforgeSimbiote";
    private static final int MAX=100;
    public record View(boolean active,int biomass,int strain,String form,boolean creepActive,
                       int creepSeconds,int sensedHostiles,String status,
                       String ultimateSkill,String ultimateMode,int ultimateSeconds) {}
    private Simbiote(){}

    private static CompoundTag read(ServerPlayer player) {
        CompoundTag root=player.getPersistentData();
        if(root.contains(KEY)) return root.getCompound(KEY);
        CompoundTag fresh=new CompoundTag();
        fresh.putInt("biomass",70);
        fresh.putInt("strain",0);
        fresh.putString("form","contained");
        return fresh;
    }
    private static void write(ServerPlayer player,CompoundTag tag){player.getPersistentData().put(KEY,tag);}
    private static int clamp(int value){return Math.max(0,Math.min(MAX,value));}
    private static String form(CompoundTag tag) {
        String value=tag.getString("form");
        return value.equals("carapace")||value.equals("talons")?value:"contained";
    }
    private static void require(ServerPlayer player) {
        if(!CLASS.equals(Progress.load(player).primary))
            throw new IllegalArgumentException("Awaken as Simbiote before using its anatomy.");
        if(!player.isAlive()||player.isSpectator())
            throw new IllegalArgumentException("A living, corporeal host is required.");
    }
    private static void spend(CompoundTag tag,int biomass,int strain) {
        if(tag.getInt("biomass")<biomass) throw new IllegalArgumentException("Insufficient biomass.");
        if(tag.getInt("strain")+strain>MAX) throw new IllegalArgumentException("Biological strain is too high. Retract and recover.");
        tag.putInt("biomass",tag.getInt("biomass")-biomass);
        tag.putInt("strain",clamp(tag.getInt("strain")+strain));
    }
    private static void cue(ServerPlayer player,float pitch){
        player.serverLevel().playSound(null,player.blockPosition(),SoundEvents.SLIME_BLOCK_PLACE,SoundSource.PLAYERS,.6f,pitch);
        player.serverLevel().sendParticles(ParticleTypes.MYCELIUM,player.getX(),player.getY()+1,player.getZ(),12,.35,.55,.35,.02);
    }
    public static String manage(ServerPlayer player,String operation){return manage(player,operation,"");}
    public static String manage(ServerPlayer player,String operation,String value){
        if("choose".equals(operation)){
            Progress p=Progress.load(player);
            if(!p.primary.isEmpty())throw new IllegalArgumentException("You have already chosen a primary Calling.");
            p.primary=CLASS;p.points=Math.max(1,p.points);p.save(player);
            write(player,read(player));
            ProgressSync.send(player);
            cue(player,.72f);
            return "The Other Flesh awakens. Your body is no longer a fixed form.";
        }
        require(player);
        if("mimic_begin".equals(operation))return SimbioteMimicryCalibration.begin(player);
        if("mimic_cancel".equals(operation))return SimbioteMimicryCalibration.cancel(player);
        if("invasion_begin".equals(operation))return SimbioteInvasion.begin(player);
        if("invasion_cancel".equals(operation))return SimbioteInvasion.cancel(player);
        if("invasion_choose".equals(operation)){
            int tactic;
            try{tactic=Integer.parseInt(value);}catch(NumberFormatException ex){
                throw new IllegalArgumentException("Choose laboratory probe 0, 1 or 2.");
            }
            return SimbioteInvasion.choose(player,tactic);
        }
        if("recon_begin".equals(operation))return SimbioteReconstruction.begin(player);
        if("recon_cancel".equals(operation))return SimbioteReconstruction.cancel(player);
        if("recon_seal".equals(operation))return SimbioteReconstruction.seal(player);
        if("recon_intervene".equals(operation)){
            int procedure;
            try{procedure=Integer.parseInt(value);}catch(NumberFormatException ex){
                throw new IllegalArgumentException("Choose reconstruction intervention 0, 1 or 2.");
            }
            return SimbioteReconstruction.intervene(player,procedure);
        }
        if("stability_begin".equals(operation))return SimbioteStabilization.begin(player);
        if("stability_advance".equals(operation))return SimbioteStabilization.advance(player);
        if("stability_tune".equals(operation)){
            int valve;
            try{valve=Integer.parseInt(value);}catch(NumberFormatException ex){
                throw new IllegalArgumentException("Specify organ valve 0, 1 or 2.");
            }
            return SimbioteStabilization.tune(player,valve);
        }
        if("morph_begin".equals(operation))return SimbioteMorphogenesis.begin(player);
        if("morph_seal".equals(operation))return SimbioteMorphogenesis.seal(player);
        if("morph_test".equals(operation))return SimbioteMorphogenesis.test(player);
        if("morph_change".equals(operation)){
            int slot;
            try{slot=Integer.parseInt(value);}catch(NumberFormatException ex){throw new IllegalArgumentException("Specify an anatomy component from 0 to 2.");}
            return SimbioteMorphogenesis.change(player,slot);
        }
        if("observe".equals(operation))return SimbioteResearch.observe(player);
        if("weave_begin".equals(operation))return SimbioteResearch.start(player);
        if("weave_seal".equals(operation))return SimbioteResearch.seal(player);
        if("weave_rotate".equals(operation)){
            int gate;
            try{gate=Integer.parseInt(value);}catch(NumberFormatException ex){throw new IllegalArgumentException("Specify neural gate 0, 1, or 2.");}
            return SimbioteResearch.rotate(player,gate);
        }
        if("evolve".equals(operation)){
            Progress p=Progress.load(player);
            if(!p.archetype.isBlank())throw new IllegalArgumentException("This host has already chosen an evolution.");
            if(!SimbioteResearch.canEvolve(player))throw new IllegalArgumentException("Complete two distinct neural imprints before evolving.");
            if(SimbioteDesign.PATHS.stream().noneMatch(path->path.id().equals(value)))
                throw new IllegalArgumentException("Unknown Simbiote evolution.");
            p.archetype=value;
            p.save(player);
            ProgressSync.send(player);
            cue(player,.52f);
            return "Your biology commits to "+value.replace('_',' ')+". This evolution is exclusive.";
        }
        if("integrate".equals(operation)){
            Progress p=Progress.load(player);
            String message=SimbioteSkillRules.unlock(p,value);
            p.save(player);
            ProgressSync.send(player);
            cue(player,.84f);
            return message;
        }
        if(SimbioteSkillRules.skill(operation)!=null){
            var skill=SimbioteSkillRules.skill(operation);
            if(SimbioteSkillRules.ULTIMATE_SKILLS.contains(skill))return SimbioteUltimateSkills.cast(player,operation);
            if(SimbioteSkillRules.FOURTH_SKILLS.contains(skill))return SimbioteFourthSkills.cast(player,operation);
            if(SimbioteSkillRules.THIRD_SKILLS.contains(skill))return SimbioteThirdSkills.cast(player,operation);
            return SimbioteSkillRules.SECOND_SKILLS.contains(skill)
                ?SimbioteSecondSkills.cast(player,operation):SimbioteSkillsRuntime.cast(player,operation);
        }
        CompoundTag tag=read(player);
        long now=player.serverLevel().getGameTime();
        String message;
        switch(operation){
            case "retract" -> {
                tag.putString("form","contained");
                tag.putLong("creepUntil",0);
                tag.putLong("infectionUntil",0);
                tag.putLong("seedUntil",0);
                tag.putLong("tendonUntil",0);
                tag.putLong("splitUntil",0);
                tag.putLong("scentUntil",0);
                tag.putLong("marrowGuardUntil",0);
                SimbioteThirdSkills.clearTransient(tag);
        SimbioteFourthSkills.clearTransient(tag);
        SimbioteUltimateSkills.clearTransient(tag);
        tag.putLong("carrierUntil",0);
                message="The organism retracts its external anatomy, filaments and temporary sensory tissue.";
                cue(player,.92f);
            }
            case "carapace","talons" -> {
                if(now<tag.getLong("nextMorph"))throw new IllegalArgumentException("Tissue needs a moment to resettle.");
                if(operation.equals(form(tag))){
                    tag.putString("form","contained");
                    message="The extruded anatomy retracts.";
                }else{
                    spend(tag,8,8);
                    tag.putString("form",operation);
                    message=operation.equals("carapace")?"Reactive carapace unfurls around your body.":"Talons emerge from your forearms.";
                }
                tag.putLong("nextMorph",now+16);
                cue(player,operation.equals("carapace")?.65f:.82f);
            }
            case "tendril" -> {
                if(now<tag.getLong("nextTendril"))throw new IllegalArgumentException("Tendon recoil is recovering.");
                HitResult hit=player.pick(18.0d,0.0f,false);
                if(!(hit instanceof BlockHitResult block)||hit.getType()!=HitResult.Type.BLOCK)
                    throw new IllegalArgumentException("Aim at a visible solid surface within 18 blocks.");
                Vec3 offset=block.getLocation().subtract(player.position());
                if(offset.lengthSqr()<2.0d||offset.lengthSqr()>19.0d*19.0d)
                    throw new IllegalArgumentException("The tendon needs a reachable anchor.");
                spend(tag,12,14);
                Vec3 impulse=offset.normalize().scale(1.05d);
                player.setDeltaMovement(player.getDeltaMovement().scale(.20d).add(impulse.x,impulse.y+.2d,impulse.z));
                player.hurtMarked=true;
                player.fallDistance=0;
                tag.putLong("nextTendril",now+40);
                cue(player,1.17f);
                message="Sinew anchors to the surface and hurls you forward.";
            }
            case "creep" -> {
                if(now<tag.getLong("nextCreep"))throw new IllegalArgumentException("Creep tissue is still recovering.");
                BlockPos anchor=player.blockPosition();
                if(!player.onGround()||!player.serverLevel().getBlockState(anchor.below()).blocksMotion())
                    throw new IllegalArgumentException("Stand on a solid surface to spread your creep.");
                spend(tag,16,12);
                tag.putString("creepDimension",player.level().dimension().location().toString());
                tag.putInt("creepX",anchor.getX());tag.putInt("creepY",anchor.getY());tag.putInt("creepZ",anchor.getZ());
                tag.putLong("creepUntil",now+240);
                tag.putLong("nextCreep",now+280);
                tag.putLong("nextSense",0);
                cue(player,.53f);
                message="A temporary sensory membrane spreads across nearby ground.";
            }
            case "recover" -> {
                if(now<tag.getLong("nextRecover"))throw new IllegalArgumentException("The digestive organ needs more time.");
                if(!player.onGround()||player.getFoodData().getFoodLevel()<8)
                    throw new IllegalArgumentException("Rest on solid ground with at least eight hunger points.");
                if(tag.getInt("biomass")>=MAX&&tag.getInt("strain")==0)
                    throw new IllegalArgumentException("Your organism is already fully restored.");
                player.getFoodData().setFoodLevel(player.getFoodData().getFoodLevel()-2);
                tag.putInt("biomass",clamp(tag.getInt("biomass")+20));
                tag.putInt("strain",clamp(tag.getInt("strain")-12));
                tag.putLong("nextRecover",now+160);
                cue(player,.60f);
                message="The organism converts nourishment into biomass and settles its tissue.";
            }
            default -> throw new IllegalArgumentException("Unknown Simbiote operation.");
        }
        write(player,tag);
        return message;
    }
    public static View view(ServerPlayer player){
        boolean active=CLASS.equals(Progress.load(player).primary);
        CompoundTag tag=read(player);
        long now=player.serverLevel().getGameTime();
        boolean creep=active && tag.getLong("creepUntil")>now
            &&player.level().dimension().location().toString().equals(tag.getString("creepDimension"));
        int seconds=creep?(int)Math.min(600,Math.max(0,(tag.getLong("creepUntil")-now+19)/20)):0;
        String status=!active?"Dormant — choose Simbiote to awaken."
            :form(tag).equals("contained")?"Contained — anatomy ready."
            :"carapace".equals(form(tag))?"Emerged — reactive carapace.":"Emerged — predatory talons.";
        boolean ultimate=active && tag.getLong("ultimateUntil")>now &&
                player.level().dimension().location().toString().equals(tag.getString("ultimateDimension"));
        int ultimateSeconds=ultimate?(int)Math.max(0,(tag.getLong("ultimateUntil")-now+19)/20):0;
        String skill=ultimate?tag.getString("ultimateSkill"):"";
        String mode=ultimate?tag.getString("ultimateMode"):"";
        return new View(active,clamp(tag.getInt("biomass")),clamp(tag.getInt("strain")),form(tag),creep,seconds,
                        tag.getInt("sensedHostiles"),ultimate?"Apex organism: "+skill.replace('_',' ')+" · "+mode.replace('_',' '):status,
                        skill,mode,ultimateSeconds);
    }
    public static float mitigate(ServerPlayer player,float amount){
        if(amount<=0||!CLASS.equals(Progress.load(player).primary))return amount;
        CompoundTag tag=read(player);
        if(!"carapace".equals(form(tag)))return amount;
        if(tag.getInt("biomass")<3||tag.getInt("strain")>95){
            tag.putString("form","contained");write(player,tag);return amount;
        }
        spend(tag,3,2);write(player,tag);
        player.serverLevel().sendParticles(ParticleTypes.MYCELIUM,player.getX(),player.getY()+1,player.getZ(),6,.2,.4,.2,.01);
        return amount*.70f;
    }
    public static float strike(ServerPlayer player,LivingEntity target,float amount){
        if(amount<=0||target==player||!CLASS.equals(Progress.load(player).primary))return amount;
        CompoundTag tag=read(player);
        if(!"talons".equals(form(tag))||tag.getInt("biomass")<2||tag.getInt("strain")>95)return amount;
        spend(tag,2,2);write(player,tag);
        player.serverLevel().sendParticles(ParticleTypes.MYCELIUM,target.getX(),target.getY()+target.getBbHeight()*.6,target.getZ(),7,.3,.3,.3,.01);
        return amount+2.0f;
    }
    public static void tick(ServerPlayer player){
        if(player.tickCount%20!=0||!CLASS.equals(Progress.load(player).primary))return;
        CompoundTag tag=read(player);
        long now=player.serverLevel().getGameTime();
        if(tag.getInt("strain")>0)tag.putInt("strain",clamp(tag.getInt("strain")-2));
        if(player.tickCount%60==0 && player.getFoodData().getFoodLevel()>=6)
            tag.putInt("biomass",clamp(tag.getInt("biomass")+2));
        if(player.tickCount%80==0&&!form(tag).equals("contained")){
            if(tag.getInt("biomass")>0)tag.putInt("biomass",tag.getInt("biomass")-1);
            else tag.putString("form","contained");
        }
        if(!form(tag).equals("contained"))
            player.serverLevel().sendParticles(ParticleTypes.MYCELIUM,player.getX(),player.getY()+1,player.getZ(),3,.4,.5,.4,.003);
        boolean creep=tag.getLong("creepUntil")>now
            &&player.level().dimension().location().toString().equals(tag.getString("creepDimension"));
        if(creep){
            BlockPos center=new BlockPos(tag.getInt("creepX"),tag.getInt("creepY"),tag.getInt("creepZ"));
            if(player.distanceToSqr(Vec3.atCenterOf(center))<24*24){
                for(int i=0;i<12;i++){
                    double angle=(now*.047d)+(i*Math.PI/6);
                    double radius=1.2d+(i%3)*1.2d;
                    BlockPos spot=center.offset((int)Math.round(Math.cos(angle)*radius),0,(int)Math.round(Math.sin(angle)*radius));
                    if(player.serverLevel().hasChunkAt(spot)&&player.serverLevel().getBlockState(spot.below()).blocksMotion())
                        player.serverLevel().sendParticles(ParticleTypes.MYCELIUM,spot.getX()+.5d,spot.getY()+.07d,spot.getZ()+.5d,2,.35,.01,.35,.002);
                }
                AABB area=new AABB(center).inflate(5.5d,2.5d,5.5d);
                List<LivingEntity> hostiles=player.serverLevel().getEntitiesOfClass(LivingEntity.class,area,
                        entity->entity.isAlive()&&entity instanceof Enemy);
                tag.putInt("sensedHostiles",Math.min(24,hostiles.size()));
                if(!hostiles.isEmpty()&&now>=tag.getLong("nextSense")){
                    player.displayClientMessage(Component.literal("Creep senses "+hostiles.size()+" hostile presence"+(hostiles.size()==1?"":"s")+" nearby."),true);
                    tag.putLong("nextSense",now+80);
                }
            }else tag.putInt("sensedHostiles",0);
        }else tag.putInt("sensedHostiles",0);
        write(player,tag);
    }
    public static void clearTransient(ServerPlayer player){
        if(!player.getPersistentData().contains(KEY))return;
        CompoundTag tag=read(player);
        tag.putString("form","contained");tag.putLong("creepUntil",0);tag.putInt("sensedHostiles",0);
        // Effects that prime a future encounter must never survive respawn, logout
        // or travel to another dimension. Genetic research and purchased nodes do survive.
        tag.putLong("infectionUntil",0);tag.putString("infectionMode","");
        tag.putLong("maskUntil",0);tag.putString("maskMode","");
        tag.putLong("marrowGuardUntil",0);
        tag.putLong("scentUntil",0);tag.putString("scentMode","");
        tag.putLong("seedUntil",0);tag.putInt("seedEntity",0);tag.putString("seedMode","");
        tag.putLong("tendonUntil",0);tag.putInt("tendonItem",0);tag.putString("tendonMode","");
        tag.putLong("splitUntil",0);tag.putString("splitMode","");
        SimbioteThirdSkills.clearTransient(tag);
        SimbioteFourthSkills.clearTransient(tag);
        SimbioteUltimateSkills.clearTransient(tag);
        tag.putLong("carrierUntil",0);
        write(player,tag);
    }
    public static void copy(ServerPlayer original,ServerPlayer replacement) {
        if(!original.getPersistentData().contains(KEY))return;
        CompoundTag tag=original.getPersistentData().getCompound(KEY).copy();
        replacement.getPersistentData().put(KEY,tag);
        clearTransient(replacement);
    }
    public static void reset(ServerPlayer player){player.getPersistentData().remove(KEY);}
}
