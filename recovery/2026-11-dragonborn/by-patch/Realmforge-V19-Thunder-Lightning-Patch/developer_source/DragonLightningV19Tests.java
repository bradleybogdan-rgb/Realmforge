package com.bannerclaim.ascendancy.dragonborn;
import net.minecraft.world.phys.Vec3;
import net.minecraft.client.Camera;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.server.level.ServerLevel;
import java.util.List;
public class DragonLightningV19Tests {
 static void check(boolean b,String message){if(!b)throw new AssertionError(message);}
 public static void main(String[] args){
  SpriteSet atlas=(a,b)->new TextureAtlasSprite();
  check(DragonLightningV19Visual.coreWidth(1)<.16f,"central beam must be narrow");
  check(DragonLightningV19Visual.segments(48)>25,"bolt should have many bends");
  Vec3 origin=new Vec3(3,32,7),end=new Vec3(45,13,7);
  DragonBreathLightningV16.arcs.clear();DragonBreathLightningV16.widths.clear();
  DragonLightningV19Visual.renderBolt(null,new Camera(),origin,end,1,30,atlas,1234,66);
  check(DragonBreathLightningV16.arcs.isEmpty(),"no render sink means no geometry");
  com.mojang.blaze3d.vertex.VertexConsumer sink=new com.mojang.blaze3d.vertex.VertexConsumer(){};
  DragonLightningV19Visual.renderBolt(sink,new Camera(),origin,end,1,30,atlas,1234,66);
  int count=DragonBreathLightningV16.arcs.size();
  check(count>80,"connected trunk and branches must generate quads");
  check(DragonBreathLightningV16.arcs.get(0)[0].subtract(origin).lengthSqr()<1e-8,"bolt begins exactly at mouth");
  int n=DragonLightningV19Visual.segments(Math.sqrt(end.subtract(origin).lengthSqr()));
  check(DragonBreathLightningV16.arcs.get(2*(n-1))[1].subtract(end).lengthSqr()<1e-8,"bolt reaches target instantly");
  int jagged=0;
  for(int i=1;i<n;i++) {
    Vec3 pt=DragonBreathLightningV16.arcs.get(i*2)[0];
    double t=i/(double)n;
    Vec3 center=origin.add(end.subtract(origin).scale(t));
    if(pt.subtract(center).lengthSqr()>.045)jagged++;
  }
  check(jagged>n/2,"bolt must bend rather than form straight beam");
  DragonBreathLightningV16.arcs.clear();
  DragonLightningV19Visual.renderGround(sink,new Camera(),end,atlas,1f,1f,13,200);
  check(DragonBreathLightningV16.arcs.size()>30,"ground must draw interconnected electrical paths");
  for(Vec3[] arc:DragonBreathLightningV16.arcs){
    check(Math.abs(arc[0].y-end.y)<.12 && Math.abs(arc[1].y-end.y)<.12,"arcs should crawl along ground");
  }
  check(DragonStormGroundAudioV19.particleCount(CompanionBreath.Kind.STORM)==0,"storm sparkles suppressed");
  check(DragonStormGroundAudioV19.particleCount(CompanionBreath.Kind.POISON)==6,"poison untouched");
  ServerLevel world=new ServerLevel();
  DragonStormGroundAudioV19.onPatch(world,end,CompanionBreath.Kind.POISON,100);
  check(world.played==0,"poison hazard must not electrocute");
  for(int i=0;i<40;i++)DragonStormGroundAudioV19.onPatch(world,end,CompanionBreath.Kind.STORM,100);
  check(world.played==1,"overlapping storm patches must be coalesced");
  DragonStormGroundAudioV19.onPatch(world,end,CompanionBreath.Kind.STORM,154);
  check(world.played==1,"ground sound cooldown");
  DragonStormGroundAudioV19.onPatch(world,end,CompanionBreath.Kind.STORM,155);
  check(world.played==2,"ground sound can refresh after cooldown");
  System.out.println("PASS: thin jagged continuous bolt, instantaneous endpoint, ground-connected arcs, per-zone crackle, non-storm isolation");
 }
}
