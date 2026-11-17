package com.bannerclaim;
import java.util.*;
import static com.bannerclaim.HoldPhysicalPlan.*;
import static com.bannerclaim.HoldLayoutPlan.*;

/** First authored assembly experiment. Local u runs along the curtain, v inward.
 * This benchmark is deliberately opt-in; old holds and all old export tasks are unchanged. */
final class HoldGateAssembly {
    record Frame(Point threshold,int dx,int dz) {
        Point at(int u,int v){return new Point(threshold.x()+dz*u+dx*v,threshold.z()-dx*u+dz*v);}
        int ux(){return dz;} int uz(){return -dx;}
    }
    record Position(int x,int y,int z){}
    record Probe(String id, Position support, Position fixture,byte expected){}
    record Design(String name,Frame frame,int side,int span,int depth,int deck,int eave,int ridge,Box room, List<Probe> probes,Map<Integer,Byte> writes,BitSet intendedAir,BitSet bearing,HoldConstructionQuality.Door door){}
    record Result(HoldConstructionQuality.Result quality,Design design){}
    record Route(String segment,List<Position> steps){}
    static int index(Mesh m,Position p){if(p.x<0||p.x>=m.width()||p.z<0||p.z>=m.width()||p.y<0||p.y+2>=m.height())throw new IllegalStateException("probe out of bounds "+p);return m.at(p.x,p.y,p.z);}
    static Position position(Mesh m,int k){int n=m.width();return new Position(k%n,k/(n*n),k/n%n);}
    static boolean stand(Mesh m,int k){int p=m.width()*m.width();byte[] b=m.blocks();return k>=0&&k+2*p<b.length&&!HoldConstructionQuality.pass(b[k])&&HoldConstructionQuality.pass(b[k+p])&&HoldConstructionQuality.pass(b[k+2*p]);}
    static Set<Long> stairEdges(Mesh m){Set<Long> out=new HashSet<>();for(var f:m.spatial().flights())for(int j=1;j<f.steps().size();j++){
        var a=f.steps().get(j-1);var b=f.steps().get(j);for(int q=-1;q<=1;q++)out.add(HoldConstructionQuality.edge(m.at(a.x()-f.dz()*q,a.y(),a.z()+f.dx()*q),m.at(b.x()-f.dz()*q,b.y(),b.z()+f.dx()*q)));}return out;}
    static List<Position> path(Mesh m,Position from,Position to,boolean sameLevel){int n=m.width(),start=index(m,from),end=index(m,to);if(!stand(m,start)||!stand(m,end))throw new IllegalStateException("route endpoint blocked "+from+" -> "+to);Set<Long> stairs=stairEdges(m);int[] parents=new int[m.blocks().length],queue=new int[m.blocks().length];Arrays.fill(parents,-1);int head=0,tail=0;parents[start]=start;queue[tail++]=start;
        while(head<tail&&parents[end]<0){int k=queue[head++];Position a=position(m,k);for(var dir:HoldSpatialPlan.DIR)for(int dy=-1;dy<=1;dy++){if(sameLevel&&dy!=0)continue;int x=a.x+dir[0],z=a.z+dir[1],y=a.y+dy;if(x<0||x>=n||z<0||z>=n||y<0||y+2>=m.height())continue;int j=m.at(x,y,z);if(parents[j]<0&&stand(m,j)&&(dy==0||stairs.contains(HoldConstructionQuality.edge(k,j)))){parents[j]=k;queue[tail++]=j;}}}
        if(parents[end]<0)throw new IllegalStateException("route disconnected "+from+" -> "+to);List<Position> result=new ArrayList<>();for(int k=end;;k=parents[k]){result.add(position(m,k));if(k==start)break;}Collections.reverse(result);return List.copyOf(result);}
    static List<Route> route(Result r){Mesh m=r.quality.mesh();Design d=r.design;Frame f=d.frame;Point outside=f.at(0,-4);Position approach=new Position(outside.x(),0,outside.z()),gate=new Position(f.threshold.x(),0,f.threshold.z());var door=d.door;Position entry=new Position(door.x()+door.dx(),door.y(),door.z()+door.dz());
        List<Route> routes=new ArrayList<>();routes.add(new Route("approach-to-gate",path(m,approach,gate,true)));routes.add(new Route("gate-to-guardroom",path(m,gate,entry,true)));Position cursor=entry;
        for(var probe:d.probes)if(probe.fixture!=null){routes.add(new Route(probe.id,path(m,cursor,probe.support,true)));cursor=probe.support;}
        var flight=m.spatial().flights().stream().filter(q->q.defensive()).min(Comparator.comparingInt(q->{var a=q.steps().getFirst();return Math.abs(a.x()-entry.x)+Math.abs(a.z()-entry.z);})).orElseThrow();
        List<Position> steps=flight.steps().stream().map(a->new Position(a.x(),a.y(),a.z())).toList();routes.add(new Route("guardroom-exit-to-stair",path(m,cursor,steps.getFirst(),true)));
        Set<Long> edges=stairEdges(m);for(int j=0;j<steps.size();j++){int k=index(m,steps.get(j));if(!stand(m,k)||(j>0&&!edges.contains(HoldConstructionQuality.edge(index(m,steps.get(j-1)),k))))throw new IllegalStateException("approved stair obstructed "+steps.get(j));}routes.add(new Route("approved-stair-flight",steps));
        routes.add(new Route("wallwalk-to-gatehouse",path(m,steps.getLast(),new Position(f.threshold.x(),d.deck,f.threshold.z()),true)));return List.copyOf(routes);}

