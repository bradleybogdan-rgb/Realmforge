package com.bannerclaim.ascendancy.dragonborn;

import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import dev.lambdaurora.lambdynlights.api.behavior.*;

public final class DragonBreathV13Tests {
 static void check(boolean v,String reason){if(!v)throw new AssertionError(reason);}
 static final class Manager implements DynamicLightBehaviorManager {
  final ArrayList<DynamicLightBehavior> active=new ArrayList<>();int additions=0,removals=0;
  public void add(DynamicLightBehavior l){active.add(l);additions++;}
  public boolean remove(DynamicLightBehavior l){removals++;return active.remove(l);}
 }
 public static void main(String... args){
  ClientLevel level=new ClientLevel();level.setGameTime(100);Minecraft.getInstance().level=level;
  DragonCompanion dragon=new DragonCompanion();dragon.y=36;dragon.tickCount=1;
  CompanionBreath.traceDistance=48;
  DragonBreathEffects.emitted.clear();
  DragonBreathV12Continuity.emit(dragon,level,new Vec3(1,-.2,0),1,true,CompanionBreath.Kind.FIRE);
  int count=DragonBreathEffects.emitted.size();
  check(count>=31 && count<=45,"Expected broad inner volume and lance overlay, got "+count);
  int body=0,lances=0,bodyGold=0,bodyAmber=0;
  for(var e:DragonBreathEffects.emitted){
   check(e.point().x<4.1, "All added flame should originate from the mouth");
   check(e.velocity().lengthSqr()>7.0, "Travel flame must move, not pop into place");
   if(e.life()==33){body++;if(((e.color()>>>8)&255)>170)bodyGold++;else bodyAmber++;}
   if(e.life()==29)lances++;
  }
  check(body>=27 && lances>=4,"V5 combustion body with directional lances required");
  check(bodyGold>=12 && bodyAmber>=8,"Core and red-orange shell must coexist");
  for(int i=0;i<60;i++){
    check(DragonBreathV10Sprites.choose(4,new Vec3(3.6,0,0),1.3f,33,0xFFF2A7,true,true,i)>=3
       && DragonBreathV10Sprites.choose(4,new Vec3(3.6,0,0),1.3f,33,0xFFF2A7,true,true,i)<=5,
       "high-speed body must keep V5 round flame sprite");
  }
  check(DragonBreathV10Sprites.choose(4,new Vec3(3.6,0,0),1.0f,29,0xFFF2A7,true,true,3)==6,"lance core texture must be retained");
  check(DragonBreathV10Sprites.choose(4,new Vec3(3.6,0,0),1.0f,29,0xCE3012,true,true,3)==7,"lance outer texture retained");
  check(DragonBreathV10Sprites.choose(2,new Vec3(.1,.2,0),1.3f,9,0xFFB12A,true,true,3)==9,"impact bloom stays rounded");
  Camera cam=new Camera(new Vector3f(-1,0,0),new Vector3f(0,1,0));
  check(Math.abs(DragonBreathV10Sprites.projectedRoll(3,0,0,cam,0)-Math.PI/2)<0.0001,"V11 correct lance rotation must persist");
  DragonBreathV12Continuity.emit(dragon,level,new Vec3(1,0,0),1,true,CompanionBreath.Kind.POISON);
  check(DragonBreathEffects.emitted.size()==count,"non-fire effects unchanged");
  System.out.println("PASS jet: "+body+" rounded moving body particles; "+lances+" elongated lances; gold="+bodyGold+" amber="+bodyAmber);

  CompanionBreath.traceDistance=18;dragon.tickCount=7;DragonBreathEffects.emitted.clear();
  DragonBreathV12Continuity.emit(dragon,level,new Vec3(1,0,0),7,true,CompanionBreath.Kind.FIRE);
  int breakout=0;
  for(var e:DragonBreathEffects.emitted)if(e.life()==20)breakout++;
  check(breakout>=6 && breakout<=9, "near-impact rolling transition expected, got "+breakout);
  System.out.println("PASS pre-impact transition: "+breakout);

  Manager m=new Manager();DragonBreathLdlLighting lights=new DragonBreathLdlLighting(m);
  for(int tick=1;tick<=8;tick++){level.setGameTime(100+tick);lights.pulse(dragon,level,new Vec3(1,0,0),tick);}
  check(m.active.size()==9,"Nine moving lights retained");
  check(m.additions==9,"Dynamic lights are reused, not reallocated on every tick");
  check(m.active.get(5).lightAtPos(new BlockPos(17,30,0),1)>6,"Far stream should illuminate terrain below the jet");
  check(m.active.get(6).lightAtPos(new BlockPos(18,36,0),1)>10,"Impact light must be strong");
  level.setGameTime(200);
  check(m.active.subList(0,6).stream().allMatch(DynamicLightBehavior::isRemoved),"Stream lights must fade out");
  check(m.active.get(7).lightAtPos(new BlockPos(18,36,0),1)>0,"Ground burn must stay lit");
  level.setGameTime(400);
  check(m.active.stream().allMatch(DynamicLightBehavior::isRemoved),"All light anchors must eventually expire");
  System.out.println("PASS dynamic light coverage, nine reused anchors, fade-out and ground persistence");
 }
}
