package com.bannerclaim;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * Capture the REAL rendered UI from Minecraft together with machine-readable
 * rectangle bounds and warnings. CTRL+F8 records the currently active Ledger page.
 * Screenshots are taken by Minecraft's own framebuffer capture API, never simulated.
 */
public final class LedgerUiVisualQA {
    private static Screen requested;
    private static final DateTimeFormatter TIME=DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss_SSS");
    private LedgerUiVisualQA(){}

    public static void request(Screen screen){
        if(LedgerUiLiveEditor.supports(screen))requested=screen;
    }

    /** Called only once, at the end of the next rendered frame of the requested screen. */
    public static void afterRender(Screen screen){
        if(requested!=screen)return;
        requested=null;
        Minecraft mc=Minecraft.getInstance();
        String scope=LedgerUiLiveEditor.scopeFor(screen).replaceAll("[^a-zA-Z0-9_-]+","_");
        if(scope.length()>65)scope=scope.substring(0,65);
        String prefix="bannerclaim-qa_"+scope+"_"+LocalDateTime.now().format(TIME);
        JsonObject report=LedgerUiLiveEditor.shared().diagnosticSnapshot(screen);
        report.addProperty("screenshot","screenshots/"+prefix+".png");
        report.addProperty("capturedAt",LocalDateTime.now().toString());
        Path screenshots=mc.gameDirectory.toPath().resolve("screenshots");
        try{
            Files.createDirectories(screenshots);
            Path reportPath=screenshots.resolve(prefix+".json");
            Files.writeString(reportPath,new GsonBuilder().setPrettyPrinting().create().toJson(report),StandardCharsets.UTF_8);
            Screenshot.grab(mc.gameDirectory,prefix+".png",mc.getMainRenderTarget(),notice->{
                mc.execute(()->{
                    if(mc.player!=null)mc.player.displayClientMessage(
                        Component.literal("Realmforge QA: "+report.get("warningCount").getAsInt()
                            +" possible layout issues; screenshot + JSON in screenshots/"),false);
                });
                BannerClaim.LOGGER.info("Ledger QA screenshot: {} ({} warnings)",prefix,
                    report.get("warningCount").getAsInt());
            });
        }catch(IOException|RuntimeException error){
            BannerClaim.LOGGER.warn("Could not capture Realmforge UI QA screenshot",error);
            if(mc.player!=null)mc.player.displayClientMessage(Component.literal("Realmforge QA capture failed: "+error.getMessage()),false);
        }
    }
}
