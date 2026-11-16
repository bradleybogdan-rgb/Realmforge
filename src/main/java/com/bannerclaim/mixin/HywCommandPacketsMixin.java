package com.bannerclaim.mixin;

import java.util.Set;
import net.minecraft.network.protocol.PacketFlow;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets="ydmsama.hundred_years_war.main.network.ServerPacketHandler$PacketRegistration",remap=false)
abstract class HywCommandPacketsMixin {
    @Unique private static final Set<String> realmforge$COMMAND_PACKETS=Set.of(
        "FreecamTogglePacket","FreecamPositionPacket","SelectionPacket","ClearSelectionPacket",
        "CommandPacket","MoveCommandPacket","MoveAttackCommandPacket","TargetUpdatePacket","PatrolPointPacket",
        "FollowTargetPacket","ClearFollowTargetPacket","DraggedFormationPacket","CombinedFormationUpdatePacket",
        "FormationFacingUpdatePacket","FormationGroupUpdatePacket","FormationSelectionUpdatePacket","FormationSpacingUpdatePacket",
        "AttackStrategyUpdatePacket","EntityAttackStrategyUpdatePacket","EntityFollowTogglePacket",
        "CommandStaffAddEntityPacket","CommandStaffMovePacket","CommandStaffFollowPacket","CommandStaffAttackPacket",
        "BombardPositionPacket","SiegeModeTogglePacket","HorseModeTogglePacket","DismountSelectedPacket");

    @Inject(method="handle",at=@At("HEAD"),cancellable=true)
    private void realmforge$rejectHywOrders(Object packet,IPayloadContext context,CallbackInfo info){
        if(context.flow()==PacketFlow.SERVERBOUND&&realmforge$COMMAND_PACKETS.contains(packet.getClass().getSimpleName()))
            info.cancel();
    }
}
