package com.bannerclaim;
import java.util.*;
import static com.bannerclaim.HoldLayoutPlan.*;
import static com.bannerclaim.HoldPhysicalPlan.*;
import static com.bannerclaim.HoldSpatialPlan.Cell;

/** Optional upper lookout decks with actual 3-wide stair geometry and added route anchors. */
final class HoldTowerLevels {
    record Upper(int tower,Cell landing,Cell lookout,Box footprint){}
    record Result(Mesh mesh,List<Upper> upper){Result{upper=List.copyOf(upper);}}
    private HoldTowerLevels(){}
    static Result raise(Mesh base){return raise(base,false);}
    static Result raise(Mesh base,boolean strict){var l=base.spatial().composition().circulation().layout();if(l.tier()==1)return new Result(base,List.of());List<Upper> upper=new ArrayList<>();Mesh m=base;
        // A limited number of raised battlements, retaining the remaining cultural crowns.
        for(int i=0;i<l.towers().size()&&upper.size()<Math.max(1,l.tier()-2);i++){
            Point t=l.towers().get(i);int n=m.width();if(strict&&outsideCanopy(m,t))continue;if(t.x()<4||t.z()<4||t.x()+4>=n||t.z()+4>=n)continue;
            for(int[] d:HoldSpatialPlan.DIR){boolean done=false;for(int side:new int[]{-3,3}){var trial=trial(m,i,t,d[0],d[1],side);if(trial!=null){m=trial.mesh();upper.add(trial.upper().getFirst());done=true;break;}}if(done)break;}
        }return new Result(m,upper);
    }
    static boolean outsideCanopy(Mesh m,Point t){int n=m.width(),y=m.spatial().storey();for(int dz=-5;dz<=5;dz++)for(int dx=-5;dx<=5;dx++){if(Math.max(Math.abs(dx),Math.abs(dz))!=5)continue;int x=t.x()+dx,z=t.z()+dz;if(x<0||z<0||x>=n||z>=n)continue;for(int h=y+3;h<m.height();h++)if(m.get(x,h,z)!=AIR)return true;}return false;}
    static Result trial(Mesh m,int id,Point t,int dx,int dz,int side){var sp=m.spatial();int n=m.width(),p=n*n,level=sp.storey(),top=level+4,h=Math.max(m.height(),top+5);int[] owner=sp.composition().owner();Box box=new Box(t.x()-4,t.z()-4,9,9);
        // Only isolated outer defensive tower footprints; no editing adjacent building roofs,
        // other towers, gate spans, or existing elevated building-to-wall connectors.
        for(int z=box.z()-3;z<box.endZ()+3;z++)for(int x=box.x()-3;x<box.endX()+3;x++)if(x>=0&&z>=0&&x<n&&z<n&&owner[z*n+x]>0)return null;
        var layout=sp.composition().circulation().layout();for(int j=0;j<layout.towers().size();j++)if(j!=id&&Math.max(Math.abs(t.x()-layout.towers().get(j).x()),Math.abs(t.z()-layout.towers().get(j).z()))<=10)return null;
        for(var g:layout.gates())if(Math.max(Math.abs(t.x()-g.threshold().x()),Math.abs(t.z()-g.threshold().z()))<12)return null;
        var support=new ArrayList<>(sp.support());var air=new ArrayList<>(sp.clearance());var centers=new ArrayList<>(sp.centers());while(support.size()<h){support.add(new BitSet(p));air.add(new BitSet(p));centers.add(new BitSet(p));}
        byte[] blocks=Arrays.copyOf(m.blocks(),h*p);BitSet edits=(BitSet)m.pierEdits().clone();boolean oldRoof=false;
        // Replace the selected crown, not the deck or any existing load-bearing route.
        for(int z=box.z();z<box.endZ();z++)for(int x=box.x();x<box.endX();x++){int i=z*n+x;if(!m.towerBand().get(i))return null;for(int y=level+1;y<m.height();y++){if(support.get(y).get(i))return null;int k=y*p+i;byte v=blocks[k];if(v==ROOF)oldRoof=true;if(v!=AIR&&v!=ROOF&&v!=POST&&v!=TRIM&&v!=MASONRY)return null;blocks[k]=AIR;edits.clear(k);}}
        List<Cell> steps=new ArrayList<>();for(int k=0;k<=6;k++)steps.add(new Cell(t.x()+dx*(k-3)-dz*side,level+Math.min(4,Math.max(0,k-1)),t.z()+dz*(k-3)+dx*side));
        Cell start=steps.getFirst(),end=steps.getLast();if(!centers.get(level).get(start.z()*n+start.x()))return null;
        // Build the upper floor as a strip connecting the top landing to a lookout
        // toward the center of the tower. Reserve 3x3 landings and each full stair width.
        List<Cell> upper=new ArrayList<>();int sign=Integer.signum(side);for(int k=0;k<=Math.abs(side);k++)upper.add(new Cell(end.x()+dz*sign*k,top,end.z()-dx*sign*k));Cell lookout=upper.getLast();
        BitSet[] newS=new BitSet[h],newA=new BitSet[h];Arrays.setAll(newS,i->new BitSet(p));Arrays.setAll(newA,i->new BitSet(p));
        for(Cell a:steps)for(int k=-1;k<=1;k++){int x=a.x()-dz*k,z=a.z()+dx*k;if(!box.contains(x,z))return null;int i=z*n+x;newS[a.y()].set(i);for(int y=a.y()+1;y<=a.y()+3;y++)newA[y].set(i);}
        for(Cell a:upper)for(int oz=-1;oz<=1;oz++)for(int ox=-1;ox<=1;ox++){int x=a.x()+ox,z=a.z()+oz;if(!box.contains(x,z))return null;int i=z*n+x;newS[top].set(i);for(int y=top+1;y<=top+3;y++)newA[y].set(i);}
        // Fill the usable upper-floor interior around the stairwell, rather than
        // leaving a narrow observation strip. Preserve the rising tread headroom.
        for(int z=box.z()+1;z<box.endZ()-1;z++)for(int x=box.x()+1;x<box.endX()-1;x++){
            int i=z*n+x;if(newA[top].get(i))continue;newS[top].set(i);for(int y=top+1;y<=top+3;y++)newA[y].set(i);
        }
        for(int y=level;y<h;y++)if(newS[y].intersects(newA[y])||newA[y].intersects(support.get(y)))return null;
        // Explicit support treads and the flat upper deck. All stair headroom is
        // carved only in the cleared tower crown. Original lower route masks remain.
        for(int y=level+1;y<h;y++)for(int i=newS[y].nextSetBit(0);i>=0;i=newS[y].nextSetBit(i+1)){blocks[y*p+i]=DECK;if(air.get(y).get(i))edits.set(y*p+i);}
        byte stair=dx==1?EAST:dx==-1?WEST:dz==1?SOUTH:NORTH;int added=0;
        for(int j=1;j<steps.size();j++){Cell a=steps.get(j);if(a.y()==steps.get(j-1).y())continue;for(int q=-1;q<=1;q++){int i=(a.z()+dx*q)*n+a.x()-dz*q;blocks[a.y()*p+i]=stair;added++;}}
        // Those stairs must be structurally attached rather than floating diagonally.
        // Fill below each tread only where not in newly needed lower headroom.
        for(Cell a:steps)for(int q=-1;q<=1;q++){int i=(a.z()+dx*q)*n+a.x()-dz*q;for(int k=level+1;k<a.y();k++)if(!newA[k].get(i)&&blocks[k*p+i]==AIR){blocks[k*p+i]=MASONRY;if(air.get(k).get(i))edits.set(k*p+i);}}
        // Upper parapet on the outer edge of the raised deck, in adjacent unused
        // tower cells, attached to its deck and outside the reserved passage.
        int merlons=0;BitSet edge=new BitSet(p);for(int i=newS[top].nextSetBit(0);i>=0;i=newS[top].nextSetBit(i+1))for(var d:HoldSpatialPlan.DIR){int x=i%n+d[0],z=i/n+d[1];if(box.contains(x,z)&&!newS[top].get(z*n+x)&&!newA[top].get(z*n+x))edge.set(z*n+x);}
        for(int i=edge.nextSetBit(0);i>=0;i=edge.nextSetBit(i+1)){int y=top;boolean free=true;for(int k=y;k<=y+2;k++)if(blocks[k*p+i]!=AIR||newA[k].get(i)||air.get(k).get(i)||support.get(k).get(i))free=false;if(!free)continue;blocks[y*p+i]=DECK;blocks[(y+1)*p+i]=TRIM;merlons++;if((i%n+i/n)%2==0){blocks[(y+2)*p+i]=MASONRY;merlons++;}}
        if(layout.authored()!=null){
            // A raised lookout must have a real bearing frame, not just a deck
            // connected sideways to the stair. Try symmetric, masonry shafts.
            BitSet piers=new BitSet(p);boolean frame=false;
            for(int[] dims:new int[][]{{3,1},{1,3},{3,2},{2,3},{2,2}}){
                List<Integer> trialPiers=new ArrayList<>();boolean good=true;
                for(int sx:new int[]{-1,1})for(int sz:new int[]{-1,1}){
                    int cell=(t.z()+sz*dims[1])*n+t.x()+sx*dims[0];
                    if(blocks[top*p+cell]==AIR||blocks[level*p+cell]==AIR)good=false;
                    for(int y=level+1;y<top;y++)if(newA[y].get(cell)||newS[y].get(cell)||support.get(y).get(cell)||blocks[y*p+cell]!=AIR)good=false;
                    trialPiers.add(cell);
                }
                if(!good)continue;
                for(int cell:trialPiers)piers.set(cell);
                frame=true;break;
            }
            if(!frame)return null;
            // The roof/deck may span between the posts, but not cantilever far
            // beyond them. Stair stringers do not count as independent pillars.
            for(int z=box.z();z<box.endZ();z++)for(int x=box.x();x<box.endX();x++)if(blocks[top*p+z*n+x]!=AIR){
                int dist=99;for(int cell=piers.nextSetBit(0);cell>=0;cell=piers.nextSetBit(cell+1))dist=Math.min(dist,Math.abs(cell%n-x)+Math.abs(cell/n-z));
                if(dist>5)return null;
            }
            for(int cell=piers.nextSetBit(0);cell>=0;cell=piers.nextSetBit(cell+1))for(int y=level+1;y<top;y++){
                blocks[y*p+cell]=MASONRY;if(air.get(y).get(cell))edits.set(y*p+cell);
            }
        }
        for(int y=0;y<h;y++){support.get(y).or(newS[y]);air.get(y).or(newA[y]);}
        for(Cell a:steps)centers.get(a.y()).set(a.z()*n+a.x());for(Cell a:upper)centers.get(top).set(a.z()*n+a.x());
        ArrayDeque<Integer> queue=new ArrayDeque<>();BitSet seenTop=new BitSet(p);int startTop=end.z()*n+end.x();queue.add(startTop);seenTop.set(startTop);
        while(!queue.isEmpty()){int i=queue.remove();for(int[] d:HoldSpatialPlan.DIR){int x=i%n+d[0],z=i/n+d[1];if(!box.contains(x,z))continue;int j=z*n+x;if(seenTop.get(j))continue;boolean good=true;for(int oz=-1;oz<=1&&good;oz++)for(int ox=-1;ox<=1&&good;ox++){int xx=x+ox,zz=z+oz;if(!box.contains(xx,zz)||!newS[top].get(zz*n+xx))good=false;}if(good){seenTop.set(j);queue.add(j);}}}
        centers.get(top).or(seenTop);
        // Explicitly verify both complete flat landings (not just the center tread).
        for(Cell a:List.of(start,end))for(int oz=-1;oz<=1;oz++)for(int ox=-1;ox<=1;ox++){int i=(a.z()+oz)*n+a.x()+ox;if(blocks[a.y()*p+i]==AIR)return null;for(int y=a.y()+1;y<=a.y()+3;y++)if(blocks[y*p+i]!=AIR)return null;}
        var anchors=new ArrayList<>(sp.anchors());anchors.add(new HoldSpatialPlan.Anchor(HoldSpatialPlan.Role.FLOOR,-(id+1),lookout));anchors.add(new HoldSpatialPlan.Anchor(HoldSpatialPlan.Role.STAIR,-(id+1),start));anchors.add(new HoldSpatialPlan.Anchor(HoldSpatialPlan.Role.STAIR,-(id+1),end));
        var flights=new ArrayList<>(sp.flights());flights.add(new HoldSpatialPlan.Flight(false,-(id+1),dx,dz,List.copyOf(steps)));
        var next=new HoldSpatialPlan.Plan(sp.composition(),level,anchors,flights,support,air,centers,sp.gateChecks(),0,centers.stream().mapToInt(BitSet::cardinality).sum());
        Mesh out=new Mesh(next,m.culture(),n,h,blocks,m.wallBand(),m.towerBand(),m.stairBlocks()+added,m.battlementBlocks()+merlons,m.gatehouses(),Math.max(0,m.roofedTowers()-(oldRoof?1:0)),m.roofedGates(),m.piers(),m.stringers(),edits,m.shellBlocks(),m.roofBlocks(),m.windowBlocks());
        // Every old and new required anchor must remain connected, and every
        // solid component attached. Reject and retain original tower if not.
        int reached=routes(out);if(reached<0)return null;BitSet grounded=grounded(out);for(int i=0;i<blocks.length;i++)if(blocks[i]!=AIR&&!grounded.get(i))return null;
        next=new HoldSpatialPlan.Plan(sp.composition(),level,anchors,flights,support,air,centers,sp.gateChecks(),reached,next.total());out=new Mesh(next,m.culture(),n,h,blocks,m.wallBand(),m.towerBand(),m.stairBlocks()+added,m.battlementBlocks()+merlons,m.gatehouses(),Math.max(0,m.roofedTowers()-(oldRoof?1:0)),m.roofedGates(),m.piers(),m.stringers(),edits,m.shellBlocks(),m.roofBlocks(),m.windowBlocks());return new Result(out,List.of(new Upper(id,end,lookout,box)));
    }
}
