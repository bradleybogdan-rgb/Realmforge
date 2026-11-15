package net.minecraft.client.particle;
import net.minecraft.util.RandomSource;
import net.minecraft.client.multiplayer.ClientLevel;
import java.util.Random;
public abstract class Particle {
    protected int age,lifetime; protected double xd,yd,zd,x,y,z; protected float roll,oRoll,quadSize,friction,gravity,alpha,rCol,gCol,bCol;
    protected boolean onGround,hasPhysics,removed; protected RandomSource random = new RandomSource(){ final Random r = new Random(5487);public float nextFloat(){return r.nextFloat();}public int nextInt(int n){return r.nextInt(n);} };
    public void tick(){ if (this.age++>=this.lifetime){removed=true;return;} yd-=0.04*gravity; this.x+=xd; this.y+=yd; this.z+=zd; if(hasPhysics && y<=0){y=0;onGround=true;yd=0;} xd*=friction;yd*=friction;zd*=friction;}
    public void setParticleSpeed(double x,double y,double z){xd=x;yd=y;zd=z;}
    public void setLifetime(int l){lifetime=l;}
    public void setSize(float x,float y){} public void setAlpha(float a){alpha=a;} public void setColor(float r,float g,float b){rCol=r;gCol=g;bCol=b;}
    public int age(){return age;} public int lifetime(){return lifetime;} public double y(){return y;} public float alpha(){return alpha;} public float quadSize(){return quadSize;} public boolean removed(){return removed;} public boolean onGround(){return onGround;}
}
