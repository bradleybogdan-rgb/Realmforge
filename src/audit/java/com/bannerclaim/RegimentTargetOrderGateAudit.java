package com.bannerclaim;

import java.util.UUID;

/** Dependency-free attack-policy command authorization and capacity regression. */
public final class RegimentTargetOrderGateAudit {
    private static int checks;
    private static void check(boolean good, String what) {
        checks++;
        if (!good) throw new AssertionError(what);
    }

    public static void main(String[] args) {
        UUID owner = UUID.fromString("00000000-0000-0000-0000-000000000001");
        UUID outsider = UUID.fromString("00000000-0000-0000-0000-000000000002");
        for (String mode : new String[]{"hostile", "neutral", "mixed", "custom"}) {
            check(RegimentTargetOrderGate.maySetMode(owner, owner, 1, mode), "own live " + mode);
            check(!RegimentTargetOrderGate.maySetMode(outsider, owner, 1, mode), "foreign " + mode);
            check(!RegimentTargetOrderGate.maySetMode(null, owner, 1, mode), "null sender " + mode);
            check(!RegimentTargetOrderGate.maySetMode(owner, owner, 0, mode), "empty regiment " + mode);
            check(!RegimentTargetOrderGate.maySetMode(owner, owner, -1, mode), "invalid surviving count " + mode);
        }
        for (String mode : new String[]{"", "hostiles", "all", "HOSTILE", "custom|bad"})
            check(!RegimentTargetOrderGate.maySetMode(owner, owner, 10, mode), "invalid mode " + mode);
        check(!RegimentTargetOrderGate.maySetMode(owner, null, 10, "mixed"), "missing owner");
        check(RegimentTargetOrderGate.maySetMode(owner, owner, 1000, "hostile"), "large valid regiment");
        check(RegimentTargetOrderGate.mayEditRule(owner, owner, 1, "custom", "o", true, false, 0, false), "custom offense");
        check(RegimentTargetOrderGate.mayEditRule(owner, owner, 1, "custom", "d", true, false, 15, false), "custom defense");
        check(RegimentTargetOrderGate.mayEditRule(owner, owner, 1, "custom", "i", true, false, 2047, false), "limit minus one");
        check(!RegimentTargetOrderGate.mayEditRule(owner, owner, 1, "custom", "i", true, false, 2048, false), "cap enforced");
        check(RegimentTargetOrderGate.mayEditRule(owner, owner, 1, "custom", "i", true, false, 2048, true), "allow existing rewrite at cap");
        check(!RegimentTargetOrderGate.mayEditRule(owner, owner, 1, "custom", "i", true, false, -1, false), "negative rule count");
        check(!RegimentTargetOrderGate.mayEditRule(owner, owner, 1, "custom", "i", true, false, 20000, false), "oversized rule count");
        check(!RegimentTargetOrderGate.mayEditRule(owner, owner, 1, "custom", "i", false, false, 0, false), "unknown entity type");
        check(!RegimentTargetOrderGate.mayEditRule(owner, owner, 1, "custom", "i", true, true, 0, false), "misc entity type");
        check(!RegimentTargetOrderGate.mayEditRule(owner, owner, 1, "mixed", "o", true, false, 0, false), "noncustom active mode");
        check(!RegimentTargetOrderGate.mayEditRule(outsider, owner, 1, "custom", "o", true, false, 0, false), "foreign edit");
        check(!RegimentTargetOrderGate.mayEditRule(owner, owner, 0, "custom", "o", true, false, 0, false), "dead regiment edit");
        check(!RegimentTargetOrderGate.mayEditRule(null, owner, 1, "custom", "o", true, false, 0, false), "null actor edit");
        for (String rule : new String[]{"", "offensive", "O", "x", "o|bad"})
            check(!RegimentTargetOrderGate.mayEditRule(owner, owner, 1, "custom", rule, true, false, 0, false), "invalid rule " + rule);
        System.out.println("Regiment target authorization audit passed: " + checks + " assertions");
    }
}
