package com.bannerclaim;

import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;

/** One crew/gun pair per two saved roster slots (0+1,2+3,4+5,6+7).
 * Use HYW native siege-weapon seats; no parallel artillery combat AI. */
final class RegimentArtilleryCrew {
    private RegimentArtilleryCrew(){}
    static void assign(ServerLevel level,Map<Integer,UUID> slots){
        for(int gunSlot=0;gunSlot<8;gunSlot+=2){
            UUID gunId=slots.get(gunSlot),crewId=slots.get(gunSlot+1);
            if(gunId==null||crewId==null)continue;
            Entity gun=level.getEntity(gunId),engineer=level.getEntity(crewId);
            if(gun==null||engineer==null||engineer.isPassenger())continue;
            String gunName=net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(gun.getType()).getPath();
            String crewName=net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(engineer.getType()).getPath();
            if(!crewName.contains("siege_engineer"))continue;
            if(!RegimentTypes.category(gunName).equals(RegimentTypes.Role.ARTILLERY))continue;
            try {
                var seat=gun.getClass().getMethod("hasAvailableEngineerSeat");
                if(Boolean.TRUE.equals(seat.invoke(gun)))engineer.startRiding(gun);
            }catch(ReflectiveOperationException|LinkageError ignored){
                // Different HYW siege APIs retain their native automatic crew logic.
            }
        }
    }

    /**
     * NPC kingdom artillery keeps HYW's native terrain-destruction/siege mode
     * enabled at all times. Only HYW weapons that actually expose the native
     * siege toggle are affected: anti-personnel artillery (e.g. Nest of Bees)
     * retains its normal attack behavior. Claim explosion permissions are
     * still enforced separately by ClaimEvents; this does not grant griefing.
     *
     * Call ONLY from NpcKingdomManager, never from player-owned PatrolManager.
     * Reassert after orders/reloads because HYW may reset a weapon's mode.
     */
    static int ensureNpcDestructionMode(ServerLevel level, Map<Integer,UUID> slots) {
        int enabled=0;
        for(UUID id:slots.values()){
            Entity weapon=level.getEntity(id);
            if(weapon==null||!weapon.isAlive())continue;
            var key=net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(weapon.getType());
            if(!"hundred_years_war".equals(key.getNamespace())
                ||RegimentTypes.category(key.getPath())!=RegimentTypes.Role.ARTILLERY
                ||key.getPath().contains("siege_engineer")
                // Nest of Bees is anti-personnel: never manufacture a wall-breach mode.
                ||"nest_of_bees".equals(key.getPath()))continue;
            try {
                var isEnabled=weapon.getClass().getMethod("isSiegeModeEnabled");
                var setEnabled=weapon.getClass().getMethod("setSiegeModeEnabled",boolean.class);
                if(!Boolean.TRUE.equals(isEnabled.invoke(weapon)))setEnabled.invoke(weapon,true);
                if(Boolean.TRUE.equals(isEnabled.invoke(weapon)))enabled++;
            }catch(ReflectiveOperationException|LinkageError ignored){
                // Not all artillery has block-destruction mode. Do not change
                // anti-personnel attack behavior or invent a fallback mode.
            }
        }
        return enabled;
    }
}
