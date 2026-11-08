package com.bannerclaim;

public final class RegimentMapSelectionMathTest {
    static void check(boolean value,String message){if(!value)throw new AssertionError(message);}
    public static void main(String[] args){
        check(RegimentMapSelectionMath.iconHit(10,10,12,10,3),"icon click inside");
        check(!RegimentMapSelectionMath.iconHit(10,10,14,10,3),"icon click outside");
        check(RegimentMapSelectionMath.insideBox(10,20,0,0,5,5),"reverse drawn box");
        check(RegimentMapSelectionMath.insideBox(0,0,10,20,10,20),"box includes border");
        check(!RegimentMapSelectionMath.insideBox(0,0,10,20,11,20),"box excludes outside");
        System.out.println("Map selection geometry tests passed");
    }
}
