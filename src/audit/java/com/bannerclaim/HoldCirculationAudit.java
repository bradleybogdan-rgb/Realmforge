package com.bannerclaim;

import java.nio.file.*;
import java.util.*;

/** Regression checks on the generated planning geometry; not physical Minecraft navigation. */
public final class HoldCirculationAudit {
    private static long checks;
    private static final String[] CULTURES={"rohan","woodland_ranger","dwarven","elvish","desert_sultanate","orcish","undead","demon"};
    private static void require(boolean value,String msg){checks++;if(!value)throw new AssertionError(msg);}
    private static int at(HoldLayoutPlan.Point p,int n){return p.z()*n+p.x();}
    private static int dist(HoldLayoutPlan.Point a,HoldLayoutPlan.Point b){return Math.abs(a.x()-b.x())+Math.abs(a.z()-b.z());}
    private static void checkBox(BitSet occupied,HoldLayoutPlan.Box b,int n){
        for(int z=b.z();z<b.endZ();z++)for(int x=b.x();x<b.endX();x++)require(!occupied.get(z*n+x),"route intersects building roof envelope");
    }
    private static void verify(HoldCirculationPlan.Plan plan){
        var a=plan.layout();int n=a.size();var court=a.courtyard().center();
        BitSet main=plan.main(),secondary=plan.secondary(),gate=plan.gatePassages(),stairs=plan.stairApproaches();
        BitSet roads=(BitSet)main.clone();roads.or(secondary);BitSet all=(BitSet)roads.clone();all.or(gate);all.or(stairs);
        require(!main.isEmpty()&&!secondary.isEmpty()&&!gate.isEmpty()&&!stairs.isEmpty(),"empty circulation class");
        require(!main.intersects(secondary)&&all.length()<=n*n,"mask bounds/disjoint road classes");
        for(var p:a.plots())checkBox(all,p.bounds(),n);
        for(var t:a.towers()){
            int radius=a.tier()==1?2:4;
            for(int z=Math.max(0,t.z()-radius);z<=Math.min(n-1,t.z()+radius);z++)for(int x=Math.max(0,t.x()-radius);x<=Math.min(n-1,t.x()+radius);x++)require(!all.get(z*n+x),"tower access conflicts with reserved footprint");
        }
        require(plan.links().size()==a.plots().size()+a.stairs().size()+1+2*(a.gates().size()-1),"all endpoints have routes");
        require(plan.anchors().size()==plan.links().size()+1,"root anchor plus destinations");
        require(plan.anchors().getFirst().point().equals(court),"courtyard root");
        Set<String> seen=new HashSet<>();
        for(var link:plan.links()){
            var target=link.target();var path=link.centerline();int width=link.width();
            require(!path.isEmpty()&&path.getFirst().equals(target.point())&&path.getLast().equals(court),"route endpoints");
            require(width==(target.role()==HoldCirculationPlan.Role.MAIN_GATE||target.role()==HoldCirculationPlan.Role.WARD_GATE?5:3),"wrong road width");
            BitSet mask=width==5?main:roads;
            for(int i=0;i<path.size();i++){
                var p=path.get(i);if(i>0)require(dist(p,path.get(i-1))==1,"noncardinal route step");
                for(int z=p.z()-width/2;z<=p.z()+width/2;z++)for(int x=p.x()-width/2;x<=p.x()+width/2;x++){
                    require(x>=0&&x<n&&z>=0&&z<n&&mask.get(z*n+x),"width clipped");
                    require(HoldLayoutPlan.contains(a.perimeter(),x,z)||gate.get(z*n+x),"road leaves enclosed domain outside gate");
                }
            }
            require(seen.add(target.role()+"/"+target.ordinal()+"/"+target.point()),"duplicate endpoint");
            switch(target.role()){
                case BUILDING_ENTRY->{var plot=a.plots().get(target.ordinal());var p=target.point();require(plot.landing().contains(p.x(),p.z()),"entry landing");
                    var b=plot.bounds();int dx=Math.max(b.x()-p.x(),Math.max(0,p.x()-(b.endX()-1))),dz=Math.max(b.z()-p.z(),Math.max(0,p.z()-(b.endZ()-1)));
                    require(dx+dz==2,"three-wide route must touch entry facade without overlap");}
                case STAIR_FOOT->{var s=a.stairs().get(target.ordinal());require(s.foot().equals(target.point())&&stairs.get(at(s.foot(),n)),"stair endpoint");}
                case MAIN_GATE,WARD_GATE->{var g=a.gates().get(target.ordinal());require(g.approach().equals(target.point())||g.inner()&&g.otherSide().equals(target.point()),"wrong gate endpoint");}
                default->throw new AssertionError("Unexpected link");
            }
        }
        for(var g:a.gates()){
            var p=g.threshold();int dx=Integer.signum(g.approach().x()-p.x()),dz=Integer.signum(g.approach().z()-p.z());
            for(int i=-2;i<=2;i++)for(int j=-1;j<=1;j++){
                int x=p.x()-dz*i+dx*j,z=p.z()+dx*i+dz*j;
                require(x>=0&&x<n&&z>=0&&z<n&&gate.get(z*n+x),"gate passage not 5-wide through wall");
            }
        }
        require(plan.wallWalks().size()==a.wards(),"wall walk components");
        Set<Integer> stairIds=new HashSet<>(),gateIds=new HashSet<>(),towerIds=new HashSet<>();
        for(var walk:plan.wallWalks()){
            require(walk.width()==3&&walk.vertices().size()>1,"walkway width/geometry");
            if(!walk.inner()||a.family()==HoldLayoutPlan.Family.CONCENTRIC)require(walk.vertices().getFirst().equals(walk.vertices().getLast()),"wall loop not closed");
            stairIds.addAll(walk.stairs());gateIds.addAll(walk.gates());towerIds.addAll(walk.towers());
        }
        require(stairIds.size()==a.stairs().size()&&gateIds.size()==a.gates().size()&&towerIds.size()==a.towers().size(),"missing elevated transition anchor");
    }
    private static String svg(HoldCirculationPlan.Plan p){
        var a=p.layout();int n=a.size();String base=HoldLayoutAudit.svg(a);
        StringBuilder path=new StringBuilder();
        // Render compact horizontal runs in each reservation layer, under original building labels.
        List<BitSet> masks=List.of(p.secondary(),p.main(),p.gatePassages(),p.stairApproaches());String[] color={"#d9ba73","#b68339","#5b9d82","#779bb7"};
        for(int k=0;k<masks.size();k++){
            BitSet b=masks.get(k);path.append("<path fill='").append(color[k]).append("' opacity='.78' d='");
            for(int z=0;z<n;z++)for(int x=0;x<n;){if(!b.get(z*n+x)){x++;continue;}int start=x;while(x<n&&b.get(z*n+x))x++;path.append("M").append(start).append(' ').append(z).append('h').append(x-start).append("v1h-").append(x-start).append("z");}
            path.append("'/>");
        }
        for(var walk:p.wallWalks()){
            path.append("<polyline fill='none' stroke='#486f94' stroke-width='1.1' stroke-dasharray='2 1' points='");
            for(var v:walk.vertices())path.append(v.x()).append(',').append(v.z()).append(' ');path.append("'/>");
        }
        return base.replace("</svg>",path+"</svg>");
    }
    private static void preview(Path path)throws Exception{
        StringBuilder out=new StringBuilder("<!doctype html><meta charset='utf-8'><title>Realmforge V7B circulation lab</title><style>body{font:15px system-ui;background:#f5f4ef;color:#24313a;margin:30px}h1{font-size:30px}h2{margin-top:32px}.grid{display:grid;grid-template-columns:repeat(auto-fit,minmax(250px,1fr));gap:16px}.card{background:#fff;border:1px solid #dbddd6;padding:12px;border-radius:8px}.card svg{display:block;width:100%;aspect-ratio:1}.sub{color:#59646c;font-size:13px}</style><h1>Realmforge | Circulation Lab V7B</h1><p>Actual generated layout reservations. No physical blocks or elevation changes. Gold: 5-block roads; light gold: 3-block paths; green: gate passages; blue: stair approaches; dashed blue: proposed elevated wall walks.</p>");
        for(int t=1;t<=4;t++){
            out.append("<h2>Level ").append(t).append(" – ").append(new String[]{"","Outpost","Fort","Keep","Castle"}[t]).append("</h2><div class='grid'>");
            for(var f:HoldLayoutPlan.families(t))for(int i=0;i<2;i++){
                var p=HoldCirculationPlan.generate("rohan",t,17L+53*i,f);verify(p);
                out.append("<article class='card'><strong>").append(f.name().replace('_',' ')).append("</strong><div class='sub'>Seed ").append(p.layout().seed()).append(" · ").append(p.links().size()).append(" routes · ").append(p.wallWalks().size()).append(" elevated components</div>").append(svg(p)).append("</article>");
            }out.append("</div>");
        }
        Files.createDirectories(path.toAbsolutePath().getParent());Files.writeString(path,out.toString());
        System.out.println("Preview written: "+path);
    }
    public static void main(String[] args)throws Exception{
        int forced=0,weighted=0,retried=0;long links=0;
        for(int t=1;t<=4;t++)for(var f:HoldLayoutPlan.families(t))for(int i=0;i<32;i++){
            var p=HoldCirculationPlan.generate(CULTURES[i%8],t,i,f);verify(p);forced++;links+=p.links().size();if(p.layout().seed()!=i)retried++;
            if(i==0)require(p.equals(HoldCirculationPlan.generate(CULTURES[i%8],t,i,f)),"deterministic route plan");
        }
        for(int t=1;t<=4;t++)for(String culture:CULTURES)for(int i=0;i<8;i++){
            long seed=HoldLayoutPlan.seed(culture,"minecraft:overworld",i*304,-i*528,t);
            var p=HoldCirculationPlan.generate(culture,t,seed);verify(p);weighted++;links+=p.links().size();if(p.layout().seed()!=seed)retried++;
        }
        System.out.println("Hold circulation audit passed: "+(forced+weighted)+" plans ("+forced+" forced, "+weighted+" culture weighted); "+links+" connected routes; "+retried+" layouts retried; "+checks+" assertions");
        if(args.length>0)preview(Path.of(args[0]));
    }
}
