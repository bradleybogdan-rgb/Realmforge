package com.bannerclaim.ascendancy.dragonborn;

import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.ThreadLocalRandom;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.AABB;

/**
 * Sea-dragon continuous discharge. ONE persistent mesh particle per dragon, not an
 * outbound particle jet. Its connected ribbon reaches the hit immediately, forks,
 * and thickens/crackles as the breath remains held.
 */
public final class DragonBreathLightningV16 {
    private static final int ATLAS_LAST = 22;
    private static final double REACH = 48.0;
    private static final Map<DragonCompanion, Bolt> ACTIVE = new WeakHashMap<>();
    private static final Map<DragonCompanion, Long> GROUND_PULSE = new WeakHashMap<>();
    private static final Map<DragonCompanion, Residue> GROUND_ARCS = new WeakHashMap<>();
    private DragonBreathLightningV16() {}

    public static void emit(DragonCompanion dragon, ClientLevel level, Vec3 aim, int ticks) {
        if (dragon == null || level == null || aim == null || aim.lengthSqr() < 0.01) return;
        SpriteSet spriteSet = DragonBreathEffects.sprites;
        if (spriteSet == null) return;
        Vec3 from = CompanionBreath.mouth(dragon);
        Vec3 direction = aim.normalize();
        BlockHitResult hit = CompanionBreath.trace(dragon, from, from.add(direction.scale(REACH)));
        Vec3 end = hit.getLocation();
        boolean struck = hit.getType() == HitResult.Type.BLOCK;
        double strength = intensity(ticks);
        Bolt beam = ACTIVE.get(dragon);
        if (beam == null || !beam.isAlive() || beam.clientLevel() != level) {
            beam = new Bolt(level, from, end, spriteSet);
            Minecraft.getInstance().particleEngine.add(beam);
            ACTIVE.put(dragon, beam);
        }
        beam.refresh(from, end, ticks, strength);
        // Reliability layer: the central electrical channel must be visible even when
        // a graphics mod does not draw our long custom ribbon. These are NOT jets:
        // the entire mouth-to-hit path appears in the same tick, without travel.
        pulseVisibleTrunk(level, from, end, spriteSet, (float)strength, ticks);
        if (struck) {
            long now = level.getGameTime();
            Long prev = GROUND_PULSE.get(dragon);
            // An initial flash; then periodic crackles, not a new explosion every tick.
            if (prev == null || now < prev || now - prev >= 8) {
                GROUND_PULSE.put(dragon, now);
                Minecraft.getInstance().particleEngine.add(new Residue(level, end, spriteSet, false, (float)strength));
                Residue ground = GROUND_ARCS.get(dragon);
                if (ground == null || !ground.isAlive() || ground.clientLevel() != level || ground.distanceSqr(end) > 16) {
                    ground = new Residue(level, end.add(0,0.035,0), spriteSet, true, (float)strength);
                    Minecraft.getInstance().particleEngine.add(ground);
                    GROUND_ARCS.put(dragon, ground);
                } else {
                    ground.refreshGround(end.add(0,0.035,0), (float)strength);
                }
            }
        }
    }

    private static void pulseVisibleTrunk(ClientLevel level, Vec3 from, Vec3 end,
                                         SpriteSet sprites, float strength, int ticks) {
        Vec3 delta=end.subtract(from);
        double length=Math.sqrt(delta.lengthSqr());
        if(length<.2) return;
        Vec3 axis=delta.scale(1.0/length);
        Vec3 side=CompanionBreath.crosswind(axis).normalize();
        if(side.lengthSqr()<.001) side=new Vec3(1,0,0);
        Vec3 up=axis.cross(side).normalize();
        int steps=Math.min(112,Math.max(1,(int)Math.ceil(length/.52)));
        double phase=level.getGameTime()*1.37 + ticks*.21;
        for(int i=0;i<=steps;i++) {
            double t=i/(double)steps;
            double envelope=Math.sin(Math.PI*t);
            double bend=Math.sin(i*1.69+phase)*.17 + Math.cos(i*.91+phase*1.3)*.11;
            Vec3 pos=from.add(axis.scale(t*length))
               .add(side.scale(envelope*bend))
               .add(up.scale(envelope*.11*Math.sin(i*2.19+phase)));
            // Slightly larger blue halo every other segment, compact bright white
            // segments at all positions. Both use the proven vanilla billboard path.
            if(i%2==0) Minecraft.getInstance().particleEngine.add(
                new TrunkSpark(level,pos,sprites.get(20,ATLAS_LAST),
                    .56f+.38f*strength, .70f, .70f, .91f, 1f));
            Minecraft.getInstance().particleEngine.add(
                new TrunkSpark(level,pos,sprites.get(19,ATLAS_LAST),
                    .24f+.27f*strength, 1f, .91f, .99f, 1f));
        }
    }

