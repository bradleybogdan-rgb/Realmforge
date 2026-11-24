package com.bannerclaim;

import java.nio.file.*;
import java.util.*;

public final class HoldingFootprintPolicyAudit {
    private static int checks;
    private static void check(boolean result,String message){
        if(!result)throw new AssertionError(message);
        checks++;
    }
    public static void main(String[] args)throws Exception {
        int[] milestones={9,12,16,20};
        int[] old={3,6,9,12};
        for(int i=0;i<4;i++){
            check(HoldingFootprintPolicy.maxForFort(i)==milestones[i],"fort gate "+i);
            check(HoldingFootprintPolicy.visualTier(milestones[i],false)==i+1,"visual milestone "+i);
            check(HoldingFootprintPolicy.militaryRank(milestones[i],false)==old[i],"military normalization "+i);
            check(HoldingFootprintPolicy.visualTier(old[i],true)==i+1,"legacy visual tier "+i);
        }
        for(int size=3;size<=20;size++){
            check(HoldingFootprintPolicy.militaryRank(size,true)==Math.min(12,size),"legacy preserved "+size);
            check(HoldingFootprintPolicy.militaryRank(size,false)>=3&&HoldingFootprintPolicy.militaryRank(size,false)<=12,"bounded military scale "+size);
            if(size<20){
                check(HoldingFootprintPolicy.militaryRank(size+1,false)>=HoldingFootprintPolicy.militaryRank(size,false),"no capacity regression "+size);
                check(HoldingFootprintPolicy.expansionPrice(size+1,false)>0&&HoldingFootprintPolicy.expansionGrowth(size+1,false)>0,"positive purchase "+size);
                for(int fort=0;fort<4;fort++)check(HoldingFootprintPolicy.canExpandTo(size,size+1,fort)==(size+1<=milestones[fort]),"expansion gate "+size+"/"+fort);
                if(size>=4)check(HoldingFootprintPolicy.expansionPrice(size+1,false)>=HoldingFootprintPolicy.expansionPrice(size,false),"monotonic cost "+size);
            }
        }
        check(!HoldingFootprintPolicy.canExpandTo(20,21,3),"no 21x21");
        check(!HoldingFootprintPolicy.canExpandTo(12,11,3),"no contraction via upgrade");
        check(!HoldingFootprintPolicy.fitsWithMargin(9,113,100),"reject oversized margin");
        check(HoldingFootprintPolicy.fitsWithMargin(9,112,112),"exact margin accepted");
        int catalogueCount=0;
        if(args.length>0){
            List<String> lines=Files.readAllLines(Path.of(args[0]));
            int[] counts=new int[4];
            for(int i=1;i<lines.size();i++){
                String[] f=lines.get(i).split(",",-1);
                int tier=Integer.parseInt(f[3]);
                check(HoldingFootprintPolicy.fitsWithMargin(milestones[tier-1],Integer.parseInt(f[6]),Integer.parseInt(f[8])),"catalogue fit "+f[0]);
                counts[tier-1]++;catalogueCount++;
            }
            for(int n:counts)check(n==66,"complete tier catalogue");
        }
        System.out.println("PASS "+checks+" footprint checks; "+catalogueCount+" catalogue configurations");
    }
}
