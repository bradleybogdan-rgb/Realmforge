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
}
