package com.bannerclaim;

import java.util.*;
import static com.bannerclaim.HoldPhysicalPlan.*;
import static com.bannerclaim.HoldLayoutPlan.*;
import static com.bannerclaim.HoldGateAssembly.*;

/** V7D.2: an owned, two-storey Woodland Ranger hall with a lower service wing.
 * Reuses the existing room/door/stair anchors. The authored roof, floor and fixture plan
 * is built inside one mass, not by opening arbitrary holes in unrelated structures. */
final class HoldHallAssembly {
    record Design(int mass,Box hall,List<Box> wings,int eave,int ridge,int wingRidge,Map<Integer,Byte> writes,
                  BitSet air,List<Probe> probes,List<Position> tables,List<Position> balcony,List<Position> lanterns,List<HoldCulturalArchitecture.RoofCell> roof){}
    record Result(HoldConstructionQuality.Result quality,Design design){}
    static Result build(HoldConstructionQuality.Result base){return new Builder(base).build();}
    static final class Builder {
        final HoldConstructionQuality.Result base;final Mesh m;final int n,p,h,id,rise;final Box box;final List<Box> wings;final int[] owner;final byte[] b;
        final int eave,ridge;final int[] tops;final BitSet protectedCells=new BitSet(),air=new BitSet(),outsideWrites=new BitSet();final List<Probe> probes=new ArrayList<>();final List<Position> tables=new ArrayList<>(),balcony=new ArrayList<>(),lanterns=new ArrayList<>();final List<HoldCulturalArchitecture.RoofCell> roofs=new ArrayList<>();
        Builder(HoldConstructionQuality.Result base){this.base=base;m=base.mesh();n=m.width();p=n*n;h=m.height();rise=m.spatial().storey();var c=m.spatial().composition();var mass=c.masses().stream().filter(q->q.role()==HoldCompositionV2.Room.GREAT_HALL).findFirst().orElseThrow(()->new IllegalStateException("no great hall assigned"));id=mass.id();box=mass.original();wings=mass.wings();owner=c.owner();b=m.blocks().clone();eave=rise+5;ridge=eave+(box.d()-1)/2;tops=new int[p];
            if(!c.circulation().layout().culture().equals("woodland_ranger")||rise!=6||mass.floors()!=2||box.w()<15||box.d()<9||box.w()<box.d()||ridge+2>=h)fail("hall grammar needs a two-floor longitudinal Ranger hall");
            if(c.connections().stream().anyMatch(q->q.a()==id||q.b()==id))fail("hall has external elevated interface not yet supported");
        }
        void fail(String s){throw new IllegalStateException(s);}boolean in(int x,int z){return x>=0&&z>=0&&x<n&&z<n;}boolean owns(int x,int z){return in(x,z)&&owner[z*n+x]==id;}int k(int x,int y,int z){if(!in(x,z)||y<0||y>=h)throw new IllegalStateException("hall bounds");return m.at(x,y,z);}boolean boundary(int x,int z){for(var d:HoldSpatialPlan.DIR)if(!owns(x+d[0],z+d[1]))return true;return false;}
        void set(int x,int y,int z,byte token){int i=k(x,y,z);if(!owns(x,z))fail("write outside hall");if(protectedCells.get(i)&&m.blocks()[i]!=token)fail("protected door/stair conflict "+x+","+y+","+z);b[i]=token;}
        void protect(){for(var d:base.doors())if(owns(d.x(),d.z()))for(int j=0;j<d.width();j++){int x=d.x()-d.dz()*j,z=d.z()+d.dx()*j;for(int y=d.y();y<=d.y()+3;y++)protectedCells.set(k(x,y,z));for(int sign:new int[]{-1,1})for(int y=d.y();y<=d.y()+2;y++)if(owns(x+sign*d.dx(),z+sign*d.dz()))protectedCells.set(k(x+sign*d.dx(),y,z+sign*d.dz()));}
            for(var f:m.spatial().flights())for(var a:f.steps())if(owns(a.x(),a.z()))for(int q=-1;q<=1;q++){int x=a.x()-f.dz()*q,z=a.z()+f.dx()*q;for(int y=0;y<=a.y()+2;y++)protectedCells.set(k(x,y,z));}
            for(var a:m.spatial().anchors()){var q=a.cell();if(owns(q.x(),q.z()))for(int y=q.y();y<=q.y()+2;y++)protectedCells.set(k(q.x(),y,q.z()));}
        }
        void write(int x,int y,int z,byte token){int i=k(x,y,z);if(!protectedCells.get(i))set(x,y,z,token);}
        int roof(int x,int z){if(box.contains(x,z))return eave+Math.min(z-box.z(),box.endZ()-1-z);for(Box w:wings)if(w.contains(x,z))return rise+2+Math.min(z-w.z(),w.endZ()-1-z);fail("unclassified hall cell");return 0;}
        byte slope(int x,int z){Box q=box.contains(x,z)?box:wings.stream().filter(w->w.contains(x,z)).findFirst().orElseThrow();int a=z-q.z(),c=q.endZ()-1-z;return a==c?FLOOR:roofStair(0,a<c?1:-1);}
        void shell(){protect();int cx=box.center().x();for(int z=0;z<n;z++)for(int x=0;x<n;x++)if(owns(x,z)){
            for(int y=1;y<h;y++)write(x,y,z,AIR);int top=roof(x,z);tops[z*n+x]=top;roofs.add(new HoldCulturalArchitecture.RoofCell(x,top,z,id));write(x,0,z,boundary(x,z)?FOUNDATION:FLOOR);
            boolean edge=boundary(x,z);boolean main=box.contains(x,z);boolean gable=main&&(x==box.x()||x==box.endX()-1);boolean pier=main?(gable?Math.floorMod(z-box.z(),5)==0:Math.floorMod(x-box.x(),5)==0):Math.floorMod(x+z,4)==0;
            if(edge)for(int y=1;y<top;y++){
                boolean beam=y==4||y==rise||y==(main?eave:rise+2)-1;boolean low=y<=3;boolean bay=main?(gable?Math.floorMod(z-box.z(),5)==2||Math.floorMod(z-box.z(),5)==3:Math.floorMod(x-box.x(),5)==2||Math.floorMod(x-box.x(),5)==3):Math.floorMod(x+z,5)==2;
                boolean brace=gable&&y>=eave-2&&(Math.abs(z-box.center().z())==y-(eave-2)||z==box.center().z());
                byte v=beam||pier||brace?POST:low||y<eave?MASONRY:FLOOR;if(bay&&!pier&&(y==2||y==3||y==7||y==8))v=GLASS;if(gable&&!pier&&Math.abs(z-box.center().z())<=1&&y>=eave&&y<=eave+2)v=GLASS;write(x,y,z,v);
            }
            // Ground floor is divided into service/dining and council rooms by the existing registered interior portal.
            for(var d:base.doors())if(d.use().equals("ROOM")&&owns(d.x(),d.z())){boolean line=d.dx()!=0?x==d.x()&&box.contains(x,z):z==d.z()&&box.contains(x,z);if(line)for(int y=1;y<rise;y++)write(x,y,z,y==rise-1?POST:MASONRY);}
            // Keep the existing stairs and upper anchor on an L/cross balcony. Open the two main volumes to the rafters.
            boolean upper=!main||edge||z<=box.z()+3||Math.abs(x-cx)<=1;
            if(upper){write(x,rise,z,FLOOR);if(!edge)balcony.add(new Position(x,rise,z));}
            // The lower wing abuts the main gable; fill the exposed return above the wing ridge.
            if(main&&(x==box.x()||x==box.endX()-1))for(int y=1;y<top;y++)if(y>rise+2||edge)write(x,y,z,edge?b[k(x,y,z)]:y>rise+2?POST:MASONRY);
            // Two-cell roof shell; every slope rises by one block, a closed underside remains beneath the stairs.
            write(x,top-1,z,FLOOR);write(x,top,z,slope(x,z));
        }
        // Repeated timber trusses at the structural bay spacing; above walking headroom.
        for(int x=box.x()+4;x<box.endX()-1;x+=5)for(int z=box.z()+1;z<box.endZ()-1;z++)write(x,eave-1,z,POST);
        // Balcony guards at the open-floor edges, except at protected stair or anchor points.
        for(var a:balcony){int x=a.x(),z=a.z();boolean drop=false;for(var d:HoldSpatialPlan.DIR){int xx=x+d[0],zz=z+d[1];if(box.contains(xx,zz)&&b[k(xx,rise,zz)]==AIR)drop=true;}if(drop&&!protectedCells.get(k(x,rise+1,z)))write(x,rise+1,z,POST);}
        // Portal brow: a deep timber lintel and flanking corbels above the two registered leaves.
        for(var d:base.doors())if(owns(d.x(),d.z())&&d.use().equals("ENTRY_WIDE")){
            int sideX=-d.dz(),sideZ=d.dx();for(int j=-1;j<=d.width();j++){
                int x=d.x()-d.dx()+sideX*j,z=d.z()-d.dz()+sideZ*j;
                if(!in(x,z)||owner[z*n+x]!=0||m.wallBand().get(z*n+x))fail("entry bay outside safe ground");
                for(int y=4;y<=5;y++){int i=k(x,y,z);if(b[i]!=AIR)fail("entry bay projection conflict");b[i]=y==4&&(j==-1||j==d.width())?MASONRY:POST;outsideWrites.set(i);}
                int wallx=x+d.dx(),wallz=z+d.dz();if(owns(wallx,wallz))for(int y=4;y<=5;y++)write(wallx,y,wallz,POST);
            }
        }
        // Project selected upper framing bays one cell. They are tied directly to wall beams.
        for(int z=box.z();z<box.endZ();z++)for(int x=box.x();x<box.endX();x++)if(boundary(x,z)){
            boolean gable=x==box.x()||x==box.endX()-1;boolean pier=gable?Math.floorMod(z-box.z(),5)==0:Math.floorMod(x-box.x(),5)==0;if(!pier)continue;
            for(var d:HoldSpatialPlan.DIR){int xx=x+d[0],zz=z+d[1];if(!in(xx,zz)||owner[zz*n+xx]!=0||m.wallBand().get(zz*n+xx)||m.towerBand().get(zz*n+xx))continue;
                boolean clear=true;for(int y=5;y<=8;y++)if(b[k(xx,y,zz)]!=AIR)clear=false;if(!clear)continue;
                for(int y=5;y<=8;y++){int i=k(xx,y,zz);b[i]=y==5?TRIM:POST;outsideWrites.set(i);}write(x,5,z,POST);
            }
        }
        // One-block overhanging eaves and gable verge. Reject conflicts with unrelated solids; no ground-level expansion.
        for(int z=0;z<n;z++)for(int x=0;x<n;x++)if(owns(x,z)&&boundary(x,z))for(var d:HoldSpatialPlan.DIR){int xx=x+d[0],zz=z+d[1];if(!in(xx,zz)||owner[zz*n+xx]!=0||m.wallBand().get(zz*n+xx)||m.towerBand().get(zz*n+xx))continue;int y=roof(x,z);if(y>rise+2&&HoldFortAssembly.nearDefense(m,xx,zz))continue;if(z==box.z()||z==box.endZ()-1||wingEave(x,z))y--;int i=k(xx,y,zz);if(b[i]!=AIR)continue;b[i]=slope(x,z);outsideWrites.set(i);int below=k(xx,y-1,zz);if(b[below]==AIR){b[below]=FLOOR;outsideWrites.set(below);}}
        }
        boolean wingEave(int x,int z){for(Box w:wings)if(w.contains(x,z)&&(z==w.z()||z==w.endZ()-1))return true;return false;}
        Mesh mesh(){var old=m.culture();List<HoldCulturalArchitecture.RoofCell> all=new ArrayList<>();for(var r:old.roofs())if(r.mass()!=id)all.add(r);all.addAll(roofs);var styles=new ArrayList<HoldCulturalArchitecture.MassProfile>();for(var profile:old.masses())styles.add(profile.id()==id?new HoldCulturalArchitecture.MassProfile(id,eave,ridge,HoldCulturalArchitecture.Roof.LONG_GABLE,5,2):profile);var culture=new HoldCulturalArchitecture.Plan(old.style(),old.region(),old.palette(),all,old.crowns(),styles,old.portal());return new Mesh(m.spatial(),culture,n,h,b,m.wallBand(),m.towerBand(),m.stairBlocks(),m.battlementBlocks(),m.gatehouses(),m.roofedTowers(),m.roofedGates(),m.piers(),m.stringers(),m.pierEdits(),m.shellBlocks(),m.roofBlocks(),m.windowBlocks());}
        boolean vacant(int x,int y,int z){return owns(x,z)&&b[k(x,y,z)]==AIR&&!protectedCells.get(k(x,y,z));}
        boolean fixture(String name,byte kind,int x,int y,int z,int ax,int az){if(!vacant(x,y,z)||!owns(ax,az)||!HoldGateAssembly.stand(mesh(),k(ax,y-1,az)))return false;int i=k(x,y,z);if(b[k(x,y-1,z)]==AIR)return false;b[i]=kind;var seen=HoldConstructionQuality.reachable(mesh());if(!seen.get(k(ax,y-1,az))||m.spatial().anchors().stream().anyMatch(a->!seen.get(k(a.cell().x(),a.cell().y(),a.cell().z())))||probes.stream().anyMatch(q->!seen.get(k(q.support().x(),q.support().y(),q.support().z())))){b[i]=AIR;return false;}probes.add(new Probe(name,new Position(ax,y-1,az),new Position(x,y,z),kind));protectedCells.set(k(ax,y,az));protectedCells.set(k(ax,y+1,az));return true;}
        void compactTable(boolean east){int cx=box.center().x(),cz=box.center().z();int first=east?cx+2:box.x()+2,last=east?box.endX()-3:cx-2;
            for(int len:new int[]{5,4,3})for(int dz:new int[]{east?-2:2,east?2:-2,0,-3,3,-1,1})for(int x=first;x+len-1<=last;x++){
                int z=cz+dz;if(z<=box.z()||z>=box.endZ()-1)continue;boolean ok=true;
                for(int xx=x;xx<x+len;xx++)if(!vacant(xx,1,z)||b[k(xx,0,z)]==AIR)ok=false;if(!ok)continue;
                List<Integer> trial=new ArrayList<>();for(int xx=x;xx<x+len;xx++){int i=k(xx,1,z);b[i]=FLOOR;trial.add(i);}
                var seen=HoldConstructionQuality.reachable(mesh());if(m.spatial().anchors().stream().anyMatch(a->!seen.get(k(a.cell().x(),a.cell().y(),a.cell().z()))))ok=false;
                for(int xx=x;xx<x+len;xx++)if(!seen.get(k(xx,0,z-1))&&!seen.get(k(xx,0,z+1)))ok=false;
                if(ok){for(int xx=x;xx<x+len;xx++)tables.add(new Position(xx,1,z));return;}
                for(int i:trial)b[i]=AIR;
            }fail(east?"no council table span":"no dining table span");
        }
        void furnish(){int cx=box.center().x(),cz=box.center().z(); // Long table in council room, adjacent benches and a clear central circulation lane.
            if(m.spatial().composition().circulation().layout().authored()!=null){compactTable(true);compactTable(false);}else{
            for(int x=cx+3;x<=box.endX()-4;x++){int z=cz-2;if(vacant(x,1,z)&&b[k(x,0,z)]!=AIR){b[k(x,1,z)]=FLOOR;tables.add(new Position(x,1,z));}if(vacant(x,1,z+1))b[k(x,1,z+1)]=roofStair(0,-1);}
            if(tables.size()<3)fail("no council table span");
            int before=tables.size();for(int x=box.x()+3;x<=cx-3;x++){int z=cz+2;if(vacant(x,1,z)&&b[k(x,0,z)]!=AIR){b[k(x,1,z)]=FLOOR;tables.add(new Position(x,1,z));}if(vacant(x,1,z+1))b[k(x,1,z+1)]=roofStair(0,-1);}
            if(tables.size()-before<3)fail("no dining table span");}
            // Required furniture chosen deterministically within appropriate room zones, with actual adjacent access.
            placeRole("council-map",CARTOGRAPHY,box,0,true);placeRole("council-records",BOOKS,box,0,true);placeRole("hall-supplies",BARREL,box,0,false);placeRole("service-hearth",FURNACE,wings.isEmpty()?box:wings.getFirst(),0,false);placeRole("service-storage",BARREL,wings.isEmpty()?box:wings.getFirst(),0,false);placeRole("upper-records",BOOKS,box,rise,false);
            // Real hanging lanterns placed only below an existing full timber or masonry beam.
            for(int x:new int[]{box.x()+4,cx-1,cx+1,box.endX()-4})for(int z:new int[]{box.z()+2,cz,box.endZ()-3})for(int y:new int[]{rise-1,eave-2})if(vacant(x,y,z)&&(b[k(x,y+1,z)]==FLOOR||b[k(x,y+1,z)]==POST||b[k(x,y+1,z)]==MASONRY)&&b[k(x,y-1,z)]==AIR){b[k(x,y,z)]=LANTERN;lanterns.add(new Position(x,y,z));}
            if(lanterns.size()<3)fail("no supported hall lighting");
        }
        void placeRole(String name,byte kind,Box area,int y,boolean east){List<Point> candidates=new ArrayList<>();for(int z=area.z()+1;z<area.endZ()-1;z++)for(int x=area.x()+1;x<area.endX()-1;x++)if(!area.equals(box)||y>0||east==(x>box.center().x()))candidates.add(new Point(x,z));candidates.sort(Comparator.comparingInt(q->Math.min(Math.min(q.x()-area.x(),area.endX()-1-q.x()),Math.min(q.z()-area.z(),area.endZ()-1-q.z()))));for(var q:candidates)for(var d:HoldSpatialPlan.DIR)if(fixture(name,kind,q.x(),y+1,q.z(),q.x()+d[0],q.z()+d[1]))return;fail("required room furnishing "+name);}
        Result build(){shell();furnish();Mesh out=mesh();Map<Integer,Byte> delta=new LinkedHashMap<>();for(int i=0;i<b.length;i++)if(b[i]!=m.blocks()[i])delta.put(i,b[i]);for(int i=0;i<b.length;i++)if(b[i]==AIR&&owns(i%n,i/n%n)&&i/p>0&&i/p<tops[i%p])air.set(i);var d=new Design(id,box,List.copyOf(wings),eave,ridge,roofs.stream().filter(q->!box.contains(q.x(),q.z())).mapToInt(HoldCulturalArchitecture.RoofCell::y).max().orElse(0),Map.copyOf(delta),air,List.copyOf(probes),List.copyOf(tables),List.copyOf(balcony),List.copyOf(lanterns),List.copyOf(roofs));var r=new HoldConstructionQuality.Result(out,base.doors(),base.filledHoles(),base.stairFill(),base.groundedStairs(),base.omittedFixtures(),HoldConstructionQuality.reachable(out).cardinality(),base.checkedFacadeCells());check(r,d);return new Result(r,d);}
    }
    static void check(HoldConstructionQuality.Result result,Design d){var m=result.mesh();for(var e:d.writes().entrySet())if(m.blocks()[e.getKey()]!=e.getValue())throw new IllegalStateException("hall assembly cell changed "+e.getKey());for(int i=d.air().nextSetBit(0);i>=0;i=d.air().nextSetBit(i+1))if(m.blocks()[i]!=AIR)throw new IllegalStateException("hall air obstructed");for(var r:d.roof())if(m.get(r.x(),r.y(),r.z())==AIR||m.get(r.x(),r.y()-1,r.z())==AIR)throw new IllegalStateException("roof seam");for(var l:d.lanterns())if(m.get(l.x(),l.y(),l.z())!=LANTERN||m.get(l.x(),l.y()+1,l.z())==AIR)throw new IllegalStateException("unsupported lantern");var seen=HoldConstructionQuality.reachable(m);for(var a:m.spatial().anchors())if(!seen.get(m.at(a.cell().x(),a.cell().y(),a.cell().z())))throw new IllegalStateException("lost anchor "+a);for(var q:d.probes()){var a=q.support();var f=q.fixture();if(!seen.get(m.at(a.x(),a.y(),a.z()))||m.get(f.x(),f.y(),f.z())!=q.expected())throw new IllegalStateException("missing fixture "+q.id());}}
    static List<Route> route(Result a){var m=a.quality().mesh();var d=a.design();var plot=m.spatial().composition().circulation().layout().plots().stream().filter(q->q.bounds().equals(d.hall())).findFirst().orElseThrow();var entry=plot.landing().center();Position cursor=new Position(entry.x(),0,entry.z());List<Route> routes=new ArrayList<>();for(var probe:d.probes()){routes.add(new Route(probe.id(),path(m,cursor,probe.support(),false)));cursor=probe.support();}routes.add(new Route("return-to-courtyard",path(m,cursor,new Position(entry.x(),0,entry.z()),false)));return routes;}
}