    /** Built-in particle rendering fallback for the white-hot instantaneous trunk. */
    static final class TrunkSpark extends TextureSheetParticle {
        TrunkSpark(ClientLevel level, Vec3 at,
                   net.minecraft.client.renderer.texture.TextureAtlasSprite texture,
                   float radius, float alpha, float red,float green,float blue) {
            super(level, at.x, at.y, at.z);
            this.hasPhysics=false;
            this.setLifetime(3);
            this.quadSize=radius;
            this.setSprite(texture);
            this.setAlpha(alpha);
            this.rCol=red;this.gCol=green;this.bCol=blue;
        }
        @Override public ParticleRenderType getRenderType() {return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;}
        @Override protected int getLightColor(float partial) {return 15728880;}
        @Override public void tick() {super.tick(); if (age>1) this.setAlpha(.35f);}
    }

    static double intensity(int ticks) {
        // Reach target on first tick. Channel takes ~1.5s to reach full visual power.
        return 0.24 + 0.76 * Math.min(1.0, Math.max(0,ticks-1) / 30.0);
    }

    /** A single connected lightning trunk with a small number of branching arcs. */
    static final class Bolt extends TextureSheetParticle {
        private final SpriteSet atlas;
        private Vec3 source, target;
        private double power;
        private int channelTicks;
        private long lastRefresh;
        private final long seed;

        Bolt(ClientLevel level, Vec3 from, Vec3 to, SpriteSet atlas) {
            super(level, from.x, from.y, from.z);
            this.atlas = atlas;
            this.source=from;
            this.target=to;
            this.seed=ThreadLocalRandom.current().nextLong();
            this.power=.25;
            this.lastRefresh=level.getGameTime();
            this.hasPhysics=false;
            this.setLifetime(8);
            this.setSprite(atlas.get(19, ATLAS_LAST));
            this.setSize(.02f,.02f);
        }

        ClientLevel clientLevel(){ return level; }

        void refresh(Vec3 from, Vec3 to, int channelTicks, double power) {
            this.xo=this.x; this.yo=this.y; this.zo=this.z;
            this.x=from.x; this.y=from.y; this.z=from.z;
            this.source=from;
            this.target=to;
            this.channelTicks=channelTicks;
            this.power=power;
            this.age=0;
            this.lastRefresh=level.getGameTime();
        }

        /** The bolt covers a long world-space line, not just the emitter at the mouth.
         * NeoForge frustum culling must see the entire segment. */
        @Override public AABB getRenderBoundingBox(float partial) {
            if (source == null || target == null) return super.getRenderBoundingBox(partial);
            return new AABB(source, target).inflate(7.0);
        }

        @Override public ParticleRenderType getRenderType() { return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT; }
        @Override protected int getLightColor(float partial) { return 15728880; }
        @Override public void tick() {
            if (level.getGameTime()-lastRefresh>4) { this.remove();return; }
            super.tick();
        }

