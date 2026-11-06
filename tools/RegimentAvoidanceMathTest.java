package com.bannerclaim;

/** Standalone Java 21 smoke tests; does not require Minecraft or Gradle. */
public final class RegimentAvoidanceMathTest {
    private static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
    public static void main(String[] args){
        check(RegimentAvoidanceMath.choose(0,0,1,(x,z)->true)==null,"zero target");
        var right=RegimentAvoidanceMath.choose(10,0,1,(x,z)->z>0.5);
        check(right!=null&&right.side()==1&&right.directionZ()>.5,"positive-side detour");
        var left=RegimentAvoidanceMath.choose(10,0,-1,(x,z)->z<-.5);
        check(left!=null&&left.side()==-1&&left.directionZ()<-.5,"negative-side detour");
        var forced=RegimentAvoidanceMath.choose(10,0,1,(x,z)->z<-.8);
        check(forced!=null&&forced.side()==-1,"switch only if preferred side blocked");
        check(RegimentAvoidanceMath.choose(10,0,1,(x,z)->false)==null,"impassable wall");
        // A wall that blocks the direct approach but has an accessible north end.
        // Test the steering geometry against a simulated rectangular building.
        double x=0,z=0;boolean passed=false;
        for(int tick=0;tick<180;tick++){
            double dx=8-x,dz=-z,len=Math.hypot(dx,dz);
            if(len<.7){passed=true;break;}
            double fx=dx/len,fz=dz/len;
            if(clear(x,z,fx,fz,1.5)){
                x+=fx*.3;z+=fz*.3;
            }else{
                final double ox=x,oz=z;
                var choice=RegimentAvoidanceMath.choose(dx,dz,1,
                    (sx,sz)->clear(ox,oz,sx,sz,1.05));
                check(choice!=null,"should find local wall-follow direction");
                x+=choice.directionX()*.3;z+=choice.directionZ()*.3;
            }
            check(open(x,z),"never step inside the building");
        }
        check(passed,"should eventually get around a finite building");
        java.util.Random random=new java.util.Random(10293);
        for(int i=0;i<5000;i++){
            double tx=random.nextDouble(-30,30),tz=random.nextDouble(-30,30);
            int preferred=random.nextBoolean()?1:-1;
            final int[] probes={0};
            var choice=RegimentAvoidanceMath.choose(tx,tz,preferred,(vx,vz)->{
                probes[0]++;return random.nextDouble()<.15;
            });
            check(probes[0]<=12,"bounded collision fan");
            if(choice!=null){
                check(Math.abs(Math.hypot(choice.directionX(),choice.directionZ())-1)<1e-10,
                    "unit steering direction");
                check(choice.side()==1||choice.side()==-1,"valid stable side");
            }
        }
        System.out.println("RegimentAvoidanceMathTest passed: side locking, impassable barriers, building detour, 5000 bounded randomized probes.");
    }
    private static boolean clear(double x,double z,double dx,double dz,double reach){
        for(double t=.1;t<=reach+.001;t+=.1)if(!open(x+dx*t,z+dz*t))return false;
        return true;
    }
    private static boolean open(double x,double z){return !(x>=1 && x<=2.5 && z>=-1.5 && z<=1.5);}
}
