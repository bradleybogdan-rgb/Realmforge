package com.bannerclaim;

import java.util.*;
import static com.bannerclaim.HoldLayoutPlan.*;

/** V7B.2 read-only architectural composition. Existing reserved roads are immutable.
 * Every added mass is rectangular masonry, an intentional wing, or a registered connection.
 * No block placement, physical heights or biome lookup here. */
final class HoldCompositionV2 {
    static final int VERSION=2;
    enum Type { DETACHED, WALL_INTEGRATED, MONOLITHIC, HYBRID, MULTI_COMPOUND }
    enum Purpose { FRONTIER, MILITARY, ROYAL, TRADE, AGRICULTURAL, MOUNTAIN, COASTAL }
    enum Room { KEEP, BARRACKS, ARMORY, SMITHY, STABLE, GRANARY, GREAT_HALL, MARKET, KITCHEN, CHAMBERS, TREASURY, CHAPEL, STOREHOUSE, GUARDROOM }
    enum Yard { DRILL, SERVICE, REFUGE, CEREMONIAL, GARDEN, STABLE_YARD, MARKET_SQUARE, CIRCULATION, LANDSCAPE }
    enum TowerShape { SQUARE, OCTAGONAL, ROUND, D_SHAPED }
    enum Climate { TEMPERATE, COLD, ARID, TROPICAL, VOLCANIC }
    record Grammar(String massing,String roof,TowerShape tower,String arch,String defenses) {}
    record Materials(String masonry,String timber,String roofing,String paving) {}
    record Mass(int id,Room role,int ward,int floors,Box original,List<Box> wings,int complex) {}
    record Connection(int a,int b,Point from,Point to,boolean wall,boolean elevated,int width,List<Point> centerline) {}
    record Court(Yard role,Box bounds) {}
    record Tower(Point anchor,TowerShape shape,Room use) {}
    record Plan(HoldCirculationPlan.Plan circulation,Type type,Purpose purpose,Grammar grammar,Climate climate,Materials materials,
                List<Mass> masses,List<Connection> connections,List<Court> courts,List<Tower> towers,List<Room> keepRooms, int[] owner,int[] yard,BitSet wallContacts,BitSet overhead,int inside,int built,int used,int score) {
        Plan {owner=owner.clone();yard=yard.clone();wallContacts=(BitSet)wallContacts.clone();overhead=(BitSet)overhead.clone();}
        @Override public int[] owner(){return owner.clone();}
        @Override public int[] yard(){return yard.clone();}
        @Override public BitSet wallContacts(){return (BitSet)wallContacts.clone();}
        @Override public BitSet overhead(){return (BitSet)overhead.clone();}
    }
    static List<Type> types(int tier){return tier<=2?List.of(Type.DETACHED,Type.WALL_INTEGRATED,Type.HYBRID):List.of(Type.values());}
    static Grammar grammar(String culture){return switch(culture){
        case "dwarven"->new Grammar("monumental stepped volumes","low stone vault",TowerShape.SQUARE,"deep angular portal","layered bastions");
        case "elvish"->new Grammar("slender branching wings","high curved gable",TowerShape.OCTAGONAL,"pointed arch","open terraced wards");
        case "woodland_ranger"->new Grammar("asymmetric timber halls","steep long gable",TowerShape.D_SHAPED,"braced timber portal","organic palisades");
        case "desert_sultanate"->new Grammar("courtyard-centered wings","domes and flat terraces",TowerShape.SQUARE,"horseshoe arch","deep gate courts");
        case "orcish"->new Grammar("heavy asymmetric blocks","stepped shed roof",TowerShape.SQUARE,"massive lintel","reinforced approaches");
        case "undead"->new Grammar("narrow vertical wings","steep gothic roof",TowerShape.ROUND,"lancet arch","tall enclosed wards");
        case "demon"->new Grammar("angular projecting wings","jagged spires",TowerShape.OCTAGONAL,"recessed angular arch","successive chokepoints");
        default->new Grammar("long hall and cross wings","steep timber gable",TowerShape.ROUND,"round arch","massed gate towers");};}
    static Materials materials(Climate climate){return switch(climate){
        case COLD->new Materials("stone_bricks/deepslate_bricks","spruce","deepslate_tiles","cobbled_deepslate");
        case ARID->new Materials("sandstone/cut_sandstone","acacia","terracotta","smooth_sandstone");
        case TROPICAL->new Materials("mossy_stone_bricks/andesite","jungle","jungle_stairs","mossy_cobblestone");
        case VOLCANIC->new Materials("blackstone/basalt","crimson","blackstone_tiles","polished_blackstone");
        default->new Materials("stone_bricks/andesite","oak","spruce_stairs","cobblestone");};}
    static Plan generate(String culture,int tier,long seed,Purpose purpose,Climate climate){
        var choices=types(tier);int total=0;int[] weights=new int[choices.size()];
        for(int i=0;i<choices.size();i++){
            Type t=choices.get(i);int w=1;
            if((culture.equals("dwarven")||culture.equals("desert_sultanate"))&&(t==Type.WALL_INTEGRATED||t==Type.MONOLITHIC))w+=4;
            if((culture.equals("elvish")||culture.equals("woodland_ranger"))&&(t==Type.HYBRID||t==Type.MULTI_COMPOUND))w+=4;
            if(purpose==Purpose.ROYAL&&t==Type.MONOLITHIC||purpose==Purpose.MILITARY&&t==Type.WALL_INTEGRATED||purpose==Purpose.TRADE&&t==Type.MULTI_COMPOUND||purpose==Purpose.FRONTIER&&t==Type.DETACHED)w+=4;
            weights[i]=w;total+=w;
        }
        int choice=new Random(seed^0x33faL).nextInt(total);for(int i=0;i<weights.length;i++){choice-=weights[i];if(choice<0)return generate(culture,tier,seed,choices.get(i),purpose,climate);}
        throw new AssertionError();
    }
    static Plan generate(String culture,int tier,long seed,Type type,Purpose purpose,Climate climate){return generate(culture,tier,seed,type,purpose,climate,4);}
    static Plan generate(String culture,int tier,long seed,Type type,Purpose purpose,Climate climate,int rise){
        if(!types(tier).contains(type))throw new IllegalArgumentException("Composition not available for tier");
        Plan best=null;
        for(int i=0;i<24;i++){
            long s=seed+i*0x9e3779b97f4a7c15L;
            try{var route=HoldCirculationPlan.generate(culture,tier,s,rise);
                if(type==Type.MONOLITHIC&&route.layout().wards()>1)continue;
                Plan p=new Builder(route,type,purpose,climate).build();
                if(p!=null&&(best==null||p.score>best.score))best=p;
                if(best!=null&&i>=1)return best;
            }catch(IllegalStateException unavailable){/* bounded retry, no type change */}
        }
        if(best==null)throw new IllegalStateException("No valid composition "+tier+" "+type+" "+seed);
        return best;
    }
    static Plan composeArchitectureFirst(HoldCirculationPlan.Plan route){
        if(route.layout().authored()==null)throw new IllegalArgumentException("missing architectural reservations");
        Plan plan=new Builder(route,Type.WALL_INTEGRATED,Purpose.ROYAL,Climate.TEMPERATE).build();
        if(plan==null)throw new IllegalStateException("no supported defensive wall interface");
        return plan;
    }
    private static final class Builder {
        final HoldCirculationPlan.Plan route;final HoldLayoutPlan.Plan l;final Type type;final Purpose purpose;final Climate climate;
        final int n,tier;final Random r;final int[] owner,yard,parent;final BitSet domain=new BitSet(),wall=new BitSet(),reserved=new BitSet(),tower=new BitSet(),contacts=new BitSet(),overhead=new BitSet(),noOverhead=new BitSet();
        final List<Mass> masses=new ArrayList<>();final List<Connection> links=new ArrayList<>();final List<Court> courts=new ArrayList<>();
        Builder(HoldCirculationPlan.Plan route,Type type,Purpose purpose,Climate climate){this.route=route;l=route.layout();this.type=type;this.purpose=purpose;this.climate=climate;n=l.size();tier=l.tier();r=new Random(l.seed()^0x4f1bbcdcL^type.ordinal()*97L^purpose.ordinal()*257L);owner=new int[n*n];yard=new int[n*n];parent=new int[l.plots().size()+1];for(int i=0;i<parent.length;i++)parent[i]=i;Arrays.fill(yard,-1);}
        int at(int x,int z){return z*n+x;}boolean in(int x,int z){return x>=0&&z>=0&&x<n&&z<n;}
        int dist(Point a,Point b){return Math.abs(a.x()-b.x())+Math.abs(a.z()-b.z());}
        void mark(BitSet b,Box q){for(int z=Math.max(0,q.z());z<Math.min(n,q.endZ());z++)for(int x=Math.max(0,q.x());x<Math.min(n,q.endX());x++)b.set(at(x,z));}
        void line(BitSet b,Point a,Point z,int radius){int x=a.x(),y=a.z(),dx=Math.abs(z.x()-x),dy=-Math.abs(z.z()-y),sx=Integer.signum(z.x()-x),sy=Integer.signum(z.z()-y),e=dx+dy;while(true){mark(b,new Box(x-radius,y-radius,2*radius+1,2*radius+1));if(x==z.x()&&y==z.z())break;int t=2*e;if(t>=dy){e+=dy;x+=sx;}if(t<=dx){e+=dx;y+=sy;}}}
        int root(int k){while(parent[k]!=k)k=parent[k];return k;}
        void union(int a,int b){parent[root(b)]=root(a);}
        void initialize(){
            for(int z=0;z<n;z++)for(int x=0;x<n;x++)if(contains(l.perimeter(),x,z))domain.set(at(x,z));
            for(Wall w:l.walls())line(wall,w.a(),w.b(),1);
            int t=tier==1?2:4;for(Point p:l.towers())mark(tower,new Box(p.x()-t,p.z()-t,2*t+1,2*t+1));
            noOverhead.or(route.gatePassages());noOverhead.or(route.stairApproaches());mark(noOverhead,l.courtyard());
            reserved.or(route.main());reserved.or(route.secondary());reserved.or(route.gatePassages());reserved.or(route.stairApproaches());mark(reserved,l.courtyard());
            for(Gate g:l.gates()){mark(reserved,g.reserve());mark(noOverhead,g.reserve());if(g.otherReserve()!=null){mark(reserved,g.otherReserve());mark(noOverhead,g.otherReserve());}}
            for(Stair s:l.stairs()){mark(reserved,s.reserve());mark(noOverhead,s.reserve());}for(Plot p:l.plots())mark(reserved,p.landing());
            var a=l.authored();
            if(a!=null){
                mark(reserved,padded(a.guard(),2));mark(noOverhead,padded(a.guard(),2));
                var g=l.gates().getFirst();var threshold=g.threshold();
                int ix=Integer.signum(g.approach().x()-threshold.x());
                Box frame=new Box(threshold.x()-(ix==0?9:5),threshold.z()-(ix==0?5:9),ix==0?19:11,ix==0?11:19);
                mark(reserved,frame);mark(noOverhead,frame);
                mark(reserved,a.courtExtension());mark(noOverhead,a.courtExtension());
                if(a.gallery()!=null){mark(reserved,padded(a.gallery().span(),1));mark(noOverhead,a.gallery().span());}
                // Unowned annex reservation guards it until the hall receives its ID.
                if(a.bailey()!=null){mark(reserved,padded(a.bailey().wall(),1));mark(noOverhead,padded(a.bailey().wall(),1));mark(reserved,padded(a.bailey().gatehouse(),1));mark(noOverhead,padded(a.bailey().gatehouse(),1));}
                if(a.shared()!=null){mark(reserved,padded(a.shared().room(),1));mark(noOverhead,padded(a.shared().room(),1));}
                for(var cottage:a.cottages()){mark(reserved,padded(cottage.bounds(),1));mark(noOverhead,padded(cottage.bounds(),1));}
                if(a.annex()!=null)mark(reserved,padded(a.annex(),1));
            }
        }
        Room[] program(int count){Room[] base=switch(purpose){
            case FRONTIER,MILITARY->new Room[]{Room.BARRACKS,Room.STABLE,Room.ARMORY,Room.SMITHY,Room.GRANARY,Room.GUARDROOM,Room.STOREHOUSE,Room.KITCHEN};
            case ROYAL->new Room[]{Room.BARRACKS,Room.GREAT_HALL,Room.KITCHEN,Room.CHAMBERS,Room.CHAPEL,Room.GRANARY,Room.STABLE,Room.STOREHOUSE};
            case TRADE,COASTAL->new Room[]{Room.BARRACKS,Room.STOREHOUSE,Room.MARKET,Room.STABLE,Room.GRANARY,Room.SMITHY,Room.KITCHEN,Room.ARMORY};
            case AGRICULTURAL->new Room[]{Room.BARRACKS,Room.GRANARY,Room.STABLE,Room.STOREHOUSE,Room.KITCHEN,Room.SMITHY,Room.CHAPEL,Room.ARMORY};
            case MOUNTAIN->new Room[]{Room.BARRACKS,Room.ARMORY,Room.SMITHY,Room.GRANARY,Room.GREAT_HALL,Room.STOREHOUSE,Room.KITCHEN,Room.CHAMBERS};};return Arrays.copyOf(base,count);}
        long assignment(Room role,Plot p,Point keep,Map<Room,Point> assigned){Point mid=p.bounds().center(),gate=l.gates().getFirst().approach();int dg=dist(mid,gate),dk=dist(mid,keep);long s=switch(role){
            case BARRACKS,GUARDROOM->dg+Math.min(dg,l.stairs().stream().mapToInt(a->dist(mid,a.foot())).min().orElse(dg));
            case STABLE,MARKET,STOREHOUSE->2L*dg;
            case TREASURY,CHAMBERS,CHAPEL,GREAT_HALL,GRANARY->3L*dk-dg;
            case KITCHEN->2L*dist(mid,assigned.getOrDefault(Room.GREAT_HALL,keep));
            case ARMORY->2L*dist(mid,assigned.getOrDefault(Room.BARRACKS,gate));
            case SMITHY->2L*dist(mid,assigned.getOrDefault(Room.ARMORY,assigned.getOrDefault(Room.BARRACKS,gate)));
            default->dk;};
            if((role==Room.TREASURY||role==Room.CHAMBERS||role==Room.GRANARY)&&p.ward()!=l.plots().getFirst().ward())s+=2L*n;
            return s+r.nextInt(5);
        }
        void base(){
            Plot keep=l.plots().getFirst();addMass(Room.KEEP,keep);List<Plot> free=new ArrayList<>(l.plots().subList(1,l.plots().size()));Map<Room,Point> assigned=new EnumMap<>(Room.class);assigned.put(Room.KEEP,keep.bounds().center());
            Room[] roles=program(free.size());
            if(l.authored()!=null){
                Plot hall=free.stream().filter(q->q.bounds().equals(l.authored().hall())).findFirst().orElseThrow();
                free.remove(hall);addMass(Room.GREAT_HALL,hall);assigned.put(Room.GREAT_HALL,hall.bounds().center());
                roles=Arrays.stream(roles).filter(q->q!=Room.GREAT_HALL).toArray(Room[]::new);
            }
            if(l.authored()!=null&&l.authored().gallery()!=null){
                var g=l.authored().gallery();int i=0;
                for(Box endpoint:List.of(g.a(),g.b()))if(!endpoint.equals(keep.bounds())){
                    Plot chosen=free.stream().filter(q->q.bounds().equals(endpoint)).findFirst().orElseThrow();
                    Room role=i++==0?Room.BARRACKS:Room.CHAMBERS;
                    free.remove(chosen);addMass(role,chosen);assigned.put(role,chosen.bounds().center());
                    roles=Arrays.stream(roles).filter(q->q!=role).toArray(Room[]::new);
                }
            }
            for(Room role:roles){Plot best=null;long score=Long.MAX_VALUE;for(Plot p:free){if(l.authored()!=null&&((role==Room.KITCHEN)!=(p.role()==Role.WORKSHOP)))continue;long s=assignment(role,p,keep.bounds().center(),assigned);if(s<score){best=p;score=s;}}free.remove(best);addMass(role,best);assigned.put(role,best.bounds().center());}
        }
        void addMass(Room role,Plot p){int id=masses.size()+1;int floors=role==Room.KEEP?(l.authored()!=null?4:tier):role==Room.BARRACKS||role==Room.CHAMBERS||role==Room.GREAT_HALL?Math.min(2,tier):1;List<Box> wings=l.authored()!=null&&role==Room.GREAT_HALL&&l.authored().annex()!=null?List.of(l.authored().annex()):List.of();
            masses.add(new Mass(id,role,p.ward(),floors,p.bounds(),wings,id));fill(p.bounds(),id);for(Box w:wings)fill(w,id);}
        void fill(Box b,int id){for(int z=b.z();z<b.endZ();z++)for(int x=b.x();x<b.endX();x++)owner[at(x,z)]=id;}
        boolean fit(Box b,int id,boolean attach){if(b.x()<0||b.z()<0||b.endX()>n||b.endZ()>n)return false;
            for(int z=b.z();z<b.endZ();z++)for(int x=b.x();x<b.endX();x++){int i=at(x,z);if(!domain.get(i)||reserved.get(i)||tower.get(i)||wall.get(i)||owner[i]!=0)return false;
                for(int dz=-3;dz<=3;dz++)for(int dx=-3;dx<=3;dx++){if(!in(x+dx,z+dz))return false;int j=at(x+dx,z+dz);if(owner[j]!=0&&root(owner[j])!=root(id))return false;if(!attach&&wall.get(j))return false;}}
            return true;}
        void grow(int id){Mass m=masses.get(id-1);
            if(l.authored()!=null&&m.role()!=Room.KEEP)return; // exact authored geometry
            Box b=m.original();int span=Math.min(b.w(),b.d());int width=switch(l.culture()){case "dwarven","orcish"->Math.max(5,span-2);case "elvish","undead"->Math.max(5,span/2+1);default->Math.max(5,span*3/4);};int dep=tier==1?3:5+r.nextInt(tier*2+1);
            if(tier>=3&&(l.culture().equals("dwarven")||l.culture().equals("demon")))dep+=2;List<Box> candidates=new ArrayList<>();
            for(int q=0;q<4;q++){int along=q<2?b.d():b.w();int ww=Math.min(width,along);for(int offset:new int[]{0,(along-ww)/2,along-ww}){
                Box wing=switch(q){case 0->new Box(b.x()-dep,b.z()+offset,dep,ww);case 1->new Box(b.endX(),b.z()+offset,dep,ww);case 2->new Box(b.x()+offset,b.z()-dep,ww,dep);default->new Box(b.x()+offset,b.endZ(),ww,dep);};candidates.add(wing);}}
            Collections.shuffle(candidates,r);int limit=l.authored()!=null?1:tier==1?1:type==Type.DETACHED?1:id==1?4:3;List<Box> wings=new ArrayList<>();
            for(Box wing:candidates)if(wings.size()<limit&&fit(wing,id,false)){fill(wing,id);wings.add(wing);}
            masses.set(id-1,new Mass(id,m.role,m.ward,m.floors,b,List.copyOf(wings),id));
        }
        // A roofed 3-wide connector, never over an existing ground road or across a ward wall.
        // All unrelated complexes retain a full three-cell gap. The only allowed touching
        // occurs at explicit endpoints (or between members of an already joined complex).
        boolean connect(int a,int b,boolean toWall){return connect(a,b,toWall,false);}
        boolean connect(int a,int b,boolean toWall,boolean upper){
            int ra=root(a),rb=toWall?-1:root(b);if(!toWall&&ra==rb)return false;
            int[] prev=new int[n*n],q=new int[n*n];Arrays.fill(prev,-1);int head=0,tail=0;
            for(int i=0;i<owner.length;i++)if(owner[i]!=0&&root(owner[i])==ra&&clearCenter(i,ra,rb,toWall,upper)){prev[i]=i;q[tail++]=i;}
            int target=-1;while(head<tail){int i=q[head++],x=i%n,z=i/n;
                if(toWall?wall.get(i):owner[i]!=0&&root(owner[i])==rb){target=i;break;}
                for(int j:new int[]{x>0?i-1:-1,x<n-1?i+1:-1,z>0?i-n:-1,z<n-1?i+n:-1})if(j>=0&&prev[j]<0&&clearCenter(j,ra,rb,toWall,upper)){prev[j]=i;q[tail++]=j;}
            }
            if(target<0)return false;List<Point> track=new ArrayList<>();int start=target;while(true){track.add(new Point(start%n,start/n));if(prev[start]==start)break;start=prev[start];}
            if(track.size()>Math.max(9,n/3))return false;Collections.reverse(track);
            // A wall connector may end on a curtain-wall band but never replace the wall itself.
            for(Point p:track)for(int dz=-1;dz<=1;dz++)for(int dx=-1;dx<=1;dx++){int i=at(p.x()+dx,p.z()+dz);if(wall.get(i)){contacts.set(i);continue;}if(upper){if(owner[i]==0)overhead.set(i);}else if(owner[i]==0)owner[i]=a;}
            int fromId=owner[at(track.getFirst().x(),track.getFirst().z())],toId=toWall?0:owner[at(track.getLast().x(),track.getLast().z())];
            if(!toWall)union(a,b);links.add(new Connection(fromId,toId,track.getFirst(),track.getLast(),toWall,upper,3,List.copyOf(track)));return true;
        }
        boolean clearCenter(int i,int a,int b,boolean toWall,boolean upper){int x=i%n,z=i/n;if(x<4||z<4||x>=n-4||z>=n-4)return false;
            for(int dz=-1;dz<=1;dz++)for(int dx=-1;dx<=1;dx++){int j=at(x+dx,z+dz);if((!upper&&reserved.get(j))||tower.get(j)||!domain.get(j)||wall.get(j)&&!toWall||upper&&noOverhead.get(j))return false;}
            for(int dz=-4;dz<=4;dz++)for(int dx=-4;dx<=4;dx++){int j=at(x+dx,z+dz);if(owner[j]!=0&&root(owner[j])!=a&&root(owner[j])!=b)return false;if(!toWall&&wall.get(j)||upper&&overhead.get(j))return false;}
            return true;}
        boolean wallWing(int id){
            Mass m=masses.get(id-1);List<Box> bases=new ArrayList<>(m.wings);bases.add(m.original);Collections.shuffle(bases,r);
            for(Box base:bases)for(int side=0;side<4;side++){
                int along=side<2?base.d():base.w(),span=Math.min(along, l.authored()!=null?7:tier==1?5:Math.max(7,along-2));
                if(span<5)continue;int off=(along-span)/2;
                for(int depth=2;depth<=Math.min(n/6,18);depth++){
                    Box wing=switch(side){case 0->new Box(base.x()-depth,base.z()+off,depth,span);case 1->new Box(base.endX(),base.z()+off,depth,span);case 2->new Box(base.x()+off,base.z()-depth,span,depth);default->new Box(base.x()+off,base.endZ(),span,depth);};
                    if(!fit(wing,id,true))break;
                    int dx=side==0?-1:side==1?1:0,dz=side==2?-1:side==3?1:0;
                    List<Integer> touch=new ArrayList<>();
                    for(int k=0;k<span;k++){
                        int x=side==0?wing.x()-1:side==1?wing.endX():wing.x()+k;
                        int z=side==2?wing.z()-1:side==3?wing.endZ():wing.z()+k;
                        if(in(x,z)&&wall.get(at(x,z))&&!reserved.get(at(x,z))&&!tower.get(at(x,z)))touch.add(at(x,z));
                    }
                    if(touch.size()<3||l.authored()!=null&&depth<3)continue;
                    // Require a full three-cell interface, not isolated contacts on a diagonal.
                    int mid=-1;for(int k=1;k<touch.size()-1;k++)if(touch.get(k)-touch.get(k-1)==(side<2?n:1)&&touch.get(k+1)-touch.get(k)==(side<2?n:1)){mid=touch.get(k);break;}
                    if(mid<0)continue;
                    Point end=new Point(mid%n,mid/n),start=new Point(end.x()-dx*(depth+1),end.z()-dz*(depth+1));
                    if(!in(start.x(),start.z())||owner[at(start.x(),start.z())]!=id)continue;
                    fill(wing,id);for(int i:touch)contacts.set(i);List<Box> more=new ArrayList<>(m.wings);more.add(wing);
                    masses.set(id-1,new Mass(id,m.role,m.ward,m.floors,m.original,List.copyOf(more),id));
                    List<Point> path=new ArrayList<>();for(int k=0;k<=depth+1;k++)path.add(new Point(start.x()+dx*k,start.z()+dz*k));
                    links.add(new Connection(id,0,start,end,true,false,span,List.copyOf(path)));return true;
                }
            }return false;
        }
        void join(){
            if(type==Type.DETACHED)return;
            int max=tier==1?1:tier==2?2:tier;
            if(type==Type.WALL_INTEGRATED||type==Type.HYBRID){int count=0;for(int id=1;id<=masses.size();id++)if(count<max&&(l.authored()==null||masses.get(id-1).role()!=Room.GREAT_HALL&&masses.get(id-1).floors()>1)&&(wallWing(id)||l.authored()==null&&connect(id,0,true)))count++;}
            if(type==Type.HYBRID||type==Type.MONOLITHIC||type==Type.MULTI_COMPOUND){
                for(int a=1;a<=masses.size();a++){if(type==Type.HYBRID&&a!=1)break;for(int b=2;b<=masses.size();b++){
                    if(a==b||root(a)==root(b)||masses.get(a-1).ward!=masses.get(b-1).ward)continue;
                    if(type==Type.MULTI_COMPOUND&&(a==1||b==1||root(a)==1||root(b)==1))continue;
                    if(type==Type.HYBRID&&root(b)==1)continue;
                    if(type==Type.HYBRID&&links.stream().filter(k->!k.wall).count()>=2)break;
                    connect(a,b,false);
                }}
            }
            if(type==Type.MONOLITHIC)for(int a=1;a<=masses.size();a++)for(int b=2;b<=masses.size();b++)if(root(a)!=root(b))connect(a,b,false,true);
        }
        void reserveCourts(){
            courts.add(new Court(purpose==Purpose.ROYAL?Yard.CEREMONIAL:Yard.REFUGE,l.courtyard()));
            if(l.authored()!=null)courts.add(new Court(Yard.SERVICE,l.authored().courtExtension()));
            if(tier<2)return;
            List<Yard> desired=new ArrayList<>(List.of(Yard.DRILL,Yard.SERVICE));
            if(tier>=3)desired.add(purpose==Purpose.ROYAL?Yard.GARDEN:purpose==Purpose.TRADE?Yard.MARKET_SQUARE:Yard.STABLE_YARD);
            BitSet roads=route.main();roads.or(route.secondary());
            for(Yard role:desired){
                int w=tier==2?9:tier==3?13:17,d=tier==2?7:tier==3?11:15;
                Point target=masses.stream().filter(m->yardFor(m.role)==role).map(m->m.original.center()).findFirst().orElse(l.courtyard().center());
                // Prefix sum of forbidden cells keeps the search bounded for large plans.
                int stride=n+1;int[] sums=new int[stride*stride];for(int z=0;z<n;z++)for(int x=0;x<n;x++){
                    int i=at(x,z),j=(z+1)*stride+x+1;sums[j]=sums[j-1]+sums[j-stride]-sums[j-stride-1]+(!domain.get(i)||wall.get(i)||tower.get(i)||reserved.get(i)||owner[i]!=0?1:0);
                }
                Box best=null;int score=Integer.MAX_VALUE;
                for(int z=2;z+d<n-2;z+=2)for(int x=2;x+w<n-2;x+=2){
                    if(sums[(z+d)*stride+x+w]-sums[z*stride+x+w]-sums[(z+d)*stride+x]+sums[z*stride+x]!=0)continue;
                    boolean access=false;for(int i=x;i<x+w;i++)if(roads.get(at(i,z-1))||roads.get(at(i,z+d)))access=true;
                    for(int i=z;i<z+d;i++)if(roads.get(at(x-1,i))||roads.get(at(x+w,i)))access=true;
                    if(!access)continue;Box b=new Box(x,z,w,d);int cost=dist(b.center(),target);if(cost<score){best=b;score=cost;}
                }
                if(best!=null){mark(reserved,best);mark(noOverhead,best);courts.add(new Court(role,best));}
            }
        }
        Yard yardFor(Room role){return switch(role){case BARRACKS,ARMORY,GUARDROOM->Yard.DRILL;case STABLE->Yard.STABLE_YARD;case GRANARY,SMITHY,KITCHEN,STOREHOUSE->Yard.SERVICE;case MARKET->Yard.MARKET_SQUARE;case GREAT_HALL,CHAPEL,CHAMBERS->Yard.GARDEN;default->Yard.REFUGE;};}
        void assignYards(){
            for(int i=domain.nextSetBit(0);i>=0;i=domain.nextSetBit(i+1))if(owner[i]==0&&!wall.get(i)&&!tower.get(i)){
                int x=i%n,z=i/n;if(reserved.get(i)){yard[i]=Yard.CIRCULATION.ordinal();for(Court c:courts)if(c.bounds.contains(x,z)){yard[i]=c.role.ordinal();break;}continue;}
                Point p=new Point(x,z);Mass best=null;int dis=Integer.MAX_VALUE;for(Mass m:masses){int d=dist(p,m.original.center());if(d<dis){dis=d;best=m;}}
                yard[i]=dis>n/4?Yard.LANDSCAPE.ordinal():yardFor(best.role).ordinal();
            }
        }
        Plan build(){initialize();base();reserveCourts();for(int id=1;id<=masses.size();id++)grow(id);join();
            long groundLinks=links.stream().filter(k->!k.wall).count(),wallLinks=links.stream().filter(Connection::wall).count();
            if(type==Type.WALL_INTEGRATED&&wallLinks==0||type==Type.HYBRID&&groundLinks+wallLinks==0||type==Type.MONOLITHIC&&java.util.stream.IntStream.rangeClosed(1,masses.size()).anyMatch(i->root(i)!=root(1))||type==Type.MULTI_COMPOUND&&(groundLinks==0||java.util.stream.IntStream.rangeClosed(1,masses.size()).allMatch(i->root(i)==root(1))))return null;
            if(l.authored()!=null&&l.authored().gallery()!=null){var g=l.authored().gallery();int a=masses.stream().filter(m->m.original().equals(g.a())).findFirst().orElseThrow().id(),b=masses.stream().filter(m->m.original().equals(g.b())).findFirst().orElseThrow().id();union(a,b);}
            for(int i=0;i<masses.size();i++){Mass m=masses.get(i);masses.set(i,new Mass(m.id,m.role,m.ward,m.floors,m.original,m.wings,root(m.id)));}
            assignYards();int built=0,used=0;for(int i=0;i<owner.length;i++)if(domain.get(i)){if(owner[i]>0)built++;if(owner[i]>0||yard[i]>=0&&yard[i]!=Yard.LANDSCAPE.ordinal()||wall.get(i)||tower.get(i))used++;}
            Point keep=masses.getFirst().original.center(),gate=l.gates().getFirst().threshold();
            int depth=dist(keep,gate),protectedStores=0;for(Mass m:masses)if(m.role==Room.GRANARY&&m.ward==masses.getFirst().ward)protectedStores++;
            int score=(int)(1000L*built/domain.cardinality())+10*(int)(groundLinks+wallLinks)+depth*100/n+protectedStores*15+12*courts.size();
            List<Tower> towers=new ArrayList<>();for(Point p:l.towers()){
                Room role=dist(p,gate)<n/5?Room.GUARDROOM:dist(p,keep)<n/4?Room.ARMORY:Room.GUARDROOM;
                towers.add(new Tower(p,grammar(l.culture()).tower,role));
            }
            return new Plan(route,type,purpose,grammar(l.culture()),climate,materials(climate),List.copyOf(masses),List.copyOf(links),List.copyOf(courts),List.copyOf(towers),tier>=3?List.of(Room.GREAT_HALL,Room.CHAMBERS,Room.TREASURY,Room.GUARDROOM):List.of(Room.GUARDROOM,Room.STOREHOUSE),owner,yard,contacts,overhead,domain.cardinality(),built,used,score);
        }
    }
}
