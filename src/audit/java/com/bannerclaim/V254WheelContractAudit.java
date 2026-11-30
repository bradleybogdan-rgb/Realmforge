package com.bannerclaim;

import java.util.List;

/** Java 21 audit of all five quick-wheel slots and approved server translations. */
public final class V254WheelContractAudit {
    private V254WheelContractAudit() {}
    private static int count;
    private static void require(boolean valid, String name) {
        count++;
        if (!valid) throw new AssertionError(name);
    }
    public static void main(String[] args) {
        var choices = V254WheelContract.main();
        require(choices.size() == 5, "exactly five sectors");
        require(V254WheelContract.sectorDegrees() == 72.0, "five equal sectors");
        require(choices.stream().map(V254WheelContract.Choice::id).toList()
                .equals(List.of("guard", "stay", "follow", "hunt", "targets")), "v25.4 ordering");
        require(choices.stream().map(V254WheelContract.Choice::label).toList()
                .equals(List.of("Guard", "Stay", "Follow (pending)", "Hunt", "Targets")), "labels");
        require(V254WheelContract.angleDegrees(0) == -90.0, "first sector at top");
        require(V254WheelContract.angleDegrees(1) == -18.0, "second sector");
        require(V254WheelContract.angleDegrees(2) == 54.0, "third sector");
        require(V254WheelContract.angleDegrees(3) == 126.0, "fourth sector");
        require(V254WheelContract.angleDegrees(4) == 198.0, "last sector");
        require(choices.get(0).serverOrders().equals(List.of("hold", "behavior_defensive")), "guard stops and defends");
        require(choices.get(1).serverOrders().equals(List.of("hold", "behavior_hold")), "stay stops and holds");
        require(choices.get(3).serverOrders().equals(List.of("behavior_offensive", "attack")), "hunt offensive");
        require(!choices.get(2).enabled(), "follow is gated");
        require(choices.get(2).serverOrders().isEmpty(), "follow sends no misleading command");
        require(!choices.get(2).cycleTargets(), "follow never changes targets");
        require(choices.get(4).enabled(), "targets enabled");
        require(choices.get(4).serverOrders().isEmpty(), "targets handled client side");
        require(choices.get(4).cycleTargets(), "targets cycle local profiles");
        require(choices.stream().filter(V254WheelContract.Choice::cycleTargets).count()==1, "one targets entry");
        require(choices.stream().filter(V254WheelContract.Choice::enabled).count()==4, "only valid commands enabled");
        require(choices.stream().flatMap(c->c.serverOrders().stream()).distinct().count()==5,
                "known five server order strings");
        for (int index=0;index<choices.size();index++) {
            require(Double.isFinite(V254WheelContract.angleDegrees(index)), "finite sector "+index);
        }
        boolean threw=false;
        try { V254WheelContract.angleDegrees(-1); } catch(IllegalArgumentException expected) { threw=true; }
        require(threw,"invalid negative sector blocked");
        threw=false;
        try { V254WheelContract.angleDegrees(5); } catch(IllegalArgumentException expected) { threw=true; }
        require(threw,"invalid high sector blocked");
        System.out.println("V254 quick wheel contract audit passed: " + count + " assertions");
    }
}
