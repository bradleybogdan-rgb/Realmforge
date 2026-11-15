package com.bannerclaim.ascendancy.dragonborn;
import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.phys.Vec3;
import java.lang.reflect.Field;
import java.util.List;

public final class DragonBreathV6Tests {
 static void check(boolean x,String reason) { if(!x) throw new AssertionError(reason); }
 static double field(Particle p,String name)throws Exception{
    Field f=Particle.class.getDeclaredField(name); f.setAccessible(true);return ((Number)f.get(p)).doubleValue();
 }
 static int color(Particle p) throws Exception {
    Field f=p.getClass().getDeclaredField("color");f.setAccessible(true);return (int)f.get(p);
 }
 public static void main(String[] args)throws Exception {
    Field sprite=DragonBreathEffects.class.getDeclaredField("sprites");sprite.setAccessible(true);
    sprite.set(null,(SpriteSet)(i,j)->new TextureAtlasSprite());
    ClientLevel level=new ClientLevel(); DragonCompanion d=new DragonCompanion(); d.y=50;
    List<Particle> all=Minecraft.getInstance().particleEngine.particles;
    for(int i=1;i<=80;i++){
       d.tickCount=i;
       DragonBreathFlowV6.emit(d,level,new Vec3(1,0,0),i,true,CompanionBreath.Kind.FIRE);
    }
    int gold=0,amber=0,red=0;
    for(Particle p:all){int col=color(p);int g=(col>>8)&255, b=col&255;
       if(g>=225 && b>=130)gold++;
       else if(g>=130)amber++;
       else red++;
    }
    int sum=gold+amber+red;
    check(sum>=2400,"high density fire expected, got "+sum);
    check((double)gold/sum>0.53,"gold core dominates, got "+gold+" of "+sum);
    check((double)red/sum<0.20,"red edge too dense");
    check((double)amber/sum>0.15,"amber transitions missing");
    System.out.println("PASS dense flame balance gold="+gold+" amber="+amber+" red="+red+" total="+sum);
    int before=all.size();
    DragonBreathFlowV6.emit(d,level,new Vec3(1,0,0),80,true,CompanionBreath.Kind.POISON);
    check(all.size()==before,"non-fire isolation");
    // The initial central stream loses speed over time; later travel remains positive.
    DragonBreathEffects.Plume core=new DragonBreathEffects.Plume(level,new Vec3(0,50,0),new Vec3(3.75,0,0),1f,29,
        0xFFF8DF,0xFFE7A3,.9f,true,true);
    double start=field(core,"xd");
    for(int n=0;n<20;n++)core.tick();
    double late=field(core,"xd");
    check(late<start*0.85 && late>start*0.65,"gradual core deceleration start="+start+" late="+late);
    check(core.alpha()>0 && core.lifetime()>=25,"flame should still be visible in flight");
    System.out.println("PASS source speed="+start+" late speed="+late+" and no nonfire emission");
    // Inherited muzzle displacement produces lateral bend; zero when dragon is stationary.
    DragonCompanion mover=new DragonCompanion();mover.y=50;mover.tickCount=110;
    int startIdx=all.size();
    DragonBreathFlowV6.emit(mover,level,new Vec3(0,0,1),5,false,CompanionBreath.Kind.FIRE);
    double neutral=0;int neutralCount=all.size()-startIdx;
    for(int i=startIdx;i<all.size();i++)neutral+=field(all.get(i),"xd");
    neutral/=neutralCount;
    mover.tickCount=111;mover.x=0.70;
    int next=all.size();DragonBreathFlowV6.emit(mover,level,new Vec3(0,0,1),6,false,CompanionBreath.Kind.FIRE);
    double bent=0;int bentCount=all.size()-next;
    for(int i=next;i<all.size();i++)bent+=field(all.get(i),"xd");
    bent/=bentCount;
    check(bent>neutral+0.07,"motion carry failed neutral="+neutral+" curved="+bent);
    System.out.println("PASS curved flow inherits lateral momentum neutral="+neutral+" curved="+bent);
 }
}
