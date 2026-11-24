package net.minecraft.world.phys;
public final class Vec3 {
 public final double x,y,z;
 public Vec3(double x,double y,double z){this.x=x;this.y=y;this.z=z;}
 public Vec3 add(double x,double y,double z){return new Vec3(this.x+x,this.y+y,this.z+z);}
 public Vec3 add(Vec3 v){return add(v.x,v.y,v.z);}
 public Vec3 subtract(Vec3 v){return new Vec3(x-v.x,y-v.y,z-v.z);}
 public Vec3 scale(double s){return new Vec3(x*s,y*s,z*s);}
 public Vec3 cross(Vec3 v){return new Vec3(y*v.z-z*v.y,z*v.x-x*v.z,x*v.y-y*v.x);}
 public Vec3 normalize(){double l=Math.sqrt(lengthSqr());return l==0?new Vec3(0,0,0):scale(1/l);}
 public double lengthSqr(){return x*x+y*y+z*z;}
}
