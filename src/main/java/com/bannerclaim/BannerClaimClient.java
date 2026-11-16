package com.bannerclaim;

import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

// This class will not load on dedicated servers. Accessing client side code from here is safe.
@Mod(value = BannerClaim.MODID, dist = Dist.CLIENT)
// You can use EventBusSubscriber to automatically register all static methods in the class annotated with @SubscribeEvent
@EventBusSubscriber(modid = BannerClaim.MODID, value = Dist.CLIENT)
public class BannerClaimClient {
    public BannerClaimClient(ModContainer container) {
        // Allows NeoForge to create a config screen for this mod's configs.
        // The config screen is accessed by going to the Mods screen > clicking on your mod > clicking on config.
        // Do not forget to add translations for your config options to the en_us.json file.
        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
    }

    @SubscribeEvent
    static void onClientSetup(FMLClientSetupEvent event) {
        BannerClaim.LOGGER.info("Realmforge client initialized for {}", Minecraft.getInstance().getUser().getName());
    }

    @SubscribeEvent
    static void onWorldMapInit(ScreenEvent.Init.Post event) {
        UnifiedWheelInventory.add(event);
        // Xaero's world map screen only; don't add controls to the minimap or other screens.
        String screenName = event.getScreen().getClass().getName();
        if (!screenName.startsWith("xaero.map.") || !screenName.contains("gui") || !screenName.toLowerCase(java.util.Locale.ROOT).contains("map")) return;
        // One parent button keeps the World Map free of permanent UI clutter.
        java.util.List<Button> controls=new java.util.ArrayList<>();
        String[] keys={"expanded","claims","holds","companies","battles","territory"};
        for(int i=0;i<keys.length;i++){
            final String key=keys[i];
            Button option=Button.builder(iconLabel(key),b->{
                ClaimXaeroOverlay.toggleSetting(key);
                b.setMessage(iconLabel(key));
            }).bounds(event.getScreen().width-152,66+i*22,144,20).build();
            option.visible=false;
            controls.add(option);
            event.addListener(option);
        }
        Button parent=Button.builder(Component.literal("Icon Settings"),b->{
            boolean visible=!controls.get(0).visible;
            for(Button option:controls)option.visible=visible;
        }).bounds(event.getScreen().width-152,42,144,20).build();
        event.addListener(parent);
        Button commands=Button.builder(mapCommandLabel(),b->{
            MapRegimentCommands.toggleMode();
            b.setMessage(mapCommandLabel());
        }).bounds(event.getScreen().width-152,17,144,20).build();
        event.addListener(commands);
    }
    private static Component mapCommandLabel(){
        return Component.literal("Regiment Select: "+(MapRegimentCommands.commandMode()?"ON":"OFF"));
    }

    private static Component iconLabel(String key){
        if(key.equals("expanded"))return Component.literal("Labels: "+(ClaimXaeroOverlay.expandedLabels()?"Expanded":"Compact"));
        String title=switch(key){case "claims"->"Claim Markers";case "holds"->"Hold Icons";
            case "companies"->"Regiment Icons";case "battles"->"Battle Icons";case "territory"->"Territory Card";default->key;};
        return Component.literal(title+": "+(ClaimXaeroOverlay.enabled(key)?"ON":"OFF"));
    }

    private static int mapRefreshTicks;

    @SubscribeEvent
    static void onLogout(net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent.LoggingOut event) {
        RegimentBenchmarkRunner.cancel();
        mapRefreshTicks=0;VillagerSpeechToast.clear();VillagerDialogueScreen.clear();TerritoryMapCard.clear();
        ClaimMapClientData.setSnapshot(new ClaimMapSyncPayload(java.util.List.of(),java.util.List.of()));
        PatrolScreen.receive(new PatrolSnapshot(java.util.List.of(),java.util.List.of()));
        LedgerScreen.clearSession();
        PatrolMapClick.clearSession();
        MapRegimentCommands.clearSession();
        BattalionClientData.clear();
        RegimentLabClient.clear();
        RegimentRenderLOD.clear();
        XaeroSpyWaypoints.clearSession();
    }

    @SubscribeEvent
    static void onClientTick(ClientTickEvent.Post event) {
        ClaimXaeroOverlay.tickRegister();
        RegimentBenchmarkRunner.tick();
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && mc.screen != null
                && mc.screen.getClass().getName().startsWith("xaero.map.gui.")) {
            // Ask the server for a fresh snapshot while the fullscreen map remains open.
            // One request every 20 client ticks (~1 second), only while Xaero's
            // fullscreen map is open. No client-side position interpolation.
            if (++mapRefreshTicks >= 20) {
                mapRefreshTicks = 0;
                PacketDistributor.sendToServer(new PatrolPacket("list", "", "", 0, 0, 0));
            }
        } else {
            mapRefreshTicks = 0;
        }
    }
}
