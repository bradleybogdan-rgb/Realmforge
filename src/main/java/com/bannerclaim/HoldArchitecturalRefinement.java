package com.bannerclaim;

import java.util.*;
import static com.bannerclaim.HoldLayoutPlan.*;
import static com.bannerclaim.HoldPhysicalPlan.*;

/** V7C.3 opt-in refinement: roof hierarchy, defensive articulation and usable interior divisions.
 * Existing plans and V7C.1/2 exports remain unchanged. */
final class HoldArchitecturalRefinement {
    static final int VERSION=1;
    record Division(int mass,HoldCompositionV2.Room primary,String secondary,Point door,Point first,Point second,int height,int width) {}
    record Result(Mesh mesh,List<Division> divisions,int buttresses,int gatePiers,int corniceBlocks,int roofSteps,int towerHeights) {
        Result { divisions=List.copyOf(divisions); }
    }
    private HoldArchitecturalRefinement(){}
    static HoldCulturalArchitecture.Plan geometry(HoldSpatialPlan.Plan sp,String culture,HoldCulturalArchitecture.Region region,long seed){
        var old=HoldCulturalArchitecture.design(sp,culture,region,seed);var c=sp.composition();var l=c.circulation().layout();int n=l.size(),p=n*n;
        int[] owner=c.owner(),highest=new int[p],roof=new int[p],roofId=new int[p];Arrays.fill(roof,-1);
        var air=sp.clearance();var support=sp.support();for(int y=0;y<air.size();y++){BitSet used=(BitSet)air.get(y).clone();used.or(support.get(y));for(int i=used.nextSetBit(0);i>=0;i=used.nextSetBit(i+1))highest[i]=y;}
        var style=old.style();List<HoldCulturalArchitecture.MassProfile> profiles=new ArrayList<>();
        for(var m:c.masses()){
            List<Box> boxes=new ArrayList<>();boxes.add(m.original());boxes.addAll(m.wings());int ridge=0,base=0;
            for(int k=0;k<boxes.size();k++){
                Box b=boxes.get(k);int eave=0;for(int z=b.z();z<b.endZ();z++)for(int x=b.x();x<b.endX();x++)if(owner[z*n+x]==m.id())eave=Math.max(eave,highest[z*n+x]+1);
                // Principal halls dominate; low service wings and annexes step down
                // to the highest required floor instead of sharing a single giant eave.
                int ceremonial=switch(m.role()){case KEEP->l.tier()+1;case GREAT_HALL,CHAPEL->2;case BARRACKS,ARMORY->1;default->0;};
                eave=Math.max(eave+style.eave(),k==0?m.floors()*sp.storey()+style.eave():sp.storey()+style.eave());
                eave+=k==0?ceremonial:0;if(k==0)base=eave;
                for(int z=b.z();z<b.endZ();z++)for(int x=b.x();x<b.endX();x++){
                    int i=z*n+x;if(owner[i]!=m.id())continue;
                    int dx=Math.min(x-b.x(),b.endX()-1-x),dz=Math.min(z-b.z(),b.endZ()-1-z),edge=Math.min(dx,dz),cross=b.w()>=b.d()?dz:dx;
                    int max=Math.max(3,Math.min(b.w(),b.d())/2+2);int h=switch(style.roof()){
                        case GABLE->cross;case LONG_GABLE->cross+cross/2;case STEPPED_VAULT->edge/2*2;
                        case CURVED_GABLE->(int)Math.floor(Math.sqrt(cross)*3);case DOME->{double u=(2.0*(x-b.x())-(b.w()-1))/Math.max(1,b.w()-1),v=(2.0*(z-b.z())-(b.d()-1))/Math.max(1,b.d()-1);yield (int)Math.round(Math.sqrt(Math.max(0,1-(u*u+v*v)/2))*max*.8);}
                        case SHED->(b.w()>=b.d()?z-b.z():x-b.x())/3;case GOTHIC->cross*2;case SPIRE->edge*2+edge/2;};
                    // Cap excessive roof bulk on the biggest plans. Distinct wings keep their own ridge axis.
                    int y=Math.max(highest[i]+1,eave+Math.min(h,max+(style.roof()==HoldCulturalArchitecture.Roof.GOTHIC?3:0)));
                    if(y>roof[i]){roof[i]=y;roofId[i]=m.id();}ridge=Math.max(ridge,y);
                }
            }
            for(int i=0;i<p;i++)if(owner[i]==m.id()&&roof[i]<0){roof[i]=highest[i]+1;roofId[i]=m.id();ridge=Math.max(ridge,roof[i]);}
            profiles.add(new HoldCulturalArchitecture.MassProfile(m.id(),base,ridge,style.roof(),style.pierSpacing(),style.windowHeight()));
        }
        List<HoldCulturalArchitecture.RoofCell> roofs=new ArrayList<>();for(int i=0;i<p;i++)if(roof[i]>=0)roofs.add(new HoldCulturalArchitecture.RoofCell(i%n,roof[i],i/n,roofId[i]));
        // The gateward towers get a higher crown, other towers alternate modest
        // watch and bastion heights. Footprint and accessible deck remain identical.
        Point gate=l.gates().getFirst().threshold();int nearest=0;for(int k=1;k<l.towers().size();k++)if(distance(l.towers().get(k),gate)<distance(l.towers().get(nearest),gate))nearest=k;
        List<HoldCulturalArchitecture.TowerCell> crowns=new ArrayList<>();for(var cell:old.crowns()){
            int lift=l.tier()==1?0:cell.tower()==nearest?l.tier()+1:(cell.tower()%3)*Math.max(1,l.tier()-2);
            crowns.add(new HoldCulturalArchitecture.TowerCell(cell.x(),cell.y()+lift,cell.z(),cell.tower()));
        }
        return new HoldCulturalArchitecture.Plan(style,region,old.palette(),roofs,crowns,profiles,old.portal());
    }
    static int distance(Point a,Point b){return Math.abs(a.x()-b.x())+Math.abs(a.z()-b.z());}
    static Result refine(Mesh base){return new Detail(base).build();}
    private static final class Detail {
        final Mesh base;final int n,p,h,rise;final byte[] b;final int[] owner;final BitSet edits,protectedAir=new BitSet(),noExterior=new BitSet();final List<BitSet> air,support;
        final HoldCompositionV2.Plan comp;final HoldLayoutPlan.Plan layout;final List<Division> divisions=new ArrayList<>();int buttresses,gatePiers,corniceBlocks;
        Detail(Mesh m){base=m;n=m.width();p=n*n;h=m.height()+5;rise=m.spatial().storey();b=Arrays.copyOf(m.blocks(),h*p);edits=(BitSet)m.pierEdits().clone();comp=m.spatial().composition();layout=comp.circulation().layout();owner=comp.owner();air=m.spatial().clearance();support=m.spatial().support();
            var r=comp.circulation();noExterior.or(r.main());noExterior.or(r.secondary());noExterior.or(r.gatePassages());noExterior.or(r.stairApproaches());for(var c:comp.courts())for(int z=c.bounds().z();z<c.bounds().endZ();z++)for(int x=c.bounds().x();x<c.bounds().endX();x++)noExterior.set(z*n+x);
if(layout.authored()!=null&&layout.authored().gallery()!=null){Box span=layout.authored().gallery().span();for(int z=span.z();z<span.endZ();z++)for(int x=span.x();x<span.endX();x++)noExterior.set(z*n+x);}
            for(var a:m.spatial().anchors()){var v=a.cell();for(int dx=-1;dx<=1;dx++)for(int dz=-1;dz<=1;dz++)for(int dy=1;dy<=3;dy++)if(in(v.x()+dx,v.z()+dz))protectedAir.set((v.y()+dy)*p+(v.z()+dz)*n+v.x()+dx);}
            for(var f:m.spatial().flights())for(var v:f.steps())for(int q=-1;q<=1;q++)for(int dy=1;dy<=3;dy++)protectedAir.set((v.y()+dy)*p+(v.z()+f.dx()*q)*n+v.x()-f.dz()*q);
        }
        boolean in(int x,int z){return x>=0&&z>=0&&x<n&&z<n;}int at(int x,int z){return z*n+x;}
        Mesh mesh(){return new Mesh(base.spatial(),base.culture(),n,h,b,base.wallBand(),base.towerBand(),base.stairBlocks(),base.battlementBlocks(),base.gatehouses(),base.roofedTowers(),base.roofedGates(),base.piers(),base.stringers(),edits,base.shellBlocks(),base.roofBlocks(),base.windowBlocks());}
        boolean free(int i,int y){return y>0&&y<h&&b[y*p+i]==AIR&&!protectedAir.get(y*p+i)&&(y>=support.size()||!support.get(y).get(i))&&(y>=air.size()||!air.get(y).get(i));}
        boolean exterior(int i,int own){if(owner[i]!=0||noExterior.get(i)||base.wallBand().get(i)||base.towerBand().get(i)||b[i]==AIR)return false;int x=i%n,z=i/n;for(int dz=-3;dz<=3;dz++)for(int dx=-3;dx<=3;dx++)if(in(x+dx,z+dz)&&owner[at(x+dx,z+dz)]!=0&&owner[at(x+dx,z+dz)]!=own)return false;return true;}
        // Culture-specific buttress/bay profiles on solid facade strips only.
        // Project one block into unused land; never take road or courtyard cells.
        void buttresses(){var style=base.culture().style();int spacing=style.pierSpacing();for(var m:comp.masses()){
            Box q=m.original();int count=0;for(int side=0;side<4;side++){
                int len=side<2?q.d():q.w();for(int k=2;k<len-2;k+=spacing){int x=side==0?q.x():side==1?q.endX()-1:q.x()+k,z=side==2?q.z():side==3?q.endZ()-1:q.z()+k;
                    int dx=side==0?-1:side==1?1:0,dz=side==2?-1:side==3?1:0;if(!in(x+dx,z+dz))continue;int src=at(x,z),out=at(x+dx,z+dz);if(!exterior(out,m.id())||owner[src]!=m.id())continue;
                    int upper=Math.min(h-1,Math.max(3,rise-1+(m.role()==HoldCompositionV2.Room.KEEP?rise/2:0)));boolean ok=true;for(int y=1;y<=upper;y++)if(!free(out,y)||b[y*p+src]==AIR||b[y*p+src]==GLASS){ok=false;break;}if(!ok)continue;
                    for(int y=1;y<=upper;y++)b[y*p+out]=(y==1||y==upper||y%rise==0)?TRIM:(style.roof()==HoldCulturalArchitecture.Roof.LONG_GABLE||style.roof()==HoldCulturalArchitecture.Roof.GABLE?POST:MASONRY);buttresses++;count++;if(count>=Math.max(4,layout.tier()*4))break;
                }if(count>=Math.max(4,layout.tier()*4))break;
            }
        }}
        // Ground-supported gate flanking piers are placed outside the five-wide
        // opening and all approach/stair reservations. Asymmetrical tower crowns
        // above these gateward positions are provided by geometry().
        void gateDetails(){for(var g:layout.gates()){Point t=g.threshold();int dx=Integer.signum(g.approach().x()-t.x()),dz=Integer.signum(g.approach().z()-t.z());
            // A pair of low projecting gate piers, two blocks deep, touching the
            // main wall. Reuse existing masonry if present; only add genuinely
            // new volume, with matching pairs and continuous footings.
            boolean placed=false;for(int side:new int[]{-1,1}){if(placed)break;for(int across:new int[]{4,5,6}){if(placed)break;
                BitSet trial=new BitSet(b.length);boolean ok=true;int[] added=new int[2];
                for(int sgn:new int[]{-1,1})for(int a=across;a<across+2&&ok;a++)for(int d=2;d<=3&&ok;d++){
                    int x=t.x()-dz*sgn*a+dx*side*d,z=t.z()+dx*sgn*a+dz*side*d;
                    if(!in(x,z)){ok=false;break;}int i=at(x,z);if(owner[i]!=0||noExterior.get(i)||base.towerBand().get(i)){ok=false;break;}
                    for(int oz=-3;oz<=3&&ok;oz++)for(int ox=-3;ox<=3;ox++)if(in(x+ox,z+oz)&&owner[at(x+ox,z+oz)]>0){ok=false;break;}
                    for(int y=0;y<=rise+2&&ok;y++){int k=y*p+i;byte old=b[k];if(old!=AIR){if(y>0&&old!=MASONRY&&old!=TRIM&&old!=DECK){ok=false;break;}continue;}
                        if(y>0&&!free(i,y)){ok=false;break;}trial.set(k);added[sgn<0?0:1]++;}
                }
                if(!ok||added[0]<rise||added[1]<rise)continue;
                for(int k=trial.nextSetBit(0);k>=0;k=trial.nextSetBit(k+1)){int y=k/p;b[k]=y==0?FOUNDATION:y==1||y==rise+2?TRIM:MASONRY;}
                if(routes(mesh())>=0){gatePiers+=2;placed=true;}
                else for(int k=trial.nextSetBit(0);k>=0;k=trial.nextSetBit(k+1))b[k]=AIR;
            }}
        }}
        // Add a supported narrow cornice inside the existing footprint, by
        // replacing solid facade masonry (never walk surfaces or window glass).
        void cornices(){for(var v:base.culture().roofs()){int i=at(v.x(),v.z());boolean edge=false;for(var d:HoldSpatialPlan.DIR)if(!in(v.x()+d[0],v.z()+d[1])||owner[at(v.x()+d[0],v.z()+d[1])]==0)edge=true;if(!edge)continue;
                for(int level=rise;level<v.y();level+=rise){int y=level-1,k=y*p+i;if(b[k]==MASONRY&&!protectedAir.get(k)&&(y>=support.size()||!support.get(y).get(i))){b[k]=TRIM;corniceBlocks++;}}
            }}
        String secondary(HoldCompositionV2.Room r){return switch(r){case KEEP->"TREASURY";case BARRACKS->"EQUIPMENT_STORE";case GREAT_HALL->"SERVICE_CHAMBER";case ARMORY->"REPAIR_STORE";case SMITHY->"FUEL_STORE";case STABLE->"TACK_ROOM";case GRANARY->"DRY_STORE";case KITCHEN->"PANTRY";case CHAPEL->"VESTRY";case CHAMBERS->"PRIVATE_CHAMBER";case MARKET->"STOCK_ROOM";default->"SUPPLY_ROOM";};}
        // Split an original building ground floor with a real full-section wall
        // and controlled 3-wide portal. Choose candidate doors by actual route
        // reconstruction; never call a disconnected or partial wall a room.
        boolean partition(HoldCompositionV2.Mass m){Box q=m.original();if(Math.min(q.w(),q.d())<11||rise<6)return false;
            boolean alongX=q.w()>=q.d();int a=alongX?q.x():q.z(),len=alongX?q.w():q.d(),cross=alongX?q.z():q.x(),span=alongX?q.d():q.w();
            int top=rise-1;for(int offset:new int[]{len/2,len/3,2*len/3}){if(offset<5||offset>len-6)continue;int split=a+offset;
                if(layout.authored()!=null){
                    var plot=layout.plots().stream().filter(v->v.bounds().equals(q)).findFirst().orElseThrow();
                    Point entry=plot.entrance();int dx=entry.x()<q.x()?1:entry.x()>=q.endX()?-1:0,dz=entry.z()<q.z()?1:entry.z()>=q.endZ()?-1:0;
                    boolean intersects=false;for(int k=0;k<=4;k++)if(Math.abs((alongX?entry.x()+dx*k:entry.z()+dz*k)-split)<=1)intersects=true;
                    if(layout.authored().shared()!=null&&layout.authored().shared().parent().equals(q)){
                        var sr=layout.authored().shared();for(int v=-4;v<=0;v++)for(int u=-1;u<=1;u++){
                            var t=sr.point(u,v);if(Math.abs((alongX?t.x():t.z())-split)<=1)intersects=true;
                        }
                    }
                    if(intersects)continue;
                }
                for(int door:new int[]{cross+span/2,cross+span/3,cross+2*span/3}){if(door<cross+3||door>=cross+span-3)continue;List<Integer> added=new ArrayList<>();boolean ok=true;
                    for(int u=cross;u<cross+span&&ok;u++){int x=alongX?split:u,z=alongX?u:split,i=at(x,z);if(owner[i]!=m.id()){ok=false;break;}for(int y=1;y<=top;y++){
                            boolean opening=Math.abs(u-door)<=1&&y<=3;int k=y*p+i;if(opening){if(b[k]!=AIR){ok=false;break;}continue;}
                            if(b[k]!=AIR){if(b[k]>=NORTH&&b[k]<=WEST){ok=false;break;}continue;}
                            if(protectedAir.get(k)||(y<support.size()&&support.get(y).get(i))){ok=false;break;}added.add(k);
                        }}
                    if(!ok||added.size()<span*2)continue;for(int k:added){b[k]=k/p==top?TRIM:MASONRY;edits.set(k);}
                    int[] parents=new int[b.length];if(routes(mesh(),parents)>=0){Point d=alongX?new Point(split,door):new Point(door,split),f=alongX?new Point(split-2,door):new Point(door,split-2),s=alongX?new Point(split+2,door):new Point(door,split+2);
                        if(parents[at(f.x(),f.z())]>=0&&parents[at(s.x(),s.z())]>=0&&parents[at(d.x(),d.z())]>=0){divisions.add(new Division(m.id(),m.role(),secondary(m.role()),d,f,s,top,3));return true;}}
                    for(int k:added){b[k]=AIR;edits.clear(k);}
                }
            }return false;
        }
        Result build(){buttresses();gateDetails();cornices();for(var m:comp.masses())partition(m);Mesh out=mesh();if(routes(out)<0)throw new IllegalStateException("refined routes invalid");BitSet grounded=grounded(out);for(int k=0;k<b.length;k++)if(b[k]!=AIR&&!grounded.get(k))throw new IllegalStateException("refinement detached block");int steps=0;int[] y=new int[p];Arrays.fill(y,-1);for(var v:base.culture().roofs())y[at(v.x(),v.z())]=v.y();for(int i=0;i<p;i++)if(y[i]>=0&&i%n<n-1&&y[i+1]>=0&&owner[i]==owner[i+1]&&Math.abs(y[i]-y[i+1])>=2)steps++;
            Map<Integer,Integer> peaks=new HashMap<>();for(var v:base.culture().crowns())peaks.merge(v.tower(),v.y(),Math::max);
            return new Result(out,divisions,buttresses,gatePiers,corniceBlocks,steps,new HashSet<>(peaks.values()).size());}
    }
}
