package com.bannerclaim;
import java.util.*;
import static com.bannerclaim.HoldLayoutPlan.*;

/** V7B.3: connected support surfaces and explicit stair treads in local design space. */
final class HoldSpatialPlan {
    static final int VERSION=1, STOREY=4, HEADROOM=3;
    enum Role { COURT, GATE, ENTRY, WING, FLOOR, WALL, TOWER, GALLERY, WALL_JOIN, STAIR }
    record Cell(int x,int y,int z) {} // y = support, feet are y+1
    record Anchor(Role role,int id,Cell cell) {}
    record Flight(boolean defensive,int id,int dx,int dz,List<Cell> steps) {}
    record GateCheck(int id,boolean inner,boolean separates) {}
    record Plan(HoldCompositionV2.Plan composition,int storey,List<Anchor> anchors,List<Flight> flights,
                List<BitSet> support,List<BitSet> clearance,List<BitSet> centers,List<GateCheck> gateChecks,int reached,int total) {
        Plan {anchors=List.copyOf(anchors);flights=List.copyOf(flights);gateChecks=List.copyOf(gateChecks);support=copy(support);clearance=copy(clearance);centers=copy(centers);}
        private static List<BitSet> copy(List<BitSet> v){return v.stream().map(b->(BitSet)b.clone()).toList();}
        @Override public List<BitSet> support(){return copy(support);}
        @Override public List<BitSet> clearance(){return copy(clearance);}
        @Override public List<BitSet> centers(){return copy(centers);}
    }
    static Plan generate(String culture,int tier,long seed,HoldCompositionV2.Type type,HoldCompositionV2.Purpose purpose,HoldCompositionV2.Climate climate){return generate(culture,tier,seed,type,purpose,climate,4);}
    static Plan generate(String culture,int tier,long seed,HoldCompositionV2.Type type,HoldCompositionV2.Purpose purpose,HoldCompositionV2.Climate climate,int rise){
        String reason="";for(int i=0;i<24;i++)try{return new Builder(HoldCompositionV2.generate(culture,tier,seed+i*0x9e3779b97f4a7c15L,type,purpose,climate,rise),rise).build();}
        catch(IllegalStateException e){reason=e.getMessage();}
        throw new IllegalStateException("No spatial plan: "+tier+" "+type+" "+reason);
    }
    static Plan solve(HoldCompositionV2.Plan c){return solve(c,STOREY);}
    static Plan solve(HoldCompositionV2.Plan c,int rise){return new Builder(c,rise).build();}
    static final int[][] DIR={{1,0},{-1,0},{0,1},{0,-1}};
    private static final class Builder {
        final HoldCompositionV2.Plan c;final HoldCirculationPlan.Plan r;final HoldLayoutPlan.Plan l;final int n,p,h,rise;
        final int[] owner,floors;final BitSet[] allowed,support,air,centers;final BitSet wall=new BitSet(),groundRoad,gate;
        final List<Anchor> anchors=new ArrayList<>();final List<Flight> flights=new ArrayList<>();final Set<Long> edges=new HashSet<>();
        Builder(HoldCompositionV2.Plan c,int rise){this.rise=rise;this.c=c;r=c.circulation();l=r.layout();n=l.size();p=n*n;owner=c.owner();floors=new int[c.masses().size()+1];for(var m:c.masses())floors[m.id()]=m.floors();for(var j:c.connections())if(j.wall()||j.elevated()){floors[j.a()]=Math.max(2,floors[j.a()]);if(!j.wall())floors[j.b()]=Math.max(2,floors[j.b()]);}
            h=Math.max(2,Arrays.stream(floors).max().orElse(1))*rise+HEADROOM+1;allowed=bits();support=bits();air=bits();centers=bits();groundRoad=r.main();groundRoad.or(r.secondary());gate=r.gatePassages();}
        BitSet[] bits(){BitSet[] b=new BitSet[h];Arrays.setAll(b,i->new BitSet(p));return b;}
        int at(int x,int z){return z*n+x;}boolean in(int x,int z){return x>=0&&z>=0&&x<n&&z<n;}
        int key(Cell a){return a.y*p+at(a.x,a.z);}Cell atKey(int k){return new Cell(k%n,k/p,k/n%n);}
        long edge(Cell a,Cell b){int x=key(a),y=key(b);return ((long)Math.min(x,y)<<32)|(Math.max(x,y)&0xffffffffL);}
        void fail(String msg){throw new IllegalStateException(msg);}
        void box(BitSet b,Box q){for(int z=q.z();z<q.endZ();z++)for(int x=q.x();x<q.endX();x++)if(in(x,z))b.set(at(x,z));}
        void square(BitSet b,Point q,int rad){box(b,new Box(q.x()-rad,q.z()-rad,2*rad+1,2*rad+1));}
        List<Point> line(Point a,Point b){List<Point> out=new ArrayList<>();int x=a.x(),z=a.z(),dx=Math.abs(b.x()-x),dz=-Math.abs(b.z()-z),sx=Integer.signum(b.x()-x),sz=Integer.signum(b.z()-z),e=dx+dz;while(true){out.add(new Point(x,z));if(x==b.x()&&z==b.z())return out;int t=2*e;if(t>=dz){e+=dz;x+=sx;}if(t<=dx){e+=dx;z+=sz;}}}
        Cell cell(Point a,int y){return new Cell(a.x(),y,a.z());}
        void init(){allowed[0].or(groundRoad);allowed[0].or(gate);box(allowed[0],l.courtyard());for(var g:l.gates()){box(allowed[0],g.reserve());if(g.otherReserve()!=null)box(allowed[0],g.otherReserve());}for(var q:l.plots())box(allowed[0],q.landing());for(int i=0;i<p;i++)if(owner[i]>0)allowed[0].set(i);
            for(var m:c.masses())for(int f=1;f<floors[m.id()];f++){box(allowed[f*rise],m.original());if(l.authored()==null||m.role()!=HoldCompositionV2.Room.KEEP||f==1)for(var w:m.wings())box(allowed[f*rise],w);}
            // Supercover at diagonal corners: support both cardinal transitions, not diagonal jumps.
            for(var w:l.walls()){Point prev=null;for(Point q:line(w.a(),w.b())){square(wall,q,1);if(prev!=null&&prev.x()!=q.x()&&prev.z()!=q.z())square(wall,new Point(q.x(),prev.z()),1);prev=q;}}
            allowed[rise].or(wall);for(var q:l.towers())square(allowed[rise],q,l.tier()==1?2:4);
            for(var j:c.connections())if(j.wall()||j.elevated())for(var q:j.centerline())square(allowed[rise],q,1);
        }
        boolean free(int i,int y){if(y<0||y+HEADROOM>=h||air[y].get(i))return false;for(int k=1;k<=HEADROOM;k++)if(support[y+k].get(i))return false;return true;}
        void surface(int i,int y){if(!free(i,y))fail("support/headroom collision");support[y].set(i);for(int k=1;k<=HEADROOM;k++)air[y+k].set(i);}
        boolean flat(Cell a){if(a.x<1||a.z<1||a.x>=n-1||a.z>=n-1)return false;for(int z=a.z-1;z<=a.z+1;z++)for(int x=a.x-1;x<=a.x+1;x++)if(!allowed[a.y].get(at(x,z))||!free(at(x,z),a.y))return false;return true;}
        void putFlat(Cell a){for(int z=a.z-1;z<=a.z+1;z++)for(int x=a.x-1;x<=a.x+1;x++)surface(at(x,z),a.y);centers[a.y].set(at(a.x,a.z));}
        List<Cell> steps(Cell a,int dx,int dz,int len){List<Cell> out=new ArrayList<>();for(int k=0;k<=len;k++)out.add(new Cell(a.x+dx*k,a.y+Math.min(rise,Math.max(0,k-(len-rise-1))),a.z+dz*k));return out;}
        boolean fits(List<Cell> s,int dx,int dz,boolean defensive,Box b){if(!flat(s.getFirst())||!flat(s.getLast()))return false;for(Cell a:s)for(int j=-1;j<=1;j++){int x=a.x-dz*j,z=a.z+dx*j;if(!in(x,z)||b!=null&&!b.contains(x,z)||!free(at(x,z),a.y))return false;int i=at(x,z);if(defensive&&(owner[i]>0||gate.get(i)||a.y>0&&a.y<rise&&groundRoad.get(i)))return false;}return true;}
        void add(List<Cell> s,int dx,int dz,boolean defensive,int id){for(int k=0;k<s.size();k++){Cell a=s.get(k);for(int j=-1;j<=1;j++)surface(at(a.x-dz*j,a.z+dx*j),a.y);centers[a.y].set(at(a.x,a.z));if(k>0)edges.add(edge(s.get(k-1),a));}putFlat(s.getFirst());putFlat(s.getLast());flights.add(new Flight(defensive,id,dx,dz,List.copyOf(s)));anchors.add(new Anchor(Role.STAIR,id,s.getFirst()));anchors.add(new Anchor(Role.STAIR,id,s.getLast()));}
        void stairs(){
            // A wall-integrated one-storey building may use its upper terrace via the wall stair.
            for(var m:c.masses()){
                int f=m.floors();if(c.connections().stream().anyMatch(j->j.elevated()&&(j.a()==m.id()||j.b()==m.id())))f=Math.max(f,2);
                if(f<2)continue;Box b=m.original();boolean placed=false;
                var plot=l.plots().stream().filter(v->v.bounds().equals(b)).findFirst().orElseThrow();
                Point entry=plot.entrance();int edx=entry.x()<b.x()?1:entry.x()>=b.endX()?-1:0,edz=entry.z()<b.z()?1:entry.z()>=b.endZ()?-1:0;
                for(var dir:DIR){int dx=dir[0],dz=dir[1];int along=dx==0?b.d():b.w(),across=dx==0?b.w():b.d();if(along<rise+5)continue;
                    for(int off=2;off<=across-3&&!placed;off++){
                        int inset=l.authored()!=null&&m.role()==HoldCompositionV2.Room.KEEP?2:1;
                        int x=dx>0?b.x()+inset:dx<0?b.endX()-1-inset:b.x()+off,z=dz>0?b.z()+inset:dz<0?b.endZ()-1-inset:b.z()+off;
                        var trial=new ArrayList<List<Cell>>();boolean ok=true;for(int k=0;k<f-1;k++){var s=steps(new Cell(x,k*rise,z),dx,dz,rise+2);if(!fits(s,dx,dz,false,b)){ok=false;break;}
                            if(l.authored()!=null&&k==0){for(var step:s)if(step.y()>0)for(int q=-1;q<=1;q++)for(int j=0;j<=4;j++){
                                int sx=step.x()-dz*q,sz=step.z()+dx*q;
                                if(Math.abs(sx-entry.x()-edx*j)<=1&&Math.abs(sz-entry.z()-edz*j)<=1)ok=false;
                            }}
                            if(l.authored()!=null&&l.authored().shared()!=null&&l.authored().shared().parent().equals(b)&&k==0){
                                var shared=l.authored().shared();for(var step:s)for(int q=-1;q<=1;q++)if(shared.landing(step.x()-dz*q,step.z()+dx*q))ok=false;
                            }
                            if(l.authored()!=null&&l.authored().gallery()!=null){
                                var gallery=l.authored().gallery();
                                for(var step:s)if(step.y()>=rise-2&&step.y()<=rise+3)for(int q=-1;q<=1;q++)if(gallery.landing(b,step.x()-dz*q,step.z()+dx*q))ok=false;
                            }
                            if(l.authored()!=null&&k==0)for(var wing:m.wings()){
                                // Keep a three-wide ground landing on the room side of each wing seam.
                                int wx=Math.clamp(wing.center().x(),b.x()+1,b.endX()-2),wz=Math.clamp(wing.center().z(),b.z()+1,b.endZ()-2);
                                for(var step:s)if(step.y()>0&&step.y()<rise)for(int q=-1;q<=1;q++)if(Math.abs(step.x()-dz*q-wx)<=1&&Math.abs(step.z()+dx*q-wz)<=1)ok=false;
                            }
                            if(!ok)break;trial.add(s);}
                        if(ok){for(var s:trial)add(s,dx,dz,false,m.id());placed=true;}
                    }if(placed)break;
                }if(!placed)fail("interior staircase "+m.id());
            }
            for(int i=0;i<l.stairs().size();i++){var q=l.stairs().get(i);int dx=Integer.signum(q.wall().x()-q.foot().x()),dz=Integer.signum(q.wall().z()-q.foot().z());int len=Math.abs(q.wall().x()-q.foot().x())+Math.abs(q.wall().z()-q.foot().z());var s=steps(cell(q.foot(),0),dx,dz,len);
                if(dx!=0&&dz!=0||len<rise+2||!fits(s,dx,dz,true,null))fail("wall staircase "+i);add(s,dx,dz,true,i);
            }
        }
        Cell anchor(Box b,int y){Cell best=null;int score=Integer.MAX_VALUE;for(int z=b.z()+1;z<b.endZ()-1;z++)for(int x=b.x()+1;x<b.endX()-1;x++){Cell a=new Cell(x,y,z);int d=Math.abs(x-b.center().x())+Math.abs(z-b.center().z());if(d<score&&flat(a)){best=a;score=d;}}if(best==null)fail("no floor anchor "+b+" level="+y);return best;}
        void targets(){anchors.add(new Anchor(Role.COURT,0,cell(l.courtyard().center(),0)));for(int i=0;i<l.gates().size();i++){var g=l.gates().get(i);anchors.add(new Anchor(Role.GATE,i,cell(g.approach(),0)));anchors.add(new Anchor(Role.GATE,i,cell(g.threshold(),0)));if(g.inner())anchors.add(new Anchor(Role.GATE,i,cell(g.otherSide(),0)));}
            for(var a:r.anchors())if(a.role()==HoldCirculationPlan.Role.BUILDING_ENTRY)anchors.add(new Anchor(Role.ENTRY,a.ordinal()+1,cell(a.point(),0)));
            for(var m:c.masses()){for(int f=0;f<floors[m.id()];f++)anchors.add(new Anchor(Role.FLOOR,m.id(),anchor(m.original(),f*rise)));for(var w:m.wings())anchors.add(new Anchor(Role.WING,m.id(),anchor(w,0)));}
            for(var w:r.wallWalks())for(int i=1;i<w.vertices().size();i++)for(var q:line(w.vertices().get(i-1),w.vertices().get(i)))anchors.add(new Anchor(Role.WALL,w.index(),cell(q,rise)));
            for(int i=0;i<l.towers().size();i++)anchors.add(new Anchor(Role.TOWER,i,cell(l.towers().get(i),rise)));
            for(int i=0;i<c.connections().size();i++){var j=c.connections().get(i);int y=j.wall()||j.elevated()?rise:0;for(var q:j.centerline())anchors.add(new Anchor(j.wall()?Role.WALL_JOIN:Role.GALLERY,i,cell(q,y)));}
        }
        BitSet reach(){BitSet seen=new BitSet(h*p);int[] queue=new int[h*p];int head=0,tail=0;Cell root=cell(l.courtyard().center(),0);if(!centers[0].get(at(root.x,root.z)))fail("blocked court");int start=key(root);seen.set(start);queue[tail++]=start;while(head<tail){Cell a=atKey(queue[head++]);for(var d:DIR)for(int dy=-1;dy<=1;dy++){int x=a.x+d[0],z=a.z+d[1],y=a.y+dy;if(!in(x,z)||y<0||y>=h||!centers[y].get(at(x,z)))continue;Cell b=new Cell(x,y,z);int k=key(b);if(!seen.get(k)&&(dy==0||edges.contains(edge(a,b)))){seen.set(k);queue[tail++]=k;}}}return seen;}
        List<GateCheck> gateChecks(){List<GateCheck> out=new ArrayList<>();for(int id=0;id<l.gates().size();id++){
            var g=l.gates().get(id);if(!g.inner())continue;
            // Closure removes center positions whose full width intersects the gate strip.
            // The opposite ward must not be reachable on the ground while the gate is closed.
            BitSet open=(BitSet)centers[0].clone();Point a=g.threshold();boolean alongX=g.approach().x()!=a.x();
            for(int z=a.z()-3;z<=a.z()+3;z++)for(int x=a.x()-3;x<=a.x()+3;x++)if(in(x,z)&&(alongX?Math.abs(x-a.x())<=1:Math.abs(z-a.z())<=1))open.clear(at(x,z));
            int start=at(g.approach().x(),g.approach().z()),end=at(g.otherSide().x(),g.otherSide().z());BitSet seen=new BitSet(p);int[] q=new int[p];int head=0,tail=0;
            if(!open.get(start)||!open.get(end))fail("gate approach blocked");seen.set(start);q[tail++]=start;
            while(head<tail){int i=q[head++];for(var d:DIR){int x=i%n+d[0],z=i/n+d[1];if(!in(x,z))continue;int next=at(x,z);if(open.get(next)&&!seen.get(next)){seen.set(next);q[tail++]=next;}}}
            boolean separates=!seen.get(end);if(!separates)fail("inner gate ground bypass "+id);out.add(new GateCheck(id,true,true));
        }return List.copyOf(out);}
        Plan build(){init();stairs();
            // A solid staircase is not an undercroft route. Reserve exactly the rising
            // footprint at the lower floor before choosing navigation centers/anchors.
            if(l.authored()!=null)for(var flight:flights){int bottom=flight.steps().getFirst().y();for(var step:flight.steps())if(step.y()>bottom&&step.y()<bottom+rise)for(int q=-1;q<=1;q++)allowed[bottom].clear(at(step.x()-flight.dz()*q,step.z()+flight.dx()*q));}
            for(int i=groundRoad.nextSetBit(0);i>=0;i=groundRoad.nextSetBit(i+1))surface(i,0);targets();for(int y=0;y<h-HEADROOM;y+=rise)for(int i=allowed[y].nextSetBit(0);i>=0;i=allowed[y].nextSetBit(i+1)){Cell a=new Cell(i%n,y,i/n);if(flat(a))putFlat(a);}BitSet seen=reach();for(var a:anchors)if(!seen.get(key(a.cell)))fail("unreachable "+a.role+" "+a.id+" "+a.cell);for(int y=0;y<h;y++)if(support[y].intersects(air[y]))fail("headroom overlap");var checks=gateChecks();int total=Arrays.stream(centers).mapToInt(BitSet::cardinality).sum();if(seen.cardinality()!=total)fail("isolated navigation centers");return new Plan(c,rise,anchors,flights,Arrays.asList(support),Arrays.asList(air),Arrays.asList(centers),checks,seen.cardinality(),Arrays.stream(centers).mapToInt(BitSet::cardinality).sum());}
    }
}
