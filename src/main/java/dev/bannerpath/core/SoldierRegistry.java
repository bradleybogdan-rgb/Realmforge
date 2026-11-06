package dev.bannerpath.core;

import java.util.*;
/** Explicit ownership registry: ONLY company-controlled and RegimentLab-spawned entities. Server-thread use. */
public final class SoldierRegistry {
    public enum Source { BANNERCLAIM_COMPANY, REGIMENTLAB }
    public record Membership(UUID entity, UUID group, Source source) {}
    private final Map<UUID,Membership> members=new HashMap<>();
    public void register(UUID entity,UUID group,Source source){members.put(Objects.requireNonNull(entity),new Membership(entity,group,Objects.requireNonNull(source)));}
    public void unregister(UUID entity){members.remove(entity);}
    public boolean controlled(UUID entity){return members.containsKey(entity);}
    public Membership membership(UUID entity){return members.get(entity);}
    public int size(){return members.size();}
    public void clear(){members.clear();}
}
