package com.bannerclaim;

import java.nio.file.*;
import java.util.*;

public final class HoldingFootprintPolicyAudit {
    private static int checks;
    private static void check(boolean result,String message){if(!result)throw new AssertionError(message);checks++;}
    public static void main(String[] args)throws Exception {
        int[] structure={9,12,16,20}, claim={11,14,18,22}, old={3,6,9,12}, prices={655,1610,2810}, growth={54,146,266};
        for(int i=0;i<4;i++){
            int tier=i+1;check(HoldingFootprintPolicy.structureWidth(tier)==structure[i],"structure");
            check(HoldingFootprintPolicy.claimWidth(tier)==claim[i]&&claim[i]-structure[i]==2,"one chunk buffer per side");
            check(HoldingFootprintPolicy.maxForFort(i)==claim[i],"fort gate");
            check(HoldingFootprintPolicy.visualTier(claim[i],false,true)==tier,"buffered visual tier");
            check(HoldingFootprintPolicy.militaryRank(claim[i],false,true)==old[i],"military cap");
            check(HoldingFootprintPolicy.visualTier(structure[i],false,false)==tier,"old modern tier");
            check(HoldingFootprintPolicy.visualTier(old[i],true,false)==tier,"historic tier");
            check(HoldingFootprintPolicy.supportsExisting(claim[i],false,true,i),"fort supports existing");
            if(i<3){
                check(HoldingFootprintPolicy.nextClaimWidth(claim[i],false,true)==claim[i+1],"direct next tier");
                check(!HoldingFootprintPolicy.canUpgrade(claim[i],false,true,i),"locked until next fortification level");
                check(HoldingFootprintPolicy.canUpgrade(claim[i],false,true,i+1),"next fortification unlocks tier");
                check(HoldingFootprintPolicy.tierPrice(claim[i],false,true)==prices[i],"exact aggregate price");
                check(HoldingFootprintPolicy.tierGrowth(claim[i],false,true)==growth[i],"exact aggregate growth");
                int sum=0;for(int w=structure[i]+1;w<=structure[i+1];w++)sum+=(HoldingFootprintPolicy.expansionPrice(w,false)*87+99)/100;
                check(HoldingFootprintPolicy.tierPrice(claim[i],false,true,p->(p*87+99)/100)==sum,"exact identity rounding");
                check(!HoldingFootprintPolicy.canExpandTo(claim[i],claim[i]+1,3),"no incremental purchase");
                check(!HoldingFootprintPolicy.supportsExisting(claim[i+1],false,true,i),"prevent fort downgrade");
            }
        }
        check(HoldingFootprintPolicy.nextClaimWidth(22,false,true)==0,"maximum");
        check(HoldingFootprintPolicy.nextClaimWidth(20,false,false)==22,"old maximum migration");
        check(HoldingFootprintPolicy.tierPrice(20,false,false)==0,"free buffer only");
        check(HoldingFootprintPolicy.nextClaimWidth(12,true,false)==22,"legacy citadel migration");
        check(HoldingFootprintPolicy.tierPrice(11,false,false)==HoldingFootprintPolicy.expansionPrice(12,false),"old paid improvements credited");
        check(HoldingFootprintPolicy.tierGrowth(11,false,false)==HoldingFootprintPolicy.expansionGrowth(12,false),"old growth credited");
        for(int w=3;w<=12;w++)check(HoldingFootprintPolicy.militaryRank(w,true,false)==w,"legacy deployed capacity remains");
        for(int w=9;w<=20;w++)check(HoldingFootprintPolicy.militaryRank(w,false,false)>=3&&HoldingFootprintPolicy.militaryRank(w,false,false)<=12,"unbuffered capacity preserved");
        check(!HoldingFootprintPolicy.fitsWithMargin(9,113,100),"reject oversized design");
        check(HoldingFootprintPolicy.fitsWithMargin(9,112,112),"exact margin accepted");
        int catalogue=0;
        if(args.length>0){
            List<String> lines=Files.readAllLines(Path.of(args[0]));int[] counts=new int[4];
            for(int i=1;i<lines.size();i++){
                String[] f=lines.get(i).split(",",-1);int tier=Integer.parseInt(f[3]);int w=Integer.parseInt(f[6]),d=Integer.parseInt(f[8]);
                check(HoldingFootprintPolicy.fitsWithMargin(structure[tier-1],w,d),"architecture fit "+f[0]);
                // Check every possible within-chunk core offset, including even-width asymmetry.
                for(int offset=0;offset<16;offset++){
                    int left=-(claim[tier-1]/2)*16,right=left+claim[tier-1]*16-1;
                    check(offset-w/2>=left+16&&offset-w/2+w-1<=right-16,"x buffer "+f[0]);
                    check(offset-d/2>=left+16&&offset-d/2+d-1<=right-16,"z buffer "+f[0]);
                }
                counts[tier-1]++;catalogue++;
            }
            for(int n:counts)check(n==66,"complete tier");
        }
        System.out.println("PASS "+checks+" buffered-tier footprint checks; "+catalogue+" catalogue configurations");
    }
}
