package com.bannerclaim.ascendancy.ability;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import com.bannerclaim.ascendancy.network.VampireVfxPayload;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Vector3f;

/**
 * Visual language of the five Vampire disciplines. All effects are server-driven and
 * use client-native particles, not spawned mobs or per-particle tracking entities.
 * Geometric FX are intentionally capped and pulsed instead of emitted every tick.
 *
 * Scarlet: predation; burgundy/violet: domination; bright red: bloodcraft;
 * smoldering iron: monstrosity; charcoal/blue-gray: shadow.
 */
public final class VampireArtFx {
    private static final DustParticleOptions RED = dust(.92f,.075f,.13f,1.15f);
    private static final DustParticleOptions BLOOD = dust(.43f,.015f,.065f,1.45f);
    private static final DustParticleOptions GLOW = dust(1f,.30f,.22f,.78f);
    private static final DustParticleOptions VIOLET = dust(.53f,.24f,.80f,1.05f);
    private static final DustParticleOptions GOLD = dust(.96f,.68f,.35f,.70f);
    private static final DustParticleOptions SMOKE = dust(.24f,.24f,.29f,1.65f);
    private static final DustParticleOptions MIST = dust(.40f,.48f,.58f,1.40f);
    private static final DustParticleOptions CINDER = dust(.68f,.20f,.12f,1.2f);
    private static final double PI2=Math.PI*2;

