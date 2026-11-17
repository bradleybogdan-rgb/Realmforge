package com.bannerclaim;

import java.util.*;
import static com.bannerclaim.HoldLayoutPlan.*;
import static com.bannerclaim.HoldPhysicalPlan.*;

/** V7C.4 opt-in role-specific fixtures, with physically verified access to each station. */
final class HoldFunctionalArchitecture {
    static final int VERSION=1;
    record Fixture(int mass,String room,String use,byte block,HoldSpatialPlan.Cell position,HoldSpatialPlan.Cell access) {}
    record Result(HoldArchitecturalRefinement.Result refinement,Mesh mesh,List<Fixture> fixtures,int gateTrim,List<HoldTowerLevels.Upper> upperTowers) {
        Result {fixtures=List.copyOf(fixtures);upperTowers=List.copyOf(upperTowers);}
    }
    record Item(String use,byte kind){}
    private HoldFunctionalArchitecture(){}
    static Result furnish(HoldArchitecturalRefinement.Result r){return furnish(r,false);}
    static Result furnish(HoldArchitecturalRefinement.Result r,boolean strict){var raised=HoldTowerLevels.raise(r.mesh(),strict);var updated=new HoldArchitecturalRefinement.Result(raised.mesh(),r.divisions(),r.buttresses(),r.gatePiers(),r.corniceBlocks(),r.roofSteps(),r.towerHeights());return new Builder(updated,raised.upper()).build();}
    static List<Item> program(String name){return switch(name){
        case "KEEP"->List.of(new Item("records",BOOKS),new Item("map desk",CARTOGRAPHY),new Item("supplies",BARREL));
        case "BARRACKS"->List.of(new Item("equipment",BARREL),new Item("uniform repair",LOOM),new Item("bunk platform",WOOL));
        case "ARMORY"->List.of(new Item("weapon maintenance",SMITHING),new Item("arrow making",FLETCHING),new Item("equipment storage",BARREL));
        case "SMITHY"->List.of(new Item("metalworking",BLAST),new Item("forge bench",SMITHING),new Item("fuel storage",BARREL));
        case "STABLE"->List.of(new Item("fodder",HAY),new Item("tack storage",BARREL),new Item("repair bench",CRAFT));
        case "GRANARY"->List.of(new Item("grain storage",BARREL),new Item("dry fodder",HAY),new Item("grain storage",BARREL));
        case "GREAT_HALL"->List.of(new Item("serving counter",CRAFT),new Item("house records",BOOKS),new Item("provisions",BARREL));
        case "MARKET"->List.of(new Item("stall counter",CRAFT),new Item("trade stock",BARREL),new Item("trade records",BOOKS));
        case "KITCHEN"->List.of(new Item("cooking hearth",SMOKER),new Item("oven",FURNACE),new Item("preparation counter",CRAFT));
        case "CHAMBERS","PRIVATE_CHAMBER"->List.of(new Item("bunk platform",WOOL),new Item("personal storage",BARREL),new Item("reading shelves",BOOKS));
        case "CHAPEL","VESTRY"->List.of(new Item("scripture shelves",BOOKS),new Item("vestment storage",BARREL));
        case "TREASURY"->List.of(new Item("secured storage",BARREL),new Item("ledger shelves",BOOKS));
        case "FUEL_STORE","DRY_STORE","PANTRY","STOCK_ROOM","SUPPLY_ROOM","STOREHOUSE","EQUIPMENT_STORE","TACK_ROOM"->List.of(new Item("reserve stock",BARREL),new Item("reserve stock",BARREL));
        case "REPAIR_STORE"->List.of(new Item("repair bench",SMITHING),new Item("spares",BARREL));
        case "SERVICE_CHAMBER"->List.of(new Item("serving counter",CRAFT),new Item("service stock",BARREL));
        case "GUARDROOM","TOWER_WATCH","UPPER_WATCH"->List.of(new Item("watch supplies",BARREL),new Item("arrow making",FLETCHING));
        default->List.of(new Item("supplies",BARREL),new Item("workbench",CRAFT));};}
    static boolean directional(byte k){return k==FURNACE||k==BLAST||k==SMOKER||k==LOOM;}
    private static final class Builder {
        final HoldArchitecturalRefinement.Result original;final Mesh base;final int n,p,h;final byte[] blocks;final BitSet edits,protect=new BitSet();final int[] owner;final List<BitSet> air,support;final List<Fixture> fixtures=new ArrayList<>();final HoldCompositionV2.Plan comp;final List<HoldTowerLevels.Upper> upperTowers;int trim;
        int[] parents;
        Builder(HoldArchitecturalRefinement.Result r,List<HoldTowerLevels.Upper> upperTowers){this.upperTowers=upperTowers;original=r;base=r.mesh();n=base.width();p=n*n;h=base.height();blocks=base.blocks().clone();edits=(BitSet)base.pierEdits().clone();comp=base.spatial().composition();owner=comp.owner();air=base.spatial().clearance();support=base.spatial().support();parents=new int[blocks.length];if(routes(mesh(),parents)<0)throw new IllegalStateException("invalid furnished base");
            for(var a:base.spatial().anchors())protectRoute(a.cell());for(var d:r.divisions())for(Point q:List.of(d.door(),d.first(),d.second()))protectRoute(new HoldSpatialPlan.Cell(q.x(),0,q.z()));
            for(var f:base.spatial().flights())for(var q:f.steps())for(int k=-1;k<=1;k++)for(int dy=1;dy<=3;dy++)protect.set((q.y()+dy)*p+at(q.x()-f.dz()*k,q.z()+f.dx()*k));
        }
        int at(int x,int z){return z*n+x;}boolean in(int x,int z){return x>=0&&x<n&&z>=0&&z<n;}int key(HoldSpatialPlan.Cell c){return c.y()*p+at(c.x(),c.z());}
        Mesh mesh(){return new Mesh(base.spatial(),base.culture(),n,h,blocks,base.wallBand(),base.towerBand(),base.stairBlocks(),base.battlementBlocks(),base.gatehouses(),base.roofedTowers(),base.roofedGates(),base.piers(),base.stringers(),edits,base.shellBlocks(),base.roofBlocks(),base.windowBlocks());}
        void protectRoute(HoldSpatialPlan.Cell c){int k=key(c);if(parents[k]<0)throw new IllegalStateException("required furnishing access lost");while(true){int x=k%n,z=k/n%n,y=k/p;for(int dz=-1;dz<=1;dz++)for(int dx=-1;dx<=1;dx++)if(in(x+dx,z+dz))for(int dy=1;dy<=3&&y+dy<h;dy++)protect.set((y+dy)*p+at(x+dx,z+dz));if(parents[k]==k)break;k=parents[k];}}
        boolean free(int i,int y){int k=y*p+i;return blocks[k]==AIR&&!protect.get(k)&&(y>=support.size()||!support.get(y).get(i))&&blocks[k-p]!=AIR&&!(blocks[k-p]>=NORTH&&blocks[k-p]<=WEST)&&y+1<h&&blocks[k+p]==AIR;}
        boolean walkable(int x,int z,int y){return in(x,z)&&parents[y*p+at(x,z)]>=0;}
        boolean wallBack(int x,int z,int y,int dx,int dz){int bx=x+dx,bz=z+dz;return in(bx,bz)&&blocks[y*p+at(bx,bz)]!=AIR&&blocks[(y+1)*p+at(bx,bz)]!=AIR;}
        // Place a full-block fixture against a wall when possible. The interaction
        // side faces a 3-wide reachable center exactly two cells away, with the
        // intervening cell empty. Preserve its complete route before placing more.
        boolean place(int id,String room,Box b,int y,Point target,Item item,boolean watch){
            record Candidate(int i,int ax,int az,int score){} List<Candidate> options=new ArrayList<>();
            if(y+3>=h)return false;
            for(int z=b.z();z<b.endZ();z++)for(int x=b.x();x<b.endX();x++){
                if(!in(x,z))continue;int i=at(x,z);if((watch?!base.towerBand().get(i)||owner[i]!=0:owner[i]!=id)||!free(i,y+1))continue;
                for(var d:HoldSpatialPlan.DIR){int ax=x-2*d[0],az=z-2*d[1];if(directional(item.kind())&&(d[0]!=0||d[1]!=1))continue; // north-facing utility block
                    if(!walkable(ax,az,y)||!in(x-d[0],z-d[1]))continue;int front=at(x-d[0],z-d[1]);if(blocks[(y+1)*p+front]!=AIR||blocks[(y+2)*p+front]!=AIR)continue;
                    if(!watch&&!b.contains(ax,az))continue;
                    boolean backed=wallBack(x,z,y+1,d[0],d[1]);int dist=Math.abs(x-target.x())+Math.abs(z-target.z());int cluster=100;for(var f:fixtures)if(f.mass()==id&&f.room().equals(room)&&f.position().y()==y+1)cluster=Math.min(cluster,Math.abs(x-f.position().x())+Math.abs(z-f.position().z()));
                    options.add(new Candidate(i,ax,az,(backed?0:50)+dist+Math.min(cluster,10)));
                }
            }
            options.sort(Comparator.comparingInt(Candidate::score));int tries=0;for(var q:options){if(tries++>=32)break;int k=(y+1)*p+q.i();blocks[k]=item.kind();boolean changed=y+1<air.size()&&air.get(y+1).get(q.i());if(changed)edits.set(k);
                int[] newParents=new int[blocks.length];if(routes(mesh(),newParents)>=0&&newParents[y*p+at(q.ax(),q.az())]>=0){boolean all=true;for(var f:fixtures)if(newParents[key(f.access())]<0){all=false;break;}if(all){parents=newParents;var access=new HoldSpatialPlan.Cell(q.ax(),y,q.az());fixtures.add(new Fixture(id,room,item.use(),item.kind(),new HoldSpatialPlan.Cell(q.i()%n,y+1,q.i()/n),access));protectRoute(access);return true;}}
                blocks[k]=AIR;if(changed)edits.clear(k);
            }return false;
        }
        void furnishArea(int id,String room,Box b,int y,Point target,int limit,boolean watch){int count=0;for(var item:program(room))if(count<limit&&place(id,room,b,y,target,item,watch))count++;}
        void mass(HoldCompositionV2.Mass m){Box box=m.original();var d=original.divisions().stream().filter(v->v.mass()==m.id()).findFirst().orElse(null);Box primary=box,secondary=null;
            if(d!=null){boolean along=d.first().x()!=d.second().x();int split=along?d.door().x():d.door().z();primary=along?new Box(box.x(),box.z(),split-box.x(),box.d()):new Box(box.x(),box.z(),box.w(),split-box.z());secondary=along?new Box(split+1,box.z(),box.endX()-split-1,box.d()):new Box(box.x(),split+1,box.w(),box.endZ()-split-1);}
            if(secondary!=null){var plot=comp.circulation().layout().plots().stream().filter(q->q.bounds().equals(box)).findFirst().orElseThrow();Point entry=plot.entrance();boolean along=d.first().x()!=d.second().x();if((along?entry.x():entry.z())>(along?d.door().x():d.door().z())){Box swap=primary;primary=secondary;secondary=swap;}}
            furnishArea(m.id(),m.role().name(),primary,0,primary.center(),3,false);if(secondary!=null)furnishArea(m.id(),d.secondary(),secondary,0,secondary.center(),2,false);
            // Each accessible upper floor gets its own room-use program, separate
            // from ground-floor role; keep the original stairs/corridors clear.
            for(var a:base.spatial().anchors())if(a.role()==HoldSpatialPlan.Role.FLOOR&&a.id()==m.id()&&a.cell().y()>0){String role=m.role()==HoldCompositionV2.Room.KEEP?"CHAMBERS":m.role()==HoldCompositionV2.Room.BARRACKS?"EQUIPMENT_STORE":m.role().name();furnishArea(m.id(),role,box,a.cell().y(),new Point(a.cell().x(),a.cell().z()),2,false);}
        }
        void watchPosts(){int i=0;for(var t:comp.circulation().layout().towers()){int rad=comp.circulation().layout().tier()==1?2:4;Box q=new Box(t.x()-rad,t.z()-rad,2*rad+1,2*rad+1);furnishArea(-(++i),"TOWER_WATCH",q,base.spatial().storey(),t,1,true);}}
        // Articulate actual gate tunnel masonry with a continuous recessed trim
        // frame. No new openings, no moving gate or collision claims.
        void gateTrim(){for(var g:comp.circulation().layout().gates()){Point t=g.threshold();int dx=Integer.signum(g.approach().x()-t.x()),dz=Integer.signum(g.approach().z()-t.z());for(int side:new int[]{-1,1})for(int a=-3;a<=3;a++)for(int y=1;y<base.spatial().storey();y++){int x=t.x()+dx*side-dz*a,z=t.z()+dz*side+dx*a;if(!in(x,z))continue;int k=y*p+at(x,z);if(blocks[k]==MASONRY&&(Math.abs(a)==3||y==base.spatial().storey()-1)){blocks[k]=TRIM;trim++;}}}}
        Result build(){for(var m:comp.masses())mass(m);watchPosts();for(var t:upperTowers)furnishArea(-(t.tower()+1),"UPPER_WATCH",t.footprint(),t.lookout().y(),new Point(t.lookout().x(),t.lookout().z()),1,true);gateTrim();Mesh out=mesh();if(routes(out)<0)throw new IllegalStateException("functional route failure");if(fixtures.isEmpty())throw new IllegalStateException("no accessible furnishings");return new Result(original,out,fixtures,trim,upperTowers);}
    }
}
