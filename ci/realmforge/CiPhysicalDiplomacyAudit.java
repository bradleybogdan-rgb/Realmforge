package com.bannerclaim;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * CI-only *physical entity* contract: the real NeoForge event bus processes
 * actual Mob#setTarget and LivingEntity#hurt calls in a loaded server chunk.
 * The source only exists in the disposable workflow checkout and NEVER ships
 * in Realmforge or modifies stable main.
 *
 * Real vanilla zombie recruits test the Monster-vs-owner priority; real wolves
 * exercise OwnableEntity tame/follower ownership; the optional HYW jar must be
 * installed separately to claim native HYW entity coverage. No fake status
 * function or virtual regiment metrics are substituted for actual entities.
 */
final class CiPhysicalDiplomacyAudit {
    private CiPhysicalDiplomacyAudit() {}
    private static void verify(boolean ok,String issue){
        if(!ok)throw new IllegalStateException("CI_PHYSICAL_RELATIONS FAIL: "+issue);
    }
    private static void checkTarget(net.minecraft.world.entity.Mob mob,
            net.minecraft.world.entity.LivingEntity target,boolean permitted,String label){
        mob.setTarget(null);
        mob.setTarget(target);
        boolean acquired=mob.getTarget()==target;
        verify(acquired==permitted,label+" expectedTarget="+permitted+" got="+acquired);
        mob.setTarget(null);
    }
    private static void checkDamage(net.minecraft.world.entity.LivingEntity victim,
            net.minecraft.world.entity.Mob attacker,boolean permitted,String label){
        float before=victim.getHealth();
        boolean didHurt=victim.hurt(victim.damageSources().mobAttack(attacker),4.0F);
        boolean lost=victim.getHealth()<before-0.01F;
        verify(lost==permitted,label+" expectedDamage="+permitted+
            " damaged="+lost+" sourceAccepted="+didHurt);
    }
    static int run(CommandSourceStack source){
        MinecraftServer server=source.getServer();
        ServerLevel level=server.overworld();
        NpcKingdomManager.State state=NpcKingdomManager.state(server);
        var master=state.kingdoms.get("khazrad");
        var first=state.kingdoms.get("saharim");
        var second=state.kingdoms.get("grukmar");
        var outsider=state.kingdoms.get("eastfold");
        verify(master!=null&&first!=null&&second!=null&&outsider!=null,
            "Eight-kingdom fixture must contain Khazrad Saharim Grukmar Eastfold");
        verify(first.overlordId.isBlank()&&second.overlordId.isBlank(),
            "Physical audit requires two initially independent subjects");
        String originalFirst=first.overlordId, originalSecond=second.overlordId;
        String a="npc:saharim",b="npc:grukmar",c="npc:eastfold";
        int oldAb=DiplomacyManager.score(server,a,b);
        int oldAc=DiplomacyManager.score(server,a,c);
        int oldBc=DiplomacyManager.score(server,b,c);
        List<Entity> spawned=new ArrayList<>();
        boolean hywInstalled=net.neoforged.fml.ModList.get().isLoaded("hundred_years_war");
        try{
            // Negative historical opinions are *not* a formal war.
            DiplomacyManager.makePeace(server,a,b,0L);
            DiplomacyManager.makePeace(server,a,c,0L);
            DiplomacyManager.makePeace(server,b,c,0L);
            DiplomacyManager.setScore(server,a,b,-90);
            DiplomacyManager.setScore(server,a,c,-90);
            DiplomacyManager.setScore(server,b,c,-90);
            first.overlordId=master.kingdomId.toString();
            second.overlordId=master.kingdomId.toString();
            state.setDirty();
            DiplomacyManager.refreshFeudalRelations(server);
            UUID aId=ClaimEvents.npcOwnerId(first.name);
            UUID bId=ClaimEvents.npcOwnerId(second.name);
            UUID cId=ClaimEvents.npcOwnerId(outsider.name);

            // Force-load one genuine Overworld chunk, not a virtual company.
            int x=8,z=8;
            level.getChunk(x>>4,z>>4);
            int y=level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,x,z)+1;
            Zombie ours=EntityType.ZOMBIE.create(level);
            Zombie sibling=EntityType.ZOMBIE.create(level);
            Zombie neutral=EntityType.ZOMBIE.create(level);
            Zombie hostile=EntityType.ZOMBIE.create(level);
            Zombie secondHostile=EntityType.ZOMBIE.create(level);
            Wolf wolfA=EntityType.WOLF.create(level);
            Wolf wolfB=EntityType.WOLF.create(level);
            // Vanilla sheep and zombie stand in for arbitrary future custom
            // passive AND hostile mobs: no owner or HYW interface, only a
            // persistent kingdom UUID membership tag.
            Sheep taggedSibling=EntityType.SHEEP.create(level);
            Zombie taggedEnemy=EntityType.ZOMBIE.create(level);
            verify(ours!=null&&sibling!=null&&neutral!=null&&hostile!=null
                &&secondHostile!=null&&wolfA!=null&&wolfB!=null
                &&taggedSibling!=null&&taggedEnemy!=null,
                "NeoForge failed to construct vanilla combat/follower entities");
            Zombie[] zombies={ours,sibling,neutral,hostile,secondHostile};
            UUID[] owners={aId,bId,cId,cId,cId};
            for(int i=0;i<zombies.length;i++){
                zombies[i].getPersistentData().putUUID("BannerClaimMobOwner",owners[i]);
                zombies[i].setNoAi(true);
                zombies[i].moveTo(x+(i%3)*2,y,z+(i/3)*2,0.0F,0.0F);
                verify(level.addFreshEntity(zombies[i]),"Failed to spawn real recruited zombie "+i);
                spawned.add(zombies[i]);
            }
            wolfA.setOwnerUUID(aId);wolfB.setOwnerUUID(bId);
            verify(aId.equals(wolfA.getOwnerUUID())&&bId.equals(wolfB.getOwnerUUID()),
                "Real OwnableEntity owner UUID not persisted in vanilla tames");
            wolfA.setNoAi(true);wolfB.setNoAi(true);
            wolfA.moveTo(x+6,y,z,0.0F,0.0F);
            wolfB.moveTo(x+7,y,z,0.0F,0.0F);
            verify(level.addFreshEntity(wolfA)&&level.addFreshEntity(wolfB),
                "Failed to spawn real owned wolves");
            spawned.add(wolfA);spawned.add(wolfB);
            KingdomMobAllegiance.mark(taggedSibling,second.kingdomId);
            KingdomMobAllegiance.mark(taggedEnemy,outsider.kingdomId);
            taggedSibling.setNoAi(true);taggedEnemy.setNoAi(true);
            taggedSibling.moveTo(x+7,y,z+2,0.0F,0.0F);
            taggedEnemy.moveTo(x+9,y,z+2,0.0F,0.0F);
            verify(level.addFreshEntity(taggedSibling)&&level.addFreshEntity(taggedEnemy),
                "Generic kingdom-only custom soldier representatives failed to spawn");
            spawned.add(taggedSibling);spawned.add(taggedEnemy);
            verify(KingdomMobAllegiance.owner(taggedSibling)==null
                &&"npc:grukmar".equals(KingdomMobAllegiance.kingdom(server,taggedSibling))
                &&KingdomMobAllegiance.owner(taggedEnemy)==null
                &&"npc:eastfold".equals(KingdomMobAllegiance.kingdom(server,taggedEnemy)),
                "Custom kingdom-only entity must resolve its stable realm ID without owner");

            verify("ALLY".equals(DiplomacyManager.relation(server,aId,bId))
                &&DiplomacyManager.alliedOwners(server,aId,bId),
                "Distinct siblings must be effective allies despite -90 opinion");
            verify(!DiplomacyManager.hostileOwners(server,aId,cId)
                &&"NEUTRAL".equals(DiplomacyManager.relation(server,aId,cId)),
                "Foreign negative opinion must not be mistaken for declared war");

            checkTarget(ours,sibling,false,"recruited zombie vs sibling soldier");
            checkTarget(ours,taggedSibling,false,"recruited soldier vs generic custom sibling");
            checkDamage(taggedSibling,ours,false,"generic custom sibling protected by damage event");
            checkTarget(ours,neutral,false,"recruited zombie vs owned neutral monster");
            checkTarget(wolfA,sibling,false,"actual owned tame vs sibling soldier");
            checkTarget(wolfB,ours,false,"actual owned tame vs sibling recruit");
            checkTarget(wolfA,neutral,false,"actual owned tame vs neutral soldier");
            checkDamage(sibling,ours,false,"physical allied recruited monster damage");
            checkDamage(ours,wolfB,false,"physical sibling tame/follower damage");
            checkDamage(neutral,ours,false,"physical neutral recruited monster damage");
            verify(MobUnitBridge.nearbyEnemy(ours)!=sibling
                    &&MobUnitBridge.nearbyEnemy(ours)!=neutral,
                "Monster-species acquisition must not choose sibling or neutral owner");

            verify(DiplomacyManager.declareWar(server,a,c,true),
                "CI must be able to declare explicit real foreign hostility");
            verify(DiplomacyManager.hostileOwners(server,aId,cId),
                "Foreign enemies must be recognized");
            checkTarget(ours,hostile,true,"recruited soldier vs declared foreign enemy");
            checkTarget(ours,taggedEnemy,true,"recruited soldier vs tag-only custom enemy");
            checkDamage(taggedEnemy,ours,true,"real damage allowed against tag-only custom enemy");
            // Target existed while an external war was lawful. The same
            // physical soldier must stop attacking immediately after peace.
            ours.setTarget(hostile);
            verify(ours.getTarget()==hostile,"Enemy soldier target not acquired before ceasefire");
            DiplomacyManager.makePeace(server,a,c,0L);
            checkDamage(hostile,ours,false,"ceasefire blocks existing target damage");
            verify(ours.getTarget()==null,
                "Enemy target must be cleared after ceasefire");
            verify(DiplomacyManager.declareWar(server,a,c,true),
                "CI must be able to resume a real declared war after ceasefire");
            checkDamage(hostile,ours,true,"physical enemy soldier damage");
            verify(DiplomacyManager.declareWar(server,b,c,true),
                "Second faction must be able to declare real foreign hostility");
            checkTarget(wolfB,secondHostile,true,"owned tame vs declared foreign enemy");
            checkDamage(secondHostile,wolfB,true,"physical tame damage vs enemy");

            // The next part tests graph teardown, NOT the production autonomy
            // decision itself. Separate real 50-150 cycle tests cover actual
            // negotiated independence and rebellion policy and persistence.
            second.overlordId="";
            state.setDirty();
            DiplomacyManager.refreshFeudalRelations(server);
            verify(!DiplomacyManager.alliedOwners(server,aId,bId)
                &&"NEUTRAL".equals(DiplomacyManager.relation(server,aId,bId)),
                "Independent former sibling must lose automatic alliance immediately");
            checkTarget(ours,sibling,false,"formerly allied but neutral before war");
            checkTarget(ours,taggedSibling,false,"tag-only former sibling now neutral");
            checkDamage(taggedSibling,ours,false,"tag-only neutral custom member protected");
            checkDamage(sibling,ours,false,"neutral former sibling damage blocked");
            verify(DiplomacyManager.declareWar(server,a,b,true),
                "Independence must make ordinary war possible again");
            checkTarget(ours,sibling,true,"formerly allied siblings now at war");
            checkTarget(ours,taggedSibling,true,"tag-only independent sibling now hostile");
            checkDamage(sibling,ours,true,"formerly allied soldiers now hostile");

            String verdict="CI_PHYSICAL_RELATIONS PASS actualEntities=9"+
                " soldiers=5 ownedWolves=2 taggedCustomRepresentatives=2 (sheep+zombie)"+
                " siblingAlliance=true neutralSafe=true"+
                " enemyTargetAndDamage=true independenceLossOfAlly=true"+
                " independenceWarDamage=true HYW_RUNTIME="+
                (hywInstalled?"PRESENT_NATIVE_ENTITY_NOT_SPAWNED":"NOT_INSTALLED");
            source.sendSuccess(()->Component.literal(verdict),false);
            return 1;
        } finally {
            for(Entity entity:spawned)if(entity!=null&&!entity.isRemoved())entity.discard();
            DiplomacyManager.makePeace(server,a,b,0L);
            DiplomacyManager.makePeace(server,a,c,0L);
            DiplomacyManager.makePeace(server,b,c,0L);
            first.overlordId=originalFirst;
            second.overlordId=originalSecond;
            DiplomacyManager.setScore(server,a,b,oldAb);
            DiplomacyManager.setScore(server,a,c,oldAc);
            DiplomacyManager.setScore(server,b,c,oldBc);
            state.setDirty();
            DiplomacyManager.refreshFeudalRelations(server);
        }
    }
}
