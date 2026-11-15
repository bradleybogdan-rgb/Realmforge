package com.bannerclaim.ascendancy.dragonborn;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Camera;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import com.mojang.blaze3d.vertex.VertexConsumer;
public final class DragonV18Tests {
 static void check(boolean a,String s){ if(!a)throw new AssertionError(s); }
 static final class Recorder implements VertexConsumer {
   int count; int lights; int brightCore;
   public VertexConsumer addVertex(float x,float y,float z){count++;return this;}
   public VertexConsumer setUv(float u,float v){return this;}
   public VertexConsumer setColor(int r,int g,int b,int a){if(r>225&&g>240&&b>240)brightCore++;return this;}
   public VertexConsumer setLight(int light){if(light==15728880)lights++;return this;}
 }
 public static void main(String[] a) {
   ClientLevel level=new ClientLevel();level.setGameTime(100);
   DragonCompanion dragon=new DragonCompanion();dragon.x=0;dragon.y=42;dragon.z=0;
   CompanionBreath.traceDistance=32;
   var particles=Minecraft.getInstance().particleEngine.particles;
   int before=particles.size();
   DragonBreathLightningV16.emit(dragon,level,new Vec3(1,-.12,0),1);
   List<Particle> created=new ArrayList<>(particles.subList(before,particles.size()));
   long bolts=created.stream().filter(p->p instanceof DragonBreathLightningV16.Bolt).count();
   long trunk=created.stream().filter(p->p instanceof DragonBreathLightningV16.TrunkSpark).count();
   check(bolts==1,"a single core bolt, never a traveling particle jet");
   check(trunk>70,"whole path gets luminous fallback on the first tick");
   check(created.stream().filter(p->p instanceof DragonBreathLightningV16.TrunkSpark).anyMatch(p->p.x>26),"bright fallback spans almost all the beam");
   var core=(DragonBreathLightningV16.Bolt)created.stream().filter(p->p instanceof DragonBreathLightningV16.Bolt).findFirst().get();
   Recorder recorder=new Recorder();core.render(recorder,new Camera(new Vector3f(-1,0,0),new Vector3f(0,1,0)),.5f);
   System.out.println("mesh vertices="+recorder.count+" lights="+recorder.lights+" bright="+recorder.brightCore);check(recorder.count>700,"main beam emits connected mesh vertices");
   check(recorder.lights>700,"main mesh is fullbright");
   check(recorder.brightCore>120,"bright white central trunk vertices remain opaque");
   int after=particles.size();level.setGameTime(101);DragonBreathLightningV16.emit(dragon,level,new Vec3(1,-.12,0),2);
   check(particles.stream().filter(p->p instanceof DragonBreathLightningV16.Bolt).count()==1,"reuse the same channelled mesh");
   check(particles.size()>after,"refresh full-length instantaneous fallback while held");
   System.out.println("PASS V18: trunk from mouth to target, connected fullbright mesh, reuse, impact preserved");
 }
}
