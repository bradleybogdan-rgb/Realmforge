package com.bannerclaim.ascendancy.dragonborn;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.world.phys.Vec3;

/** Narrow, jagged storm strike and crawling polyline ground arcs. Client-only render geometry. */
public final class DragonLightningV19Visual {
    private DragonLightningV19Visual() {}
    private static final double TAU=Math.PI*2.0;
    private static double hash(long seed) {
        long n=seed^(seed>>>33); n*=0xff51afd7ed558ccdL;
        n^=n>>>33; n*=0xc4ceb9fe1a85ec53L; n^=n>>>33;
        return (n>>>11)/(double)(1L<<53);
    }
    private static double signed(long seed){return hash(seed)*2-1;}
    private static Vec3 side(Vec3 axis){
        Vec3 v=axis.cross(new Vec3(0,1,0)).normalize();
        return v.lengthSqr()<0.001?axis.cross(new Vec3(1,0,0)).normalize():v;
    }
    static int segments(double distance){return Math.max(5,Math.min(64,(int)Math.ceil(distance/1.35)));}
    static float coreWidth(double power){return (float)(.055+.085*Math.max(0,Math.min(1,power)));}

    public static void renderBolt(VertexConsumer sink,Camera camera,Vec3 source,Vec3 target,
                                  double power,int channelTicks,SpriteSet atlas,long seed,long time){
        if(sink==null || camera==null || source==null || target==null || atlas==null)return;
        Vec3 delta=target.subtract(source); double distance=Math.sqrt(delta.lengthSqr());
        if(distance<.2)return;
        Vec3 axis=delta.scale(1.0/distance), sideways=side(axis), other=axis.cross(sideways).normalize();
        Vec3 cam=camera.getPosition();
        TextureAtlasSprite core=atlas.get(19,22), halo=atlas.get(20,22);
        int n=segments(distance); long phase=time/2L;
        Vec3[] path=new Vec3[n+1];path[0]=source;path[n]=target;
        double bend=.37+.85*Math.max(0,Math.min(1,power));
        for(int i=1;i<n;i++) {
            double t=i/(double)n;
            double edge=Math.pow(Math.sin(t*Math.PI),.55);
            double a=signed(seed+i*8011L+phase*359L);
            double b=signed(seed+i*12983L+phase*991L);
            path[i]=source.add(axis.scale(distance*t))
              .add(sideways.scale(bend*edge*a*(i%4==2?1.24:.82)))
              .add(other.scale(bend*.63*edge*b));
        }
        float coreW=coreWidth(power),haloW=(float)(.21+.16*power);
        for(int i=0;i<n;i++) {
            float flick=(float)(.77+.23*hash(seed+phase*113L+i*77L));
            DragonBreathLightningV16.ribbon(sink,cam,path[i],path[i+1],haloW,halo,
                    .15f,.5f,1f,(float)(.22+.1*power)*flick);
            DragonBreathLightningV16.solidRibbon(sink,cam,path[i],path[i+1],coreW,core,
                    .9f,.98f,1f,flick);
        }
        int branches=3+(int)Math.floor(power*7);
        for(int b=0;b<branches;b++) {
            long k=seed+b*121199L+phase*1597L;
            if(hash(k+19L)<.22)continue;
            int idx=1+(int)(hash(k+47L)*(n-1));
            Vec3 from=path[idx];double angle=hash(k+67L)*TAU;
            Vec3 drift=sideways.scale(Math.cos(angle)).add(other.scale(Math.sin(angle)));
            double len=(.8+2.5*power)*(.55+hash(k+73L));
            Vec3 middle=from.add(drift.scale(len*.48)).add(axis.scale(len*.35));
            Vec3 end=middle.add(drift.scale(len*.52)).add(other.scale(signed(k+239L)*.45))
                    .add(axis.scale(len*.25));
            float w=(float)(.033+.027*power);
            DragonBreathLightningV16.ribbon(sink,cam,from,middle,w*2.8f,halo,
                    .13f,.45f,1f,.34f);
            DragonBreathLightningV16.solidRibbon(sink,cam,from,middle,w,core,
                    .66f,.88f,1f,.88f);
            DragonBreathLightningV16.solidRibbon(sink,cam,middle,end,w*.63f,core,
                    .5f,.83f,1f,.78f);
            if(b%3==0){
                Vec3 fork=middle.add(other.scale(signed(k+302L)*len*.7));
                DragonBreathLightningV16.solidRibbon(sink,cam,middle,fork,w*.46f,core,
                        .43f,.8f,1f,.72f);
            }
        }
    }

    public static void renderGround(VertexConsumer sink,Camera camera,Vec3 center,
                                    SpriteSet atlas,float strength,float alpha,int age,int lifetime){
        if(sink==null || camera==null || center==null || atlas==null)return;
        Vec3 cam=camera.getPosition();
        TextureAtlasSprite core=atlas.get(19,22), halo=atlas.get(20,22);
        long phase=age/3L;
        float fade=(float)Math.max(.22,1.0-age/(double)Math.max(1,lifetime)*.72);
        int arms=5+(int)(Math.min(1.0,strength)*4);
        for(int i=0;i<arms;i++) {
            long seed=i*93001L+phase*6113L+(long)Math.floor(center.x)*397L+(long)Math.floor(center.z)*991L;
            if(hash(seed+18L)<.12)continue;
            double theta=(i+.2*signed(seed+7L))/arms*TAU;
            double radius=1.1+2.5*Math.min(1.0,strength);
            Vec3 previous=center.add(0,.06,0);
            int count=3+(i%2);
            for(int j=1;j<=count;j++) {
                double p=j/(double)count;
                double a=theta+(hash(seed+j*197L)-.5)*1.1;
                Vec3 next=center.add(Math.cos(a)*radius*p,
                        .06+.015*hash(seed+j*13L),Math.sin(a)*radius*p);
                float w=(float)((.048+.055*Math.min(1.0,strength))*(1-p*.47));
                DragonBreathLightningV16.ribbon(sink,cam,previous,next,w*3.6f,halo,
                        .12f,.54f,1f,.28f*fade);
                DragonBreathLightningV16.solidRibbon(sink,cam,previous,next,w,core,
                        .7f,.92f,1f,fade);
                if(j==2 && i%2==0){
                    Vec3 fork=next.add(Math.cos(theta+1.05)*radius*.44,0,
                            Math.sin(theta+1.05)*radius*.44);
                    DragonBreathLightningV16.solidRibbon(sink,cam,next,fork,w*.6f,core,
                            .47f,.83f,1f,fade*.77f);
                }
                previous=next;
            }
        }
    }
}
