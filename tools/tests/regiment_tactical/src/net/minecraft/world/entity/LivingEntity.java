package net.minecraft.world.entity;
import java.util.UUID;
public class LivingEntity {
    public double x,y,z;
    public boolean alive=true;
    public final Object level;
    private final UUID uuid=UUID.randomUUID();
    public LivingEntity(Object level,double x,double y,double z){this.level=level;this.x=x;this.y=y;this.z=z;}
    public boolean isAlive(){return alive;}
    public Object level(){return level;}
    public double getX(){return x;}
    public double getY(){return y;}
    public double getZ(){return z;}
    public UUID getUUID(){return uuid;}
    public double distanceToSqr(LivingEntity other){return Math.pow(x-other.x,2)+Math.pow(y-other.y,2)+Math.pow(z-other.z,2);}
}
