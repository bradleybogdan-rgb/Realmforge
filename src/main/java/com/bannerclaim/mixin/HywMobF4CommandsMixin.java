package com.bannerclaim.mixin;

import com.bannerclaim.MobF4Client;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Dispatch HYW F4 orders to actual vanilla mob soldiers through Realmforge' vetted networking. */
@Pseudo
@Mixin(targets="ydmsama.hundred_years_war.client.network.ClientPacketHandler",remap=false)
public abstract class HywMobF4CommandsMixin {
    private static final BlockPos NO_POSITION=BlockPos.ZERO;
    @Inject(method="sendCommandPacket(Ljava/lang/String;Z)V",at=@At("HEAD"),require=0,remap=false)
    private static void bannerclaim$command(String verb,boolean queue,CallbackInfo ci){
        String value=verb.toLowerCase(java.util.Locale.ROOT);
        if(value.equals("hold")||value.equals("cancel"))MobF4Client.send(value,NO_POSITION,-1,queue);
    }
    // HYW sometimes sends a separate initial formation move rather than a
    // regular move packet; mob-only selections must receive that path too.
    @Inject(method="sendInitialFormationMovePacket(Lnet/minecraft/world/phys/BlockHitResult;)V",at=@At("HEAD"),require=0,remap=false)
    private static void bannerclaim$initialMove(BlockHitResult hit,CallbackInfo ci){
        if(hit!=null)MobF4Client.send("move",hit.getBlockPos(),-1,false);
    }
    @Inject(method="sendMoveCommandPacket(Lnet/minecraft/world/phys/HitResult;Z)V",at=@At("HEAD"),require=0,remap=false)
    private static void bannerclaim$move(HitResult hit,boolean queue,CallbackInfo ci){
        if(hit instanceof BlockHitResult block)MobF4Client.send("move",block.getBlockPos(),-1,queue);
    }
    @Inject(method="sendMoveAttackCommandPacket(Lnet/minecraft/world/phys/HitResult;Z)V",at=@At("HEAD"),require=0,remap=false)
    private static void bannerclaim$attackMove(HitResult hit,boolean queue,CallbackInfo ci){
        if(hit instanceof BlockHitResult block)MobF4Client.send("attack_move",block.getBlockPos(),-1,queue);
    }
    @Inject(method="sendTargetUpdatePacket(Lnet/minecraft/world/phys/HitResult;Z)V",at=@At("HEAD"),require=0,remap=false)
    private static void bannerclaim$target(HitResult hit,boolean queue,CallbackInfo ci){
        if(hit instanceof EntityHitResult entity)MobF4Client.send("attack",entity.getEntity().blockPosition(),entity.getEntity().getId(),queue);
    }
    @Inject(method="sendFollowTargetPacket(Lnet/minecraft/world/phys/EntityHitResult;Z)V",at=@At("HEAD"),require=0,remap=false)
    private static void bannerclaim$follow(EntityHitResult hit,boolean queue,CallbackInfo ci){
        MobF4Client.send("follow",hit.getEntity().blockPosition(),hit.getEntity().getId(),queue);
    }
    @Inject(method="sendFormationSelectionUpdate(Ljava/lang/String;Ljava/lang/String;)V",at=@At("HEAD"),require=0,remap=false)
    private static void bannerclaim$formation(String shape,String detail,CallbackInfo ci){
        // HYW uses the first argument for formation type; the second is its grouping preference.
        java.util.Set<String> supported=java.util.Set.of("none","tight","loose","line","line_loose","circle","wedge","dragged");
        String value=supported.contains(shape)?shape:(supported.contains(detail)?detail:null);
        if(value!=null)MobF4Client.formation(value);
    }
    @Inject(method="sendFormationSpacingUpdate(I)V",at=@At("HEAD"),require=0,remap=false)
    private static void bannerclaim$spacing(int blocks,CallbackInfo ci){MobF4Client.spacing(blocks);}
    @Inject(method="sendFormationFacingUpdatePacket(FZ)V",at=@At("HEAD"),require=0,remap=false)
    private static void bannerclaim$facing(float yaw,boolean queue,CallbackInfo ci){MobF4Client.facing(yaw);}
    @Inject(method="sendFormationFacingUpdatePacket(Lnet/minecraft/world/phys/Vec3;Z)V",at=@At("HEAD"),require=0,remap=false)
    private static void bannerclaim$facingDirection(net.minecraft.world.phys.Vec3 direction,boolean queue,CallbackInfo ci){
        MobF4Client.faceToward(direction);
    }
    @Inject(method="sendDraggedFormationPacket(Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/BlockPos;IZF)V",at=@At("HEAD"),require=0,remap=false)
    private static void bannerclaim$drag(BlockPos start,BlockPos end,int width,boolean combined,float yaw,CallbackInfo ci){
        MobF4Client.drag(start,end,false,yaw);
    }
    @Inject(method="sendPatrolPointPacket(Lnet/minecraft/world/phys/BlockHitResult;Z)V",at=@At("HEAD"),require=0,remap=false)
    private static void bannerclaim$patrol(BlockHitResult hit,boolean queue,CallbackInfo ci){
        MobF4Client.send("patrol",hit.getBlockPos(),-1,queue);
    }
}