        @Override public void render(VertexConsumer v, Camera camera, float partial) {
            if(source==null||target==null) return;
            Vec3 segment=target.subtract(source);
            double length=Math.sqrt(segment.lengthSqr());
            if(length<.2) return;
            Vec3 axis=segment.scale(1.0/length);
            Vec3 tangent=CompanionBreath.crosswind(axis).normalize();
            if(tangent.lengthSqr()<.001) tangent=new Vec3(1,0,0);
            Vec3 normal=axis.cross(tangent).normalize();
            Vec3 cam=camera.getPosition();
            int pieces=Math.max(4,Math.min(75,(int)Math.ceil(length / .72)));
            double amplitude = (0.06 + power*.19);
            long phase=(level.getGameTime()*13 + (seed & 0xffff));
            Vec3[] spine=new Vec3[pieces+1];
            for(int i=0;i<=pieces;i++) {
                double t=i/(double)pieces;
                double bend = Math.sin(i*2.41+phase*.73) *.65 + Math.sin(i*1.13+phase*.27)*.35;
                double bend2= Math.cos(i*1.91+phase*.63);
                double envelope=Math.sin(Math.PI*t);
                spine[i]=source.add(axis.scale(length*t))
                  .add(tangent.scale(amplitude*bend*envelope))
                  .add(normal.scale(amplitude*.8*bend2*envelope));
            }
            // Glow and core are rendered as two different-width passes along the SAME
            // continuous topology, so no disconnected sprite chain forms the beam.
            float core=(float)(0.58 + 0.96*power);
            for(int i=0;i<pieces;i++) {
                float pulse=(float)(.89+.11*Math.sin(i*.84+phase*.22));
                ribbon(v,cam,spine[i],spine[i+1],core*2.65f*pulse,atlas.get(20,ATLAS_LAST),
                       0.19f,0.67f,1.0f,(float)(.78+.20*power));
                solidRibbon(v,cam,spine[i],spine[i+1],core*pulse,atlas.get(19,ATLAS_LAST),
                       0.95f,1.0f,1.0f,1.0f);
            }
            // Short, rapidly re-forking electrical chatter increases with channel age.
            int branches=2 + (int)Math.floor(power*11.0);
            for(int b=0;b<branches;b++) {
                int start=(int)(1+(pieces-3)*hash(b,phase,seed));
                Vec3 root=spine[start];
                double reach=(1.1+4.3*power)*(0.55+hash(b+19,phase,seed));
                double sign=hash(b+31,phase,seed)>.5?1:-1;
                Vec3 tip=root.add(axis.scale(reach*.35)).add(tangent.scale(sign*reach*.62))
                         .add(normal.scale((hash(b+37,phase,seed)-.5)*reach));
                Vec3 elbow=root.add(tip.subtract(root).scale(.46))
                         .add(tangent.scale((hash(b+41,phase,seed)-.5)*.65));
                ribbon(v,cam,root,elbow,core*.30f,atlas.get(19,ATLAS_LAST),.28f,.77f,1f,.84f);
                ribbon(v,cam,elbow,tip,core*.17f,atlas.get(19,ATLAS_LAST),.22f,.70f,1f,.65f);
            }
        }
        private static double hash(int n,long time,long seed) {
            long x=seed ^ ((long)n*0x9e3779b97f4a7c15L) ^ (time*0xbf58476d1ce4e5b9L);
            x^=x>>>30; x*=0xbf58476d1ce4e5b9L; x^=x>>>27;
            return ((x>>>11)&((1L<<53)-1))/(double)(1L<<53);
        }
    }

    static void ribbon(VertexConsumer v, Vec3 camera, Vec3 p, Vec3 q, float width,
                       net.minecraft.client.renderer.texture.TextureAtlasSprite s,
                       float red,float green,float blue,float alpha) {
        Vec3 along=q.subtract(p).normalize();
        Vec3 mid=p.add(q).scale(.5);
        Vec3 toward=camera.subtract(mid);
        Vec3 side=along.cross(toward).normalize();
        if(side.lengthSqr()<.001)side=along.cross(new Vec3(0,1,0)).normalize();
        if(side.lengthSqr()<.001)side=new Vec3(1,0,0);
        Vec3 o=side.scale(width*.5);
        Vec3 a=p.add(o).subtract(camera), b=p.subtract(o).subtract(camera);
        Vec3 c=q.subtract(o).subtract(camera), d=q.add(o).subtract(camera);
        float u0=s.getU0(),u1=s.getU1(),v0=s.getV0(),v1=s.getV1();
        vertex(v,a,u0,v0,red,green,blue,alpha);
        vertex(v,b,u0,v1,red,green,blue,alpha);
        vertex(v,c,u1,v1,red,green,blue,alpha);
        vertex(v,d,u1,v0,red,green,blue,alpha);
        // Matching reversed winding prevents the long main trunk being culled from the opposite side.
        vertex(v,d,u1,v0,red,green,blue,alpha);
        vertex(v,c,u1,v1,red,green,blue,alpha);
        vertex(v,b,u0,v1,red,green,blue,alpha);
        vertex(v,a,u0,v0,red,green,blue,alpha);
    }
    // Sample a *single bright opaque core texel* instead of mapping a full soft-edge
    // sprite independently to every short segment. The old mapping introduced a
    // transparent gap at every segment joint, effectively erasing the 48-block bolt.
    static void solidRibbon(VertexConsumer v,Vec3 camera,Vec3 p,Vec3 q,float width,
              net.minecraft.client.renderer.texture.TextureAtlasSprite sprite,
              float red,float green,float blue,float alpha) {
        Vec3 along=q.subtract(p).normalize();
        Vec3 mid=p.add(q).scale(.5);
        Vec3 side=along.cross(camera.subtract(mid)).normalize();
        if (side.lengthSqr()<.001) side=along.cross(new Vec3(0,1,0)).normalize();
        if (side.lengthSqr()<.001) side=new Vec3(1,0,0);
        Vec3 o=side.scale(width*.5);
        Vec3 a=p.add(o).subtract(camera),b=p.subtract(o).subtract(camera);
        Vec3 c=q.subtract(o).subtract(camera),d=q.add(o).subtract(camera);
        float u=(sprite.getU0()+sprite.getU1())*.5f;
        float vv=(sprite.getV0()+sprite.getV1())*.5f;
        vertex(v,a,u,vv,red,green,blue,alpha);
        vertex(v,b,u,vv,red,green,blue,alpha);
        vertex(v,c,u,vv,red,green,blue,alpha);
        vertex(v,d,u,vv,red,green,blue,alpha);
        vertex(v,d,u,vv,red,green,blue,alpha);
        vertex(v,c,u,vv,red,green,blue,alpha);
        vertex(v,b,u,vv,red,green,blue,alpha);
        vertex(v,a,u,vv,red,green,blue,alpha);
    }
    private static void vertex(VertexConsumer v,Vec3 p,float u,float vv,float red,float green,float blue,float alpha) {
        v.addVertex((float)p.x,(float)p.y,(float)p.z)
           .setUv(u,vv).setColor((int)(red*255),(int)(green*255),(int)(blue*255),(int)(alpha*255))
           .setLight(15728880);
    }

