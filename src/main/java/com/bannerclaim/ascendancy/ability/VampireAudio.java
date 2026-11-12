package com.bannerclaim.ascendancy.ability;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

/**
 * Server-positioned audible signatures for Vampire arts.
 * Uses reliable Minecraft 1.21.1 sound assets with harmonized pitches,
 * not custom client-local sound calls or unregistered OGG files.
 * All loops are explicitly rate-limited by their caller.
 */
public final class VampireAudio {
    private static void play(ServerPlayer player,Vec3 position,SoundEvent sound,
                             SoundSource category,float volume,float pitch) {
        player.serverLevel().playSound(null,BlockPos.containing(position),sound,category,
                Math.max(.0f,Math.min(2f,volume)),Math.max(.5f,Math.min(2f,pitch)));
    }
    private static void bat(ServerPlayer p,Vec3 at,float volume,float pitch) {
        play(p,at,SoundEvents.BAT_TAKEOFF,SoundSource.PLAYERS,volume,pitch);
    }
    private static void wind(ServerPlayer p,Vec3 at,float volume,float pitch) {
        play(p,at,SoundEvents.BREEZE_WHIRL,SoundSource.AMBIENT,volume,pitch);
    }
    /** Called only after a successful Vampire cast via the VFX dispatch.
     * Bat Arts owns its richer start/loop/end cue sequence separately.
     */
    public static void cast(ServerPlayer p,String id) {
        if("bat_form".equals(id))return;
        Vec3 at=p.position();
        switch(id) {
            case "predators_leap","apex_pursuit" -> {
                bat(p,at,.82f,.72f);
                play(p,at,SoundEvents.PHANTOM_FLAP,SoundSource.PLAYERS,.44f,1.20f);
            }
            case "hunt_mark","blood_scent" -> {
                play(p,at,SoundEvents.BAT_AMBIENT,SoundSource.PLAYERS,.55f,.78f);
                wind(p,at,.22f,1.45f);
            }
            case "mesmerize","borrowed_face","body_possession",
                 "crimson_dominion","dominion_of_will" -> {
                play(p,at,SoundEvents.ILLUSIONER_CAST_SPELL,SoundSource.PLAYERS,.64f,.78f);
                bat(p,at,.27f,1.45f);
            }
            case "blood_drain","blood_sigils","heart_rupture",
                 "living_crucible","royal_tribute" -> {
                play(p,at,SoundEvents.ILLUSIONER_CAST_SPELL,SoundSource.PLAYERS,.65f,.58f);
                play(p,at,SoundEvents.BREEZE_WIND_CHARGE_BURST.value(),
                        SoundSource.PLAYERS,.29f,1.22f);
            }
            case "monstrous_strength","bloodrush","graveguard","hemal_construct" -> {
                play(p,at,SoundEvents.PHANTOM_FLAP,SoundSource.PLAYERS,.70f,.69f);
                wind(p,at,.37f,.71f);
            }
            case "mist_form","shadow_anchor","uninvited" -> {
                wind(p,at,.66f,.92f);
                play(p,at,SoundEvents.ILLUSIONER_CAST_SPELL,SoundSource.PLAYERS,.27f,1.55f);
            }
            default -> {
                // Named Ascendancy powers also receive an audible signature.
                play(p,at,SoundEvents.ILLUSIONER_CAST_SPELL,SoundSource.PLAYERS,.48f,1.08f);
                bat(p,at,.18f,1.4f);
            }
        }
    }
    public static void transform(ServerPlayer p,boolean veil) {
        Vec3 at=p.position();
        if(veil){
            // Veil's initial vortex also plays its own dedicated three-part cue.
            // Keep repeated free form toggles lighter than the initial cast.
            bat(p,at,.70f,.93f);
            play(p,at,SoundEvents.ILLUSIONER_CAST_SPELL,SoundSource.PLAYERS,.22f,1.28f);
        }else{
            bat(p,at,.78f,1.28f);
            play(p,at,SoundEvents.ILLUSIONER_CAST_SPELL,SoundSource.PLAYERS,.47f,1.17f);
            wind(p,at,.30f,1.37f);
        }
    }
    public static void reform(ServerPlayer p,boolean veil) {
        Vec3 at=p.position();
        bat(p,at,.50f,1.43f);
        wind(p,at,.27f,veil?1.27f:1.55f);
    }
    public static void slamBuild(ServerPlayer p,float intensity) {
        Vec3 at=p.position();
        play(p,at,SoundEvents.PHANTOM_FLAP,SoundSource.PLAYERS,
                .40f+.35f*intensity,1.25f-.45f*intensity);
        wind(p,at,.26f+.39f*intensity,1.20f-.45f*intensity);
    }
    public static void slamPickup(ServerPlayer p) {
        bat(p,p.position(),.70f,.95f);
        play(p,p.position(),SoundEvents.BREEZE_WIND_CHARGE_BURST.value(),
                SoundSource.PLAYERS,.31f,1.38f);
    }
    public static void slamImpact(ServerPlayer p) {
        Vec3 at=p.position();
        play(p,at,SoundEvents.GENERIC_EXPLODE.value(),SoundSource.PLAYERS,1.25f,.72f);
        play(p,at,SoundEvents.BREEZE_WIND_CHARGE_BURST.value(),
                SoundSource.PLAYERS,1.06f,.80f);
        bat(p,at,.90f,.67f);
    }
    public static void swarmSummon(ServerPlayer p) {
        Vec3 at=p.position();
        bat(p,at,1.00f,.73f);
        play(p,at,SoundEvents.ILLUSIONER_CAST_SPELL,SoundSource.PLAYERS,.56f,1.23f);
        play(p,at,SoundEvents.PHANTOM_FLAP,SoundSource.PLAYERS,.37f,1.54f);
    }
    public static void swarmDismiss(ServerPlayer p) {
        bat(p,p.position(),.55f,1.35f);
        wind(p,p.position(),.24f,1.36f);
    }
    public static void swarmWall(ServerPlayer p) {
        bat(p,p.position(),.42f,.96f);
        play(p,p.position(),SoundEvents.PHANTOM_FLAP,SoundSource.PLAYERS,.35f,1.33f);
    }
    public static void swarmBite(ServerPlayer p,Vec3 target) {
        bat(p,target,.28f,1.72f);
        play(p,target,SoundEvents.PHANTOM_FLAP,SoundSource.HOSTILE,.20f,1.62f);
    }
    public static void swarmAmbient(ServerPlayer p) {
        play(p,p.position(),SoundEvents.BAT_AMBIENT,SoundSource.AMBIENT,.35f,.85f);
    }
    public static void veilStart(ServerPlayer p,Vec3 at) {
        bat(p,at,1.28f,.53f);
        wind(p,at,1.05f,.60f);
        play(p,at,SoundEvents.ILLUSIONER_CAST_SPELL,SoundSource.PLAYERS,.83f,.61f);
    }
    public static void veilLoop(ServerPlayer p,Vec3 at) {
        wind(p,at,.72f,.74f);
        play(p,at,SoundEvents.PHANTOM_FLAP,SoundSource.AMBIENT,.54f,.64f);
        play(p,at,SoundEvents.BAT_AMBIENT,SoundSource.AMBIENT,.30f,.82f);
    }
    public static void veilEnd(ServerPlayer p,Vec3 at) {
        wind(p,at,.45f,1.20f);
        bat(p,at,.70f,1.43f);
    }
    private VampireAudio(){}
}
