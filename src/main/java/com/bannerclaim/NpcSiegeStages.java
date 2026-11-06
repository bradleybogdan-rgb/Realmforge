package com.bannerclaim;

/** Pure stage geometry and progress math shared by NPC siege simulation and native flags. */
final class NpcSiegeStages {
    private NpcSiegeStages() {}
    static int[] chunk(int width,int coreX,int coreZ,int stage){
        if(width<1)throw new IllegalArgumentException("width must be positive");
        int bounded=Math.max(0,Math.min(width-1,stage));
        // The even-width chain starts one chunk past the corner so an N-wide
        // claim needs exactly N adjacent banners to reach the central claim core.
        int x=coreX-width/2+(width%2==0?1:0),z=coreZ-width/2;
        int xSteps=Math.min(bounded,Math.max(0,coreX-x));
        x+=xSteps;
        z+=Math.min(Math.max(0,bounded-xSteps),Math.max(0,coreZ-z));
        return new int[]{x,z};
    }
    static int stage(int width,int progress){
        return Math.min(Math.max(1,width)-1,Math.max(0,progress)/100);
    }
    static int physicalMeter(int virtualStageProgress,boolean fortified){
        return Math.min(100,Math.max(0,virtualStageProgress))*(fortified?2:1);
    }
    static int virtualMeter(int physicalProgress,boolean fortified){
        return Math.max(0,Math.min(100,physicalProgress*100/(fortified?200:100)));
    }
}
