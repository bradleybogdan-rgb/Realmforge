package com.bannerclaim;

public final class RegimentLODVisibilityPolicyTest {
    private static void yes(boolean actual,String message){if(!actual)throw new AssertionError(message);}
    private static void no(boolean actual,String message){yes(!actual,message);}
    public static void main(String[] args){
        double half=Math.toRadians(55),margin=Math.toRadians(10);
        yes(RegimentLODVisibilityPolicy.insideViewCone(0,0,100,0,0,1,half,margin,2),"forward");
        no(RegimentLODVisibilityPolicy.insideViewCone(0,0,-100,0,0,1,half,margin,2),"behind");
        no(RegimentLODVisibilityPolicy.insideViewCone(100,0,0,0,0,1,half,margin,2),"90 degrees outside");
        yes(RegimentLODVisibilityPolicy.insideViewCone(1,0,0,0,0,1,half,margin,2),"near safety margin");
        yes(RegimentLODVisibilityPolicy.insideViewCone(0,0,-100,0,0,1,half,margin,2)==false,"behind still culled");
        no(RegimentLODVisibilityPolicy.grouped(true,"regiment_a",767*767,768),"below threshold");
        yes(RegimentLODVisibilityPolicy.grouped(true,"regiment_a",768*768,768),"threshold inclusive");
        no(RegimentLODVisibilityPolicy.grouped(false,"regiment_a",900*900,768),"toggle off");
        no(RegimentLODVisibilityPolicy.grouped(true,"",900*900,768),"unknown regiment must not merge");
        System.out.println("PASS: front FOV and far regiment grouping policy");
    }
}
