package com.bannerclaim.ascendancy.planeswalker;

import net.minecraft.nbt.CompoundTag;

/** Additive payload within the existing Ascendancy player record. */
public record PlanarState(PlanarResources resources, long stepReadyAt, long alignmentReadyAt, int studyPoints) {
    private static final int VERSION = 1;
    public static final PlanarState INITIAL = new PlanarState(new PlanarResources(100, 0, 0), 0, 0, 0);

    public PlanarState {
        studyPoints = Math.clamp(studyPoints, 0, 6);
    }

    public PlanarState withResources(PlanarResources value) {
        return new PlanarState(value, stepReadyAt, alignmentReadyAt, studyPoints);
    }

    public PlanarState withStudyPoints(int value) {
        return new PlanarState(resources, stepReadyAt, alignmentReadyAt, value);
    }

    public static PlanarState load(CompoundTag tag) {
        if (tag.isEmpty()) return INITIAL;
        if (tag.getInt("version") != VERSION) {
            return new PlanarState(new PlanarResources(0, 100, Long.MAX_VALUE), Long.MAX_VALUE, Long.MAX_VALUE, 0);
        }
        return new PlanarState(new PlanarResources(tag.getInt("charge"), tag.getInt("instability"),
                tag.getLong("lock_until")), Math.max(0, tag.getLong("step_ready_at")),
                Math.max(0, tag.getLong("alignment_ready_at")), tag.getInt("study_points"));
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putInt("version", VERSION);
        tag.putInt("charge", resources.charge());
        tag.putInt("instability", resources.instability());
        tag.putLong("lock_until", resources.lockUntil());
        tag.putLong("step_ready_at", stepReadyAt);
        tag.putLong("alignment_ready_at", alignmentReadyAt);
        tag.putInt("study_points", studyPoints);
        return tag;
    }
}
