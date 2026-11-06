package com.bannerclaim;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.nbt.CompoundTag;

public final class PublicNoticeAudit {
    private static void require(boolean condition,String message){if(!condition)throw new AssertionError(message);}
    private static PublicNoticeRules.Fact fact(long id,long day,String category,String dim,int x,int priority){
        return new PublicNoticeRules.Fact(id,day,category,"Public event "+id,"Verified public account "+id,dim,x,0,priority);
    }
    private static void selection(){
        List<PublicNoticeRules.Fact> facts=new ArrayList<>();
        for(int i=0;i<50;i++)facts.add(fact(i,10,"Military","minecraft:overworld",0,2));
        facts.add(fact(100,10,"Economy","minecraft:overworld",0,1));
        facts.add(fact(101,10,"Diplomacy","minecraft:overworld",0,1));
        facts.add(fact(102,10,"Culture","minecraft:overworld",0,3));
        facts.add(fact(103,10,"Military","minecraft:the_nether",0,3));
        facts.add(fact(104,10,"Economy","minecraft:overworld",10000,3));
        facts.add(fact(105,11,"Diplomacy","minecraft:overworld",0,3));
        facts.add(fact(106,10,"Diplomacy","*",0,3));
        var selected=PublicNoticeRules.select(facts,"minecraft:overworld",0,0,10);
        require(selected.size()==PublicNoticeRules.DAILY_LIMIT,"Daily board limit not applied");
        require(selected.stream().anyMatch(f->f.id()==100)&&selected.stream().anyMatch(f->f.id()==101),"Military spam crowded out economics/politics");
        for(long excluded:new long[]{102,103,104,105,106})require(selected.stream().noneMatch(f->f.id()==excluded),"Unrelated/unarrived event posted: "+excluded);
        require(selected.equals(PublicNoticeRules.select(facts,"minecraft:overworld",0,0,10)),"Board not deterministic");
        require(PublicNoticeRules.select(List.of(fact(1,8,"Diplomacy","*",0,3)),"minecraft:overworld",0,0,10).size()==1,"Arrived global public event missing");
        require(PublicNoticeRules.select(List.of(fact(1,9,"Economy","minecraft:overworld",1536,1)),"minecraft:overworld",0,0,10).isEmpty(),"Distant event arrived instantly");
        require(PublicNoticeRules.select(List.of(fact(1,8,"Economy","minecraft:overworld",1536,1)),"minecraft:overworld",0,0,10).size()==1,"Distant event never arrived");
        require(PublicNoticeRules.select(List.of(fact(1,0,"Economy","minecraft:overworld",0,1)),"minecraft:overworld",0,0,11).isEmpty(),"Expired news remained current");
        require(PublicNoticeRules.select(List.of(fact(1,10,"Economy","minecraft:overworld",0,1)),"minecraft:overworld",0,0,10).size()==1,"Quiet boards should show actual news without filler");
        var repeatedRoutes=List.of(
            new PublicNoticeRules.Fact(201,8,"Trade","New trade between Aeloria and Eastfold","Route opened","minecraft:overworld",0,0,2),
            new PublicNoticeRules.Fact(202,9,"Trade","Trade ends between Aeloria and Eastfold","Route interrupted","minecraft:overworld",0,0,1));
        var latest=PublicNoticeRules.select(repeatedRoutes,"minecraft:overworld",0,0,10);
        require(latest.size()==1&&latest.get(0).id()==202,"Old trade opening displaced newer closure");
        facts.add(facts.get(0));selected=PublicNoticeRules.select(facts,"minecraft:overworld",0,0,10);
        require(selected.stream().map(PublicNoticeRules.Fact::id).distinct().count()==selected.size(),"Duplicate board event");
    }
    private static void roles(){
        for(String category:List.of("Economy","Military","Diplomacy","Trade","Expansion","Conquest","Founding")){
            require(!PublicNoticeRules.loreAllowed(category,"anything"),"Public affairs remained in private gossip pool");
            String opinion=PublicNoticeRules.opinion(category,123);
            require(!opinion.isBlank()&&!opinion.contains("troops at"),"Empty opinion or invented positions");
        }
        require(PublicNoticeRules.loreAllowed("Local Lore","nature_flowers"),"Ordinary local knowledge removed");
        require(!PublicNoticeRules.loreAllowed("Kingdom","realm_posture_offensive"),"Strategic posture leaked through lore");
    }
    private static void persistence() throws Exception {
        Class<?> news=Class.forName("com.bannerclaim.WorldChronicle$News");
        var loadNews=news.getDeclaredMethod("load",CompoundTag.class);loadNews.setAccessible(true);
        var publicFact=WorldChronicle.class.getDeclaredMethod("publicFact",news);publicFact.setAccessible(true);
        CompoundTag event=new CompoundTag();event.putLong("id",1);event.putLong("day",10);event.putString("category","Economy");
        event.putString("title","Trade announcement");event.putString("public","A public trade agreement.");
        event.putString("trusted","SECRET TREASURY AND TROOP POSITIONS");event.putString("dimension","minecraft:overworld");event.putInt("priority",1);
        var fact=(PublicNoticeRules.Fact)publicFact.invoke(null,loadNews.invoke(null,event));
        require(fact.text().equals("A public trade agreement.")&&!fact.toString().contains("SECRET"),"Trusted intelligence leaked into board publication");
        Class<?> type=Class.forName("com.bannerclaim.WorldChronicle$BoardNotice");
        var load=type.getDeclaredMethod("load",CompoundTag.class);load.setAccessible(true);
        var save=type.getDeclaredMethod("save");save.setAccessible(true);
        var official=type.getDeclaredMethod("official");official.setAccessible(true);
        CompoundTag legacy=new CompoundTag();legacy.putLong("id",42);legacy.putString("text","Old village report");
        Object old=load.invoke(null,legacy);require(!(boolean)official.invoke(old),"Legacy gossip relabelled official");
        legacy.putBoolean("official",true);Object notice=load.invoke(null,legacy);
        require((boolean)official.invoke(load.invoke(null,save.invoke(notice))),"Official notice flag lost across save");
        Class<?> pool=Class.forName("com.bannerclaim.WorldChronicle$VillagePool");
        var poolLoad=pool.getDeclaredMethod("load",CompoundTag.class);poolLoad.setAccessible(true);
        var poolSave=pool.getDeclaredMethod("save",String.class);poolSave.setAccessible(true);
        CompoundTag n=new CompoundTag();n.putLong("noticeDay",10);n.putLong("noticeSerial",99);n.putLongArray("publicIds",new long[]{1,2,3});
        var posts=new net.minecraft.nbt.ListTag();posts.add(legacy);n.put("posted",posts);
        CompoundTag restored=(CompoundTag)poolSave.invoke(poolLoad.invoke(null,n),"village");
        require(restored.getLong("noticeDay")==10&&restored.getLongArray("publicIds").length==3,"Daily board cache lost across restart");
        require(restored.getList("posted",10).size()==1,"Saved notice lost");
    }
    public static void main(String[] args) throws Exception{selection();roles();persistence();System.out.println("Public notice audit passed: independent daily selection, local arrival, category balance, deduplication, opinion separation and legacy/save persistence");}
}
