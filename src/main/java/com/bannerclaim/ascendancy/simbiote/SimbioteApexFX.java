package com.bannerclaim.ascendancy.simbiote;

import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

/** Bounded, identity-specific in-world VFX/SFX for the five final evolutions.
 * Uses existing 1.21.1 assets; does not create entities, shaders, particles per
 * chunk or a permanent network of external organisms. Custom models are still
 * a separate art/renderer milestone. */
public final class SimbioteApexFX {
    private SimbioteApexFX(){}
    private static ParticleOptions primary(String skill){
        return switch(skill){
            case "apex_mutation"->ParticleTypes.CRIT;
            case "perfect_impostor"->ParticleTypes.REVERSE_PORTAL;
            case "host_assimilation"->ParticleTypes.SPORE_BLOSSOM_AIR;
            case "monstrous_emergence"->ParticleTypes.MYCELIUM;
            case "reconstitution"->ParticleTypes.END_ROD;
            default->ParticleTypes.MYCELIUM;
        };
    }
    private static ParticleOptions secondary(String skill){
        return switch(skill){
            case "apex_mutation"->ParticleTypes.CLOUD;
            case "perfect_impostor"->ParticleTypes.ASH;
            case "host_assimilation"->ParticleTypes.CRIMSON_SPORE;
            case "monstrous_emergence"->ParticleTypes.POOF;
            case "reconstitution"->ParticleTypes.SPORE_BLOSSOM_AIR;
            default->ParticleTypes.MYCELIUM;
        };
    }
    private static SoundEvent sound(String skill){
        return switch(skill){
            case "apex_mutation"->SoundEvents.SLIME_SQUISH;
            case "perfect_impostor"->SoundEvents.SCULK_CLICKING;
            case "host_assimilation"->SoundEvents.SCULK_CATALYST_BLOOM;
            case "monstrous_emergence"->SoundEvents.SLIME_BLOCK_PLACE;
            case "reconstitution"->SoundEvents.SCULK_BLOCK_SPREAD;
            default->SoundEvents.SLIME_BLOCK_PLACE;
        };
    }
    private static void particles(ServerPlayer player,String skill,String mode,boolean activation){
        double x=player.getX(),y=player.getY()+player.getBbHeight()*.55d,z=player.getZ();
        int total=activation?26:5;
        double spread=activation?.65d:.37d;
        // Shape the whole effect around the current body, not a detached entity.
        player.serverLevel().sendParticles(primary(skill),x,y,z,total,spread,.65d,spread,
                activation?.07d:.012d);
        player.serverLevel().sendParticles(secondary(skill),x,y-.15d,z,activation?18:3,
                spread,.4d,spread,activation?.022d:.005d);
        if("aerial".equals(mode) || "scatter".equals(mode)){
            player.serverLevel().sendParticles(ParticleTypes.CLOUD,x,y-.35d,z,
                activation?12:4,.60d,.25d,.60d,.025d);
        }else if("rootspine".equals(mode) || "juggernaut".equals(mode)){
            player.serverLevel().sendParticles(ParticleTypes.MYCELIUM,x,player.getY()+.15d,z,
                activation?18:5,1.15d,.08d,1.15d,.009d);
        }else if("adapted_immunity".equals(mode) || "cocoon".equals(mode)){
            player.serverLevel().sendParticles(ParticleTypes.SPORE_BLOSSOM_AIR,x,y,z,
                activation?15:4,.38d,.65d,.38d,.015d);
        }
    }
    public static void emerge(ServerPlayer player,String skill,String mode){
        particles(player,skill,mode,true);
        float pitch=switch(skill){
            case "apex_mutation"->.52f;
            case "perfect_impostor"->1.21f;
            case "host_assimilation"->.62f;
            case "monstrous_emergence"->.46f;
            case "reconstitution"->.91f;
            default->.80f;
        };
        player.serverLevel().playSound(null,player.blockPosition(),sound(skill),SoundSource.PLAYERS,.77f,pitch);
    }
    public static void sustain(ServerPlayer player,String skill,String mode){
        if(player.tickCount%20!=0)return;
        particles(player,skill,mode,false);
    }
}
