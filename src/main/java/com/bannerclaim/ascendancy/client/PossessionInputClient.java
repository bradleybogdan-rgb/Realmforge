package com.bannerclaim.ascendancy.client;

import com.bannerclaim.ascendancy.network.PossessionInputPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Mob;
import net.neoforged.neoforge.network.PacketDistributor;

/** When the camera is following a dominated mob, WASD sends a bounded
 * steering direction. Vanilla still owns the player's real movement/input.
 */
final class PossessionInputClient {
    static void tick(Minecraft mc) {
        if(mc.player==null || mc.screen!=null || !(mc.getCameraEntity() instanceof Mob) ||
                mc.getCameraEntity()==mc.player || !ClientProgress.owns("body_possession") ||
                mc.player.tickCount%3!=0)return;
        byte forward=(byte)((mc.options.keyUp.isDown()?1:0)-(mc.options.keyDown.isDown()?1:0));
        byte strafe=(byte)((mc.options.keyRight.isDown()?1:0)-(mc.options.keyLeft.isDown()?1:0));
        if(forward==0 && strafe==0)return;
        PacketDistributor.sendToServer(new PossessionInputPayload(mc.player.getYRot(),forward,strafe));
    }
    private PossessionInputClient() { }
}
