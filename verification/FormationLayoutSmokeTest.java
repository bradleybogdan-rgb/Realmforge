package com.bannerclaim;
import java.util.*;
public class FormationLayoutSmokeTest {
 static void check(boolean ok,String why){if(!ok)throw new AssertionError(why);}
 public static void main(String[] args){
   Random random=new Random(12345);int trials=0;
   for(int j=0;j<20000;j++){
    ArrayList<RegimentDeploymentMath.Unit> units=new ArrayList<>();
    RegimentTypes.Role[] roles=RegimentTypes.Role.values();
    for(int i=0,n=1+random.nextInt(16);i<n;i++){
      var role=roles[random.nextInt(roles.length)];units.add(new RegimentDeploymentMath.Unit(RegimentTypes.strength(role),role));
    }
    double angle=random.nextDouble()*Math.PI*2,length=2+random.nextDouble()*200;
    var plans=RegimentDeploymentMath.layout(units,0,0,Math.cos(angle)*length,Math.sin(angle)*length,false);
    check(plans.size()==units.size(),"wrong unit count");
    for(int i=0;i<plans.size();i++){
      var plan=plans.get(i);
      check(plan!=null,"null placement");check(Double.isFinite(plan.x())&&Double.isFinite(plan.z()),"non-finite placement");
      check(plan.columns()>0&&plan.rows()*plan.columns()>=units.get(i).soldiers(),"bad slot capacity");
    }
    trials++;
   }
   var units=List.of(new RegimentDeploymentMath.Unit(50,RegimentTypes.Role.PIKE),
      new RegimentDeploymentMath.Unit(50,RegimentTypes.Role.SHIELD),
      new RegimentDeploymentMath.Unit(50,RegimentTypes.Role.INFANTRY),
      new RegimentDeploymentMath.Unit(50,RegimentTypes.Role.SHIELD),
      new RegimentDeploymentMath.Unit(50,RegimentTypes.Role.PIKE),
      new RegimentDeploymentMath.Unit(20,RegimentTypes.Role.ARCHER),
      new RegimentDeploymentMath.Unit(8,RegimentTypes.Role.ARTILLERY),
      new RegimentDeploymentMath.Unit(15,RegimentTypes.Role.CAVALRY),
      new RegimentDeploymentMath.Unit(15,RegimentTypes.Role.CAVALRY));
   var placements=RegimentDeploymentMath.layout(units,0,0,120,0,false);
   double pikeL=placements.get(0).x(),pikeR=placements.get(4).x(),inf=placements.get(2).x();
   check(pikeL<inf&&pikeR>inf,"pikes not outer front");
   check(placements.get(5).z()>placements.get(2).z(),"ranged not behind infantry");
   check(placements.get(6).z()>placements.get(5).z(),"artillery not behind archers");
   check(placements.get(7).x()<placements.get(0).x()&&placements.get(8).x()>placements.get(4).x(),"cavalry not on wings");
   for(var role:RegimentTypes.Role.values()){
      int expected=RegimentTypes.strength(role);
      check(RegimentTypes.defaultItems(role.name(),"springald").size()==expected,"wrong roster count "+role);
   }
   var battery=RegimentTypes.defaultItems("ARTILLERY","springald");
   check(battery.stream().filter(x->x.endsWith("springald")).count()==4,"not 4 guns");
   check(battery.stream().filter(x->x.endsWith("siege_engineer")).count()==4,"not 4 engineers");
   check(RegimentTypes.plannedCount("ARCHERS")==20,"archers size");
   check(RegimentTypes.plannedCount("CAVALRY")==15,"cavalry size");
   System.out.println("PASS "+trials+" mixed-army layouts and standard HYW roster sizes");
 }
}