    static byte roofStair(int dx,int dz){return dx==1?TIMBER_E:dx==-1?TIMBER_W:dz==1?TIMBER_S:TIMBER_N;}
    static Result build(HoldConstructionQuality.Result base,int side,boolean masonryStyle){return build(base,side,masonryStyle,side==1?10:7);}
    static Result build(HoldConstructionQuality.Result base,int side,boolean masonryStyle,int span){return new Builder(base,side,masonryStyle,span).build();}
    static final class Builder {
        final HoldConstructionQuality.Result base;final Mesh m;final int n,h,rise,side,span,depth;final boolean stone;final Frame f;final Map<Integer,Byte> writes=new LinkedHashMap<>();final BitSet air=new BitSet(),bearing=new BitSet();final List<Probe> probes=new ArrayList<>();final int[] owners;final BitSet roads;
        Builder(HoldConstructionQuality.Result b,int side,boolean masonryStyle,int widthSpan){this.base=b;m=b.mesh();n=m.width();h=m.height();rise=m.spatial().storey();this.side=side;stone=masonryStyle;if(widthSpan<5||widthSpan>10)throw new IllegalArgumentException("guard span");span=widthSpan;depth=9;var c=m.spatial().composition();var g=c.circulation().layout().gates().getFirst();f=new Frame(g.threshold(),Integer.signum(g.approach().x()-g.threshold().x()),Integer.signum(g.approach().z()-g.threshold().z()));owners=c.owner();roads=c.circulation().main();roads.or(c.circulation().secondary());roads.or(c.circulation().gatePassages());if(rise!=6||g.inner()||Math.abs(f.dx)+Math.abs(f.dz)!=1||m.roofedGates()!=1)throw new IllegalStateException("benchmark requires one roofed L2 outer gate");}
        int key(int u,int y,int v){Point p=f.at(u,v);if(p.x()<0||p.z()<0||p.x()>=n||p.z()>=n||y<0||y>=h)throw new IllegalStateException("assembly outside envelope");return m.at(p.x(),y,p.z());}
        void put(int u,int y,int v,byte b){int k=key(u,y,v);Byte previous=writes.put(k,b);if(previous!=null&&previous!=b)throw new IllegalStateException("conflicting assembly writes "+u+","+y+","+v);}
        void replace(int u,int y,int v,byte b){writes.put(key(u,y,v),b);}
        void clear(int u,int y,int v){int k=key(u,y,v);if(m.blocks()[k]!=AIR)throw new IllegalStateException("intended air overlaps baseline block");air.set(k);}
        void checkRoom(int u,int v){int k=key(u,0,v);if(owners[k]!=0||roads.get(k)||m.wallBand().get(k)||m.towerBand().get(k)||m.blocks()[k]==AIR)throw new IllegalStateException("guard wing collides with reserved ground "+u+","+v);for(var c:m.spatial().composition().courts())if(c.bounds().contains(k%n,k/n))throw new IllegalStateException("guard wing intersects court");for(int y=1;y<=9;y++)if(m.blocks()[key(u,y,v)]!=AIR)throw new IllegalStateException("guard wing collides with existing architecture");}
        void gateRoof(){int e=rise+4; // explicit ridge, eaves, supporting gable returns
            // Require four complete existing frame posts before adding a larger roof.
            for(int u:new int[]{-4,4})for(int v:new int[]{-2,2})for(int y=rise+1;y<=e;y++){
                int k=key(u,y,v);byte old=m.blocks()[k];if(old!=POST&&old!=MASONRY&&old!=TRIM)throw new IllegalStateException("gate bearing missing "+u+","+y+","+v);bearing.set(k);
            }
            // Reuse the original four gate posts and replace its shallow roof only.
            for(int u=-4;u<=4;u++)for(int v=-1;v<=1;v++)for(int y=e;y<=e+1;y++)if(m.blocks()[key(u,y,v)]==ROOF)replace(u,y,v,AIR);
            for(int u=-5;u<=5;u++)for(int v=-3;v<=3;v++){
                int d=5-Math.abs(u),s=stone?(d/2)*2:d,top=e+s;
                for(int y=top-1;y<=top;y++){int k=key(u,y,v);byte old=m.blocks()[k];if(old!=AIR&&old!=ROOF&&old!=POST&&old!=MASONRY&&old!=TRIM)throw new IllegalStateException("gate roof conflict");if(old==POST||old==MASONRY||old==TRIM){bearing.set(k);continue;}if(y<e)continue;byte b=(y==top&&!stone&&u!=0)?roofStair(-Integer.signum(u)*f.ux(),-Integer.signum(u)*f.uz()):(stone?ROOF:FLOOR);replace(u,y,v,b);}
                if(Math.abs(v)==3)for(int y=e;y<top-1;y++){
                    int k=key(u,y,v);if(m.blocks()[k]==AIR||m.blocks()[k]==ROOF){
                        byte panel=stone?MASONRY:(u==0||Math.abs(u)==3||y==e?POST:GLASS);
                        replace(u,y,v,panel);
                    }
                }
            }
            // Continuous eave beams above existing posts, not new unsupported pillars.
            for(int u=-5;u<=5;u++)for(int v:new int[]{-2,2}){int k=key(u,e,v);if(m.blocks()[k]==AIR||m.blocks()[k]==ROOF)replace(u,e,v,stone?MASONRY:POST);}
            // Recess the original five-wide passage behind a projected stone portal.
            // A threshold is still five-wide and three-high; shoulders only begin above it.
            for(int side:new int[]{-1,1})for(int q=3;q<=4;q++){
                int u=side*q;
                for(int y=0;y<=rise;y++){
                    int k=key(u,y,-3);byte old=m.blocks()[k];
                    if(old!=AIR&&old!=FOUNDATION&&old!=MASONRY&&old!=TRIM&&old!=DECK&&old!=GROUND)throw new IllegalStateException("portal bearing conflict");
                    replace(u,y,-3,y==0?FOUNDATION:y==1||y==rise?TRIM:MASONRY);bearing.set(k);
                }
                if(q==4||stone)for(int y=rise+1;y<=e;y++){
                    int k=key(u,y,-3);byte old=m.blocks()[k];if(old!=AIR&&old!=POST&&old!=MASONRY&&old!=TRIM)throw new IllegalStateException("front gable post conflict");
                    replace(u,y,-3,stone?MASONRY:POST);bearing.set(k);
                }
            }
            for(int u=-3;u<=3;u++)for(int y=4;y<=rise;y++)if(stone||Math.abs(u)>=2||y>=5){
                int k=key(u,y,-3);if(m.blocks()[k]!=AIR&&m.blocks()[k]!=MASONRY&&m.blocks()[k]!=TRIM&&m.blocks()[k]!=DECK)throw new IllegalStateException("portal arch conflict");
                replace(u,y,-3,y==rise?TRIM:MASONRY);
            }
            // Upper front is a defended wall, not a roof floating over an empty arcade.
            // The rear and both ends remain open to the continuous wallwalk.
            for(int u=-3;u<=3;u++)for(int y=rise+1;y<e;y++){
                int k=key(u,y,-3);byte old=m.blocks()[k];if(old!=AIR&&old!=MASONRY&&old!=POST&&old!=TRIM)throw new IllegalStateException("upper front wall conflict");
                byte panel=(y==rise+2&&(u==-1||u==1))?GLASS:stone||y==rise+1?MASONRY:u==0||Math.abs(u)==3?POST:MASONRY;
                replace(u,y,-3,panel);
            }
            for(int u=-2;u<=2;u++)for(int v=-3;v<=1;v++)for(int y=1;y<=3;y++)clear(u,y,v);
if(m.spatial().composition().circulation().layout().authored()!=null)fortifiedCrown();
}
void fortifiedCrown(){
for(int u=-5;u<=5;u++)for(int y=rise+1;y<=rise+3;y++){
int k=key(u,y,-3);byte old=writes.getOrDefault(k,m.blocks()[k]);
if(old!=AIR&&old!=POST&&old!=MASONRY&&old!=TRIM&&old!=GLASS)throw new IllegalStateException("gate front wall collision");
replace(u,y,-3,y==rise+2&&Math.abs(u)==1?GLASS:MASONRY);
}
for(int u:new int[]{-4,4})for(int v:new int[]{-2,2}){
int foot=key(u,0,v);replace(u,0,v,FOUNDATION);bearing.set(foot);
for(int y=1;y<=rise+3;y++){
int k=key(u,y,v);byte old=writes.getOrDefault(k,m.blocks()[k]);
if(old!=MASONRY&&old!=TRIM&&old!=POST&&old!=DECK)throw new IllegalStateException("gate crown column lacks foundation");
replace(u,y,v,y==rise?TRIM:MASONRY);bearing.set(k);
}
}
for(int u=-5;u<=5;u++)for(int v=-3;v<=3;v++)for(int y=rise+4;y<=rise+9;y++){
int k=key(u,y,v);byte old=m.blocks()[k];
if(old!=AIR&&old!=ROOF&&old!=POST&&old!=MASONRY&&old!=TRIM)throw new IllegalStateException("gate crown outside reserved volume");
boolean column=Math.abs(u)==4&&Math.abs(v)==2;
byte kind=AIR;
if(y<rise+6&&(column||v==-3))kind=MASONRY;
if(y==rise+6)kind=MASONRY;
if(y==rise+7)kind=TRIM;
if(y==rise+8&&(Math.abs(u)==5||Math.abs(v)==3))kind=TRIM;
if(y==rise+9&&(Math.abs(u)==5||Math.abs(v)==3)&&Math.floorMod(Math.abs(u)==5?v:u,4)<2)kind=MASONRY;
replace(u,y,v,kind);
if(column&&y<rise+6)bearing.set(k);
}
        }
        Position pos(int u,int y,int v){Point p=f.at(u,v);return new Position(p.x(),y,p.z());}
        void room(){int a=4,b=4+span;int v0=3,v1=depth;int doorV=6;
            for(int q=a;q<=b;q++)for(int v=v0;v<=v1;v++)checkRoom(side*q,v);
            // Floor and plinth. Guard wing is adjacent to the existing curtain but owns no old wall cells.
            for(int q=a;q<=b;q++)for(int v=v0;v<=v1;v++){
                int u=side*q;put(u,0,v,FLOOR);bearing.set(key(u,0,v));boolean wall=q==a||q==b||v==v0||v==v1;
                for(int y=1;y<=4;y++){
                    if(!wall){clear(u,y,v);continue;}
                    if(q==a&&v==doorV&&y<=2)continue;
                    // recessed window: wall field sits one cell back from paired projecting posts
                    boolean window=(q==b&&v>=5&&v<=6||v==v1&&q>=a+3&&q<=a+4||q==a&&(v==5||v==7))&&y==2;
                    byte material=window?GLASS:y==1?MASONRY:y==4?TRIM:stone?MASONRY:((q==a||q==b)&&(v==v0||v==v1)?POST:MASONRY);put(u,y,v,material);
                }
            }
            int u=side*a,dx=side*f.ux(),dz=side*f.uz();for(int y=1;y<=2;y++)put(u,y,doorV,HoldConstructionQuality.token(dx,dz,y==2,false));
            // One-block projecting piers, recessed entry, lintel and eave. No generic facade apertures.
            for(int v:new int[]{4,8}){int outside=side*(a-1);checkRoom(outside,v);for(int y=1;y<=3;y++)put(outside,y,v,stone||y==1?MASONRY:POST);bearing.set(key(outside,0,v));}
            for(int v=5;v<=7;v++)put(side*(a-1),3,v,TRIM);
            for(int v=4;v<=8;v++)put(side*(a-1),4,v,TRIM);
            // A lower independent gable, with the ridge running along u. Abuts the curtain on v=3.
            for(int q=a;q<=b;q++)for(int v=v0;v<=v1;v++){
                int slope=Math.min(v-v0,v1-v),top=5+(stone?slope/2*2:slope);
                if(top>5)put(side*q,top-1,v,stone?ROOF:FLOOR);
                put(side*q,top,v,!stone&&v!=6?roofStair(v<6?f.dx:-f.dx,v<6?f.dz:-f.dz):stone?ROOF:FLOOR);
                if(q==a||q==b)for(int y=5;y<top-1;y++)put(side*q,y,v,stone?MASONRY:POST);
            }
            // Project the entry-side gable one cell, carried by the pair of recessed-bay piers.
            for(int v=4;v<=8;v++){
                int slope=Math.min(v-v0,v1-v),top=5+(stone?slope/2*2:slope);
                put(side*(a-1),top,v,!stone&&v!=6?roofStair(v<6?f.dx:-f.dx,v<6?f.dz:-f.dz):stone?ROOF:FLOOR);
                for(int y=5;y<top;y++)put(side*(a-1),y,v,stone?MASONRY:FLOOR);
            }
            // Furnish the duty station; a guardroom is not a sleeping chamber.
            for(int v:new int[]{4,8}){int q=b-1;byte k=v==4?BARREL:FLETCHING;int cell=key(side*q,1,v);air.clear(cell);put(side*q,1,v,k);probes.add(new Probe(v==4?"guard-supplies":"fletching-bench",pos(side*(q-1),0,v),pos(side*q,1,v),k));}
            int q=b-2;air.clear(key(side*q,1,6));put(side*q,1,6,CARTOGRAPHY);probes.add(new Probe("watch-map",pos(side*(q-1),0,6),pos(side*q,1,6),CARTOGRAPHY));
            probes.add(new Probe("guardroom-entry",pos(side*(a+1),0,doorV),null,AIR));probes.add(new Probe("wallwalk",pos(0,rise,0),null,AIR));
        }
        Result build(){gateRoof();room();int a=4,b=4+span;Point p=f.at(side*a,3),q=f.at(side*b,depth);Box bounds=new Box(Math.min(p.x(),q.x()),Math.min(p.z(),q.z()),Math.abs(p.x()-q.x())+1,Math.abs(p.z()-q.z())+1);Point d=f.at(side*a,6);var door=new HoldConstructionQuality.Door(d.x(),0,d.z(),side*f.ux(),side*f.uz(),1,"GUARDROOM");Design design=new Design(side==1?"integrated-long-wing":"compact-offset-wing",f,side,span,depth,rise,rise+4,rise+4+(stone?4:5),bounds,List.copyOf(probes),Map.copyOf(writes),(BitSet)air.clone(),(BitSet)bearing.clone(),door);
            byte[] out=m.blocks().clone();for(var e:writes.entrySet())out[e.getKey()]=e.getValue();Mesh revised=HoldConstructionQuality.copy(m,out);var doors=new ArrayList<>(base.doors());doors.add(door);var r=new HoldConstructionQuality.Result(revised,List.copyOf(doors),base.filledHoles(),base.stairFill(),base.groundedStairs(),base.omittedFixtures(),HoldConstructionQuality.reachable(revised).cardinality(),base.checkedFacadeCells());check(r,design);Result result=new Result(r,design);route(result);for(var flight:m.spatial().flights())if(flight.defensive())for(var step:flight.steps())for(int lateral=-1;lateral<=1;lateral++)for(int dy=0;dy<=2;dy++){int k=m.at(step.x()-flight.dz()*lateral,step.y()+dy,step.z()+flight.dx()*lateral);if(m.blocks()[k]!=out[k])throw new IllegalStateException("approved exterior stair changed");}return result;}
    }
    static void check(HoldConstructionQuality.Result r,Design d){var m=r.mesh();for(var e:d.writes().entrySet())if(m.blocks()[e.getKey()]!=e.getValue())throw new IllegalStateException("assembly boundary/state mismatch at "+e.getKey());for(int k=d.intendedAir().nextSetBit(0);k>=0;k=d.intendedAir().nextSetBit(k+1))if(m.blocks()[k]!=AIR)throw new IllegalStateException("room clearance occupied "+k);for(int k=d.bearing().nextSetBit(0);k>=0;k=d.bearing().nextSetBit(k+1))if(HoldConstructionQuality.pass(m.blocks()[k]))throw new IllegalStateException("bearing removed "+k);var reached=HoldConstructionQuality.reachable(m);for(var probe:d.probes()){Position p=probe.support();if(!reached.get(m.at(p.x(),p.y(),p.z())))throw new IllegalStateException("unreachable probe "+probe.id());if(probe.fixture()!=null){var q=probe.fixture();if(m.get(q.x(),q.y(),q.z())!=probe.expected())throw new IllegalStateException("required fixture missing "+probe.id());}}}
}
