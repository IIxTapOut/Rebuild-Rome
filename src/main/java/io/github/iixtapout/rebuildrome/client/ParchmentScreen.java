package io.github.iixtapout.rebuildrome.client;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;

/** A sheet of parchment with a red head: fields one can click, buttons, text that fits. Everything is drawn anew every frame, so a page is just its data. */
abstract class ParchmentScreen extends Screen {
    static final int BORDER = 0xFF3B2414, GOLD = 0xFFC9A43A, PARCHMENT = 0xFFEFE2C0, DARK = 0xFFE2D1A6, LIGHT = 0xFFF6EBCB, OFF = 0xFFE9DCB8, OVER = 0xFFF3DC96, EDGE = 0xFFBFAF8A, CRIMSON = 0xFF7A1712,
            INK = 0x3B2414, MUTED = 0x7A6446, FAINT = 0xAE9C78, GREEN = 0x2E6B1F, RED = 0xA01E14;

    private record Spot(int x, int y, int w, int h, String command, Runnable own, boolean on) {}

    final int sheetW, sheetH;
    int left, top;
    private final List<Spot> spots = new ArrayList<>();
    /** What is told about the thing under the mouse. */
    Component hint;

    ParchmentScreen(Component title, int w, int h) {
        super(title);
        sheetW = w;
        sheetH = h;
    }

    /** Sends what was clicked. */
    abstract void send(String command);

    /** Everything below the head. */
    abstract void page(GuiGraphics g, int mx, int my);

    /** At the right of the head; null = nothing. */
    Component corner() { return null; }

    Component head() { return title; }

    @Override public boolean isPauseScreen() { return false; }

    Component json(String s) { return s.isEmpty() ? Component.empty() : Component.Serializer.fromJson(s, minecraft.level.registryAccess()); }

    @Override
    protected void init() {
        left = (width - sheetW) / 2;
        top = Math.max(4, (height - sheetH) / 2);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        for (Spot s : List.copyOf(spots)) if (mx >= s.x && my >= s.y && mx < s.x + s.w && my < s.y + s.h) {
            minecraft.getSoundManager().play(s.on ? SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.1f) : SimpleSoundInstance.forUI(SoundEvents.VILLAGER_NO, 1f));
            if (s.on && s.own != null) s.own.run();
            if (s.on && s.command != null) send(s.command);
            return true;
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float partial) {
        renderTransparentBackground(g);
        g.fill(left - 4, top - 4, left + sheetW + 4, top + sheetH + 4, BORDER);
        g.fill(left - 2, top - 2, left + sheetW + 2, top + sheetH + 2, GOLD);
        g.fill(left, top, left + sheetW, top + sheetH, PARCHMENT);
        g.fill(left, top, left + sheetW, top + 19, CRIMSON);
        g.fill(left, top + 18, left + sheetW, top + 19, GOLD);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        super.render(g, mx, my, partial);
        spots.clear();
        hint = null;
        g.drawString(font, head().copy().withStyle(ChatFormatting.BOLD), left + 8, top + 6, 0xFFE8C766, true);
        Component c = corner();
        if (c != null) g.drawString(font, c, left + sheetW - 8 - font.width(c), top + 6, 0xFFF6E3A8, true);
        page(g, mx, my);
        if (hint != null) g.renderTooltip(font, font.split(hint, 215), mx, my);
    }

    boolean field(GuiGraphics g, int x, int y, int w, int h, boolean on, int mx, int my, String command, Runnable own, Component tip) {
        boolean in = mx >= x && my >= y && mx < x + w && my < y + h, over = on && in;
        g.fill(x, y, x + w, y + h, over ? OVER : on ? DARK : OFF);
        g.renderOutline(x, y, w, h, over ? CRIMSON : on ? GOLD : 0xFFD2C49E);
        spots.add(new Spot(x, y, w, h, command, own, on));
        if (in && tip != null) hint = tip;
        return over;
    }

    /** Something small on a picture that can be clicked. */
    void spot(int x, int y, int w, int h, Runnable own) { spots.add(new Spot(x, y, w, h, null, own, true)); }

    /** @param chosen it is what is set now */
    void button(GuiGraphics g, Component label, int x, int y, int w, int h, boolean on, boolean chosen, int mx, int my, String command, Runnable own, Component tip) {
        field(g, x, y, w, h, on, mx, my, command, own, tip);
        if (chosen) { g.fill(x, y, x + w, y + h, CRIMSON); g.renderOutline(x, y, w, h, GOLD); }
        float s = Math.min(0.9f, (w - 6f) / Math.max(1, font.width(label)));
        text(g, label, x + (w - font.width(label) * s) / 2, y + (h - 8 * s) / 2 + 0.5f, s, chosen ? 0xF6E3A8 : on ? INK : FAINT);
    }

    void text(GuiGraphics g, Component c, float x, float y, float s, int colour) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(s, s, 1);
        g.drawString(font, c, 0, 0, colour, false);
        g.pose().popPose();
    }

    void fit(GuiGraphics g, Component c, int x, int y, int most, float size, int colour) { text(g, c, x, y, Math.min(size, most / (float) Math.max(1, font.width(c))), colour); }

    int lines(GuiGraphics g, Component c, int x, int y, int w, float s, int colour, int most) {
        for (var line : font.split(c, (int) (w / s))) {
            if (most-- <= 0) break;
            g.pose().pushPose();
            g.pose().translate(x, y, 0);
            g.pose().scale(s, s, 1);
            g.drawString(font, line, 0, 0, colour, false);
            g.pose().popPose();
            y += (int) Math.ceil(10 * s);
        }
        return y;
    }

    void box(GuiGraphics g, int x, int y, int w, int h) {
        g.fill(x, y, x + w, y + h, LIGHT);
        g.renderOutline(x, y, w, h, EDGE);
    }

    static boolean in(int mx, int my, int x, int y, int w, int h) { return mx >= x && my >= y && mx < x + w && my < y + h; }

    static void act(String command) { PacketDistributor.sendToServer(new io.github.iixtapout.rebuildrome.rome.life.RomeNetwork.Act(command)); }
}
