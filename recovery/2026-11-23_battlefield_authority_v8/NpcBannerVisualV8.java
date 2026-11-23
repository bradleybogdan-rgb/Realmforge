package com.bannerclaim;
/** Display saved Heraldry Studio designs on NPC commander banners. Old saves
 * without an assigned Studio design keep their original deterministic heraldry. */
final class NpcBannerVisualV8 {
    private NpcBannerVisualV8() {}
    static int relationship(int existingRelation, boolean allied) {
        return existingRelation == 2 ? 2 : allied ? 1 : 3; // 3 = neutral, non-commandable
    }
    static String resolve(String qualifiedName) {
        if (qualifiedName == null || qualifiedName.isBlank()) return "";
        String kingdom = qualifiedName.startsWith("npc:") ? qualifiedName.substring(4) : qualifiedName;
        String studio = NpcKingdomIdentityPolicy.assignedHeraldry(kingdom);
        return studio != null && !studio.isBlank() ? studio : Heraldry.defaultFor(qualifiedName);
    }
}
