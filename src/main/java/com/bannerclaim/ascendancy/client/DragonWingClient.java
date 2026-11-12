package com.bannerclaim.ascendancy.client;

import com.bannerclaim.ascendancy.ability.DragonWingPhysics;
import com.bannerclaim.ascendancy.ability.WallLatchRuntime;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Local movement prediction: uses identical shared rules to the server to
 * avoid apparent rubber-band gliding. The server retains authoritative safety.
 */
final class DragonWingClient {
    private static int openTicks,safeTicks;
    private static boolean active,gripping,registered;
    private static double speed;
    private DragonWingClient() {}
    static void register(){
        if(!registered){registered=true;NeoForge.EVENT_BUS.register(DragonWingClient.class);}
    }
    static void tick(Minecraft mc){
        var player=mc.player;
        var p=ClientProgress.snapshot();
        if(player==null || p==null || !"dragonborn".equals(p.primary())
                || mc.screen!=null || player.isSpectator() || !player.isAlive()
                || player.onGround() || player.isPassenger() || player.isInWaterOrBubble()
                || player.isInLava() || player.isFallFlying() || player.getAbilities().flying){
            reset();return;
        }
        Vec3 velocity=player.getDeltaMovement();
        boolean grip=ClientProgress.owns("db_talons")&&player.isShiftKeyDown()
                && WallLatchRuntime.nextToWall(player)&&velocity.y<0;
        boolean membranes=ClientProgress.owns("db_wings");
        boolean mastery=ClientProgress.owns("db_glide");
        boolean automatic=membranes && mastery && velocity.horizontalDistanceSqr()>0.035
                && (active&&!gripping || player.fallDistance>1.0f);
        boolean deploy=membranes && (player.isShiftKeyDown()||automatic);
        boolean glide=deploy&&mastery;
        if((!deploy&&!grip) || velocity.y>=-0.015){reset();return;}
        if(!active || gripping!=grip){openTicks=0;safeTicks=0;}
        active=true;gripping=grip;
        openTicks=Math.min(40,openTicks+1);
        Vec3 look=player.getLookAngle();
        DragonWingPhysics.Result result=DragonWingPhysics.advanceDeployed(deploy,glide,grip,
            openTicks,velocity.x,velocity.y,velocity.z,look.x,look.y,look.z);
        if(result.mode()==DragonWingPhysics.Mode.FOLDED){reset();return;}
        Vec3 next=new Vec3(result.motion().x(),result.motion().y(),result.motion().z());
        player.setDeltaMovement(next);
        safeTicks=result.stabilized()?Math.min(30,safeTicks+1):0;
        if(safeTicks>=6)player.fallDistance=0;
        speed=next.horizontalDistance();
    }
    private static void reset(){active=false;gripping=false;openTicks=0;safeTicks=0;speed=0;}
    @SubscribeEvent public static void render(RenderGuiEvent.Post event){
        Minecraft mc=Minecraft.getInstance();
        if(!active||mc.player==null||mc.options.hideGui)return;
        var g=event.getGuiGraphics();
        int width=116,cx=g.guiWidth()/2,y=g.guiHeight()-104,x=cx-width/2;
        g.fill(x-7,y-18,x+width+7,y+21,0xB8161119);
        g.renderOutline(x-7,y-18,width+14,39,0xFF907452);
        String title=gripping?"STONEGRIP":openTicks<8?"WINGS UNFURLING":
            speed>.50?"FAST GLIDE":"WING GLIDE";
        g.drawCenteredString(mc.font,title,cx,y-13,0xFFE3C593);
        g.fill(x,y,x+width,y+6,0xFF3B322E);
        double fraction=gripping?.25:Math.min(1.0,speed/DragonWingPhysics.MAX_HORIZONTAL);
        g.fill(x,y,x+(int)(width*fraction),y+6,0xFFB59C66);
        g.renderOutline(x,y,width,6,0xFF8F7850);
        String status=gripping?"TALONS ENGAGED":openTicks<8?"DEPLOYING":"MOMENTUM / ALTITUDE";
        g.drawCenteredString(mc.font,status,cx,y+11,0xFFE6D0A7);
    }
}
