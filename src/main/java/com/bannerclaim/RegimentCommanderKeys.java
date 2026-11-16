package com.bannerclaim;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import org.lwjgl.glfw.GLFW;

/**
 * Two independent, rebindable controls that intentionally both default to Tab.
 * The double-tap gesture toggles Commander. Holding Tab browses the roster
 * only while Commander is active. Unlike KeyMapping.isDown(), polling the
 * current mapped physical input supports overlapping default bindings.
 */
@EventBusSubscriber(modid=BannerClaim.MODID,value=Dist.CLIENT)
public final class RegimentCommanderKeys {
    private static final String CATEGORY="key.categories.bannerclaim";
    private static KeyMapping toggle,browse;

    private RegimentCommanderKeys(){}

    @SubscribeEvent public static void register(RegisterKeyMappingsEvent event){
        toggle=new KeyMapping("key.bannerclaim.commander_toggle",
            KeyConflictContext.IN_GAME,InputConstants.Type.MOUSE,GLFW.GLFW_MOUSE_BUTTON_MIDDLE,CATEGORY);
        browse=new KeyMapping("key.bannerclaim.commander_browse",
            KeyConflictContext.IN_GAME,InputConstants.Type.KEYSYM,GLFW.GLFW_KEY_TAB,CATEGORY);
        event.register(toggle);
        event.register(browse);
    }

    private static boolean down(KeyMapping mapping,long window){
        if(mapping==null || window==0L || mapping.isUnbound())return false;
        InputConstants.Key input=mapping.getKey();
        int code=input.getValue();
        if(input.getType()==InputConstants.Type.KEYSYM)
            return code>=GLFW.GLFW_KEY_SPACE && code<=GLFW.GLFW_KEY_LAST
                && GLFW.glfwGetKey(window,code)==GLFW.GLFW_PRESS;
        if(input.getType()==InputConstants.Type.MOUSE)
            return code>=0&&code<=GLFW.GLFW_MOUSE_BUTTON_LAST
                && GLFW.glfwGetMouseButton(window,code)==GLFW.GLFW_PRESS;
        // Minecraft's registered key mapping handles platform-specific
        // scancode input even when it isn't a GLFW key symbol.
        return mapping.isDown();
    }

    static boolean toggleDown(long window){return down(toggle,window);}
    static boolean browseDown(long window) {
        return down(browse, window) | (GLFW.glfwGetKey(window, GLFW.GLFW_KEY_TAB) == GLFW.GLFW_PRESS);
    }
    static String toggleName(){
        return toggle==null?"Tab":toggle.getTranslatedKeyMessage().getString();
    }
    static String browseName(){
        return browse==null?"Tab":browse.getTranslatedKeyMessage().getString();
    }

    /** Expose normal Tab player list whenever commander mode isn't using it.
     * No changes to the player's existing vanilla key binding are made. */
    @EventBusSubscriber(modid=BannerClaim.MODID,value=Dist.CLIENT)
    public static final class PlayerListCompatibility {
        private PlayerListCompatibility(){}
        @SubscribeEvent public static void beforeHudLayer(RenderGuiLayerEvent.Pre event){
            Minecraft mc=Minecraft.getInstance();
            if(mc.player==null||mc.screen!=null
                ||!VanillaGuiLayers.TAB_LIST.equals(event.getName()))return;
            var playerListKey=mc.options.keyPlayerList.getKey();
            boolean toggleShares=toggle!=null&&toggle.getKey().equals(playerListKey);
            boolean browseShares=browse!=null&&browse.getKey().equals(playerListKey);
            // A rapid first Tab tap must not flash the vanilla player list.
            // While Commander is off, a sustained hold still shows it normally.
            if(RegimentLabClient.enabled()
                ? (toggleShares||browseShares)
                : (toggleShares&&RegimentLabClient.commandTapPending()))
                event.setCanceled(true);
        }
    }
}
