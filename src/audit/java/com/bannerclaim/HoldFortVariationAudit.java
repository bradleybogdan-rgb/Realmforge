package com.bannerclaim;
import java.util.*;import java.nio.file.*;
import static com.bannerclaim.HoldPhysicalPlan.*;
/** Bounded authored composition generation; all attempts keep the declared culture/tier/purpose. */
public final class HoldFortVariationAudit {
 record Candidate(long requested,long effective,HoldGateAssembly.Result gate,HoldHallAssembly.Result hall,HoldFortAssembly.Result fort){}
 static Candidate generate(long seed, HoldCulturalArchitecture.Region region){
  var base=HoldGateBenchmark.baseline("woodland_ranger",seed,region);String last="no candidate";
  for(int side:new int[]{-1,1})for(int span:new int[]{side==-1?7:10,6,5})try{
   var gate=HoldGateAssembly.build(base,side,false,span);var hall=HoldHallAssembly.build(gate.quality());var fort=HoldFortAssembly.build(hall.quality(),gate.design(),hall.design());var r=fort.quality();
   HoldQualityAudit.audit(r);HoldGateAssembly.check(r,gate.design());HoldGateAssembly.route(new HoldGateAssembly.Result(r,gate.design()));HoldHallAssembly.check(r,hall.design());HoldHallAssembly.route(new HoldHallAssembly.Result(r,hall.design()));HoldFortAssembly.check(r,fort);
   if(fort.beds().size()!=7||fort.probes().size()<15)throw new IllegalStateException("required garrison program incomplete");
   return new Candidate(seed,r.mesh().spatial().composition().circulation().layout().seed(),gate,hall,fort);
  }catch(IllegalStateException|AssertionError e){last=e.getMessage();}
  throw new IllegalStateException("no authored assembly for requested seed "+seed+": "+last);
 }
 static void export(Candidate c,Path dir)throws Exception{
  Files.createDirectories(dir);var f=c.fort();var r=f.quality();HoldQualityAudit.export(r,dir,"after");
  StringBuilder routes=new StringBuilder("segment,step,x,y,z\n");int count=0;for(var route:f.routes()){int i=0;for(var a:route.steps()){routes.append(route.segment()).append(',').append(i++).append(',').append(a.x()).append(',').append(a.y()).append(',').append(a.z()).append('\n');count++;}}Files.writeString(dir.resolve("after-route.csv"),routes);
  StringBuilder probes=new StringBuilder("name,x,y,z,access_x,access_y,access_z,block\n");for(var q:f.probes()){var a=q.fixture();var b=q.support();probes.append(q.id()).append(',').append(a.x()).append(',').append(a.y()).append(',').append(a.z()).append(',').append(b.x()).append(',').append(b.y()).append(',').append(b.z()).append(',').append('"').append(r.mesh().state(q.expected())).append('"').append('\n');}Files.writeString(dir.resolve("after-probes.csv"),probes);
  StringBuilder beds=new StringBuilder("foot_x,foot_y,foot_z,head_x,head_y,head_z,access_x,access_y,access_z\n");for(var q:f.beds()){var a=q.foot();var b=q.head();var d=q.access();beds.append(a.x()).append(',').append(a.y()).append(',').append(a.z()).append(',').append(b.x()).append(',').append(b.y()).append(',').append(b.z()).append(',').append(d.x()).append(',').append(d.y()).append(',').append(d.z()).append('\n');}Files.writeString(dir.resolve("after-beds.csv"),beds);
  var l=r.mesh().spatial().composition().circulation().layout();var frame=c.gate().design().frame();String summary="PASS requested="+c.requested()+" effective="+c.effective()+" family="+l.family()+" entrance inward="+frame.dx()+","+frame.dz()+" guard span="+c.gate().design().span()+" hall="+c.hall().design().hall()+" buildings="+f.buildings().size()+" beds="+f.beds().size()+" fixtures="+f.probes().size()+" routes="+count+" canopies="+f.canopies().size()+" repairs="+r.filledHoles()+"/"+r.stairFill()+"/"+r.omittedFixtures();System.out.println(summary);Files.writeString(dir.resolve("design.txt"),summary+"\nperimeter="+l.perimeter()+"\n"+f.buildings()+"\n");
 }
 public static void main(String[] args)throws Exception{Path root=Path.of(args[0]);var region=args.length>1?HoldCulturalArchitecture.Region.valueOf(args[1]):HoldCulturalArchitecture.Region.ARID;long requested=args.length>2?Long.parseLong(args[2]):31;int attempts=args.length>3?Integer.parseInt(args[3]):1;if(attempts<1||attempts>64)throw new IllegalArgumentException("attempt limit 1..64");int passed=0;for(int i=0;i<attempts;i++){long seed=requested+i;try{var c=generate(seed,region);export(c,root.resolve("seed-"+seed));passed++;}catch(IllegalStateException e){System.out.println("REJECT "+seed+" "+e.getMessage());}}System.out.println("Accepted "+passed+" / "+attempts+"; checks="+HoldPhysicalAudit.checks);if(passed==0)throw new IllegalStateException("No acceptable authored fort; no fallback export");}
}
