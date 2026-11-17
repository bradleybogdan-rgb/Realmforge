package com.bannerclaim;

import java.util.*;

/** V7B schematic-space reservations. No block writes, elevations or live pathfinding. */
final class HoldCirculationPlan {
    static final int VERSION=1, MAIN=5, SECONDARY=3;
enum Role { COURT, MAIN_GATE, WARD_GATE, STAIR_FOOT, BUILDING_ENTRY, GALLERY_FOOT, BAILEY_ENTRY, COTTAGE_ENTRY }
    record Anchor(Role role, int ordinal, HoldLayoutPlan.Point point) {}
    record Link(Anchor target,int width,List<HoldLayoutPlan.Point> centerline) {}
    record WallWalk(int index,boolean inner,int width,List<HoldLayoutPlan.Point> vertices,List<Integer> stairs,List<Integer> gates,List<Integer> towers) {}
    record Plan(HoldLayoutPlan.Plan layout,List<Anchor> anchors,List<Link> links,List<WallWalk> wallWalks,
                BitSet main,BitSet secondary,BitSet gatePassages,BitSet stairApproaches) {
        Plan { main=(BitSet)main.clone();secondary=(BitSet)secondary.clone();gatePassages=(BitSet)gatePassages.clone();stairApproaches=(BitSet)stairApproaches.clone(); }
        @Override public BitSet main(){return (BitSet)main.clone();}
        @Override public BitSet secondary(){return (BitSet)secondary.clone();}
        @Override public BitSet gatePassages(){return (BitSet)gatePassages.clone();}
        @Override public BitSet stairApproaches(){return (BitSet)stairApproaches.clone();}
    }
    private HoldCirculationPlan(){}
    static Plan generate(String culture,int tier,long seed,HoldLayoutPlan.Family family){return generate(culture,tier,seed,family,4);}
    static Plan generate(String culture,int tier,long seed,HoldLayoutPlan.Family family,int rise){
        // Retain the selected topology. Failed paths trigger a new plan, never a smaller road.
        for(int i=0;i<32;i++){
            long variant=i==0?seed:seed+0x9e3779b97f4a7c15L*i;
            try {Plan result=connect(HoldLayoutPlan.generate(culture,tier,variant,family,rise));if(result!=null)return result;}
            catch(IllegalStateException rejected){ /* bounded layout retry */ }
        }
        throw new IllegalStateException("No connected plan for "+tier+" "+family+" seed="+seed);
    }
    static Plan generate(String culture,int tier,long seed){
        return generate(culture,tier,seed,HoldLayoutPlan.generate(culture,tier,seed).family());
    }
    static Plan generate(String culture,int tier,long seed,int rise){return generate(culture,tier,seed,HoldLayoutPlan.generate(culture,tier,seed).family(),rise);}
    static Plan connect(HoldLayoutPlan.Plan layout){return new Router(layout).build();}
    private static final class Router {
        final HoldLayoutPlan.Plan layout;final int n;final BitSet walls,plots,towers,domain,gate=new BitSet(),stair=new BitSet(),main=new BitSet(),secondary=new BitSet();
        final BitSet architectureObstacles=new BitSet();
        final List<Anchor> anchors=new ArrayList<>();final List<Link> links=new ArrayList<>();
        Router(HoldLayoutPlan.Plan layout){this.layout=layout;n=layout.size();walls=new BitSet(n*n);plots=new BitSet(n*n);towers=new BitSet(n*n);domain=new BitSet(n*n);}
        int at(int x,int z){return z*n+x;}boolean in(int x,int z){return x>=0&&z>=0&&x<n&&z<n;}
        HoldLayoutPlan.Point point(int i){return new HoldLayoutPlan.Point(i%n,i/n);}
        boolean paint(BitSet mask,int x,int z,int radius,boolean clip){
            for(int dz=-radius;dz<=radius;dz++)for(int dx=-radius;dx<=radius;dx++){
                if(!in(x+dx,z+dz)){if(!clip)return false;}else mask.set(at(x+dx,z+dz));
            }return true;
        }
        void box(BitSet mask,HoldLayoutPlan.Box b){for(int z=b.z();z<b.endZ();z++)for(int x=b.x();x<b.endX();x++)if(in(x,z))mask.set(at(x,z));}
        List<HoldLayoutPlan.Point> line(HoldLayoutPlan.Point a,HoldLayoutPlan.Point b){
            List<HoldLayoutPlan.Point> result=new ArrayList<>();int x=a.x(),z=a.z(),dx=Math.abs(b.x()-x),dz=-Math.abs(b.z()-z),sx=Integer.signum(b.x()-x),sz=Integer.signum(b.z()-z),e=dx+dz;
            while(true){result.add(new HoldLayoutPlan.Point(x,z));if(x==b.x()&&z==b.z())break;int t=2*e;if(t>=dz){e+=dz;x+=sx;}if(t<=dx){e+=dx;z+=sz;}}
            return result;
        }
        void band(BitSet mask,HoldLayoutPlan.Point a,HoldLayoutPlan.Point b,int radius){for(var p:line(a,b))paint(mask,p.x(),p.z(),radius,true);}
        boolean raster(){
            for(int z=0;z<n;z++)for(int x=0;x<n;x++)if(HoldLayoutPlan.contains(layout.perimeter(),x,z))domain.set(at(x,z));
            for(var w:layout.walls())band(walls,w.a(),w.b(),1);
            for(var t:layout.towers())paint(towers,t.x(),t.z(),layout.tier()==1?2:4,true);
            for(var p:layout.plots())box(plots,p.bounds());
            var authored=layout.authored();
            if(authored!=null){
                box(plots,authored.guard());
if(authored.shared()!=null)box(plots,authored.shared().room());
for(var c:authored.cottages())box(plots,c.bounds());
if(authored.bailey()!=null){var b=authored.bailey();for(var q:List.of(b.wall(),b.gatehouse()))for(int z=q.z();z<q.endZ();z++)for(int x=q.x();x<q.endX();x++)if(b.solid(x,z))architectureObstacles.set(at(x,z));}
if(authored.gallery()!=null)for(var pier:authored.gallery().piers())architectureObstacles.set(at(pier.x(),pier.z()));
                for(var g:layout.gates()){
                    var t=g.threshold();int ix=Integer.signum(g.approach().x()-t.x()),iz=Integer.signum(g.approach().z()-t.z());
                    for(int u=-6;u<=6;u++)if(Math.abs(u)>=3)for(int v=-3;v<=3;v++){
                        int x=t.x()+iz*u+ix*v,z=t.z()-ix*u+iz*v;
                        if(in(x,z))architectureObstacles.set(at(x,z));
                    }
                }
                if(authored.annex()!=null)box(plots,authored.annex());
            }
            for(var g:layout.gates()){
                // Opening is a 5-wide strip, from the interior landing through the
                // actual wall; for outer gates only reserve the in-envelope exterior part.
                BitSet passage=new BitSet();band(passage,g.approach(),g.otherSide(),2);
                if(passage.intersects(plots)||passage.intersects(towers))return false;
                gate.or(passage);walls.andNot(passage);domain.or(passage);
            }
            for(var a:layout.stairs()){
                BitSet approach=new BitSet();band(approach,a.foot(),a.wall(),1);
                // Vertical transition ends against wall, never opens a ground-level wall hole.
                if(approach.intersects(towers))return false;
                approach.andNot(walls);approach.and(domain);
                if(approach.intersects(plots))return false;stair.or(approach);
                if(authored!=null){
                    int dx=Integer.signum(a.wall().x()-a.foot().x()),dz=Integer.signum(a.wall().z()-a.foot().z());
                    int len=Math.abs(a.wall().x()-a.foot().x())+Math.abs(a.wall().z()-a.foot().z());
                    for(int j=len-6;j<=len;j++)for(int q=-1;q<=1;q++){
                        int x=a.foot().x()+dx*j-dz*q,z=a.foot().z()+dz*j+dx*q;if(in(x,z))architectureObstacles.set(at(x,z));
                    }
                }
            }
            return true;
        }
        boolean[] valid(int radius){
            BitSet blocked=(BitSet)walls.clone();blocked.or(plots);blocked.or(towers);blocked.or(architectureObstacles);
            boolean[] good=new boolean[n*n];
            for(int z=radius;z<n-radius;z++)for(int x=radius;x<n-radius;x++){
                boolean ok=true;for(int zz=z-radius;zz<=z+radius&&ok;zz++)for(int xx=x-radius;xx<=x+radius;xx++)if(!domain.get(at(xx,zz))||blocked.get(at(xx,zz))){ok=false;break;}
                good[at(x,z)]=ok;
            }return good;
        }
        int[] bfs(boolean[] valid,int root){
            int[] parent=new int[n*n],q=new int[n*n];Arrays.fill(parent,-1);if(!valid[root])return parent;int head=0,tail=0;q[tail++]=root;parent[root]=root;
            while(head<tail){int i=q[head++],x=i%n,z=i/n;
                for(int j:new int[]{x>0?i-1:-1,x<n-1?i+1:-1,z>0?i-n:-1,z<n-1?i+n:-1})if(j>=0&&valid[j]&&parent[j]<0){parent[j]=i;q[tail++]=j;}}
            return parent;
        }
        boolean link(Anchor a,int width,int[] parents){
            int i=at(a.point.x(),a.point.z());if(parents[i]<0)return false;List<HoldLayoutPlan.Point> path=new ArrayList<>();
            while(true){var p=point(i);path.add(p);paint(width==MAIN?main:secondary,p.x(),p.z(),width/2,false);if(parents[i]==i)break;i=parents[i];}
            anchors.add(a);links.add(new Link(a,width,List.copyOf(path)));return true;
        }
        int[] order(HoldLayoutPlan.Box b){int[] q=new int[b.w()*b.d()];int j=0;for(int z=b.z();z<b.endZ();z++)for(int x=b.x();x<b.endX();x++)q[j++]=at(x,z);return q;}
        HoldLayoutPlan.Point landing(HoldLayoutPlan.Plot p,int[] parent){
            // Choose the outer row of the 2x3 landing; 3-wide corridor reaches
            // the actual facade without overlapping its reserved roof envelope.
            int best=-1,score=Integer.MAX_VALUE;for(int i:order(p.landing()))if(parent[i]>=0){var q=point(i);
                if(p.landing().w()==2&&q.z()!=p.landing().center().z()||p.landing().d()==2&&q.x()!=p.landing().center().x())continue;
                int dist=Math.abs(q.x()-p.entrance().x())+Math.abs(q.z()-p.entrance().z());if(dist<score){score=dist;best=i;}}
            return best<0?null:point(best);
        }
        boolean on(HoldLayoutPlan.Point p,HoldLayoutPlan.Wall w){var a=w.a();var b=w.b();return (long)(p.x()-a.x())*(b.z()-a.z())==(long)(p.z()-a.z())*(b.x()-a.x())&&p.x()>=Math.min(a.x(),b.x())&&p.x()<=Math.max(a.x(),b.x())&&p.z()>=Math.min(a.z(),b.z())&&p.z()<=Math.max(a.z(),b.z());}
        List<WallWalk> walks(){
            // One continuous outer loop; inner ring or single cross-wall as separate
            // elevated route. Gatehouse decks and stair tops are explicit connections.
            List<WallWalk> out=new ArrayList<>();for(boolean inner:new boolean[]{false,true}){
                var ws=layout.walls().stream().filter(w->w.inner()==inner).toList();if(ws.isEmpty())continue;
                List<HoldLayoutPlan.Point> vs=new ArrayList<>();vs.add(ws.getFirst().a());for(var w:ws){if(!vs.getLast().equals(w.a()))return List.of();vs.add(w.b());}
                List<Integer> stairs=new ArrayList<>(),gates=new ArrayList<>();
                for(int i=0;i<layout.stairs().size();i++){var p=layout.stairs().get(i).wall();if(ws.stream().anyMatch(w->on(p,w)))stairs.add(i);}
                for(int i=0;i<layout.gates().size();i++)if(layout.gates().get(i).inner()==inner)gates.add(i);
                // Split ward partition joins exterior wall loop at its ends; a ring requires its own stair.
                if(stairs.isEmpty()&&(!inner||layout.family()==HoldLayoutPlan.Family.CONCENTRIC))return List.of();
                List<Integer> ts=new ArrayList<>();for(int i=0;i<layout.towers().size();i++){var p=layout.towers().get(i);if(ws.stream().anyMatch(w->on(p,w)))ts.add(i);}
                if(!inner&&!vs.getFirst().equals(vs.getLast()))return List.of();
                if(inner&&layout.family()==HoldLayoutPlan.Family.CONCENTRIC&&!vs.getFirst().equals(vs.getLast()))return List.of();
                if(inner&&layout.family()==HoldLayoutPlan.Family.SPLIT_WARD){var outer=layout.walls().stream().filter(w->!w.inner()).toList();
                    // Split partitions terminate at the square perimeter. The future mesh
                    // joins these wall-deck endpoints without using a ground-level breach.
                    if(outer.stream().noneMatch(w->on(vs.getFirst(),w))||outer.stream().noneMatch(w->on(vs.getLast(),w)))return List.of();
                }
                out.add(new WallWalk(out.size(),inner,3,List.copyOf(vs),List.copyOf(stairs),List.copyOf(gates),List.copyOf(ts)));
            }return List.copyOf(out);
        }
        Plan build(){
            if(!raster())return null;var court=layout.courtyard().center();int root=at(court.x(),court.z());
            int[] broad=bfs(valid(2),root),narrow=bfs(valid(1),root);
            if(broad[root]<0||narrow[root]<0)return null;
            anchors.add(new Anchor(Role.COURT,0,court));
            for(int i=0;i<layout.gates().size();i++){var g=layout.gates().get(i);
                if(!link(new Anchor(g.inner()?Role.WARD_GATE:Role.MAIN_GATE,i,g.approach()),MAIN,broad))return null;
                if(g.inner()&&!link(new Anchor(Role.WARD_GATE,i,g.otherSide()),MAIN,broad))return null;
            }
            for(int i=0;i<layout.stairs().size();i++)if(!link(new Anchor(Role.STAIR_FOOT,i,layout.stairs().get(i).foot()),SECONDARY,narrow))return null;
            for(int i=0;i<layout.plots().size();i++){var p=landing(layout.plots().get(i),narrow);if(p==null||!link(new Anchor(Role.BUILDING_ENTRY,i,p),SECONDARY,narrow))return null;}
            if(layout.authored()!=null&&layout.authored().gallery()!=null){
    var g=layout.authored().gallery();var mid=g.span().center();
    // Pick a reachable three-wide crossing inside the reserved span.
    HoldLayoutPlan.Point chosen=null;int cost=Integer.MAX_VALUE;
    for(int z=g.span().z();z<g.span().endZ();z++)for(int x=g.span().x();x<g.span().endX();x++){
        if((x-mid.x())*g.dz()!=(z-mid.z())*g.dx()||narrow[at(x,z)]<0)continue;
        int d=Math.abs(x-mid.x())+Math.abs(z-mid.z());if(d<cost){cost=d;chosen=new HoldLayoutPlan.Point(x,z);}
    }
    if(chosen==null||!link(new Anchor(Role.GALLERY_FOOT,0,chosen),SECONDARY,narrow))return null;
}
if(layout.authored()!=null&&layout.authored().bailey()!=null){var b=layout.authored().bailey();
    for(int side:new int[]{-1,1})if(!link(new Anchor(Role.BAILEY_ENTRY,side,b.point(0,side*5)),MAIN,broad))return null;
}
if(layout.authored()!=null){int index=0;for(var c:layout.authored().cottages()){
    var point=c.approach();if(!link(new Anchor(Role.COTTAGE_ENTRY,index++,point),SECONDARY,narrow))return null;
}}
var walks=walks();if(walks.isEmpty())return null;
            secondary.andNot(main);return new Plan(layout,List.copyOf(anchors),List.copyOf(links),walks,main,secondary,gate,stair);
        }
    }
}
