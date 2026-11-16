package com.bannerclaim.ascendancy.progression;

import com.bannerclaim.ascendancy.ClassCatalog;
import com.bannerclaim.ascendancy.planeswalker.PlanarState;
import com.bannerclaim.ascendancy.planeswalker.PlaneswalkerCatalog;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.world.entity.player.Player;
import java.util.*;

public final class Progress {
    private static final String ROOT = "ascendancy_data";
    public String primary = "";
    public String secondary = "";
    public String archetype = "";
    public int points = 0;
    public int blood = 0;
    public PlanarState planar = PlanarState.INITIAL;
    /** Specialization meters are authoritative and capped; old saves default to zero. */
    public int focus = 0, resolve = 0, instability = 0, fateDebt = 0;
    // Persistent, server-owned Bloodline experience: no points are granted by the browser.
    public int bloodlineRank = 0;
    public int bloodlineExperience = 0;
    public long lastBloodlineKillTick = -1000000L;
    public int nextBloodlineThreshold() {return 12 + Math.min(800, bloodlineRank * 4);}
    public boolean gainBloodlineExperience(int amount) {
        bloodlineExperience=Math.max(0,Math.min(1000000,bloodlineExperience+Math.max(0,amount)));
        boolean ranked=false;
        while (bloodlineExperience>=nextBloodlineThreshold() && bloodlineRank<200) {
            bloodlineExperience-=nextBloodlineThreshold();
            bloodlineRank++;
            points=Math.min(100000,points+1);
            ranked=true;
        }
        return ranked;
    }
    public long lastBloodAbilityTick = -1000000L; // legacy field retained for old saves
    public long lastLeapTick = -1000000L;
    public long lastMesmerizeTick = -1000000L;
    public long lastMistTick = -1000000L;
    /** Advanced spell cooldowns: persisted so reconnecting cannot reset them. */
    public final Map<String, Long> signatureCooldowns = new HashMap<>();
    /** Schema migration archives every retired Pass10 purchase and refunds its original cost exactly once. */
    public int vampireWebVersion = 2;
    public final Set<String> legacyVampireUnlocks = new LinkedHashSet<>();
    public final Set<String> unlocked = new LinkedHashSet<>();
    public final Set<String> achievements = new HashSet<>();
    public static boolean hasPrimary(Player player, String calling) {
        return calling.equals(player.getPersistentData().getCompound(ROOT).getString("primary"));
    }

