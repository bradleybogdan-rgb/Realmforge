package com.bannerclaim;
/** No Minecraft/NeoForge dependency: run via javac/java to regression-test view math. */
public final class RegimentMultiAnglePolicyTest {
    private static void check(boolean ok,String description){
        if(!ok)throw new AssertionError(description);
    }
    public static void main(String[] args){
        for(int count:new int[]{4,8,16,32}){
            int stride=32/count;
            for(int i=0;i<count;i++){
                double bearing=i*360.0/count;
                check(RegimentLODTransitionPolicy.slotFor(bearing,count)==i*stride,"bearing "+bearing+" @ "+count);
                check(RegimentLODTransitionPolicy.stableAngle(-1,bearing,0,count)==i,"stable " + count);
            }
            check(RegimentLODTransitionPolicy.slotFor(359.999,count)==0,"wrap "+count);
        }
        check(RegimentLODTransitionPolicy.stableAngle(0,11,4,16)==0,"hold near border");
        check(RegimentLODTransitionPolicy.stableAngle(0,19,4,16)==1,"advance beyond border");
        check(RegimentLODTransitionPolicy.capturedAngle(31,-1,1<<31)==31,"highest bit");
        check(RegimentLODTransitionPolicy.capturedAngle(1,-1,1<<0)==0,"wrap nearest view");
        int oldFourMask=(1<<0)|(1<<8)|(1<<16)|(1<<24);
        check(RegimentLODTransitionPolicy.capturedAngle(7,-1,oldFourMask)==8,"legacy 90-degree view");
        check(RegimentLODTransitionPolicy.capturedAngle(23,-1,oldFourMask)==24,"legacy 270-degree view");
        check(RegimentLODTransitionPolicy.capturedAngle(12,8,oldFourMask)==8,"nearest fallback ties");
        check(RegimentLODTransitionPolicy.capturedAngle(12,-1,0)==-1,"no sprite fails open");
        check(!RegimentLODTransitionPolicy.useProxy(false,12*12,28,6),"near native");
        check(RegimentLODTransitionPolicy.useProxy(false,40*40,28,6),"far proxy");
        System.out.println("PASS: 4/8/16/32 camera angles, hysteresis, fallback, old four-view cache, LOD switching");
    }
}