    private static DustParticleOptions dust(float r,float g,float b,float size) {
        return new DustParticleOptions(new Vector3f(r,g,b),size);
    }
    private static void dot(ServerLevel level,ParticleOptions particle,Vec3 position) {
        level.sendParticles(particle,position.x,position.y,position.z,1,0,0,0,0);
    }
    public static void ring(ServerLevel level,Vec3 center,double radius,int samples,
                            ParticleOptions ink,long phase) {
        for(int i=0;i<samples;i++) {
            double angle=PI2*i/samples+phase*.09;
            dot(level,ink,center.add(Math.cos(angle)*radius,0,Math.sin(angle)*radius));
        }
    }
    public static void spiral(ServerLevel level,Vec3 center,double radius,double height,
                              int samples,ParticleOptions ink,long phase) {
        for(int i=0;i<samples;i++) {
            double u=(double)i/Math.max(1,samples-1),angle=PI2*(1.5*u)+phase*.14;
            dot(level,ink,center.add(Math.cos(angle)*radius*(1-u*.3),height*u,
                    Math.sin(angle)*radius*(1-u*.3)));
        }
    }
    public static void tether(ServerLevel level,Vec3 start,Vec3 end,boolean bright) {
        Vec3 difference=end.subtract(start);
        double distance=difference.length();
        if(distance<.15||distance>32)return;
        int n=Math.min(12,Math.max(3,(int)(distance*1.3)));
        for(int i=0;i<=n;i++) {
            double t=(double)i/n;
            Vec3 point=start.add(difference.scale(t)).add(0,Math.sin(t*Math.PI)*.17,0);
            dot(level,i%3==0&&bright?GLOW:BLOOD,point);
        }
    }
    /** Small network cue for the matching hand-painted 64px icon, never an AI entity. */
    public static void sprite(ServerPlayer caster,int kind,LivingEntity target,Vec3 staticPoint,int life) {
        int targetId=target!=null?target.getId():-1;
        Vec3 position=staticPoint!=null?staticPoint:target!=null?target.position():caster.position();
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(caster,new VampireVfxPayload(
                caster.getId(),targetId,kind,position.x,position.y,position.z,
                Math.max(0,Math.min(200,life))));
    }
    public static void sprite(ServerPlayer caster,int kind,LivingEntity target,int life) {
        sprite(caster,kind,target,null,life);
    }
    public static void cast(ServerPlayer caster,String skill,LivingEntity target) {
        // One successful cast supplies both its visual effect and spatial audio.
        // Bat Arts has a dedicated multi-phase sound sequence in its controller.
        VampireAudio.cast(caster,skill);
        ServerLevel l=caster.serverLevel();
        Vec3 p=caster.position();
        long tick=l.getGameTime();
        int icon=switch(skill){
            case "predators_leap","hunt_mark","blood_scent"->0;
            case "mesmerize"->1;
            case "blood_drain","blood_sigils"->2;
            case "heart_rupture","monstrous_strength","bloodrush"->3;
            case "shadow_anchor","graveguard"->4;
            case "mist_form"->5;
            case "borrowed_face"->6;
            case "body_possession"->7;
            default->-1;
        };
        if(icon>=0){
            if("shadow_anchor".equals(skill))sprite(caster,icon,null,p,45);
            else sprite(caster,icon,target!=null?target:caster,40);
        }
        switch(skill) {
            case "predators_leap" -> {
                spiral(l,p.add(0,.15,0),.46,1.4,13,RED,tick);
                l.sendParticles(ParticleTypes.CRIT,p.x,p.y+.65,p.z,12,.32,.40,.32,.16);
            }
            case "hunt_mark" -> {
                if(target!=null) {
                    ring(l,target.position().add(0,target.getBbHeight()+.1,0),.49,15,RED,tick);
                    spiral(l,target.position().add(0,.15,0),.45,target.getBbHeight(),9,BLOOD,tick);
                }
            }
            case "blood_scent" -> {
                ring(l,p.add(0,.35,0),2.0,18,RED,tick);
                ring(l,p.add(0,1.0,0),3.25,16,BLOOD,tick);
            }
            case "mesmerize" -> {
                if(target!=null) {
                    Vec3 head=target.position().add(0,target.getBbHeight()*.85,0);
                    ring(l,head,.5,15,VIOLET,tick);
                    ring(l,head,.24,9,GOLD,-tick);
                    tether(l,caster.getEyePosition(),head,true);
                }
            }
            case "borrowed_face" -> {
                spiral(l,p.add(0,.05,0),.50,1.8,14,VIOLET,tick);
                l.sendParticles(ParticleTypes.SMOKE,p.x,p.y+1,p.z,18,.37,.7,.37,.012);
            }
            case "body_possession" -> {
                if(target!=null) {
                    tether(l,caster.getEyePosition(),target.getEyePosition(),true);
                    ring(l,target.getEyePosition(),.49,15,VIOLET,tick);
                }
            }
            case "blood_drain" -> {
                if(target!=null)tether(l,caster.getEyePosition(),target.getEyePosition(),true);
                spiral(l,p.add(0,.1,0),.40,1.4,11,RED,tick);
            }
            case "blood_sigils" -> {
                if(target!=null)sigil(l,target,tick);
            }
            case "heart_rupture" -> {
                if(target!=null) {
                    Vec3 heart=target.position().add(0,target.getBbHeight()*.58,0);
                    ring(l,heart,1.2,22,RED,tick);
                    ring(l,heart,.6,14,GLOW,-tick);
                    l.sendParticles(ParticleTypes.DAMAGE_INDICATOR,heart.x,heart.y,heart.z,15,.45,.55,.45,.22);
                }
            }
            case "monstrous_strength" -> {
                spiral(l,p.add(0,.05,0),.6,1.9,13,CINDER,tick);
                l.sendParticles(ParticleTypes.CRIT,p.x,p.y+1,p.z,10,.35,.45,.35,.1);
            }
            case "bloodrush" -> {
                ring(l,p.add(0,.15,0),.9,13,CINDER,tick);
                l.sendParticles(ParticleTypes.LARGE_SMOKE,p.x,p.y+.8,p.z,11,.45,.35,.45,.025);
            }
            case "graveguard" -> ring(l,p.add(0,.10,0),1.4,18,BLOOD,tick);
            case "bat_form" -> spiral(l,p.add(0,.15,0),.7,2,15,BLOOD,tick);
            case "mist_form" -> {
                ring(l,p.add(0,.15,0),1.2,16,MIST,tick);
                l.sendParticles(ParticleTypes.CLOUD,p.x,p.y+.95,p.z,23,.52,.8,.52,.008);
            }
            case "shadow_anchor" -> anchor(l,p,tick);
            default -> { }
        }
    }
    public static void mark(ServerLevel l,LivingEntity victim,long tick) {
        Vec3 head=victim.position().add(0,victim.getBbHeight()+.16,0);
        ring(l,head,.38,9,RED,tick);
        dot(l,GLOW,head);
    }
    public static void sigil(ServerLevel l,LivingEntity victim,long tick) {
        Vec3 head=victim.position().add(0,victim.getBbHeight()+.23,0);
        ring(l,head,.52,12,RED,tick);
        ring(l,head,.32,8,BLOOD,-tick);
        for(int i=0;i<4;i++) {
            double a=i*Math.PI*.5+tick*.12;
            dot(l,GLOW,head.add(Math.cos(a)*.38,-.11,Math.sin(a)*.38));
        }
    }
    public static void anchor(ServerLevel l,Vec3 p,long tick) {
        ring(l,p.add(0,.07,0),.80,16,VIOLET,tick);
        ring(l,p.add(0,.11,0),.49,12,SMOKE,-tick);
        for(int i=0;i<4;i++){
            double a=tick*.05+i*Math.PI*.5;
            dot(l,VIOLET,p.add(Math.cos(a)*.68,.28+Math.sin(tick*.09+i)*.12,Math.sin(a)*.68));
        }
    }
    public static void mist(ServerLevel l,Vec3 p,long tick) {
        l.sendParticles(ParticleTypes.CLOUD,p.x,p.y+.75,p.z,8,.40,.58,.40,.007);
        l.sendParticles(ParticleTypes.SMOKE,p.x,p.y+.8,p.z,4,.38,.60,.38,.006);
        spiral(l,p.add(0,.06,0),.4,1.4,6,MIST,tick);
    }
    public static void glamour(ServerLevel l,Vec3 p,long tick) {
        spiral(l,p.add(0,.05,0),.38,1.55,7,VIOLET,tick);
        l.sendParticles(ParticleTypes.SMOKE,p.x,p.y+.9,p.z,4,.3,.6,.3,.005);
    }
    public static void rush(ServerLevel l,Vec3 p,Vec3 motion) {
        Vec3 behind=p.subtract(motion.normalize().scale(.6));
        l.sendParticles(ParticleTypes.SMOKE,behind.x,behind.y+.6,behind.z,5,.25,.4,.25,.022);
        l.sendParticles(ParticleTypes.CRIMSON_SPORE,behind.x,behind.y+.3,behind.z,9,.27,.32,.27,.045);
    }
    public static void landing(ServerLevel l,Vec3 p,long tick) {
        ring(l,p.add(0,.1,0),1.65,19,RED,tick);
        ring(l,p.add(0,.2,0),.85,13,CINDER,-tick);
    }
    /** Spatial tells track the same origin, path and radius used by server mechanics. */
    static void technique(ServerPlayer caster,String shape,Vec3 start,Vec3 end,double radius,boolean impact){
        ServerLevel level=caster.serverLevel();
        long time=level.getGameTime();
        ParticleOptions ink=switch(shape){
            case "gaze","shadow" -> VIOLET;
            case "omen" -> GOLD;
            case "terror","blade" -> CINDER;
            case "court","sigil" -> BLOOD;
            default -> RED;
        };
        if(end!=null){
            Vec3 line=end.subtract(start);
            if(line.lengthSqr()>32*32)return;
            int count=Math.min(16,Math.max(5,(int)(line.length()*2)));
            Vec3 side=new Vec3(-line.z,0,line.x).normalize();
            for(int i=0;i<=count;i++){
                double progress=(double)i/count;
                double wave=Math.sin(progress*PI2+time*.35)*radius*.19;
                Vec3 point=start.add(line.scale(progress)).add(side.scale(wave));
                dot(level,i%4==0?GLOW:ink,point);
                if(impact&&i%2==0)dot(level,ink,point.add(side.scale(-wave*2)).add(0,.23,0));
            }
        }else{
            int count=Math.min(25,Math.max(9,(int)(radius*5)));
            if("heart".equals(shape)||"blade".equals(shape)){
                spiral(level,start,radius,impact?1.1:.55,count,ink,time);
                ring(level,start.add(0,.2,0),radius*.62,9,impact?GLOW:ink,-time);
            }else ring(level,start.add(0,.16,0),radius,count,ink,time);
        }
        if(impact){
            int glyph=switch(shape){
                case "heart" -> 8;
                case "gaze" -> 9;
                case "sigil" -> 10;
                case "shadow" -> 11;
                case "court" -> 12;
                case "terror" -> 13;
                case "blade" -> 14;
                case "omen" -> 15;
                default -> -1;
            };
            if(glyph>=0)sprite(caster,glyph,null,start,18);
            level.sendParticles(ParticleTypes.CRIMSON_SPORE,start.x,start.y+.25,start.z,10,.32,.29,.32,.035);
            level.playSound(null,start.x,start.y,start.z,
                    "heart".equals(shape)?net.minecraft.sounds.SoundEvents.WARDEN_HEARTBEAT:
                    "gaze".equals(shape)||"omen".equals(shape)?net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_CHIME:
                    net.minecraft.sounds.SoundEvents.PLAYER_ATTACK_SWEEP,
                    net.minecraft.sounds.SoundSource.PLAYERS,.6f,"terror".equals(shape)?.63f:1.05f);
        }
    }
    public static void nightDive(ServerLevel l,Vec3 p,long tick) {
        ring(l,p.add(0,.08,0),1.35,19,RED,tick);
        ring(l,p.add(0,.12,0),3.25,30,BLOOD,-tick);
        ring(l,p.add(0,.14,0),5.35,40,GLOW,tick);
        l.sendParticles(ParticleTypes.CRIMSON_SPORE,p.x,p.y+.35,p.z,36,2,.55,2,.24);
    }
    /** Speed streak density rises with actual slam velocity. */
    public static void slamTrail(ServerLevel level,Vec3 position,Vec3 velocity,int density) {
        if(velocity.lengthSqr()<.02)return;
        Vec3 trail=velocity.normalize().scale(-1);
        int count=Math.min(28,Math.max(0,density));
        long tick=level.getGameTime();
        for(int i=0;i<count;i++){
            double a=i*2.399963229728653+tick*.17;
            double distance=.18+(i%9)*.22;
            double r=.15+(i%4)*.13;
            Vec3 point=position.add(0,.9,0).add(trail.scale(distance))
                    .add(Math.cos(a)*r,Math.sin(a*1.2)*r,Math.sin(a)*r);
            dot(level,i%4==0?GLOW:RED,point);
        }
        if(tick%4==0)level.sendParticles(ParticleTypes.SMOKE,
                position.x+trail.x*.65,position.y+.7+trail.y*.65,
                position.z+trail.z*.65,Math.max(2,count/4),.25,.35,.25,.02);
    }
    private VampireArtFx() {}
}
