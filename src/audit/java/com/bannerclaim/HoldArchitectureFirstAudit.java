package com.bannerclaim;

import java.util.*;
import java.nio.file.*;
import static com.bannerclaim.HoldLayoutPlan.*;

/** The abstract reservation audit is separate from the actual full-fort acceptance gate. */
public final class HoldArchitectureFirstAudit {
    static void require(boolean condition,String detail){
        if(!condition)throw new IllegalStateException(detail);
    }
    static BitSet mask(Box q,int n){
        BitSet b=new BitSet(n*n);
        for(int z=q.z();z<q.endZ();z++)for(int x=q.x();x<q.endX();x++){
            require(x>=0&&z>=0&&x<n&&z<n,"reservation outside footprint");b.set(z*n+x);
        }
        return b;
    }
    static void auditReservations(Plan l,HoldCirculationPlan.Plan r,HoldCompositionV2.Plan c){
        var a=l.authored();int n=l.size();
        require(l.tier()==2&&l.culture().equals("woodland_ranger")&&l.plots().size()==5,"incomplete program");
        require(l.gates().size()==1&&l.stairs().size()==2,"unsupported defense envelope");
        require(a!=null&&a.hall().w()==23&&a.hall().d()==13,"wrong hall grammar");
        var roads=r.main();roads.or(r.secondary());roads.or(r.gatePassages());roads.or(r.stairApproaches());
        BitSet guard=mask(a.guard(),n);
        require(!roads.intersects(guard),"guard envelope crossed by circulation");
        require(!roads.intersects(mask(a.hall(),n)),"hall crossed by circulation");
        if(a.annex()!=null)require(!roads.intersects(mask(a.annex(),n)),"annex crossed by circulation");
        var hall=c.masses().stream().filter(m->m.role()==HoldCompositionV2.Room.GREAT_HALL).findFirst().orElseThrow();
        require(hall.original().equals(a.hall())&&hall.floors()==2,"hall reservation lost");
        require(hall.wings().equals(a.annex()==null?List.of():List.of(a.annex())),"annex reservation lost");
        require(c.connections().stream().noneMatch(j->j.a()==hall.id()||j.b()==hall.id()),"unsupported hall interface");
        require(c.connections().stream().anyMatch(HoldCompositionV2.Connection::wall),"no defensive wall connection");
        require(c.courts().stream().anyMatch(q->q.bounds().equals(a.courtExtension())),"court extension lost");
        int[] owner=c.owner();
        for(int i=guard.nextSetBit(0);i>=0;i=guard.nextSetBit(i+1))require(owner[i]==0,"guard already occupied");
        BitSet court=mask(a.courtExtension(),n);
        for(int i=court.nextSetBit(0);i>=0;i=court.nextSetBit(i+1))require(owner[i]==0,"court built over");
        BitSet hallCells=mask(a.hall(),n);
        if(a.annex()!=null)hallCells.or(mask(a.annex(),n));
        for(int i=hallCells.nextSetBit(0);i>=0;i=hallCells.nextSetBit(i+1))require(owner[i]==hall.id(),"hall ownership interrupted");
    }
    static String signature(Plan l){
        // A topology signature, excluding seed, location, materials and furnishing.
        // Coordinates relative to the gate are retained so distinct court/building arrangements count.
        var g=l.gates().getFirst();var a=l.authored();int dx=Integer.signum(g.approach().x()-g.threshold().x()),dz=Integer.signum(g.approach().z()-g.threshold().z());
        java.util.function.Function<Point,String> rel=p->{
            int x=p.x()-g.threshold().x(),z=p.z()-g.threshold().z();
            return (x*dz-z*dx)+":"+(x*dx+z*dz);
        };
        return l.family()+"|"+a.guardSide()+"|"+a.guardSpan()+"|"+rel.apply(l.courtyard().center())+"|"+rel.apply(a.courtExtension().center())+"|"+l.plots().stream().map(q->q.role()+":"+rel.apply(q.bounds().center())+":"+q.bounds().w()+"x"+q.bounds().d()).toList()+"|"+(a.annex()!=null);
    }
    static String csv(String s){return "\""+s.replace("\n"," ").replace("\"","\"\"")+"\"";}
    public static void main(String[] args)throws Exception{
        Path root=Path.of(args[0]);Files.createDirectories(root);
        var region=args.length>1?HoldCulturalArchitecture.Region.valueOf(args[1]):HoldCulturalArchitecture.Region.ARID;
        long first=args.length>2?Long.parseLong(args[2]):1;int count=args.length>3?Integer.parseInt(args[3]):61;
        require(count>=1&&count<=64,"count must be 1..64");
        boolean planOnly=args.length>4&&args[4].equals("plan-only");
        int planned=0,passed=0;Set<String> layouts=new HashSet<>(),accepted=new HashSet<>();
        Map<String,Integer> failures=new TreeMap<>();
        StringBuilder log=new StringBuilder("seed,family,stage,result,detail\n");
        for(int i=0;i<count;i++){
            long seed=first+i;String stage="packing",family="unknown";
            try{
                var l=HoldLayoutPlan.generateArchitectureFirst(seed);family=l.family().name();
                require(l.equals(HoldLayoutPlan.generateArchitectureFirst(seed)),"non-deterministic reservations");
                stage="circulation";var r=HoldCirculationPlan.connect(l);require(r!=null,"no width-preserving circulation");
                stage="composition";var c=HoldCompositionV2.composeArchitectureFirst(r);
                auditReservations(l,r,c);planned++;String sig=signature(l);layouts.add(sig);
                Path dir=root.resolve("seed-"+seed);Files.createDirectories(dir);
                Files.writeString(dir.resolve("reservations.txt"),"seed="+seed+"\nfamily="+family+"\norigin=(-44,0,-44)\nperimeter="+l.perimeter()+"\ngates="+l.gates()+"\nstairs="+l.stairs()+"\narchitecture="+l.authored()+"\nplots="+l.plots()+"\nwall joins="+c.connections()+"\n");
                if(planOnly){log.append(seed+","+family+",composition,PLAN_PASS,"+csv(sig)+"\n");continue;}
                stage="spatial";var sp=HoldSpatialPlan.solve(c,6);
                var guard=mask(l.authored().guard(),l.size());
                for(var f:sp.flights())if(f.defensive())for(var t:f.steps())for(int q=-1;q<=1;q++)
                    require(!guard.get((t.z()+f.dx()*q)*l.size()+t.x()-f.dz()*q),"defensive staircase crosses guard architecture");
                stage="base";var physical=HoldPhysicalPlan.buildQualityBase(sp,region,seed);
                var base=HoldConstructionQuality.finish(HoldFunctionalArchitecture.furnish(HoldArchitecturalRefinement.refine(physical),true));
                stage="gate";var a=l.authored();var gate=HoldGateAssembly.build(base,a.guardSide(),false,a.guardSpan());
                require(mask(a.guard(),l.size()).intersects(mask(gate.design().room(),l.size())),"guard placement lost");
                BitSet room=mask(gate.design().room(),l.size());room.andNot(guard);require(room.isEmpty(),"guard footprint escaped reservation");
                stage="hall";var hall=HoldHallAssembly.build(gate.quality());
                stage="whole-fort";var fort=HoldFortAssembly.build(hall.quality(),gate.design(),hall.design());
                stage="final-audit";var quality=fort.quality();
                HoldQualityAudit.audit(quality);
                HoldGateAssembly.check(quality,gate.design());HoldGateAssembly.route(new HoldGateAssembly.Result(quality,gate.design()));
                HoldHallAssembly.check(quality,hall.design());HoldHallAssembly.route(new HoldHallAssembly.Result(quality,hall.design()));
                HoldFortAssembly.check(quality,fort);
                require(fort.beds().size()==7&&fort.probes().size()>=15,"required garrison program incomplete");
                stage="export";HoldFortVariationAudit.export(new HoldFortVariationAudit.Candidate(seed,l.seed(),gate,hall,fort),dir);
                passed++;accepted.add(sig);log.append(seed+","+family+",export,PASS,"+csv(sig)+"\n");
            }catch(IllegalStateException|AssertionError e){
                String message=String.valueOf(e.getMessage());failures.merge(stage,1,Integer::sum);
                System.out.println("REJECT "+seed+" "+family+" "+stage+": "+message);
                log.append(seed+","+family+","+stage+",REJECT,"+csv(message)+"\n");
            }
        }
        String summary="Architecture reservations passed "+planned+"/"+count+"; distinct signatures="+layouts.size()+"; full-fort accepted "+passed+"/"+count+"; distinct accepted="+accepted.size()+"; rejected stages="+failures;
        Files.writeString(root.resolve("seed-audit.csv"),log.toString());Files.writeString(root.resolve("summary.txt"),summary+"\n");System.out.println(summary);
        require(planOnly?planned>0:passed>0,"no accepted candidates; no unvalidated fallback");
    }
}
