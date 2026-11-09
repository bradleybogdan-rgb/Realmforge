package com.bannerclaim;

public final class RegimentMapSelectionMathTest {
    static void check(boolean value,String message){if(!value)throw new AssertionError(message);}
    public static void main(String[] args){
        check(RegimentMapSelectionMath.iconHit(10,10,12,10,3),"icon click inside");
        check(!RegimentMapSelectionMath.iconHit(10,10,14,10,3),"icon click outside");
        check(RegimentMapSelectionMath.insideBox(10,20,0,0,5,5),"reverse drawn box");
        check(RegimentMapSelectionMath.insideBox(0,0,10,20,10,20),"box includes border");
        check(!RegimentMapSelectionMath.insideBox(0,0,10,20,11,20),"box excludes outside");
        check(RegimentMapSelectionMath.labelHit(55,22,10,10,100,30,3),
            "right side of a wide regiment label must be clickable");
        check(!RegimentMapSelectionMath.labelHit(110,22,10,10,100,30,3),
            "outside label must not select regiment");
        check(RegimentMapSelectionMath.labelOverlaps(70,0,80,100,10,10,100,30),
            "drag box intersecting label must select despite missing map anchor");
        check(RegimentMapSelectionMath.labelOverlaps(80,50,70,0,10,10,100,30),
            "reverse drag across label");
        check(!RegimentMapSelectionMath.labelOverlaps(120,0,200,100,10,10,100,30),
            "nonintersecting drag cannot select label");
        System.out.println("Map selection geometry tests passed");
    }
}
