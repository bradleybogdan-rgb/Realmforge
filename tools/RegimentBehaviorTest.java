package com.bannerclaim;
/** Framework-free regiment behavior contract test (javac/java). */
public final class RegimentBehaviorTest {
    private static void require(boolean pass,String message){if(!pass)throw new AssertionError(message);}
    public static void main(String[] args){
        require(RegimentBehavior.read(null)==RegimentBehavior.OFFENSIVE,"default offensive");
        require(RegimentBehavior.read("")==RegimentBehavior.OFFENSIVE,"missing old save defaults");
        require(RegimentBehavior.read("bad")==RegimentBehavior.OFFENSIVE,"unrecognized old save");
        require(RegimentBehavior.read("defensive")==RegimentBehavior.DEFENSIVE,"decode defensive");
        require(!RegimentBehavior.mayPursue(RegimentBehavior.HOLD,false,false,true,false),
            "hold never chases even threatened");
        require(!RegimentBehavior.mayPursue(RegimentBehavior.DEFENSIVE,false,false,false,false),
            "defense does not initiate fights");
        require(RegimentBehavior.mayPursue(RegimentBehavior.DEFENSIVE,false,false,true,false),
            "defense responds to threats to self/allies");
        require(RegimentBehavior.mayPursue(RegimentBehavior.OFFENSIVE,false,false,false,false),
            "offensive seeks enemies while stationary");
        require(!RegimentBehavior.mayPursue(RegimentBehavior.OFFENSIVE,true,false,false,false),
            "ordinary MOVE is not replaced with Attack Move");
        require(RegimentBehavior.mayPursue(RegimentBehavior.OFFENSIVE,true,true,false,false),
            "explicit Attack Move diverts to engage");
        require(RegimentBehavior.mayPursue(RegimentBehavior.DEFENSIVE,true,true,false,false),
            "explicit Attack Move overrides defensive passivity while marching");
        require(RegimentBehavior.leashBlocks()==128,"bounded pursuit radius");
        System.out.println("Regiment behavior tests passed");
    }
}
