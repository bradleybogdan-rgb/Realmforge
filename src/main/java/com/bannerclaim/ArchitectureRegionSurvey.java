package com.bannerclaim;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.Commands;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.Set;
import java.util.UUID;

/** Read-only, double-sampled terrain exchange. No setBlock, chunk tickets, or world mutation. */
@EventBusSubscriber(modid=BannerClaim.MODID)
public final class ArchitectureRegionSurvey {
    private static final String DIM="bannerclaim:architecture_terrain_lab";
    private static final int BUDGET=64, DEPTH=12, PAD=24;
    private static final Set<String> TOP=Set.of("minecraft:grass_block","minecraft:dirt","minecraft:coarse_dirt","minecraft:stone","minecraft:sand","minecraft:red_sand","minecraft:gravel","minecraft:sandstone","minecraft:red_sandstone","minecraft:podzol","minecraft:terracotta");
    private static final Set<String> SUB=Set.of("minecraft:grass_block","minecraft:dirt","minecraft:coarse_dirt","minecraft:stone","minecraft:sand","minecraft:red_sand","minecraft:gravel","minecraft:sandstone","minecraft:red_sandstone","minecraft:podzol","minecraft:terracotta","minecraft:deepslate","minecraft:granite","minecraft:diorite","minecraft:andesite","minecraft:tuff","minecraft:clay","minecraft:calcite");
    private static Job active;
    private static boolean enabled(){return Boolean.getBoolean("realmforge.architectureLab");}
    private static boolean lab(ServerLevel level){return DIM.equals(level.dimension().location().toString());}
    @SubscribeEvent public static void commands(RegisterCommandsEvent e){
        e.getDispatcher().register(Commands.literal("realmforgeregionlab").requires(s->enabled()&&s.hasPermission(4))
            .then(Commands.literal("sample").then(Commands.argument("id",StringArgumentType.word())
                .then(Commands.argument("x",IntegerArgumentType.integer(-29000000,29000000))
                    .then(Commands.argument("z",IntegerArgumentType.integer(-29000000,29000000))
                        .executes(c->start(c.getSource(),StringArgumentType.getString(c,"id"),IntegerArgumentType.getInteger(c,"x"),IntegerArgumentType.getInteger(c,"z")))))))
            .then(Commands.literal("status").executes(c->{c.getSource().sendSuccess(()->Component.literal(active==null?"Terrain lab idle":active.progress()),false);return 1;}))
            .then(Commands.literal("cancel").executes(c->{active=null;c.getSource().sendSuccess(()->Component.literal("Survey discarded"),false);return 1;})));
    }
    private static int start(CommandSourceStack src,String id,int x,int z){
        try {
            if(!enabled()||!lab(src.getLevel())||active!=null)throw new IllegalStateException("Wrong dimension, disabled or busy");
            if(!id.matches("[a-z0-9_-]{1,160}"))throw new IllegalArgumentException("Bad fixture id");
            Path dir=src.getServer().getWorldPath(LevelResource.ROOT).resolve("realmforge-architecture-lab");
            if(Files.isSymbolicLink(dir))throw new IllegalStateException("Symlink directory refused");
            var p=ArchitectureLabPlan.read(dir.resolve(id+".rfhold"));
            if(((long)p.w+2*PAD)*((long)p.d+2*PAD)>160000)throw new IllegalArgumentException("Survey footprint too large");
            Job j=new Job(src,id,p,x,z,dir);j.guard();active=j;
            src.sendSuccess(()->Component.literal("Started read-only extended terrain survey; 24-block halo, two passes, no chunk loading or edits."),false);return 1;
        } catch(Exception e){src.sendFailure(Component.literal("Survey refused: "+e.getMessage()));return 0;}
    }
    private record Column(int y,String status,String top,String biome,String signature){}
    private static final class Job {
        final CommandSourceStack src;final ServerLevel level;final String id;final ArchitectureLabPlan p;final int wx,wz,x0,z0,sw,sd;final Path dir;final long start;final Column[] columns;
        int cursor,pass;
        Job(CommandSourceStack src,String id,ArchitectureLabPlan p,int x,int z,Path dir){this.src=src;level=src.getLevel();this.id=id;this.p=p;wx=x;wz=z;x0=x-p.ax-PAD;z0=z-p.az-PAD;sw=p.w+2*PAD;sd=p.d+2*PAD;this.dir=dir;start=level.getGameTime();columns=new Column[sw*sd];}
        String progress(){return id+" pass "+(pass+1)+"/2: "+cursor+"/"+columns.length;}
        void guard(){
            if(!enabled()||!lab(level)||ClaimEvents.architectureLabHasClaims(level))throw new IllegalStateException("Disabled, wrong dimension or claims present");
            if(!level.getWorldBorder().isWithinBounds(new BlockPos(x0,level.getMinBuildHeight(),z0))||!level.getWorldBorder().isWithinBounds(new BlockPos(x0+sw-1,level.getMinBuildHeight(),z0+sd-1)))throw new IllegalStateException("Outside border");
            for(int x=x0>>4;x<=(x0+sw-1)>>4;x++)for(int z=z0>>4;z<=(z0+sd-1)>>4;z++)if(level.getChunkSource().getChunkNow(x,z)==null)throw new IllegalStateException("Unloaded chunk "+x+","+z);
        }
        Column sample(int i){
            int x=x0+i/sd,z=z0+i%sd,y=level.getHeight(Heightmap.Types.WORLD_SURFACE,x,z)-1;
            if(y<level.getMinBuildHeight()+DEPTH-1||y>=level.getMaxBuildHeight())return new Column(y,"DEPTH","minecraft:air","unknown","");
            String biome=level.getBiome(new BlockPos(x,y,z)).unwrapKey().map(k->k.location().toString()).orElse("unknown");
            String top="",status="OK";StringBuilder fingerprint=new StringBuilder();
            for(int dy=0;dy<DEPTH;dy++){
                BlockPos q=new BlockPos(x,y-dy,z);var s=level.getBlockState(q);String name=BuiltInRegistries.BLOCK.getKey(s.getBlock()).toString();
                if(dy==0)top=name;
                fingerprint.append(s.toString()).append(';');
                if(!s.getFluidState().isEmpty())status="FLUID";
                else if(s.hasBlockEntity()||level.getBlockEntity(q)!=null)status="BLOCK_ENTITY";
                else if(status.equals("OK")&&!(dy==0?TOP:SUB).contains(name))status="NON_WHITELIST";
            }
            return new Column(y,status,top,biome,fingerprint.toString());
        }
        void step()throws Exception{
            guard();for(int n=0;n<BUDGET&&cursor<columns.length;n++,cursor++){
                Column c=sample(cursor);if(pass==0)columns[cursor]=c;else if(!c.equals(columns[cursor]))throw new IllegalStateException("Terrain changed between survey passes at column "+cursor);
            }
            if(cursor!=columns.length)return;
            if(pass==0){pass=1;cursor=0;return;}
            StringBuilder b=new StringBuilder("RFT2,").append(id).append(',').append(p.packSha).append(',').append(DIM).append(',').append(wx).append(',').append(wz).append(',').append(p.w).append(',').append(p.d).append(',').append(p.ax).append(',').append(p.az).append(',').append(level.getMinBuildHeight()).append(',').append(level.getMaxBuildHeight()).append(',').append(start).append(',').append(level.getGameTime()).append(',').append(PAD).append('\n').append("x,z,surface_y,status,top_block,biome\n");
            int unsafe=0;for(int i=0;i<columns.length;i++){Column c=columns[i];if(!c.status.equals("OK"))unsafe++;b.append(x0+i/sd).append(',').append(z0+i%sd).append(',').append(c.y).append(',').append(c.status).append(',').append(c.top).append(',').append(c.biome).append('\n');}
            if(Files.isSymbolicLink(dir))throw new IllegalStateException("Symlink directory refused");
            Path dest=dir.resolve("region-"+UUID.randomUUID()+".csv");Files.writeString(dest,b,StandardCharsets.US_ASCII,StandardOpenOption.CREATE_NEW,StandardOpenOption.WRITE);
            active=null;String report="REGION_SURVEY_COMPLETE "+dest.getFileName()+"; flagged columns="+unsafe+"; read-only, not placement authorization";
            BannerClaim.LOGGER.info(report);src.sendSuccess(()->Component.literal(report),false);
        }
    }
    @SubscribeEvent public static void tick(ServerTickEvent.Post e){Job j=active;if(j!=null)try{j.step();}catch(Exception ex){active=null;j.src.sendFailure(Component.literal("Survey aborted: "+ex.getMessage()));}}
    @SubscribeEvent public static void stopped(ServerStoppedEvent e){active=null;}
}
