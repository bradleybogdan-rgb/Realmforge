package com.bannerclaim;
import java.util.*;
import net.minecraft.nbt.CompoundTag;
public final class DeedConductAudit {
    static void require(boolean value,String message){if(!value)throw new AssertionError(message);}
    static CompoundTag feat(int points,int grade,long publication,String mob){
        CompoundTag tag=new CompoundTag();tag.putInt("points",points);tag.putInt("grade",grade);tag.putLong("day",publication);tag.putLong("publicDay",publication);
        tag.putString("kind","boss");tag.putString("mobId",mob);tag.putString("origin","npc:test");return tag;
    }
    static void renownDailyPeaks()throws Exception{
        Class<?> type=Class.forName("com.bannerclaim.RenownManager$PlayerFame");
        var load=type.getDeclaredMethod("load",CompoundTag.class);load.setAccessible(true);
        var assess=RenownManager.class.getDeclaredMethod("assess",type,String.class,long.class);assess.setAccessible(true);
        CompoundTag data=new CompoundTag();net.minecraft.nbt.ListTag feats=new net.minecraft.nbt.ListTag();data.put("feats",feats);
        feats.add(feat(1,1,1,"a"));feats.add(feat(1,1,1,"b"));
        Object instance=load.invoke(null,data);
        require(((RenownManager.Assessment)assess.invoke(null,instance,"*",1L)).score()==1,"Same-day +1 renown deeds stacked");
        feats.add(feat(3,3,1,"c"));instance=load.invoke(null,data);
        require(((RenownManager.Assessment)assess.invoke(null,instance,"*",1L)).score()==3,"Larger renown did not replace daily peak");
        feats.add(feat(2,2,2,"d"));instance=load.invoke(null,data);
        require(((RenownManager.Assessment)assess.invoke(null,instance,"*",2L)).score()==5,"New renown day not counted independently");
        var save=type.getDeclaredMethod("save",UUID.class);save.setAccessible(true);
        instance=load.invoke(null,save.invoke(instance,UUID.randomUUID()));
        require(((RenownManager.Assessment)assess.invoke(null,instance,"*",2L)).score()==5,"Renown daily peaks lost on reload");
        feats.clear();for(int d=1;d<=60;d++)feats.add(feat(1,1,d,"routine"));instance=load.invoke(null,data);
        int before=((RenownManager.Assessment)assess.invoke(null,instance,"*",61L)).score();
        require(before>29,"Overall meter is still hiding earned daily points behind a regional feat gate");
        feats.add(feat(2,2,61,"major"));instance=load.invoke(null,data);
        require(((RenownManager.Assessment)assess.invoke(null,instance,"*",61L)).score()-before==2,"New major feat released stacked hidden points into overall meter");
    }
    public static void main(String[] args)throws Exception{
        require(DeedTitles.catalogueSize()>=200,"Title catalogue too small");
        require(PrivateRoomRules.lowObstacle(0.0625)&&!PrivateRoomRules.lowObstacle(1),"Carpet classified as a wall");
        require(!PrivateRoomRules.enclosed((x,z)->x==0&&z==0?PrivateRoomRules.Cell.BED:PrivateRoomRules.Cell.EXTERIOR),"Standing on outdoor bed marked private");
        require(PrivateRoomRules.enclosed((x,z)->x==0&&z==0?PrivateRoomRules.Cell.BED:Math.abs(x)==2||Math.abs(z)==2?PrivateRoomRules.Cell.WALL:PrivateRoomRules.Cell.OPEN),"Standing on indoor bed lost room detection");
        var theftTitle=DeedTitles.earned("theft",new DeedTitles.Progress(64,"Theft"));
        String titleHelp=DeedTitles.description(theftTitle,new DeedTitles.Progress(64,"Theft"));
        require(titleHelp.contains("64")&&titleHelp.contains("daily-capped notoriety")&&titleHelp.contains("Goodwill gains: -30%"),"Title description missing cause or actual modifiers");
        require(TitleReputationRules.reach(0,14).equals("Local"),"Minor notoriety became kingdom fame");
        require(TitleReputationRules.reach(30,0).equals("Kingdom")&&TitleReputationRules.reach(0,70).equals("Global"),"Fame reach thresholds incorrect");
        require(TitleReputationRules.identity(0,0,false,true)==null,"Deeds alone created a legend title");
        require(TitleReputationRules.identity(70,0,true,false).name().equals("Bright King"),"Ruler identity missing");
        require(!TitleReputationRules.identity(70,0,false,false).name().contains("King"),"Non-ruler given royal title");
        require(TitleReputationRules.identity(0,70,false,true).name().equals("Dark Lord"),"Notorious identity missing");
        require(TitleReputationRules.identity(70,70,false,true).name().equals("Dread Legend"),"Hybrid identity missing");
        require(TitleReputationRules.identity(14,0,false,false)==null,"Faded renown retained public identity");

        require(DeedTitles.comment(theftTitle,0).contains("stores"),"Theft title dialogue not contextual");
        var dragonTitle=DeedTitles.earned("boss:minecraft:ender_dragon",new DeedTitles.Progress(1,"Dragon"));
        require(DeedTitles.comment(dragonTitle,1).contains("Dragon Slayer"),"Heroic title missing from dialogue");
        require(DeedTitles.notoriety(Map.of("civilian",new DeedTitles.Progress(1,"")))==20,"Civilian notoriety incorrect");
        require(DeedTitles.notoriety(Map.of("boss:minecraft:wither",new DeedTitles.Progress(100,"")))==0,"Heroic deeds create notoriety");
        require(DeedTitles.notoriety(Map.of("civilian",new DeedTitles.Progress(Integer.MAX_VALUE,"")))==100,"Notoriety cap overflow");
        require(DeedTitles.notorietyUnits(Map.of("civilian",new DeedTitles.Progress(6,"")))>DeedTitles.notorietyUnits(Map.of("civilian",new DeedTitles.Progress(5,""))),"Severe repeated deeds stopped earning fame credits after raw score cap");
        require(DeedTitles.notoriety(Map.of("theft",new DeedTitles.Progress(64,"")))==8,"Per-item notoriety incorrect");
        var packet=new ChronicleSnapshotPayload("journal","Reputation","",List.of(),List.of(
            new ChronicleSnapshotPayload.RenownRegion("Test",80,"Famous","Dragon Slayer • Murderer",-8,2,1,60,"Earned for: victories. Direct stat modifiers: none.")),37,42);
        var buffer=new net.minecraft.network.RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(),net.minecraft.core.RegistryAccess.EMPTY);
        try{
            ChronicleSnapshotPayload.STREAM_CODEC.encode(buffer,packet);
            require(ChronicleSnapshotPayload.STREAM_CODEC.decode(buffer).equals(packet),"Dual reputation/title packet did not round-trip");
            require(buffer.readableBytes()==0,"Unread reputation packet data");
        }finally{buffer.release();}
        require(DeedTitles.earned("hunt:minecraft:zombie",new DeedTitles.Progress(4,"Zombie"))==null,"Title awarded early");
        require(DeedTitles.earned("boss:minecraft:ender_dragon",new DeedTitles.Progress(1,"Dragon")).name().equals("Dragon Slayer"),"Dragon title missing");
        var deeds=new LinkedHashMap<String,DeedTitles.Progress>();
        deeds.put("boss:mod:one",new DeedTitles.Progress(25,"One"));deeds.put("boss:mod:two",new DeedTitles.Progress(25,"Two"));
        deeds.put("boss:mod:three",new DeedTitles.Progress(25,"Three"));deeds.put("theft",new DeedTitles.Progress(1,"Theft"));
        var prominent=DeedTitles.prominent(deeds);
        require(prominent.size()==3,"Three-title cap broken");
        require(prominent.stream().anyMatch(DeedTitles.Title::criminal),"Heroic titles concealed crime");
        require(deeds.size()==4,"Selecting prominent titles erased other deeds");
        deeds.put("theft",new DeedTitles.Progress(64,"Theft"));
        require(DeedTitles.prominent(deeds).stream().filter(t->t.criterion().equals("theft")).count()==1,"Promotion duplicated title slot");
        require(ConductRules.removed(Map.of("bread",64),Map.of("bread",63))==1,"Single withdrawal miscounted");
        require(ConductRules.removed(Map.of("bread",64),Map.of("bread",0,"stone",64))==64,"Replacement hid theft");
        require(ConductRules.removed(Map.of("bread",64),Map.of("bread",128))==0,"Deposit charged as theft");
        require(ConductRules.removed(Map.of("enchanted",1,"plain",1),Map.of("plain",2))==1,"Variant replacement hid theft");
        require(ConductRules.removed(Map.of("bread",64),Map.of("bread",64))==0,"Internal rearrangement charged as theft");
        require(ConductRules.whole(9)==0&&ConductRules.whole(10)==1&&ConductRules.whole(640)==64,"Fractional grievance incorrect");
        require(ConductRules.standing(-160)==-100&&ConductRules.standing(-60)==-60,"Negative local standing lost");
        require(PrivateRoomRules.enclosed((x,z)->Math.abs(x)==2||Math.abs(z)==2?PrivateRoomRules.Cell.WALL:x==1&&z==1?PrivateRoomRules.Cell.BED:PrivateRoomRules.Cell.OPEN),"Enclosed bedroom not detected");
        require(!PrivateRoomRules.enclosed((x,z)->PrivateRoomRules.Cell.OPEN),"Open wilderness marked private");
        require(!PrivateRoomRules.enclosed((x,z)->Math.abs(x)==2||Math.abs(z)==2?PrivateRoomRules.Cell.WALL:PrivateRoomRules.Cell.OPEN),"Bedless public room marked private");
        require(!PrivateRoomRules.enclosed((x,z)->x==0&&z==2?PrivateRoomRules.Cell.EXTERIOR:Math.abs(x)==2||Math.abs(z)==2?PrivateRoomRules.Cell.WALL:x==1&&z==1?PrivateRoomRules.Cell.BED:PrivateRoomRules.Cell.OPEN),"Exterior opening ignored");
        DeedTitleManager.Profile profile=new DeedTitleManager.Profile();profile.progress.putAll(deeds);profile.known.put("theft",new HashSet<>(Set.of("npc:eastfold")));
        profile.villages.put("theft",new HashSet<>(Set.of("npc:eastfold@village")));
        profile.infamy.put("npc:eastfold",10);profile.creditDay=1;profile.dailyCredits=1;profile.grandInfamy=10;
        var restored=DeedTitleManager.Profile.load(profile.save());
        require(restored.progress.equals(profile.progress)&&restored.known.get("theft").contains("npc:eastfold"),"Deeds/publicity did not survive reload");
        require(restored.villages.equals(profile.villages)&&restored.infamy.equals(profile.infamy)&&restored.dailyCredits==1&&restored.grandInfamy==10,"Origins/infamy/daily budget lost on reload");
        restored.progress.put("theft",new DeedTitles.Progress(5000,"Theft"));
        require(DeedTitleManager.eligible(restored,"npc:eastfold","village",1000).containsKey("theft"),"Origin village forgot severe local title");
        require(!DeedTitleManager.eligible(restored,"npc:eastfold","other",1000).containsKey("theft"),"Max-rank local title spread inside kingdom");
        require(!DeedTitleManager.eligible(restored,"npc:foreign","other",1000).containsKey("theft"),"Max-rank local title spread globally");
        DeedTitleManager.creditInfamy(restored,"npc:eastfold",1,1);
        require(restored.grandInfamy==10,"Repeated +1 stacked");
        DeedTitleManager.creditInfamy(restored,"npc:eastfold",3,1);
        require(restored.grandInfamy==12&&restored.dailyCredits==3,"+1 then +3 failed to upgrade by only +2");
        DeedTitleManager.creditInfamy(restored,"npc:other",2,1);
        require(restored.grandInfamy==12,"Realm change bypassed daily peak");
        restored=DeedTitleManager.Profile.load(restored.save());
        DeedTitleManager.creditInfamy(restored,"npc:eastfold",3,1);
        require(restored.grandInfamy==12,"Reload bypassed daily peak");
        DeedTitleManager.creditInfamy(restored,"npc:eastfold",1,2);
        require(restored.grandInfamy==13,"New day did not reset peak");
        DeedTitleManager.creditInfamy(restored,"npc:eastfold",3,2);
        require(restored.grandInfamy==15,"New-day stronger action stacked instead of replacing");
        var minor=new DeedTitleManager.Profile();minor.progress.put("trespass",new DeedTitles.Progress(100000,"Trespass"));
        for(int day=0;day<100;day++)DeedTitleManager.creditInfamy(minor,"npc:eastfold",100,day);
        require(DeedTitleManager.notoriety(minor,"npc:eastfold",100)==14,"Trespassing alone built public legend");
        restored.progress.put("civilian",new DeedTitles.Progress(100,"Villagers"));restored.infamy.put("npc:eastfold",67);restored.grandInfamy=67;
        DeedTitleManager.creditInfamy(restored,"npc:eastfold",3,3);
        require(restored.infamy.get("npc:eastfold")==70,"Severe notoriety failed to reach legend tier");
        require(DeedTitleManager.notoriety(restored,"npc:foreign",3)==0,"Infamy spread instantly");
        require(DeedTitleManager.notoriety(restored,"npc:foreign",100)==70,"Legendary notoriety did not spread through rumors");
        require(!DeedTitleManager.eligible(restored,"npc:foreign","other",100).containsKey("theft"),"Worldwide fame promoted a local theft label");
        var legacy=restored.save();legacy.remove("infamyV2");legacy.remove("legendarySince");legacy.remove("grandInfamy");
        var oldSave=DeedTitleManager.Profile.load(legacy);
        require(oldSave.infamy.get("npc:eastfold")==14&&DeedTitleManager.notoriety(oldSave,"npc:foreign",1000)==0,"Legacy severity became an instant global legend");
        var migrated=DeedTitleManager.Profile.load(new CompoundTag());require(migrated.infamy.isEmpty(),"Blank legacy profile gained infamy");
        require(RenownRules.dailyUpgrade(1,1)==0&&RenownRules.dailyUpgrade(1,3)==2&&RenownRules.dailyUpgrade(3,1)==0,"Daily maximum delta incorrect");
        renownDailyPeaks();
        Class<?> type=Class.forName("com.bannerclaim.WorldChronicle$VillageStanding");
        var load=type.getDeclaredMethod("load",CompoundTag.class);load.setAccessible(true);
        var field=type.getDeclaredField("localStanding");field.setAccessible(true);
        CompoundTag village=new CompoundTag();village.putInt("localStanding",-60);
        require(field.getInt(load.invoke(null,village))==-60,"Village crimes lost on reload");
        require(field.getInt(load.invoke(null,new CompoundTag()))==0,"Legacy village standing did not default to neutral");
        Class<?> state=Class.forName("com.bannerclaim.DiplomacyManager$State");
        var stateLoad=state.getDeclaredMethod("load",CompoundTag.class,net.minecraft.core.HolderLookup.Provider.class);stateLoad.setAccessible(true);
        var fractions=state.getDeclaredField("crimeTenths");fractions.setAccessible(true);
        CompoundTag nbt=new CompoundTag(),fractionTag=new CompoundTag();fractionTag.putInt("pair",7);nbt.put("crimeTenths",fractionTag);
        require(((Map<?,?>)fractions.get(stateLoad.invoke(null,nbt,null))).get("pair").equals(7),"Fractional theft lost on reload");
        System.out.println("Deed/conduct audit passed: "+DeedTitles.catalogueSize()+" titles, three prominent slots, crime visibility, theft accounting, private rooms and saved records");
    }
}



