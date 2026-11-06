package com.bannerclaim;
import java.util.*;
import java.io.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import net.minecraft.network.RegistryFriendlyByteBuf;

import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;

public final class ReputationMechanicsAudit {
    static void require(boolean value,String message){if(!value)throw new AssertionError(message);}
    static DeedTitles.Title title(int rank,boolean criminal){return new DeedTitles.Title(criminal?"theft":"defense","Test",rank,1,criminal);}
    static void goodwill()throws Exception{
        int half=GoodwillRules.rate(List.of(title(2,true),title(3,true)));require(half==5000,"Five criminal ranks are not a 50% penalty");
        var first=GoodwillRules.award(1,half,0);require(first.whole()==0&&first.remainder()==5000,"Half-point lost");
        var second=GoodwillRules.award(1,half,first.remainder());require(second.whole()==1&&second.remainder()==0,"Fractional goodwill did not carry");
        int lock=GoodwillRules.rate(List.of(title(5,true),title(5,true),title(6,false)));require(lock==0,"Heroic bonus bypassed criminal lock");
        require(GoodwillRules.award(100,lock,5000).whole()==0,"Locked player gained goodwill");
        require(GoodwillRules.rate(List.of(title(6,true),title(6,true)))==0,"Stacking below zero inverted gains");
        require(GoodwillRules.rate(List.of(title(2,false)))==12000,"Honorable title gain bonus missing");
        DeedTitleManager.Profile profile=new DeedTitleManager.Profile();profile.goodwillFractions.put("npc:test",5000);
        require(DeedTitleManager.Profile.load(profile.save()).goodwillFractions.get("npc:test")==5000,"Diplomatic fractions lost on reload");
        Class<?> village=Class.forName("com.bannerclaim.WorldChronicle$VillageStanding");var load=village.getDeclaredMethod("load",CompoundTag.class);load.setAccessible(true);
        CompoundTag n=new CompoundTag();n.putInt("localStanding",-60);n.putInt("goodwillFraction",5000);Object standing=load.invoke(null,n);
        var fraction=village.getDeclaredField("goodwillFraction");fraction.setAccessible(true);require(fraction.getInt(standing)==5000,"Village half-point lost on reload");
        profile.progress.put("civilian",new DeedTitles.Progress(100,"Villagers"));profile.infamy.put("npc:test",80);profile.grandInfamy=80;profile.lastCrimeDay=0;
        require(DeedTitleManager.notoriety(profile,"npc:test",180)==79,"Slow quiet-time infamy fade missing");
        DeedTitleManager.creditInfamy(profile,"npc:test",1,180);require(profile.grandInfamy==80,"Reoffending restored all decayed fame instead of awarding the single daily point");
    }
    static void clearance(){
        LocalTitleHistory history=new LocalTitleHistory();history.record("theft","npc:test","home","Theft",64,0);
        var mark=history.marks.get(LocalTitleHistory.key("theft","npc:test","home"));
        require(DeedTitles.earned("theft",history.effective(mark,179)).rank()==3,"Title faded too early");
        require(DeedTitles.earned("theft",history.effective(mark,180)).rank()==2,"Title did not fade one rank after 180 quiet days");
        require(DeedTitles.earned("theft",history.effective(mark,540))==null,"Title never expired");
        history.record("theft","npc:test","home","Theft",1,541);
        require(DeedTitles.earned("theft",history.effective(mark,541)).rank()==1,"Expired local case resurrected full old severity");
        history.record("vandalism","npc:test","other","Damage",100,541);
        for(int i=0;i<5;i++)require(history.serve("npc:test","home",542,10),"Service credit rejected early");
        require(!history.serve("npc:test","home",542,10),"Daily service cap bypassed");
        history=LocalTitleHistory.load(history.save());require(!history.serve("npc:test","home",542,10),"Reload reset service cap");
        require(history.serve("npc:test","home",543,10),"Service cap did not reset next day");
        history.clear("npc:test","home",20);require(history.pardoned("npc:test","home",20),"Pardon failed");
        require(!history.pardoned("npc:test","home",21),"New recognized infamy did not revoke pardon");
        require(DeedTitles.earned("vandalism",history.effective(history.marks.get(LocalTitleHistory.key("vandalism","npc:test","other")),543))!=null,"Local pardon erased another village's title");
        history=LocalTitleHistory.load(history.save());require(history.pardoned("npc:test","home",20),"Pardon lost across restart");
        history.record("theft","npc:test","home","Theft",1,544);require(!history.pardoned("npc:test","home",20),"Reoffending did not revoke pardon");
        require(history.marks.get(LocalTitleHistory.key("theft","npc:test","home")).count==1,"Pardoned case resurrected old count");
        var clean=new LocalTitleHistory();require(clean.serve("npc:test","home",1,0),"Clean player cannot perform village service");
        require(clean.service.get(LocalTitleHistory.place("npc:test","home"))==0,"Clean player banked future pardon credits");
    }
    static void packets(){
        String offer=LocalReputationManager.offerKey("npc:"+"x".repeat(2000),"dimension:"+"y".repeat(3000));
        require(offer.length()==36,"Long source identifiers escaped the bounded village offer");
        require(!offer.equals(LocalReputationManager.offerKey("npc:other","village")),"Village offers are not target-specific");
        var packet=new LocalReputationPayload("npc:test@village","Village","Status",-39.5,5000,5,20,256,true,List.of("Thief — rank 3"));
        var buffer=new RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(),net.minecraft.core.RegistryAccess.EMPTY);
        try{LocalReputationPayload.STREAM_CODEC.encode(buffer,packet);require(LocalReputationPayload.STREAM_CODEC.decode(buffer).equals(packet),"Local reputation packet lost fractions or service state");require(buffer.readableBytes()==0,"Trailing local-reputation fields");}finally{buffer.release();}
        var action=new LocalReputationActionPayload("bribe","npc:test@village",256);buffer=new RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(),net.minecraft.core.RegistryAccess.EMPTY);
        try{LocalReputationActionPayload.STREAM_CODEC.encode(buffer,action);require(LocalReputationActionPayload.STREAM_CODEC.decode(buffer).equals(action),"Expected village/price not preserved");}finally{buffer.release();}
    }
    static ClassNode read(String name)throws Exception{
        try(InputStream input=ReputationMechanicsAudit.class.getClassLoader().getResourceAsStream(name+".class")){require(input!=null,"Missing class "+name);ClassNode node=new ClassNode();new ClassReader(input).accept(node,ClassReader.SKIP_DEBUG);return node;}
    }
    static List<AnnotationNode> annotations(List<AnnotationNode> first,List<AnnotationNode> second){List<AnnotationNode> result=new ArrayList<>();if(first!=null)result.addAll(first);if(second!=null)result.addAll(second);return result;}
    static Object value(AnnotationNode annotation,String key){for(int i=0;i<annotation.values.size();i+=2)if(annotation.values.get(i).equals(key))return annotation.values.get(i+1);return null;}
    static void targets()throws Exception{
        int hooks=0;
        for(String name:List.of("Block","Use","Explosion","Fire","Projectile","Flow","Lava","Tnt","Attack","Ignition","Lightning")){
            ClassNode mixin=read("com/bannerclaim/mixin/Environmental"+name+"Mixin");
            AnnotationNode annotation=annotations(mixin.visibleAnnotations,mixin.invisibleAnnotations).stream().filter(a->a.desc.endsWith("/Mixin;")).findFirst().orElseThrow();
            Type target=(Type)((List<?>)value(annotation,"value")).get(0);ClassNode game=read(target.getInternalName());
            for(MethodNode method:mixin.methods)for(AnnotationNode inject:annotations(method.visibleAnnotations,method.invisibleAnnotations))if(inject.desc.endsWith("/WrapMethod;")){
                String selector=(String)((List<?>)value(inject,"method")).get(0);String targetName=selector.contains("(")?selector.substring(0,selector.indexOf('(')):selector;
                MethodNode gameMethod=game.methods.stream().filter(m->m.name.equals(targetName)&&(!selector.contains("(")||selector.equals(m.name+m.desc))).findFirst().orElseThrow(()->new AssertionError("Missing injection target "+target+" "+selector));
                Type[] expected=Type.getArgumentTypes(gameMethod.desc),actual=Type.getArgumentTypes(method.desc);
                require(actual.length==expected.length+1,"Wrapper arity mismatch "+selector);
                for(int i=0;i<expected.length;i++)require(expected[i].equals(actual[i]),"Wrapper parameter mismatch "+selector);
                require(Type.getReturnType(gameMethod.desc).equals(Type.getReturnType(method.desc)),"Wrapper return mismatch "+selector);
                require((gameMethod.access&Opcodes.ACC_STATIC)==(method.access&Opcodes.ACC_STATIC),"Wrapper static mismatch "+selector);
                if(!name.equals("Block")&&!name.equals("Ignition"))require(method.tryCatchBlocks.stream().anyMatch(t->t.type==null),"Causal context lacks finally cleanup "+selector);
                hooks++;
            }
        }require(hooks==13,"Environmental hook audit missed a wrapper: "+hooks);
    }
    static void environment()throws Exception{
        require(EnvironmentalRules.damage(false,false,false,false,false,false,true),"Confirmed destructive block change ignored");
        require(EnvironmentalRules.damage(false,false,true,false,false,false,true),"Player fire damage ignored");
        require(!EnvironmentalRules.damage(false,false,true,false,false,false,false),"Unattributed natural fire blamed on player");
        require(!EnvironmentalRules.damage(false,true,false,false,false,false,true),"Extinguishing charged as damage");
        require(!EnvironmentalRules.damage(false,false,false,false,false,true,true),"Own TNT priming charged as destroyed property");
        require(!EnvironmentalRules.damage(false,false,false,false,true,false,true),"Normal building double-charged environmentally");
        require(!EnvironmentalRules.damage(false,false,false,true,false,false,true),"Non-destructive same-block projectile update charged");
        CompoundTag tag=new CompoundTag();ListTag owners=new ListTag();CompoundTag owner=new CompoundTag();UUID actor=UUID.randomUUID();owner.putUUID("actor",actor);owner.putLong("pos",BlockPos.ZERO.asLong());owners.add(owner);tag.put("owners",owners);
        ListTag debts=new ListTag();CompoundTag debt=new CompoundTag();debt.putUUID("actor",actor);debt.putLong("pos",BlockPos.ZERO.asLong());debt.putString("realm","npc:test");debt.putString("criterion","civilian");debt.putString("reason","Offline fire death");debt.putInt("count",1);debt.putInt("local",60);debt.putLong("tenths",80);debts.add(debt);tag.put("debts",debts);
        var state=EnvironmentalResponsibility.State.load(tag,null);var restored=EnvironmentalResponsibility.State.load(state.save(new CompoundTag(),null),null);
        require(restored.owners.size()==1&&restored.debts.size()==1,"Fire ownership/offline consequences lost on reload");
        var saved=restored.save(new CompoundTag(),null);require(saved.getList("owners",Tag.TAG_COMPOUND).getCompound(0).getUUID("actor").equals(actor),"Hazard owner changed on reload");
        require(saved.getList("debts",Tag.TAG_COMPOUND).getCompound(0).getInt("local")==60,"Offline crime severity changed on reload");
        require(TitleReputationRules.incidentReward("vandalism",100,10)==1,"Merged small property offenses upgraded the daily fame reward");
                EnvironmentalResponsibility.begin(actor,EnvironmentalResponsibility.Kind.ACTION);
        var current=EnvironmentalResponsibility.class.getDeclaredMethod("current");current.setAccessible(true);
        Object outer=current.invoke(null);var actorField=outer.getClass().getDeclaredMethod("actor");actorField.setAccessible(true);
        EnvironmentalResponsibility.beginFire(null,BlockPos.ZERO);
        require(actorField.invoke(current.invoke(null))==null,"Natural fire inherited unrelated player context");
        EnvironmentalResponsibility.end();require(actorField.invoke(current.invoke(null)).equals(actor),"Nested causal context failed to restore owner");
        EnvironmentalResponsibility.end();require(current.invoke(null)==null,"Causal context leaked after completion");EnvironmentalResponsibility.clearSession();
    }
    public static void main(String[] args)throws Exception{goodwill();clearance();packets();targets();environment();System.out.println("Reputation mechanics audit passed: fractional rates, total lock, fade/pardon/reoffense/service persistence, packets, causal blocks and 13 verified environmental wrappers");}
}

