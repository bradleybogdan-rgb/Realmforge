package com.bannerclaim;

/** Independent no-dependency smoke test: javac -d /tmp/test src/.../RegimentLODDistanceQuality.java verification/RegimentLODDistanceQualityTest.java */
public final class RegimentLODDistanceQualityTest {
    private static void eq(int actual,int expected,String label){
        if(actual!=expected)throw new AssertionError(label+": expected "+expected+", got "+actual);
    }
    public static void main(String[] args){
        int n=96,m=384;
        eq(RegimentLODDistanceQuality.choose(128,0,n,m,128,64,32),128,"near");
        eq(RegimentLODDistanceQuality.choose(128,95*95,n,m,128,64,32),128,"near end");
        eq(RegimentLODDistanceQuality.choose(128,96*96,n,m,128,64,32),64,"middle start");
        eq(RegimentLODDistanceQuality.choose(128,383*383,n,m,128,64,32),64,"middle end");
        eq(RegimentLODDistanceQuality.choose(128,384*384,n,m,128,64,32),32,"far start");
        eq(RegimentLODDistanceQuality.choose(16,0,n,m,128,64,32),16,"physical cap");
        eq(RegimentLODDistanceQuality.choose(64,384*384,n,m,128,64,32),32,"far minimum");
        eq(RegimentLODDistanceQuality.choose(128,Double.NaN,n,m,128,64,32),32,"bad input");
        System.out.println("PASS: distance tier boundary, category cap, and invalid-range tests");
    }
}
