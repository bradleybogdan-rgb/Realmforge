package com.bannerclaim;

/** Lightweight client-only LOD measurements. CPU wall-clock durations are not GPU timings. */
final class RegimentLODProfiler {
    private RegimentLODProfiler() {}
    static boolean enabled;
    private static long frameStart, renderTotal, captureTotal;
    private static int samples, lastRemotePhysical, lastRemoteVirtual, lastCaptures, lastQueued;
    private static double renderMs, captureMs;

    static void begin() {
        if (enabled) frameStart = System.nanoTime();
    }
    static void finishRender(int physical, int virtual) {
        if (!enabled) return;
        renderTotal += System.nanoTime() - frameStart;
        lastRemotePhysical = physical;
        lastRemoteVirtual = virtual;
    }
    static long beginCapture() { return enabled ? System.nanoTime() : 0L; }
    static void finishCapture(long started, int captured, int queued) {
        if (!enabled) return;
        if (started != 0L) captureTotal += System.nanoTime() - started;
        lastCaptures = captured;
        lastQueued = queued;
        if (++samples >= 60) {
            renderMs = renderTotal / (samples * 1_000_000.0);
            captureMs = captureTotal / (samples * 1_000_000.0);
            samples = 0; renderTotal = 0; captureTotal = 0;
        }
    }
    static double renderMillis(){return renderMs;}
    static double captureMillis(){return captureMs;}
    static String timings() { return String.format(java.util.Locale.ROOT,
        "LOD CPU: %.3f ms render | %.3f ms captures", renderMs, captureMs); }
    static String counts() { return "Remote physical: " + lastRemotePhysical + " | virtual: " + lastRemoteVirtual
        + " | captured: " + lastCaptures + " | queued: " + lastQueued; }
    static void reset() { renderMs=0;captureMs=0;renderTotal=0;captureTotal=0;samples=0; }
}
