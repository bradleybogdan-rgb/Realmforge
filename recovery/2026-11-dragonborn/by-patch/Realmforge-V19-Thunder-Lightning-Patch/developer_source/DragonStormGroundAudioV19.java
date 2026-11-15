package com.bannerclaim.ascendancy.dragonborn;

import java.util.Map;
import java.util.HashMap;
import java.util.WeakHashMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.minecraft.sounds.SoundSource;

/** Rate-limited position-based electrocution audio, called only while storm hazards are active. */
public final class DragonStormGroundAudioV19 {
    private DragonStormGroundAudioV19() {}
    private static final Map<ServerLevel,Map<Long,Long>> LAST=new WeakHashMap<>();
    public static int particleCount(CompanionBreath.Kind kind){return kind==CompanionBreath.Kind.STORM?0:6;}
    public static void onPatch(ServerLevel level,Vec3 point,CompanionBreath.Kind kind,long tick){
        if(level==null || point==null || kind!=CompanionBreath.Kind.STORM)return;
        long cx=((long)Math.floor(point.x))>>4,cz=((long)Math.floor(point.z))>>4;
        long key=(cx<<32)^(cz&0xffffffffL);
        Map<Long,Long> zones=LAST.computeIfAbsent(level,ignored->new HashMap<>());
        if(zones.size()>256) zones.clear();
        Long last=zones.get(key);
        if(last!=null && tick-last<55L && tick>=last)return;
        zones.put(key,tick);
        level.playSound(null,point.x,point.y+.15,point.z,
                DragonSounds.GROUND_ELECTROCUTE,SoundSource.HOSTILE,1.65f,.9f);
    }
}
