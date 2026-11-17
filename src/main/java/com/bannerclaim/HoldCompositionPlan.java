package com.bannerclaim;

import java.util.*;

/** V3: move intact authored modules and attach new rooms through verified wall openings. */
final class HoldCompositionPlan {
    enum Kind { AIR, STONE, POST, WALL, FLOOR, GLASS, TRIM, ROOF, NORTH, EAST, SOUTH, WEST, LADDER_N, LADDER_E, LADDER_S, LADDER_W, BENCH, WORKBENCH, HAY }
    record Pos(int x,int y,int z) {}
    record Edit(Pos pos,Kind kind) {}
    record Move(int x0,int x1,int z0,int z1,int dx,int dz) {}
    record Report(int moved,int wings,int towers) {}
    interface Grid {
        boolean clear(int x,int y,int z);
        boolean solid(int x,int y,int z);
        boolean masonry(int x,int y,int z);
        boolean reserved(int x,int z);
        void move(Move m,int ground,int h);
        void apply(List<Edit> edits);
    }
    private final Grid grid;
    private final int w,h,d,tier,g;
    private final Random rng;
    private final String culture;
    private HoldCompositionPlan(Grid grid,int w,int h,int d,int tier,String culture,long seed){
        this.grid=grid;this.w=w;this.h=h;this.d=d;this.tier=tier;this.g=tier==3?24:0;
        this.culture=culture;rng=new Random(seed^0x63ecafd9b03f46a1L);
    }
    static Report generate(Grid grid,int w,int h,int d,int tier,String culture,long seed){
        if(tier<1||tier>4||w!=d||w!=new int[]{0,41,129,149,209}[tier])return new Report(0,0,0);
        HoldCompositionPlan p=new HoldCompositionPlan(grid,w,h,d,tier,culture,seed);
        int moved=p.modules(),wings=0,towers=0;
        int count=tier<=2?1:tier==3?2:3;
        for(int i=0;i<count;i++){
            boolean tall=tier>=3&&p.rng.nextBoolean();
            if(tall&&p.annex(true))towers++;
            else if(p.annex(false))wings++;
        }
        return new Report(moved,wings,towers);
    }
    private boolean inside(int x,int y,int z){return x>0&&x<w-1&&z>0&&z<d-1&&y>=0&&y<h;}
    private boolean clear(int x,int y,int z){return inside(x,y,z)&&!grid.reserved(x,z)&&grid.clear(x,y,z);}
    // Bounding boxes of disconnected authored above-ground building volumes.
    private int[][] boxes(){return switch(tier){
        case 1->new int[][]{};
        case 2->new int[][]{{16,38,20,42},{90,112,20,42},{16,32,46,80},{96,112,46,80},{18,37,88,111},{91,111,88,111}};
        case 3->new int[][]{{18,40,21,51},{108,130,21,51},{19,39,64,88},{109,129,64,88},{18,40,101,127},{108,130,101,127}};
        default->new int[][]{{17,37,42,82},{171,191,42,82},{18,37,88,123},{171,190,88,123},{20,59,151,182},{149,188,151,182}};
    };}
    private boolean inBox(int x,int z,int[] b){return x>=b[0]&&x<=b[1]&&z>=b[2]&&z<=b[3];}
    private boolean movable(int[] b,int dx,int dz){
        int x0=b[0],x1=b[1],z0=b[2],z1=b[3];
        // Never detach a structure touching another volume. Validate an open ring around the source.
        for(int x=x0-1;x<=x1+1;x++)for(int z=z0-1;z<=z1+1;z++){
            if(!inside(x,g+1,z)||grid.reserved(x,z))return false;
            if(!inBox(x,z,b))for(int y=g+1;y<h;y++)if(!grid.clear(x,y,z))return false;
        }
        // Keep translated building and a two-block walking margin clear of other volumes.
        for(int x=x0+dx-2;x<=x1+dx+2;x++)for(int z=z0+dz-2;z<=z1+dz+2;z++){
            if(!inside(x,g+1,z)||grid.reserved(x,z)||!grid.solid(x,g,z))return false;
            if(!inBox(x,z,b))for(int y=g+1;y<h;y++)if(!grid.clear(x,y,z))return false;
        }
        return true;
    }
    private int modules(){
        List<int[]> boxes=new ArrayList<>(Arrays.asList(boxes()));Collections.shuffle(boxes,rng);
        int moved=0,target=tier==2?2:tier==3?3:4;
        for(int[] b:boxes){
            List<int[]> options=new ArrayList<>();
            for(int v:new int[]{-5,-4,-3,3,4,5}){options.add(new int[]{v,0});options.add(new int[]{0,v});}
            Collections.shuffle(options,rng);
            for(int[] offset:options)if(movable(b,offset[0],offset[1])){
                grid.move(new Move(b[0],b[1],b[2],b[3],offset[0],offset[1]),g,h);moved++;break;
            }
            if(moved>=target)break;
        }
        return moved;
    }
    private Pos pos(int x,int z,int dx,int dz,int f,int q,int y){return new Pos(x+dx*f+dz*q,g+y,z+dz*f-dx*q);}
    private Kind facing(int dx,int dz,boolean ladder){
        return dx==1?(ladder?Kind.LADDER_E:Kind.EAST):dx==-1?(ladder?Kind.LADDER_W:Kind.WEST):dz==1?(ladder?Kind.LADDER_S:Kind.SOUTH):(ladder?Kind.LADDER_N:Kind.NORTH);
    }
    private boolean solid(Pos p){return inside(p.x,p.y,p.z)&&grid.solid(p.x,p.y,p.z);}
    private boolean clear(Pos p){return clear(p.x,p.y,p.z);}
    private boolean masonry(Pos p){return inside(p.x,p.y,p.z)&&!grid.reserved(p.x,p.z)&&grid.masonry(p.x,p.y,p.z);}
    private boolean annex(boolean tall){
        int[][] bounds={{0,0,0,0},{17,23,5,11},{48,80,16,39},{47,101,17,63},{55,154,27,98}};
        int[] b=bounds[tier];List<int[]> anchors=new ArrayList<>();
        for(int x=b[0];x<=b[1];x++)for(int z=b[2];z<=b[3];z++)for(int[] dir:new int[][]{{1,0},{-1,0},{0,1},{0,-1}}){
            // Preserve the central courtyard approach/siege lane.
            if(tier>1&&dir[0]==0&&Math.abs(x-w/2)<6)continue;
            if(masonry(pos(x,z,dir[0],dir[1],0,0,1))&&clear(pos(x,z,dir[0],dir[1],-1,0,1))&&clear(pos(x,z,dir[0],dir[1],1,0,1)))anchors.add(new int[]{x,z,dir[0],dir[1]});
        }
        Collections.shuffle(anchors,rng);
        for(int[] a:anchors){
            int radius=tier==1?1:tall?3:3+rng.nextInt(tier==4?3:2),length=tier==1?3:tall?6+rng.nextInt(2):5+rng.nextInt(tier==4?5:3);
            if(attach(a[0],a[1],a[2],a[3],radius,length,tall))return true;
            if(tier>1&&attach(a[0],a[1],a[2],a[3],2,4,tall))return true;
        }
        return false;
    }
    private boolean attach(int x,int z,int dx,int dz,int r,int l,boolean tall){
        int wall=tier==1?3:tall?8:r==2?3:4+rng.nextInt(2);
        // Cut only two verified full masonry cells. Keep the existing lintel and avoid interior furniture.
        for(int y=1;y<=2;y++)if(!masonry(pos(x,z,dx,dz,0,0,y))||!clear(pos(x,z,dx,dz,-1,0,y)))return false;
        if(!solid(pos(x,z,dx,dz,-1,0,0))||!masonry(pos(x,z,dx,dz,0,0,3)))return false;
        // Require a genuine continuous host facade at the seam, not a detached pillar.
        for(int q=-r;q<=r;q++)for(int y=1;y<=3;y++)if(!solid(pos(x,z,dx,dz,0,q,y)))return false;
        // Require a clear external envelope and uninterrupted solid courtyard support.
        int roofMax=wall+1+r;
        int margin=tier==1?1:2;
        for(int f=1;f<=l+margin;f++)for(int q=-r-margin;q<=r+margin;q++){
            if(!solid(pos(x,z,dx,dz,f,q,0)))return false;
            int top=f<=l&&Math.abs(q)<=r?roofMax:2;
            for(int y=1;y<=top;y++)if(!clear(pos(x,z,dx,dz,f,q,y)))return false;
        }
        Map<Pos,Kind> edits=new LinkedHashMap<>();
        for(int y=1;y<=2;y++)edits.put(pos(x,z,dx,dz,0,0,y),Kind.AIR);
        for(int f=1;f<=l;f++)for(int q=-r;q<=r;q++){
            boolean side=Math.abs(q)==r,end=f==l;
            for(int y=1;y<=wall;y++)if(side||end||f==1){
                // Inner face has a matching doorway; the outer wing has its own side windows.
                if(f==1&&!side&&Math.abs(q)<=0&&y<=2)continue;
                if(f==1&&!side&&y>=3){edits.put(pos(x,z,dx,dz,f,q,y),Kind.WALL);continue;}
                boolean corner=side&&(f==1||end);
                Kind kind=corner?Kind.POST:y==1?Kind.STONE:y==wall?Kind.TRIM:(y==2||tall&&y==6)&&!corner&&(f+q)%3==0?Kind.GLASS:Kind.WALL;
                edits.put(pos(x,z,dx,dz,f,q,y),kind);
            }
            if(tall&&!side&&!end&&f>1){
                boolean hatch=f==2&&q==-r+1;
                if(!hatch)edits.put(pos(x,z,dx,dz,f,q,4),Kind.FLOOR);
            }
            boolean stepped=culture.equals("dwarven")||culture.equals("desert_sultanate")||culture.equals("orcish");
            int rise=stepped?(r-Math.abs(q))/2:r-Math.abs(q);
            Kind roof=stepped||q==0?Kind.ROOF:facing(-dz*Integer.signum(q),dx*Integer.signum(q),false);
            for(int y=wall+1;y<wall+1+rise;y++)if(f==1||end)edits.put(pos(x,z,dx,dz,f,q,y),Kind.WALL);
            edits.put(pos(x,z,dx,dz,f,q,wall+1+rise),roof);
        }
        if(tall)for(int y=1;y<=5;y++){
            // A continuous solid post behind the ladder keeps glazing out of its support column.
            edits.put(pos(x,z,dx,dz,2,-r,y),Kind.POST);
            edits.put(pos(x,z,dx,dz,2,-r+1,y),facing(dz,-dx,true));
        }
        if(r>1)edits.put(pos(x,z,dx,dz,l-1,r-1,1),tall?Kind.HAY:Kind.WORKBENCH);
        if(l>=6)edits.put(pos(x,z,dx,dz,l-2,r-1,1),Kind.BENCH);
        List<Edit> result=new ArrayList<>();for(var e:edits.entrySet())result.add(new Edit(e.getKey(),e.getValue()));
        grid.apply(List.copyOf(result));return true;
    }
}
