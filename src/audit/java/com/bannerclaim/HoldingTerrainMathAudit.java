package com.bannerclaim;

import java.util.Arrays;
import java.util.Random;

/** Pure Java 21 audit for the recovered V80a terrain mathematics. */
public final class HoldingTerrainMathAudit {
    private static int checks;
    private static void check(boolean ok,String message){checks++;if(!ok)throw new AssertionError(message);}
    private static void fails(Runnable r,String message){try{r.run();}catch(IllegalArgumentException e){check(true,message);return;}throw new AssertionError("Expected rejection: "+message);}
    private static int oracleBlend(int apron,int natural,int distance){
        if(distance<=0)return apron;if(distance>=16)return natural;
        double t=distance/16.0;t=t*t*(3-2*t);return apron+(int)Math.round((natural-apron)*t);
    }
    private static int oracleRoad(int entrance,int end,int step){return entrance+(int)Math.round((end-entrance)*step/16.0);}
    private static int oracleDistance(int w,int d,boolean[] mask,int x,int z){
        int best=17;for(int i=0;i<mask.length;i++)if(mask[i]){int dx=i%w-x,dz=i/w-z;best=Math.min(best,Math.abs(dx)+Math.abs(dz));}
        return Math.min(17,best);
    }
    public static void main(String[] args){
        check(HoldingTerrainMath.chooseBase(new int[]{64,64,64},64,20)==64,"flat");
        check(HoldingTerrainMath.chooseBase(new int[]{60,64,68,72,76},60,20)==68,"median");
        fails(()->HoldingTerrainMath.chooseBase(new int[]{20,80,120},64,20),"relief reject");
        fails(()->HoldingTerrainMath.chooseBase(new int[]{100,100,100},20,20),"approach reject");
        check(HoldingTerrainMath.coarseSuitable(new int[]{40,60,80,88}),"coarse suitable");
        check(!HoldingTerrainMath.coarseSuitable(new int[]{40,89}),"coarse reject");
        Random r=new Random(0x5638304155444954L);
        for(int n=0;n<10000;n++){
            int len=1+r.nextInt(64),approach=-64+r.nextInt(256),height=4+r.nextInt(48);
            int[] ground=new int[len];for(int i=0;i<len;i++)ground[i]=-64+r.nextInt(256);
            int[] sorted=ground.clone();Arrays.sort(sorted);int median=sorted[len/2];
            int low=Math.max(approach-16,sorted[len-1]-Math.min(32,height-3));
            int high=Math.min(approach+16,sorted[0]+31);
            if(low>high)fails(()->HoldingTerrainMath.chooseBase(ground,approach,height),"random infeasible base");
            else check(HoldingTerrainMath.chooseBase(ground,approach,height)==Math.max(low,Math.min(high,median)),"random base oracle");
            int min=Integer.MAX_VALUE,max=Integer.MIN_VALUE;for(int h:ground){min=Math.min(min,h);max=Math.max(max,h);}
            check(HoldingTerrainMath.coarseSuitable(ground)==(max-min<=48),"coarse oracle");
            int base=-64+r.nextInt(256),depth=r.nextInt(32);
            check(HoldingTerrainMath.foundationDepth(base,base-depth-1)==depth,"depth oracle");
            fails(()->HoldingTerrainMath.foundationDepth(base,base-33),"depth 33 reject");
        }
        for(int n=0;n<4000;n++){
            int w=1+r.nextInt(32),d=1+r.nextInt(32);
            boolean[] mask=new boolean[w*d];for(int i=0;i<mask.length;i++)mask[i]=r.nextInt(5)==0;
            int[] actual=HoldingTerrainMath.distances(w,d,mask);
            for(int z=0;z<d;z++)for(int x=0;x<w;x++)check(actual[z*w+x]==oracleDistance(w,d,mask,x,z),"distance oracle");
        }
        for(int n=0;n<50000;n++){
            int apron=-128+r.nextInt(512),natural=-128+r.nextInt(512),distance=r.nextInt(18);
            check(HoldingTerrainMath.blendHeight(apron,natural,distance)==oracleBlend(apron,natural,distance),"blend oracle");
            int entrance=-128+r.nextInt(512),delta=-16+r.nextInt(33),end=entrance+delta,step=r.nextInt(17);
            check(HoldingTerrainMath.roadHeight(entrance,end,step)==oracleRoad(entrance,end,step),"road oracle");
            fails(()->HoldingTerrainMath.roadHeight(entrance,entrance+17,step),"road steep reject");
            int last=entrance;for(int s=1;s<=16;s++){int y=HoldingTerrainMath.roadHeight(entrance,end,s);check(Math.abs(y-last)<=1,"road step");last=y;}
            check(last==end,"road endpoint");
            int cx=-2000+r.nextInt(4001),cz=-2000+r.nextInt(4001),width=1+r.nextInt(22);
            int minX=-10000+r.nextInt(20000),maxX=minX+r.nextInt(500),minZ=-10000+r.nextInt(20000),maxZ=minZ+r.nextInt(500);
            int claimX=(cx>>4)-width/2,claimZ=(cz>>4)-width/2;
            check(HoldingTerrainMath.insideClaim(cx,cz,width,minX,maxX,minZ,maxZ)==(minX>=claimX*16&&maxX<(claimX+width)*16&&minZ>=claimZ*16&&maxZ<(claimZ+width)*16),"claim oracle");
        }
        System.out.println("HoldingTerrainMath audit passed: "+checks+" assertions; seed 0x5638304155444954");
    }
}
