package com.bannerclaim;

import java.nio.file.*;
import java.util.*;

/** Pure Java layout geometry audit and inspectable SVG gallery. No Minecraft required. */
public final class HoldLayoutAudit {
    private static final String[] CULTURES={"rohan","woodland_ranger","dwarven","elvish","desert_sultanate","orcish","undead","demon"};
    private static long checks;
    private static void require(boolean ok,String msg){checks++;if(!ok)throw new AssertionError(msg);}
    private static boolean overlap(HoldLayoutPlan.Box a,HoldLayoutPlan.Box b){return a.x()<b.endX()&&b.x()<a.endX()&&a.z()<b.endZ()&&b.z()<a.endZ();}
    private static boolean on(HoldLayoutPlan.Point p,HoldLayoutPlan.Wall w){var a=w.a();var b=w.b();return (long)(p.x()-a.x())*(b.z()-a.z())==(long)(p.z()-a.z())*(b.x()-a.x())&&p.x()>=Math.min(a.x(),b.x())&&p.x()<=Math.max(a.x(),b.x())&&p.z()>=Math.min(a.z(),b.z())&&p.z()<=Math.max(a.z(),b.z());}
    private static void inside(HoldLayoutPlan.Plan p,HoldLayoutPlan.Box b){
        for(int z=b.z();z<b.endZ();z++)for(int x=b.x();x<b.endX();x++)require(x>=0&&z>=0&&x<p.size()&&z<p.size()&&HoldLayoutPlan.contains(p.perimeter(),x,z),"reserved area outside perimeter "+p.family());
    }
    private static void verify(HoldLayoutPlan.Plan p){
        require(p.version()==1&&HoldLayoutPlan.families(p.tier()).contains(p.family()),"version/tier");
        require(p.size()<p.tier()*48,"nominal planning envelope");
        require(p.plots().getFirst().role()==HoldLayoutPlan.Role.KEEP,"keep present");
        require(p.plots().size()>=new int[]{0,2,4,6,8}[p.tier()],"required program count");
        require(p.gates().size()==p.wards(),"gate per enclosure");
        require(p.stairs().size()>=(p.tier()==1?1:2),"wall access anchors");
        require(p.towers().size()==p.perimeter().size(),"tower anchors");
        List<HoldLayoutPlan.Box> reserved=new ArrayList<>();reserved.add(p.courtyard());
        for(var g:p.gates()){
            require(g.width()==5&&p.walls().stream().anyMatch(w->w.inner()==g.inner()&&on(g.threshold(),w)),"gate on correct wall");
            require(g.reserve().contains(g.approach().x(),g.approach().z()),"gate approach");reserved.add(g.reserve());
            if(g.inner()){require(g.otherReserve()!=null&&g.otherReserve().contains(g.otherSide().x(),g.otherSide().z()),"both ward approaches");reserved.add(g.otherReserve());}
        }
        for(var stair:p.stairs()){
            require(p.walls().stream().anyMatch(w->on(stair.wall(),w)),"stair attached to wall");
            require(stair.reserve().contains(stair.foot().x(),stair.foot().z()),"stair landing");reserved.add(stair.reserve());
        }
        for(int i=0;i<reserved.size();i++){inside(p,reserved.get(i));for(int j=0;j<i;j++)require(!overlap(reserved.get(i),reserved.get(j)),"overlapping circulation reservations "+p.family());}
        for(int i=0;i<p.plots().size();i++){
            var a=p.plots().get(i);inside(p,a.bounds());inside(p,a.landing());
            require(a.ward()>=0&&a.ward()<p.wards(),"valid ward");
            require(a.landing().contains(a.entrance().x(),a.entrance().z())&&!overlap(a.landing(),a.bounds()),"door approach");
            for(var r:reserved)require(!overlap(a.bounds(),r)&&!overlap(a.landing(),r),"plot clips circulation reservation");
            for(int j=0;j<i;j++){var b=p.plots().get(j);require(a.bounds().separated(b.bounds()),"roof envelope clearance");require(!overlap(a.landing(),b.bounds())&&!overlap(b.landing(),a.bounds())&&!overlap(a.landing(),b.landing()),"door approach obstructed");}
            for(var wall:p.walls())if(wall.inner())for(int x=a.bounds().x();x<a.bounds().endX();x++)for(int z=a.bounds().z();z<a.bounds().endZ();z++)require(!on(new HoldLayoutPlan.Point(x,z),wall),"plot crosses ward wall");
        }
    }
    private static String rect(HoldLayoutPlan.Box b,String fill,String stroke){return "<rect x='"+b.x()+"' y='"+b.z()+"' width='"+b.w()+"' height='"+b.d()+"' fill='"+fill+"' stroke='"+stroke+"' stroke-width='.7'/>";}
    static String svg(HoldLayoutPlan.Plan p){
        StringBuilder s=new StringBuilder("<svg xmlns='http://www.w3.org/2000/svg' viewBox='0 0 "+p.size()+" "+p.size()+"' role='img' aria-label='"+p.family()+" layout'>");
        s.append("<rect width='100%' height='100%' fill='#e9eadf'/><polygon fill='#f4f2e5' stroke='none' points='");
        for(var v:p.perimeter())s.append(v.x()).append(',').append(v.z()).append(' ');s.append("'/>");
        for(var wall:p.walls())s.append("<line x1='").append(wall.a().x()).append("' y1='").append(wall.a().z()).append("' x2='").append(wall.b().x()).append("' y2='").append(wall.b().z()).append("' stroke='#666d70' stroke-width='2.5'/>");
        for(var t:p.towers()){int r=p.tier()==1?2:4;s.append(rect(new HoldLayoutPlan.Box(t.x()-r,t.z()-r,2*r,2*r),"#879097","#4e555c"));}
        s.append(rect(p.courtyard(),"#dfc8a2","#ab865d"));
        for(var g:p.gates()){
            s.append(rect(g.reserve(),"#d7e6cf","#7b9c70"));if(g.otherReserve()!=null)s.append(rect(g.otherReserve(),"#d7e6cf","#7b9c70"));
            s.append("<circle cx='").append(g.threshold().x()).append("' cy='").append(g.threshold().z()).append("' r='2.5' fill='#4e887b'/>");
        }
        for(var a:p.stairs()){
            s.append(rect(a.reserve(),"#d6e3ed","#7798b2"));s.append("<line x1='").append(a.wall().x()).append("' y1='").append(a.wall().z()).append("' x2='").append(a.foot().x()).append("' y2='").append(a.foot().z()).append("' stroke='#7798b2' stroke-width='1.2' stroke-dasharray='1.5 1'/>");
        }
        for(var a:p.plots()){
            s.append(rect(a.landing(),"#d7e6cf","#7b9c70"));s.append(rect(a.bounds(),a.role()==HoldLayoutPlan.Role.KEEP?"#768b9d":"#ba9970","#6b6459"));
            var q=a.bounds().center();s.append("<text x='").append(q.x()).append("' y='").append(q.z()+.8).append("' font-size='").append(p.tier()==1?2:3).append("' text-anchor='middle' fill='#202a32'>").append(a.role().name().substring(0,Math.min(4,a.role().name().length()))).append("</text>");
        }
        return s.append("</svg>").toString();
    }
    private static void preview(Path path)throws Exception{
        StringBuilder out=new StringBuilder("<!doctype html><meta charset='utf-8'><title>Realmforge V7A layout lab</title><style>body{font:15px system-ui;background:#f5f4ef;color:#24313a;margin:32px}h1{font-size:30px}h2{margin-top:32px}.grid{display:grid;grid-template-columns:repeat(auto-fit,minmax(220px,1fr));gap:15px}.card{background:#fff;border:1px solid #dbddd6;padding:12px;border-radius:8px}.card svg{display:block;width:100%;aspect-ratio:1}.sub{color:#59646c;font-size:13px}.legend{line-height:1.7}</style><h1>Realmforge | Fortress Layout Lab</h1><p>V7A planning geometry — actual generated plans, not in-game buildings. No roads or physical stairs have been built yet.</p><p class='legend'>Grey = walls/tower anchors · blue = keep · tan = building envelopes · gold = banner courtyard · green = gate/door approaches · pale blue = wall-stair reservations.</p>");
        for(int t=1;t<=4;t++){
            out.append("<h2>Level ").append(t).append(" – ").append(new String[]{"","Outpost","Fort","Keep","Castle"}[t]).append("</h2><div class='grid'>");
            for(var f:HoldLayoutPlan.families(t))for(int i=0;i<2;i++){
                var p=HoldLayoutPlan.generate("rohan",t,17L+i*53,f);out.append("<div class='card'><strong>").append(f.name().replace('_',' ')).append("</strong><div class='sub'>Seed ").append(p.seed()).append(" · ").append(p.plots().size()).append(" plots · ").append(p.wards()).append(" ward(s)</div>").append(svg(p)).append("</div>");
            }out.append("</div>");
        }
        Files.createDirectories(path.toAbsolutePath().getParent());Files.writeString(path,out.toString());System.out.println("Preview written: "+path);
    }
    public static void main(String[] args)throws Exception{
        int forced=0,weighted=0;
        for(int t=1;t<=4;t++)for(var f:HoldLayoutPlan.families(t)){
            Set<String> shapes=new HashSet<>();Set<String> arrangements=new HashSet<>();
            for(int i=0;i<64;i++){
                var p=HoldLayoutPlan.generate(CULTURES[i%8],t,i,f);verify(p);forced++;
                shapes.add(p.perimeter().toString());arrangements.add(p.plots().stream().map(a->a.bounds().toString()).toList().toString());
                if(i<2)require(p.equals(HoldLayoutPlan.generate(CULTURES[i%8],t,i,f)),"deterministic plan");
            }
            require(shapes.size()>1&&arrangements.size()>1,"family lacks variation");
        }
        for(int t=1;t<=4;t++)for(String culture:CULTURES)for(int i=0;i<16;i++){
            long seed=HoldLayoutPlan.seed(culture,"minecraft:overworld",i*304,-i*528,t);
            var p=HoldLayoutPlan.generate(culture,t,seed);verify(p);weighted++;
        }
        System.out.println("Hold layout audit passed: "+forced+" forced-family and "+weighted+" culture-weighted plans; "+checks+" checks");
        if(args.length>0)preview(Path.of(args[0]));
    }
}
