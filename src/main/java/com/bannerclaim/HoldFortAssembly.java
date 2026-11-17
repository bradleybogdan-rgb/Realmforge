package com.bannerclaim;
import java.util.*;
import static com.bannerclaim.HoldPhysicalPlan.*;
import static com.bannerclaim.HoldLayoutPlan.*;
import static com.bannerclaim.HoldGateAssembly.*;
final class HoldFortAssembly {
record Bed(Position foot,Position head,Position access,byte footKind,byte headKind){}
record Building(int id,String role,Box main,List<Box> wings,int eave,int ridge,int changes,List<Probe> probes,List<Bed> beds,List<Position> lanterns){}
record PrivateRoom(int mass,Box bounds,HoldConstructionQuality.Door door){}
record Canopy(int tower,Box footprint,int baseY,int eave,int ridge,List<Position> posts,List<Position> roof){}
record Result(HoldConstructionQuality.Result quality,List<Building> buildings,List<Probe> probes,List<Bed> beds,List<Position> lanterns,List<Route> routes,Map<Integer,Byte> writes,int wallDetails,int towers,int courts,List<Canopy> canopies,List<PrivateRoom> privateRooms){}
static boolean nearDefense(Mesh m,int x,int z){
int n=m.width();var a=m.spatial().composition().circulation().layout().authored();if(a==null)return false;
for(int zz=Math.max(0,z-3);zz<=Math.min(n-1,z+3);zz++)for(int xx=Math.max(0,x-3);xx<=Math.min(n-1,x+3);xx++){
int i=zz*n+xx;if(m.wallBand().get(i)||m.towerBand().get(i)||a.bailey()!=null&&(a.bailey().wall().contains(xx,zz)||a.bailey().gatehouse().contains(xx,zz)))return true;
}return false;
}
static Result build(HoldConstructionQuality.Result base,HoldGateAssembly.Design gate,HoldHallAssembly.Design hall){return new Builder(base,gate,hall).build();}
static final class Builder {
final HoldConstructionQuality.Result base;final Mesh m;final int n,p,h,rise;final int[] owner;final byte[] b;final BitSet preserve=new BitSet(),safe=new BitSet();final HoldGateAssembly.Design gate;final HoldHallAssembly.Design hall; final List<HoldCulturalArchitecture.RoofCell> roofs=new ArrayList<>();final List<HoldCulturalArchitecture.MassProfile> profiles=new ArrayList<>();final List<Building> buildings=new ArrayList<>();final List<Probe> probes=new ArrayList<>();final List<Bed> beds=new ArrayList<>();final List<Position> lanterns=new ArrayList<>();final List<Route> routes=new ArrayList<>();final List<Canopy> canopies=new ArrayList<>();final List<PrivateRoom> privateRooms=new ArrayList<>();final List<HoldConstructionQuality.Door> doors=new ArrayList<>();int wallDetails,towerDetails,courtDetails;
Builder(HoldConstructionQuality.Result base,HoldGateAssembly.Design gate,HoldHallAssembly.Design hall){this.base=base;this.gate=gate;this.hall=hall;m=base.mesh();n=m.width();p=n*n;h=m.height();rise=m.spatial().storey();owner=m.spatial().composition().owner();b=m.blocks().clone();doors.addAll(base.doors());if(!m.spatial().composition().circulation().layout().culture().equals("woodland_ranger")||rise!=6)fail("Ranger L2 grammar only");prepare();}
void fail(String s){throw new IllegalStateException(s);}boolean in(int x,int z){return x>=0&&z>=0&&x<n&&z<n;}int k(int x,int y,int z){if(!in(x,z)||y<0||y>=h)fail("bounds "+x+","+y+","+z);return m.at(x,y,z);}boolean own(int id,int x,int z){return in(x,z)&&owner[z*n+x]==id;}boolean edge(int id,int x,int z){for(var d:HoldSpatialPlan.DIR)if(!own(id,x+d[0],z+d[1]))return true;return false;}void mark(int x,int y,int z){if(in(x,z)&&y>=0&&y<h)preserve.set(k(x,y,z));}
void prepare(){gate.writes().keySet().forEach(preserve::set);preserve.or(gate.intendedAir());preserve.or(gate.bearing());hall.writes().keySet().forEach(preserve::set);preserve.or(hall.air());for(var d:base.doors())for(int j=0;j<d.width();j++){int x=d.x()-d.dz()*j,z=d.z()+d.dx()*j;for(int y=d.y();y<=d.y()+3;y++)mark(x,y,z);for(int s:new int[]{-1,1})for(int y=d.y();y<=d.y()+2;y++)mark(x+s*d.dx(),y,z+s*d.dz());}
for(var f:m.spatial().flights())for(var a:f.steps())for(int q=-1;q<=1;q++)for(int y=0;y<=a.y()+2;y++)mark(a.x()-f.dz()*q,y,a.z()+f.dx()*q);
for(var a:m.spatial().anchors()){var q=a.cell();for(int y=q.y();y<=q.y()+2;y++)mark(q.x(),y,q.z());}
for(var j:m.spatial().composition().connections())if(j.wall()||j.elevated())for(var q:j.centerline())for(int dz=-1;dz<=1;dz++)for(int dx=-1;dx<=1;dx++)for(int y=rise;y<=rise+2;y++)mark(q.x()+dx,y,q.z()+dz);
var c=m.spatial().composition().circulation();safe.or(c.main());safe.or(c.secondary());safe.or(c.stairApproaches());safe.or(c.gatePassages());}
void put(int x,int y,int z,byte v){int i=k(x,y,z);if(!preserve.get(i))b[i]=v;}
Mesh mesh(){var old=m.culture();var rp=new ArrayList<>(roofs);var mp=new ArrayList<>(profiles);Set<Integer> changed=new HashSet<>();for(var a:profiles)changed.add(a.id());for(var r:old.roofs())if(!changed.contains(r.mass()))rp.add(r);for(var r:old.masses())if(mp.stream().noneMatch(q->q.id()==r.id()))mp.add(r);var c=new HoldCulturalArchitecture.Plan(old.style(),old.region(),old.palette(),rp,old.crowns(),mp,old.portal());return new Mesh(m.spatial(),c,n,h,b,m.wallBand(),m.towerBand(),m.stairBlocks(),m.battlementBlocks(),m.gatehouses(),m.roofedTowers(),m.roofedGates(),m.piers(),m.stringers(),m.pierEdits(),m.shellBlocks(),m.roofBlocks(),m.windowBlocks());}
Box part(HoldCompositionV2.Mass mass,int x,int z){if(mass.original().contains(x,z))return mass.original();return mass.wings().stream().filter(q->q.contains(x,z)).findFirst().orElse(null);}
boolean galleryReserved(int x,int z){var a=m.spatial().composition().circulation().layout().authored();return a!=null&&(a.gallery()!=null&&a.gallery().span().contains(x,z)||a.bailey()!=null&&(a.bailey().wall().contains(x,z)||a.bailey().gatehouse().contains(x,z))||a.shared()!=null&&a.shared().room().contains(x,z)||a.cottages().stream().anyMatch(c->c.bounds().contains(x,z)));}
boolean finishStyle(){return m.spatial().composition().circulation().layout().authored()!=null&&m.culture().region()==HoldCulturalArchitecture.Region.ARID;}
byte tile(byte v){return !finishStyle()?v:v==FLOOR?TILE:v>=TIMBER_N&&v<=TIMBER_W?(byte)(TILE_N+v-TIMBER_N):v;}
boolean galleryBearing(int x,int y,int z){var a=m.spatial().composition().circulation().layout().authored();if(a==null||a.gallery()==null||y>rise)return false;var g=a.gallery();for(var end:List.of(g.from(),g.to()))for(int side=-2;side<=2;side++)if(x==end.x()-g.dz()*side&&z==end.z()+g.dx()*side)return true;return false;}
boolean fortified(HoldCompositionV2.Mass mass){return m.spatial().composition().circulation().layout().authored()!=null&&mass.role()==HoldCompositionV2.Room.KEEP;}
boolean wallTerrace(HoldCompositionV2.Mass mass,Box q){return m.spatial().composition().circulation().layout().authored()!=null&&!q.equals(mass.original())&&m.spatial().composition().connections().stream().anyMatch(j->j.wall()&&j.a()==mass.id()&&q.contains(j.centerline().get(j.centerline().size()-2).x(),j.centerline().get(j.centerline().size()-2).z()));}
boolean coreEdge(Box q,int x,int z){return x==q.x()||x==q.endX()-1||z==q.z()||z==q.endZ()-1;}
int roofWingAt(HoldCompositionV2.Mass mass,int x,int z){int limit=rise+3;for(var d:HoldSpatialPlan.DIR){int xx=x+d[0],zz=z+d[1];if(!mass.original().contains(xx,zz)&&own(mass.id(),xx,zz))limit=Math.max(limit,roof(mass,xx,zz)+1);}return limit;}
boolean axisX(Box q){return q.w()>=q.d();}
int roof(HoldCompositionV2.Mass mass,int x,int z){Box q=part(mass,x,z);if(q==null)return m.culture().roofs().stream().filter(r->r.mass()==mass.id()&&r.x()==x&&r.z()==z).mapToInt(HoldCulturalArchitecture.RoofCell::y).findFirst().orElse(rise+3);boolean main=q.equals(mass.original());if(main&&fortified(mass))return 3*rise;if(wallTerrace(mass,q))return rise;int e=main?switch(mass.role()){case KEEP->rise+8;case BARRACKS->rise+4;case CHAMBERS->rise+5;case KITCHEN->5;default->rise+3;}:mass.floors()>1?rise+3:5;int cross=axisX(q)?Math.min(z-q.z(),q.endZ()-1-z):Math.min(x-q.x(),q.endX()-1-x);if(m.spatial().composition().circulation().layout().authored()!=null){int base=mass.floors()>1?rise+4:4;return base+(cross+1)/2;}return Math.min(h-2,e+cross);}
byte slope(Box q,int x,int z){if(axisX(q)){int a=z-q.z(),c=q.endZ()-1-z;return a==c||m.spatial().composition().circulation().layout().authored()!=null&&Math.min(a,c)%2==1?FLOOR:roofStair(0,a<c?1:-1);}int a=x-q.x(),c=q.endX()-1-x;return a==c||m.spatial().composition().circulation().layout().authored()!=null&&Math.min(a,c)%2==1?FLOOR:roofStair(a<c?1:-1,0);}
boolean anchorOK(Mesh out){var seen=HoldConstructionQuality.reachable(out);for(var a:m.spatial().anchors()){var t=a.cell();if(!seen.get(k(t.x(),t.y(),t.z())))return false;}for(var q:probes){var t=q.support();if(!seen.get(k(t.x(),t.y(),t.z())))return false;}for(var q:beds){var t=q.access();if(!seen.get(k(t.x(),t.y(),t.z())))return false;}return true;}
void shell(HoldCompositionV2.Mass mass){int id=mass.id(),max=0,min=h;Box main=mass.original();for(int z=0;z<n;z++)for(int x=0;x<n;x++)if(own(id,x,z)){
Box q=part(mass,x,z);int top=roof(mass,x,z);if(q==null){for(int y=0;y<h;y++)mark(x,y,z);for(var rr:m.culture().roofs())if(rr.mass()==id&&rr.x()==x&&rr.z()==z)roofs.add(rr);continue;}if(top+1>=h)fail("roof exceeds height");max=Math.max(max,top);min=Math.min(min,top);roofs.add(new HoldCulturalArchitecture.RoofCell(x,top,z,id));boolean ext=edge(id,x,z),multi=mass.floors()>1;boolean donjon=fortified(mass)&&q.equals(main),terrace=wallTerrace(mass,q);
for(int y=1;y<h;y++)put(x,y,z,AIR);put(x,0,z,ext?FOUNDATION:FLOOR);if(multi)put(x,rise,z,FLOOR);if(donjon)put(x,2*rise,z,FLOOR);
boolean gable=axisX(q)?x==q.x()||x==q.endX()-1:z==q.z()||z==q.endZ()-1;int bay=axisX(q)==gable?z-q.z():x-q.x();if(!axisX(q))bay=gable?x-q.x():z-q.z();else bay=gable?z-q.z():x-q.x();int period=mass.role()==HoldCompositionV2.Room.KEEP?5:4;boolean pier=Math.floorMod(bay,period)==0||x==q.x()&&z==q.z()||x==q.endX()-1&&z==q.endZ()-1;
if(donjon){
boolean boundary=coreEdge(main,x,z);
for(int y=1;y<top;y++)if(boundary&&(ext||y>=roofWingAt(mass,x,z))){
int bayo=(x==main.x()||x==main.endX()-1)?z-main.z():x-main.x();
boolean slit=bayo%5==2&&y%rise>=2&&y%rise<=3;
put(x,y,z,slit?GLASS:y%rise==0||y==top-1?TRIM:MASONRY);
}
}else if(ext)for(int y=1;y<top;y++){int floor=multi&&y>rise?rise:0,rel=y-floor;boolean beam=y==4||multi&&y==rise||y==top-1;boolean window=!pier&&Math.floorMod(bay,period)==2&&(rel==2||rel==3);boolean brace=gable&&y>=(multi?rise+4:4)&&(Math.abs(axisX(q)?z-q.center().z():x-q.center().x())==Math.max(0,top-y));byte v=beam||pier||brace?POST:rel<=2&&floor==0?MASONRY:FLOOR;if(finishStyle()&&v==FLOOR&&!galleryBearing(x,y,z))v=PLASTER;if(window)v=GLASS;if(mass.role()==HoldCompositionV2.Room.KEEP&&floor==0&&!beam&&!pier&&!window)v=MASONRY;put(x,y,z,v);}
for(var d:base.doors())if(d.use().equals("ROOM")&&own(id,d.x(),d.z())&&main.contains(x,z)&&(d.dx()!=0?x==d.x():z==d.z()))for(int y=1;y<(multi?rise:5);y++)put(x,y,z,y==(multi?rise:5)-1?POST:MASONRY);
for(var d:HoldSpatialPlan.DIR)if(own(id,x+d[0],z+d[1])){int low=roof(mass,x+d[0],z+d[1]);if(!donjon&&low<top-1)for(int y=low+1;y<top-1;y++)put(x,y,z,FLOOR);}
if(donjon){put(x,top,z,DECK);if(coreEdge(main,x,z)){
put(x,top+1,z,TRIM);int along=x==main.x()||x==main.endX()-1?z-main.z():x-main.x();
if(along%4<2||(x==main.x()||x==main.endX()-1)&&(z==main.z()||z==main.endZ()-1))put(x,top+2,z,MASONRY);
}}else if(terrace){put(x,top,z,DECK);if(ext){
boolean joinsWall=false;for(var d:HoldSpatialPlan.DIR){int xx=x+d[0],zz=z+d[1];if(in(xx,zz)&&m.wallBand().get(zz*n+xx))joinsWall=true;}
if(!joinsWall){put(x,top+1,z,TRIM);if(Math.floorMod(x+z,4)<2)put(x,top+2,z,MASONRY);}
}}else{put(x,top-1,z,FLOOR);put(x,top,z,tile(slope(q,x,z)));}
}
profiles.add(new HoldCulturalArchitecture.MassProfile(id,min,max,HoldCulturalArchitecture.Roof.LONG_GABLE,4,2));
for(int z=0;z<n;z++)for(int x=0;x<n;x++)if(own(id,x,z)&&edge(id,x,z)){Box q=part(mass,x,z);if(q==null||fortified(mass)&&q.equals(main)||wallTerrace(mass,q))continue;int top=roof(mass,x,z);for(var d:HoldSpatialPlan.DIR){int xx=x+d[0],zz=z+d[1];if(!in(xx,zz)||owner[zz*n+xx]!=0||galleryReserved(xx,zz)||m.wallBand().get(zz*n+xx)||m.towerBand().get(zz*n+xx))continue;int yt=top-(axisX(q)?d[1]!=0?1:0:d[0]!=0?1:0);if(yt>rise+2&&nearDefense(m,xx,zz))continue;if(yt>=2&&!preserve.get(k(xx,yt,zz))&&b[k(xx,yt,zz)]==AIR&&b[k(xx,yt-1,zz)]==AIR&&!preserve.get(k(xx,yt-1,zz))){put(xx,yt-1,zz,FLOOR);put(xx,yt,zz,tile(slope(q,x,z)));}
if(!safe.get(zz*n+xx)&&Math.floorMod(axisX(q)?x-q.x():z-q.z(),4)==0){boolean clear=true;for(int y=1;y<=3;y++)if(preserve.get(k(xx,y,zz))||b[k(xx,y,zz)]!=AIR)clear=false;if(clear&&b[k(xx,0,zz)]!=AIR){put(xx,1,zz,MASONRY);put(xx,2,zz,POST);put(xx,3,zz,POST);put(x,3,z,POST);}}
}}
for(var d:base.doors())if(own(id,d.x(),d.z())&&d.use().startsWith("ENTRY"))for(int j=-1;j<=d.width();j++){int x=d.x()-d.dx()-d.dz()*j,z=d.z()-d.dz()+d.dx()*j;if(in(x,z)&&owner[z*n+x]==0&&!galleryReserved(x,z)&&!m.wallBand().get(z*n+x)&&b[k(x,4,z)]==AIR&&!preserve.get(k(x,4,z))){put(x,4,z,POST);if(b[k(x+d.dx(),4,z+d.dz())]==AIR)put(x+d.dx(),4,z+d.dz(),POST);}}
if(!anchorOK(mesh())){var seen=HoldConstructionQuality.reachable(mesh());for(var a:m.spatial().anchors()){var t=a.cell();if(!seen.get(k(t.x(),t.y(),t.z())))System.out.println("lost "+a);}fail("shell obstructs route "+mass.role());}
}
void secureTerrace(HoldCompositionV2.Mass mass){
var layout=m.spatial().composition().circulation().layout();if(layout.authored()==null)return;
for(var join:m.spatial().composition().connections())if(join.wall()&&join.a()==mass.id()){
var line=join.centerline(); var first=line.getFirst(); var next=line.get(1);
int dx=Integer.signum(next.x()-first.x()),dz=Integer.signum(next.z()-first.z());
Box core=part(mass,first.x(),first.z());
if(core==null||core.contains(next.x(),next.z()))fail("terrace interface not at building boundary");
var wing=part(mass,next.x(),next.z());if(wing==null||!wallTerrace(mass,wing))fail("terrace interface has no wing");
List<Point> seam=new ArrayList<>();
for(int z=core.z();z<core.endZ();z++)for(int x=core.x();x<core.endX();x++)if(wing.contains(x+dx,z+dz))seam.add(new Point(x,z));
if(seam.size()<3)fail("terrace seam too narrow");
byte[] before=b.clone();boolean accepted=false;
for(var candidate:seam.stream().sorted(Comparator.comparingInt(q->Math.abs(q.x()-first.x())+Math.abs(q.z()-first.z()))).toList()){
int x=candidate.x(),z=candidate.z();if(!stand(mesh(),k(x-dx,rise,z-dz))||!stand(mesh(),k(x+dx,rise,z+dz)))continue;
if(!stand(mesh(),k(x,rise,z)))continue;
boolean clean=true;for(var cell:seam)for(int y=rise+1;y<=rise+3;y++){
byte v=b[k(cell.x(),y,cell.z())];if(HoldConstructionQuality.door(v)||v>=BARREL&&v<=FLETCHING||v>=BED_FIRST&&v<=BED_LAST)clean=false;
for(var f:m.spatial().flights())for(var t:f.steps())if(y>=t.y()&&y<=t.y()+2)for(int q=-1;q<=1;q++)if(cell.x()==t.x()-f.dz()*q&&cell.z()==t.z()+f.dx()*q)clean=false;
}if(!clean)continue;
for(var cell:seam)for(int y=rise+1;y<=rise+3;y++)b[k(cell.x(),y,cell.z())]=y==rise+3?TRIM:MASONRY;
for(int y=rise+1;y<=rise+2;y++)b[k(x,y,z)]=HoldConstructionQuality.token(-dx,-dz,y==rise+2,false);
if(anchorOK(mesh())&&stand(mesh(),k(x-dx,rise,z-dz))&&stand(mesh(),k(x+dx,rise,z+dz))){
doors.add(new HoldConstructionQuality.Door(x,rise,z,-dx,-dz,1,"TERRACE_ENTRY"));
for(var cell:seam)for(int y=rise+1;y<=rise+3;y++)mark(cell.x(),y,cell.z());
for(int sign:new int[]{-1,1})for(int y=rise;y<=rise+2;y++)mark(x+sign*dx,y,z+sign*dz);
accepted=true;break;
}
System.arraycopy(before,0,b,0,b.length);
}
if(!accepted)fail("no secure terrace doorway for "+mass.role()+" at "+first);
var gates=doors.stream().filter(d->d.use().equals("GALLERY")&&d.y()==rise&&wing.contains(d.x(),d.z())&&d.dx()==-dx&&d.dz()==-dz).toList();
if(gates.size()!=1)fail("terrace outer portal count "+gates.size());
var portal=gates.getFirst();
for(int z=wing.z();z<wing.endZ();z++)for(int x=wing.x();x<wing.endX();x++){
if(dx!=0?x!=portal.x():z!=portal.z())continue;
boolean leaf=false;for(int j=0;j<portal.width();j++)if(x==portal.x()-portal.dz()*j&&z==portal.z()+portal.dx()*j)leaf=true;
if(leaf)continue;
for(int y=rise+1;y<=rise+2;y++){
byte v=b[k(x,y,z)];if(HoldConstructionQuality.door(v)||v>=BARREL&&v<=FLETCHING||v>=BED_FIRST&&v<=BED_LAST)fail("outer terrace jamb collision");
for(var f:m.spatial().flights())for(var t:f.steps())if(y>=t.y()&&y<=t.y()+2)for(int q=-1;q<=1;q++)if(x==t.x()-f.dz()*q&&z==t.z()+f.dx()*q)fail("outer terrace jamb crosses stair");
b[k(x,y,z)]=MASONRY;mark(x,y,z);
}
}
if(!anchorOK(mesh()))fail("outer terrace jamb obstructs circulation");
}
}
boolean vacant(int id,int x,int y,int z){return own(id,x,z)&&y>=1&&y+1<h&&!preserve.get(k(x,y,z))&&b[k(x,y,z)]==AIR;}
List<Point> candidates(Box q){List<Point> a=new ArrayList<>();for(int z=q.z()+1;z<q.endZ()-1;z++)for(int x=q.x()+1;x<q.endX()-1;x++)a.add(new Point(x,z));a.sort(Comparator.comparingInt(v->Math.min(Math.min(v.x()-q.x(),q.endX()-1-v.x()),Math.min(v.z()-q.z(),q.endZ()-1-v.z()))));return a;}
boolean fixture(int id,String name,byte kind,Box q,int floor){for(var a:candidates(q))for(var d:HoldSpatialPlan.DIR){int x=a.x(),z=a.z(),y=floor+1,ax=x+d[0],az=z+d[1];if(!vacant(id,x,y,z)||!own(id,ax,az)||!stand(mesh(),k(ax,floor,az))||b[k(x,floor,z)]==AIR||b[k(x,y+1,z)]!=AIR)continue;int i=k(x,y,z);b[i]=kind;var probe=new Probe(name,new Position(ax,floor,az),new Position(x,y,z),kind);probes.add(probe);if(anchorOK(mesh())){mark(ax,y,az);mark(ax,y+1,az);mark(x,y,z);return true;}probes.removeLast();b[i]=AIR;}return false;}
void required(int id,String name,byte kind,Box q,int y){if(!fixture(id,name,kind,q,y))fail("fixture "+name);}
boolean bed(int id,Box q,int floor){for(var a:candidates(q))for(var d:HoldSpatialPlan.DIR){int x=a.x(),z=a.z(),y=floor+1,hx=x+d[0],hz=z+d[1];if(!vacant(id,x,y,z)||!vacant(id,hx,y,hz)||b[k(x,floor,z)]==AIR||b[k(hx,floor,hz)]==AIR||b[k(x,y+1,z)]!=AIR||b[k(hx,y+1,hz)]!=AIR)continue;for(int s:new int[]{-1,1}){int ax=x+s*d[1],az=z-s*d[0];if(!own(id,ax,az)||!stand(mesh(),k(ax,floor,az)))continue;byte ft=(byte)(BED_FIRST+2*(d[0]==1?1:d[0]==-1?3:d[1]==1?2:0)),hd=(byte)(ft+1);int i=k(x,y,z),j=k(hx,y,hz);b[i]=ft;b[j]=hd;var bed=new Bed(new Position(x,y,z),new Position(hx,y,hz),new Position(ax,floor,az),ft,hd);beds.add(bed);if(anchorOK(mesh())){mark(x,y,z);mark(hx,y,hz);mark(ax,y,az);mark(ax,y+1,az);return true;}beds.removeLast();b[i]=AIR;b[j]=AIR;}}return false;}
void privateRoom(HoldCompositionV2.Mass mass){Box main=mass.original();int id=mass.id();for(int sx:new int[]{1,-1})for(int sz:new int[]{1,-1})for(int size:new int[]{6,5}){int x=sx==1?main.x():main.endX()-size,z=sz==1?main.z():main.endZ()-size;Box q=new Box(x,z,size,size);int ax=sx==1?q.x():q.endX()-1,az=sz==1?q.z():q.endZ()-1,ix=sx==1?q.endX()-1:q.x(),iz=sz==1?q.endZ()-1:q.z();int dx=-sx,dz=0,doorX=ix,doorZ=q.center().z();boolean ok=true;for(int zz=q.z();zz<q.endZ();zz++)for(int xx=q.x();xx<q.endX();xx++){if(!own(id,xx,zz)||b[k(xx,rise,zz)]==AIR)ok=false;if(xx==ax||zz==az){if(!edge(id,xx,zz)||b[k(xx,rise+1,zz)]==AIR||HoldConstructionQuality.door(b[k(xx,rise+1,zz)]))ok=false;}else if(xx==ix||zz==iz){for(int y=rise+1;y<roof(mass,xx,zz)-1;y++)if(preserve.get(k(xx,y,zz)))ok=false;}else if(b[k(xx,rise+1,zz)]!=AIR||b[k(xx,rise+2,zz)]!=AIR||preserve.get(k(xx,rise+1,zz)))ok=false;}if(!ok||!own(id,doorX+sx,doorZ)||!stand(mesh(),k(doorX+sx,rise,doorZ)))continue;
byte[] saved=b.clone();for(int zz=q.z();zz<q.endZ();zz++)for(int xx=q.x();xx<q.endX();xx++)if(xx==ix||zz==iz)for(int y=rise+1;y<roof(mass,xx,zz)-1;y++)put(xx,y,zz,y==rise+3?POST:FLOOR);b[k(doorX,rise+1,doorZ)]=HoldConstructionQuality.token(dx,dz,false,false);b[k(doorX,rise+2,doorZ)]=HoldConstructionQuality.token(dx,dz,true,false);b[k(doorX,rise+3,doorZ)]=POST;var door=new HoldConstructionQuality.Door(doorX,rise,doorZ,dx,dz,1,"PRIVATE_ROOM");var center=q.center();if(anchorOK(mesh())&&HoldConstructionQuality.reachable(mesh()).get(k(center.x(),rise,center.z()))){doors.add(door);privateRooms.add(new PrivateRoom(id,q,door));for(int zz=q.z();zz<q.endZ();zz++)for(int xx=q.x();xx<q.endX();xx++)if(xx==ix||zz==iz)for(int y=rise+1;y<roof(mass,xx,zz)-1;y++)mark(xx,y,zz);for(int s:new int[]{-1,1})for(int y=rise;y<=rise+2;y++)mark(doorX+s, y,doorZ);return;}System.arraycopy(saved,0,b,0,b.length);
}}
Box sleepingBox(HoldCompositionV2.Mass m){return privateRooms.stream().filter(r->r.mass()==m.id()).map(PrivateRoom::bounds).findFirst().orElse(m.original());}
void furnish(HoldCompositionV2.Mass mass){int id=mass.id();Box q=mass.original();switch(mass.role()){
case KEEP->{required(id,"keep-command-map",CARTOGRAPHY,q,0);required(id,"keep-armory",SMITHING,q,0);required(id,"keep-treasury",BARREL,q,rise);required(id,"keep-records",BOOKS,q,rise);for(Box w:mass.wings())required(id,"keep-wing-supplies-"+w.x()+"-"+w.z(),BARREL,w,0);if(!bed(id,sleepingBox(mass),rise))fail("keep bed");if(fortified(mass)){required(id,"keep-upper-armory",FLETCHING,q,2*rise);required(id,"keep-roof-watch",BARREL,q,3*rise);}}
case BARRACKS->{required(id,"barracks-armory",SMITHING,q,0);required(id,"barracks-equipment",BARREL,q,0);required(id,"barracks-fletching",FLETCHING,q,0);for(int i=0;i<4;i++)if(!bed(id,q,rise))fail("barracks bed "+i);for(Box w:mass.wings())if(w.w()>=5&&w.d()>=5)required(id,"barracks-wing-rack-"+w.z(),BARREL,w,0);}
case KITCHEN->{required(id,"kitchen-hearth",FURNACE,q,0);required(id,"kitchen-smoker",SMOKER,q,0);required(id,"kitchen-prep",CRAFT,q,0);required(id,"kitchen-pantry",BARREL,q,0);required(id,"kitchen-grain",HAY,q,0);}
case CHAMBERS->{required(id,"chambers-linen",LOOM,q,0);required(id,"chambers-books",BOOKS,q,0);required(id,"chambers-personal-storage",BARREL,q,rise);for(int i=0;i<2;i++)if(!bed(id,i==0?sleepingBox(mass):q,rise))fail("chamber bed");for(Box w:mass.wings())required(id,"chambers-wing-"+w.z(),BOOKS,w,0);}
default->fail("unsupported room "+mass.role());}
for(int floor=0;floor<(mass.floors()>1?2:1);floor++){int level=floor*rise;int beam=level+4;for(int x=q.x()+3;x<q.endX()-2;x+=4)for(int z=q.z()+1;z<q.endZ()-1;z++){int i=k(x,beam,z);if(vacant(id,x,beam,z)&&beam<roof(mass,x,z)-1){boolean connected=z==q.z()+1?b[k(x,beam,z-1)]!=AIR:b[k(x,beam,z-1)]!=AIR;if(connected){b[i]=POST;if(!anchorOK(mesh()))b[i]=AIR;}}}}
if(mass.role()==HoldCompositionV2.Room.KITCHEN){var f=probes.stream().filter(t->t.id().equals("kitchen-hearth")).findFirst().orElseThrow().fixture();int x=f.x(),z=f.z(),top=roof(mass,x,z);boolean clear=true;for(int y=2;y<=top+3;y++)if(preserve.get(k(x,y,z)))clear=false;if(clear&&top+3<h){byte[] prior=b.clone();for(int y=2;y<=top+3;y++)put(x,y,z,y==top+3?TRIM:MASONRY);if(!anchorOK(mesh()))System.arraycopy(prior,0,b,0,b.length);}}
for(int floor=0;floor<(mass.floors()>1?2:1);floor++){int y=floor==0&&mass.floors()>1?rise-1:floor*rise+3;int count=0;for(var a:candidates(q)){int x=a.x(),z=a.z();if(count>=4)break;if(Math.floorMod(x+z,5)!=0||!vacant(id,x,y,z)||b[k(x,y-1,z)]!=AIR)continue;byte support=b[k(x,y+1,z)];if(support!=POST&&support!=FLOOR&&support!=MASONRY)continue;int i=k(x,y,z);b[i]=LANTERN;if(anchorOK(mesh())){lanterns.add(new Position(x,y,z));count++;}else b[i]=AIR;}}
}
void defensive(){var l=m.spatial().composition().circulation().layout();BitSet walls=m.wallBand(),ts=m.towerBand();for(int i=walls.nextSetBit(0);i>=0;i=walls.nextSetBit(i+1)){int x=i%n,z=i/n;if(owner[i]!=0||ts.get(i))continue;boolean exterior=false;for(var d:HoldSpatialPlan.DIR)if(in(x+d[0],z+d[1])&&!contains(l.perimeter(),x+d[0],z+d[1])&&!walls.get((z+d[1])*n+x+d[0]))exterior=true;if(!exterior)continue;for(int y:new int[]{1,rise-1})if(!preserve.get(k(x,y,z))&&b[k(x,y,z)]==MASONRY){b[k(x,y,z)]=TRIM;wallDetails++;}}
for(int t=0;t<l.towers().size();t++){var c=l.towers().get(t);boolean changed=false;for(int z=c.z()-4;z<=c.z()+4;z++)for(int x=c.x()-4;x<=c.x()+4;x++)if(in(x,z)&&ts.get(z*n+x)&&owner[z*n+x]==0){for(int y:new int[]{1,rise-1,rise+1}){int i=k(x,y,z);if(!preserve.get(i)&&b[i]==MASONRY&&(Math.abs(x-c.x())>=3||Math.abs(z-c.z())>=3)){b[i]=y==rise+1?TRIM:y==1?TRIM:DECK;changed=true;}}}if(changed)towerDetails++;}
for(int t=0;t<l.towers().size();t++)towerCanopy(t,l.towers().get(t));
}
void towerCanopy(int id,Point center){for(int size:new int[]{7,5})for(int oz=-2;oz<=2;oz++)for(int ox=-2;ox<=2;ox++){Box q=new Box(center.x()+ox-size/2,center.z()+oz-size/2,size,size);if(!q.contains(center.x(),center.z())||q.x()<0||q.z()<0||q.endX()>n||q.endZ()>n)continue;int e=rise+5,top=e+size/2;if(top>=h)continue;boolean ok=true;List<Position> posts=new ArrayList<>(),roof=new ArrayList<>();for(int z=q.z();z<q.endZ();z++)for(int x=q.x();x<q.endX();x++){if(owner[z*n+x]!=0||!m.towerBand().get(z*n+x)||b[k(x,rise,z)]==AIR)ok=false;for(int y=e-1;y<=top;y++)if(b[k(x,y,z)]!=AIR||preserve.get(k(x,y,z)))ok=false;if((x==q.x()||x==q.endX()-1)&&(z==q.z()||z==q.endZ()-1))for(int y=rise+1;y<e;y++){if(preserve.get(k(x,y,z))||b[k(x,y,z)]!=AIR&&b[k(x,y,z)]!=MASONRY&&b[k(x,y,z)]!=TRIM)ok=false;posts.add(new Position(x,y,z));}}if(!ok)continue;byte[] prior=b.clone();for(var a:posts)b[k(a.x(),a.y(),a.z())]=finishStyle()?MASONRY:POST;boolean alongX=(id&1)==0;for(int z=q.z();z<q.endZ();z++)for(int x=q.x();x<q.endX();x++){int a=alongX?z-q.z():x-q.x(),c=size-1-a,y=e+Math.min(a,c);b[k(x,y-1,z)]=FLOOR;b[k(x,y,z)]=tile(a==c?FLOOR:alongX?roofStair(0,a<c?1:-1):roofStair(a<c?1:-1,0));roof.add(new Position(x,y,z));if(x==q.x()||z==q.z()||x==q.endX()-1||z==q.endZ()-1)b[k(x,e-1,z)]=finishStyle()&&(x==q.x()||x==q.endX()-1)&&(z==q.z()||z==q.endZ()-1)?MASONRY:POST;for(int t=e;t<y-1;t++)if(x==q.x()||x==q.endX()-1||z==q.z()||z==q.endZ()-1)b[k(x,t,z)]=FLOOR;}if(finishStyle())watchPanels(q);if(anchorOK(mesh())&&(!finishStyle()||watchPoint(q)!=null)){canopies.add(new Canopy(id,q,rise,e,top,List.copyOf(posts),List.copyOf(roof)));for(var a:posts)mark(a.x(),a.y(),a.z());return;}System.arraycopy(prior,0,b,0,b.length);}}
Position watchPoint(Box q){var seen=HoldConstructionQuality.reachable(mesh());var mid=q.center();Position best=null;int dist=999;
for(int z=q.z()+1;z<q.endZ()-1;z++)for(int x=q.x()+1;x<q.endX()-1;x++)if(seen.get(k(x,rise,z))){int d=Math.abs(x-mid.x())+Math.abs(z-mid.z());if(d<dist){dist=d;best=new Position(x,rise,z);}}return best;
}
void watchPanels(Box q){var l=m.spatial().composition().circulation().layout();int sides=0;
record Face(int dx,int dz,List<Point> cells,int outward){}List<Face> faces=new ArrayList<>();
for(var d:HoldSpatialPlan.DIR){List<Point> cells=new ArrayList<>();int score=0;
for(int z=q.z();z<q.endZ();z++)for(int x=q.x();x<q.endX();x++)if(d[0]<0?x==q.x():d[0]>0?x==q.endX()-1:d[1]<0?z==q.z():z==q.endZ()-1){cells.add(new Point(x,z));if(!contains(l.perimeter(),x+3*d[0],z+3*d[1]))score++;}
if(score>0)faces.add(new Face(d[0],d[1],cells,score));
}
faces.sort(Comparator.comparingInt(Face::outward).reversed());
for(var face:faces){if(sides>=2)break;boolean good=true;
for(int j=1;j<face.cells().size()-1;j++){var t=face.cells().get(j);if(HoldConstructionQuality.pass(b[k(t.x(),rise,t.z())]))good=false;
for(int y=rise+1;y<=rise+3;y++)if(preserve.get(k(t.x(),y,t.z()))||b[k(t.x(),y,t.z())]!=AIR&&b[k(t.x(),y,t.z())]!=MASONRY&&b[k(t.x(),y,t.z())]!=TRIM)good=false;}
if(!good)continue;byte[] old=b.clone();
for(int j=1;j<face.cells().size()-1;j++){var t=face.cells().get(j);for(int y=rise+1;y<=rise+3;y++)b[k(t.x(),y,t.z())]=y==rise+2&&j%3==1?GLASS:MASONRY;}
if(anchorOK(mesh())&&watchPoint(q)!=null)sides++;else System.arraycopy(old,0,b,0,b.length);
}
}
void courts(){var c=m.spatial().composition();for(var court:c.courts()){Box q=court.bounds();if(q.w()<5||q.d()<5)continue;boolean changed=false;for(int z=q.z();z<q.endZ();z++)for(int x=q.x();x<q.endX();x++)if(in(x,z)&&owner[z*n+x]==0&&!safe.get(z*n+x)&&!preserve.get(k(x,0,z))&&b[k(x,0,z)]!=AIR&&!m.wallBand().get(z*n+x)&&!m.towerBand().get(z*n+x)){boolean boundary=x==q.x()||x==q.endX()-1||z==q.z()||z==q.endZ()-1;byte v=boundary?TRIM:switch(court.role()){case DRILL,STABLE_YARD->YARD;case GARDEN,LANDSCAPE->GROUND;default->ROAD;};if(b[k(x,0,z)]!=v){b[k(x,0,z)]=v;changed=true;}}if(changed)courtDetails++;}
for(int[] dims:new int[][]{{15,11},{11,9},{9,7}}){boolean done=false;for(int z=3;z<n-dims[1]-3&&!done;z++)for(int x=3;x<n-dims[0]-3&&!done;x++){Box q=new Box(x,z,dims[0],dims[1]);boolean ok=true;for(int zz=z;zz<q.endZ()&&ok;zz++)for(int xx=x;xx<q.endX();xx++)if(owner[zz*n+xx]!=0||galleryReserved(xx,zz)||safe.get(zz*n+xx)||preserve.get(k(xx,0,zz))||b[k(xx,0,zz)]!=GROUND||b[k(xx,1,zz)]!=AIR||m.wallBand().get(zz*n+xx)||m.towerBand().get(zz*n+xx)){ok=false;break;}if(!ok)continue;boolean near=false;for(int zz=z-3;zz<q.endZ()+3&&!near;zz++)for(int xx=x-3;xx<q.endX()+3;xx++)if(in(xx,zz)&&safe.get(zz*n+xx)){near=true;break;}if(!near)continue;for(int zz=z;zz<q.endZ();zz++)for(int xx=x;xx<q.endX();xx++){boolean edge=xx==x||xx==q.endX()-1||zz==z||zz==q.endZ()-1;put(xx,0,zz,edge?TRIM:YARD);safe.set(zz*n+xx);}courtDetails++;done=true;}if(done)break;}
for(var court:c.courts()){Box q=court.bounds();for(var a:candidates(q))for(var d:HoldSpatialPlan.DIR){int x=a.x(),z=a.z(),ax=x+d[0],az=z+d[1];if(!in(ax,az)||owner[z*n+x]!=0||galleryReserved(x,z)||safe.get(z*n+x)||preserve.get(k(x,1,z))||b[k(x,1,z)]!=AIR||b[k(x,0,z)]==AIR||!stand(mesh(),k(ax,0,az)))continue;int i=k(x,1,z);b[i]=WATER_CAULDRON;var probe=new Probe("court-water",new Position(ax,0,az),new Position(x,1,z),WATER_CAULDRON);probes.add(probe);if(anchorOK(mesh())){for(int zz=z-1;zz<=z+1;zz++)for(int xx=x-1;xx<=x+1;xx++)if(in(xx,zz)&&owner[zz*n+xx]==0&&!safe.get(zz*n+xx)&&!preserve.get(k(xx,0,zz))&&b[k(xx,0,zz)]!=AIR)put(xx,0,zz,TRIM);courtDetails++;return;}probes.removeLast();b[i]=AIR;}}
}
void reserveGalleryLanding(HoldCompositionV2.Mass mass){
var a=m.spatial().composition().circulation().layout().authored();if(a==null||a.gallery()==null)return;
var g=a.gallery();Box box=mass.original();if(!box.equals(g.a())&&!box.equals(g.b()))return;
for(int z=box.z();z<box.endZ();z++)for(int x=box.x();x<box.endX();x++)if(g.landing(box,x,z)){
if(b[k(x,rise,z)]==AIR)fail("gallery landing floor absent");
for(int y=rise+1;y<=rise+2;y++){if(preserve.get(k(x,y,z))&&b[k(x,y,z)]!=AIR)fail("gallery landing reservation obstructed");b[k(x,y,z)]=AIR;mark(x,y,z);}
}
}
void gallery(){
var a=m.spatial().composition().circulation().layout().authored();if(a==null||a.gallery()==null)return;
var g=a.gallery();Box q=g.span();int dx=Integer.signum(g.to().x()-g.from().x()),dz=Integer.signum(g.to().z()-g.from().z());
int length=Math.abs(g.to().x()-g.from().x())+Math.abs(g.to().z()-g.from().z())-1;
for(Point point:List.of(g.from(),g.to())){
int inward=point.equals(g.from())?-1:1;int x=point.x(),z=point.z();
if(!stand(mesh(),k(x+inward*dx,rise,z+inward*dz))||b[k(x,rise,z)]==AIR)fail("gallery landing blocked");
for(int y=rise+1;y<=rise+3;y++)if(preserve.get(k(x,y,z))||HoldConstructionQuality.door(b[k(x,y,z)])||b[k(x,y,z)]>=BARREL&&b[k(x,y,z)]<=FLETCHING)fail("gallery endpoint protected");
for(int y=rise+1;y<=rise+2;y++)b[k(x,y,z)]=HoldConstructionQuality.token(dx*inward,dz*inward,y==rise+2,false);
if(b[k(x,rise+3,z)]==AIR)b[k(x,rise+3,z)]=MASONRY;
doors.add(new HoldConstructionQuality.Door(x,rise,z,dx*inward,dz*inward,1,"COMPOUND_GALLERY"));
}
for(int j=1;j<=length;j++)for(int side=-2;side<=2;side++){
int x=g.from().x()+j*dx-side*dz,z=g.from().z()+j*dz+side*dx;
if(owner[z*n+x]!=0||m.wallBand().get(z*n+x)||m.towerBand().get(z*n+x))fail("gallery reservation occupied");
boolean pier=g.piers().contains(new Point(x,z));if(pier&&safe.get(z*n+x))fail("gallery pier crosses road");
if(b[k(x,0,z)]==AIR)fail("gallery foundation absent");
for(int y=1;y<rise;y++)if(pier){if((b[k(x,y,z)]!=AIR&&b[k(x,y,z)]!=TRIM&&b[k(x,y,z)]!=MASONRY&&b[k(x,y,z)]!=POST&&b[k(x,y,z)]!=FLOOR)||preserve.get(k(x,y,z)))fail("gallery pier collision "+x+","+y+","+z+" kind="+b[k(x,y,z)]);b[k(x,y,z)]=MASONRY;}
for(int y=rise;y<=rise+6;y++){
int i=k(x,y,z);if(preserve.get(i))fail("gallery reserved block collision");
byte old=b[i];if(old!=AIR&&old!=FLOOR&&old!=POST&&old!=TRIM&&old!=MASONRY&&old!=GLASS&&old!=ROOF&&!(old>=NORTH&&old<=WEST)&&!(old>=44&&old<=51))fail("gallery fixture collision");
int roof=rise+4+(2-Math.abs(side));
byte v=AIR;
if(y==rise)v=side==0?DECK:FLOOR;
if(Math.abs(side)==2&&y>rise&&y<roof)v=y==rise+1?MASONRY:(j%4==1||j==length?POST:GLASS);
if(y==roof-1)v=FLOOR;
if(y==roof)v=tile(side==0?FLOOR:roofStair(side<0?-dz:dz,side<0?dx:-dx));
b[i]=v;
}
}
Mesh out=mesh();if(!anchorOK(out))fail("gallery displaced existing route");
Position from=new Position(g.from().x()-dx,rise,g.from().z()-dz),to=new Position(g.to().x()+dx,rise,g.to().z()+dz);
List<Position> direct=new ArrayList<>();for(int j=-1;j<=length+2;j++){
Position v=new Position(g.from().x()+j*dx,rise,g.from().z()+j*dz);if(!stand(out,k(v.x(),v.y(),v.z())))fail("gallery passage blocked");direct.add(v);
}
if(!direct.getFirst().equals(from)||!direct.getLast().equals(to))fail("gallery endpoints");
var seen=HoldConstructionQuality.reachable(out);for(var v:direct)if(!seen.get(k(v.x(),v.y(),v.z())))fail("gallery inaccessible");
for(int j=1;j<=length;j++){int x=g.from().x()+j*dx,z=g.from().z()+j*dz;if(!seen.get(k(x,0,z)))fail("gallery undercroft inaccessible "+x+","+z+" kind="+b[k(x,1,z)]+"/"+b[k(x,2,z)]);}
var center=m.spatial().composition().circulation().layout().courtyard().center();Position root=new Position(center.x(),0,center.z());
routes.add(new Route("gallery-approach",path(out,root,from,false)));routes.add(new Route("compound-gallery",List.copyOf(direct)));routes.add(new Route("gallery-return",path(out,to,root,false)));
}
void sharedRoom(HoldCompositionV2.Mass mass){
var a=m.spatial().composition().circulation().layout().authored();if(a==null||a.shared()==null||!mass.original().equals(a.shared().parent()))return;
var s=a.shared();var q=s.room();int depth=s.dx()!=0?q.w():q.d();
for(int u=-3;u<=3;u++){
var t=s.point(u,0);if(owner[t.z()*n+t.x()]!=mass.id())fail("shared wall ownership");
for(int y=1;y<=7;y++){
byte old=b[k(t.x(),y,t.z())];if(preserve.get(k(t.x(),y,t.z()))&&old!=MASONRY&&old!=TRIM&&old!=FLOOR)fail("shared wall protected");
if(HoldConstructionQuality.door(old))fail("shared wall existing door");
if(!preserve.get(k(t.x(),y,t.z())))b[k(t.x(),y,t.z())]=MASONRY;
}
}
for(int z=s.parent().z();z<s.parent().endZ();z++)for(int x=s.parent().x();x<s.parent().endX();x++)if(s.landing(x,z)){
for(int y=1;y<=2;y++){if(preserve.get(k(x,y,z))&&b[k(x,y,z)]!=AIR)fail("shared room landing obstructed "+x+","+y+","+z+" kind="+b[k(x,y,z)]);b[k(x,y,z)]=AIR;mark(x,y,z);}
}
for(int v=1;v<=depth;v++)for(int u=-3;u<=3;u++){
var t=s.point(u,v);int x=t.x(),z=t.z(),i=z*n+x,top=8-(v+1)/2;
if(owner[i]!=0||safe.get(i)||m.wallBand().get(i)||m.towerBand().get(i)||b[k(x,0,z)]==AIR)fail("shared room footprint occupied");
b[k(x,0,z)]=FLOOR;
for(int y=1;y<=top;y++){
if(preserve.get(k(x,y,z)))fail("shared room reservation protected "+x+","+y+","+z+" kind="+b[k(x,y,z)]);
boolean edge=Math.abs(u)==3||v==depth;byte value=AIR;
if(edge&&y<top)value=y==2&&v==depth&&Math.abs(u)==1?GLASS:y==4?TRIM:MASONRY;
if(y==top-1)value=FLOOR;
if(y==top)value=tile(v%2==1?roofStair(-s.dx(),-s.dz()):FLOOR);
b[k(x,y,z)]=value;
}
}
var d=s.door();for(int y=1;y<=2;y++){if(preserve.get(k(d.x(),y,d.z())))fail("shared door protected");b[k(d.x(),y,d.z())]=HoldConstructionQuality.token(s.dx(),s.dz(),y==2,false);}
doors.add(new HoldConstructionQuality.Door(d.x(),0,d.z(),s.dx(),s.dz(),1,"SHARED_ROOM"));
for(int u:new int[]{-2,2}){var fixture=s.point(u,depth-1);var access=s.point(u,depth-2);byte kind=u<0?BARREL:CRAFT;
if(b[k(fixture.x(),1,fixture.z())]!=AIR||!stand(mesh(),k(access.x(),0,access.z())))fail("shared supply room fixture");
b[k(fixture.x(),1,fixture.z())]=kind;probes.add(new Probe(u<0?"shared-wing-storage":"shared-wing-workbench",new Position(access.x(),0,access.z()),new Position(fixture.x(),1,fixture.z()),kind));
}
if(!anchorOK(mesh()))fail("shared room not accessible");
}
void bailey(){
var layout=m.spatial().composition().circulation().layout();var a=layout.authored();if(a==null||a.bailey()==null)return;var ward=a.bailey();Box q=ward.wall();
int dx=ward.alongX()?0:1,dz=ward.alongX()?1:0;
for(int z=q.z();z<q.endZ();z++)for(int x=q.x();x<q.endX();x++){
int i=z*n+x;if(m.wallBand().get(i)||m.towerBand().get(i))continue;
if(owner[i]!=0||b[k(x,0,z)]==AIR)fail("bailey footprint occupied");
boolean opening=ward.opening(x,z),center=ward.across(x,z)==ward.across(ward.gate().x(),ward.gate().z());
if(!opening&&safe.get(i))fail("bailey crosses reserved road");
for(int y=1;y<=rise;y++){
byte v=opening&&y<=3?AIR:y==rise?DECK:MASONRY;
if(opening&&center&&y<=3)v=y==3?MASONRY:HoldConstructionQuality.token(dx,dz,y==2,false);
if(preserve.get(k(x,y,z))&&b[k(x,y,z)]!=v)fail("bailey overwrites protected block");
b[k(x,y,z)]=v;
}
if(opening&&center)doors.add(new HoldConstructionQuality.Door(x,0,z,dx,dz,1,"BAILEY_GATE"));
if(Math.abs(ward.across(x,z)-ward.across(ward.gate().x(),ward.gate().z()))==ward.halfWidth()){b[k(x,rise+1,z)]=TRIM;if(Math.floorMod(ward.along(x,z),4)<2)b[k(x,rise+2,z)]=MASONRY;}
else for(int y=rise+1;y<=rise+2;y++){
if(preserve.get(k(x,y,z))&&b[k(x,y,z)]!=AIR)fail("bailey wallwalk protected");b[k(x,y,z)]=AIR;
}
}
for(int u=-5;u<=5;u++)for(int v=-3;v<=3;v++){
var t=ward.point(u,v);int x=t.x(),z=t.z(),i=z*n+x;
if(owner[i]!=0||m.wallBand().get(i)||m.towerBand().get(i)||b[k(x,0,z)]==AIR)fail("inner gatehouse footprint occupied");
if(Math.abs(u)>2&&safe.get(i))fail("inner gatehouse crosses road");
int top=rise+5+3-Math.abs(v);
for(int y=1;y<=top;y++){
byte value=AIR;if(y<=rise){
if(Math.abs(u)>2)value=y==1||y==rise-1?TRIM:MASONRY;
else if(y>=4)value=MASONRY;
if(Math.abs(u)<=2&&v==0&&y<=3)value=y==3?MASONRY:HoldConstructionQuality.token(dx,dz,y==2,false);
if(y==rise)value=DECK;
}else{
if(Math.abs(v)==3||Math.abs(u)==5&&Math.abs(v)>=2)value=y==rise+2&&Math.abs(u)<4?GLASS:MASONRY;
if(Math.abs(u)==5&&Math.abs(v)<=1&&y>=rise+3)value=MASONRY;
if(y==top-1)value=FLOOR;
if(y==top)value=tile(v==0?FLOOR:roofStair(v<0?dx:-dx,v<0?dz:-dz));
}
if(preserve.get(k(x,y,z))&&b[k(x,y,z)]!=value)fail("inner gatehouse protected cell");b[k(x,y,z)]=value;
}
}
var out=mesh();if(!anchorOK(out))fail("bailey blocks existing route");
var seen=HoldConstructionQuality.reachable(out);var g=ward.gate();if(!seen.get(k(g.x(),rise,g.z())))fail("inner wallwalk not reachable");
}
void cottageEaves(Cottage c,List<Cottage> all){
for(int side:new int[]{-1,1}){
boolean good=true;int top=c.roof(side*2,0);
for(int v=0;v<c.depth();v++){
var edge=c.point(side*2,v);var t=c.point(side*3,v);int x=t.x(),z=t.z();
if(!in(x,z)||galleryReserved(x,z)||owner[z*n+x]!=0||safe.get(z*n+x)||nearDefense(m,x,z)||b[k(x,0,z)]==AIR||c.partyWall(all,edge.x(),edge.z())){good=false;break;}
if(b[k(edge.x(),top-1,edge.z())]==AIR||b[k(edge.x(),top,edge.z())]==AIR){good=false;break;}
for(int y=1;y<h;y++)if(preserve.get(k(x,y,z))||b[k(x,y,z)]!=AIR){good=false;break;}
}
if(!good)continue;byte[] old=b.clone();
for(int v=0;v<c.depth();v++){var t=c.point(side*3,v);b[k(t.x(),top-1,t.z())]=POST;b[k(t.x(),top,t.z())]=tile(roofStair(side<0?-c.dz():c.dz(),side<0?c.dx():-c.dx()));}
if(!anchorOK(mesh()))System.arraycopy(old,0,b,0,b.length);
}
}
void cottages(){
var a=m.spatial().composition().circulation().layout().authored();if(a==null)return;int index=0;
for(var cottage:a.cottages()){
String name="cottage-"+(++index)+"-"+cottage.use().name().toLowerCase(Locale.ROOT);var q=cottage.bounds();var entry=cottage.approach();
for(int v=0;v<cottage.depth();v++)for(int u=-2;u<=2;u++){
var t=cottage.point(u,v);int x=t.x(),z=t.z(),top=cottage.roof(u,v);int i=z*n+x;
boolean shared=cottage.partyWall(a.cottages(),x,z);
if(shared&&b[k(x,1,z)]==MASONRY){for(int y=1;y<top;y++)if(b[k(x,y,z)]!=MASONRY)fail("terrace party wall interrupted");continue;}
if(owner[i]!=0||safe.get(i)||m.wallBand().get(i)||m.towerBand().get(i)||b[k(x,0,z)]==AIR)fail("cottage lot collision");
for(int y=1;y<=top;y++)if(preserve.get(k(x,y,z))||b[k(x,y,z)]!=AIR)fail("cottage volume occupied "+x+","+y+","+z+" kind="+b[k(x,y,z)]);
b[k(x,0,z)]=Math.abs(u)==2||v==0||v==cottage.depth()-1?FOUNDATION:FLOOR;
for(int y=1;y<=top;y++){
boolean edge=Math.abs(u)==2||v==0||v==cottage.depth()-1;byte value=AIR;
if(edge&&y<top){value=y==1?MASONRY:y==2&&(v==2||v==cottage.depth()-1&&u!=0)?GLASS:y==3||v==0||v==cottage.depth()-1?POST:FLOOR;
if(finishStyle()){
boolean corner=Math.abs(u)==2&&(v==0||v==cottage.depth()-1),post=corner||Math.abs(u)==2&&v%3==0||u==0&&(v==0||v==cottage.depth()-1);
value=y==1?MASONRY:y==2&&(Math.abs(u)==1&&(v==0||v==cottage.depth()-1)||Math.abs(u)==2&&v==2)?GLASS:y==3||post?POST:PLASTER;
}}
if(y==top-1)value=FLOOR;
if(y==top)value=u==0||cottage.use()==CottageUse.STABLE||cottage.roof(u,v)==cottage.roof(u>0?u-1:u+1,v)?FLOOR:roofStair(u<0?-cottage.dz():cottage.dz(),u<0?cottage.dx():-cottage.dx());
if(y==top)value=tile(value);if(shared)value=y<top?MASONRY:tile(FLOOR);
b[k(x,y,z)]=value;
}
}
var door=cottage.door();for(int y=1;y<=2;y++)b[k(door.x(),y,door.z())]=HoldConstructionQuality.token(cottage.dx(),cottage.dz(),y==2,false);
doors.add(new HoldConstructionQuality.Door(door.x(),0,door.z(),cottage.dx(),cottage.dz(),1,"COTTAGE_ENTRY"));
var fixture=cottage.point(-1,3);var access=cottage.point(0,3);byte kind=switch(cottage.use()){case WORKSHOP->SMITHING;case BAKERY->SMOKER;case STABLE->HAY;default->BARREL;};
b[k(fixture.x(),1,fixture.z())]=kind;probes.add(new Probe(name+"-primary",new Position(access.x(),0,access.z()),new Position(fixture.x(),1,fixture.z()),kind));
if(cottage.use()==CottageUse.HOUSE){
var foot=cottage.point(1,4);var head=cottage.point(1,5);var reach=cottage.point(0,4);byte ft=(byte)(BED_FIRST+2*(cottage.dx()==1?1:cottage.dx()==-1?3:cottage.dz()==1?2:0)),hd=(byte)(ft+1);
b[k(foot.x(),1,foot.z())]=ft;b[k(head.x(),1,head.z())]=hd;beds.add(new Bed(new Position(foot.x(),1,foot.z()),new Position(head.x(),1,head.z()),new Position(reach.x(),0,reach.z()),ft,hd));
}else{int v=Math.min(4,cottage.depth()-2);var f=cottage.point(1,v);var ap=cottage.point(0,v);byte token=switch(cottage.use()){case WORKSHOP->BLAST;case BAKERY->FURNACE;case STABLE->WATER_CAULDRON;default->BARREL;};b[k(f.x(),1,f.z())]=token;probes.add(new Probe(name+"-secondary",new Position(ap.x(),0,ap.z()),new Position(f.x(),1,f.z()),token));}
if(finishStyle())cottageEaves(cottage,a.cottages());
if(!stand(mesh(),k(entry.x(),0,entry.z()))||!anchorOK(mesh()))fail("cottage access "+name);
}
}
void districtYards(){
var c=m.spatial().composition();if(c.circulation().layout().authored()==null)return;
for(var court:c.courts()){
boolean trade=court.role()==HoldCompositionV2.Yard.SERVICE,drill=court.role()==HoldCompositionV2.Yard.DRILL;
if(!trade&&!drill)continue;Box q=court.bounds();if(q.w()<5||q.d()<5)continue;
String name=trade?"market-court":"drill-court";if(probes.stream().anyMatch(v->v.id().startsWith(name)))continue;
var center=q.center();List<Point> candidates=new ArrayList<>();var seen=HoldConstructionQuality.reachable(mesh());
for(int z=q.z();z<q.endZ();z++)for(int x=q.x();x<q.endX();x++){
if(x!=q.x()&&x!=q.endX()-1&&z!=q.z()&&z!=q.endZ()-1)continue;
if(owner[z*n+x]!=0||safe.get(z*n+x)||galleryReserved(x,z)||preserve.get(k(x,1,z))||b[k(x,1,z)]!=AIR||b[k(x,2,z)]!=AIR||b[k(x,0,z)]==AIR||m.wallBand().get(z*n+x)||m.towerBand().get(z*n+x))continue;
var here=new Position(x,0,z);if(probes.stream().anyMatch(v->v.support().equals(here))||beds.stream().anyMatch(v->v.access().equals(here)))continue;
candidates.add(new Point(x,z));
}
boolean done=false;
for(Point first:candidates){for(Point second:candidates){if(Math.abs(first.x()-second.x())+Math.abs(first.z()-second.z())<3)continue;
Point[] loc={first,second};byte[] kinds=trade?new byte[]{BARREL,CRAFT}:new byte[]{FLETCHING,HAY};int start=probes.size();boolean good=true;
for(int j=0;j<2;j++){Point t=loc[j];Point ap=null;for(var d:HoldSpatialPlan.DIR){int x=t.x()+d[0],z=t.z()+d[1];if(!in(x,z)||!q.contains(x,z)||x==loc[1-j].x()&&z==loc[1-j].z()||!seen.get(k(x,0,z)))continue;ap=new Point(x,z);break;}if(ap==null){good=false;break;}
b[k(t.x(),1,t.z())]=kinds[j];probes.add(new Probe(name+"-"+j,new Position(ap.x(),0,ap.z()),new Position(t.x(),1,t.z()),kinds[j]));}
if(good&&anchorOK(mesh())&&stand(mesh(),k(center.x(),0,center.z()))){courtDetails++;done=true;break;}
for(int j=0;j<2;j++)b[k(loc[j].x(),1,loc[j].z())]=AIR;while(probes.size()>start)probes.removeLast();
}if(done)break;}
}
}
void civicShelter(){
var c=m.spatial().composition();var l=c.circulation().layout();var type=archetype(l);if(type==Archetype.BALANCED)return;
var preferred=type==Archetype.GARRISON?HoldCompositionV2.Yard.DRILL:HoldCompositionV2.Yard.SERVICE;
var courts=new ArrayList<>(c.courts());courts.sort(Comparator.comparingInt(q->q.role()==preferred?0:1));
for(var court:courts){if(court.role()!=preferred&&court.role()!=HoldCompositionV2.Yard.SERVICE&&court.role()!=HoldCompositionV2.Yard.DRILL)continue;
var q=court.bounds();int[][] sizes=type==Archetype.GARRISON?new int[][]{{5,3},{3,3}}:type==Archetype.TRADE_TOWN?new int[][]{{3,5},{3,3}}:new int[][]{{3,3}};
for(int[] dims:sizes)for(int z=q.z();z+dims[1]<=q.endZ();z++)for(int x=q.x();x+dims[0]<=q.endX();x++){
Box site=new Box(x,z,dims[0],dims[1]);Point mid=site.center();if(site.contains(l.courtyard().center().x(),l.courtyard().center().z()))continue;
if(type==Archetype.INNER_WARD){var ward=l.authored().bailey();if((ward.across(mid.x(),mid.z())-ward.across(ward.gate().x(),ward.gate().z()))*ward.keepSide()<5)continue;}
boolean good=true;for(int zz=z;zz<site.endZ();zz++)for(int xx=x;xx<site.endX();xx++){
int i=zz*n+xx;if(owner[i]!=0||galleryReserved(xx,zz)||m.wallBand().get(i)||m.towerBand().get(i)||b[k(xx,0,zz)]==AIR)good=false;
boolean pier=(xx==x||xx==site.endX()-1)&&(zz==z||zz==site.endZ()-1),fixture=xx==mid.x()&&zz==mid.z();
if((pier||fixture)&&safe.get(i))good=false;
for(int y=1;y<=5;y++)if(preserve.get(k(xx,y,zz))||b[k(xx,y,zz)]!=AIR)good=false;
}if(!good)continue;
for(var d:HoldSpatialPlan.DIR){var access=new Position(mid.x()+d[0],0,mid.z()+d[1]);if(!site.contains(access.x(),access.z())||!stand(mesh(),k(access.x(),0,access.z())))continue;
byte[] before=b.clone();byte pillar=(type==Archetype.GARRISON||type==Archetype.INNER_WARD)?MASONRY:POST;
for(int zz=z;zz<site.endZ();zz++)for(int xx=x;xx<site.endX();xx++){
boolean pier=(xx==x||xx==site.endX()-1)&&(zz==z||zz==site.endZ()-1);
if(pier)for(int y=1;y<=3;y++)b[k(xx,y,zz)]=pillar;
b[k(xx,4,zz)]=(type==Archetype.GARRISON||type==Archetype.INNER_WARD)?TRIM:FLOOR;
if(type==Archetype.ROYAL_RESIDENCE&&xx==mid.x()&&zz==mid.z())b[k(xx,5,zz)]=TRIM;
if(type==Archetype.TRADE_TOWN&&zz==site.endZ()-1)b[k(xx,5,zz)]=FLOOR;
}
byte fixture=switch(type){case GARRISON->FLETCHING;case ROYAL_RESIDENCE->WATER_CAULDRON;case TRADE_TOWN->BARREL;case INNER_WARD->CRAFT;default->throw new IllegalStateException();};
b[k(mid.x(),1,mid.z())]=fixture;probes.add(new Probe("civic-"+type.name()+"-"+site.w()+"-"+site.d(),access,new Position(mid.x(),1,mid.z()),fixture));
if(anchorOK(mesh())&&stand(mesh(),k(q.center().x(),0,q.center().z()))){courtDetails++;return;}
probes.removeLast();System.arraycopy(before,0,b,0,b.length);
}
}
}
}
void additionalRoutes(Mesh out){
var layout=m.spatial().composition().circulation().layout();var a=layout.authored();if(a==null)return;var c=layout.courtyard().center();var root=new Position(c.x(),0,c.z());
if(finishStyle())for(var canopy:canopies){var at=watchPoint(canopy.footprint());if(at==null)fail("watch shelter inaccessible");routes.add(new Route("watch-shelter-"+canopy.tower(),path(out,root,at,false)));routes.add(new Route("watch-shelter-return-"+canopy.tower(),path(out,at,root,false)));}
if(a.shared()!=null){var s=a.shared();int depth=s.dx()!=0?s.room().w():s.room().d();var p0=s.point(0,-1);var p1=s.point(0,depth-1);var start=new Position(p0.x(),0,p0.z());var end=new Position(p1.x(),0,p1.z());
routes.add(new Route("shared-wing-approach",path(out,root,start,false)));routes.add(new Route("shared-wall-wing",path(out,start,end,true)));routes.add(new Route("shared-wing-return",path(out,end,root,false)));}
if(a.bailey()!=null){var ward=a.bailey();var p0=ward.point(0,-5*ward.keepSide());var p1=ward.point(0,5*ward.keepSide());var start=new Position(p0.x(),0,p0.z());var end=new Position(p1.x(),0,p1.z());var gate=ward.gate();var deck=new Position(gate.x(),rise,gate.z());
routes.add(new Route("bailey-approach",path(out,root,start,false)));routes.add(new Route("inner-bailey-gate",path(out,start,end,true)));routes.add(new Route("inner-wallwalk-access",path(out,end,deck,false)));routes.add(new Route("bailey-return",path(out,deck,root,false)));}
}
void keepTurrets(){
var l=m.spatial().composition().circulation().layout();if(l.authored()==null)return;
var keep=m.spatial().composition().masses().stream().filter(q->q.role()==HoldCompositionV2.Room.KEEP).findFirst().orElseThrow();Box core=keep.original();int deck=3*rise;
for(int[] corner:new int[][]{{1,1},{-1,-1},{1,-1},{-1,1}}){
int sx=corner[0],sz=corner[1],x=sx==1?core.x():core.endX()-1,z=sz==1?core.z():core.endZ()-1;
if(probes.stream().filter(q->q.id().startsWith("turret-")).count()>=2)break;
boolean good=true;
for(int u=0;u<=4;u++)for(int v=0;v<=4;v++){
int xx=x+sx*u,zz=z+sz*v;
if(b[k(xx,deck,zz)]==AIR)good=false;
for(int y=deck+1;y<=deck+6;y++)if(preserve.get(k(xx,y,zz))||b[k(xx,y,zz)]!=AIR&&b[k(xx,y,zz)]!=TRIM&&b[k(xx,y,zz)]!=MASONRY)good=false;
}
int sides=0;
for(int side=0;side<2;side++){
boolean clear=true;
for(int t=0;t<=2;t++){
int xx=x+sx*(side==0?-1:t),zz=z+sz*(side==0?t:-1);
if(!in(xx,zz)||owner[zz*n+xx]!=0||safe.get(zz*n+xx)||galleryReserved(xx,zz)||m.wallBand().get(zz*n+xx)||m.towerBand().get(zz*n+xx)||b[k(xx,0,zz)]==AIR){clear=false;continue;}
for(int y=1;y<=deck+5;y++)if(preserve.get(k(xx,y,zz))||b[k(xx,y,zz)]!=AIR&&b[k(xx,y,zz)]!=MASONRY&&b[k(xx,y,zz)]!=TRIM)clear=false;
}
if(clear)sides|=1<<side;
}
if(!good||sides==0)continue;byte[] before=b.clone();
for(int side=0;side<2;side++)if((sides&(1<<side))!=0)for(int t=0;t<=2;t++){
int xx=x+sx*(side==0?-1:t),zz=z+sz*(side==0?t:-1);
for(int y=0;y<=deck+5;y++)b[k(xx,y,zz)]=y==deck+5||y==deck||y==rise||y==2*rise?TRIM:MASONRY;
}
for(int u=0;u<=4;u++)for(int v=0;v<=4;v++){
int xx=x+sx*u,zz=z+sz*v;boolean edge=u==0||u==4||v==0||v==4;
boolean entry=u==4&&v==2;
for(int y=deck+1;y<=deck+6;y++){
byte kind=AIR;
if(y<=deck+3&&edge&&!entry)kind=y==deck+2&&(u==0&&v==3||v==0&&u==3)?GLASS:MASONRY;
if(entry&&y==deck+3)kind=MASONRY;
if(y==deck+4)kind=MASONRY;
if(y==deck+5&&edge)kind=TRIM;
if(y==deck+6&&edge&&(u%2==0&&v%2==0))kind=MASONRY;
b[k(xx,y,zz)]=kind;
}
}
int fx=x+sx, fz=z+sz*2, ax=x+sx*2,az=fz; b[k(fx,deck+1,fz)]=BARREL;
var probe=new Probe("turret-"+x+"-"+z+"-"+(sx==1?"P":"N")+"-"+(sz==1?"P":"N")+"-"+sides,new Position(ax,deck,az),new Position(fx,deck+1,fz),BARREL);
probes.add(probe);
if(anchorOK(mesh())&&stand(mesh(),k(x+sx*5,deck,z+sz*2))){continue;}
probes.removeLast();System.arraycopy(before,0,b,0,b.length);
}
}
Result build(){for(var mass:m.spatial().composition().masses())if(mass.id()!=hall.mass()){int a=probes.size(),c=beds.size(),d=lanterns.size();byte[] prior=b.clone();shell(mass);secureTerrace(mass);reserveGalleryLanding(mass);sharedRoom(mass);if(mass.role()==HoldCompositionV2.Room.KEEP||mass.role()==HoldCompositionV2.Room.CHAMBERS)privateRoom(mass);furnish(mass);int changes=0;for(int i=0;i<b.length;i++)if(b[i]!=prior[i])changes++;var pr=profiles.getLast();buildings.add(new Building(mass.id(),mass.role().name(),mass.original(),mass.wings(),pr.eaveY(),pr.ridgeY(),changes,List.copyOf(probes.subList(a,probes.size())),List.copyOf(beds.subList(c,beds.size())),List.copyOf(lanterns.subList(d,lanterns.size()))));}
defensive();cottages();courts();bailey();districtYards();civicShelter();keepTurrets();gallery();Mesh out=mesh();additionalRoutes(out);if(!anchorOK(out))fail("final route lost");var r=new HoldConstructionQuality.Result(out,List.copyOf(doors),base.filledHoles(),base.stairFill(),base.groundedStairs(),base.omittedFixtures(),HoldConstructionQuality.reachable(out).cardinality(),base.checkedFacadeCells());var root=m.spatial().composition().circulation().layout().courtyard().center();Position cursor=new Position(root.x(),0,root.z());for(var q:probes){routes.add(new Route(q.id(),path(out,cursor,q.support(),false)));cursor=q.support();}for(var q:beds){routes.add(new Route("bed-"+q.foot().x()+"-"+q.foot().z(),path(out,cursor,q.access(),false)));cursor=q.access();}routes.add(new Route("return-court",path(out,cursor,new Position(root.x(),0,root.z()),false)));var delta=new LinkedHashMap<Integer,Byte>();for(int i=0;i<b.length;i++)if(b[i]!=m.blocks()[i])delta.put(i,b[i]);var result=new Result(r,List.copyOf(buildings),List.copyOf(probes),List.copyOf(beds),List.copyOf(lanterns),List.copyOf(routes),Map.copyOf(delta),wallDetails,towerDetails,courtDetails,List.copyOf(canopies),List.copyOf(privateRooms));check(r,result);return result;}
}
static void check(HoldConstructionQuality.Result r,Result d){Mesh m=r.mesh();for(var e:d.writes().entrySet())if(m.blocks()[e.getKey()]!=e.getValue())throw new IllegalStateException("authored cell mismatch "+e.getKey());var seen=HoldConstructionQuality.reachable(m);for(var q:d.probes()){var a=q.support();var f=q.fixture();if(!seen.get(m.at(a.x(),a.y(),a.z()))||m.get(f.x(),f.y(),f.z())!=q.expected())throw new IllegalStateException("fixture "+q.id());}for(var q:d.beds()){var a=q.access();var f=q.foot();var t=q.head();if(!seen.get(m.at(a.x(),a.y(),a.z()))||m.get(f.x(),f.y(),f.z())!=q.footKind()||m.get(t.x(),t.y(),t.z())!=q.headKind()||m.get(f.x(),f.y()-1,f.z())==AIR||m.get(t.x(),t.y()-1,t.z())==AIR)throw new IllegalStateException("bed pair");}for(var t:d.canopies()){for(var a:t.posts())if(m.get(a.x(),a.y(),a.z())!=(m.spatial().composition().circulation().layout().authored()!=null&&m.culture().region()==HoldCulturalArchitecture.Region.ARID?MASONRY:POST)||m.get(a.x(),a.y()-1,a.z())==AIR)throw new IllegalStateException("canopy post");for(var a:t.roof())if(m.get(a.x(),a.y(),a.z())==AIR||m.get(a.x(),a.y()-1,a.z())==AIR)throw new IllegalStateException("canopy roof");}for(var l:d.lanterns())if(m.get(l.x(),l.y(),l.z())!=LANTERN||m.get(l.x(),l.y()+1,l.z())==AIR)throw new IllegalStateException("lantern support");}
}
