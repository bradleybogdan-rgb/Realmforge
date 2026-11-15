package com.bannerclaim.ascendancy.dragonborn;
import net.minecraft.world.phys.Vec3;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import dev.lambdaurora.lambdynlights.api.behavior.DynamicLightBehavior;
import dev.lambdaurora.lambdynlights.api.behavior.DynamicLightBehaviorManager;
import java.util.*;
public final class DragonV15Test {
 static void check(boolean b,String s){if(!b)throw new AssertionError(s);}
 static final class FakeManager implements DynamicLightBehaviorManager {
  final ArrayList<DynamicLightBehavior> lights=new ArrayList<>();
  public void add(DynamicLightBehavior s){lights.add(s);}
  public boolean remove(DynamicLightBehavior s){return lights.remove(s);}
 }
 public static void main(String...args) {
  ClientLevel level=new ClientLevel();level.setGameTime(100); Minecraft.getInstance().level=level;
  DragonCompanion d=new DragonCompanion();d.y=48;d.tickCount=1;
  Vec3 aim=new Vec3(1,-.15,0).normalize();
  DragonBreathEffects.emitted.clear();CompanionBreath.traceDistance=24;
  DragonBreathElementalV15.emit(d,level,aim,1,true,CompanionBreath.Kind.POISON);
  int water=0, earlyImpact=0;
  for(var e:DragonBreathEffects.emitted){if(e.life()==61||e.life()==62)water++;if(e.life()==63)earlyImpact++;}
  check(water>=32 && earlyImpact==0,"water flight must be dense, no premature impact");
  var first=DragonBreathEffects.emitted.get(0);check(first.velocity().lengthSqr()>6,"high velocity water expected");
  d.tickCount=9;DragonBreathEffects.emitted.clear();
  DragonBreathElementalV15.emit(d,level,aim,9,true,CompanionBreath.Kind.POISON);
  check(DragonBreathEffects.emitted.stream().anyMatch(e->e.life()==63),"water collision splash after arrival");
  check(DragonBreathEffects.emitted.stream().allMatch(e->e.life()>=61 && e.life()<=63),"water only textures");
  DragonBreathEffects.emitted.clear();d.tickCount=1;
  DragonBreathElementalV15.emit(d,level,aim,1,false,CompanionBreath.Kind.STORM);
  check(DragonBreathEffects.emitted.size()>=35,"gas dense enough");
  check(DragonBreathEffects.emitted.stream().allMatch(e->e.life()==71 || e.life()==72),"no early gas cloud impact");
  d.tickCount=9;DragonBreathEffects.emitted.clear();
  DragonBreathElementalV15.emit(d,level,aim,9,false,CompanionBreath.Kind.STORM);
  check(DragonBreathEffects.emitted.stream().anyMatch(e->e.life()==73),"gas terrain bloom");
  DragonBreathEffects.emitted.clear();
  DragonBreathElementalV15.emit(d,level,aim,9,false,CompanionBreath.Kind.FIRE);
  check(DragonBreathEffects.emitted.isEmpty(),"fire must stay on original path");
  check(DragonBreathV10Sprites.choose(2,new Vec3(3,0,0),1,61,0x8FE4FC,false,false,0)==13,"water core selected");
  check(DragonBreathV10Sprites.choose(2,new Vec3(3,0,0),1,62,0x8FE4FC,false,false,0)==14,"water spray selected");
  check(DragonBreathV10Sprites.choose(2,new Vec3(0,0,0),1,63,0x8FE4FC,false,false,0)==15,"water splash selected");
  check(DragonBreathV10Sprites.choose(2,new Vec3(2,0,0),1,71,0x89A65A,false,false,0)==16,"gas stream selected");
  check(DragonBreathV10Sprites.choose(2,new Vec3(1,0,0),1,72,0x89A65A,false,false,0)==17,"gas body selected");
  check(DragonBreathV10Sprites.choose(2,new Vec3(0,0,0),1,73,0x89A65A,false,false,0)==18,"gas impact selected");
  check(DragonBreathV10Sprites.choose(2,new Vec3(2,0,0),1,33,0xFFEF80,true,true,0)>=3,"fire sprite fallback unchanged");
  FakeManager manager=new FakeManager();DragonBreathLdlLighting light=new DragonBreathLdlLighting(manager);
  d.species="dragonsurvival:forest_dragon";level.setGameTime(100);light.pulse(d,level,aim,1);
  check(manager.lights.size()==6,"6 moving water lights mouth+stream");
  double forestLight=manager.lights.get(0).lightAtPos(new BlockPos(0,48,0),1);
  check(forestLight>=5 && forestLight<13,"water lower illumination expected "+forestLight);
  d.species="dragonsurvival:sea_dragon";d.tickCount=1;level.setGameTime(102);
  light.pulse(d,level,aim,1);
  double gasLight=manager.lights.get(0).lightAtPos(new BlockPos(0,48,0),1);
  check(gasLight<forestLight,"gas lower illumination expected");
  d.species="dragonsurvival:fire_dragon";level.setGameTime(103);light.pulse(d,level,aim,1);
  double fireLight=manager.lights.get(0).lightAtPos(new BlockPos(0,48,0),1);
  check(fireLight>forestLight,"fire retains most illumination");
  System.out.println("PASS: water/gas lanes, palettes, 9 tick splash timing, fire isolation, species lighting, 19 sprite indices");
 }
}
