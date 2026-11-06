package com.bannerclaim;

/** Explicit permission boundary for expensive off-screen model captures.
 * Persistent sprite reads never require this permission. */
final class RegimentCapturePolicy {
    private RegimentCapturePolicy() {}
    static boolean mayQueue(boolean continuousOptIn, boolean manualSession, int jobsPerFrame, int pending, int maximum) {
        return (continuousOptIn || manualSession) && jobsPerFrame > 0 && pending < maximum;
    }
    static boolean mayProcess(boolean continuousOptIn, boolean manualSession, int jobsPerFrame, int pending) {
        return (continuousOptIn || manualSession) && jobsPerFrame > 0 && pending > 0;
    }
}
