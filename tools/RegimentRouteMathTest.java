package com.bannerclaim;
public final class RegimentRouteMathTest {
    static void check(boolean v,String message){if(!v)throw new AssertionError(message);}
    public static void main(String[] ignored){
        check(RegimentRouteMath.reached(100.5,101.5,100,100,3.5),"near goal arrival");
        check(!RegimentRouteMath.reached(105,100,100,100,3.5),"not yet reached");
        check(RegimentRouteMath.isLoopClosure(0,0,4,4,3),"click near starting point");
        check(!RegimentRouteMath.isLoopClosure(0,0,100,100,3),"not at starting point");
        check(!RegimentRouteMath.isLoopClosure(0,0,0,0,1),"need at least two points");
        check(RegimentRouteMath.next(1,3,false)==2,"next waypoint");
        check(RegimentRouteMath.next(2,3,false)==-1,"end of nonloop");
        check(RegimentRouteMath.next(2,3,true)==0,"loop to start");
        check(RegimentRouteMath.next(0,3,true)==1,"advance from origin again");
        System.out.println("Regiment waypoint route tests passed");
    }
}