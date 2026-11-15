package com.bannerclaim.ascendancy.dragonborn;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import dev.lambdaurora.lambdynlights.api.behavior.*;
public final class DragonBreathV12Tests {
 static void check(boolean ok,String reason) {if(!ok)throw new AssertionError(reason);}
 static class Manager implements DynamicLightBehaviorManager {
   final ArrayList<DynamicLightBehavior> sources=new ArrayList<>();int added=0,removed=0;
   public void add(DynamicLightBehavior s){sources.add(s);added++;}
   public boolean remove(DynamicLightBehavior s){removed++;return sources.remove(s);}
 }
 public static void main(String[] args) {
  ClientLevel level=new ClientLevel(); level.setGameTime(100);Minecraft.getInstance().level=level;
  DragonCompanion dragon=new DragonCompanion(); dragon.y=36;dragon.tickCount=1;
  CompanionBreath.traceDistance=48;
  DragonBreathEffects.emitted.clear();
  DragonBreathV12Continuity.emit(dragon,level,new Vec3(1,-.2,0),1,true,CompanionBreath.Kind.FIRE);
  int count=DragonBreathEffects.emitted.size();
  check(count>=7 && count<=12,"dense continuity expected, got "+count);
  check(DragonBreathEffects.emitted.stream().allMatch(x->x.velocity().lengthSqr()>7.0),"extra jet must travel fast");
  check(DragonBreathEffects.emitted.stream().allMatch(x->x.point().x<4.1),"must spawn near mouth, not teleport along entire stream");
  DragonBreathV12Continuity.emit(dragon,level,new Vec3(1,-.2,0),1,true,CompanionBreath.Kind.POISON);
  check(DragonBreathEffects.emitted.size()==count,"nonfire breath unchanged");
  CompanionBreath.traceDistance=18;
  dragon.tickCount=7;
  DragonBreathEffects.emitted.clear();
  DragonBreathV12Continuity.emit(dragon,level,new Vec3(1,0,0),7,true,CompanionBreath.Kind.FIRE);
  int transition=0;
  for(var e:DragonBreathEffects.emitted)if(e.velocity().lengthSqr()<1.0)transition++;
  check(transition>=3,"transition bloom needs near-impact breakup");
  int intermediates=0;for(int pattern=0;pattern<100;pattern++) {
    if(DragonBreathV10Sprites.choose(4,new Vec3(.9,0,0),1.1f,20,0xFFAB35,true,true,pattern)==8)intermediates++;
  }
  check(intermediates>=70,"mid-speed should mainly use curling transition artwork");
  for(int i=0;i<10;i++)check(DragonBreathV10Sprites.choose(4,new Vec3(.03,0,.02),1.3f,9,0xFFAB35,true,true,i)==9,"impact reliably blooms");
  Camera cam=new Camera(new Vector3f(-1,0,0),new Vector3f(0,1,0));
  check(Math.abs(DragonBreathV10Sprites.projectedRoll(3,0,0,cam,0)-Math.PI/2)<.0001,"V11 orientation preserved");
  System.out.println("PASS: high-speed continuous jet, no prefilling, near-impact curling, round impact, orientation, nonfire isolation");
  Manager m=new Manager();
  DragonBreathLdlLighting light=new DragonBreathLdlLighting(m);
  CompanionBreath.traceDistance=18;
  for(int t=1;t<=8;t++) {level.setGameTime(100+t);light.pulse(dragon,level,new Vec3(1,0,0),t);}
  check(m.sources.size()==9,"9 sources required, got "+m.sources.size());
  check(m.added==9,"lights should be reused, not allocated each tick");
  check(m.sources.get(0).lightAtPos(new BlockPos(0,36,0),1)>12,"mouth light");
  check(m.sources.get(2).lightAtPos(new BlockPos(7,36,0),1)>8,"inner stream light");
  check(m.sources.get(5).lightAtPos(new BlockPos(17,36,0),1)>8,"far stream light");
  check(m.sources.get(6).lightAtPos(new BlockPos(18,36,0),1)>10,"impact light");
  level.setGameTime(200);
  check(m.sources.subList(0,6).stream().allMatch(DynamicLightBehavior::isRemoved),"flight lights must expire");
  check(m.sources.get(7).lightAtPos(new BlockPos(18,36,0),1)>0,"ground fire stays lit after jet");
  level.setGameTime(400);check(m.sources.stream().allMatch(DynamicLightBehavior::isRemoved),"light cleanup");
  ClientLevel other=new ClientLevel();other.setGameTime(500);Minecraft.getInstance().level=other;
  light.pulse(dragon,other,new Vec3(1,0,0),1);
  check(m.removed==9 && m.sources.size()==6,"dimension light replacement");
  System.out.println("PASS: nine real LDL moving light anchors, mouth-to-impact coverage, decay, re-use, dimension cleanup");
 }
}
