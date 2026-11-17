package com.bannerclaim;

import java.util.*;

/** V7A abstract fortress composition. No world writes, block generation or route claims. */
final class HoldLayoutPlan {
    static final int VERSION=1, GAP=3;
    enum Family { WATCHPOST, COURTYARD, RIDGE, GATEHOUSE, OFFSET, POLYGON, SPLIT_WARD, CONCENTRIC, RING, STEPPED }
    enum Role { KEEP, BARRACKS, WORKSHOP, STOREHOUSE, STABLE, GREAT_HALL, ARMORY, MARKET, TRAINING_YARD }
    record Point(int x,int z) {}
    record Box(int x,int z,int w,int d) {
        int endX(){return x+w;} int endZ(){return z+d;}
        Point center(){return new Point(x+w/2,z+d/2);}
        boolean contains(int a,int b){return a>=x&&a<endX()&&b>=z&&b<endZ();}
        boolean separated(Box b){return endX()+GAP<=b.x||b.endX()+GAP<=x||endZ()+GAP<=b.z||b.endZ()+GAP<=z;}
    }
    record Wall(Point a,Point b,boolean inner) {}
    record Gate(Point threshold,Point approach,Point otherSide,boolean inner,int width,Box reserve,Box otherReserve) {}
    record Stair(Point wall,Point foot,Box reserve) {}
    record Plot(Role role,Box bounds,int ward,Point entrance,Box landing,int floors) {}
    record Plan(int version,String culture,int tier,long seed,Family family,int size,List<Point> perimeter,
                List<Wall> walls,List<Gate> gates,List<Stair> stairs,List<Point> towers,Box courtyard,
                List<Plot> plots,int wards,Authored authored) {
        Plan(int version,String culture,int tier,long seed,Family family,int size,List<Point> perimeter,
             List<Wall> walls,List<Gate> gates,List<Stair> stairs,List<Point> towers,Box courtyard,
             List<Plot> plots,int wards){
            this(version,culture,tier,seed,family,size,perimeter,walls,gates,stairs,towers,courtyard,plots,wards,null);
        }
    }
    // The guard envelope includes the recessed entry projection. The annex is optional;
    // both it and the main hall are solid building reservations before routing.
    record Gallery(Box a,Box b,Point from,Point to,Box span,List<Point> piers) {
    int dx(){return Integer.signum(to.x()-from.x());}int dz(){return Integer.signum(to.z()-from.z());}
    boolean landing(Box box,int x,int z){Point endpoint=box.equals(a)?from:box.equals(b)?to:null;if(endpoint==null)return false;
        int side=box.equals(a)?-1:1;
        for(int j=1;j<=3;j++)if(Math.abs(x-endpoint.x()-side*dx()*j)<=1&&Math.abs(z-endpoint.z()-side*dz()*j)<=1)return box.contains(x,z)&&((x-endpoint.x())*dx()+(z-endpoint.z())*dz())*side>=1;
        return false;
    }
}
record Bailey(Box wall,Point gate,boolean alongX,int keepSide,boolean defenseFirst) {
    Bailey(Box wall,Point gate,boolean alongX,int keepSide){this(wall,gate,alongX,keepSide,false);}
    int along(int x,int z){return alongX?x:z;} int across(int x,int z){return alongX?z:x;}
    int offset(int x,int z){return along(x,z)-along(gate.x(),gate.z());}
    boolean opening(int x,int z){return Math.abs(offset(x,z))<=2;}
    Point point(int u,int v){return alongX?new Point(gate.x()+u,gate.z()+v):new Point(gate.x()+v,gate.z()+u);}
    int halfWidth(){return (alongX?wall.d():wall.w())/2;}
    Box gatehouse(){return alongX?new Box(gate.x()-5,gate.z()-3,11,7):new Box(gate.x()-3,gate.z()-5,7,11);}
    boolean solid(int x,int z){return (wall.contains(x,z)||gatehouse().contains(x,z))&&!opening(x,z);}
}
record SharedRoom(Box parent,Box room,Point door,int dx,int dz){
    Point point(int u,int v){return new Point(door.x()+dx*v-dz*u,door.z()+dz*v+dx*u);}
    boolean landing(int x,int z){int u=(x-door.x())*(-dz)+(z-door.z())*dx,v=(x-door.x())*dx+(z-door.z())*dz;return Math.abs(u)<=1&&v>=-4&&v<=-1&&parent.contains(x,z);}
}
enum Archetype { GARRISON, ROYAL_RESIDENCE, TRADE_TOWN, INNER_WARD, BALANCED }
static Archetype intendedArchetype(long seed){return switch(Math.floorMod(seed,4)){case 0->Archetype.GARRISON;case 1->Archetype.ROYAL_RESIDENCE;case 2->Archetype.TRADE_TOWN;default->Archetype.INNER_WARD;};}
static Archetype archetype(Plan p){if(p.authored()==null)return Archetype.BALANCED;var q=p.courtyard();return switch(intendedArchetype(p.seed())){
case GARRISON->q.w()==13&&q.d()==9?Archetype.GARRISON:Archetype.BALANCED;
case ROYAL_RESIDENCE->q.w()==11&&q.d()==11?Archetype.ROYAL_RESIDENCE:Archetype.BALANCED;
case TRADE_TOWN->q.w()==9&&q.d()==13?Archetype.TRADE_TOWN:Archetype.BALANCED;
case INNER_WARD->p.authored().bailey()!=null?Archetype.INNER_WARD:Archetype.BALANCED;
case BALANCED->Archetype.BALANCED;};}
static CottageUse[] cottageProgram(Archetype type){return switch(type){
case GARRISON->new CottageUse[]{CottageUse.HOUSE,CottageUse.WORKSHOP,CottageUse.STOREHOUSE,CottageUse.HOUSE,CottageUse.WORKSHOP,CottageUse.STOREHOUSE,CottageUse.STABLE,CottageUse.BAKERY};
case ROYAL_RESIDENCE->new CottageUse[]{CottageUse.HOUSE,CottageUse.HOUSE,CottageUse.HOUSE,CottageUse.HOUSE,CottageUse.BAKERY,CottageUse.HOUSE,CottageUse.STOREHOUSE,CottageUse.WORKSHOP};
case TRADE_TOWN->new CottageUse[]{CottageUse.HOUSE,CottageUse.BAKERY,CottageUse.WORKSHOP,CottageUse.STOREHOUSE,CottageUse.BAKERY,CottageUse.WORKSHOP,CottageUse.HOUSE,CottageUse.STOREHOUSE};
case INNER_WARD->new CottageUse[]{CottageUse.HOUSE,CottageUse.HOUSE,CottageUse.STOREHOUSE,CottageUse.WORKSHOP,CottageUse.HOUSE,CottageUse.STOREHOUSE,CottageUse.BAKERY,CottageUse.STABLE};
case BALANCED->new CottageUse[]{CottageUse.HOUSE,CottageUse.HOUSE,CottageUse.WORKSHOP,CottageUse.BAKERY,CottageUse.HOUSE,CottageUse.STOREHOUSE,CottageUse.HOUSE,CottageUse.STABLE};};}
enum CottageUse { HOUSE, WORKSHOP, STOREHOUSE, BAKERY, STABLE }
record Cottage(Box bounds,Point door,int dx,int dz,CottageUse use){
    Point point(int u,int v){return new Point(door.x()+dx*v-dz*u,door.z()+dz*v+dx*u);}
    Point approach(){return point(0,-2); }
    int depth(){return dx!=0?bounds.w():bounds.d();}
    int roof(int u,int v){return switch(use){case HOUSE,WORKSHOP->6-Math.abs(u);case BAKERY->6-Math.abs(u)/2;case STOREHOUSE->5-Math.abs(u)/2;case STABLE->5;};}
    boolean shares(Cottage b){return use==CottageUse.HOUSE&&b.use==CottageUse.HOUSE&&depth()==b.depth()&&dx==b.dx&&dz==b.dz&&(door.x()-b.door.x())*dx+(door.z()-b.door.z())*dz==0&&Math.abs((door.x()-b.door.x())*(-dz)+(door.z()-b.door.z())*dx)==4;}
    boolean partyWall(List<Cottage> all,int x,int z){return all.stream().anyMatch(b->b!=this&&shares(b)&&b.bounds.contains(x,z));}
    Cottage withUse(CottageUse role){int len=role==CottageUse.STOREHOUSE||role==CottageUse.BAKERY?5:7;var end=point(2,len-1);var start=point(-2,0);return new Cottage(new Box(Math.min(start.x(),end.x()),Math.min(start.z(),end.z()),Math.abs(end.x()-start.x())+1,Math.abs(end.z()-start.z())+1),door,dx,dz,role);}
}
record Authored(int guardSide,int guardSpan,Box guard,Box hall,Box annex,Box courtExtension,Gallery gallery,Bailey bailey,SharedRoom shared,List<Cottage> cottages) {
    Authored {cottages=List.copyOf(cottages);}
    Authored(int guardSide,int guardSpan,Box guard,Box hall,Box annex,Box courtExtension,Gallery gallery,Bailey bailey,SharedRoom shared){this(guardSide,guardSpan,guard, hall,annex,courtExtension,gallery,bailey,shared,List.of());}
    Authored(int guardSide,int guardSpan,Box guard,Box hall,Box annex,Box courtExtension,Gallery gallery){this(guardSide,guardSpan,guard,hall,annex,courtExtension,gallery,null,null);}
    Authored(int guardSide,int guardSpan,Box guard,Box hall,Box annex,Box courtExtension,Gallery gallery,Bailey bailey){this(guardSide,guardSpan,guard,hall,annex,courtExtension,gallery,bailey,null);}
}
    static boolean overlaps(Box a,Box b){
        return a.x()<b.endX()&&b.x()<a.endX()&&a.z()<b.endZ()&&b.z()<a.endZ();
    }
    static Box padded(Box a,int p){return new Box(a.x()-p,a.z()-p,a.w()+2*p,a.d()+2*p);}
    static Plan generateArchitectureFirst(long seed){
        Family[] choices={Family.COURTYARD,Family.RIDGE,Family.POLYGON,Family.OFFSET,Family.GATEHOUSE,Family.STEPPED};
        Family family=choices[new Random(mix(seed^0x765d5L)).nextInt(choices.length)];
        // One outline and one packing pass, not a search over completed forts.
Archetype intent=intendedArchetype(seed);boolean defenseFirst=intent==Archetype.INNER_WARD||Math.floorMod(seed,3)!=0;
Plan p=selectCompactPlan(seed,family,defenseFirst,intent);
if(p==null||!architectureReady(p))p=selectCompactPlan(seed,family,false,intent);
if(p==null||!architectureReady(p)){boolean old=Math.floorMod(seed,3)!=0;p=selectCompactPlan(seed,family,old,Archetype.BALANCED);if(old&&(p==null||!architectureReady(p)))p=selectCompactPlan(seed,family,false,Archetype.BALANCED);}
        if(p==null)throw new IllegalStateException("architecture packing failed: "+family);
        // Try local interface positions, not alternate seeds or full block-generation attempts.
        // An unsuitable site retains the original standalone plan rather than a fake bridge.
return addCottages(addSharedRoom(addBailey(p)));
}
static boolean architectureReady(Plan p){var r=HoldCirculationPlan.connect(p);if(r==null)return false;try{var c=HoldCompositionV2.composeArchitectureFirst(r);HoldSpatialPlan.solve(c,6);return true;}catch(IllegalStateException e){return false;}}
static Plan selectCompactPlan(long seed,Family family,boolean defenseFirst,Archetype type){
var builder=new Builder("woodland_ranger",2,seed,family,mix(seed),6,true);builder.earlyDefense=defenseFirst;builder.archetype=type;var p=builder.build();if(p==null)return null;
        for(Gallery gallery:builder.galleryCandidates()){
    var a=p.authored();var candidate=new Plan(p.version(),p.culture(),p.tier(),p.seed(),p.family(),p.size(),p.perimeter(),p.walls(),p.gates(),p.stairs(),p.towers(),p.courtyard(),p.plots(),p.wards(),new Authored(a.guardSide(),a.guardSpan(),a.guard(),a.hall(),a.annex(),a.courtExtension(),gallery,a.bailey()));
    var shifted=defensiveMargin(candidate);if(architectureReady(shifted))return shifted;
        }
return defensiveMargin(p);
    }
    // The 89-block authored design area stays centered at the same world origin.
    // Export a symmetric eight-block construction margin around it so the full
    // tower, exterior battlements and gate apron are never clipped by the volume.
    static Point shift(Point p,int d){return new Point(p.x()+d,p.z()+d);}
    static Box shift(Box b,int d){return b==null?null:new Box(b.x()+d,b.z()+d,b.w(),b.d());}
    static Gallery shift(Gallery g,int d){return g==null?null:new Gallery(shift(g.a(),d),shift(g.b(),d),shift(g.from(),d),shift(g.to(),d),shift(g.span(),d),g.piers().stream().map(p->shift(p,d)).toList());}
static Plan defensiveMargin(Plan p){
    int d=8;var a=p.authored();var authored=new Authored(a.guardSide(),a.guardSpan(),shift(a.guard(),d),shift(a.hall(),d),shift(a.annex(),d),shift(a.courtExtension(),d),shift(a.gallery(),d),a.bailey()==null?null:new Bailey(shift(a.bailey().wall(),d),shift(a.bailey().gate(),d),a.bailey().alongX(),a.bailey().keepSide(),a.bailey().defenseFirst()));
        return new Plan(p.version(),p.culture(),p.tier(),p.seed(),p.family(),p.size()+2*d,
            p.perimeter().stream().map(q->shift(q,d)).toList(),p.walls().stream().map(w->new Wall(shift(w.a(),d),shift(w.b(),d),w.inner())).toList(),
            p.gates().stream().map(g->new Gate(shift(g.threshold(),d),shift(g.approach(),d),shift(g.otherSide(),d),g.inner(),g.width(),shift(g.reserve(),d),shift(g.otherReserve(),d))).toList(),
            p.stairs().stream().map(s->new Stair(shift(s.wall(),d),shift(s.foot(),d),shift(s.reserve(),d))).toList(),p.towers().stream().map(q->shift(q,d)).toList(),shift(p.courtyard(),d),
            p.plots().stream().map(q->new Plot(q.role(),shift(q.bounds(),d),q.ward(),shift(q.entrance(),d),shift(q.landing(),d),q.floors())).toList(),p.wards(),authored);
}
// A straight cross-wall must join the existing outer perimeter at both ends,
// separate the keep from the outer gate, and avoid all previously authored volumes.
static Plan withCottages(Plan p,List<Cottage> cottages){var a=p.authored();return new Plan(p.version(),p.culture(),p.tier(),p.seed(),p.family(),p.size(),p.perimeter(),p.walls(),p.gates(),p.stairs(),p.towers(),p.courtyard(),p.plots(),p.wards(),new Authored(a.guardSide(),a.guardSpan(),a.guard(),a.hall(),a.annex(),a.courtExtension(),a.gallery(),a.bailey(),a.shared(),cottages));}
static Plan addCottages(Plan p){
    var a=p.authored();int n=p.size();var route=HoldCirculationPlan.connect(p);if(route==null)return p;
    HoldCompositionV2.Plan base;try{base=HoldCompositionV2.composeArchitectureFirst(route);HoldSpatialPlan.solve(base,6);}catch(IllegalStateException e){return p;}
    var owner=base.owner();BitSet roads=route.main();roads.or(route.secondary());roads.or(route.gatePassages());roads.or(route.stairApproaches());
    List<Box> forbidden=new ArrayList<>();for(var c:base.courts())forbidden.add(padded(c.bounds(),1));
    for(var plot:p.plots())forbidden.add(padded(plot.landing(),1));
    forbidden.add(padded(a.guard(),3));forbidden.add(padded(p.gates().getFirst().reserve(),9));
    if(a.gallery()!=null)forbidden.add(padded(a.gallery().span(),2));if(a.bailey()!=null){forbidden.add(padded(a.bailey().wall(),3));forbidden.add(padded(a.bailey().gatehouse(),3));}if(a.shared()!=null)forbidden.add(padded(a.shared().room(),2));
    for(var st:p.stairs())forbidden.add(new Box(Math.min(st.wall().x(),st.foot().x())-4,Math.min(st.wall().z(),st.foot().z())-4,Math.abs(st.wall().x()-st.foot().x())+9,Math.abs(st.wall().z()-st.foot().z())+9));
    for(var t:p.towers())forbidden.add(new Box(t.x()-8,t.z()-8,17,17));
    record Candidate(Cottage room,int score){}var options=new ArrayList<Candidate>();
    for(int z=6;z<n-6;z++)for(int x=6;x<n-6;x++)for(int[] d:HoldSpatialPlan.DIR){int dx=d[0],dz=d[1];
        int accessDistance=99;for(int distance=1;distance<=7;distance++){int xx=x-dx*distance,zz=z-dz*distance;if(xx<2||zz<2||xx>=n-2||zz>=n-2||owner[zz*n+xx]!=0)break;if(roads.get(zz*n+xx)){accessDistance=distance;break;}}
        if(accessDistance==99)continue;
        Box room=new Box(x+Math.min(0,dx*6)-Math.abs(dz)*2,z+Math.min(0,dz*6)-Math.abs(dx)*2,dx!=0?7:5,dz!=0?7:5);
        if(room.x()<5||room.z()<5||room.endX()>n-5||room.endZ()>n-5||forbidden.stream().anyMatch(q->overlaps(q,room)))continue;
        boolean ok=true;for(int zz=room.z();zz<room.endZ()&&ok;zz++)for(int xx=room.x();xx<room.endX()&&ok;xx++){
            if(roads.get(zz*n+xx))ok=false;
            for(int v=-2;v<=2;v++)for(int u=-2;u<=2;u++)if(owner[(zz+v)*n+xx+u]!=0)ok=false;
            for(int v=-4;v<=4;v++)for(int u=-4;u<=4;u++)if(!contains(p.perimeter(),xx+u,zz+v))ok=false;
        }
        if(!ok)continue;Point mid=room.center();int score=accessDistance*6+Math.abs(mid.x()-p.courtyard().center().x())+Math.abs(mid.z()-p.courtyard().center().z());
        options.add(new Candidate(new Cottage(room,new Point(x,z),dx,dz,CottageUse.HOUSE),score));
    }
    List<Cottage> chosen=new ArrayList<>();Plan result=p;
    Point trade=p.gates().getFirst().approach(),residential=p.plots().getFirst().bounds().center();
CottageUse[] program=cottageProgram(archetype(p));
    for(int slot=0;slot<program.length;slot++){
      CottageUse use=program[slot];int tried=0;var previous=List.copyOf(chosen);
      var ranked=options.stream().sorted(Comparator.comparingInt(option->{var c=option.room().withUse(use);Point mid=c.bounds().center();Point focus=use==CottageUse.HOUSE?residential:trade;
        int score=option.score()+2*(Math.abs(mid.x()-focus.x())+Math.abs(mid.z()-focus.z()));
        if(use==CottageUse.HOUSE){if(previous.stream().anyMatch(c::shares))score-=120;else if(previous.stream().anyMatch(q->q.use()==use&&Math.abs(mid.x()-q.bounds().center().x())+Math.abs(mid.z()-q.bounds().center().z())<=18))score-=20;}
        else if(previous.stream().anyMatch(q->q.use()!=CottageUse.HOUSE&&Math.abs(mid.x()-q.bounds().center().x())+Math.abs(mid.z()-q.bounds().center().z())<=18))score-=25;
        return score;})).toList();
      for(var option:ranked){var c=option.room().withUse(use);if(chosen.stream().anyMatch(q->!q.shares(c)&&overlaps(padded(q.bounds(),2),c.bounds())||q.bounds().contains(c.approach().x(),c.approach().z())||c.bounds().contains(q.approach().x(),q.approach().z())))continue;
        if(++tried>64)break;var rooms=new ArrayList<>(chosen);rooms.add(c);var candidate=withCottages(p,rooms);var next=HoldCirculationPlan.connect(candidate);if(next==null)continue;
        // Keep the actual primary route and mass ownership intact, not just reachable.
        var nextRoads=next.main();nextRoads.or(next.secondary());var required=route.main();required.or(route.secondary());required.andNot(nextRoads);if(!required.isEmpty()||!route.main().equals(next.main()))continue;
        try{var composition=HoldCompositionV2.composeArchitectureFirst(next);if(!base.masses().equals(composition.masses())||!base.connections().equals(composition.connections())||!base.courts().equals(composition.courts()))continue;chosen=rooms;result=candidate;break;}catch(IllegalStateException e){/* try another local street-front lot */}
      }
    }
    return result;
}
static Plan addBailey(Plan p){
    var a=p.authored();if(a.bailey()!=null)return p;var keep=p.plots().getFirst().bounds();var entrance=p.gates().getFirst().threshold();int n=p.size();
    List<Box> forbidden=new ArrayList<>();for(var q:p.plots()){forbidden.add(padded(q.bounds(),2));forbidden.add(padded(q.landing(),1));}
    forbidden.add(padded(a.guard(),3));forbidden.add(padded(p.courtyard(),1));forbidden.add(padded(a.courtExtension(),1));
    if(a.annex()!=null)forbidden.add(padded(a.annex(),2));if(a.gallery()!=null)forbidden.add(padded(a.gallery().span(),2));
    for(var s:p.stairs())forbidden.add(new Box(Math.min(s.wall().x(),s.foot().x())-4,Math.min(s.wall().z(),s.foot().z())-4,Math.abs(s.wall().x()-s.foot().x())+9,Math.abs(s.wall().z()-s.foot().z())+9));
    for(var t:p.towers())forbidden.add(new Box(t.x()-7,t.z()-7,15,15));
    forbidden.add(padded(p.gates().getFirst().reserve(),9));
    record Candidate(Bailey value,int score){} List<Candidate> candidates=new ArrayList<>();
    for(boolean alongX:new boolean[]{true,false})for(int v=12;v<n-12;v++)for(int half:new int[]{2,1}){
        int kc=alongX?keep.center().z():keep.center().x(),ec=alongX?entrance.z():entrance.x();int side=Integer.signum(kc-v);
        if(side==0||side==Integer.signum(ec-v)||Math.abs(kc-v)<12||Math.abs(ec-v)<12)continue;
        int lo=n,hi=-1;for(int u=0;u<n;u++)if(contains(p.perimeter(),alongX?u:v,alongX?v:u)){lo=Math.min(lo,u);hi=Math.max(hi,u);}
        if(hi-lo<24)continue;
        boolean straight=true;for(int dv=-half;dv<=half;dv++)for(int u=lo;u<=hi;u++)if(!contains(p.perimeter(),alongX?u:v+dv,alongX?v+dv:u))straight=false;
        if(!straight)continue;
        Box wall=alongX?new Box(lo,v-half,hi-lo+1,2*half+1):new Box(v-half,lo,2*half+1,hi-lo+1);
        if(forbidden.stream().anyMatch(q->overlaps(q,wall)))continue;
        for(int u=lo+10;u<=hi-10;u++){
            Point gate=alongX?new Point(u,v):new Point(v,u);Bailey b=new Bailey(wall,gate,alongX,side);
            Box approach=alongX?new Box(u-3,v-6,7,13):new Box(v-6,u-3,13,7);
            if(forbidden.stream().anyMatch(q->overlaps(q,approach)||overlaps(q,padded(b.gatehouse(),1))))continue;
            int score=Math.abs(u-(alongX?keep.center().x():keep.center().z()))+Math.abs(kc-v)+(2-half)*20;
            candidates.add(new Candidate(b,score));
        }
    }
    for(var c:candidates.stream().sorted(Comparator.comparingInt(Candidate::score)).limit(48).toList()){
        var b=c.value();var q=new Plan(p.version(),p.culture(),p.tier(),p.seed(),p.family(),n,p.perimeter(),p.walls(),p.gates(),p.stairs(),p.towers(),p.courtyard(),p.plots(),p.wards(),new Authored(a.guardSide(),a.guardSpan(),a.guard(),a.hall(),a.annex(),a.courtExtension(),a.gallery(),b));
        if(architectureReady(q))return q;
    }
    return p;
}
// Reserve a genuine attached ground-floor room, with the keep's facade as
// its common wall. No duplicate facade, and no existing gallery is removed.
static Plan addSharedRoom(Plan p){
    var a=p.authored();Box parent=p.plots().getFirst().bounds();int n=p.size();var r=HoldCirculationPlan.connect(p);if(r==null)return p;
    HoldCompositionV2.Plan base;try{base=HoldCompositionV2.composeArchitectureFirst(r);}catch(IllegalStateException e){return p;}
    var occupied=base.owner();var roads=r.main();roads.or(r.secondary());roads.or(r.stairApproaches());roads.or(r.gatePassages());
    List<Box> forbidden=new ArrayList<>();for(var plot:p.plots())forbidden.add(padded(plot.landing(),1));
    for(var court:base.courts())forbidden.add(court.bounds());forbidden.add(padded(a.hall(),3));forbidden.add(padded(a.guard(),2));if(a.gallery()!=null)forbidden.add(padded(a.gallery().span(),1));if(a.bailey()!=null){forbidden.add(padded(a.bailey().wall(),1));forbidden.add(padded(a.bailey().gatehouse(),1));}
    if(a.annex()!=null)forbidden.add(padded(a.annex(),3));
    for(var t:p.towers())forbidden.add(new Box(t.x()-7,t.z()-7,15,15));
    for(var st:p.stairs())forbidden.add(new Box(Math.min(st.wall().x(),st.foot().x())-3,Math.min(st.wall().z(),st.foot().z())-3,Math.abs(st.wall().x()-st.foot().x())+7,Math.abs(st.wall().z()-st.foot().z())+7));
    record Candidate(SharedRoom room,int score){}List<Candidate> candidates=new ArrayList<>();
    for(int[] d:new int[][]{{1,0},{-1,0},{0,1},{0,-1}}){int dx=d[0],dz=d[1],longSide=dx!=0?parent.d():parent.w();
        for(int off=4;off<=longSide-5;off++){
            Point door=new Point(dx==1?parent.endX()-1:dx==-1?parent.x():parent.x()+off,dz==1?parent.endZ()-1:dz==-1?parent.z():parent.z()+off);
            for(int depth:new int[]{7,5}){
                Point a0=new Point(door.x()+dx+dz*3,door.z()+dz-dx*3),a1=new Point(door.x()+dx*depth-dz*3,door.z()+dz*depth+dx*3);
                Box room=new Box(Math.min(a0.x(),a1.x()),Math.min(a0.z(),a1.z()),Math.abs(a0.x()-a1.x())+1,Math.abs(a0.z()-a1.z())+1);
                if(forbidden.stream().anyMatch(q->overlaps(q,room)))continue;
                boolean ok=true;for(int z=room.z();z<room.endZ();z++)for(int x=room.x();x<room.endX();x++){
                    if(x<5||z<5||x>=n-5||z>=n-5||occupied[z*n+x]!=0||roads.get(z*n+x))ok=false;
                    for(int zz=z-2;zz<=z+2;zz++)for(int xx=x-2;xx<=x+2;xx++)if(!parent.contains(xx,zz)&&occupied[zz*n+xx]!=0)ok=false;
                    for(int zz=z-3;zz<=z+3;zz++)for(int xx=x-3;xx<=x+3;xx++)if(!contains(p.perimeter(),xx,zz))ok=false;
                }
                if(!ok)continue;
                SharedRoom shared=new SharedRoom(parent,room,door,dx,dz);if(a.gallery()!=null&&(shared.room().contains(a.gallery().from().x(),a.gallery().from().z())||shared.room().contains(a.gallery().to().x(),a.gallery().to().z())))continue;
                int score=Math.abs(off-longSide/2)+(7-depth)*3;candidates.add(new Candidate(shared,score));
            }
        }
    }
    for(var candidate:candidates.stream().sorted(Comparator.comparingInt(Candidate::score)).limit(24).toList()){
        var room=candidate.room();var q=new Plan(p.version(),p.culture(),p.tier(),p.seed(),p.family(),n,p.perimeter(),p.walls(),p.gates(),p.stairs(),p.towers(),p.courtyard(),p.plots(),p.wards(),new Authored(a.guardSide(),a.guardSpan(),a.guard(),a.hall(),a.annex(),a.courtExtension(),a.gallery(),a.bailey(),room));
        var route=HoldCirculationPlan.connect(q);if(route==null)continue;
        try{var c=HoldCompositionV2.composeArchitectureFirst(route);boolean ok=true;var owners=c.owner();for(int z=room.room().z();z<room.room().endZ();z++)for(int x=room.room().x();x<room.room().endX();x++)if(owners[z*n+x]!=0)ok=false;else for(int zz=z-2;zz<=z+2;zz++)for(int xx=x-2;xx<=x+2;xx++)if(!parent.contains(xx,zz)&&owners[zz*n+xx]!=0)ok=false;
            if(ok){HoldSpatialPlan.solve(c,6);return q;}
        }catch(IllegalStateException e){/* another local interface is possible */}
    }
    return p;
    }
    static List<Family> families(int tier){return switch(tier){
        case 1->List.of(Family.WATCHPOST,Family.COURTYARD,Family.RIDGE,Family.GATEHOUSE,Family.POLYGON);
        case 2->List.of(Family.COURTYARD,Family.RIDGE,Family.GATEHOUSE,Family.OFFSET,Family.POLYGON,Family.SPLIT_WARD);
        case 3->List.of(Family.COURTYARD,Family.OFFSET,Family.RIDGE,Family.POLYGON,Family.SPLIT_WARD,Family.CONCENTRIC,Family.RING,Family.STEPPED);
        case 4->List.of(Family.COURTYARD,Family.OFFSET,Family.POLYGON,Family.SPLIT_WARD,Family.CONCENTRIC,Family.RING,Family.STEPPED);
        default->throw new IllegalArgumentException("Tier 1-4 required");};}
    private static int weight(String culture,Family f){return switch(culture){
        case "dwarven"->switch(f){case GATEHOUSE,CONCENTRIC,STEPPED->4;case POLYGON,OFFSET->2;default->1;};
        case "elvish","woodland_ranger"->switch(f){case POLYGON,RING,STEPPED,RIDGE->4;case COURTYARD->2;default->1;};
        case "desert_sultanate"->switch(f){case COURTYARD,CONCENTRIC,SPLIT_WARD->4;case RING->2;default->1;};
        case "orcish","undead","demon"->switch(f){case OFFSET,GATEHOUSE,POLYGON,STEPPED->4;case SPLIT_WARD->2;default->1;};
        default->switch(f){case COURTYARD,RIDGE,SPLIT_WARD,WATCHPOST->3;default->1;};};}
    static long seed(String culture,String dimension,int x,int z,int tier){
        return mix(((long)x<<32)^(z&0xffffffffL)^mix(dimension.hashCode())^mix(culture.hashCode())^mix(tier));
    }
    private static long mix(long n){n=(n^(n>>>30))*0xbf58476d1ce4e5b9L;n=(n^(n>>>27))*0x94d049bb133111ebL;return n^(n>>>31);}
    static Plan generate(String culture,int tier,long seed){
        var choices=families(tier);Random r=new Random(seed);int n=0;for(Family f:choices)n+=weight(culture,f);
        int draw=r.nextInt(n);for(Family f:choices){draw-=weight(culture,f);if(draw<0)return generate(culture,tier,seed,f);}
        throw new AssertionError();
    }
    static Plan generate(String culture,int tier,long seed,Family family){return generate(culture,tier,seed,family,4);}
    static Plan generate(String culture,int tier,long seed,Family family,int rise){
        if(!families(tier).contains(family))throw new IllegalArgumentException("Family not available at tier");
        for(int attempt=0;attempt<16;attempt++){
            Builder b=new Builder(culture,tier,seed,family,mix(seed+attempt*0x9e3779b97f4a7c15L),rise);
            Plan p=b.build();if(p!=null)return p;
        }
        throw new IllegalStateException("No valid abstract layout: "+tier+" "+family+" seed="+seed);
    }
    static boolean contains(List<Point> poly,int x,int z){
        boolean in=false;double px=x+.5,pz=z+.5;
        for(int i=0,j=poly.size()-1;i<poly.size();j=i++){
            Point a=poly.get(i),b=poly.get(j);
            if((a.z>pz)!=(b.z>pz)&&px<(double)(b.x-a.x)*(pz-a.z)/(b.z-a.z)+a.x)in=!in;
        }return in;
    }
    private static final class Builder {
        final String culture;final int tier,n,c,rise;final long seed;final Family family;final Random r;
        final boolean[] blocked,inside;final int[] zone;
        final List<Wall> walls=new ArrayList<>();final List<Gate> gates=new ArrayList<>();
        final List<Stair> stairs=new ArrayList<>();final List<Point> towers=new ArrayList<>();final List<Plot> plots=new ArrayList<>();
        List<Point> poly;Box court;int wards=1;
        final boolean authored;
        Box guardEnvelope,hallMain,hallAnnex,courtExtension;
boolean earlyDefense;Bailey earlyBailey;Archetype archetype=Archetype.BALANCED;
        int guardSide,guardSpan;
        Builder(String culture,int tier,long seed,Family family,long attempt,int rise){
            this(culture,tier,seed,family,attempt,rise,false);
        }
        Builder(String culture,int tier,long seed,Family family,long attempt,int rise,boolean authored){this.authored=authored;this.rise=rise;this.culture=culture;this.tier=tier;this.seed=seed;this.family=family;
            n=new int[]{0,41,89,137,185}[tier];c=n/2;r=new Random(attempt);blocked=new boolean[n*n];inside=new boolean[n*n];zone=new int[n*n];}
        int at(int x,int z){return z*n+x;}
        boolean bounds(int x,int z){return x>=0&&z>=0&&x<n&&z<n;}
        Point p(int x,int z){return new Point(x,z);}
        Box centered(Point p,int w,int d){return new Box(p.x-w/2,p.z-d/2,w,d);}
        void reserve(Box b,int pad){for(int z=Math.max(0,b.z-pad);z<Math.min(n,b.endZ()+pad);z++)for(int x=Math.max(0,b.x-pad);x<Math.min(n,b.endX()+pad);x++)blocked[at(x,z)]=true;}
        boolean fit(Box b,int ward){if(b.x<0||b.z<0||b.endX()>n||b.endZ()>n)return false;
            for(int z=b.z;z<b.endZ();z++)for(int x=b.x;x<b.endX();x++)if(blocked[at(x,z)]||(ward>=0&&zone[at(x,z)]!=ward))return false;return true;}
        List<Point> outline(){
            int a=2+r.nextInt(tier==1?2:5),b=2+r.nextInt(tier==1?2:5),e=n-2-r.nextInt(tier==1?2:5),f=n-2-r.nextInt(tier==1?2:5);
            int k=tier==1?4+r.nextInt(3):n/9+r.nextInt(n/12);int k2=family==Family.RING?k:k/2+r.nextInt(Math.max(1,k/2));
            return switch(family){
                case WATCHPOST->List.of(p(a+1,b),p(e-1,b),p(e-1,f-3),p(a+1,f-3));
                case RIDGE->{if(r.nextBoolean()){a+=n/8;e-=n/8;}else{b+=n/8;f-=n/8;}yield List.of(p(a,b),p(e,b),p(e,f),p(a,f));}
                case POLYGON,RING->List.of(p(a+k,b),p(e-k2,b),p(e,b+k2),p(e,f-k),p(e-k,f),p(a+k2,f),p(a,f-k2),p(a,b+k));
                case STEPPED->List.of(p(a,b),p(e-k,b),p(e-k,b+k),p(e,b+k),p(e,f),p(a+k,f),p(a+k,f-k),p(a,f-k));
                case OFFSET->List.of(p(a,b),p(e,b),p(e,f-k),p(e-k,f),p(a,f),p(a,b+k2));
                default->List.of(p(a,b),p(e,b),p(e,f),p(a,f));};
        }
        void addWall(Point a,Point b,boolean inner){walls.add(new Wall(a,b,inner));}
        void ring(List<Point> ps,boolean inner){for(int i=0;i<ps.size();i++)addWall(ps.get(i),ps.get((i+1)%ps.size()),inner);}
boolean perimeterSafe(int x,int z){return perimeterSafe(x,z,GAP);}
boolean perimeterSafe(int x,int z,int gap){for(int dz=-gap;dz<=gap;dz++)for(int dx=-gap;dx<=gap;dx++)if(!bounds(x+dx,z+dz)||!inside[at(x+dx,z+dz)])return false;return true;}
        Box guardBox(Point threshold,int ix,int iz,int side,int span){
            Point a=p(threshold.x()+iz*side*3+ix*3,threshold.z()-ix*side*3+iz*3);
            Point b=p(threshold.x()+iz*side*(4+span)+ix*9,threshold.z()-ix*side*(4+span)+iz*9);
            return new Box(Math.min(a.x(),b.x()),Math.min(a.z(),b.z()),Math.abs(a.x()-b.x())+1,Math.abs(a.z()-b.z())+1);
        }
        boolean guardFits(Box b,Point threshold,int ix,int iz){
            for(int z=b.z();z<b.endZ();z++)for(int x=b.x();x<b.endX();x++){
                if(!bounds(x,z)||!inside[at(x,z)])return false;
                int v=(x-threshold.x())*ix+(z-threshold.z())*iz;
                // The first interior row is allowed next to the curtain on either
                // orientation; still exclude every tower, court and its buffer.
                if(blocked[at(x,z)]&&(v!=3||perimeterSafe(x,z)))return false;
                for(Point t:towers)if(Math.abs(t.x()-x)<=6&&Math.abs(t.z()-z)<=6)return false;
                if(padded(court,1).contains(x,z)||courtExtension!=null&&padded(courtExtension,1).contains(x,z))return false;
            }
            return true;
        }
        boolean gate(Wall wall){
            int dx=Integer.signum(wall.b.x-wall.a.x),dz=Integer.signum(wall.b.z-wall.a.z),len=Math.abs(wall.b.x-wall.a.x)+Math.abs(wall.b.z-wall.a.z);
            if(dx!=0&&dz!=0||len<17)return false;
            int shift=(len-15)/8,offset=len/2+(shift>0?r.nextInt(2*shift+1)-shift:0);
            Point threshold=p(wall.a.x+dx*offset,wall.a.z+dz*offset),approach=p(threshold.x-dz*6,threshold.z+dx*6),other=p(threshold.x+dz*6,threshold.z-dx*6);
            Box pad=centered(approach,5,5),otherPad=wall.inner?centered(other,5,5):null;
            if(!fit(pad,-1)||otherPad!=null&&!fit(otherPad,-1))return false;
            if(authored&&!wall.inner){
                if(offset<17||len-offset<17)return false;
                if(!bounds(threshold.x()+dz*4,threshold.z()-dx*4))return false;
                Box frame = centered(threshold,dx!=0?13:9,dx!=0?9:13);
                int preferred=(mix(seed^0x735L)&1)==0?1:-1;
                Box chosen=null;
                for(int side:new int[]{preferred,-preferred}){
                    for(int span:new int[]{10,8,7,6,5}){
                        Box candidate=guardBox(threshold,-dz,dx,side,span);
                        if(guardFits(candidate,threshold,-dz,dx)){
                            chosen=candidate;guardSide=side;guardSpan=span;break;
                        }
                    }
                    if(chosen!=null)break;
                }
                if(chosen==null)return false;
                guardEnvelope=chosen;reserve(chosen,2);reserve(frame,2);
            }
            gates.add(new Gate(threshold,approach,other,wall.inner,5,pad,otherPad));reserve(pad,1);
            if(otherPad!=null)reserve(otherPad,1);return true;
        }
        boolean stair(Wall wall){
            int dx=Integer.signum(wall.b.x-wall.a.x),dz=Integer.signum(wall.b.z-wall.a.z),len=Math.abs(wall.b.x-wall.a.x)+Math.abs(wall.b.z-wall.a.z);
            if(dx!=0&&dz!=0||len<15)return false;
            for(int offset:new int[]{len/3,2*len/3, len/2}){
                Point a=p(wall.a.x+dx*offset,wall.a.z+dz*offset),foot=p(a.x-dz*(Math.max(wall.inner?8:6,rise+2)),a.z+dx*(Math.max(wall.inner?8:6,rise+2)));
                Box pad=centered(foot,dx==0?7:5,dx==0?5:7);
                if(!fit(pad,-1))continue;
                if(authored){
                    boolean collision=false;
                    for(Gate g:gates)if(Math.abs(g.threshold().x()-a.x())+Math.abs(g.threshold().z()-a.z())<10)collision=true;
                    for(int j=0;j<=Math.abs(a.x()-foot.x())+Math.abs(a.z()-foot.z());j++)for(int k=-2;k<=2;k++){
                        int x=foot.x+dz*j+dx*k,z=foot.z-dx*j+dz*k;
                        if(guardEnvelope!=null&&guardEnvelope.contains(x,z))collision=true;
                        for(Point t:towers)if(Math.abs(x-t.x())<=4&&Math.abs(z-t.z())<=4)collision=true;
                    }
                    if(collision)continue;
                }
                if(rise>4){
                    int lenRun=Math.abs(a.x-foot.x)+Math.abs(a.z-foot.z);
                    boolean clear=true;for(int j=0;j<lenRun-4;j++)for(int k=-2;k<=2;k++){
                        int x=foot.x+dz*j+dx*k,z=foot.z-dx*j+dz*k;
                        if(!bounds(x,z)||blocked[at(x,z)])clear=false;
                    }if(!clear)continue;
                    for(int j=0;j<lenRun-3;j++)reserve(centered(p(foot.x+dz*j,foot.z-dx*j),5,5),0);
                }
                stairs.add(new Stair(a,foot,pad));reserve(pad,1);return true;
            }return false;
        }
        void internal(){
            if(family==Family.CONCENTRIC){
                int rad=n/3;Box b=new Box(c-rad,c-rad,2*rad,2*rad);
                List<Point> ps=List.of(p(b.x,b.z),p(b.endX(),b.z),p(b.endX(),b.endZ()),p(b.x,b.endZ()));ring(ps,true);wards=2;
                for(int z=0;z<n;z++)for(int x=0;x<n;x++){
                    int q=at(x,z);if(b.contains(x,z))zone[q]=1;
                    if(x>=b.x-3&&x<=b.endX()+3&&z>=b.z-3&&z<=b.endZ()+3&&
                        (Math.abs(x-b.x)<=3||Math.abs(x-b.endX())<=3||Math.abs(z-b.z)<=3||Math.abs(z-b.endZ())<=3))blocked[q]=true;
                }
                gate(walls.get(walls.size()-2));
            }else if(family==Family.SPLIT_WARD){
                int z=c+(tier==2?14:20),left=0,right=n-1;
                while(left<n&&!inside[at(left,z)])left++;while(right>left&&!inside[at(right,z)])right--;
                Wall wall=new Wall(p(left,z),p(right+1,z),true);walls.add(wall);wards=2;
                for(int zz=z;zz<n;zz++)for(int x=0;x<n;x++)zone[at(x,zz)]=1;
                reserve(new Box(left,z,right-left+1,1),3);gate(wall);
            }
        }
        Box entry(Box b,int side){Point mid=b.center();return switch(side){
            case 0->new Box(b.x-2,mid.z-1,2,3);case 1->new Box(b.endX(),mid.z-1,2,3);
            case 2->new Box(mid.x-1,b.z-2,3,2);default->new Box(mid.x-1,b.endZ(),3,2);};}
        Box landing(Box b,int ward){
            // Prefer the side facing the central court, but require an actual clear floor reservation.
            Box best=null;int dist=Integer.MAX_VALUE;
            for(int side=0;side<4;side++){Box pad=entry(b,side);if(!fit(pad,ward))continue;Point q=pad.center();
                Point goal=authored?court.center():p(c,c);
                int score=Math.abs(q.x-goal.x)+Math.abs(q.z-goal.z);if(score<dist){dist=score;best=pad;}}
            return best;
        }
        Plot plot(Role role,int ward,Point target,int[] dims,int floors){
            Box best=null,bestLanding=null;long bestScore=Long.MAX_VALUE;int bw=dims[0],bd=dims[1];
            boolean fixedHall=authored&&role==Role.GREAT_HALL;
            if(!fixedHall&&r.nextBoolean()){int tmp=bw;bw=bd;bd=tmp;}
            // A summed-area table makes searching every candidate plot cheap and deterministic.
            int stride=n+1;int[] sums=new int[stride*stride];
            for(int z=0;z<n;z++)for(int x=0;x<n;x++){
                int i=(z+1)*stride+x+1;
sums[i]=sums[i-1]+sums[i-stride]-sums[i-stride-1]+(blocked[at(x,z)]||authored&&role!=Role.KEEP&&!perimeterSafe(x,z,5)||ward>=0&&zone[at(x,z)]!=ward?1:0);
            }
            for(int orient=0;orient<(fixedHall?1:2);orient++){
                int ww=orient==0?bw:bd,dd=orient==0?bd:bw;
                for(int z=0;z+dd<=n;z+=2)for(int x=0;x+ww<=n;x+=2){
                    int a=z*stride+x,b=(z+dd)*stride+x+ww;
                    if(sums[b]-sums[z*stride+x+ww]-sums[(z+dd)*stride+x]+sums[a]!=0)continue;
                    Box candidate=new Box(x,z,ww,dd);Point mid=candidate.center();
if(earlyBailey!=null&&role==Role.KEEP){int v0=earlyBailey.alongX()?candidate.z():candidate.x(),v1=earlyBailey.alongX()?candidate.endZ()-1:candidate.endX()-1,gv=earlyBailey.across(earlyBailey.gate().x(),earlyBailey.gate().z());if((v0-gv)*earlyBailey.keepSide()<=earlyBailey.halfWidth()+3||(v1-gv)*earlyBailey.keepSide()<=earlyBailey.halfWidth()+3)continue;}
                    long score=4L*(Math.abs(mid.x-target.x)+Math.abs(mid.z-target.z))+r.nextInt(36);
                    if(score<bestScore){Box pad=landing(candidate,ward);if(pad!=null){bestScore=score;best=candidate;bestLanding=pad;}}
                }
            }
            if(best==null)return null;
            Point mid=best.center();Point entrance=bestLanding.center();
            if(fixedHall){
                hallMain=best;
                // Reserve a lower service wing against a gable before the hall's
                // separation buffer is painted. Never cover its registered entry.
if(archetype==Archetype.ROYAL_RESIDENCE||(mix(seed^0x51aL)&1)==0)for(int side:new int[]{1,-1}){
                    Box wing=new Box(side>0?best.endX():best.x()-7,best.center().z()-3,7,7);
if(fit(wing,ward)&&perimeterSafe(wing.x(),wing.z(),5)&&perimeterSafe(wing.endX()-1,wing.endZ()-1,5)&&perimeterSafe(wing.x(),wing.endZ()-1,5)&&perimeterSafe(wing.endX()-1,wing.z(),5)&&!overlaps(padded(wing,1),bestLanding)){
                        hallAnnex=wing;reserve(wing,GAP);break;
                    }
                }
            }
            reserve(best,GAP);Plot p=new Plot(role,best,zone[at(mid.x,mid.z)],entrance,bestLanding,floors);plots.add(p);return p;
        }
        boolean reserveCourtExtension(){
            // An attached offset yard makes an L-shaped open court; route generation
            // can use its floor, but building packing cannot.
            List<Box> options=new ArrayList<>(List.of(
                new Box(court.endX(),court.z()+3,7,5),
                new Box(court.x()-7,court.z()+1,7,5),
                new Box(court.x()+3,court.endZ(),5,7),
                new Box(court.x()+1,court.z()-7,5,7)));
            Collections.shuffle(options,r);
            for(Box q:options)if(fit(q,-1)){courtExtension=q;reserve(q,1);return true;}
            return false;
        }
        record RankedGallery(Gallery gallery,int cost){}
List<Gallery> galleryCandidates(){
    List<RankedGallery> candidates=new ArrayList<>();
    for(Plot a:plots)for(Plot b:plots){
        if(a==b||a.role()==Role.GREAT_HALL||b.role()==Role.GREAT_HALL||a.role()==Role.WORKSHOP||b.role()==Role.WORKSHOP)continue;
        Box q=a.bounds(),v=b.bounds();
        for(int axis=0;axis<2;axis++){
            int end=axis==0?q.endX():q.endZ(),start=axis==0?v.x():v.z(),gap=start-end;
            if(gap<3||gap>11)continue;
            int lo=Math.max(axis==0?q.z():q.x(),axis==0?v.z():v.x())+3;
            int hi=Math.min(axis==0?q.endZ():q.endX(),axis==0?v.endZ():v.endX())-4;
            for(int lane=lo;lane<=hi;lane++){
                Box span=axis==0?new Box(end,lane-2,gap,5):new Box(lane-2,end,5,gap);
                if(earlyBailey!=null&&(overlaps(padded(span,1),earlyBailey.wall())||overlaps(padded(span,1),earlyBailey.gatehouse())))continue;
                if(overlaps(span,court)||overlaps(span,courtExtension)||overlaps(span,padded(guardEnvelope,2))||hallAnnex!=null&&overlaps(span,padded(hallAnnex,1)))continue;
                boolean ok=true;for(Plot other:plots)if(other!=a&&other!=b&&overlaps(padded(span,1),other.bounds())||overlaps(span,other.landing()))ok=false;
                for(Stair stair:stairs)if(overlaps(padded(span,2),stair.reserve()))ok=false;
                for(Gate gate:gates)if(overlaps(padded(span,5),gate.reserve()))ok=false;
                for(int z=span.z();z<span.endZ();z++)for(int x=span.x();x<span.endX();x++)if(!perimeterSafe(x,z))ok=false;
                if(!ok)continue;
                Point from=axis==0?p(end-1,lane):p(lane,end-1),to=axis==0?p(start,lane):p(lane,start);
                List<Point> piers=new ArrayList<>();
                // Keep a three-wide ground crossing between the bearing pairs.
                int[] bearingRows=gap==3?new int[]{}:gap<=7?new int[]{0,gap-1}:new int[]{0,gap/2,gap-1};
                for(int j:bearingRows)for(int side:new int[]{-2,2})piers.add(axis==0?p(end+j,lane+side):p(lane+side,end+j));
                int preferredGap=(mix(seed^0x87d7L)&1)==0?3:7;
                int cost=Math.abs(gap-preferredGap)*4+Math.abs(lane-(axis==0?q.center().z():q.center().x()))+Math.abs(lane-(axis==0?v.center().z():v.center().x()))+(a.role()==Role.KEEP||b.role()==Role.KEEP?0:20);
                candidates.add(new RankedGallery(new Gallery(q,v,from,to,span,List.copyOf(piers)),cost));
            }
        }
    }
    return candidates.stream().sorted(Comparator.comparingInt(RankedGallery::cost)).limit(64).map(RankedGallery::gallery).toList();
}
 // Reserve a transverse defense line, including its gatehouse and both
 // approaches, before choosing any keep, hall or domestic plot.
void reserveEarlyBailey(){
    var gate=gates.getFirst();Point outer=gate.threshold();int ix=Integer.signum(gate.approach().x()-outer.x()),iz=Integer.signum(gate.approach().z()-outer.z());boolean alongX=iz!=0;int side=alongX?iz:ix;
    int ev=alongX?outer.z():outer.x(),eu=alongX?outer.x():outer.z();
    var forbidden=new ArrayList<Box>();forbidden.add(padded(court,2));forbidden.add(padded(courtExtension,2));forbidden.add(padded(guardEnvelope,3));forbidden.add(padded(gate.reserve(),9));
    for(var st:stairs)forbidden.add(new Box(Math.min(st.wall().x(),st.foot().x())-4,Math.min(st.wall().z(),st.foot().z())-4,Math.abs(st.wall().x()-st.foot().x())+9,Math.abs(st.wall().z()-st.foot().z())+9));
    for(var t:towers)forbidden.add(centered(t,15,15));
    record Candidate(Bailey value,int score){}var options=new ArrayList<Candidate>();
    for(int depth=17;depth<=30;depth++)for(int half:new int[]{2,1}){
        int v=ev+side*depth;if(v<5||v>=n-5)continue;
        int lo=n,hi=-1;for(int u=0;u<n;u++)if(contains(poly,alongX?u:v,alongX?v:u)){lo=Math.min(lo,u);hi=Math.max(hi,u);}
        if(hi-lo<27)continue;boolean straight=true;for(int dv=-half;dv<=half;dv++)for(int u=lo;u<=hi;u++)if(!contains(poly,alongX?u:v+dv,alongX?v+dv:u))straight=false;
        if(!straight)continue;Box wall=alongX?new Box(lo,v-half,hi-lo+1,2*half+1):new Box(v-half,lo,2*half+1,hi-lo+1);
        if(forbidden.stream().anyMatch(q->overlaps(q,wall)))continue;
        for(int u=lo+10;u<=hi-10;u++){
            Point at=alongX?p(u,v):p(v,u);Bailey b=new Bailey(wall,at,alongX,side,true);Box approach=alongX?new Box(u-3,v-6,7,13):new Box(v-6,u-3,13,7);
            if(forbidden.stream().anyMatch(q->overlaps(q,approach)||overlaps(q,padded(b.gatehouse(),1))))continue;
            int clear=0;for(int zz=0;zz<n;zz++)for(int xx=0;xx<n;xx++)if(!blocked[at(xx,zz)]&&(b.across(xx,zz)-v)*side>half+3)clear++;
            if(clear<1400)continue;int desired=eu+((mix(seed^0x79L)&1)==0?9:-9);options.add(new Candidate(b,Math.abs(depth-22)*4+Math.abs(u-desired)+(2-half)*12));
        }
    }
    var chosen=options.stream().min(Comparator.comparingInt(Candidate::score));if(chosen.isEmpty())return;
    earlyBailey=chosen.get().value();reserve(earlyBailey.wall(),2);reserve(earlyBailey.gatehouse(),2);
    Point g=earlyBailey.gate();reserve(earlyBailey.alongX()?new Box(g.x()-3,g.z()-6,7,13):new Box(g.x()-6,g.z()-3,13,7),1);
}
Plan build(){
            poly=outline();ring(poly,false);
            for(int z=0;z<n;z++)for(int x=0;x<n;x++)inside[at(x,z)]=contains(poly,x,z);
            for(int z=0;z<n;z++)for(int x=0;x<n;x++)blocked[at(x,z)]=!perimeterSafe(x,z);
            // Tower reservations use the actual footprint corners, including diagonal ones.
            for(Point v:poly){towers.add(v);reserve(centered(v,tier==1?5:9,tier==1?5:9),1);}
int courtSize=new int[]{0,5,9,13,17}[tier];int cw=courtSize,cd=courtSize;
if(authored)switch(archetype){case GARRISON->cw=13;case ROYAL_RESIDENCE->{cw=11;cd=11;}case TRADE_TOWN->cd=13;default->{}}
court=centered(p(c,c),cw,cd);
            if(authored){
                int shift=6+r.nextInt(3),sign=r.nextBoolean()?1:-1;
                Point off=r.nextBoolean()?p(c+sign*shift,c):p(c,c+sign*shift);
Box shifted=centered(off,cw,cd);
                if(fit(shifted,-1))court=shifted;
            }
            if(!fit(court,-1))return null;
            if(authored&&!reserveCourtExtension())return null;
            reserve(court,1);
            int outer=walls.size();List<Wall> sides=new ArrayList<>(walls);Collections.shuffle(sides,r);
            boolean gate=false;for(Wall w:sides)if(gate(w)){gate=true;break;}if(!gate)return null;
            internal();if(wards==2&&gates.stream().noneMatch(Gate::inner))return null;
            for(Wall w:sides){if(stairs.size()>=(tier==1?1:2))break;stair(w);}if(stairs.size()<(tier==1?1:2))return null;
if(earlyDefense)reserveEarlyBailey();
            if(family==Family.CONCENTRIC){boolean innerStair=false;for(int i=outer;i<walls.size();i++)if(stair(walls.get(i))){innerStair=true;break;}if(!innerStair)return null;}
            Point g=gates.get(0).approach;int dx=Integer.signum(c-g.x),dz=Integer.signum(c-g.z);
            Point target=switch(family){
                case GATEHOUSE->p(g.x+dx*(n/5),g.z+dz*(n/5));
                case OFFSET,STEPPED->p(c+(r.nextBoolean()?1:-1)*n/4,c+(r.nextBoolean()?1:-1)*n/5);
                case SPLIT_WARD->p(c,c-n/4);
                default->p(c+dx*n/5,c+dz*n/5);};
if(earlyBailey!=null){var g2=earlyBailey.gate();int v=earlyBailey.across(g2.x(),g2.z())+earlyBailey.keepSide()*23;target=earlyBailey.alongX()?p(target.x(),Math.clamp(v,16,n-16)):p(Math.clamp(v,16,n-16),target.z());}
            int[] keep=switch(tier){case 1->new int[]{7,9};case 2->new int[]{17,21};case 3->new int[]{23,29};default->new int[]{31,37};};
            keep[0]+=2*r.nextInt(tier==1?2:3);keep[1]+=2*r.nextInt(tier==1?2:3);
            int kw=family==Family.CONCENTRIC?1:family==Family.SPLIT_WARD?0:-1;
            Plot reservedHall=null;
            if(authored){
                // Place the long hall on a court edge first. Reserve its full room
                // schedule before the keep or smaller service buildings are packed.
                Point cc=court.center();
                int hx=r.nextBoolean()?1:-1,hz=r.nextBoolean()?1:-1;
Point hallTarget=p(cc.x()+hx*14,cc.z()+hz*14);
if(archetype==Archetype.ROYAL_RESIDENCE)hallTarget=p(cc.x()+Integer.signum(target.x()-cc.x())*14,cc.z()+Integer.signum(target.z()-cc.z())*14);
if(archetype==Archetype.TRADE_TOWN)hallTarget=p(cc.x()+Integer.signum(cc.x()-g.x())*14,cc.z()+Integer.signum(cc.z()-g.z())*14);
reservedHall=plot(Role.GREAT_HALL,-1,hallTarget,new int[]{19,11},2);
                if(reservedHall==null)return null;
                plots.removeLast(); // keep remains plot zero, as required by downstream planners
            }
            if(plot(Role.KEEP,kw,target,keep,tier)==null)return null;
            if(authored)plots.add(reservedHall);
            Role[] roles={Role.BARRACKS,Role.WORKSHOP,Role.STOREHOUSE,Role.STABLE,Role.GREAT_HALL,Role.ARMORY,Role.MARKET,Role.TRAINING_YARD};
            int count=new int[]{0,2,4,6,8}[tier],required=new int[]{0,1,3,5,7}[tier];
            if(authored)count=3;
            for(int i=0;i<count;i++){
                Role role=roles[i];int[] sizes=switch(tier){case 1->new int[]{7,7};case 2->new int[]{11,13};case 3->new int[]{15,19};default->new int[]{19,23};};
                if(tier>1){sizes[0]+=2*r.nextInt(3);sizes[1]+=2*r.nextInt(3);if(role==Role.GREAT_HALL){sizes[0]+=4;sizes[1]+=6;}else if(role==Role.STABLE||role==Role.STOREHOUSE){sizes[1]+=4;}else if(role==Role.TRAINING_YARD){sizes[0]+=4;sizes[1]+=4;}}
if(authored)sizes=switch(role){case BARRACKS->new int[]{11,13};case WORKSHOP->new int[]{7,9};default->new int[]{11,13};};
                Point seek=p(c+(r.nextBoolean()?1:-1)*(n/5+r.nextInt(n/5)),c+(r.nextBoolean()?1:-1)*(n/5+r.nextInt(n/5)));
                int ward=wards==2?(family==Family.CONCENTRIC?0:i%2):-1;
                if(plot(role,ward,seek,sizes,role==Role.GREAT_HALL||role==Role.BARRACKS&&tier>=3?2:1)==null){
                    if(authored||tier==1&&i==0)return null;
                    if(ward>=0)plot(role,-1,seek,sizes,1);
                }
            }
            if(plots.size()<required+1)return null;
Authored reservation=authored?new Authored(guardSide,guardSpan,guardEnvelope,hallMain,hallAnnex,courtExtension,null,earlyBailey):null;
            return new Plan(VERSION,culture,tier,seed,family,n,List.copyOf(poly),List.copyOf(walls),List.copyOf(gates),List.copyOf(stairs),List.copyOf(towers),court,List.copyOf(plots),wards,reservation);
        }
    }
}
