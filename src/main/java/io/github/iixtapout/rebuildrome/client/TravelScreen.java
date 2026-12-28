package io.github.iixtapout.rebuildrome.client;

import io.github.iixtapout.rebuildrome.core.RRSounds;
import io.github.iixtapout.rebuildrome.rome.life.RomeNetwork;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.network.PacketDistributor;

/** Where the wagon goes and what it costs; and the way itself: night falls, hooves and wheels, hills go by, morning. */
public final class TravelScreen extends Screen {
    private static final int BORDER = 0xFF3B2414, GOLD = 0xFFC9A43A, PARCHMENT = 0xFFEFE2C0, DARK = 0xFFE2D1A6, CRIMSON = 0xFF7A1712, INK = 0x3B2414, MUTED = 0x7A6446;
    private static final int W = 300, ROW = 30;
    /** Milliseconds: the curtain falls, the ride, it rises again. */
    private static final int FALL = 450, RIDE = 2900, RISE = 700;

    private final boolean ride;
    private final CompoundTag data;
    private final long since = System.currentTimeMillis();
    private int left, top, h;
    /** When the server said that he is there; 0 = not yet. After {@link #PATIENCE} the curtain rises in any case. */
    private long there;
    private static final int PATIENCE = 34000;

    private TravelScreen(boolean ride, CompoundTag data) {
        super(t(ride ? "under_way" : "title"));
        this.ride = ride;
        this.data = data;
    }

    public static void show(boolean ride, CompoundTag data) {
        Minecraft mc = Minecraft.getInstance();
        mc.setScreen(new TravelScreen(ride, data));
        if (ride) mc.getSoundManager().play(data.getBoolean("sea") ? SimpleSoundInstance.forUI(net.minecraft.sounds.SoundEvents.AMBIENT_UNDERWATER_ENTER, 0.6f, 0.6f) : SimpleSoundInstance.forUI(RRSounds.CHARIOT.get(), 0.75f, 0.5f));
    }

    /** He stands at the other place now: a moment for the land to appear, then the curtain rises. */
    public static void arrived() { if (Minecraft.getInstance().screen instanceof TravelScreen s && s.ride) s.there = System.currentTimeMillis() - s.since; }

    /** When the curtain begins to rise, counted from the start. */
    private long end() { return there == 0 ? PATIENCE : Math.max(FALL + RIDE, there + 900); }

    private static net.minecraft.network.chat.MutableComponent t(String key, Object... args) { return Component.translatable("rebuildrome.travel." + key, args); }

    private Component json(String s) { return Component.Serializer.fromJson(s, minecraft.level.registryAccess()); }

    private ListTag goals() { return data.getList("goals", Tag.TAG_COMPOUND); }

    @Override public boolean isPauseScreen() { return false; }
    @Override public boolean shouldCloseOnEsc() { return !ride; }

    @Override
    protected void init() {
        if (ride) return;
        h = 62 + Math.max(1, goals().size()) * ROW + 14;
        left = (width - W) / 2;
        top = Math.max(4, (height - h) / 2);
        for (int k = 0; k < goals().size(); k++) {
            CompoundTag g = goals().getCompound(k);
            int id = g.getInt("id");
            Button b = RomanButton.builder(t("board", g.getInt("fare")), q -> PacketDistributor.sendToServer(new RomeNetwork.Act("ride " + id))).bounds(left + W - 116, top + 50 + k * ROW, 108, 18).build();
            b.active = minecraft.player != null && minecraft.player.getAbilities().instabuild || data.getInt("denarii") >= g.getInt("fare");
            addRenderableWidget(b);
        }
    }

