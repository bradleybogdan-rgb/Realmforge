package com.bannerclaim;

import java.util.ArrayDeque;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderGuiEvent;

/**
 * Framed, non-modal villager dialogue. Unlike a Minecraft Screen, this HUD overlay
 * never captures movement, camera input, attacks, hotbar, or inventory keys.
 * Longer lines page automatically, and incoming lines wait in a small bounded queue.
 */
@EventBusSubscriber(modid = BannerClaim.MODID, value = Dist.CLIENT)
public final class VillagerDialogueScreen {
    private VillagerDialogueScreen() {}
    private static final int MAX_PENDING = 2;
    // GUI-scaled pixels reserved for the hotbar, XP, hearts, hunger and air indicators.
    private static final int HUD_BOTTOM_CLEARANCE = 64;
    private static final int PANEL_TOP_MARGIN = 6;
    private static final long MIN_DURATION_MS = 4800L;
    private static final long MAX_DURATION_MS = 16000L;
    private static final ArrayDeque<VillagerDialoguePayload> pending = new ArrayDeque<>();
    private static VillagerDialoguePayload current;
    private static long startedMs;
    private static long durationMs;
    private static int cachedWrapWidth = -1;
    private static List<FormattedCharSequence> cachedLines = List.of();

    public static void receive(VillagerDialoguePayload line) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        if (line.ambient()) {
            VillagerSpeechToast.receive(line);
            return;
        }
        if (current == null) {
            show(line, System.currentTimeMillis());
        } else {
            // Retain the displayed line; newest queued dialogue takes precedence
            // if the player hears many people speaking in quick succession.
            if (pending.size() >= MAX_PENDING) pending.removeFirst();
            pending.addLast(line);
        }
    }

    private static void show(VillagerDialoguePayload line, long now) {
        current = line;
        startedMs = now;
        cachedWrapWidth = -1;
        cachedLines = List.of();
        durationMs = Math.max(MIN_DURATION_MS,
            Math.min(MAX_DURATION_MS, 3500L + 42L * line.message().length()));
    }

    public static boolean isShowing() {
        return current != null && System.currentTimeMillis() - startedMs < durationMs;
    }

    public static void clear() {
        current = null;
        pending.clear();
        cachedWrapWidth = -1;
        cachedLines = List.of();
    }

    @SubscribeEvent
    public static void render(RenderGuiEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) { clear(); return; }
        long now = System.currentTimeMillis();
        if (current != null && now - startedMs >= durationMs) current = null;
        if (current == null && !pending.isEmpty()) show(pending.removeFirst(), now);
        if (current == null || mc.screen != null || mc.options.hideGui) return;

        GuiGraphics g = event.getGuiGraphics();
        int width = g.guiWidth(), height = g.guiHeight();
        int panelW = Math.min(510, width - 22);
        if (panelW < 120 || height < 105) return;
        int x = (width - panelW) / 2;
        // Keep the entire frame above the vanilla HUD, even when text has many lines.
        // On smaller GUI layouts show fewer lines per page instead of covering the hotbar.
        int linesThatFit = (height - HUD_BOTTOM_CLEARANCE - PANEL_TOP_MARGIN - 6 - 62) / 12;
        if (linesThatFit < 1) return;
        int maxLines = Math.min(8, linesThatFit);
        int wrapWidth = panelW - 38;
        if (cachedWrapWidth != wrapWidth) {
            cachedLines = mc.font.split(Component.literal(current.message()), wrapWidth);
            cachedWrapWidth = wrapWidth;
        }
        List<FormattedCharSequence> lines = cachedLines;
        int pages = Math.max(1, (lines.size() + maxLines - 1) / maxLines);
        int page = Math.min(pages - 1, (int) ((now - startedMs) * pages / Math.max(1L, durationMs)));
        int first = page * maxLines;
        int count = Math.min(maxLines, lines.size() - first);
        int panelH = 62 + Math.max(1, count) * 12;
        int y = height - panelH - HUD_BOTTOM_CLEARANCE;

        // Soft fade during the final 650ms; alpha is applied to the frame and type.
        long remaining = durationMs - (now - startedMs);
        float fade = Math.max(0f, Math.min(1f, remaining / 650f));
        int frame = ((int) (0xF4 * fade) << 24) | 0xBFA06F;
        int back = ((int) (0xE9 * fade) << 24) | 0x16232B;
        int header = ((int) (0xF8 * fade) << 24) | 0x34312B;
        int gold = ((int) (0xFF * fade) << 24) | 0xF0D49A;
        int ink = ((int) (0xFF * fade) << 24) | 0xEDE6D9;
        int gray = ((int) (0xDD * fade) << 24) | 0xA9B2B0;

        g.fill(x - 3, y - 3, x + panelW + 3, y + panelH + 3, frame);
        g.fill(x, y, x + panelW, y + panelH, back);
        g.fill(x + 7, y + 7, x + panelW - 7, y + 29, header);
        g.drawString(mc.font, current.speaker(), x + 14, y + 10, gold, false);
        String job = current.profession();
        int available = panelW - 32 - mc.font.width(current.speaker()) - 22;
        if (!job.isBlank() && available > mc.font.width(job))
            g.drawString(mc.font, job, x + panelW - 14 - mc.font.width(job), y + 10, gray, false);
        for (int i = 0; i < count; i++)
            g.drawString(mc.font, lines.get(first + i), x + 16, y + 37 + i * 12, ink, false);
        String footer = pages > 1 ? "Conversation  ·  " + (page + 1) + "/" + pages : "Conversation  ·  Move freely";
        g.drawString(mc.font, footer, x + panelW - mc.font.width(footer) - 14,
            y + panelH - 15, gray, false);
    }
}
