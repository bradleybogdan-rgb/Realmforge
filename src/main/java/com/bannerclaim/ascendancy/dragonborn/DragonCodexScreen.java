package com.bannerclaim.ascendancy.dragonborn;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

/** Native, read-only Codex presentation. All progression decisions remain server-side. */
public final class DragonCodexScreen extends Screen {
    private static final int INK = 0xFF2A211B, MUTED = 0xFF746248, GOLD = 0xFFC18C43;
    private static final int PAPER = 0xFFD8BD8B, PAGE = 0xFFE3CAA0;
    private DragonCodexNetwork.Snapshot snapshot;
    private int selected;
    private int x, y, w, h, left, right, top, bottom, divider, rowStep, rowHeight;

    public DragonCodexScreen(DragonCodexNetwork.Snapshot snapshot) {
        super(Component.literal("The First Wyrm Codex"));
        this.snapshot = snapshot;
        this.selected = Math.clamp(snapshot.chapter(), 0, DragonCodex.CHAPTERS.size() - 1);
    }
    public void update(DragonCodexNetwork.Snapshot snapshot) { this.snapshot = snapshot; }
    @Override public boolean isPauseScreen() { return false; }
    private int visibleChapterCount() {
        int count = 0;
        for (int i = 0; i < DragonCodex.CHAPTERS.size(); i++) {
            if (top + i * rowStep + rowHeight > bottom) break;
            count++;
        }
        return Math.max(1, count);
    }
    private void bounds() {
        w = Math.min(780, Math.max(280, width - 20)); h = Math.min(460, Math.max(220, height - 20));
        x = (width - w) / 2; y = (height - h) / 2;
        left = x + 18; right = x + w - 18; top = y + 58; bottom = y + h - 30;
        divider = x + Math.min(210, Math.max(130, w / 3));
        rowStep = Math.max(22, Math.min(34, (bottom - top) / DragonCodex.CHAPTERS.size()));
        rowHeight = Math.min(28, rowStep - 2);
        selected = Math.min(selected, visibleChapterCount() - 1);
    }
    private void label(GuiGraphics g, String text, int px, int py, int color) {
        g.drawString(font, text, px, py, color, false);
    }
    private void centered(GuiGraphics g, String text, int px, int py, int color) {
        g.drawCenteredString(font, text, px, py, color);
    }
    private int wrapped(GuiGraphics g, String text, int px, int py, int limit, int color, int line) {
        StringBuilder current = new StringBuilder();
        for (String word : text.split(" ")) {
            String candidate = current.length() == 0 ? word : current + " " + word;
            if (font.width(candidate) > limit && current.length() > 0) {
                label(g, current.toString(), px, py, color); py += line; current = new StringBuilder(word);
            } else current = new StringBuilder(candidate);
        }
        if (current.length() > 0) { label(g, current.toString(), px, py, color); py += line; }
        return py;
    }
    @Override public void render(GuiGraphics g, int mx, int my, float frame) {
        bounds();
        g.fill(0, 0, width, height, 0xEF090B10);
        g.fill(x - 4, y - 4, x + w + 4, y + h + 4, 0xFF322721);
        g.fill(x, y, x + w, y + h, PAPER); g.renderOutline(x, y, w, h, GOLD);
        g.fill(x + 6, y + 6, x + w - 6, y + h - 6, PAGE);
        centered(g, "THE FIRST WYRM CODEX", x + w / 2, y + 17, INK);
        centered(g, "Server-authored research · read-only", x + w / 2, y + 31, MUTED);
        g.fill(divider, top - 5, divider + 1, bottom, 0x667A603E);
        for (int i = 0; i < DragonCodex.CHAPTERS.size(); i++) {
            int yy = top + i * rowStep;
            if (yy + rowHeight > bottom) break;
            boolean done = (snapshot.completed() & (1 << i)) != 0;
            g.fill(left, yy, divider - 10, yy + rowHeight, i == selected ? 0xAA9E7953 : 0x33754F2D);
            if (i == selected) g.renderOutline(left, yy, divider - 10 - left, rowHeight, INK);
            label(g, done ? "✓" : "·", left + 6, yy + 5, done ? 0xFF426D55 : MUTED);
            label(g, DragonCodex.CHAPTERS.get(i).title(), left + 22, yy + 5, INK);
            label(g, Integer.bitCount(snapshot.evidence()[i]) + "/3 impressions", left + 22, yy + rowHeight - 10, MUTED);
        }
        int rx = divider + 12, rw = right - rx;
        var chapter = DragonCodex.CHAPTERS.get(selected);
        centered(g, chapter.title(), rx + rw / 2, top + 3, INK);
        int py = wrapped(g, chapter.story(), rx, top + 22, rw, INK, 13) + 6;
        boolean done = (snapshot.completed() & (1 << selected)) != 0;
        label(g, done ? "PLATE RECONSTRUCTED" : "FIELD IMPRESSIONS", rx, py, done ? 0xFF426D55 : GOLD); py += 15;
        int evidence = snapshot.evidence()[selected];
        for (int i = 0; i < chapter.fragments().size(); i++) {
            var fragment = chapter.fragments().get(i);
            label(g, ((evidence & (1 << i)) != 0 ? "✓ " : "· ") + fragment.name(), rx, py, INK);
            py += 12;
        }
        py += 5;
        label(g, "Gift: " + chapter.gift(), rx, py, INK); py += 14;
        int mod = snapshot.modulation()[selected];
        label(g, "Interpretation: " + (mod == 0 ? "unproved" : chapter.modulations().get(mod - 1).name()), rx, py, MUTED); py += 13;
        label(g, "Practice marks: " + snapshot.merit()[selected], rx, py, MUTED); py += 13;
        label(g, "Refinements: " + Integer.bitCount(snapshot.refinements()[selected]), rx, py, MUTED); py += 13;
        py += 3;
        label(g, "Companion: " + (snapshot.hasCompanion() ? "recorded" : "not yet hatched")
                + (snapshot.companionNearby() ? " · nearby" : ""), rx, py, INK); py += 13;
        label(g, "Stage " + snapshot.stage() + " · care " + snapshot.care() + "/3 · " + (snapshot.staying() ? "staying" : "mobile"), rx, py, MUTED); py += 13;
        if (snapshot.hasDesk()) label(g, "Desk: " + snapshot.deskDimension() + " " + snapshot.deskX() + ", "
                + snapshot.deskY() + ", " + snapshot.deskZ() + (snapshot.deskNearby() ? " · nearby" : ""), rx, py, MUTED);
        if (snapshot.prophecy().size() > selected) wrapped(g, snapshot.prophecy().get(selected), rx, bottom - 32, rw, MUTED, 12);
        if (snapshot.memory() == selected) label(g, "Memory active · " + snapshot.memoryStep() + "/3", rx, bottom - 18, GOLD);
        label(g, "Select a plate · R refresh · Esc close", x + 18, y + h - 19, MUTED);
        super.render(g, mx, my, frame);
    }
    @Override public boolean mouseClicked(double mx, double my, int button) {
        if (button == 0) {
            bounds();
            if (mx >= left && mx < divider - 10 && my >= top && my < bottom) {
                int row = (int)((my - top) / rowStep);
                if (row >= 0 && row < DragonCodex.CHAPTERS.size()
                        && top + row * rowStep + rowHeight <= bottom) {
                    selected = row;
                    return true;
                }
            }
        }
        return super.mouseClicked(mx, my, button);
    }
    @Override public boolean keyPressed(int key, int scan, int modifiers) {
        bounds();
        if (key == GLFW.GLFW_KEY_ESCAPE) { onClose(); return true; }
        if (key == GLFW.GLFW_KEY_LEFT) { selected = Math.max(0, selected - 1); return true; }
        if (key == GLFW.GLFW_KEY_RIGHT) { selected = Math.min(visibleChapterCount() - 1, selected + 1); return true; }
        if (key == GLFW.GLFW_KEY_R) { DragonCodexNetwork.request(); return true; }
        return super.keyPressed(key, scan, modifiers);
    }
}
