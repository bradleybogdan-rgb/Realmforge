package com.bannerclaim;

import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/** World-level registry for unique, virtual Great Works. Each identifier can be
 * completed in exactly one holding worldwide. The location, not the original
 * builder, owns the benefit: conquest changes ownership automatically. */
final class GreatWorks164 {
    private GreatWorks164(){}
    static final String CRUCIBLE="PESTILENT_CRUCIBLE";
    static final int COST=6200,GROWTH=55,UPKEEP=25,RADIUS=192;
    record Work(String type,String dimension,int x,int z,long builtAt){}
    static final class State extends SavedData {
        final Map<String,Work> works=new LinkedHashMap<>();
        static State load(CompoundTag tag,HolderLookup.Provider lookup){
            State s=new State();
            for(Tag raw:tag.getList("works",Tag.TAG_COMPOUND)){
                CompoundTag n=(CompoundTag)raw;
                String type=n.getString("type"),dimension=n.getString("dimension");
                if(!CRUCIBLE.equals(type)||dimension.isBlank()||s.works.containsKey(type))continue;
                s.works.put(type,new Work(type,dimension,n.getInt("x"),n.getInt("z"),n.getLong("builtAt")));
            }
            return s;
        }
        @Override public CompoundTag save(CompoundTag tag,HolderLookup.Provider lookup){
            ListTag list=new ListTag();
            for(Work work:works.values()){
                CompoundTag n=new CompoundTag();n.putString("type",work.type());n.putString("dimension",work.dimension());
                n.putInt("x",work.x());n.putInt("z",work.z());n.putLong("builtAt",work.builtAt());list.add(n);
            }
            tag.put("works",list);return tag;
        }
    }
    static State state(MinecraftServer server){
        return server.overworld().getDataStorage().computeIfAbsent(
            new SavedData.Factory<>(State::new,State::load,null),"bannerclaim_great_works_164");
    }
    static Work get(MinecraftServer server,String type){return state(server).works.get(type);}
    static String at(MinecraftServer server,String dimension,int x,int z){
        for(Work w:state(server).works.values())if(w.dimension().equals(dimension)&&w.x()==x&&w.z()==z)
            return w.type().equals(CRUCIBLE)?"Pestilent Crucible":"";
        return "";
    }
    static String rejection(MinecraftServer server,String type,String dimension,int x,int z,
                            int holdSize,HoldingInfrastructure.Site infra){
        if(!CRUCIBLE.equals(type))return "This Great Work is not currently available";
        if(get(server,type)!=null)return "The Pestilent Crucible already exists elsewhere in this world";
        if(holdSize<7)return "Requires a holding of size 7x7 or greater";
        if(!(infra.has(HoldingInfrastructure.Category.WORKSHOP,3)
                && "foundry".equals(infra.charter(HoldingInfrastructure.Category.WORKSHOP))))
            return "Requires a Level III Siege Foundry";
        if(!(infra.has(HoldingInfrastructure.Category.INTELLIGENCE,2)
                && "spies".equals(infra.charter(HoldingInfrastructure.Category.INTELLIGENCE))))
            return "Requires a Level II Spy Network";
        return "";
    }
    static void complete(MinecraftServer server,String type,String dimension,int x,int z,
                         int size,HoldingInfrastructure.Site infra,long time){
        String problem=rejection(server,type,dimension,x,z,size,infra);
        if(!problem.isEmpty())throw new IllegalArgumentException(problem);
        State s=state(server);s.works.put(type,new Work(type,dimension,x,z,time));s.setDirty();
    }
    static boolean activeFor(MinecraftServer server,String dimension,int x,int z,String realm){
        Work work=get(server,CRUCIBLE);
        if(work==null||!work.dimension().equals(dimension))return false;
        long dx=(long)x-work.x(),dz=(long)z-work.z();
        if(dx*dx+dz*dz>(long)RADIUS*RADIUS)return false;
        // The virtual claim is authoritative for current control. The original
        // builder does not remain immune when the holding has been conquered.
        String presentOwner=ClaimEvents.holdingRealmAt(server,work.dimension(),work.x(),work.z());
        return !presentOwner.isEmpty()&&!presentOwner.equals(realm)
            &&DiplomacyManager.isAtWar(server,presentOwner,realm);
    }
    static int casualties(int exposedCycles){return HoldingInfrastructure.miasmaCasualties(exposedCycles);}
}
