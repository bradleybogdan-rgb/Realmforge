package com.bannerclaim.ascendancy.lich;

import java.util.Random;

/** Three coupled eight-position gears. The outer gear drags the middle, the inner gear counterturns the outer. */
final class SoulCircuit {
    private static final int SIZE=8;
    final String skill;
    final int choice;
    final int echo;
    final int cost;
    final int[] rings=new int[3];
    final int[] target=new int[3];

    SoulCircuit(String skill,int choice,int echo,int cost,long seed){
        this.skill=skill;
        this.choice=choice;
        this.echo=echo;
        this.cost=cost;
        Random random=new Random(seed);
        for(int i=0;i<3;i++){
            target[i]=random.nextInt(SIZE);
            rings[i]=target[i];
        }
        for(int i=0;i<3;i++)turn(i,1+random.nextInt(3));
    }

    void turn(int ring,int direction){
        if(ring<0||ring>=3)throw new IllegalArgumentException("Choose a ring on the armillary.");
        rings[ring]=Math.floorMod(rings[ring]+direction,SIZE);
        if(ring==0)rings[1]=Math.floorMod(rings[1]+direction,SIZE);
        if(ring==2)rings[0]=Math.floorMod(rings[0]-direction,SIZE);
    }

    boolean aligned(){
        return java.util.Arrays.equals(rings,target);
    }
}
