package com.bannerclaim;
import java.util.*;
import java.nio.file.*;
import static com.bannerclaim.HoldCompositionV2.*;
import static com.bannerclaim.HoldLayoutPlan.*;

public final class HoldCompositionV2Audit {
    static long checks;static int plans,wings,links,bridges,wallWings,courts;static long built,base;
    static void require(boolean b,String msg){checks++;if(!b)throw new AssertionError(msg);}
    static void audit(HoldCompositionV2.Plan p){
        var l=p.circulation().layout();int n=l.size();int[] o=p.owner(),y=p.yard();BitSet reserved=p.circulation().main();reserved.or(p.circulation().secondary());reserved.or(p.circulation().gatePassages());reserved.or(p.circulation().stairApproaches());
        String label=l.tier()+" "+p.type()+" "+l.seed();int count=0;
        for(int i=0;i<o.length;i++)if(o[i]>0){count++;require(!reserved.get(i),"blocked road "+label);require(HoldLayoutPlan.contains(l.perimeter(),i%n,i/n),"out of perimeter "+label);require(o[i]<=p.masses().size(),"owner id");require(y[i]<0,"yard/building overlap");
            for(int dz=-3;dz<=3;dz++)for(int dx=-3;dx<=3;dx++)if(i%n+dx>=0&&i%n+dx<n&&i/n+dz>=0&&i/n+dz<n){int k=o[i+dz*n+dx];if(k>0)require(p.masses().get(k-1).complex()==p.masses().get(o[i]-1).complex(),"detached gap "+label);}
        }
        require(count==p.built(),"built count");require(p.used()>=p.built()&&p.used()<=p.inside(),"used area");
        for(var m:p.masses()){require(m.original().w()>=7&&m.original().d()>=7,"full-sized anchor");require(o[m.original().center().z()*n+m.original().center().x()]==m.id(),"anchor ownership");wings+=m.wings().size();base+=(long)m.original().w()*m.original().d();for(Box w:m.wings())for(int z=w.z();z<w.endZ();z++)for(int x=w.x();x<w.endX();x++)require(o[z*n+x]==m.id(),"wing ownership");}
        for(var c:p.connections()){links++;if(c.elevated())bridges++;if(c.wall()&&c.width()>3)wallWings++;require(c.width()>=3,"connector width");require(o[c.from().z()*n+c.from().x()]==c.a(),"source ownership");if(c.wall())require(p.wallContacts().get(c.to().z()*n+c.to().x()),"wall target");else{require(o[c.to().z()*n+c.to().x()]==c.b(),"target ownership");require(p.masses().get(c.a()-1).complex()==p.masses().get(c.b()-1).complex(),"complex join");}for(int i=1;i<c.centerline().size();i++){Point a=c.centerline().get(i-1),b=c.centerline().get(i);require(Math.abs(a.x()-b.x())+Math.abs(a.z()-b.z())==1,"continuity");}}
        for(var c:p.courts()){courts++;for(int z=c.bounds().z();z<c.bounds().endZ();z++)for(int x=c.bounds().x();x<c.bounds().endX();x++)require(o[z*n+x]==0&&y[z*n+x]==c.role().ordinal(),"court reservation");}
        require(p.towers().size()==l.towers().size(),"tower program");require(p.type()!=Type.DETACHED||p.connections().isEmpty(),"detached no connection");require(p.type()!=Type.MONOLITHIC||p.masses().stream().map(Mass::complex).distinct().count()==1,"monolithic group");require(p.type()!=Type.MULTI_COMPOUND||p.masses().stream().map(Mass::complex).distinct().count()>1,"multiple complexes");require(p.type()!=Type.WALL_INTEGRATED||p.connections().stream().anyMatch(Connection::wall),"wall link");
        require(l.tier()<3||p.keepRooms().contains(Room.TREASURY),"treasury belongs inside keep");built+=p.built();plans++;
    }
    static String svg(HoldCompositionV2.Plan p){var l=p.circulation().layout();int n=l.size();int[] o=p.owner(),y=p.yard();StringBuilder s=new StringBuilder("<svg viewBox='0 0 "+n+" "+n+"' xmlns='http://www.w3.org/2000/svg'>");s.append("<rect width='100%' height='100%' fill='#e5e8e1'/>");String[] colors={"#b8a17b","#b2c2a0","#c2d4b4","#d9c6a1","#a7bd99","#c7b28d","#d5bc8f","#dcd1b7","#d5e0ce"};
        for(int z=0;z<n;z++){int x=0;while(x<n){int a=z*n+x,id=o[a],v=y[a],end=x+1;while(end<n&&o[z*n+end]==id&&y[z*n+end]==v)end++;if(id>0||v>=0){String col=id>0?(p.masses().get(id-1).complex()==p.masses().getFirst().complex()?"#536b81":"#977e65"):colors[v];s.append("<rect x='"+x+"' y='"+z+"' width='"+(end-x)+"' height='1.03' fill='"+col+"'/>");}x=end;}}
        for(var w:l.walls())s.append("<path d='M"+w.a().x()+" "+w.a().z()+"L"+w.b().x()+" "+w.b().z()+"' stroke='#394553' stroke-width='2.4'/>");
        for(var g:l.gates())s.append("<circle cx='"+g.threshold().x()+"' cy='"+g.threshold().z()+"' r='2.3' fill='#e2a33b'/>");
        for(var t:p.towers()){Point q=t.anchor();if(t.shape()==TowerShape.SQUARE)s.append("<rect x='"+(q.x()-2)+"' y='"+(q.z()-2)+"' width='4' height='4' fill='#34485a'/>");else s.append("<circle cx='"+q.x()+"' cy='"+q.z()+"' r='3' fill='#34485a'/>");}
        for(var c:p.connections())if(c.elevated()){s.append("<polyline points='");for(Point q:c.centerline())s.append(q.x()+","+q.z()+" ");s.append("' fill='none' stroke='#8559b2' stroke-width='2.5' stroke-dasharray='2 1'/>");}
        int fs=Math.max(2,n/58);for(var m:p.masses())s.append("<text x='"+m.original().center().x()+"' y='"+m.original().center().z()+"' text-anchor='middle' fill='white' font-size='"+fs+"'>"+m.role()+"</text>");return s.append("</svg>").toString();
    }
    public static void main(String[] args)throws Exception{
        String[] cultures={"rohan","dwarven","elvish","woodland_ranger","desert_sultanate","orcish","undead","demon"};StringBuilder gallery=new StringBuilder("<!doctype html><meta charset=utf-8><title>Realmforge V7B.2 Composition Lab</title><style>body{font:16px system-ui;background:#17212c;color:#e8ecf0;margin:24px}main{display:grid;grid-template-columns:repeat(auto-fit,minmax(330px,1fr));gap:18px}article{padding:14px;background:#253342;border-radius:9px}svg{width:100%;background:#e5e8e1}h2{font-size:17px}small{color:#c4cbd4}</style><h1>Realmforge | V7B.2 Composition Lab</h1><p>Actual planning output; blue = keep complex, brown = other masses, pale colors = yards, gold = gates, dashed purple = reserved elevated galleries. No physical blocks yet.</p><main>");
        for(int t=1;t<=4;t++)for(Type type:types(t))for(int seed=0;seed<8;seed++){
            String culture=cultures[seed];Purpose purpose=Purpose.values()[seed%Purpose.values().length];var p=generate(culture,t,seed*101L+31,type,purpose,Climate.values()[seed%5]);audit(p);
            if(seed<2)gallery.append("<article><h2>L"+t+" · "+type+" · "+culture+"</h2><small>"+p.purpose()+" / "+p.circulation().layout().family()+" / "+p.masses().size()+" masses / "+p.connections().size()+" joins</small>"+svg(p)+"<p>"+p.grammar().massing()+" · "+p.materials().masonry()+"</p></article>");
        }
        for(int t=1;t<=4;t++)for(int i=0;i<cultures.length;i++){var p=generate(cultures[i],t,957+i,Purpose.MILITARY,Climate.COLD);audit(p);}
        var a=generate("dwarven",4,2001,Type.HYBRID,Purpose.ROYAL,Climate.COLD);var b=generate("dwarven",4,2001,Type.HYBRID,Purpose.ROYAL,Climate.ARID);require(Arrays.equals(a.owner(),b.owner())&&a.grammar().equals(b.grammar())&&a.connections().equals(b.connections())&&!a.materials().equals(b.materials()),"climate changes palette not composition");require(!a.materials().masonry().contains("sandstone"),"cold excludes sandstone");
        if(args.length>0){Path out=Path.of(args[0]);Files.createDirectories(out.toAbsolutePath().getParent());Files.writeString(out,gallery.append("</main>").toString());}
        System.out.printf("PASS %d plans, %,d checks, %d wings, %d links (%d elevated, %d broad wall joins), %d courts, built=%d base=%d%n",plans,checks,wings,links,bridges,wallWings,courts,built,base);
    }
}
