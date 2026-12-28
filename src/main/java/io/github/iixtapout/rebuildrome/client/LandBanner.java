package io.github.iixtapout.rebuildrome.client;

import io.github.iixtapout.rebuildrome.mare.MareTravel;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;

/** Where one has come to: the name in large letters between two golden lines, the old name or what kind of place it is below; gone after a few seconds. */
public final class LandBanner {
    private LandBanner() {}

    private static final int IN = 14, STAY = 74, OUT = 26, GOLD = 0xE2B954, CREAM = 0xF4ECD8;
    private static String title = "", below = "";
    private static long since = -1000;

    public static void show(MareTravel.Arrival a) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        if (a.kind().startsWith("town")) {
            title = a.name();
            below = I18n.get("rebuildrome.mare." + a.kind(), I18n.get("rebuildrome.culture." + a.culture()));
        } else {
            title = I18n.get("rebuildrome.mare.land." + a.id());
            below = a.name().equals(title) ? I18n.get("rebuildrome.mare.kind." + a.kind()) : a.name();
        }
        since = mc.level.getGameTime();
        mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 0.8f, 0.5f));
    }

    public static void render(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.options.hideGui || title.isEmpty()) return;
        float t = mc.level.getGameTime() - since + delta.getGameTimeDeltaPartialTick(false);
        if (t < 0 || t > IN + STAY + OUT) return;
        float shown = t < IN ? t / IN : t < IN + STAY ? 1 : 1 - (t - IN - STAY) / OUT;
        int alpha = (int) (255 * Mth.clamp(shown, 0, 1)) << 24;
        if ((alpha >>> 24) < 8) return;                                      // the font takes nearly nothing for opaque
        var font = mc.font;
        float scale = Math.min(2.2f, (g.guiWidth() - 60f) / Math.max(1, font.width(title)));
        int wide = (int) (font.width(title) * scale), mid = g.guiWidth() / 2, y = Math.max(34, g.guiHeight() / 5);
        g.pose().pushPose();
        g.pose().translate(mid, y, 0);
        g.pose().scale(scale, scale, 1);
        g.drawString(font, title, -font.width(title) / 2, 0, alpha | CREAM, true);
        g.pose().popPose();
        int half = Math.max(wide, font.width(below)) / 2 + 14, line = (int) (half * Mth.clamp(t / (IN + 6f), 0, 1)), under = y + (int) (9 * scale) + 3;
        rule(g, mid, y - 8, line, alpha);
        g.drawString(font, below, mid - font.width(below) / 2, under, alpha | GOLD, true);
        rule(g, mid, under + 13, line, alpha);
    }

    /** A thin golden line that thins out to both ends, a small diamond in its middle. */
    private static void rule(GuiGraphics g, int x, int y, int half, int alpha) {
        int a = alpha >>> 24;
        for (int k = 5; k < half; k += 3) {
            int c = (int) (a * (1 - (float) k / half)) << 24 | GOLD;
            if (c >>> 24 < 6) continue;
            g.fill(x - k - 3, y, x - k, y + 1, c);
            g.fill(x + k, y, x + k + 3, y + 1, c);
        }
        for (int k = -2; k <= 2; k++) g.fill(x - 2 + Math.abs(k), y + k, x + 3 - Math.abs(k), y + k + 1, alpha | GOLD);
    }
}
