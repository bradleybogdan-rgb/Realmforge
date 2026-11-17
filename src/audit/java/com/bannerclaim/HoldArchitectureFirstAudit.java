package com.bannerclaim;
import java.util.*;
import java.nio.file.*;
import static com.bannerclaim.HoldLayoutPlan.*;
public final class HoldArchitectureFirstAudit {
static void require(boolean condition,String detail){
if(!condition)throw new IllegalStateException(detail);
}
static BitSet mask(Box q,int n){
BitSet b=new BitSet(n*n);
for(int z=q.z();z<q.endZ();z++)for(int x=q.x();x<q.endX();x++){
require(x>=0&&z>=0&&x<n&&z<n,"reservation outside footprint");b.set(z*n+x);
}
return b;
}
static void auditReservations(Plan l,HoldCirculationPlan.Plan r,HoldCompositionV2.Plan c){
var a=l.authored();int n=l.size();
require(l.tier()==2&&l.culture().equals("woodland_ranger")&&l.plots().size()==5,"incomplete program");
require(l.gates().size()==1&&l.stairs().size()==2,"unsupported defense envelope");
require(a!=null&&a.hall().w()==19&&a.hall().d()==11,"wrong hall grammar");
var roads=r.main();roads.or(r.secondary());roads.or(r.gatePassages());roads.or(r.stairApproaches());
BitSet guard=mask(a.guard(),n);
require(!roads.intersects(guard),"guard envelope crossed by circulation");
require(!roads.intersects(mask(a.hall(),n)),"hall crossed by circulation");
if(a.annex()!=null)require(!roads.intersects(mask(a.annex(),n)),"annex crossed by circulation");
var hall=c.masses().stream().filter(m->m.role()==HoldCompositionV2.Room.GREAT_HALL).findFirst().orElseThrow();
require(hall.original().equals(a.hall())&&hall.floors()==2,"hall reservation lost");
require(hall.wings().equals(a.annex()==null?List.of():List.of(a.annex())),"annex reservation lost");
require(c.connections().stream().noneMatch(j->j.a()==hall.id()||j.b()==hall.id()),"unsupported hall interface");
require(c.connections().stream().anyMatch(HoldCompositionV2.Connection::wall),"no defensive wall connection");
require(c.courts().stream().anyMatch(q->q.bounds().equals(a.courtExtension())),"court extension lost");
int[] owner=c.owner();
if(a.gallery()!=null){var g=a.gallery();var span=mask(g.span(),n);for(int i=span.nextSetBit(0);i>=0;i=span.nextSetBit(i+1))require(owner[i]==0,"gallery footprint occupied before assembly");
for(Point pier:g.piers())require(!roads.get(pier.z()*n+pier.x()),"road crosses gallery bearing");
var aa=c.masses().stream().filter(q->q.original().equals(g.a())).findFirst().orElseThrow();var bb=c.masses().stream().filter(q->q.original().equals(g.b())).findFirst().orElseThrow();
require(aa.complex()==bb.complex()&&aa.floors()>=2&&bb.floors()>=2,"gallery complex membership lost");
require(r.anchors().stream().anyMatch(q->q.role()==HoldCirculationPlan.Role.GALLERY_FOOT&&g.span().contains(q.point().x(),q.point().z())),"no reserved undercroft access");
}
for(int i=guard.nextSetBit(0);i>=0;i=guard.nextSetBit(i+1))require(owner[i]==0,"guard already occupied");
BitSet court=mask(a.courtExtension(),n);
for(int i=court.nextSetBit(0);i>=0;i=court.nextSetBit(i+1))require(owner[i]==0,"court built over");
BitSet hallCells=mask(a.hall(),n);
if(a.annex()!=null)hallCells.or(mask(a.annex(),n));
for(int i=hallCells.nextSetBit(0);i>=0;i=hallCells.nextSetBit(i+1))require(owner[i]==hall.id(),"hall ownership interrupted");
}
static String defenseAudit(HoldConstructionQuality.Result quality){
var m=quality.mesh();var sp=m.spatial();var c=sp.composition();var l=c.circulation().layout();int n=m.width(),rise=sp.storey();
var band=(BitSet)m.wallBand().clone();band.or(m.towerBand());var outer=new BitSet(n*n);
for(int i=band.nextSetBit(0);i>=0;i=band.nextSetBit(i+1)){
int x=i%n,z=i/n;for(var d:HoldSpatialPlan.DIR){int xx=x+d[0],zz=z+d[1];
require(xx>=0&&zz>=0&&xx<n&&zz<n,"clipped defensive footprint");int j=zz*n+xx;
if(!band.get(j)&&HoldPhysicalPlan.Builder.exterior(l,xx,zz))outer.set(j);
}
}
int merlons=0,crenels=0,bearings=0;for(int i=outer.nextSetBit(0);i>=0;i=outer.nextSetBit(i+1)){
int x=i%n,z=i/n;for(int y=0;y<=rise+1;y++)require(m.get(x,y,z)!=HoldPhysicalPlan.AIR,"missing outward parapet "+x+","+y+","+z);
boolean expected=HoldPhysicalPlan.Builder.merlon(l,x,z);byte cap=m.get(x,rise+2,z);
boolean bearing=true;for(int y=rise+1;y<=rise+4;y++){byte v=m.get(x,y,z);if(v!=HoldPhysicalPlan.POST&&v!=HoldPhysicalPlan.MASONRY)bearing=false;}
if(bearing){bearings++;continue;} // structural canopy column replaces the crenel/merlon.
require(expected?cap==HoldPhysicalPlan.MASONRY:cap==HoldPhysicalPlan.AIR,"outer battlement rhythm "+x+","+z+" cap="+cap);
if(expected)merlons++;else crenels++;
}
require(merlons>0&&crenels>0,"no exterior battlement rhythm");
var keep=c.masses().stream().filter(q->q.role()==HoldCompositionV2.Room.KEEP).findFirst().orElseThrow();var core=keep.original();int roof=3*rise;
var seen=HoldConstructionQuality.reachable(m);int floors=0;for(var a:sp.anchors())if(a.role()==HoldSpatialPlan.Role.FLOOR&&a.id()==keep.id()){
var t=a.cell();require(seen.get(m.at(t.x(),t.y(),t.z())),"keep floor inaccessible");floors++;
}
require(floors==4,"keep must have three floors and a roof terrace");
int rim=0;for(int z=core.z();z<core.endZ();z++)for(int x=core.x();x<core.endX();x++){
boolean edge=x==core.x()||x==core.endX()-1||z==core.z()||z==core.endZ()-1;
if(edge){for(int y=roof;y<=roof+1;y++)require(m.get(x,y,z)!=HoldPhysicalPlan.AIR,"keep parapet interruption "+x+","+z);rim++;}
}
int raised=0,piers=0;for(var a:sp.anchors())if(a.role()==HoldSpatialPlan.Role.FLOOR&&a.id()<0){
int id=-a.id()-1;var tower=l.towers().get(id);int top=a.cell().y();List<Point> bearing=new ArrayList<>();
for(int z=tower.z()-4;z<=tower.z()+4;z++)for(int x=tower.x()-4;x<=tower.x()+4;x++){
boolean solid=m.get(x,top,z)!=HoldPhysicalPlan.AIR;
for(int y=rise+1;y<top;y++)if(m.get(x,y,z)!=HoldPhysicalPlan.MASONRY)solid=false;
if(solid)bearing.add(new Point(x,z));
}
require(bearing.size()>=4,"raised crown missing independent masonry bearings");
for(int z=tower.z()-4;z<=tower.z()+4;z++)for(int x=tower.x()-4;x<=tower.x()+4;x++)if(m.get(x,top,z)!=HoldPhysicalPlan.AIR){
int xx=x,zz=z;require(bearing.stream().anyMatch(q->Math.abs(q.x()-xx)+Math.abs(q.z()-zz)<=5),"raised crown unsupported span");
}
raised++;piers+=bearing.size();
}
return "outer="+outer.cardinality()+", merlons="+merlons+", crenels="+crenels+", canopy bearings="+bearings+", keep floors="+floors+", keep rim="+rim+", raised towers="+raised+", tower bearing columns="+piers;
}
static boolean bearing(byte b){return b==HoldPhysicalPlan.MASONRY||b==HoldPhysicalPlan.FOUNDATION||b==HoldPhysicalPlan.TRIM||b==HoldPhysicalPlan.POST||b==HoldPhysicalPlan.FLOOR||b==HoldPhysicalPlan.DECK;}
static String compoundAudit(HoldFortAssembly.Result fort,Path dir)throws Exception{
var m=fort.quality().mesh();var c=m.spatial().composition();var l=c.circulation().layout();var g=l.authored().gallery();
if(g==null){Files.writeString(dir.resolve("gallery-audit.txt"),"standalone: no compatible reserved interface\n");return "standalone";}
int rise=m.spatial().storey(),dx=g.dx(),dz=g.dz(),len=Math.abs(g.to().x()-g.from().x())+Math.abs(g.to().z()-g.from().z())-1;
var seen=HoldConstructionQuality.reachable(m);List<Point> supports=new ArrayList<>();int endBearings=0;
for(Point q:List.of(g.from(),g.to())){
int count=0;for(int side=-2;side<=2;side++){int x=q.x()-side*dz,z=q.z()+side*dx;boolean solid=true;
for(int y=0;y<=rise;y++)if(!bearing(m.get(x,y,z)))solid=false;
if(solid){count++;supports.add(new Point(x,z));}
}require(count>=2,"gallery end lacks two structural bearings");endBearings+=count;
require(fort.quality().doors().stream().anyMatch(d->d.use().equals("COMPOUND_GALLERY")&&d.x()==q.x()&&d.z()==q.z()&&d.y()==rise),"unregistered compound door");
}
for(Point pier:g.piers()){require(bearing(m.get(pier.x(),0,pier.z()))||m.get(pier.x(),0,pier.z())!=HoldPhysicalPlan.AIR,"pier ground missing");
for(int y=1;y<rise;y++)require(m.get(pier.x(),y,pier.z())==HoldPhysicalPlan.MASONRY,"gallery bearing not continuous");supports.add(pier);
}
int deck=0,maxSpan=0;for(int j=1;j<=len;j++)for(int side=-2;side<=2;side++){
int x=g.from().x()+j*dx-side*dz,z=g.from().z()+j*dz+side*dx,roof=rise+4+(2-Math.abs(side));
require(bearing(m.get(x,rise,z)),"gallery deck missing");require(m.get(x,roof,z)!=HoldPhysicalPlan.AIR&&m.get(x,roof-1,z)!=HoldPhysicalPlan.AIR,"gallery roof hole");
if(Math.abs(side)<2){for(int y=rise+1;y<=rise+2;y++)require(m.get(x,y,z)==HoldPhysicalPlan.AIR,"gallery passage not three-wide");}
else require(!HoldConstructionQuality.pass(m.get(x,rise+1,z)),"gallery falls unprotected");
int distance=supports.stream().mapToInt(q->Math.abs(q.x()-x)+Math.abs(q.z()-z)).min().orElseThrow();maxSpan=Math.max(maxSpan,distance);require(distance<=5,"gallery unsupported deck span");deck++;
}
var direct=fort.routes().stream().filter(q->q.segment().equals("compound-gallery")).findFirst().orElseThrow();require(direct.steps().size()==len+4,"gallery connection length");
for(var q:direct.steps())require(seen.get(m.at(q.x(),q.y(),q.z())),"gallery route inaccessible");
for(int j=1;j<=len;j++){int x=g.from().x()+j*dx,z=g.from().z()+j*dz;require(seen.get(m.at(x,0,z)),"gallery ground passage inaccessible");}
var foot=c.circulation().anchors().stream().filter(q->q.role()==HoldCirculationPlan.Role.GALLERY_FOOT).findFirst().orElseThrow().point();
require(seen.get(m.at(foot.x(),0,foot.z())),"reserved ground access lost");
String text="compound length="+len+", deck="+deck+", end bearings="+endBearings+", masonry piers="+g.piers().size()+", max support distance="+maxSpan+", ground access="+foot;
Files.writeString(dir.resolve("gallery-audit.txt"),text+"\n");
Files.writeString(dir.resolve("gallery.csv"),"from_x,from_z,to_x,to_z,level,span,ground_x,ground_z\n"+g.from().x()+","+g.from().z()+","+g.to().x()+","+g.to().z()+","+rise+","+len+","+foot.x()+","+foot.z()+"\n");
StringBuilder piers=new StringBuilder("x,z\n");for(Point q:g.piers())piers.append(q.x()).append(',').append(q.z()).append('\n');Files.writeString(dir.resolve("gallery-piers.csv"),piers);
return text;
}
static String baileyAudit(HoldFortAssembly.Result fort,Path dir)throws Exception{
var m=fort.quality().mesh();var l=m.spatial().composition().circulation().layout();var ward=l.authored().bailey();if(ward==null)return "no bailey";
int n=m.width(),rise=m.spatial().storey();var closed=new BitSet(n*n);for(int z=0;z<n;z++)for(int x=0;x<n;x++){
if(!HoldLayoutPlan.contains(l.perimeter(),x,z)||m.get(x,0,z)==HoldPhysicalPlan.AIR||!HoldConstructionQuality.pass(m.get(x,1,z))||!HoldConstructionQuality.pass(m.get(x,2,z)))closed.set(z*n+x);
}
int count=0;for(var d:fort.quality().doors())if(d.use().equals("BAILEY_GATE")){closed.set(d.z()*n+d.x());count++;}require(count==5,"bailey door count");
var outer=ward.point(0,-5*ward.keepSide());var inner=ward.point(0,5*ward.keepSide());require(!closed.get(outer.z()*n+outer.x())&&!closed.get(inner.z()*n+inner.x()),"bailey approach blocked");
var queue=new ArrayDeque<Integer>();var visited=new BitSet(n*n);int root=outer.z()*n+outer.x();queue.add(root);visited.set(root);
while(!queue.isEmpty()){int i=queue.removeFirst();for(var d:HoldSpatialPlan.DIR){int x=i%n+d[0],z=i/n+d[1];if(x<0||z<0||x>=n||z>=n)continue;int k=z*n+x;if(!closed.get(k)&&!visited.get(k)){visited.set(k);queue.add(k);}}}
require(!visited.get(inner.z()*n+inner.x()),"closed bailey bypass");
var seen=HoldConstructionQuality.reachable(m);var b=ward.wall();int walk=0;for(int z=b.z();z<b.endZ();z++)for(int x=b.x();x<b.endX();x++)if(Math.abs(ward.across(x,z)-ward.across(ward.gate().x(),ward.gate().z()))<ward.halfWidth()&&!m.wallBand().get(z*n+x)){
require(seen.get(m.at(x,rise,z)),"unreachable inner wallwalk");walk++;}
for(int u=-5;u<=5;u++)for(int v=-3;v<=3;v++){
var t=ward.point(u,v);int roof=rise+8-Math.abs(v);require(m.get(t.x(),roof,t.z())!=HoldPhysicalPlan.AIR&&m.get(t.x(),roof-1,t.z())!=HoldPhysicalPlan.AIR,"inner gatehouse roof hole");
if(Math.abs(u)>2)for(int y=1;y<=rise;y++)require(!HoldConstructionQuality.pass(m.get(t.x(),y,t.z())),"inner gatehouse unsupported shoulder");
if(Math.abs(v)<=1)require(seen.get(m.at(t.x(),rise,t.z())),"inner gatehouse wallwalk blocked");
}
String s="bailey doors="+count+", wallwalk="+walk+", traversable width="+(2*ward.halfWidth()-1)+", roofed gatehouse, closed barrier verified";Files.writeString(dir.resolve("bailey-audit.txt"),s+"\n");Files.writeString(dir.resolve("bailey.csv"),"x,z,w,d,gate_x,gate_z,along_x,keep_side,defense_first\n"+b.x()+","+b.z()+","+b.w()+","+b.d()+","+ward.gate().x()+","+ward.gate().z()+","+ward.alongX()+","+ward.keepSide()+","+ward.defenseFirst()+"\n");return s;
}
static String sharedAudit(HoldFortAssembly.Result fort,Path dir)throws Exception{
var m=fort.quality().mesh();var l=m.spatial().composition().circulation().layout();var s=l.authored().shared();if(s==null)return "no shared wing";
int depth=s.dx()!=0?s.room().w():s.room().d();var seen=HoldConstructionQuality.reachable(m);
require(fort.quality().doors().stream().anyMatch(d->d.use().equals("SHARED_ROOM")&&d.x()==s.door().x()&&d.z()==s.door().z()),"unregistered shared room door");
for(int u=-3;u<=3;u++){var t=s.point(u,0);for(int y=1;y<=7;y++)if(u!=0||y>2)require(!HoldConstructionQuality.pass(m.get(t.x(),y,t.z())),"shared wall hole");}
for(int v=1;v<=depth;v++)for(int u=-3;u<=3;u++){var t=s.point(u,v);int roof=8-(v+1)/2;require(m.get(t.x(),roof,t.z())!=HoldPhysicalPlan.AIR&&m.get(t.x(),roof-1,t.z())!=HoldPhysicalPlan.AIR,"attached roof hole");if(Math.abs(u)==3||v==depth)for(int y=1;y<roof;y++)require(m.get(t.x(),y,t.z())!=HoldPhysicalPlan.AIR,"wing facade hole");}
for(int v=0;v<depth;v++){var t=s.point(0,v);require(seen.get(m.at(t.x(),0,t.z())),"shared room center blocked");}
require(fort.probes().stream().filter(q->q.id().startsWith("shared-wing-")).count()==2,"shared room missing program");
Files.writeString(dir.resolve("shared-room.csv"),"door_x,door_z,dx,dz,depth,width\n"+s.door().x()+","+s.door().z()+","+s.dx()+","+s.dz()+","+depth+",7\n");
return "shared wall 7x7, supply wing depth="+depth;
}
static String townAudit(HoldFortAssembly.Result fort,Path dir)throws Exception{
var m=fort.quality().mesh();var c=m.spatial().composition();var l=c.circulation().layout();var a=l.authored();int n=l.size();var reached=HoldConstructionQuality.reachable(m);
var roads=c.circulation().main();roads.or(c.circulation().secondary());var owner=c.owner();
int houses=0,workshops=0,stores=0,bakeries=0,stables=0,parties=0;StringBuilder csv=new StringBuilder("use,x,z,w,d,door_x,door_z,dx,dz,roof_height\n");
for(var cottage:a.cottages()){
var b=cottage.bounds();require(b.w()*b.d()==5*cottage.depth()&&!roads.intersects(mask(b,n)),"cottage footprint/road");
for(int v=0;v<cottage.depth();v++)for(int u=-2;u<=2;u++){
var t=cottage.point(u,v);require(owner[t.z()*n+t.x()]==0,"cottage overlaps primary building");int top=cottage.roof(u,v);
if(cottage.partyWall(a.cottages(),t.x(),t.z())){for(int y=1;y<top;y++)require(m.get(t.x(),y,t.z())==HoldPhysicalPlan.MASONRY,"party wall not solid masonry");parties++;}
require(m.get(t.x(),top,t.z())!=HoldPhysicalPlan.AIR&&m.get(t.x(),top-1,t.z())!=HoldPhysicalPlan.AIR,"cottage roof seam");for(int y=top+1;y<m.height();y++)require(m.get(t.x(),y,t.z())==HoldPhysicalPlan.AIR,"cottage roof height exceeded");
if(Math.abs(u)==2||v==0||v==cottage.depth()-1)for(int y=1;y<top;y++)if(u!=0||v!=0||y>2)require(!HoldConstructionQuality.pass(m.get(t.x(),y,t.z())),"cottage envelope hole");
}
var door=cottage.door();require(fort.quality().doors().stream().anyMatch(d->d.use().equals("COTTAGE_ENTRY")&&d.x()==door.x()&&d.z()==door.z()),"cottage door missing");
for(int v=-2;v<cottage.depth()-1;v++){var t=cottage.point(0,v);require(reached.get(m.at(t.x(),0,t.z())),"cottage street access");}
switch(cottage.use()){case HOUSE->houses++;case WORKSHOP->workshops++;case STOREHOUSE->stores++;case BAKERY->bakeries++;case STABLE->stables++;}
csv.append(cottage.use()).append(',').append(b.x()).append(',').append(b.z()).append(',').append(b.w()).append(',').append(b.d()).append(',').append(door.x()).append(',').append(door.z()).append(',').append(cottage.dx()).append(',').append(cottage.dz()).append(',').append(cottage.roof(0,0)).append('\n');
}
Files.writeString(dir.resolve("cottages.csv"),csv.toString());
int keepRoof=3*m.spatial().storey()+2,max=0,area=0;StringBuilder heights=new StringBuilder("role,part,x,z,w,d,max_y\n");
for(var mass:c.masses()){
boolean keep=mass.role()==HoldCompositionV2.Room.KEEP;var parts=new ArrayList<Box>();parts.add(mass.original());parts.addAll(mass.wings());
for(var box:parts){boolean core=box.equals(mass.original());boolean terrace=!core&&c.connections().stream().anyMatch(j->j.wall()&&j.a()==mass.id()&&box.contains(j.centerline().get(j.centerline().size()-2).x(),j.centerline().get(j.centerline().size()-2).z()));
int top=0;for(int z=box.z();z<box.endZ();z++)for(int x=box.x();x<box.endX();x++){
int y=m.height()-1;while(y>0&&m.get(x,y,z)==HoldPhysicalPlan.AIR)y--;top=Math.max(top,y);
if(terrace){int xx=x,zz=z;boolean lintel=y==m.spatial().storey()+3&&fort.quality().doors().stream().anyMatch(d->d.y()==m.spatial().storey()&&d.use().equals("GALLERY")&&java.util.stream.IntStream.range(0,d.width()).anyMatch(j->d.x()-d.dz()*j==xx&&d.z()+d.dx()*j==zz));require(y<=m.spatial().storey()+2||lintel,"wall wing domestic roof above battlement");require(m.get(x,m.spatial().storey(),z)!=HoldPhysicalPlan.AIR,"wall terrace deck gap");}
if(!keep&&!terrace&&y>m.spatial().storey()+2)for(int vz=-4;vz<=4;vz++)for(int ux=-4;ux<=4;ux++)require(HoldLayoutPlan.contains(l.perimeter(),x+ux,z+vz),"tall primary roof breaches exterior setback");
}
if(!keep){max=Math.max(max,top);require(top<=keepRoof-4,"subordinate roof exceeds keep hierarchy");if(core)area+=box.w()*box.d();}
if(keep&&core)require(top==keepRoof||top==keepRoof+4,"keep crown height lost");
heights.append(mass.role()).append(',').append(core?"CORE":terrace?"TERRACE":"WING").append(',').append(box.x()).append(',').append(box.z()).append(',').append(box.w()).append(',').append(box.d()).append(',').append(top).append('\n');
}
}
Files.writeString(dir.resolve("primary-buildings.csv"),heights.toString());
return "cottages="+a.cottages().size()+", residences="+houses+", workshops="+workshops+", storehouses="+stores+", bakeries="+bakeries+", feed stables="+stables+", party wall cells="+(parties/2)+", primary non-keep area="+area+", subordinate roof max="+max+", defense-first="+(a.bailey()!=null&&a.bailey().defenseFirst());
}
static String monumentAudit(HoldFortAssembly.Result fort,HoldGateAssembly.Design gate,Path dir)throws Exception{
var m=fort.quality().mesh();int deck=3*m.spatial().storey();var f=gate.frame();int columns=0;
for(int u:new int[]{-4,4})for(int v:new int[]{-2,2}){var q=f.at(u,v);for(int y=0;y<=gate.deck()+6;y++)require(m.get(q.x(),y,q.z())==HoldPhysicalPlan.MASONRY||m.get(q.x(),y,q.z())==HoldPhysicalPlan.FOUNDATION||m.get(q.x(),y,q.z())==HoldPhysicalPlan.TRIM,"gate crown bearing gap");columns++;}
for(int u=-5;u<=5;u++)for(int v=-3;v<=3;v++){var q=f.at(u,v);require(m.get(q.x(),gate.deck()+6,q.z())==HoldPhysicalPlan.MASONRY,"gate crown deck gap");require(m.get(q.x(),gate.deck()+7,q.z())==HoldPhysicalPlan.TRIM,"gate crown roof gap");boolean edge=Math.abs(u)==5||Math.abs(v)==3;if(edge)require(m.get(q.x(),gate.deck()+8,q.z())==HoldPhysicalPlan.TRIM,"gate crown parapet gap");}
for(int u=-5;u<=5;u++)for(int y=gate.deck()+1;y<=gate.deck()+5;y++){var q=f.at(u,-3);byte kind=y==gate.deck()+2&&Math.abs(u)==1?HoldPhysicalPlan.GLASS:HoldPhysicalPlan.MASONRY;require(m.get(q.x(),y,q.z())==kind,"gate masonry front interrupted");}
StringBuilder csv=new StringBuilder("x,z,sx,sz,deck,sides\n");int turrets=0;
for(var p:fort.probes())if(p.id().startsWith("turret-")){
String[] parts=p.id().split("-");int x=Integer.parseInt(parts[1]),z=Integer.parseInt(parts[2]),sx=parts[3].equals("P")?1:-1,sz=parts[4].equals("P")?1:-1,sides=Integer.parseInt(parts[5]);require(sides>=1&&sides<=3,"turret ground bearing missing");
for(int side=0;side<2;side++)if((sides&(1<<side))!=0)for(int t=0;t<=2;t++){int xx=x+sx*(side==0?-1:t),zz=z+sz*(side==0?t:-1);for(int y=0;y<=deck+5;y++)require(m.get(xx,y,zz)==HoldPhysicalPlan.MASONRY||m.get(xx,y,zz)==HoldPhysicalPlan.TRIM,"turret footing gap");}
for(int u=0;u<=4;u++)for(int v=0;v<=4;v++){int xx=x+sx*u,zz=z+sz*v;require(m.get(xx,deck+4,zz)==HoldPhysicalPlan.MASONRY,"turret roof gap");if(u==0||v==0||u==4||v==4){if(u==4&&v==2){require(m.get(xx,deck+1,zz)==HoldPhysicalPlan.AIR&&m.get(xx,deck+2,zz)==HoldPhysicalPlan.AIR,"turret entry blocked");}else for(int y=deck+1;y<=deck+3;y++)require(!HoldConstructionQuality.pass(m.get(xx,y,zz)),"turret wall hole");}}
require(HoldConstructionQuality.reachable(m).get(m.at(p.support().x(),p.support().y(),p.support().z())),"turret watch station inaccessible");csv.append(x).append(',').append(z).append(',').append(sx).append(',').append(sz).append(',').append(deck).append(',').append(sides).append('\n');turrets++;
}
Files.writeString(dir.resolve("turrets.csv"),csv.toString());Files.writeString(dir.resolve("gate-crown.csv"),"x,z,dx,dz,deck\n"+f.threshold().x()+","+f.threshold().z()+","+f.dx()+","+f.dz()+","+gate.deck()+"\n");return "masonry crown, bearings="+columns+", keep turrets="+turrets;
}
static String archetypeAudit(HoldFortAssembly.Result fort,Path dir)throws Exception{
var m=fort.quality().mesh();var l=m.spatial().composition().circulation().layout();var type=archetype(l);var intent=intendedArchetype(l.seed());var q=l.courtyard();
if(type==Archetype.INNER_WARD)require(l.authored().bailey()!=null,"inner ward without partition");
var expected=type==Archetype.GARRISON?new int[]{13,9}:type==Archetype.ROYAL_RESIDENCE?new int[]{11,11}:type==Archetype.TRADE_TOWN?new int[]{9,13}:new int[]{9,9};
require(q.w()==expected[0]&&q.d()==expected[1],"profile court geometry");
String shelter="none";var found=fort.probes().stream().filter(p->p.id().startsWith("civic-")).toList();require(found.size()<=1,"duplicate civic shelter");
String data="intent,realized,court_w,court_d,shelter_x,shelter_z,shelter_w,shelter_d\n"+intent+","+type+","+q.w()+","+q.d();
if(!found.isEmpty()){
var probe=found.getFirst();String[] fields=probe.id().split("-");require(fields[1].equals(type.name()),"wrong civic structure");int w=Integer.parseInt(fields[2]),d=Integer.parseInt(fields[3]),x=probe.fixture().x()-w/2,z=probe.fixture().z()-d/2;
var seen=HoldConstructionQuality.reachable(m);var acc=probe.support();require(seen.get(m.at(acc.x(),acc.y(),acc.z())),"civic shelter access");
byte pillar=type==Archetype.GARRISON||type==Archetype.INNER_WARD?HoldPhysicalPlan.MASONRY:HoldPhysicalPlan.POST;
for(int zz=z;zz<z+d;zz++)for(int xx=x;xx<x+w;xx++){
require(m.get(xx,4,zz)!=HoldPhysicalPlan.AIR,"civic shelter roof hole");
if((xx==x||xx==x+w-1)&&(zz==z||zz==z+d-1))for(int y=1;y<=3;y++)require(m.get(xx,y,zz)==pillar,"civic shelter unsupported");
}
shelter=w+"x"+d;data+=","+x+","+z+","+w+","+d;
}else data+=",,,,";
Files.writeString(dir.resolve("archetype.csv"),data+"\n");return "intent="+intent+", realized="+type+", court="+q.w()+"x"+q.d()+", civic shelter="+shelter;
}
static boolean tile(byte b){return b>=HoldPhysicalPlan.TILE&&b<=HoldPhysicalPlan.TILE_W;}
static String terraceAudit(HoldFortAssembly.Result fort,Path dir)throws Exception{
var m=fort.quality().mesh();var c=m.spatial().composition();int rise=m.spatial().storey();var seen=HoldConstructionQuality.reachable(m);
StringBuilder csv=new StringBuilder("role,x,z,dx,dz,span_first_x,span_first_z,span_last_x,span_last_z,level,width,use\n");int count=0;
for(var j:c.connections())if(j.wall()){
var mass=c.masses().get(j.a()-1);var first=j.centerline().getFirst();var next=j.centerline().get(1);
int dx=Integer.signum(next.x()-first.x()),dz=Integer.signum(next.z()-first.z());
var wing=mass.wings().stream().filter(q->q.contains(next.x(),next.z())).findFirst().orElseThrow();
var inner=fort.quality().doors().stream().filter(d->d.use().equals("TERRACE_ENTRY")&&d.y()==rise&&wing.contains(d.x()+dx,d.z()+dz)&&d.dx()==-dx&&d.dz()==-dz).findFirst().orElseThrow();
var outer=fort.quality().doors().stream().filter(d->d.use().equals("GALLERY")&&d.y()==rise&&wing.contains(d.x(),d.z())&&d.dx()==-dx&&d.dz()==-dz).findFirst().orElseThrow();
for(var door:List.of(inner,outer)){
int x0=dx!=0?door.x():wing.x(),x1=dx!=0?door.x():wing.endX()-1,z0=dz!=0?door.z():wing.z(),z1=dz!=0?door.z():wing.endZ()-1;
for(int z=z0;z<=z1;z++)for(int x=x0;x<=x1;x++){
boolean leaf=false;for(int t=0;t<door.width();t++)if(x==door.x()-door.dz()*t&&z==door.z()+door.dx()*t)leaf=true;
require(!HoldConstructionQuality.pass(m.get(x,rise,z)),"terrace threshold floor gap");
for(int y=rise+1;y<=rise+2;y++)require(leaf?HoldConstructionQuality.door(m.get(x,y,z)):m.get(x,y,z)==HoldPhysicalPlan.MASONRY,"terrace doorway bypass");
if(leaf)require(!HoldConstructionQuality.pass(m.get(x,rise+3,z)),"terrace doorway lintel missing");
}
for(int side:new int[]{-1,1})for(int t=0;t<door.width();t++)require(seen.get(m.at(door.x()-door.dz()*t+side*dx,rise,door.z()+door.dx()*t+side*dz)),"terrace doorway landing not accessible");
csv.append(mass.role()).append(',').append(door.x()).append(',').append(door.z()).append(',').append(dx).append(',').append(dz).append(',').append(x0).append(',').append(z0).append(',').append(x1).append(',').append(z1).append(',').append(rise).append(',').append(door.width()).append(',').append(door.use()).append('\n');
}count++;
}
Files.writeString(dir.resolve("terrace-portals.csv"),csv.toString());return "secured terraces="+count;
}
static String finishAudit(HoldFortAssembly.Result fort,HoldGateAssembly.Design gate,Path dir)throws Exception{
var m=fort.quality().mesh();var l=m.spatial().composition().circulation().layout();var a=l.authored();var c=m.spatial().composition();int n=m.width(),p=n*n;
var seen=HoldConstructionQuality.reachable(m);int leaves=0,faces=0,tiles=0,eaves=0;
for(var d:fort.quality().doors())for(int j=0;j<d.width();j++){
int x=d.x()-d.dz()*j,z=d.z()+d.dx()*j;
for(int sign:new int[]{-1,1}){int xx=x+sign*d.dx(),zz=z+sign*d.dz();require(seen.get(m.at(xx,d.y(),zz)),"door landing inaccessible "+d+" leaf="+j+" side="+sign);}
leaves++;
}
StringBuilder csv=new StringBuilder("kind,x,z,w,d,tile_cells,plaster_cells,complete_eaves\n");
if(m.culture().region()==HoldCulturalArchitecture.Region.ARID){
for(var mass:c.masses()){
var q=mass.original();int t=0,f=0;for(int z=q.z();z<q.endZ();z++)for(int x=q.x();x<q.endX();x++)for(int y=1;y<m.height();y++){byte b=m.get(x,y,z);if(tile(b))t++;if(b==HoldPhysicalPlan.PLASTER)f++;}
if(mass.role()!=HoldCompositionV2.Room.KEEP){require(t>=q.w()*q.d()/2,"primary roof lacks coordinated tile covering "+mass.role());faces++;}
csv.append(mass.role()).append(',').append(q.x()).append(',').append(q.z()).append(',').append(q.w()).append(',').append(q.d()).append(',').append(t).append(',').append(f).append(",0\n");
}
for(var lot:a.cottages()){
int count=0,plaster=0,runs=0;
for(int u=-2;u<=2;u++)for(int v=0;v<lot.depth();v++){var q=lot.point(u,v);require(tile(m.get(q.x(),lot.roof(u,v),q.z())),"lot roof material interrupted");count++;for(int y=1;y<lot.roof(u,v);y++)if(m.get(q.x(),y,q.z())==HoldPhysicalPlan.PLASTER)plaster++;}
for(int side:new int[]{-1,1}){int hits=0,top=lot.roof(2*side,0);for(int v=0;v<lot.depth();v++){var q=lot.point(side*3,v);if(tile(m.get(q.x(),top,q.z()))&&m.get(q.x(),top-1,q.z())==HoldPhysicalPlan.POST){var edge=lot.point(side*2,v);require(!lot.partyWall(a.cottages(),edge.x(),edge.z())&&tile(m.get(edge.x(),top,edge.z())),"detached eave");hits++;}}require(hits==0||hits==lot.depth(),"partial cottage eave");if(hits>0)runs++;}
eaves+=runs;faces++;var q=lot.bounds();csv.append(lot.use()).append(',').append(q.x()).append(',').append(q.z()).append(',').append(q.w()).append(',').append(q.d()).append(',').append(count).append(',').append(plaster).append(',').append(runs).append('\n');
}
var q=gate.room();int t=0;for(int z=q.z();z<q.endZ();z++)for(int x=q.x();x<q.endX();x++)for(int y=1;y<m.height();y++)if(tile(m.get(x,y,z)))t++;
require(t>=q.w()*q.d()/2,"guardroom roof lacks coordinated covering");faces++;csv.append("GUARDROOM,").append(q.x()).append(',').append(q.z()).append(',').append(q.w()).append(',').append(q.d()).append(',').append(t).append(",0,0\n");
StringBuilder watch=new StringBuilder("tower,x,z,w,d,base_y,roof_cells,closed_faces\n");
for(var canopy:fort.canopies()){
Box box=canopy.footprint();int panels=0;for(var post:canopy.posts())require(m.get(post.x(),post.y(),post.z())==HoldPhysicalPlan.MASONRY&&m.get(post.x(),post.y()-1,post.z())!=HoldPhysicalPlan.AIR,"watch shelter pier");
for(var roof:canopy.roof())require(tile(m.get(roof.x(),roof.y(),roof.z())),"watch shelter roof finish");
for(var d:HoldSpatialPlan.DIR){boolean closed=true;for(int z=box.z();z<box.endZ();z++)for(int x=box.x();x<box.endX();x++)if(d[0]<0?x==box.x():d[0]>0?x==box.endX()-1:d[1]<0?z==box.z():z==box.endZ()-1)for(int y=canopy.baseY()+1;y<=canopy.baseY()+3;y++){byte b=m.get(x,y,z);if(b!=HoldPhysicalPlan.MASONRY&&b!=HoldPhysicalPlan.GLASS)closed=false;}if(closed)panels++;}
require(fort.routes().stream().anyMatch(r->r.segment().equals("watch-shelter-"+canopy.tower())&&box.contains(r.steps().getLast().x(),r.steps().getLast().z())&&r.steps().getLast().y()==canopy.baseY()),"watch shelter has no route");
watch.append(canopy.tower()).append(',').append(box.x()).append(',').append(box.z()).append(',').append(box.w()).append(',').append(box.d()).append(',').append(canopy.baseY()).append(',').append(canopy.roof().size()).append(',').append(panels).append('\n');
}
Files.writeString(dir.resolve("watch-shelters.csv"),watch.toString());
for(byte b:m.blocks())if(tile(b))tiles++;
}
Files.writeString(dir.resolve("architectural-finish.csv"),csv.toString());
return "coordinated building roofs="+faces+", tile blocks="+tiles+", complete eave runs="+eaves+", accessible door leaves="+leaves;
}
static String signature(Plan l){
var g=l.gates().getFirst();var a=l.authored();int dx=Integer.signum(g.approach().x()-g.threshold().x()),dz=Integer.signum(g.approach().z()-g.threshold().z());
java.util.function.Function<Point,String> rel=p->{
int x=p.x()-g.threshold().x(),z=p.z()-g.threshold().z();
return (x*dz-z*dx)+":"+(x*dx+z*dz);
};
return l.family()+"|"+a.guardSide()+"|"+a.guardSpan()+"|"+rel.apply(l.courtyard().center())+"|"+rel.apply(a.courtExtension().center())+"|"+l.plots().stream().map(q->q.role()+":"+rel.apply(q.bounds().center())+":"+q.bounds().w()+"x"+q.bounds().d()).toList()+"|"+(a.annex()!=null)+"|gallery="+(a.gallery()==null?"none":rel.apply(a.gallery().from())+"/"+rel.apply(a.gallery().to()))+"|bailey="+(a.bailey()==null?"none":rel.apply(a.bailey().gate()))+"|shared="+(a.shared()==null?"none":rel.apply(a.shared().door()));
}
static String csv(String s){return "\""+s.replace("\n"," ").replace("\"","\"\"")+"\"";}
public static void main(String[] args)throws Exception{
Path root=Path.of(args[0]);Files.createDirectories(root);
var region=args.length>1?HoldCulturalArchitecture.Region.valueOf(args[1]):HoldCulturalArchitecture.Region.ARID;
long first=args.length>2?Long.parseLong(args[2]):1;int count=args.length>3?Integer.parseInt(args[3]):61;
require(count>=1&&count<=64,"count must be 1..64");
boolean planOnly=args.length>4&&args[4].equals("plan-only");
int planned=0,passed=0;Set<String> layouts=new HashSet<>(),accepted=new HashSet<>();
Map<String,Integer> failures=new TreeMap<>();
StringBuilder log=new StringBuilder("seed,family,stage,result,detail\n");
for(int i=0;i<count;i++){
long seed=first+i;String stage="packing",family="unknown";
try{
var l=HoldLayoutPlan.generateArchitectureFirst(seed);family=l.family().name();
require(l.equals(HoldLayoutPlan.generateArchitectureFirst(seed)),"non-deterministic reservations");
stage="circulation";var r=HoldCirculationPlan.connect(l);require(r!=null,"no width-preserving circulation");
stage="composition";var c=HoldCompositionV2.composeArchitectureFirst(r);
auditReservations(l,r,c);planned++;String sig=signature(l);layouts.add(sig);
Path dir=root.resolve("seed-"+seed);Files.createDirectories(dir);
Files.writeString(dir.resolve("reservations.txt"),"seed="+seed+"\nfamily="+family+"\norigin=("+(-l.size()/2)+",0,"+(-l.size()/2)+")\nperimeter="+l.perimeter()+"\ngates="+l.gates()+"\nstairs="+l.stairs()+"\narchitecture="+l.authored()+"\nplots="+l.plots()+"\nwall joins="+c.connections()+"\n");
if(planOnly){log.append(seed+","+family+",composition,PLAN_PASS,"+csv(sig)+"\n");continue;}
stage="spatial";var sp=HoldSpatialPlan.solve(c,6);
var guard=mask(l.authored().guard(),l.size());
for(var f:sp.flights())if(f.defensive())for(var t:f.steps())for(int q=-1;q<=1;q++)
require(!guard.get((t.z()+f.dx()*q)*l.size()+t.x()-f.dz()*q),"defensive staircase crosses guard architecture");
stage="base";var physical=HoldPhysicalPlan.buildQualityBase(sp,region,seed);
var base=HoldConstructionQuality.finish(HoldFunctionalArchitecture.furnish(HoldArchitecturalRefinement.refine(physical),true));
stage="gate";var a=l.authored();var gate=HoldGateAssembly.build(base,a.guardSide(),false,a.guardSpan());
require(mask(a.guard(),l.size()).intersects(mask(gate.design().room(),l.size())),"guard placement lost");
BitSet room=mask(gate.design().room(),l.size());room.andNot(guard);require(room.isEmpty(),"guard footprint escaped reservation");
stage="hall";var hall=HoldHallAssembly.build(gate.quality());
stage="whole-fort";var fort=HoldFortAssembly.build(hall.quality(),gate.design(),hall.design());
stage="final-audit";var quality=fort.quality();
HoldQualityAudit.audit(quality);
HoldGateAssembly.check(quality,gate.design());HoldGateAssembly.route(new HoldGateAssembly.Result(quality,gate.design()));
HoldHallAssembly.check(quality,hall.design());HoldHallAssembly.route(new HoldHallAssembly.Result(quality,hall.design()));
HoldFortAssembly.check(quality,fort);
require(fort.beds().size()==7+l.authored().cottages().stream().filter(q->q.use()==CottageUse.HOUSE).count()&&fort.probes().size()>=15,"required garrison program incomplete");
stage="defensive-architecture";String defense=defenseAudit(quality);Files.writeString(dir.resolve("defense-audit.txt"),defense+"\n");
stage="compound-architecture";String compound=compoundAudit(fort,dir);
stage="bailey-architecture";String bailey=baileyAudit(fort,dir);String shared=sharedAudit(fort,dir);
stage="compact-town";String town=townAudit(fort,dir);
stage="archetype";String profile=archetypeAudit(fort,dir)+" | "+monumentAudit(fort,gate.design(),dir);
stage="architectural-finish";String finish=finishAudit(fort,gate.design(),dir)+" | "+terraceAudit(fort,dir);
stage="export";HoldFortVariationAudit.export(new HoldFortVariationAudit.Candidate(seed,l.seed(),gate,hall,fort),dir);
passed++;accepted.add(sig);log.append(seed+","+family+",export,PASS,"+csv(sig+" | "+compound+" | "+bailey+" | "+shared+" | "+town+" | "+profile+" | "+finish)+"\n");
}catch(IllegalStateException|AssertionError e){
String message=String.valueOf(e.getMessage());failures.merge(stage,1,Integer::sum);
System.out.println("REJECT "+seed+" "+family+" "+stage+": "+message);
log.append(seed+","+family+","+stage+",REJECT,"+csv(message)+"\n");
}
}
String summary="Architecture reservations passed "+planned+"/"+count+"; distinct signatures="+layouts.size()+"; full-fort accepted "+passed+"/"+count+"; distinct accepted="+accepted.size()+"; rejected stages="+failures;
Files.writeString(root.resolve("seed-audit.csv"),log.toString());Files.writeString(root.resolve("summary.txt"),summary+"\n");System.out.println(summary);
require(planOnly?planned>0:passed>0,"no accepted candidates; no unvalidated fallback");
}
}
