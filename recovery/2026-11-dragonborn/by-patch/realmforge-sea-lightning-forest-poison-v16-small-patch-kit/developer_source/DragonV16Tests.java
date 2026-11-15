package com.bannerclaim.ascendancy.dragonborn;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.BlockPos;
import dev.lambdaurora.lambdynlights.api.behavior.*;
import net.minecraft.sounds.SoundEvents;

public final class DragonV16Tests {
  static void check(boolean b,String s){if(!b)throw new AssertionError(s);}
  static class FakeMgr implements DynamicLightBehaviorManager {
    public final ArrayList<DynamicLightBehavior> lights=new ArrayList<>();
    public void add(DynamicLightBehavior s){lights.add(s);}
    public boolean remove(DynamicLightBehavior s){return lights.remove(s);}
  }
  public static void main(String[] args){
    ClientLevel level=new ClientLevel();level.setGameTime(100); Minecraft.getInstance().level=level;
    DragonCompanion d=new DragonCompanion();d.x=0;d.y=50;d.z=0;
    Vec3 aim=new Vec3(1,-.12,0).normalize();CompanionBreath.traceDistance=26;
    DragonBreathEffects.emitted.clear();
    d.species="dragonsurvival:forest_dragon";
    DragonBreathElementalV15.emit(d,level,aim,1,true,CompanionBreath.Kind.POISON);
    check(DragonBreathEffects.emitted.size()>35,"forest gas particles should remain plentiful");
    check(DragonBreathEffects.emitted.stream().allMatch(e->e.life()>=71&&e.life()<=73),"forest particles use gas sprite indices");
    check(DragonBreathEffects.emitted.stream().allMatch(e->e.alpha()>=.95f),"forest gas more opaque");
    DragonBreathEffects.emitted.clear();
    d.species="dragonsurvival:sea_dragon";
    int before=Minecraft.getInstance().particleEngine.particles.size();
    DragonBreathElementalV15.emit(d,level,aim,1,true,CompanionBreath.Kind.STORM);
    check(DragonBreathEffects.emitted.isEmpty(),"sea bolt must not spawn water/gas jet particles");
    check(Minecraft.getInstance().particleEngine.particles.size()==before+3,"first sea strike creates ONE beam, one impact flash, one ground arc");
    DragonBreathElementalV15.emit(d,level,aim,2,true,CompanionBreath.Kind.STORM);
    check(Minecraft.getInstance().particleEngine.particles.size()==before+3,"subsequent channel ticks reuse the SAME connected beam");
    check(DragonBreathLightningV16.intensity(1)<DragonBreathLightningV16.intensity(12),"channel brightens over time");
    check(DragonBreathLightningV16.intensity(31)==1.0,"full power reached after ~30 ticks");
    check(DragonBreathStormV16.pulseSound(CompanionBreath.Kind.STORM)==SoundEvents.LIGHTNING_BOLT_IMPACT,"real lightning crack audio");
    check(DragonBreathStormV16.pulseSound(CompanionBreath.Kind.FIRE)==SoundEvents.FIRECHARGE_USE,"fire sound preserved");
    check(DragonBreathStormV16.inBeam(new Vec3(10,1.3,0),new Vec3(1,0,0),CompanionBreath.Kind.STORM),"inside bolt envelope");
    check(!DragonBreathStormV16.inBeam(new Vec3(10,6,0),new Vec3(1,0,0),CompanionBreath.Kind.STORM),"outside narrow bolt envelope");
    check(DragonBreathStormV16.impacts(d,new Vec3(0,0,0),new Vec3(1,0,0),CompanionBreath.Kind.STORM).size()==1,"single central impact");
    check(DragonBreathStormV16.amplify(3,CompanionBreath.Kind.STORM,30)>DragonBreathStormV16.amplify(3,CompanionBreath.Kind.STORM,0),"ramping storm damage");
    check(DragonBreathStormV16.amplify(3,CompanionBreath.Kind.POISON,100)==3,"forest damage preserved");
    FakeMgr m=new FakeMgr();DragonBreathLdlLighting lights=new DragonBreathLdlLighting(m);
    lights.pulse(d,level,aim,1);
    check(m.lights.size()==9,"sea lightning illuminates full beam and impact INSTANTLY");
    double glow=m.lights.get(3).lightAtPos(new BlockPos(12,48,0),1);
    check(glow>5,"middle stream glows like real environment light");
    DragonCompanion f=new DragonCompanion();f.species="dragonsurvival:forest_dragon";f.x=3;f.y=50;
    lights.pulse(f,level,aim,1);
    check(m.lights.size()==15,"forest gas still has mouth+five distributed anchors at start");
    System.out.println("PASS V16: poison opacity, instant bolt, single persistent mesh, channel growth, narrow hits, sound, ground impact, lighting 9 anchors");
  }
}
