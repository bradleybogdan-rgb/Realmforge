package com.bannerclaim;
import java.util.*;
public class RegimentDeploymentMathTest {
    static void verify(List<RegimentDeploymentMath.Unit> units,double ax,double az,double bx,double bz,boolean reverse){
        var plans=RegimentDeploymentMath.layout(units,ax,az,bx,bz,reverse);
        if(plans.size()!=units.size())throw new AssertionError("unit count");
        double dx=bx-ax,dz=bz-az,len=Math.hypot(dx,dz),ux=dx/len,uz=dz/len;
        // Once the column cap is reached, drag excess expands the gaps.
        double gap=RegimentDeploymentMath.effectiveGap(units.size(),len,
            RegimentDeploymentMath.maxTotalWidth(units));
        double along=0;
        for(int i=0;i<units.size();i++){
            var plan=plans.get(i);
            int n=units.get(i).soldiers();
            if(plan.columns()<RegimentDeploymentMath.minColumns(n)||plan.columns()>RegimentDeploymentMath.maxColumns(n))throw new AssertionError("column cap");
            if(plan.rows()!=(n+plan.columns()-1)/plan.columns())throw new AssertionError("rows mismatch");
            double halfWidth=plan.columns()*1.4*.5;
            double halfDepth=plan.rows()*1.4*.5;
            // Front-left corner of each rectangle projects along the dragged axis.
            double flx=plan.x()-ux*halfWidth+Math.sin(plan.facing())*halfDepth;
            double flz=plan.z()-uz*halfWidth+Math.cos(plan.facing())*halfDepth;
            double alongActual=(flx-ax)*ux+(flz-az)*uz;
            if(Math.abs(alongActual-along)>1e-8 || Math.abs((flx-ax)*uz-(flz-az)*ux)>1e-8)throw new AssertionError("not anchored in front corner");
            along+=plan.columns()*1.4+gap;
        }
    }
    public static void main(String[] args){
        Random random=new Random(0xB4A11);
        int count=0;
        for(int k=0;k<100000;k++){
            int regiments=1+random.nextInt(8);
            ArrayList<RegimentDeploymentMath.Unit> units=new ArrayList<>();
            for(int i=0;i<regiments;i++)units.add(new RegimentDeploymentMath.Unit(1+random.nextInt(400)));
            double ax=random.nextInt(1000)-500,az=random.nextInt(1000)-500;
            double angle=random.nextDouble()*Math.PI*2,dist=.001+random.nextDouble()*400;
            verify(units,ax,az,ax+Math.cos(angle)*dist,az+Math.sin(angle)*dist,random.nextBoolean());
            count++;
        }
        // Drag direction must set a perpendicular facing; mirroring reverses it.
        var simple=List.of(new RegimentDeploymentMath.Unit(100));
        for(double[] v:new double[][]{{20,0},{-20,0},{0,20},{0,-20},{13,9},{-13,-9}}){
            var normal=RegimentDeploymentMath.layout(simple,0,0,v[0],v[1],false).get(0);
            var reversed=RegimentDeploymentMath.layout(simple,0,0,v[0],v[1],true).get(0);
            double nx=Math.sin(normal.facing()),nz=Math.cos(normal.facing());
            double length=Math.hypot(v[0],v[1]);
            if(Math.abs((v[0]*nx+v[1]*nz)/length)>1e-9)throw new AssertionError("formation facing not perpendicular");
            if(Math.abs(nx+Math.sin(reversed.facing()))>1e-9 || Math.abs(nz+Math.cos(reversed.facing()))>1e-9)
                throw new AssertionError("reverse-facing must invert direction");
        }
        if(Math.cos(RegimentDeploymentMath.layout(simple,0,0,20,0,false).get(0).facing())>-.999)
            throw new AssertionError("right drag should face away");
        if(Math.cos(RegimentDeploymentMath.layout(simple,0,0,-20,0,false).get(0).facing())<.999)
            throw new AssertionError("left drag should face toward");
        var four=List.of(new RegimentDeploymentMath.Unit(100),new RegimentDeploymentMath.Unit(100),new RegimentDeploymentMath.Unit(100),new RegimentDeploymentMath.Unit(100));
        for(double d:new double[]{3,10,20,50,90,140,250}){
            var plans=RegimentDeploymentMath.layout(four,0,0,d,0,false);
            System.out.println("4 x 100, drag="+d+" blocks: "+plans.stream().map(p->p.columns()+"x"+p.rows()).toList());
        }
        // An overlong drag preserves the first regiment's anchor and its
        // soldier spacing. Only the distance between regiments increases.
        var pair=List.of(new RegimentDeploymentMath.Unit(100),
            new RegimentDeploymentMath.Unit(100));
        double max=RegimentDeploymentMath.maxTotalWidth(pair);
        var packed=RegimentDeploymentMath.layout(pair,0,0,max,0,false);
        var spread=RegimentDeploymentMath.layout(pair,0,0,max+40,0,false);
        if(Math.abs(spread.get(0).x()-packed.get(0).x())>1e-8)
            throw new AssertionError("first regiment moved away from drag anchor");
        if(Math.abs(spread.get(1).x()-packed.get(1).x()-40)>1e-8)
            throw new AssertionError("excess drag should widen inter-regiment gap");
        for(int i=0;i<2;i++)if(spread.get(i).columns()!=packed.get(i).columns()
            || spread.get(i).rows()!=packed.get(i).rows())
            throw new AssertionError("spreading must not stretch an individual regiment");
        var alone=List.of(new RegimentDeploymentMath.Unit(100));
        double aloneMax=RegimentDeploymentMath.maxTotalWidth(alone);
        var singleA=RegimentDeploymentMath.layout(alone,0,0,aloneMax,0,false).get(0);
        var singleB=RegimentDeploymentMath.layout(alone,0,0,aloneMax+50,0,false).get(0);
        if(Math.abs(singleA.x()-singleB.x())>1e-8)
            throw new AssertionError("single regiment must not drift beyond its width cap");
        // A mixed infantry + archer selection must also respond when there
        // is only one infantry regiment in the frontline.
        var mixed=List.of(
            new RegimentDeploymentMath.Unit(100,RegimentTypes.Role.INFANTRY),
            new RegimentDeploymentMath.Unit(100,RegimentTypes.Role.ARCHER));
        double mixedMax=RegimentDeploymentMath.maxTotalWidth(mixed);
        var mixedA=RegimentDeploymentMath.layout(mixed,0,0,mixedMax,0,false);
        var mixedB=RegimentDeploymentMath.layout(mixed,0,0,mixedMax+30,0,false);
        if(Math.abs(mixedA.get(0).x()-mixedB.get(0).x())>1e-8
            || Math.abs(mixedB.get(1).x()-mixedA.get(1).x()-30)>1e-8)
            throw new AssertionError("mixed-role formations must spread laterally");
        System.out.println("PASS: "+count+" randomized multi-regiment layouts, width/depth caps, front-corner anchor, mirror/rotation and capped-width spreading");
    }
}