    static final class Residue extends TextureSheetParticle {
        final boolean ground;
        final float strength;
        Residue(ClientLevel level,Vec3 p,SpriteSet sprites,boolean ground,float strength) {
            super(level,p.x,p.y,p.z);
            this.ground=ground; this.strength=strength;
            this.hasPhysics=false;
            this.setLifetime(ground ? 200 : 9);
            this.setSprite(sprites.get(ground?22:21,ATLAS_LAST));
            this.quadSize=ground ? 2.0f+strength*2.0f : 1.3f+strength*1.3f;
            this.setAlpha(ground ? .74f : 1f);
        }
        ClientLevel clientLevel(){ return level; }
        double distanceSqr(Vec3 pos){
            double dx=x-pos.x,dy=y-pos.y,dz=z-pos.z;
            return dx*dx+dy*dy+dz*dz;
        }
        void refreshGround(Vec3 pos,float amount){
            if (!ground) return;
            this.xo=x;this.yo=y;this.zo=z;
            this.x=pos.x;this.y=pos.y;this.z=pos.z;
            this.age=0;
            this.quadSize=2.0f+amount*2.0f;
        }
        @Override public ParticleRenderType getRenderType(){return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;}
        @Override protected int getLightColor(float partial){return 15728880;}
        @Override public void tick(){super.tick();
            float t=age/(float)Math.max(1,lifetime);
            this.setAlpha((ground?.70f:1f) * (ground ? (1f-.72f*t) : (1f-t)*(1f-t)));
            if(!ground) this.quadSize*=1.045f;
        }
        @Override public void render(VertexConsumer v,Camera camera,float partial){
            if(!ground){super.render(v,camera,partial);return;}
            Vec3 cam=camera.getPosition();double y=this.y+.025;
            double width=this.quadSize;
            Vec3 a=new Vec3(x-width,y,z-width).subtract(cam);
            Vec3 b=new Vec3(x-width,y,z+width).subtract(cam);
            Vec3 c=new Vec3(x+width,y,z+width).subtract(cam);
            Vec3 d=new Vec3(x+width,y,z-width).subtract(cam);
            float u0=this.getU0(),u1=this.getU1(),v0=this.getV0(),v1=this.getV1();
            vertex(v,a,u0,v0,.31f,.82f,1f,alpha);
            vertex(v,b,u0,v1,.31f,.82f,1f,alpha);
            vertex(v,c,u1,v1,.31f,.82f,1f,alpha);
            vertex(v,d,u1,v0,.31f,.82f,1f,alpha);
        }
    }
}
