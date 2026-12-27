package io.github.iixtapout.rebuildrome.client;

import com.mojang.blaze3d.platform.Window;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.neoforged.neoforge.client.event.RenderFrameEvent;

import java.util.Map;

/**
 * Every menu of this mod is seen as a whole, whatever the size of the window and the scale of the interface: where a page would be cut off, the
 * interface is drawn one or two steps smaller for as long as it is open. (With the automatic scale of the game a page has only 427 × 240 to 480 × 270 units.)
 */
public final class MenuFit {
    private MenuFit() {}

    /** Width and height a page needs, border included; what is not named here gets by with the first line. */
    private static final int[] PAGE = {440, 268};
    private static final Map<Class<?>, int[]> PAGES = Map.of(ArenaScreen.class, new int[]{404, 294}, SkillScreen.class, new int[]{440, 316}, RetinueScreen.class, new int[]{440, 284},
            SettingsScreen.class, new int[]{432, 288}, StableScreen.class, new int[]{480, 290}, RecruitmentScreen.class, new int[]{388, 284}, FigureScreen.class, new int[]{480, 284});

    private static boolean changed;

    private static int[] need(Screen s) {
        if (s instanceof ParchmentScreen p) return new int[]{p.sheetW + 10, p.sheetH + 10};
        if (s == null || s.getClass().getPackage() != MenuFit.class.getPackage()) return null;
        return PAGES.getOrDefault(s.getClass(), PAGE);
    }

    /** Largest scale of the interface, not above that of the player, at which so much fits. */
    static int scale(int wanted, int width, int height, int[] need) {
        int s = wanted;
        while (s > 1 && (width / s < need[0] || height / s < need[1])) s--;
        return s;
    }

    public static void onFrame(RenderFrameEvent.Pre event) {
        Minecraft mc = Minecraft.getInstance();
        int[] need = need(mc.screen);
        if (need == null && !changed) return;
        Window w = mc.getWindow();
        int own = w.calculateScale(mc.options.guiScale().get(), mc.isEnforceUnicode()), s = need == null ? own : scale(own, w.getWidth(), w.getHeight(), need);
        changed = s != own;
        if ((int) w.getGuiScale() == s) return;
        w.setGuiScale(s);
        if (mc.screen != null) mc.screen.resize(mc, w.getGuiScaledWidth(), w.getGuiScaledHeight());
    }
}
