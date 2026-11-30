package com.bannerclaim;

import java.util.Arrays;

/** Pure terrain policy for the live catalogue. Heights refer to the top solid block,
 * not the air above it. The source fixture itself is never deformed. */
final class HoldingTerrainMath {
    static final int BLEND=16, MAX_EARTHWORK=32, ROAD_HALF_WIDTH=2;
    private HoldingTerrainMath(){}
    static int chooseBase(int[] ground,int approach,int buildingHeight){
        if(ground.length==0||buildingHeight<4)throw new IllegalArgumentException("No foundation surface");
        int[] sorted=ground.clone();Arrays.sort(sorted);
        int median=sorted[sorted.length/2];
        // The road starts at the entrance's bottom layer. Also ensure that the
        // cut cannot leave a ceiling of natural terrain above the fixture.
        int low=Math.max(approach-BLEND,sorted[sorted.length-1]-Math.min(MAX_EARTHWORK,buildingHeight-3));
        int high=Math.min(approach+BLEND,sorted[0]+MAX_EARTHWORK-1);
        if(low>high)throw new IllegalArgumentException("Site relief exceeds earthwork/entrance limit");
        return Math.max(low,Math.min(high,median));
    }
    static boolean coarseSuitable(int[] heights){
        if(heights.length==0)return false;
        int min=Integer.MAX_VALUE,max=Integer.MIN_VALUE;
        for(int h:heights){min=Math.min(min,h);max=Math.max(max,h);}
        return max-min<=48;
    }
    static int foundationDepth(int base,int bearingY){
        int depth=base-bearingY-1;
        if(depth<0||depth>=MAX_EARTHWORK)throw new IllegalArgumentException("No bearing ground within safe foundation depth");
        return depth;
    }
    /** Distance from the actual foundation, not the bounding box: corners blend too. */
    static int[] distances(int w,int d,boolean[] foundation){
        if(w<1||d<1||foundation.length!=w*d)throw new IllegalArgumentException("Bad footprint");
        int[] distance=new int[w*d],queue=new int[w*d];Arrays.fill(distance,BLEND+1);
        int head=0,tail=0;
        for(int i=0;i<foundation.length;i++)if(foundation[i]){distance[i]=0;queue[tail++]=i;}
        while(head<tail){int i=queue[head++],x=i%w,z=i/w,n=distance[i]+1;
            if(n>BLEND)continue;
            if(x>0&&distance[i-1]>n){distance[i-1]=n;queue[tail++]=i-1;}
            if(x+1<w&&distance[i+1]>n){distance[i+1]=n;queue[tail++]=i+1;}
            if(z>0&&distance[i-w]>n){distance[i-w]=n;queue[tail++]=i-w;}
            if(z+1<d&&distance[i+w]>n){distance[i+w]=n;queue[tail++]=i+w;}
        }
        return distance;
    }
    /** Smoothstep from the retaining apron to original elevation. */
    static int blendHeight(int apron,int natural,int distance){
        if(distance<=0)return apron;if(distance>=BLEND)return natural;
        double t=distance/(double)BLEND; t=t*t*(3-2*t);
        return apron+(int)Math.round((natural-apron)*t);
    }
    static int roadHeight(int entrance,int end,int step){
        if(step<0||step>BLEND||Math.abs(end-entrance)>BLEND)
            throw new IllegalArgumentException("Entrance cannot connect within landscaping buffer");
        return entrance+(int)Math.round((end-entrance)*step/(double)BLEND);
    }
    static boolean insideClaim(int centerX,int centerZ,int width,int minX,int maxX,int minZ,int maxZ){
        int cx=(centerX>>4)-width/2,cz=(centerZ>>4)-width/2;
        return minX>=cx*16&&maxX<(cx+width)*16&&minZ>=cz*16&&maxZ<(cz+width)*16;
    }
}
