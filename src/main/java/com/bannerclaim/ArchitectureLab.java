package com.bannerclaim;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import java.nio.file.*;
import java.util.*;

/** Explicitly opt-in void-world experiment; never invoked by NPC or player construction. */
@EventBusSubscriber(modid=BannerClaim.MODID)
public final class ArchitectureLab {
    private static final String DIM="bannerclaim:architecture_lab";
    private static final int SCAN_BUDGET=8192, WRITE_BUDGET=256;
    private static Job active;
    private ArchitectureLab(){}
    private static boolean enabled(){return Boolean.getBoolean("realmforge.architectureLab");}
    private static boolean lab(ServerLevel l){return l.dimension().location().toString().equals(DIM);}
    @SubscribeEvent public static void commands(RegisterCommandsEvent event){
        event.getDispatcher().register(Commands.literal("realmforgeholdlab")
            .requires(s->s.hasPermission(4)&&enabled())
            .then(action("scan",false)).then(action("place",true))
            .then(Commands.literal("status").executes(c->{c.getSource().sendSuccess(()->Component.literal(active==null?"Lab idle":active.status()),false);return 1;}))
            .then(Commands.literal("cancel").executes(c->{if(active!=null)finish("Cancelled; partial blocks may remain in disposable lab.");return 1;})));
    }
    private static LiteralArgumentBuilder<CommandSourceStack> action(String name,boolean write){
        return Commands.literal(name).then(Commands.argument("id",StringArgumentType.word())
            .then(Commands.argument("x",IntegerArgumentType.integer(-29000000,29000000))
            .then(Commands.argument("y",IntegerArgumentType.integer(-64,319))
            .then(Commands.argument("z",IntegerArgumentType.integer(-29000000,29000000))
            .executes(c->start(c.getSource(),StringArgumentType.getString(c,"id"),
              new BlockPos(IntegerArgumentType.getInteger(c,"x"),IntegerArgumentType.getInteger(c,"y"),IntegerArgumentType.getInteger(c,"z")),write))))));
    }
    private static int start(CommandSourceStack src,String id,BlockPos anchor,boolean write){
        try{
            if(!enabled()||!lab(src.getLevel()))throw new IllegalArgumentException("Lab dimension and explicit JVM opt-in required");
            if(active!=null)throw new IllegalArgumentException("A lab job is already running");
            if(!id.matches("[a-z0-9_-]{1,160}"))throw new IllegalArgumentException("Invalid fixture ID");
            Path dir=src.getServer().getWorldPath(LevelResource.ROOT).resolve("realmforge-architecture-lab");
            if(Files.isSymbolicLink(dir))throw new IllegalArgumentException("Symlink fixture directory refused");
            ArchitectureLabPlan p=ArchitectureLabPlan.read(dir.resolve(id+".rfhold"));
            BlockState[] palette=new BlockState[p.palette.size()];
            for(int i=0;i<palette.length;i++)palette[i]=resolve(p.palette.get(i));
            if(!palette[0].isAir())throw new IllegalArgumentException("Invalid air mapping");
            for(int i=1;i<palette.length;i++)if(palette[i].isAir())throw new IllegalArgumentException("Unexpected air");
            for(int i=0;i<p.cells.length;i++)if(palette[p.cells[i]].hasBlockEntity()!=p.entities.containsKey(i))throw new IllegalArgumentException("Block-entity palette mismatch at "+i);
            Job j=new Job(src,id,anchor,p,palette,write);j.guard();active=j;
            src.sendSuccess(()->Component.literal("Started "+(write?"fresh scan then test placement":"read-only scan")+": "+id+"; "+p.occupied+" blocks; SHA "+p.packSha),false);
            return 1;
        }catch(Exception e){src.sendFailure(Component.literal("Lab refused: "+e.getMessage()));return 0;}
    }
    private static BlockState resolve(String text){
        String[] parts=text.split("\\[",2);
        Block block=BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(parts[0])).orElseThrow(()->new IllegalArgumentException("Missing block "+parts[0]));
        BlockState state=block.defaultBlockState();
        if(parts.length==2){
            Set<String> seen=new HashSet<>();
            for(String item:parts[1].substring(0,parts[1].length()-1).split(",")){
                String[] kv=item.split("=",-1);
                if(kv.length!=2||!seen.add(kv[0]))throw new IllegalArgumentException("Invalid property "+item);
                Property<?> p=block.getStateDefinition().getProperty(kv[0]);
                if(p==null)throw new IllegalArgumentException("Unknown property "+text);
                state=set(state,p,kv[1]);
            }
        }
        return state;
    }
    private static <T extends Comparable<T>> BlockState set(BlockState state,Property<T> p,String text){
        return state.setValue(p,p.getValue(text).orElseThrow(()->new IllegalArgumentException("Unknown value "+p.getName()+"="+text)));
    }
    private static final class Job {
        final CommandSourceStack src; final ServerLevel level; final String id;final BlockPos anchor,lo,hi;final ArchitectureLabPlan plan;final BlockState[] palette;final boolean write;
        int phase,cursor,written;
        Job(CommandSourceStack s,String id,BlockPos a,ArchitectureLabPlan p,BlockState[] states,boolean write){
            src=s;level=s.getLevel();this.id=id;anchor=a;plan=p;palette=states;this.write=write;
            lo=a.offset(-p.ax,-p.ay,-p.az);hi=lo.offset(p.w-1,p.h-1,p.d-1);
        }
        String status(){return id+" "+List.of("SCAN","PLACE","VERIFY").get(phase)+" "+cursor+"/"+plan.cells.length+"; writes="+written;}
        BlockPos pos(int i){return anchor.offset(plan.x(i),plan.y(i),plan.z(i));}
        void guard(){
            if(!enabled()||!lab(level)||ClaimEvents.architectureLabHasClaims(level))throw new IllegalStateException("Lab disabled or has claims");
            if(lo.getY()<level.getMinBuildHeight()||hi.getY()>=level.getMaxBuildHeight()||!level.getWorldBorder().isWithinBounds(lo)||!level.getWorldBorder().isWithinBounds(hi))throw new IllegalStateException("Outside build bounds");
            for(int x=lo.getX()>>4;x<=hi.getX()>>4;x++)for(int z=lo.getZ()>>4;z<=hi.getZ()>>4;z++)if(!level.hasChunk(x,z))throw new IllegalStateException("Unloaded chunk "+x+","+z+"; lab never force-loads");
            if(!level.getEntities((Entity)null,new AABB(lo.getX(),lo.getY(),lo.getZ(),hi.getX()+1,hi.getY()+1,hi.getZ()+1)).isEmpty())throw new IllegalStateException("Entity inside fixture volume");
        }
        void empty(BlockPos p){if(!level.getBlockState(p).isAir()||level.getBlockEntity(p)!=null)throw new IllegalStateException("Nonempty cell "+p);}
        void step(){
            guard();
            int remaining=phase==1?WRITE_BUDGET:SCAN_BUDGET;
            int scanned=0;
            while(cursor<plan.cells.length&&remaining>0&&scanned++<SCAN_BUDGET){
                int i=cursor++;BlockPos p=pos(i);int code=plan.cells[i];
                if(phase==0){empty(p);remaining--;}
                else if(phase==1){
                    // Recheck every cell before touching it. Never clear an existing block.
                    empty(p);
                    if(code!=0){if(!level.setBlock(p,palette[code],Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE))throw new IllegalStateException("setBlock failed "+p);written++;remaining--;}
                }else{
                    BlockState actual=level.getBlockState(p);
                    if(code==0?!actual.isAir():!actual.equals(palette[code]))throw new IllegalStateException("Readback state mismatch "+p);
                    var entity=level.getBlockEntity(p);String want=plan.entities.get(i);
                    if(want==null?entity!=null:entity==null||!want.equals(BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(entity.getType()).toString()))throw new IllegalStateException("Readback entity mismatch "+p);
                    remaining--;
                }
            }
            if(cursor==plan.cells.length){
                if(phase==0&&!write){finish("READ_ONLY_PASS; no blocks written. Placement always performs its own fresh scan.");return;}
                if(phase==2){finish("TEST_PLACE_PASS; immediate readback verified "+written+" writes and "+plan.entities.size()+" block entities. No claim registered.");return;}
                phase++;cursor=0;
            }
        }
    }
    private static void finish(String message){Job j=active;active=null;if(j!=null){String report=message+" ["+j.status()+"]";BannerClaim.LOGGER.info(report);j.src.sendSuccess(()->Component.literal(report),false);}}
    @SubscribeEvent public static void tick(ServerTickEvent.Post event){
        Job j=active;if(j==null)return;
        try{j.step();}catch(Exception e){finish("ABORT: "+e.getMessage()+"; any partial build remains in disposable lab. No automatic rollback.");}
    }
    @SubscribeEvent public static void stopped(ServerStoppedEvent event){active=null;}
}
