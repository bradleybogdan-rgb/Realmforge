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
    static byte roofStair(int dx,int dz){return dx==1?ROOF_E:dx==-1?ROOF_W:dz==1?ROOF_S:ROOF_N;}
    static Result build(HoldConstructionQuality.Result base,int side,boolean masonryStyle){return new Builder(base,side,masonryStyle).build();}
    static final class Builder {
        final HoldConstructionQuality.Result base;final Mesh m;final int n,h,rise,side,span,depth;final boolean stone;final Frame f;final Map<Integer,Byte> writes=new LinkedHashMap<>();final BitSet air=new BitSet(),bearing=new BitSet();final List<Probe> probes=new ArrayList<>();final int[] owners;final BitSet roads;
        Builder(HoldConstructionQuality.Result b,int side,boolean masonryStyle){this.base=b;m=b.mesh();n=m.width();h=m.height();rise=m.spatial().storey();this.side=side;stone=masonryStyle;span=side==1?10:7;depth=9;var c=m.spatial().composition();var g=c.circulation().layout().gates().getFirst();f=new Frame(g.threshold(),Integer.signum(g.approach().x()-g.threshold().x()),Integer.signum(g.approach().z()-g.threshold().z()));owners=c.owner();roads=c.circulation().main();roads.or(c.circulation().secondary());roads.or(c.circulation().gatePassages());if(rise!=6||g.inner()||Math.abs(f.dx)+Math.abs(f.dz)!=1||m.roofedGates()!=1)throw new IllegalStateException("benchmark requires one roofed L2 outer gate");}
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
                for(int y=top-1;y<=top;y++){int k=key(u,y,v);byte old=m.blocks()[k];if(old!=AIR&&old!=ROOF&&old!=POST&&old!=MASONRY&&old!=TRIM)throw new IllegalStateException("gate roof conflict");if(old==POST||old==MASONRY||old==TRIM){bearing.set(k);continue;}if(y<e)continue;byte b=(y==top&&!stone&&u!=0)?roofStair(-Integer.signum(u)*f.ux(),-Integer.signum(u)*f.uz()):ROOF;replace(u,y,v,b);}
                if(Math.abs(v)==2)for(int y=e;y<top-1;y++){int k=key(u,y,v);if(m.blocks()[k]==AIR||m.blocks()[k]==ROOF)replace(u,y,v,stone?MASONRY:POST);}
            }
            // Continuous eave beams above existing posts, not new unsupported pillars.
            for(int u=-5;u<=5;u++)for(int v:new int[]{-2,2}){int k=key(u,e,v);if(m.blocks()[k]==AIR||m.blocks()[k]==ROOF)replace(u,e,v,stone?MASONRY:POST);}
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
                    boolean window=q==b&&v>=5&&v<=6&&y==2||v==v1&&q>=a+3&&q<=a+4&&y==2;
                    byte material=window?GLASS:y==1?MASONRY:y==4?TRIM:stone?MASONRY:((q==a||q==b)&&(v==v0||v==v1)?POST:MASONRY);put(u,y,v,material);
                }
            }
            int u=side*a,dx=side*f.ux(),dz=side*f.uz();for(int y=1;y<=2;y++)put(u,y,doorV,HoldConstructionQuality.token(dx,dz,y==2,false));
            // One-block projecting piers, recessed entry, lintel and eave. No generic facade apertures.
            for(int v:new int[]{4,8}){int outside=side*(a-1);checkRoom(outside,v);for(int y=1;y<=3;y++)put(outside,y,v,stone?MASONRY:POST);bearing.set(key(outside,0,v));}
            for(int v=4;v<=8;v++)put(side*(a-1),4,v,TRIM);
            // A lower independent gable, with the ridge running along u. Abuts the curtain on v=3.
            for(int q=a;q<=b;q++)for(int v=v0;v<=v1;v++){
                int slope=Math.min(v-v0,v1-v),top=5+(stone?slope/2*2:slope);
                if(top>5)put(side*q,top-1,v,ROOF);
                put(side*q,top,v,!stone&&v!=6?roofStair(v<6?f.dx:-f.dx,v<6?f.dz:-f.dz):ROOF);
                if(q==a||q==b)for(int y=5;y<top-1;y++)put(side*q,y,v,stone?MASONRY:POST);
            }
            // Furnish the duty station; a guardroom is not a sleeping chamber.
            for(int v:new int[]{4,8}){int q=b-1;byte k=v==4?BARREL:FLETCHING;int cell=key(side*q,1,v);air.clear(cell);put(side*q,1,v,k);probes.add(new Probe(v==4?"guard-supplies":"fletching-bench",pos(side*(q-1),0,v),pos(side*q,1,v),k));}
            probes.add(new Probe("guardroom-entry",pos(side*(a+1),0,doorV),null,AIR));probes.add(new Probe("wallwalk",pos(0,rise,0),null,AIR));
        }
        Result build(){gateRoof();room();int a=4,b=4+span;Point p=f.at(side*a,3),q=f.at(side*b,depth);Box bounds=new Box(Math.min(p.x(),q.x()),Math.min(p.z(),q.z()),Math.abs(p.x()-q.x())+1,Math.abs(p.z()-q.z())+1);Point d=f.at(side*a,6);var door=new HoldConstructionQuality.Door(d.x(),0,d.z(),side*f.ux(),side*f.uz(),1,"GUARDROOM");Design design=new Design(side==1?"integrated-long-wing":"compact-offset-wing",f,side,span,depth,rise,rise+4,rise+4+(stone?4:5),bounds,List.copyOf(probes),Map.copyOf(writes),(BitSet)air.clone(),(BitSet)bearing.clone(),door);
            byte[] out=m.blocks().clone();for(var e:writes.entrySet())out[e.getKey()]=e.getValue();Mesh revised=HoldConstructionQuality.copy(m,out);var doors=new ArrayList<>(base.doors());doors.add(door);var r=new HoldConstructionQuality.Result(revised,List.copyOf(doors),base.filledHoles(),base.stairFill(),base.groundedStairs(),base.omittedFixtures(),HoldConstructionQuality.reachable(revised).cardinality(),base.checkedFacadeCells());check(r,design);return new Result(r,design);}
    }
    static void check(HoldConstructionQuality.Result r,Design d){var m=r.mesh();for(var e:d.writes().entrySet())if(m.blocks()[e.getKey()]!=e.getValue())throw new IllegalStateException("assembly boundary/state mismatch at "+e.getKey());for(int k=d.intendedAir().nextSetBit(0);k>=0;k=d.intendedAir().nextSetBit(k+1))if(m.blocks()[k]!=AIR)throw new IllegalStateException("room clearance occupied "+k);for(int k=d.bearing().nextSetBit(0);k>=0;k=d.bearing().nextSetBit(k+1))if(HoldConstructionQuality.pass(m.blocks()[k]))throw new IllegalStateException("bearing removed "+k);var reached=HoldConstructionQuality.reachable(m);for(var probe:d.probes()){Position p=probe.support();if(!reached.get(m.at(p.x(),p.y(),p.z())))throw new IllegalStateException("unreachable probe "+probe.id());if(probe.fixture()!=null){var q=probe.fixture();if(m.get(q.x(),q.y(),q.z())!=probe.expected())throw new IllegalStateException("required fixture missing "+probe.id());}}}
}
