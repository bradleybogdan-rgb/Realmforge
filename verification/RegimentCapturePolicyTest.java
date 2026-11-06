package com.bannerclaim;
public final class RegimentCapturePolicyTest {
    private static void check(boolean condition, String message){if(!condition)throw new AssertionError(message);}
    public static void main(String[] args){
        check(!RegimentCapturePolicy.mayQueue(false,false,1,0,96),"default cache-only mode queued a job");
        check(!RegimentCapturePolicy.mayProcess(false,false,1,1),"default cache-only mode processed a job");
        check(RegimentCapturePolicy.mayQueue(false,true,1,0,96),"manual capture failed to queue");
        check(RegimentCapturePolicy.mayProcess(false,true,1,1),"manual capture failed to process");
        check(RegimentCapturePolicy.mayQueue(true,false,1,0,96),"explicit continuous opt-in failed");
        check(!RegimentCapturePolicy.mayQueue(false,true,0,0,96),"zero captures per frame allowed queue");
        check(!RegimentCapturePolicy.mayQueue(false,true,1,96,96),"queue limit ignored");
        check(!RegimentCapturePolicy.mayProcess(false,true,1,0),"empty queue processed");
        System.out.println("PASS: cache-first capture gating and manual/advanced opt-in");
    }
}
