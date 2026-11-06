package com.bannerclaim;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

/** Vanilla-inspired compact stone window with only actual roster slots rendered. */
@EventBusSubscriber(modid = BannerClaim.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class TroopInventoryScreen extends AbstractContainerScreen<TroopInventoryMenu> {
    @Override public boolean isPauseScreen() { return false; }

    public TroopInventoryScreen(TroopInventoryMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        this.imageWidth = 720;
        this.imageHeight = menu.windowHeight();
        this.inventoryLabelY = 18 + menu.rows() * 18 + 4;
        this.titleLabelX = 270;
        this.titleLabelY = 6;
    }
    @Override protected void init() {
        // Match the ledger's 720px-wide frame and top/bottom margins.
        this.imageHeight = height - 18;
        super.init();
        this.topPos = 10;
        this.leftPos = (width - imageWidth) / 2;
    }
    @SubscribeEvent
    public static void register(RegisterMenuScreensEvent event) {
        event.register(TroopInventoryMenu.GARRISON.get(), TroopInventoryScreen::new);
    }
    @Override protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        int x = leftPos, y = topPos;
        graphics.fill(x, y, x + imageWidth, y + imageHeight, 0xFF373737);
        graphics.fill(x + 2, y + 2, x + imageWidth - 2, y + imageHeight - 2, 0xFFC6C6C6);
        graphics.fill(x + 266, y + 23, x + 454, y + imageHeight - 8, 0xFFB5A58A);
        graphics.fill(x + 272, y + 26, x + 448, y + imageHeight - 11, 0xFFC6C6C6);
        for (int i = 0; i < menu.slots.size(); i++) {
            var slot = menu.slots.get(i);
            int sx = x + slot.x, sy = y + slot.y;
            graphics.fill(sx - 1, sy - 1, sx + 17, sy + 17, 0xFF555555);
            graphics.fill(sx, sy, sx + 16, sy + 16, 0xFF8B8B8B);
        }
    }
    @Override public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
    }
}