    public static Progress load(Player player) {
        Progress p = new Progress();
        CompoundTag tag = player.getPersistentData().getCompound(ROOT);
        p.planar = PlanarState.load(tag.getCompound("planeswalker"));
        p.primary = tag.getString("primary"); p.secondary = tag.getString("secondary");
        p.archetype = tag.getString("archetype"); p.points = Math.max(0, tag.getInt("points"));
        p.blood = Math.max(0, Math.min(100, tag.getInt("blood")));
        p.focus = Math.max(0, Math.min(100, tag.getInt("focus")));
        p.resolve = Math.max(0, Math.min(100, tag.getInt("resolve")));
        p.instability = Math.max(0, Math.min(100, tag.getInt("instability")));
        p.fateDebt = Math.max(0, Math.min(100, tag.getInt("fateDebt")));
        p.bloodlineRank=Math.max(0,Math.min(200,tag.getInt("bloodlineRank")));
        p.bloodlineExperience=Math.max(0,Math.min(1000000,tag.getInt("bloodlineExperience")));
        p.lastBloodlineKillTick=tag.contains("lastBloodlineKillTick")?tag.getLong("lastBloodlineKillTick"):-1000000L;
        p.lastBloodAbilityTick = tag.getLong("lastBloodAbilityTick");
        p.lastLeapTick = tag.contains("lastLeapTick") ? tag.getLong("lastLeapTick") : -1000000L;
        p.lastMesmerizeTick=tag.contains("lastMesmerizeTick") ? tag.getLong("lastMesmerizeTick") : -1000000L;
        p.lastMistTick=tag.contains("lastMistTick") ? tag.getLong("lastMistTick") : -1000000L;
        CompoundTag signature = tag.getCompound("signatureCooldowns");
        for (String id : signature.getAllKeys()) {
            if (com.bannerclaim.ascendancy.ability.VampireAdvancedBalance.known(id) || VampireWebDesign.isSkill(id))
                p.signatureCooldowns.put(id, signature.getLong(id));
        }
        for (var v : tag.getList("unlocked", 8)) p.unlocked.add(v.getAsString());
        for (var v : tag.getList("legacyVampireUnlocks",8)) p.legacyVampireUnlocks.add(v.getAsString());
        p.vampireWebVersion=tag.getInt("vampireWebVersion");
        if ("vampire".equals(p.primary) && p.vampireWebVersion < 2) {
            int refunded=0;
            for(String id : new java.util.ArrayList<>(p.unlocked)) {
                int value=VampireLegacyRefunds.cost(id);
                if(value<=0)continue;
                refunded+=value;
                p.legacyVampireUnlocks.add(id);
                p.unlocked.remove(id);
            }
            p.points=Math.min(100000,p.points+refunded);
            p.vampireWebVersion=2;
        }
        for (var v : tag.getList("achievements", 8)) p.achievements.add(v.getAsString());
        return p;
    }
    public void save(Player player) {
        CompoundTag tag = new CompoundTag();
        if (PlaneswalkerCatalog.CLASS_ID.equals(primary) || !PlanarState.INITIAL.equals(planar)) {
            tag.put("planeswalker", planar.save());
        }
        tag.putInt("vampireWebVersion",Math.max(2,vampireWebVersion));
        ListTag legacy=new ListTag(); legacyVampireUnlocks.forEach(id->legacy.add(StringTag.valueOf(id)));
        tag.put("legacyVampireUnlocks",legacy);
        tag.putString("primary", primary); tag.putString("secondary", secondary);
        tag.putString("archetype", archetype); tag.putInt("points", points);
        tag.putInt("bloodlineRank",bloodlineRank);
        tag.putInt("bloodlineExperience",bloodlineExperience);
        tag.putLong("lastBloodlineKillTick",lastBloodlineKillTick);
        tag.putInt("blood", blood);
        tag.putInt("focus", Math.max(0, Math.min(100, focus)));
        tag.putInt("resolve", Math.max(0, Math.min(100, resolve)));
        tag.putInt("instability", Math.max(0, Math.min(100, instability)));
        tag.putInt("fateDebt", Math.max(0, Math.min(100, fateDebt)));
        tag.putLong("lastBloodAbilityTick", lastBloodAbilityTick);
        tag.putLong("lastLeapTick", lastLeapTick);
        tag.putLong("lastMesmerizeTick",lastMesmerizeTick);
        tag.putLong("lastMistTick",lastMistTick);
        CompoundTag signature = new CompoundTag();
        signatureCooldowns.forEach((id, tick) -> {
            if (com.bannerclaim.ascendancy.ability.VampireAdvancedBalance.known(id) || VampireWebDesign.isSkill(id)) signature.putLong(id, tick);
        });
        tag.put("signatureCooldowns", signature);
        ListTag skills = new ListTag(); unlocked.forEach(s -> skills.add(StringTag.valueOf(s)));
        ListTag feats = new ListTag(); achievements.forEach(s -> feats.add(StringTag.valueOf(s)));
        tag.put("unlocked", skills); tag.put("achievements", feats);
        player.getPersistentData().put(ROOT, tag);
    }
    public boolean unlock(String id) {
        if ("lycanthrope".equals(primary)||"lich".equals(primary)) return false;
        if ("vampire".equals(primary)) {
            if (VampireGraph.get(id)==null) return false; // never resurrect retired Pass10 nodes through ClassCatalog
            String reason = VampireGraph.check(this, id);
            if (!reason.isEmpty()) return false;
            points -= VampireGraph.get(id).cost();
            unlocked.add(id);
            return true;
        }
        ClassCatalog.Skill skill = ClassCatalog.skill(primary, id);
        if (skill == null || unlocked.contains(id) || points < skill.cost()) return false;
        if (skill.requiredSkill() != null && !unlocked.contains(skill.requiredSkill())) return false;
        if (skill.archetype() != null && !skill.archetype().equals(archetype)) return false;
        points -= skill.cost(); unlocked.add(id); return true;
    }
    public boolean selectArchetype(String slug) {
        if ("lycanthrope".equals(primary)||"lich".equals(primary)) return false;
        if (!archetype.isEmpty() || ("vampire".equals(primary)
                ? VampireGraph.sharedPowerCount(unlocked) < 5 : !unlocked.contains("mastery"))) return false;
        boolean exists = ClassCatalog.skills(primary).stream().anyMatch(s -> slug.equals(s.archetype()));
        if (!exists) return false;
        archetype = slug; return true;
    }
    public boolean awardOnce(String id, int amount) {
        if (!achievements.add(id)) return false;
        points = Math.min(100000, points + Math.max(0, amount)); return true;
    }
}
