package com.bannerclaim;

import java.util.Locale;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.player.Player;

/**
 * The single authoritative allegiance lookup for EVERY kingdom-affiliated
 * physical entity: vanilla or custom troops, tamed animals, ordinary followers,
 * NPC garrisons, player regiments and the optional HYW combat mod.
 *
 * Membership is based on a persistent kingdom UUID, or on a real existing
 * owner whose current kingdom is resolved on demand. A mob's EntityType never
 * determines its diplomacy and proximity to a territory never enrolls it.
 *
 * New modded units can simply call mark(entity, stableKingdomId) when recruited
 * or summoned. They do NOT need to implement any HYW-specific interfaces.
 */
public final class KingdomMobAllegiance {
    static final String KINGDOM_ID="BannerClaimKingdomId";
    static final String RECRUIT_OWNER="BannerClaimMobOwner";
    static final String GARRISON_OWNER="BannerClaimGarrisonOwner";
    private KingdomMobAllegiance(){}

    public static void mark(Entity entity,UUID kingdomId){
        if(entity==null)return;
        if(kingdomId==null)entity.getPersistentData().remove(KINGDOM_ID);
        else entity.getPersistentData().putUUID(KINGDOM_ID,kingdomId);
    }

    /** Ordinary owner metadata takes precedence so a player's current kingdom
     * follows lawful membership changes; an explicit UUID handles autonomous
     * kingdom members with no player-like owner, including future custom mobs. */
    static UUID owner(Entity entity){
        if(entity==null)return null;
        if(entity instanceof Player player)return player.getUUID();
        if(entity.getPersistentData().hasUUID(RECRUIT_OWNER))
            return entity.getPersistentData().getUUID(RECRUIT_OWNER);
        if(entity.getPersistentData().hasUUID(GARRISON_OWNER))
            return entity.getPersistentData().getUUID(GARRISON_OWNER);
        if(entity instanceof OwnableEntity owned&&owned.getOwnerUUID()!=null)
            return owned.getOwnerUUID();
        // Optional compatibility: HYW's own owner field is used only when
        // present. Neither new units nor our shared diplomacy depend on HYW.
        return HywMobOrders.isHyw(entity)?HywMobOrders.owner(entity):null;
    }

    public static String kingdom(MinecraftServer server,Entity entity){
        if(server==null||entity==null)return "";
        UUID owner=owner(entity);
        if(owner!=null){
            String current=DiplomacyManager.kingdomForOwner(server,owner);
            if(!current.isEmpty())return current;
        }
        if(!entity.getPersistentData().hasUUID(KINGDOM_ID))return "";
        UUID id=entity.getPersistentData().getUUID(KINGDOM_ID);
        for(var entry:NpcKingdomManager.state(server).kingdoms.entrySet())
            if(entry.getValue().kingdomId.equals(id))return "npc:"+entry.getKey();
        // A soldier/tame owned by a PLAYER must not remain in an old player
        // kingdom after that owner leaves or transfers. Live ownership is
        // authoritative; a tag-only custom mob has no such owner to override.
        return owner==null?DiplomacyManager.playerKingdomForId(server,id):"";
    }

    static UUID stableKingdomId(MinecraftServer server,UUID owner){
        if(server==null||owner==null)return null;
        String realm=DiplomacyManager.kingdomForOwner(server,owner);
        if(realm.startsWith("npc:")){
            var npc=NpcKingdomManager.state(server).kingdoms.get(
                realm.substring(4).toLowerCase(Locale.ROOT));
            return npc==null?null:npc.kingdomId;
        }
        return realm.isEmpty()?null:DiplomacyManager.kingdomId(server,realm);
    }

    /** At recruitment/spawn, store the *stable* kingdom UUID as a fallback for
     * entities whose native ownership system cannot represent a player UUID.
     * Player-owned tames continue using the live owner membership first. */
    static void markOwnerRealm(MinecraftServer server,Entity entity,UUID owner){
        mark(entity,stableKingdomId(server,owner));
    }

    static boolean affiliated(MinecraftServer server,Entity entity){
        return owner(entity)!=null||!kingdom(server,entity).isEmpty();
    }

    static String relation(MinecraftServer server,Entity first,Entity second){
        UUID a=owner(first),b=owner(second);
        if(a!=null&&a.equals(b))return "ALLY";
        String ka=kingdom(server,first),kb=kingdom(server,second);
        if(ka.isEmpty()||kb.isEmpty())return "NEUTRAL";
        return ka.equals(kb)?"ALLY":DiplomacyManager.kingdomStatus(server,ka,kb);
    }

    public static boolean allied(MinecraftServer server,Entity first,Entity second){
        return "ALLY".equals(relation(server,first,second));
    }

    static boolean hostile(MinecraftServer server,Entity first,Entity second){
        return "HOSTILE".equals(relation(server,first,second));
    }
}
