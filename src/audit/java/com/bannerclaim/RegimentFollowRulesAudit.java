package com.bannerclaim;

/** Standalone Java 21 follow decision audit; no Minecraft classes or chunks. */
public final class RegimentFollowRulesAudit {
    private RegimentFollowRulesAudit() {}
    private static int checks;
    private static void check(boolean value, String label) {
        checks++;
        if (!value) throw new AssertionError(label);
    }
    private static RegimentFollowRules.Action next(boolean validOwner, boolean validGoal,
                                                   boolean moving, double gap, double drift) {
        return RegimentFollowRules.decide(validOwner, validGoal, moving, gap * gap, drift * drift);
    }
    public static void main(String[] args) {
        var KEEP = RegimentFollowRules.Action.KEEP;
        var START = RegimentFollowRules.Action.START;
        var STOP = RegimentFollowRules.Action.STOP;
        var RETARGET = RegimentFollowRules.Action.RETARGET;
        check(RegimentFollowRules.STOP_RADIUS == 16, "stop radius");
        check(RegimentFollowRules.START_RADIUS == 24, "start radius");
        check(RegimentFollowRules.RETARGET_RADIUS == 12, "retarget radius");
        check(RegimentFollowRules.MAX_SEPARATION == 256, "maximum range");
        check(next(true,true,false,0,0) == STOP, "stationary overlap");
        check(next(true,true,false,16,0) == STOP, "stationary stop boundary");
        check(next(true,true,false,17,0) == KEEP, "stationary hysteresis start");
        check(next(true,true,false,24,0) == KEEP, "stationary start boundary");
        check(next(true,true,false,25,0) == START, "stationary start past threshold");
        check(next(true,true,false,100,0) == START, "stationary distant start");
        check(next(true,true,false,256,0) == START, "stationary range boundary");
        check(next(true,true,false,257,0) == STOP, "stationary too far");
        check(next(true,true,true,0,0) == STOP, "marching overlap");
        check(next(true,true,true,15,100) == STOP, "stop outranks drift");
        check(next(true,true,true,16,100) == STOP, "marching stop boundary");
        check(next(true,true,true,17,0) == KEEP, "marching near owner");
        check(next(true,true,true,23,0) == KEEP, "marching continuation");
        check(next(true,true,true,25,0) == KEEP, "marching no forced repath");
        check(next(true,true,true,100,11) == KEEP, "small owner drift");
        check(next(true,true,true,100,12) == RETARGET, "retarget threshold");
        check(next(true,true,true,100,60) == RETARGET, "owner moves again");
        check(next(true,true,true,256,60) == RETARGET, "range boundary march");
        check(next(true,true,true,257,60) == STOP, "too far while moving");
        check(next(false,true,true,100,80) == STOP, "owner logged out");
        check(next(false,true,false,100,80) == STOP, "owner offline idle");
        check(next(false,false,true,100,80) == STOP, "owner other dimension");
        check(next(true,false,true,100,80) == STOP, "invalid border target");
        check(next(true,false,false,100,80) == STOP, "invalid target idle");
        check(next(true,true,false,0,100) == STOP, "unnecessary target drift");
        check(next(true,true,false,21,100) == KEEP, "inside hysteresis deadband");
        check(next(true,true,true,21,12) == RETARGET, "moving inside deadband retarget");
        check(RegimentFollowRules.decide(true,true,true,Double.NaN,10) == STOP, "NaN separation");
        check(RegimentFollowRules.decide(true,true,true,Double.POSITIVE_INFINITY,10) == STOP, "infinite separation");
        check(RegimentFollowRules.decide(true,true,true,10000,Double.NaN) == RETARGET, "NaN drift forces retarget");
        check(RegimentFollowRules.decide(true,true,true,10000,Double.POSITIVE_INFINITY) == RETARGET, "infinite drift forces retarget");
        check(RegimentFollowRules.decide(true,true,true,10000,-1.0) == RETARGET, "negative drift square forces retarget");
        for (var a : RegimentFollowRules.Action.values()) {
            check(a.name().length() >= 4, "stable enum action " + a);
        }
        System.out.println("Regiment Follow rules audit passed: " + checks + " assertions");
    }
}
