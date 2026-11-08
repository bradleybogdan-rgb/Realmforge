package com.bannerclaim;

public final class RegimentStationaryTargetPolicyTest {
    private static void check(boolean condition,String message){
        if(!condition)throw new AssertionError(message);
    }
    public static void main(String[] args){
        check(!RegimentStationaryTargetPolicy.allows(false,false,false,false,true,128*128),
            "8-chunk battlefield sight must never cause idle melee pursuit");
        check(RegimentStationaryTargetPolicy.allows(false,false,false,false,true,10*10),
            "front rank defends nearby melee");
        check(!RegimentStationaryTargetPolicy.allows(false,false,false,false,false,10*10),
            "rear rank holds instead of conflicting with the formation");
        check(RegimentStationaryTargetPolicy.allows(false,false,false,false,false,3*3),
            "rear rank defends when attacked at contact range");
        check(RegimentStationaryTargetPolicy.allows(false,false,false,true,false,28*28),
            "ranged units may fire without advance orders");
        check(!RegimentStationaryTargetPolicy.allows(false,false,false,true,false,40*40),
            "archers do not chase distant detected targets");
        check(RegimentStationaryTargetPolicy.allows(true,false,false,false,false,128*128),
            "marching soldiers retain native combat targets");
        check(RegimentStationaryTargetPolicy.allows(false,true,false,false,false,128*128),
            "explicit attack-move is unrestricted");
        check(RegimentStationaryTargetPolicy.allows(false,false,true,false,false,128*128),
            "routed troops retain independent escape AI");
        System.out.println("Stationary target policy tests passed");
    }
}
