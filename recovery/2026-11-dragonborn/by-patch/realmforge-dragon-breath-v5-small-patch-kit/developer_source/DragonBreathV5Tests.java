package com.bannerclaim.ascendancy.dragonborn;
import net.minecraft.world.phys.*;
import net.minecraft.client.multiplayer.ClientLevel;
import java.util.*;
public final class DragonBreathV5Tests {
  static void test(boolean ok,String what) {if(!ok)throw new AssertionError(what);}
  public static void main(String[]args) {
    DragonCompanion dragon = new DragonCompanion(); Vec3 aim=new Vec3(1,0,0);
    for(double distance:new double[]{4,14,24,48}){
      dragon.traceDistance=distance;
      int delay=DragonBreathV5Timing.travelTicks(distance);
      test(DragonBreathV5Timing.extendEnd(32,dragon,aim,CompanionBreath.Kind.FIRE)==32+delay,"end extension "+distance);
      test(DragonBreathV5Impact.hasArrived(delay,distance),"visual arrival at delay");
      test(!DragonBreathV5Impact.hasArrived(delay-1,distance),"no early visual impact");
      dragon.traceDistance=distance+3.0; // aim/target changes must not change pulse phase mid-cast
      List<Integer> pulseTimes=new ArrayList<>();
      for(int age=0;age<32+delay;age++){
        long shifted=DragonBreathV5Timing.pulseAge(age,dragon,aim,CompanionBreath.Kind.FIRE);
        if(shifted%12==0)pulseTimes.add(age);
      }
      test(pulseTimes.equals(List.of(delay, delay+12, delay+24)),"freeze/3 pulse count: "+distance+" "+pulseTimes);
      System.out.println("PASS fire distance="+distance+" firstHit="+delay+" ticks pulseCount=3");
    }
    test(DragonBreathV5Timing.extendEnd(32,dragon,aim,CompanionBreath.Kind.POISON)==32,"poison unchanged");
    for(int t=0;t<32;t++)test((DragonBreathV5Timing.pulseAge(t,dragon,aim,CompanionBreath.Kind.STORM)%12==0)==(t%12==0),"storm unchanged");
    System.out.println("PASS nonfire unchanged and independent client ground visual gate");
  }
}
