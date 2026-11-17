package com.bannerclaim;

import java.util.*;

/** Original additive architecture grammar, in authored (unrotated) schematic coordinates. */
final class HoldArchitecturePlan {
    enum Kind { STONE, POST, WALL, ROOF, TRIM, NORTH, EAST, SOUTH, WEST, GLASS, BENCH, WORKBENCH, HAY, ANVIL }
    enum Roof { GABLE, HIP, STEPPED, SPIRE }
    record Cell(int x,int y,int z,Kind kind) {}
    record Feature(String type,List<Cell> cells) {}
    interface Grid {
        boolean clear(int x,int y,int z);
        boolean support(int x,int y,int z);
        boolean courtyard(int x,int y,int z);
    }
    private final Grid grid;
    private final int w,h,d,tier,ground;
    private final Random random;
    private final String culture;
    private final Set<Long> occupied=new HashSet<>();
    private final List<Feature> features=new ArrayList<>();
    private HoldArchitecturePlan(Grid grid,int w,int h,int d,int tier,String culture,long seed){
        this.grid=grid;this.w=w;this.h=h;this.d=d;this.tier=tier;this.ground=tier==3?24:0;
        this.culture=culture;random=new Random(seed ^ 0xc2b2ae3d27d4eb4fL);
    }
    static int height(int tier,int original){return tier==2?original+14:original;}
    static List<Feature> generate(Grid grid,int w,int h,int d,int tier,String culture,long seed){
        if(w!=d||tier<1||tier>4)return List.of();
        HoldArchitecturePlan p=new HoldArchitecturePlan(grid,w,h,d,tier,culture,seed);
        p.towers();p.gate();p.courtyard();return List.copyOf(p.features);
    }
    private long key(int x,int y,int z){return ((long)y*d+z)*w+x;}
    private boolean inside(int x,int y,int z){return x>=0&&x<w&&y>=0&&y<h&&z>=0&&z<d;}
    private boolean clear(int x,int y,int z){return inside(x,y,z)&&grid.clear(x,y,z)&&!occupied.contains(key(x,y,z));}
    private boolean accept(String type,List<Cell> cells){
        if(cells.isEmpty())return false;
        Set<Long> keys=new HashSet<>();
        for(Cell c:cells)if(!clear(c.x,c.y,c.z)||!keys.add(key(c.x,c.y,c.z)))return false;
        occupied.addAll(keys);features.add(new Feature(type,List.copyOf(cells)));return true;
    }
    private Roof roof(){
        Roof[] choices=switch(culture){
            case "desert_sultanate"->new Roof[]{Roof.HIP,Roof.STEPPED};
            case "dwarven","orcish"->new Roof[]{Roof.STEPPED,Roof.GABLE};
            case "elvish","undead","demon"->new Roof[]{Roof.HIP,Roof.SPIRE,Roof.GABLE};
            default->new Roof[]{Roof.GABLE,Roof.HIP,Roof.STEPPED};
        };
        return choices[random.nextInt(choices.length)];
    }
    private void addRoof(List<Cell> cells,int cx,int cy,int cz,int rx,int rz,Roof roof,boolean alongZ){
        for(int dz=-rz;dz<=rz;dz++)for(int dx=-rx;dx<=rx;dx++){
            int ix=rx-Math.abs(dx),iz=rz-Math.abs(dz),edge=Math.min(ix,iz);
            int rise=switch(roof){case GABLE->alongZ?ix:iz;case HIP->edge;case STEPPED->edge/2;case SPIRE->edge*2;};
            int x=cx+dx,z=cz+dz,y=cy+rise;
            if(roof==Roof.SPIRE&&edge>0)cells.add(new Cell(x,y-1,z,Kind.ROOF));
            Kind shape=Kind.ROOF;
            boolean slope=roof!=Roof.STEPPED;
            if(slope){
                if(roof==Roof.GABLE){if(alongZ&&dx!=0)shape=dx<0?Kind.EAST:Kind.WEST;else if(!alongZ&&dz!=0)shape=dz<0?Kind.SOUTH:Kind.NORTH;}
                else if(ix<=iz&&dx!=0)shape=dx<0?Kind.EAST:Kind.WEST;
                else if(dz!=0)shape=dz<0?Kind.SOUTH:Kind.NORTH;
            }else if(edge==0)shape=Kind.TRIM;
            cells.add(new Cell(x,y,z,shape));
        }
    }
    private boolean crown(String type,int cx,int cz,int deck,int rx,int rz,int postX,int postZ,int eave,Roof roof){
        List<Cell> cells=new ArrayList<>();int posts=0;
        for(int sx:new int[]{-1,1})for(int sz:new int[]{-1,1}){
            int x=cx+sx*postX,z=cz+sz*postZ;
            if(!inside(x,deck,z)||!grid.support(x,deck,z))continue;
            boolean free=true;for(int y=deck+1;y<eave;y++)if(!clear(x,y,z)){free=false;break;}
            if(!free)continue;
            posts++;for(int y=deck+1;y<eave;y++)cells.add(new Cell(x,y,z,Kind.POST));
        }
        if(posts<3)return false;
        // The beam ring ties the posts to the roof while leaving every tower side open.
        for(int dx=-postX;dx<=postX;dx++)for(int dz=-postZ;dz<=postZ;dz++)if(Math.abs(dx)==postX||Math.abs(dz)==postZ)
            cells.add(new Cell(cx+dx,eave,cz+dz,Kind.TRIM));
        addRoof(cells,cx,eave+1,cz,rx,rz,roof,random.nextBoolean());
        return accept(type,cells);
    }
    private void towers(){
        int c=new int[]{0,2,7,9,10}[tier],deck=new int[]{0,12,50,77,74}[tier];
        int max=new int[]{0,2,5,6,7}[tier];
        List<Integer> order=new ArrayList<>(List.of(0,1,2,3));Collections.shuffle(order,random);
        int count=2+random.nextInt(3);
        for(int q:order.subList(0,count)){
            int x=(q&1)==0?c:w-1-c,z=(q&2)==0?c:d-1-c;
            for(int attempt=0;attempt<8;attempt++){
                int r=tier==1?2:Math.max(3,max-random.nextInt(2));
                int post=tier==1?1:r-1;
                // Avoid the lanterns on the original tier-2/3 roof decks.
                if(tier==2&&post==3)post=2;if(tier==3&&post==4)post=3;
                int eave=deck+(tier==1?4:4+random.nextInt(tier==4?7:4));
                Roof shape=roof();if(tier==1&&shape==Roof.SPIRE)shape=Roof.HIP;
                if(crown("tower-"+q,x,z,deck,r,r,post,post,eave,shape))break;
            }
        }
    }
    private void gate(){
        if(tier==1||random.nextInt(4)==0)return;
        int z=new int[]{0,0,121,139,196}[tier],deck=new int[]{0,0,25,57,40}[tier];
        int rx=tier==2?5:6,rz=tier==2?3:4;
        for(int attempt=0;attempt<4;attempt++)if(crown("gatehouse",w/2,z,deck,rx,rz,rx-1,rz-1,
            deck+4+random.nextInt(4),roof()))break;
    }
    private boolean plot(int cx,int cz,int rx,int rz,int margin){
        for(int z=cz-rz-margin;z<=cz+rz+margin;z++)for(int x=cx-rx-margin;x<=cx+rx+margin;x++){
            if(!inside(x,ground,z)||!grid.support(x,ground,z))return false;
            if(Math.abs(x-cx)<=rx&&Math.abs(z-cz)<=rz&&!grid.courtyard(x,ground,z))return false;
            // Keep the margin open to walking at ground level and the whole building envelope clear.
            for(int y=ground+1;y<=ground+2;y++)if(!clear(x,y,z))return false;
        }
        return true;
    }
    private boolean building(int cx,int cz,int rx,int rz,int role,boolean east){
        int margin=tier==1?1:2;
        if(!plot(cx,cz,rx+1,rz+1,margin))return false;
        int wallHeight=tier==1?3:3+random.nextInt(tier==4?4:3),base=ground+1;
        boolean open=role==0||tier==1;
        List<Cell> cells=new ArrayList<>();
        for(int dz=-rz;dz<=rz;dz++)for(int dx=-rx;dx<=rx;dx++){
            int x=cx+dx,z=cz+dz;
            boolean corner=Math.abs(dx)==rx&&Math.abs(dz)==rz;
            boolean edge=Math.abs(dx)==rx||Math.abs(dz)==rz;
            boolean door=dx==(east?rx:-rx)&&Math.abs(dz)<=1;
            for(int y=0;y<wallHeight;y++){
                if(corner)cells.add(new Cell(x,base+y,z,Kind.POST));
                else if(edge&&!open&&!(door&&y<2)){
                    Kind kind=y==0?Kind.STONE:y==1&&(Math.abs(dx+dz)%3==0)?Kind.GLASS:y==wallHeight-1?Kind.TRIM:Kind.WALL;
                    cells.add(new Cell(x,base+y,z,kind));
                }else if(edge&&open&&y==wallHeight-1)cells.add(new Cell(x,base+y,z,Kind.TRIM));
            }
        }
        // Furniture remains against the back wall, never across the three-wide side entry.
        int back=cx+(east?-rx+1:rx-1);
        cells.add(new Cell(back,base,cz-rz+1,role==2?Kind.ANVIL:role==1?Kind.HAY:Kind.WORKBENCH));
        if(rz>=3)cells.add(new Cell(back,base,cz+rz-1,role==1?Kind.HAY:Kind.BENCH));
        Roof shape=roof();if(tier==1&&shape==Roof.SPIRE)shape=Roof.HIP;
        addRoof(cells,cx,base+wallHeight,cz,rx+1,rz+1,shape,true);
        return accept(switch(role){case 0->"market";case 1->"storehouse";default->"workshop";},cells);
    }
    private void courtyard(){
        int[][] sites=switch(tier){
            case 1->new int[][]{{8,30}};
            case 2->new int[][]{{51,78}};
            case 3->new int[][]{{53,106}};
            default->new int[][]{{84,118},{78,156},{84,164},{23,134}};
        };
        for(int i=0;i<sites.length;i++)for(int side=0;side<2;side++){
            if(i>0&&random.nextBoolean())continue;
            int x=side==0?sites[i][0]:w-1-sites[i][0],z=sites[i][1];
            for(int tryNo=0;tryNo<12;tryNo++){
                int rx=tier==1?1:2+random.nextInt(tier==4?4:2),rz=tier==1?1:3+random.nextInt(tier==4?4:2);
                int jx=tier==1?0:random.nextInt(5)-2,jz=tier==1?0:random.nextInt(5)-2;
                if(building(x+jx,z+jz,rx,rz,random.nextInt(3),side==0))break;
            }
        }
    }
}
