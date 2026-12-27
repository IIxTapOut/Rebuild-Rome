package io.github.iixtapout.rebuildrome.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

/** Buttons of all menus of this mod: parchment with a golden rim instead of the grey stone of the game. */
public class RomanButton extends Button {
    /** Stands for the page or the choice that is open now. */
    public boolean chosen;

    protected RomanButton(Button.Builder b) { super(b); }

    public static Button.Builder builder(Component label, OnPress press) {
        return new Button.Builder(label, press) { @Override public Button build() { return build(RomanButton::new); } };
    }

    @Override
    protected void renderWidget(GuiGraphics g, int mx, int my, float partial) {
        paint(g, getX(), getY(), getWidth(), getHeight(), active || chosen, isHoveredOrFocused() && active, chosen);
        label(g, getMessage(), getX(), getY(), getWidth(), getHeight(), chosen ? 0xF6E3A8 : active ? 0x3B2414 : 0xA8977A);
    }

    static void paint(GuiGraphics g, int x, int y, int w, int h, boolean on, boolean over, boolean chosen) {
        g.fill(x, y, x + w, y + h, chosen ? ParchmentScreen.CRIMSON : over ? ParchmentScreen.OVER : on ? ParchmentScreen.DARK : ParchmentScreen.OFF);
        if (on && !chosen && !over) g.fill(x + 1, y + 1, x + w - 1, y + h / 2, 0x28FFFFFF);          // light from above
        g.renderOutline(x, y, w, h, over ? ParchmentScreen.CRIMSON : on ? ParchmentScreen.GOLD : 0xFFD2C49E);
    }

    /** In the middle, smaller if it is too long. */
    static void label(GuiGraphics g, Component text, int x, int y, int w, int h, int colour) {
        Font font = Minecraft.getInstance().font;
        float s = Math.min(1, (w - 6f) / Math.max(1, font.width(text)));
        g.pose().pushPose();
        g.pose().translate(x + (w - font.width(text) * s) / 2, y + (h - 8 * s) / 2 + 0.5f, 0);
        g.pose().scale(s, s, 1);
        g.drawString(font, text, 0, 0, colour, false);
        g.pose().popPose();
    }

    /** The same look for a slider. */
    public static void slider(GuiGraphics g, int x, int y, int w, int h, double value, Component text, boolean over, boolean on) {
        g.fill(x, y, x + w, y + h, ParchmentScreen.LIGHT);
        g.fill(x, y, x + 4 + (int) (value * (w - 8)), y + h, on ? 0xFFE6CF94 : ParchmentScreen.OFF);
        g.renderOutline(x, y, w, h, over ? ParchmentScreen.CRIMSON : ParchmentScreen.GOLD);
        int k = x + (int) (value * (w - 7));
        g.fill(k, y, k + 7, y + h, on ? ParchmentScreen.CRIMSON : 0xFFB9A88A);
        g.renderOutline(k, y, 7, h, ParchmentScreen.GOLD);
        label(g, text, x, y, w, h, on ? 0x3B2414 : 0xA8977A);
    }
}
