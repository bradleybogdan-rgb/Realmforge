package com.bannerclaim;
import java.util.*;
import java.nio.file.*;
import static com.bannerclaim.HoldSpatialPlan.*;
import static com.bannerclaim.HoldCompositionV2.*;
import static com.bannerclaim.HoldLayoutPlan.*;

public final class HoldSpatialAudit {
    static long checks,centers,anchors,headroom;static int plans,stairs,wallStairs,gateChecks,galleries,wallJoins,upperFloors;
    static void require(boolean v,String s){checks++;if(!v)throw new AssertionError(s);}
    static int idx(Cell a,int n){return a.z()*n+a.x();}static int key(Cell a,int n){return a.y()*n*n+idx(a,n);}
    static long edge(Cell a,Cell b,int n){int x=key(a,n),y=key(b,n);return ((long)Math.min(x,y)<<32)|(Math.max(x,y)&0xffffffffL);}
    static void audit(HoldSpatialPlan.Plan p){var c=p.composition();var l=c.circulation().layout();int n=l.size(),plane=n*n;var s=p.support();var a=p.clearance();var w=p.centers();int h=s.size();
        Set<Long> slopes=new HashSet<>();Set<Integer> treads=new HashSet<>();
        for(var f:p.flights()){
            stairs++;if(f.defensive())wallStairs++;var q=f.steps();require(q.getLast().y()-q.getFirst().y()==STOREY,"four-block stair rise");
            for(int j=0;j<q.size();j++){Cell t=q.get(j);if(j>0){Cell prev=q.get(j-1);require(t.x()-prev.x()==f.dx()&&t.z()-prev.z()==f.dz()&&t.y()-prev.y()>=0&&t.y()-prev.y()<=1,"no jump or gap");slopes.add(edge(prev,t,n));}treads.add(key(t,n));
                for(int k=-1;k<=1;k++){int x=t.x()-f.dz()*k,z=t.z()+f.dx()*k,i=z*n+x;require(x>=0&&x<n&&z>=0&&z<n,"stair bounds");require(s.get(t.y()).get(i),"missing stair support");for(int dy=1;dy<=HEADROOM;dy++)require(a.get(t.y()+dy).get(i)&&!s.get(t.y()+dy).get(i),"stair headroom");}
            }
        }
        for(int y=0;y<h;y++){require(!s.get(y).intersects(a.get(y)),"support in clearance");headroom+=a.get(y).cardinality();require(s.get(y).length()<=plane&&a.get(y).length()<=plane,"bounds");
            for(int i=w.get(y).nextSetBit(0);i>=0;i=w.get(y).nextSetBit(i+1)){require(s.get(y).get(i),"support at navigation center");for(int dy=1;dy<=HEADROOM;dy++)require(y+dy<h&&a.get(y+dy).get(i),"center headroom");if(!treads.contains(y*plane+i))for(int dz=-1;dz<=1;dz++)for(int dx=-1;dx<=1;dx++){int x=i%n+dx,z=i/n+dz;require(x>=0&&x<n&&z>=0&&z<n&&s.get(y).get(z*n+x),"flat 3-wide support");}}
        }
        var road=c.circulation().main();road.or(c.circulation().secondary());for(int i=road.nextSetBit(0);i>=0;i=road.nextSetBit(i+1)){require(s.get(0).get(i),"reserved road support");for(int y=1;y<=HEADROOM;y++)require(a.get(y).get(i)&&!s.get(y).get(i),"road headroom");}
        // Independent traversal from courtyard over the exported center and stair graph.
        Point root=l.courtyard().center();int start=root.z()*n+root.x();BitSet seen=new BitSet(h*plane);ArrayDeque<Integer> q=new ArrayDeque<>();seen.set(start);q.add(start);
        while(!q.isEmpty()){int i=q.removeFirst(),y=i/plane,x=i%n,z=i/n%n;Cell v=new Cell(x,y,z);for(int[] d:DIR)for(int dy=-1;dy<=1;dy++){int xx=x+d[0],zz=z+d[1],yy=y+dy;if(xx<0||xx>=n||zz<0||zz>=n||yy<0||yy>=h||!w.get(yy).get(zz*n+xx))continue;Cell to=new Cell(xx,yy,zz);int k=key(to,n);if(!seen.get(k)&&(dy==0||slopes.contains(edge(v,to,n)))){seen.set(k);q.add(k);}}}
        require(seen.cardinality()==p.reached()&&p.reached()==p.total(),"all exported centers connected");centers+=p.total();
        for(var target:p.anchors()){require(seen.get(key(target.cell(),n)),"missing "+target.role());anchors++;if(target.role()==HoldSpatialPlan.Role.FLOOR&&target.cell().y()>0)upperFloors++;}
        for(var j:c.connections()){if(j.elevated())galleries++;if(j.wall())wallJoins++;}
        require(p.gateChecks().size()==l.gates().stream().filter(Gate::inner).count(),"each inner gate checked");for(var g:p.gateChecks()){require(g.separates(),"closed ward separation");gateChecks++;}
        require(p.flights().stream().filter(Flight::defensive).count()==l.stairs().size(),"all wall stair reservations used");
        plans++;
    }
    static String svg(HoldSpatialPlan.Plan p,int level){var l=p.composition().circulation().layout();int n=l.size();var support=p.support();var path=p.centers();StringBuilder s=new StringBuilder("<svg viewBox='0 0 "+n+" "+n+"' xmlns='http://www.w3.org/2000/svg'><rect width='100%' height='100%' fill='#122438'/>");int[] owner=p.composition().owner();
        for(int z=0;z<n;z++)for(int x=0;x<n;){int i=z*n+x,kind=support.get(level).get(i)?path.get(level).get(i)?2:1:owner[i]>0?3:0,end=x+1;while(end<n){int j=z*n+end,v=support.get(level).get(j)?path.get(level).get(j)?2:1:owner[j]>0?3:0;if(v!=kind)break;end++;}if(kind>0)s.append("<rect x='").append(x).append("' y='").append(z).append("' width='").append(end-x).append("' height='1.02' fill='").append(kind==2?"#a0d7c3":kind==1?"#447c83":"#334963").append("'/>");x=end;}
        for(var w:l.walls())s.append("<path d='M"+w.a().x()+" "+w.a().z()+"L"+w.b().x()+" "+w.b().z()+"' stroke='#8195b0' stroke-width='.65' fill='none'/>");
        for(var f:p.flights())for(var t:f.steps())if(t.y()>=level&&t.y()<=level+STOREY)s.append("<rect x='"+(t.x()-.45)+"' y='"+(t.z()-.45)+"' width='.9' height='.9' fill='#f1b75a'/>");
        for(var a:p.anchors())if(a.cell().y()==level&&(a.role()==HoldSpatialPlan.Role.FLOOR||a.role()==HoldSpatialPlan.Role.TOWER||a.role()==HoldSpatialPlan.Role.GATE))s.append("<circle cx='"+a.cell().x()+"' cy='"+a.cell().z()+"' r='1.1' fill='#f7db91'/>");
        return s.append("</svg>").toString();}
    static String iso(HoldSpatialPlan.Plan p){var l=p.composition().circulation().layout();int n=l.size();var d=p.support();StringBuilder s=new StringBuilder("<svg viewBox='0 0 360 230' xmlns='http://www.w3.org/2000/svg'><rect width='360' height='230' fill='#122438'/>");double scale=152.0/n;
        // Actual reserved support cells, projected as horizontal diamonds; not building shells.
        for(int y=0;y<d.size();y++)for(int z=0;z<n;z++)for(int x=0;x<n;){if(!d.get(y).get(z*n+x)){x++;continue;}int end=x+1;while(end<n&&d.get(y).get(z*n+end))end++;double xx=180+(x-z)*scale,yy=50+(x+z)*scale*.45-y*2.5,run=(end-x)*scale;String col=y==0?"#577b88":y%STOREY==0?"#b0dacc":"#e6b05e";s.append(String.format(Locale.ROOT,"<path d='M%.2f %.2fl%.2f %.2fl%.2f %.2fl%.2f %.2fZ' fill='%s'/>",xx,yy,run,run*.45,-scale,scale*.45,-run,-run*.45,col));x=end;}
        return s.append("</svg>").toString();}
    public static void main(String[] args)throws Exception{
        String[] cultures={"rohan","dwarven","elvish","woodland_ranger","desert_sultanate","orcish","undead","demon"};StringBuilder html=new StringBuilder("<!doctype html><meta charset=utf-8><title>Realmforge V7B.3 | Spatial navigation lab</title><style>body{background:#101c2a;color:#e3edf2;font:16px system-ui;margin:24px}main{display:grid;grid-template-columns:repeat(auto-fit,minmax(340px,1fr));gap:16px}article{background:#203147;padding:16px;border-radius:8px}svg{width:100%;display:block}h2{font-size:17px}.views{display:grid;grid-template-columns:1fr 1fr;gap:8px}small{color:#c5d3e3}h3{font-size:13px;margin:10px 0 5px}</style><h1>Realmforge | V7B.3 Spatial navigation lab</h1><p>Actual 3D route reservations, not castle renders. Teal = walkable center/clear support; muted blue = mass envelope; amber = stair treads and anchors. Relative elevation in blocks.</p><main>");
        for(int tier=1;tier<=4;tier++)for(var type:types(tier))for(int seed=0;seed<4;seed++){
            var p=HoldSpatialPlan.generate(cultures[seed*2],tier,31+seed*101,type,Purpose.values()[(seed+tier)%7],Climate.values()[seed]);audit(p);
            if(seed==0){var l=p.composition().circulation().layout();html.append("<article><h2>L"+tier+" · "+type+"</h2><small>"+l.family()+" / "+p.composition().purpose()+" · "+p.flights().size()+" stair flights · "+p.anchors().size()+" anchors</small><div class='views'><div><h3>Ground level</h3>"+svg(p,0)+"</div><div><h3>Upper deck +4</h3>"+svg(p,STOREY)+"</div></div><h3>3D support reservation</h3>"+iso(p)+"</article>");}
        }
        for(int i=0;i<cultures.length;i++){var p=HoldSpatialPlan.generate(cultures[i],4,503+i,Type.HYBRID,Purpose.values()[i%7],Climate.values()[i%5]);audit(p);}
        var a=HoldSpatialPlan.generate("dwarven",4,2001,Type.HYBRID,Purpose.ROYAL,Climate.COLD);var b=HoldSpatialPlan.generate("dwarven",4,2001,Type.HYBRID,Purpose.ROYAL,Climate.ARID);require(a.support().equals(b.support())&&a.centers().equals(b.centers())&&a.flights().equals(b.flights()),"climate independent geometry");require(!a.composition().materials().equals(b.composition().materials()),"different climate material");
        if(args.length>0){Path f=Path.of(args[0]);Files.createDirectories(f.toAbsolutePath().getParent());Files.writeString(f,html.append("</main>").toString());}
        System.out.printf("PASS %d plans, %,d assertions, %,d connected centers, %,d anchors, %d flights (%d wall), %d upper floor anchors, %d galleries, %d wall joins, %d closed inner gates, %,d headroom cells%n",plans,checks,centers,anchors,stairs,wallStairs,upperFloors,galleries,wallJoins,gateChecks,headroom);
    }
}
