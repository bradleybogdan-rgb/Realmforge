package com.bannerclaim.ascendancy.dragonborn;

import net.minecraft.client.Camera;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

public class DragonBreathV10Tests {
    private static void ok(boolean condition, String message){if(!condition) throw new AssertionError(message);}
    private static final SpriteSet ATLAS=(index,last)->{
      ok(last==12, "13-sprite atlas must be addressed with denominator 12, not 5");
      ok(index>=0 && index<=12, "atlas bounds");
      return new TextureAtlasSprite(index);
    };
    private static int select(int prev, Vec3 speed, float size, int life, int color, boolean lit, boolean fire){
      return DragonBreathV10Sprites.select(ATLAS,prev,5,speed,size,life,color,lit,fire).id;
    }
    public static void main(String...args){
       ok(select(4,new Vec3(3.35,-.45,0),1.1f,29,0xFFDA79,true,true)==6,"golden core uses directional lance");
       ok(select(4,new Vec3(2.70,-.25,0),1.0f,29,0xE84510,true,true)==7,"red exterior uses outer lance");
       ok(select(2,new Vec3(.1,.12,0),1.4f,9,0xFFBF42,true,true)==9 ||
             select(2,new Vec3(.1,.12,0),1.4f,9,0xFFBF42,true,true)==2,"impact uses mushroom or preserved original");
       ok(select(3,new Vec3(0,0,0),.16f,90,0xFFD26E,true,false)==11,"long-lived cinder texture");
       ok(select(1,new Vec3(0,.01,0),.40f,32,0x806B5A,false,false)==12,"soot texture");
       ok(select(1,new Vec3(.2,.1,0),.9f,10,0xAABBCC,false,false)==1,"frost/storm preserve sprite map");
       Camera cam=new Camera(new Vector3f(-1,0,0),new Vector3f(0,1,0));
       float right=DragonBreathV10Sprites.projectedRoll(3,0,0,cam,0);
       float up=DragonBreathV10Sprites.projectedRoll(0,3,0,cam,0);
       ok(Math.abs((right-up))>1.0,"screen-space velocity direction changes sprite rotation");
       ok(DragonBreathV10Sprites.projectedRoll(0,0,3,cam,.75f)==.75f,"end-on jet preserves fallback roll");
       int changed=0, preserved=0;
       for(int i=0;i<100;i++){
          int idx=DragonBreathV10Sprites.choose(3,new Vec3(.15,.05,0),1.05f,10,0xFFB92A,true,true,i);
          if(idx==3)preserved++; else changed++;
       }
       ok(changed>0 && preserved>50,"round V5 ground particles remain majority");
       System.out.println("PASS: atlas index isolation, airborne core/edge, round impact, cinders/smoke, camera-alignment, V5 ground preservation");
    }
}
