package com.bannerclaim;

import java.util.*;
import static com.bannerclaim.HoldLayoutPlan.*;


/** V7C.1: actual vanilla block states for flat-site defensive infrastructure.
 * The design-space route reservations remain authoritative. No live-world writes. */
final class HoldPhysicalPlan {
    static final int VERSION=1;
    static final byte AIR=0, FOUNDATION=1, ROAD=2, MASONRY=3, DECK=4, TRIM=5,
        FLOOR=6, NORTH=7, EAST=8, SOUTH=9, WEST=10, GROUND=11, YARD=12, ROOF=13, POST=14, GLASS=15, BARREL=16, CRAFT=17, FURNACE=18, BLAST=19, SMOKER=20, SMITHING=21, LOOM=22, BOOKS=23, HAY=24, WOOL=25, CARTOGRAPHY=26, FLETCHING=27, DOOR_FIRST=28, DOOR_LAST=43, ROOF_N=44, ROOF_E=45, ROOF_S=46, ROOF_W=47, TIMBER_N=48, TIMBER_E=49, TIMBER_S=50, TIMBER_W=51, LANTERN=52, BED_FIRST=53, BED_LAST=60, WATER_CAULDRON=61, MAX_BLOCK=WATER_CAULDRON;
    record Mesh(HoldSpatialPlan.Plan spatial,HoldCulturalArchitecture.Plan culture,int width,int height,byte[] blocks,
                BitSet wallBand,BitSet towerBand,int stairBlocks,int battlementBlocks,int gatehouses,int roofedTowers,int roofedGates,int piers,int stringers,BitSet pierEdits,int shellBlocks,int roofBlocks,int windowBlocks) {
        int at(int x,int y,int z){return (y*width+z)*width+x;}
        byte get(int x,int y,int z){return blocks[at(x,y,z)];}
        String state(byte kind){var p=culture.palette();if(kind>=BED_FIRST&&kind<=BED_LAST){int d=kind-BED_FIRST;return "minecraft:red_bed[facing="+new String[]{"north","east","south","west"}[d/2]+",part="+((d&1)==0?"foot":"head")+",occupied=false]";}if(kind>=TIMBER_N&&kind<=TIMBER_W)return "minecraft:"+p.timber().replace("_planks","_stairs")+"[facing="+new String[]{"north","east","south","west"}[kind-TIMBER_N]+",half=bottom,shape=straight,waterlogged=false]";if(kind>=ROOF_N&&kind<=ROOF_W)return "minecraft:"+p.roofStair()+"[facing="+new String[]{"north","east","south","west"}[kind-ROOF_N]+",half=bottom,shape=straight,waterlogged=false]";if(kind>=DOOR_FIRST&&kind<=DOOR_LAST){int d=kind-DOOR_FIRST;return "minecraft:"+p.timber().replace("_planks","_door")+"[facing="+new String[]{"north","east","south","west"}[d/4]+",half="+((d&2)==0?"lower":"upper")+",hinge="+((d&1)==0?"left":"right")+",open=false,powered=false]";}return "minecraft:"+switch(kind){
            case WATER_CAULDRON->"water_cauldron[level=3]";case LANTERN->"lantern[hanging=true,waterlogged=false]";case BARREL->"barrel[facing=up,open=false]";case CRAFT->"crafting_table";case FURNACE->"furnace[facing=north,lit=false]";case BLAST->"blast_furnace[facing=north,lit=false]";case SMOKER->"smoker[facing=north,lit=false]";case SMITHING->"smithing_table";case LOOM->"loom[facing=north]";case BOOKS->"bookshelf";case HAY->"hay_block[axis=y]";case WOOL->"white_wool";case CARTOGRAPHY->"cartography_table";case FLETCHING->"fletching_table";case AIR->"air";case GLASS->"glass";case ROOF->p.roof();case POST->p.post();case GROUND->"grass_block";case YARD->"coarse_dirt";case FOUNDATION,MASONRY->p.masonry();case ROAD->p.paving();case DECK,TRIM->p.trim();case FLOOR->p.timber();
            case NORTH,EAST,SOUTH,WEST->p.masonryStair()+"[facing="+switch(kind){case NORTH->"north";case EAST->"east";case SOUTH->"south";default->"west";}+",half=bottom,shape=straight,waterlogged=false]";
            default->throw new IllegalArgumentException("Unknown block kind "+kind);};}
    }
    static Mesh build(HoldSpatialPlan.Plan spatial,HoldCulturalArchitecture.Region region,long seed){return new Builder(spatial,region,seed,false).build();}
    static Mesh buildEnclosed(HoldSpatialPlan.Plan spatial,HoldCulturalArchitecture.Region region,long seed){return new Builder(spatial,region,seed,true).build();}
    static Mesh buildRefined(HoldSpatialPlan.Plan spatial,HoldCulturalArchitecture.Region region,long seed){return new Builder(spatial,region,seed,true,true).build();}
    static Mesh buildQualityBase(HoldSpatialPlan.Plan spatial,HoldCulturalArchitecture.Region region,long seed){return new Builder(spatial,region,seed,true,true,true).build();}
    /** Six-neighbor structural attachment test. Not a real structural engineering simulation. */
    static BitSet grounded(Mesh m){int n=m.width(),p=n*n;byte[] b=m.blocks();BitSet seen=new BitSet(b.length);int[] q=new int[b.length];int head=0,tail=0;
        for(int i=0;i<p;i++)if(b[i]!=AIR){seen.set(i);q[tail++]=i;}
        while(head<tail){int i=q[head++],x=i%n,z=i/n%n,y=i/p;
            for(int j:new int[]{x>0?i-1:-1,x<n-1?i+1:-1,z>0?i-n:-1,z<n-1?i+n:-1,y>0?i-p:-1,y<m.height()-1?i+p:-1})if(j>=0&&b[j]!=AIR&&!seen.get(j)){seen.set(j);q[tail++]=j;}}
        return seen;
    }
    /** Rebuild the traversable center graph from actual emitted support and air.
     * The original broad interior floor reservations may narrow at new piers, but
     * every stair, defensive anchor, building entrance, wing and floor remains reachable. */
    static int routes(Mesh m){return routes(m,null);}
    static int routes(Mesh m,int[] parents){return routes(m,parents,null);}
    static int routes(Mesh m,int[] parents,BitSet disconnected){var s=m.spatial();int n=m.width(),p=n*n;var centers=s.centers();int h=centers.size();byte[] b=m.blocks();BitSet valid=new BitSet(h*p),treads=new BitSet(h*p);Set<Long> edges=new HashSet<>();
        for(var f:s.flights())for(int j=0;j<f.steps().size();j++){var a=f.steps().get(j);int k=a.y()*p+a.z()*n+a.x();treads.set(k);
            if(j>0){var v=f.steps().get(j-1);int prev=v.y()*p+v.z()*n+v.x();edges.add(((long)Math.min(k,prev)<<32)|(Math.max(k,prev)&0xffffffffL));}
            for(int q=-1;q<=1;q++){int i=(a.z()+f.dx()*q)*n+a.x()-f.dz()*q;if(b[a.y()*p+i]==AIR)return -1;for(int dy=1;dy<=3;dy++)if(b[(a.y()+dy)*p+i]!=AIR)return -1;}
        }
        for(int y=0;y<h;y++)for(int i=centers.get(y).nextSetBit(0);i>=0;i=centers.get(y).nextSetBit(i+1)){int k=y*p+i;if(treads.get(k)){valid.set(k);continue;}int x=i%n,z=i/n;boolean ok=true;
            for(int dz=-1;dz<=1&&ok;dz++)for(int dx=-1;dx<=1&&ok;dx++){int j=(z+dz)*n+x+dx;if(x+dx<0||x+dx>=n||z+dz<0||z+dz>=n||b[y*p+j]==AIR){ok=false;break;}for(int dy=1;dy<=3;dy++)if(b[(y+dy)*p+j]!=AIR){ok=false;break;}}
            if(ok)valid.set(k);
        }
        var l=s.composition().circulation().layout();var root=l.courtyard().center();int start=root.z()*n+root.x();if(!valid.get(start))return -1;BitSet seen=new BitSet(h*p);int[] q=new int[h*p];int head=0,tail=0;seen.set(start);q[tail++]=start;if(parents!=null){Arrays.fill(parents,-1);parents[start]=start;}
        while(head<tail){int i=q[head++],x=i%n,z=i/n%n,y=i/p;for(var d:HoldSpatialPlan.DIR)for(int dy=-1;dy<=1;dy++){int xx=x+d[0],zz=z+d[1],yy=y+dy;if(xx<0||xx>=n||zz<0||zz>=n||yy<0||yy>=h)continue;int j=yy*p+zz*n+xx;if(valid.get(j)&&!seen.get(j)&&(dy==0||edges.contains(((long)Math.min(i,j)<<32)|(Math.max(i,j)&0xffffffffL)))){seen.set(j);q[tail++]=j;if(parents!=null)parents[j]=i;}}}
        for(var a:s.anchors()){var v=a.cell();if(!seen.get(v.y()*p+v.z()*n+v.x()))return -1;}if(seen.cardinality()!=valid.cardinality()){if(disconnected!=null){disconnected.or(valid);disconnected.andNot(seen);}return -1;}return tail;
    }
    static final class Builder {
        final HoldSpatialPlan.Plan s;final HoldCompositionV2.Plan c;final HoldLayoutPlan.Plan l;final HoldCirculationPlan.Plan r;
        final HoldCulturalArchitecture.Plan style;final int n,p,h,rise;final byte[] blocks;final List<BitSet> support,air;
        final int[] owner,yard;final BitSet walls=new BitSet(),towers=new BitSet(),footprint=new BitSet(),road,gate,protectedColumns=new BitSet();
        int stairs,battlements,gatehouses,roofedTowers,roofedGates,piers,stringers,shellBlocks,roofBlocks,windowBlocks;final boolean enclosed,strictCanopy;final BitSet pierEdits=new BitSet();
        Builder(HoldSpatialPlan.Plan s,HoldCulturalArchitecture.Region region,long seed,boolean enclosed){this(s,region,seed,enclosed,false);}
        Builder(HoldSpatialPlan.Plan s,HoldCulturalArchitecture.Region region,long seed,boolean enclosed,boolean refined){this(s,region,seed,enclosed,refined,false);}
        Builder(HoldSpatialPlan.Plan s,HoldCulturalArchitecture.Region region,long seed,boolean enclosed,boolean refined,boolean strictCanopy){this.strictCanopy=strictCanopy;this.enclosed=enclosed;this.s=s;rise=s.storey();c=s.composition();r=c.circulation();l=r.layout();n=l.size();p=n*n;support=s.support();air=s.clearance();style=refined?HoldArchitecturalRefinement.geometry(s,l.culture(),region,seed):HoldCulturalArchitecture.design(s,l.culture(),region,seed);h=Math.max(Math.max(12,support.size()),1+Math.max(style.crowns().stream().mapToInt(HoldCulturalArchitecture.TowerCell::y).max().orElse(0),enclosed?style.roofs().stream().mapToInt(HoldCulturalArchitecture.RoofCell::y).max().orElse(0):0));blocks=new byte[p*h];owner=c.owner();yard=c.yard();road=r.main();road.or(r.secondary());gate=r.gatePassages();protectedColumns.or(road);protectedColumns.or(gate);protectedColumns.or(r.stairApproaches());}
        int at(int x,int z){return z*n+x;}boolean in(int x,int z){return x>=0&&z>=0&&x<n&&z<n;}
        byte get(int i,int y){return blocks[y*p+i];}
        boolean clear(int i,int y){return y<air.size()&&air.get(y).get(i);}
        boolean reserved(int i,int y){return y<support.size()&&support.get(y).get(i);}
        boolean place(int i,int y,byte kind){if(y<0||y>=h||clear(i,y))return false;blocks[y*p+i]=kind;return true;}
        void square(BitSet b,int x,int z,int radius){for(int zz=z-radius;zz<=z+radius;zz++)for(int xx=x-radius;xx<=x+radius;xx++)if(in(xx,zz))b.set(at(xx,zz));}
        void wallLine(Point a,Point b){int x=a.x(),z=a.z(),dx=Math.abs(b.x()-x),dz=-Math.abs(b.z()-z),sx=Integer.signum(b.x()-x),sz=Integer.signum(b.z()-z),e=dx+dz;while(true){square(walls,x,z,1);if(x==b.x()&&z==b.z())return;int oldX=x,oldZ=z,t=2*e;if(t>=dz){e+=dz;x+=sx;}if(t<=dx){e+=dx;z+=sz;}if(x!=oldX&&z!=oldZ)square(walls,x,oldZ,1);}}
        byte ground(int i){if(road.get(i)||gate.get(i))return ROAD;if(owner[i]>0)return FLOOR;if(walls.get(i)||towers.get(i))return FOUNDATION;if(yard[i]<0)return FOUNDATION;return switch(HoldCompositionV2.Yard.values()[yard[i]]){case GARDEN,LANDSCAPE->GROUND;case DRILL,STABLE_YARD->YARD;default->ROAD;};}
        void init(){for(var w:l.walls())wallLine(w.a(),w.b());int radius=l.tier()==1?2:4;for(var t:l.towers())square(towers,t.x(),t.z(),radius);
            footprint.or(walls);footprint.or(towers);footprint.or(gate);footprint.or(road);footprint.or(support.get(0));
            for(int z=0;z<n;z++)for(int x=0;x<n;x++)if(contains(l.perimeter(),x,z)||owner[at(x,z)]>0)footprint.set(at(x,z));
            // A level plinth; terrain adaptation/foundation depth is a later stage.
            for(int i=footprint.nextSetBit(0);i>=0;i=footprint.nextSetBit(i+1))place(i,0,ground(i));
            for(int y=0;y<support.size();y++)for(int i=support.get(y).nextSetBit(0);i>=0;i=support.get(y).nextSetBit(i+1)){
                byte k=y==0?(ground(i)):walls.get(i)||towers.get(i)?DECK:owner[i]>0?FLOOR:DECK;place(i,y,k);}
        }
        void walls(){BitSet band=(BitSet)walls.clone();band.or(towers);for(int i=band.nextSetBit(0);i>=0;i=band.nextSetBit(i+1))for(int y=1;y<=rise;y++){
                if(!reserved(i,y))place(i,y,y==rise?DECK:MASONRY);
            }
        }
        // Stair geometry uses the uphill-facing vanilla stair state at each rising
        // support cell. Flat endpoints are full blocks, not half-height landings.
        void stairs(){for(var f:s.flights())for(int j=1;j<f.steps().size();j++){
                var a=f.steps().get(j);var prev=f.steps().get(j-1);if(a.y()==prev.y())continue;
                byte kind=f.dx()==1?EAST:f.dx()==-1?WEST:f.dz()==1?SOUTH:NORTH;
                for(int k=-1;k<=1;k++){int i=at(a.x()-f.dz()*k,a.z()+f.dx()*k);if(!reserved(i,a.y())||clear(i,a.y()))throw new IllegalStateException("stair lost reservation");
                    if(get(i,a.y())<NORTH||get(i,a.y())>WEST)stairs++;place(i,a.y(),kind);
                    // A supported stringer where permitted; never close a lower route.
                    if(a.y()>0&&get(i,a.y()-1)==AIR&&!clear(i,a.y()-1))place(i,a.y()-1,MASONRY);
                }
            }}
        // Add outside buttresses/parapets along the three-wide deck; no block is
        // placed in a reserved route or in an unrelated building footprint.
        boolean columnFree(int i){if(owner[i]>0||protectedColumns.get(i)||walls.get(i)||towers.get(i))return false;for(int y=1;y<=rise+2;y++)if(clear(i,y)||reserved(i,y))return false;return true;}
        void parapet(int i,boolean merlon){if(!columnFree(i))return;place(i,0,FOUNDATION);for(int y=1;y<=rise;y++)place(i,y,MASONRY);place(i,rise+1,TRIM);battlements++;if(merlon){place(i,rise+2,MASONRY);battlements++;}}
        boolean crownShape(int x,int z,int rad){return switch(style.style().tower()){case SQUARE->Math.max(Math.abs(x),Math.abs(z))<=rad;case ROUND->x*x+z*z<=rad*rad+1;case OCTAGONAL->Math.abs(x)+Math.abs(z)<=rad+rad/2;case D_SHAPED->z<=0||x*x+z*z<=rad*rad+1;};}
        // Exterior defensive edge is based on the emitted wall/tower footprint,
        // not merely the polygon line or whichever adjacent cells happen to fit.
        static boolean gateShoulder(Plan layout,int x,int z){for(var g:layout.gates()){
            var t=g.threshold();int dx=Integer.signum(g.approach().x()-t.x()),dz=Integer.signum(g.approach().z()-t.z());
            int u=(x-t.x())*dz-(z-t.z())*dx,v=(x-t.x())*dx+(z-t.z())*dz;
            if(Math.abs(u)<=6&&Math.abs(v)<=5)return true;
        }return false;}
        static boolean exterior(Plan layout,int x,int z){return !contains(layout.perimeter(),x,z)&&!gateShoulder(layout,x,z);}
        static boolean merlon(Plan layout,int x,int z){
            for(Point t:layout.towers())if(Math.max(Math.abs(x-t.x()),Math.abs(z-t.z()))<=5){
                int along=Math.abs(x-t.x())>=Math.abs(z-t.z())?z-t.z():x-t.x();return Math.floorMod(along,4)<2;
            }
            // Use the dominant along-wall coordinate. x+z aliases to a
            // constant on negative-slope diagonals, erasing their crenels.
            Wall best=null;double distance=Double.POSITIVE_INFINITY;
            for(Wall w:layout.walls())if(!w.inner()){
                double dx=w.b().x()-w.a().x(),dz=w.b().z()-w.a().z(),t=Math.clamp(((x-w.a().x())*dx+(z-w.a().z())*dz)/(dx*dx+dz*dz),0.,1.);
                double d=Math.hypot(x-w.a().x()-t*dx,z-w.a().z()-t*dz);if(d<distance){distance=d;best=w;}
            }
            return Math.floorMod(Math.abs(best.b().x()-best.a().x())>=Math.abs(best.b().z()-best.a().z())?x:z,4)<2;
        }
        void parapets(){BitSet band=(BitSet)walls.clone();band.or(towers);BitSet outside=new BitSet(p);
            for(int i=band.nextSetBit(0);i>=0;i=band.nextSetBit(i+1)){int x=i%n,z=i/n;for(int[] a:HoldSpatialPlan.DIR){int xx=x+a[0],zz=z+a[1];if(in(xx,zz)&&!band.get(at(xx,zz)))outside.set(at(xx,zz));}}
            int rad=l.tier()==1?3:5;for(int i=outside.nextSetBit(0);i>=0;i=outside.nextSetBit(i+1)){int x=i%n,z=i/n;boolean near=false,shape=false;for(Point t:l.towers()){int dx=x-t.x(),dz=z-t.z();if(Math.max(Math.abs(dx),Math.abs(dz))<=rad){near=true;shape|=crownShape(dx,dz,rad);}}
                if(l.authored()!=null&&exterior(l,x,z))parapet(i,merlon(l,x,z));
                else if(!near||shape)parapet(i,(x+z)%style.style().pierSpacing()<2);
            }
        }
        // Gatehouses have a continuous accessible deck over a five-wide clear
        // passage, with flanking masonry columns and accent lintel. Their doors
        // remain OPEN; operable siege doors and taller portal profiles come later.
        void gates(){for(var g:l.gates()){
            Point t=g.threshold();int dx=Integer.signum(g.approach().x()-t.x()),dz=Integer.signum(g.approach().z()-t.z());
            for(int across=-4;across<=4;across++)for(int along=-1;along<=1;along++){
                int x=t.x()+dx*along-dz*across,z=t.z()+dz*along+dx*across;if(!in(x,z))throw new IllegalStateException("gate outside envelope");int i=at(x,z);
                if(Math.abs(across)<=2){for(int y=1;y<=3;y++)if(get(i,y)!=AIR)throw new IllegalStateException("obstructed gate passage");if(enclosed){int opening=Math.min(rise-1,style.portal().openingHeights().get(across+4));for(int y=4;y<=opening;y++)if(!reserved(i,y)){blocks[y*p+i]=AIR;}}if(!place(i,rise,DECK))throw new IllegalStateException("gate lintel headroom");}
                else if(walls.get(i)&&owner[i]==0&&!protectedColumns.get(i)){for(int y=1;y<rise;y++)if(!reserved(i,y))place(i,y,TRIM);}
            }
            gatehouses++;
        }}
        boolean nearMass(int i){int x=i%n,z=i/n;for(int zz=Math.max(0,z-3);zz<=Math.min(n-1,z+3);zz++)for(int xx=Math.max(0,x-3);xx<=Math.min(n-1,x+3);xx++)if(owner[at(xx,zz)]>0)return true;return false;}
        boolean capFree(int i,int y){return y>=0&&y<h&&!clear(i,y)&&!reserved(i,y)&&get(i,y)==AIR;}
        boolean pillar(int i,int eave){if(nearMass(i)||protectedColumns.get(i)||get(i,rise)==AIR)return false;
            for(int y=rise+1;y<=eave;y++)if(clear(i,y)||reserved(i,y)||get(i,y)!=AIR&&get(i,y)!=TRIM&&get(i,y)!=MASONRY)return false;return true;}
        // A crown is a real connected roof volume, not a floating height-map.
        // Support at least two opposing posts, each carried down to the deck.
        // Skip a canopy, rather than clip into a route or detached building.
        boolean crown(Map<Integer,Integer> roof,Point center,int minEave,int radius){
            if(roof.isEmpty()||minEave<rise+4)return false;
            for(var e:roof.entrySet()){if(nearMass(e.getKey()))return false;for(int y=minEave;y<=e.getValue();y++)if(!capFree(e.getKey(),y))return false;}
            record Pier(int cell,List<Integer> beam,int dx,int dz){}
            List<Pier> candidates=new ArrayList<>();
            for(int dz=-radius-1;dz<=radius+1;dz++)for(int dx=-radius-1;dx<=radius+1;dx++){
                int x=center.x()+dx,z=center.z()+dz;if(!in(x,z)||Math.max(Math.abs(dx),Math.abs(dz))<radius)continue;int i=at(x,z);if(!pillar(i,minEave))continue;
                int target=-1,dist=4;for(int q:roof.keySet()){int d=Math.abs(q%n-x)+Math.abs(q/n-z);if(d<dist){target=q;dist=d;}}if(target<0)continue;
                List<Integer> beam=new ArrayList<>();int xx=x,zz=z;boolean ok=true;
                while(xx!=target%n||zz!=target/n){if(xx!=target%n)xx+=Integer.signum(target%n-xx);else zz+=Integer.signum(target/n-zz);int j=at(xx,zz);if(nearMass(j)||!capFree(j,minEave)){ok=false;break;}beam.add(j);}
                if(ok)candidates.add(new Pier(i,beam,dx,dz));
            }
            List<Pier> chosen=new ArrayList<>();
            if(strictCanopy){
                // A complete symmetric four-post frame or no canopy. Keep posts
                // on the supported tower perimeter; conversion checks adjacent posts.
                for(Pier a:candidates){if(a.dx()<2||a.dz()<2||a.dx()>radius+1||a.dz()>radius+1)continue;
                    var b=candidates.stream().filter(v->v.dx()==-a.dx()&&v.dz()==a.dz()).findFirst();
                    var c=candidates.stream().filter(v->v.dx()==a.dx()&&v.dz()==-a.dz()).findFirst();
                    var d=candidates.stream().filter(v->v.dx()==-a.dx()&&v.dz()==-a.dz()).findFirst();
                    if(b.isPresent()&&c.isPresent()&&d.isPresent()){chosen.addAll(List.of(a,b.get(),c.get(),d.get()));break;}
                }
                if(chosen.size()!=4)return false;
            }else{
                for(Pier a:candidates)for(Pier b:candidates)if(chosen.isEmpty()&&a.cell()!=b.cell()&&a.dx()*b.dx()+a.dz()*b.dz()<0){chosen.add(a);chosen.add(b);}
                if(chosen.isEmpty())return false;
                for(Pier a:candidates)if(chosen.size()<4&&chosen.stream().allMatch(b->Math.abs(a.dx()-b.dx())+Math.abs(a.dz()-b.dz())>=3))chosen.add(a);
            }
            byte post=l.culture().equals("dwarven")||l.culture().equals("orcish")||l.culture().equals("undead")||l.culture().equals("demon")?MASONRY:POST;
            for(Pier a:chosen){for(int y=rise+1;y<=minEave;y++)place(a.cell(),y,post);for(int j:a.beam())place(j,minEave,TRIM);}
            for(var e:roof.entrySet())for(int y=minEave;y<=e.getValue();y++)place(e.getKey(),y,ROOF);
            return true;
        }
        void canopies(){int rad=l.tier()==1?2:4;
            for(int k=0;k<l.towers().size();k++){Map<Integer,Integer> roof=new TreeMap<>();for(var a:style.crowns())if(a.tower()==k)roof.put(at(a.x(),a.z()),a.y());int eave=roof.values().stream().mapToInt(Integer::intValue).min().orElse(0);
                if(crown(roof,l.towers().get(k),eave,rad))roofedTowers++;
            }
            for(var g:l.gates()){Point t=g.threshold();int dx=Integer.signum(g.approach().x()-t.x()),dz=Integer.signum(g.approach().z()-t.z());Map<Integer,Integer> roof=new TreeMap<>();int base=rise+4;
                for(int a=-4;a<=4;a++)for(int b=-1;b<=1;b++){int x=t.x()+dx*b-dz*a,z=t.z()+dz*b+dx*a;if(in(x,z))roof.put(at(x,z),base+1-Math.abs(b));}
                if(crown(roof,t,base,4))roofedGates++;
            }
        }
        Mesh mesh(){return new Mesh(s,style,n,h,blocks,walls,towers,stairs,battlements,gatehouses,roofedTowers,roofedGates,piers,stringers,(BitSet)pierEdits.clone(),shellBlocks,roofBlocks,windowBlocks);}
        // Building floors in V7B.3 are an intentionally broad walkable envelope,
        // so they can lack structural supports. Add minimal grounded interior piers,
        // narrowing only surplus floor centers, and revalidate every required route.
        void groundPlatforms(){BitSet protectedCells=new BitSet(p*h);for(var a:s.anchors()){
                var v=a.cell();for(int z=v.z()-1;z<=v.z()+1;z++)for(int x=v.x()-1;x<=v.x()+1;x++)if(in(x,z))for(int y=v.y()+1;y<=v.y()+3;y++)protectedCells.set(y*p+at(x,z));
            }
            for(var f:s.flights())for(var a:f.steps())for(int q=-1;q<=1;q++){int i=at(a.x()-f.dz()*q,a.z()+f.dx()*q);for(int y=a.y()+1;y<=a.y()+3;y++)protectedCells.set(y*p+i);}
            // Overlaid stair flights can have diagonal-only treads (legal in
            // Minecraft but visibly floating). Add a continuous side stringer
            // within the host footprint, on a side that preserves all routes.
            for(var f:s.flights())if(!f.defensive()){
                BitSet connected=grounded(mesh());boolean missing=false;for(var a:f.steps())if(!connected.get(a.y()*p+at(a.x(),a.z())))missing=true;if(!missing)continue;
                for(int side:new int[]{-2,2}){BitSet trial=new BitSet(p*h);boolean ok=true;
                    for(int j=0;j<f.steps().size()&&ok;j++){
                        var a=f.steps().get(j);int x=a.x()-f.dz()*side,z=a.z()+f.dx()*side;
                        if(!in(x,z)){ok=false;break;}int q=at(x,z);if(owner[q]!=f.id()||protectedColumns.get(q)){ok=false;break;}
                        int bottom=j==0?a.y():f.steps().get(j-1).y();for(int y=bottom;y<=a.y();y++)if(get(q,y)==AIR){int k=y*p+q;if(protectedCells.get(k)){ok=false;break;}trial.set(k);}
                    }
                    if(!ok||trial.isEmpty())continue;for(int k=trial.nextSetBit(0);k>=0;k=trial.nextSetBit(k+1)){blocks[k]=MASONRY;pierEdits.set(k);}
                    if(routes(mesh())>=0){stringers++;break;}for(int k=trial.nextSetBit(0);k>=0;k=trial.nextSetBit(k+1)){blocks[k]=AIR;pierEdits.clear(k);}
                }
            }
            BitSet rejected=new BitSet(p*h);for(int pass=0;pass<64;pass++){
                BitSet grounded=grounded(mesh());int found=-1,bestScore=Integer.MAX_VALUE;
                for(int i=p;i<blocks.length;i++)if(blocks[i]!=AIR&&!grounded.get(i)&&!rejected.get(i)){
                    int q=i%p,y=i/p,x=q%n,z=q/n;if(owner[q]==0||protectedColumns.get(q)||get(q,0)==AIR)continue;
                    boolean ok=true;int empty=0;for(int dy=1;dy<y;dy++){int k=dy*p+q;if(protectedCells.get(k)){ok=false;break;}if(get(q,dy)==AIR)empty++;}
                    if(!ok||empty==0)continue;
                    int boundary=4;for(int[] d:HoldSpatialPlan.DIR)if(!in(x+d[0],z+d[1])||owner[at(x+d[0],z+d[1])]!=owner[q])boundary--;
                    int score=boundary*10+y;if(score<bestScore){bestScore=score;found=i;}
                }
                boolean complete=true;for(int i=p;i<blocks.length;i++)if(blocks[i]!=AIR&&!grounded.get(i)){complete=false;break;}if(complete)return;
                if(found<0){int missing=0;String example="";for(int i=p;i<blocks.length;i++)if(blocks[i]!=AIR&&!grounded.get(i)){missing++;if(example.isEmpty())example=(i%n)+","+(i/p)+","+(i/n%n)+" owner="+owner[i%p]+" block="+blocks[i];}throw new IllegalStateException("unsupported architectural platform has no safe pier: "+l.tier()+" "+l.culture()+" "+c.type()+" "+missing+" cells; "+example+" rejected "+rejected.cardinality());}
                int q=found%p,top=found/p;List<Integer> added=new ArrayList<>();byte post=l.culture().equals("dwarven")||l.culture().equals("orcish")||l.culture().equals("undead")||l.culture().equals("demon")?MASONRY:POST;
                for(int y=1;y<top;y++)if(get(q,y)==AIR){int i=y*p+q;blocks[i]=post;added.add(i);pierEdits.set(i);}
                // A structural pier is inside its own building footprint only;
                // restore exact old air if any three-wide required route fails.
                if(routes(mesh())>=0)piers++;else{for(int i:added){blocks[i]=AIR;pierEdits.clear(i);}rejected.set(found);}
            }
            throw new IllegalStateException("structural pier search exhausted");
        }
        /** Reserve intentional portals independently of architectural mass boundaries. */
        void protect(BitSet mask,int x,int z,int y,int width,int depth){
            for(int zz=z-width;zz<=z+width;zz++)for(int xx=x-width;xx<=x+width;xx++)if(in(xx,zz))for(int dy=1;dy<=depth&&y+dy<h;dy++)mask.set((y+dy)*p+at(xx,zz));
        }
        void shells(){
            BitSet protectedAir=new BitSet(blocks.length),addedEnclosure=new BitSet(blocks.length);
            // Full three-wide stair and anchor clearances, including wall joins.
            for(var a:s.anchors()){var v=a.cell();protect(protectedAir,v.x(),v.z(),v.y(),1,3);}
            for(var f:s.flights())for(var a:f.steps())for(int q=-1;q<=1;q++)protect(protectedAir,a.x()-f.dz()*q,a.z()+f.dx()*q,a.y(),0,3);
            for(var j:c.connections()){int y=j.wall()||j.elevated()?rise:0;for(Point q:j.centerline())protect(protectedAir,q.x(),q.z(),y,1,3);}
            for(var q:r.links())for(Point v:q.centerline())protect(protectedAir,v.x(),v.z(),0,q.width()/2,3);
            // Each original plot has a specific door facing its landing. Continue
            // the three-wide portal through the facade and two cells inside.
            for(var plot:l.plots()){
                Box b=plot.bounds();Point a=plot.landing().center();int dx=a.x()<b.x()?1:a.x()>=b.endX()?-1:0,dz=a.z()<b.z()?1:a.z()>=b.endZ()?-1:0;
                for(int k=0;k<5;k++)protect(protectedAir,a.x()+dx*k,a.z()+dz*k,0,1,3);
            }
            // The existing graph crosses narrow joints and staircase approaches.
            // Preserve the complete route to every mandatory anchor, not only the endpoint.
            int[] parents=new int[blocks.length];if(routes(mesh(),parents)<0)throw new IllegalStateException("invalid base routes");
            BitSet visited=new BitSet(blocks.length);
            for(var a:s.anchors()){
                var v=a.cell();int k=v.y()*p+at(v.x(),v.z());
                while(!visited.get(k)){visited.set(k);protect(protectedAir,k%n,k/n%n,k/p,1,3);if(parents[k]==k)break;if(parents[k]<0)throw new IllegalStateException("missing anchor route");k=parents[k];}
            }
            int[] roof=new int[p],minRoof=new int[p];Arrays.fill(roof,-1);Arrays.fill(minRoof,-1);
            for(var cell:style.roofs()){int i=at(cell.x(),cell.z());roof[i]=cell.y();minRoof[i]=cell.y();}
            // Connect stepped roof elevations with vertical risers. Build only above
            // the highest required support/headroom; the interior stays hollow.
            for(int i=0;i<p;i++)if(roof[i]>=0){int x=i%n,z=i/n;for(var d:HoldSpatialPlan.DIR){int xx=x+d[0],zz=z+d[1];if(in(xx,zz)&&roof[at(xx,zz)]>=0)minRoof[i]=Math.min(minRoof[i],roof[at(xx,zz)]);}}
            for(int i=0;i<p;i++)if(roof[i]>=0){int x=i%n,z=i/n;boolean boundary=false;for(var d:HoldSpatialPlan.DIR){int xx=x+d[0],zz=z+d[1];if(!in(xx,zz)||owner[at(xx,zz)]==0)boundary=true;}
                if(!boundary)continue;
                boolean pier=(x+z)%style.style().pierSpacing()==0;
                for(int y=1;y<roof[i];y++){
                    int k=y*p+i;if(protectedAir.get(k)||reserved(i,y)||get(i,y)!=AIR)continue;
                    // Window rhythm and cornices are geometry, not randomized material speckling.
                    int local=y%rise;boolean window=!pier&&local>=2&&local<Math.min(rise,2+style.style().windowHeight())&&(x+z)%style.style().pierSpacing()>=2&&(x+z)%style.style().pierSpacing()<=3;
                    byte kind=window?GLASS:local==0||pier?TRIM:MASONRY;
                    blocks[k]=kind;if(l.authored()!=null)addedEnclosure.set(k);if(clear(i,y))pierEdits.set(k);shellBlocks++;if(window)windowBlocks++;
                }
            }
            for(int i=0;i<p;i++)if(roof[i]>=0){for(int y=Math.max(1,minRoof[i]);y<=roof[i];y++)if(get(i,y)==AIR&&!clear(i,y)&&!reserved(i,y)){blocks[y*p+i]=ROOF;if(l.authored()!=null)addedEnclosure.set(y*p+i);roofBlocks++;}}
            // Roof cells on a horizontal step must be supported; widen the
            // vertical riser down to the adjacent roof while preserving clearance.
            if(l.authored()!=null){
                // A new narrow room may have optional reachable floor centers cut
                // off by the provisional enclosure. Restore the exact previous
                // connected path through newly added *air-replacing* material only.
                // The full route check remains unchanged, including all centers;
                // subsequent quality/assembly passes close registered facades.
                for(int attempt=0;attempt<8;attempt++){
                    BitSet isolated=new BitSet(blocks.length);if(routes(mesh(),null,isolated)>=0)break;
                    if(isolated.isEmpty())break;BitSet repair=new BitSet(blocks.length),walked=new BitSet(blocks.length);
                    for(int i=isolated.nextSetBit(0);i>=0;i=isolated.nextSetBit(i+1)){
                        int k=i;while(k>=0&&!walked.get(k)){walked.set(k);protect(repair,k%n,k/n%n,k/p,1,3);if(parents[k]==k)break;k=parents[k];}
                    }
                    repair.and(addedEnclosure);if(repair.isEmpty())break;
                    for(int k=repair.nextSetBit(0);k>=0;k=repair.nextSetBit(k+1)){
                        if(blocks[k]==ROOF)roofBlocks--;else{shellBlocks--;if(blocks[k]==GLASS)windowBlocks--;}
                        blocks[k]=AIR;pierEdits.clear(k);addedEnclosure.clear(k);
                    }
                }
            }
            // Roof cells on a horizontal step must be supported; widen the
            // vertical riser down to the adjacent roof while preserving clearance.
            if(routes(mesh())<0)throw new IllegalStateException("enclosure obstructs navigation");
        }
        Mesh build(){init();walls();stairs();gates();parapets();canopies();if(enclosed)shells();groundPlatforms();return mesh();}
    }
}
