package com.bannerclaim;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

public final class HoldNamePopupScreen extends Screen {
    private final Screen mapScreen;
    private final String dimension;
    private final int targetX;
    private final int targetY;
    private final int targetZ;
    private EditBox nameBox;
    private String errorText = "";

    public HoldNamePopupScreen(Screen mapScreen, String dimension, int x, int y, int z) {
        super(Component.literal("Establish Holding"));
        this.mapScreen = mapScreen;
        this.dimension = dimension;
        this.targetX = x;
        this.targetY = y;
        this.targetZ = z;
    }

    @Override
    protected void init() {
        int boxW = 240, boxH = 112;
        int left = (this.width - boxW) / 2, top = (this.height - boxH) / 2;
        this.nameBox = new EditBox(this.font, left + 16, top + 40, boxW - 32, 20, Component.literal("Holding Name"));
        this.nameBox.setMaxLength(32);
        this.nameBox.setHint(Component.literal("e.g. Westwatch"));
        this.addRenderableWidget(this.nameBox);
        this.setInitialFocus(this.nameBox);
        int btnW = 96;
        this.addRenderableWidget(Button.builder(Component.literal("Cancel"), b -> cancelAndReturn())
            .bounds(left + 16, top + 78, btnW, 20).build());
        this.addRenderableWidget(Button.builder(Component.literal("Confirm"), b -> confirmAndReturn())
            .bounds(left + boxW - 16 - btnW, top + 78, btnW, 20).build());
    }

    private void confirmAndReturn() {
        String name = this.nameBox == null ? "" : this.nameBox.getValue().trim();
        if (!name.matches("[A-Za-z0-9][A-Za-z0-9 _'-]{0,31}")) {
            this.errorText = "Name must be 1–32 letters, numbers, spaces, ' or -.";
            return;
        }
        PacketDistributor.sendToServer(new PatrolPacket("hold_found", name, this.dimension, this.targetX, this.targetY, this.targetZ));
        Minecraft.getInstance().setScreen(this.mapScreen);
    }

    private void cancelAndReturn() {
        Minecraft.getInstance().setScreen(this.mapScreen);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_ESCAPE) { cancelAndReturn(); return true; }
        if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) { confirmAndReturn(); return true; }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public void render(GuiGraphics gui, int mouseX, int mouseY, float partialTick) {
        if (this.mapScreen != null) {
            try { this.mapScreen.render(gui, -1, -1, partialTick); } catch (RuntimeException ignored) {}
        }
        gui.fill(0, 0, this.width, this.height, 0x88000000);
        int boxW = 240, boxH = 112;
        int left = (this.width - boxW) / 2, top = (this.height - boxH) / 2;
        gui.fill(left - 2, top - 2, left + boxW + 2, top + boxH + 2, 0xFFC8A24A);
        gui.fill(left, top, left + boxW, top + boxH, 0xF01C1814);
        gui.drawCenteredString(this.font, "Establish Holding", left + boxW / 2, top + 10, 0xFFF3E2B8);
        gui.drawCenteredString(this.font, "Site: " + this.targetX + ", " + this.targetZ, left + boxW / 2, top + 24, 0xFFB8A98A);
        if (!this.errorText.isEmpty()) {
            gui.drawCenteredString(this.font, this.errorText, left + boxW / 2, top + 64, 0xFFFF6B6B);
        }
        super.render(gui, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
