package com.bannerclaim.ascendancy.dragonborn;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.world.phys.Vec3;
import java.lang.reflect.Field;

public class DragonBreathTest {
 static void check(boolean condition, String message) {if(!condition)throw new AssertionError(message);}
 public static void main(String[] args) throws Exception {
    Field sprite=DragonBreathEffects.class.getDeclaredField("sprites");sprite.setAccessible(true);sprite.set(null,(SpriteSet)(i,j)->new TextureAtlasSprite());
    ClientLevel level=new ClientLevel();
    DragonBreathEffects.Plume flame=new DragonBreathEffects.Plume(level,new Vec3(0,8,0),new Vec3(.6,-.10,0),1f,7,0xFFED80,0xFF7010,1f,true,true);
    check(flame.lifetime()>=16,"main flame lifetime");
    float prior=flame.alpha();float max=flame.quadSize();
    for(int i=0;i<flame.lifetime()-1;i++) { flame.tick();check(flame.alpha()>=0 && flame.alpha()<=1,"alpha bounds");max=Math.max(max,flame.quadSize());prior=flame.alpha(); }
    check(flame.quadSize()<max*.65,"jet should contract before disappearing");
    check(flame.alpha()<.08,"flame should fade to near zero");
    DragonBreathEffects.Plume ground=new DragonBreathEffects.Plume(level,new Vec3(0,.15,0),new Vec3(.25,.15,.1),1.1f,11,0xFFE780,0xFF7010,1f,true,true);
    check(ground.lifetime()>=22,"ground flame should outlive old keyframe");
    float peak=0; for(int i=0;i<ground.lifetime()-1;i++) {ground.tick(); peak=Math.max(peak,ground.quadSize());}
    check(ground.quadSize()<peak*.65,"ground flame should shrink naturally");
    DragonBreathEffects.Plume ember=new DragonBreathEffects.Plume(level,new Vec3(0,24,0),new Vec3(.4,.05,0),.16f,90,0xFFD26E,0x582019,.8f,true,false);
    boolean landed=false; int landedAt=0, fizzleAt=0;
    for(int tick=1;tick<150;tick++){ember.tick(); if(ember.onGround()&&!landed){landed=true;landedAt=tick;} if(ember.removed()){fizzleAt=tick;break;} }
    check(landed,"embers must fall to ground");
    check(fizzleAt>landedAt+9,"embers must smolder after landing");
    check(fizzleAt<145,"embers must eventually fizzle");
    System.out.println("PASS: jet fade, ground-fire envelope, cinder gravity/landing/fizzle (landed="+landedAt+", removed="+fizzleAt+")");
    for(int tick=0;tick<80;tick++) {
       for(int n=0;n<100;n++) DragonBreathEmbers.afterPlume(level,new Vec3(0,10,0),new Vec3(.6,-.2,0),1f,7,0xFFED80,0xFF7010,1f,true,true);
    }
    int cinders=0, smoke=0;
    for(Particle p: Minecraft.getInstance().particleEngine.particles) {
       if (p.lifetime()>=100)cinders++; else smoke++;
    }
    check(cinders>60&&cinders<500,"cinder density should stay bounded");
    check(smoke>20&&smoke<250,"soot density should stay bounded");
    System.out.println("PASS: extra plume density bounded ("+cinders+" cinders, "+smoke+" smoke over 8000 flame samples)");
 }
}