    @Override
    public void tick() { if (ride && System.currentTimeMillis() - since > end() + RISE) onClose(); }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float partial) {
        if (ride) return;
        renderTransparentBackground(g);
        g.fill(left - 4, top - 4, left + W + 4, top + h + 4, BORDER);
        g.fill(left - 2, top - 2, left + W + 2, top + h + 2, GOLD);
        g.fill(left, top, left + W, top + h, PARCHMENT);
        g.fill(left, top, left + W, top + 19, CRIMSON);
        g.fill(left, top + 18, left + W, top + 19, GOLD);
        for (int k = 0; k < goals().size(); k++) g.fill(left + 4, top + 45 + k * ROW, left + W - 4, top + 45 + (k + 1) * ROW - 2, DARK);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        if (ride) { way(g); return; }
        super.render(g, mx, my, partial);
        g.drawString(font, title.copy().withStyle(ChatFormatting.BOLD), left + 8, top + 6, 0xFFE8C766, true);
        Component purse = Component.translatable("rebuildrome.senate.purse", data.getInt("denarii"));
        g.drawString(font, purse, left + W - 8 - font.width(purse), top + 6, 0xFFF6E3A8, true);
        int y = top + 24;
        for (var line : font.split(t("words"), W - 16)) { g.drawString(font, line, left + 8, y, INK, false); y += 10; }
        for (int k = 0; k < goals().size(); k++) {
            CompoundTag c = goals().getCompound(k);
            g.drawString(font, t("to", json(c.getString("name"))).withStyle(ChatFormatting.BOLD), left + 10, top + 49 + k * ROW, INK, false);
            g.drawString(font, t("far", c.getInt("far")), left + 10, top + 60 + k * ROW, MUTED, false);
        }
        if (goals().isEmpty()) g.drawString(font, t("nowhere"), left + 10, top + 52, MUTED, false);
        int men = data.getInt("men");
        g.drawString(font, men == 0 ? t("alone") : t("men", men), left + 8, top + h - 13, MUTED, false);
    }

    // ------------------------------------------------------------------ the way

    private static int mix(int a, int b, float u) {
        int r = 0xFF;
        for (int s = 16; s >= 0; s -= 8) r = r << 8 | (int) Mth.lerp(u, a >> s & 255, b >> s & 255);
        return r;
    }

    /** Ridge of a hill at this column. */
    private static float ridge(float x, float size, int seed) { return (Mth.sin(x / 61f + seed) * 0.6f + Mth.sin(x / 23f + seed * 2.3f) * 0.3f + Mth.sin(x / 149f + seed * 0.7f)) * size; }

    private void way(GuiGraphics g) {
        long at = System.currentTimeMillis() - since;
        float shown = at < FALL ? at / (float) FALL : at < end() ? 1 : Math.max(0, 1 - (at - end()) / (float) RISE), u = Mth.clamp((at - FALL * 0.5f) / (float) (FALL + RIDE), 0, 1);
        int alpha = (int) (shown * 255);
        if (alpha < 5) return;
        int veil = alpha << 24;
        // sky from evening to morning, hills, the road, and the wagon in front as a dark shape
        int up = mix(0x2A1E3C, 0x5C7FB0, u), low = mix(0xC8683A, 0xF2D49A, u), base = height * 2 / 3;
        g.fillGradient(0, 0, width, base + 20, veil | up & 0xFFFFFF, veil | low & 0xFFFFFF);
        float moved = at * 0.09f;
        if (data.getBoolean("sea")) { sea(g, u, veil, alpha, base, moved); return; }
        int[] tone = {mix(0x6A4058, 0x8FA3A8, u), mix(0x432A40, 0x5E7A5C, u), mix(0x231826, 0x33472E, u)};
        for (int k = 0; k < 3; k++) {
            float off = moved * (0.25f + k * 0.45f), size = 14 - k * 2;
            for (int x = 0; x < width; x += 2) {
                int y = base - 26 + k * 13 - (int) ridge(x + off, size, k * 5 + 3);
                g.fill(x, y, x + 2, k == 2 ? height : base + 24, veil | tone[k] & 0xFFFFFF);
                if (k == 2 && Mth.positiveModulo((int) (x + off), 67) < 2) cypress(g, x, y, 26 + (int) (Mth.sin((int) (x + off) / 67 * 2.4f) * 7), veil | mix(0x150F18, 0x22331F, u) & 0xFFFFFF);
            }
        }
        int road = height * 5 / 6;
        g.fill(0, road, width, road + 5, veil | mix(0x3A2C30, 0x9A8C74, u) & 0xFFFFFF);
        g.pose().pushPose();
        g.pose().translate(width / 2f, road, 0);
        g.pose().scale(1.7f, 1.7f, 1);
        wagon(g, 0, 0, moved, veil | 0x140D10);
        g.pose().popPose();
        Component c = t("under_way.to", json(data.getString("to")));
        g.pose().pushPose();
        g.pose().translate(width / 2f, height / 5f, 0);
        g.pose().scale(1.6f, 1.6f, 1);
        if (alpha > 30) g.drawCenteredString(font, c, 0, 0, veil | 0xF6E3A8);
        g.pose().popPose();
    }

    /** Over the water instead: a distant coast, waves in three rows, the ship as a dark shape between them. */
    private void sea(GuiGraphics g, float u, int veil, int alpha, int base, float moved) {
        int coast = mix(0x5A3C54, 0x9DB0B4, u);
        for (int x = 0; x < width; x += 2) { int y = base - 10 - (int) Math.max(0, ridge(x + moved * 0.12f, 13, 4) + 3); g.fill(x, y, x + 2, base + 4, veil | coast & 0xFFFFFF); }
        int[] tone = {mix(0x4A3A5C, 0x5F93B4, u), mix(0x33294A, 0x3E769C, u), mix(0x1E1A34, 0x24557A, u)};
        for (int k = 0; k < 3; k++) {
            int level = base + k * (height - base) / 4;
            if (k == 1) {
                g.pose().pushPose();
                g.pose().translate(width / 2f, level + 8 + Mth.sin(moved * 0.05f) * 3, 0);
                g.pose().mulPose(com.mojang.math.Axis.ZP.rotationDegrees(Mth.sin(moved * 0.043f + 1) * 2.4f));
                g.pose().scale(1.8f, 1.8f, 1);
                ship(g, veil | 0x140D10, veil | mix(0x5E2430, 0xB65A46, u) & 0xFFFFFF);
                g.pose().popPose();
            }
            for (int x = 0; x < width; x += 2) {
                float w = x + moved * (0.4f + k * 0.5f);
                int y = level - (int) (Math.abs(Mth.sin(w / (13f + k * 5) + k * 2)) * (3 + k * 2));
                g.fill(x, y, x + 2, height, veil | tone[k] & 0xFFFFFF);
                g.fill(x, y, x + 2, y + 1, veil | mix(tone[k], 0xF2E8D4, 0.35f) & 0xFFFFFF);
            }
        }
        g.pose().pushPose();
        g.pose().translate(width / 2f, height / 6f, 0);
        g.pose().scale(1.6f, 1.6f, 1);
        if (alpha > 30) g.drawCenteredString(font, Component.translatable("rebuildrome.ship.under_way", json(data.getString("to"))), 0, 0, veil | 0xF6E3A8);
        g.pose().popPose();
    }

    private static void ship(GuiGraphics g, int c, int cloth) {
        for (int y = 0; y < 11; y++) { int w = 40 - y * y / 5; g.fill(-w - (11 - y) / 3, y - 11, w - 2, y - 10, c); }                    // hull
        for (int k = 0; k < 9; k++) g.fill(-43 + k / 4 - (k > 5 ? 1 : 0), -12 - k, -40 + k / 4, -11 - k, c);                              // stern and its neck
        for (int k = 0; k < 6; k++) g.fill(37 + k / 2, -12 - k, 40 + k / 2, -11 - k, c);
        g.fill(-32, -18, -18, -11, c); g.fill(-34, -19, -16, -18, c);                                                                  // cabin
        g.fill(-1, -58, 1, -11, c); g.fill(-22, -53, 24, -52, c);
        for (int y = 0; y < 30; y++) { int b = (int) (Mth.sin(y / 30f * 3f) * 4); g.fill(-20 + b, -52 + y, 22 + b, -51 + y, cloth); }
        g.fill(28, -34, 29, -14, c); g.fill(23, -33, 36, -32, c); g.fill(24, -32, 36, -22, cloth);
        g.fill(1, -61, 9, -59, cloth);
    }

    private static void cypress(GuiGraphics g, int x, int y, int high, int colour) {
        for (int k = 0; k < high; k++) { int w = k > high - 4 ? 0 : Math.min(3, k / 3); g.fill(x - w, y - high + k + 2, x + w + 1, y - high + k + 3, colour); }
    }

    private static void wagon(GuiGraphics g, int x, int ground, float moved, int c) {
        int hop = (int) (Math.abs(Mth.sin(moved * 0.11f)) * 2), y = ground - hop;
        g.fill(x - 30, y - 34, x + 8, y - 12, c);                                                        // cover, body
        g.fill(x - 27, y - 37, x + 5, y - 34, c);
        g.fill(x - 32, y - 14, x + 16, y - 8, c);
        g.fill(x + 10, y - 26, x + 15, y - 14, c);                                                       // driver
        g.fill(x + 10, y - 31, x + 15, y - 27, c);
        for (int wx : new int[]{x - 22, x + 6}) for (int k = -6; k <= 6; k++) { int w = (int) Math.sqrt(40 - k * k); g.fill(wx - w, ground - 7 + k, wx + w + 1, ground - 6 + k, c); }
        g.fill(x + 14, y - 11, x + 40, y - 10, c);                                                       // pole
        for (int q = 0; q < 2; q++) {                                                                    // horses
            int hx = x + 30 + q * 7, hy = ground - (int) (Math.abs(Mth.sin(moved * 0.2f + q)) * 2) - q;
            g.fill(hx, hy - 19, hx + 20, hy - 10, c);
            g.fill(hx + 17, hy - 28, hx + 22, hy - 16, c);
            g.fill(hx + 19, hy - 29, hx + 28, hy - 24, c);
            g.fill(hx - 3, hy - 18, hx, hy - 9, c);
            for (int l = 0; l < 4; l++) {
                int lx = hx + (l < 2 ? 2 + l * 2 : 13 + l * 2), swing = (int) (Mth.sin(moved * 0.2f + l * 1.9f + q) * 4);
                for (int k = 0; k < 10; k++) g.fill(lx + swing * k / 10, hy - 10 + k, lx + swing * k / 10 + 2, hy - 9 + k, c);
            }
        }
    }
}
