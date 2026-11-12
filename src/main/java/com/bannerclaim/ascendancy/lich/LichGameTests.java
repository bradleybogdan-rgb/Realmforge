package com.bannerclaim.ascendancy.lich;

import com.bannerclaim.ascendancy.progression.Progress;
import com.mojang.authlib.GameProfile;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("bannerclaim")
@PrefixGameTestTemplate(false)
public final class LichGameTests {
    @GameTest(template="lycanthrope_trail_test")
    public static void circuitsEnforceAlignmentAndEchoCost(GameTestHelper test){
        FakePlayer player=player(test);
        try{
            Lich.manage(player,"choose","",0);
            reject(test,()->Lich.manage(player,"start","ossuary",0));
            anchor(test,player);
            test.assertValueEqual(view(player).echoes()[0],1,"First vessel gives one Fierce echo");
            var relic=new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.ECHO_SHARD,2);
            relic.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME,net.minecraft.network.chat.Component.literal("Test shard"));
            player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,relic);
            Lich.manage(player,"display","",0);
            test.assertValueEqual(relic.getCount(),1,"One item moves onto the shelf");
            reject(test,()->Lich.manage(player,"display","",1));
            Lich.clear(player);
            test.assertValueEqual(view(player).shelf().getFirst().name(),"Test shard","Artifact data survives reload");
            Lich.manage(player,"retrieve","",0);
            test.assertTrue(view(player).shelf().getFirst()==null&&relic.getCount()==2,"Retrieval returns the original artifact");
            Lich.manage(player,"arrange","",1);
            test.assertValueEqual(view(player).plinths()[2],1,"Epitaph now occupies the center");
            test.assertValueEqual(view(player).plinths()[1],2,"Seal takes Epitaph's former plinth");
            Lich.clear(player);
            test.assertValueEqual(view(player).plinths()[2],1,"Arrangement survives reload");
            Lich.manage(player,"start","ossuary",0);
            Lich.manage(player,"arrange","",0);
            test.assertTrue(view(player).circuit()==null,"Swapping the center object clears the unfinished circuit");
            test.assertValueEqual(view(player).echoes()[0],1,"Swapping an unfinished circuit costs no echoes");
            test.assertValueEqual(view(player).plinths()[2],0,"The new object sits at the center");
            Lich.manage(player,"start","ossuary",0);
            reject(test,()->Lich.manage(player,"seal","",0));
            test.assertValueEqual(view(player).echoes()[0],1,"Failed alignment spends no echoes");
            var before=view(player).circuit();
            Lich.manage(player,"turn","3",0);
            var after=view(player).circuit();
            test.assertValueEqual(after.rings()[0],(before.rings()[0]+3)%8,"Outer gear moved through three notches");
            test.assertValueEqual(after.rings()[1],(before.rings()[1]+3)%8,"Outer gear couples to middle");
            reject(test,()->Lich.manage(player,"turn","8",0));
            Lich.manage(player,"turn","-3",0);
            solve(player);
            Lich.manage(player,"seal","",0);
            test.assertTrue(view(player).owned().contains("lich_ossuary"),"Alignment grants an actual wheel art");
            test.assertValueEqual(view(player).echoes()[0],0,"Successful binding spends precisely one echo");
            reject(test,()->Lich.manage(player,"seal","",0));
            reject(test,()->Lich.manage(player,"start","ossuary",0));
            reject(test,()->Lich.manage(player,"path","tombwright",0));
            reject(test,()->Lich.manage(player,"start","relay",0));
            Lich.clear(player);
            test.assertValueEqual(view(player).inscriptions(),1,"Completed inscriptions persist");
            test.succeed();
        }finally{Lich.reset(player);}
    }

    @GameTest(template="lycanthrope_trail_test")
    public static void echoesAndPreparedReturn(GameTestHelper test){
        FakePlayer player=player(test);
        Lich.manage(player,"choose","",0);
        anchor(test,player);
        var sheep=test.spawn(EntityType.SHEEP,3,1,5);
        try{
            Lich.fallen(player,sheep);
            test.assertValueEqual(view(player).looseEchoes(),1,"An animal leaves a Still echo");
            place(test,player,3.5,5.5,false,0);
            player.tickCount=5;
            Lich.tick(player);
            test.assertValueEqual(view(player).echoes()[1],0,"Passing a loose echo does not recover it");
            player.setShiftKeyDown(true);
            Lich.tick(player);
            test.assertValueEqual(view(player).echoes()[1],1,"Crouching binds a Still echo");
            test.assertValueEqual(view(player).ink(),1,"Recovered echo supplies ink");

            Lich.clear(player);
            var saved=LichState.load(player);
            saved.echoes[2]=1;
            saved.save(player);
            Lich.manage(player,"reserve","",0);
            test.assertValueEqual(view(player).reserve(),1,"Sealed return costs one of each echo");
            for(int count:view(player).echoes())test.assertValueEqual(count,0,"Return cost consumed");
            Lich.death(player);
            test.assertValueEqual(view(player).reserve(),0,"Death commits exactly one charge");
            FakePlayer respawned=new FakePlayer(test.getLevel(),new GameProfile(UUID.randomUUID(),"OssuaryReturn")){
                @Override
                public void teleportTo(net.minecraft.server.level.ServerLevel level,double x,double y,double z,float yaw,float pitch){
                    // NeoForge's fake connection discards teleports. Record the arrival the server selected.
                    moveTo(x,y,z,yaw,pitch);
                }
            };
            try{
                Progress.load(player).save(respawned);
                Lich.copy(player,respawned);
                Lich.respawn(respawned);
                test.assertValueEqual(view(respawned).returns(),1,"Reformation survives a player clone");
                test.assertTrue(view(respawned).fieldState().contains("fractured"),"Reformation fractures the tether temporarily");
                test.assertTrue(view(respawned).vessel().nearby(),"Reformation arrives near the intact phylactery");
                Lich.respawn(respawned);
                test.assertValueEqual(view(respawned).returns(),1,"Reformation cannot replay");
            }finally{Lich.reset(respawned);}
            test.succeed();
        }finally{sheep.discard();Lich.reset(player);}
    }

    @GameTest(template="lycanthrope_trail_test")
    public static void catalogueAudioAndSurety(GameTestHelper test){
        var catalogue=LichDesign.CATALOGUE;
        test.assertValueEqual(catalogue.skills().stream().filter(art->art.path().isEmpty()).count(),5L,"Five core arts");
        test.assertValueEqual(catalogue.paths().size(),5,"Five Ascendancies");
        for(var path:catalogue.paths()){
            test.assertValueEqual(path.skills().size(),3,"Three arts per Ascendancy");
            for(String id:path.skills())test.assertValueEqual(LichDesign.skill(id).path(),path.id(),"Art belongs to its path");
        }
        for(var art:catalogue.skills()){
            test.assertValueEqual(art.modulations().size(),3,"Three modulations per art");
            test.assertValueEqual(art.tertiaries().size(),6,"Six tertiary families per art");
        }
        for(var sound:List.of(LichSounds.BIND,LichSounds.BONE,LichSounds.ECHO,LichSounds.INK,LichSounds.RETURN,LichSounds.SEAL))
            test.assertValueEqual(BuiltInRegistries.SOUND_EVENT.get(sound.getLocation()),sound,"Lich sound registration");
        FakePlayer player=player(test);
        Lich.manage(player,"choose","",0);
        anchor(test,player);
        var zombie=test.spawn(EntityType.ZOMBIE,4,1,7);
        try{
            var progress=Progress.load(player);
            progress.unlocked.add("lich_exchange");
            progress.save(player);
            test.assertTrue(Lich.cast(player,"lich_exchange").contains("Surety open"),"Grave Exchange cast");
            test.assertTrue(Lich.incoming(player,zombie,8)<8,"Surety takes damage into debt");
            test.assertTrue(view(player).fieldState().contains("Debt"),"Debt is visible");
            Lich.clear(player);
            test.assertTrue(LichState.load(player).debt>0,"Debt survives logout");
            player.tickCount=20;
            Lich.tick(player);
            test.assertValueEqual(LichState.load(player).debt,0f,"Returning near the vessel settles the debt");
            test.succeed();
        }finally{zombie.discard();Lich.reset(player);}
    }

    private static FakePlayer player(GameTestHelper test){
        return new FakePlayer(test.getLevel(),new GameProfile(UUID.randomUUID(),"OssuaryTest"));
    }

    private static void anchor(GameTestHelper test,FakePlayer player){
        test.setBlock(new BlockPos(3,1,8),Blocks.CHISELED_DEEPSLATE);
        test.setBlock(new BlockPos(3,2,8),Blocks.SOUL_LANTERN);
        place(test,player,3.5,4.5,false,0);
        player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES,
                test.absoluteVec(new Vec3(3.5,2.26,8.5)));
        Lich.manage(player,"anchor","",0);
    }

    private static void place(GameTestHelper test,FakePlayer player,double x,double z,boolean sneak,float pitch){
        Vec3 point=test.absoluteVec(new Vec3(x,1,z));
        player.moveTo(point.x,point.y,point.z,0,pitch);
        player.setOnGround(true);
        player.setShiftKeyDown(sneak);
    }

    private static Lich.View view(FakePlayer player){return Lich.view(player,Progress.load(player));}
    private static void solve(FakePlayer player){
        for(int gear:new int[]{2,0,1}){
            var circuit=view(player).circuit();
            int turns=Math.floorMod(circuit.target()[gear]-circuit.rings()[gear],8);
            for(int i=0;i<turns;i++)Lich.manage(player,"turn","cw",gear);
        }
    }
    private static void reject(GameTestHelper test,Runnable action){
        boolean rejected=false;
        try{action.run();}catch(IllegalArgumentException expected){rejected=true;}
        test.assertTrue(rejected,"Server must reject an invalid inscription");
    }
    private LichGameTests(){}
}
