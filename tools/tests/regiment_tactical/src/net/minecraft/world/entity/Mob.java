package net.minecraft.world.entity;
public class Mob extends LivingEntity {
    public LivingEntity target;
    public Mob(Object level,double x,double y,double z){super(level,x,y,z);}
    public LivingEntity getTarget(){return target;}
}
