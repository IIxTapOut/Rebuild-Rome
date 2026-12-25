package io.github.iixtapout.rebuildrome.client;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/** Monuments of the player's own in Rome: a plan of the city with all places beside the broad streets, at the right what can be put up there and what will be written on it. */
public final class TraceScreen extends ParchmentScreen {
    private static final int W = 424, H = 250, MAP = 212;
    private static final int FREE = 0xFFE8C766, OWN = 0xFFC23A2C, OTHER = 0xFF6E6A62, STONE = 0xFF6B2A26, STONE_EDGE = 0xFF4A1B18, LETTER = 0xF4C95A;

    private CompoundTag data;
    private int at = -1;
    private String work = "statue";
    private boolean sure;

    private TraceScreen(CompoundTag data) {
        super(t("title"), W, H);
        take(data);
    }

    public static void show(CompoundTag data) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof TraceScreen s) s.take(data); else mc.setScreen(new TraceScreen(data));
    }

    /** Test console: the n-th place and what to put there. */
    public static int devPick(int n, String work) {
        if (!(Minecraft.getInstance().screen instanceof TraceScreen s)) return -1;
        ListTag l = s.data.getList("places", Tag.TAG_COMPOUND);
        s.at = l.getCompound(Math.floorMod(n, l.size())).getInt("at");
        s.work = work;
        return s.at;
    }

    private void take(CompoundTag d) {
        data = d;
        sure = false;
        frame();
        if (place() == null) at = nearest();
    }

    private static MutableComponent t(String key, Object... args) { return Component.translatable("rebuildrome.trace." + key, args); }

    @Override void send(String command) { act("trace " + command); }

    @Override Component corner() { return Component.translatable("rebuildrome.senate.purse", data.getInt("denarii")); }

    private CompoundTag place() {
        for (Tag x : data.getList("places", Tag.TAG_COMPOUND)) if (((CompoundTag) x).getInt("at") == at) return (CompoundTag) x;
        return null;
    }

    /** The free place he stands next to. */
    private int nearest() {
        int[] me = data.getIntArray("me");
        int best = -1;
        double least = 1e18;
        for (Tag x : data.getList("places", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) x;
            int[] q = c.getIntArray("xz");
            double far = Math.hypot(q[0] - me[0], q[1] - me[1]) + (c.contains("work") ? 1000 : 0);
            if (far < least) { least = far; best = c.getInt("at"); }
        }
        return best;
    }

    // ------------------------------------------------------------------ the plan

    /** What is shown: the broad streets and the great buildings; middle and columns to a pixel. */
    private double midX, midZ, scale;

    private void frame() {
        int x0 = 9999, z0 = 9999, x1 = 0, z1 = 0;
        for (int[] r : frames()) for (int k = 0; k + 3 < r.length; k += 4) { x0 = Math.min(x0, r[k]); z0 = Math.min(z0, r[k + 1]); x1 = Math.max(x1, r[k + 2]); z1 = Math.max(z1, r[k + 3]); }
        midX = (x0 + x1) / 2.0;
        midZ = (z0 + z1) / 2.0;
        scale = (double) MAP / (Math.max(x1 - x0, z1 - z0) + 16);
    }

    private java.util.List<int[]> frames() {
        java.util.List<int[]> l = new java.util.ArrayList<>(java.util.List.of(data.getIntArray("streets")));
        for (Tag x : data.getList("marks", Tag.TAG_COMPOUND)) l.add(((CompoundTag) x).getIntArray("rect"));
        return l;
    }

    private int px(int x) { return left + 8 + Math.clamp((int) Math.round(MAP / 2.0 + (x - midX) * scale), 0, MAP); }

    private int py(int z) { return top + 26 + Math.clamp((int) Math.round(MAP / 2.0 + (z - midZ) * scale), 0, MAP); }

    private void rects(GuiGraphics g, int[] r, int colour) {
        for (int k = 0; k + 3 < r.length; k += 4) if (px(r[k]) < px(r[k + 2] + 1) && py(r[k + 1]) < py(r[k + 3] + 1)) g.fill(px(r[k]), py(r[k + 1]), px(r[k + 2] + 1), py(r[k + 3] + 1), colour);
    }

    @Override
    void page(GuiGraphics g, int mx, int my) {
        g.fill(left + 6, top + 24, left + 10 + MAP, top + 28 + MAP, BORDER);
        g.fill(left + 8, top + 26, left + 8 + MAP, top + 26 + MAP, 0xFFBFC58E);
        rects(g, data.getIntArray("houses"), 0xFFCDB991);
        rects(g, data.getIntArray("streets"), 0xFFF3EAD0);
        for (Tag x : data.getList("marks", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) x;
            int[] r = c.getIntArray("rect");
            g.fill(px(r[0]), py(r[1]), px(r[2] + 1), py(r[3] + 1), 0xFFA98A5C);
            g.renderOutline(px(r[0]), py(r[1]), px(r[2] + 1) - px(r[0]), py(r[3] + 1) - py(r[1]), 0xFF7A5C38);
        }
        Component said = null;
        for (Tag x : data.getList("places", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) x;
            int[] q = c.getIntArray("xz");
            int cx = px(q[0]), cy = py(q[1]), id = c.getInt("at");
            boolean taken = c.contains("work"), mine = c.getBoolean("mine"), over = in(mx, my, cx - 3, cy - 3, 7, 7);
            int colour = !taken ? FREE : mine ? OWN : OTHER;
            int d = c.getInt("room") > 1 || taken ? 1 : 0;                       // small places are drawn small
            if (id == at) g.fill(cx - 4, cy - 4, cx + 5, cy + 5, CRIMSON);
            g.fill(cx - 2 - d, cy - 2 - d, cx + 3 + d, cy + 3 + d, id == at || over ? 0xFFFFFFFF : BORDER);
            g.fill(cx - 1 - d, cy - 1 - d, cx + 2 + d, cy + 2 + d, colour);
            spot(cx - 3, cy - 3, 7, 7, () -> { at = id; sure = false; });
            if (over) said = taken ? t(c.getBoolean("built") ? "place.taken" : "place.soon", t("work." + c.getString("work")), c.getString("owner")) : t("place.free." + c.getInt("room"));
        }
        for (Tag x : data.getList("marks", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) x;
            int[] r = c.getIntArray("rect");
            Component n = t("map." + c.getString("name"));
            float f = 0.65f;
            text(g, n, (px(r[0]) + px(r[2] + 1) - font.width(n) * f) / 2f, (py(r[1]) + py(r[3] + 1)) / 2f - 2, f, 0x3B2414);
        }
        int[] me = data.getIntArray("me");
        if (data.getBoolean("here")) {
            int a = px(me[0]), b = py(me[1]);
            g.fill(a - 2, b - 2, a + 2, b + 2, 0xFF1E2A12);
            g.fill(a - 1, b - 1, a + 1, b + 1, 0xFF6FE06F);
        }
        if (said != null) hint = said;
        fit(g, t("sum", data.getInt("have"), data.getInt("most"), data.getInt("arches"), data.getInt("trophies")), left + 8, top + H - 9, MAP, 0.72f, MUTED);
        works(g, left + MAP + 18, top + 24, W - MAP - 26, mx, my);
    }

    // ------------------------------------------------------------------ what stands there or shall stand there

    private void works(GuiGraphics g, int x, int y, int w, int mx, int my) {
        CompoundTag q = place();
        if (q == null) return;
        boolean here = data.getBoolean("here");
        if (q.contains("work")) {
            Component name = t("work." + q.getString("work"));
            g.drawString(font, name.copy().withStyle(ChatFormatting.BOLD), x, y + 2, 0x7A1712, false);
            g.fill(x, y + 12, x + w, y + 13, GOLD);
            lines(g, t(q.getBoolean("built") ? "stands" : "soon", q.getString("owner")), x, y + 18, w, 0.85f, INK, 3);
            stone(g, q.getString("lines"), x, y + 46, w);
            if (q.getBoolean("mine")) button(g, t(sure ? "remove.sure" : "remove"), x, top + H - 26, w, 17, here, sure, mx, my, sure ? "remove " + at : null, () -> sure = !sure, here ? t("remove.hint") : t("far"));
            return;
        }
        ListTag l = data.getList("works", Tag.TAG_COMPOUND);
        CompoundTag now = l.getCompound(0);
        for (int k = 0; k < l.size(); k++) {
            CompoundTag c = l.getCompound(k);
            String id = c.getString("id");
            int cy = y + k * 28;
            boolean chosen = id.equals(work);
            if (chosen) now = c;
            field(g, x, cy, w, 26, true, mx, my, null, () -> { work = id; sure = false; }, t("work." + id + ".hint"));
            if (chosen) { g.fill(x + 1, cy + 1, x + w - 1, cy + 25, OVER); g.renderOutline(x, cy, w, 26, CRIMSON); }
            fit(g, t("work." + id), x + 6, cy + 4, w - 70, 0.95f, INK);
            Component price = Component.translatable("rebuildrome.ludus.purse", c.getInt("price"));
            text(g, price, x + w - 6 - font.width(price) * 0.85f, cy + 5, 0.85f, 0x8A6A12);
            String missing = why(q, c);
            fit(g, missing.isEmpty() ? t("work." + id + ".gives") : t(missing), x + 6, cy + 15, w - 12, 0.75f, missing.isEmpty() ? MUTED : RED);
        }
        y += l.size() * 28 + 3;
        stone(g, now.getString("lines"), x, y, w);
        y += 52;
        int envy = now.getInt("envy");
        if (envy > 0) lines(g, t("envy.hint", envy), x, y, w, 0.75f, RED, 2);
        String missing = why(q, now);
        boolean rich = minecraft.player.getAbilities().instabuild || data.getInt("denarii") >= now.getInt("price");
        button(g, t("set"), x, top + H - 26, w, 17, here && missing.isEmpty() && rich, false, mx, my, "set " + at + " " + now.getString("id"), null, !here ? t("far") : !missing.isEmpty() ? t(missing) : !rich ? t("no_money") : t("set.hint"));
    }

    private static String why(CompoundTag place, CompoundTag c) { return c.getInt("room") > place.getInt("room") ? "narrow." + c.getInt("room") : c.getString("missing"); }

    /** As it will be read on the stone. */
    private void stone(GuiGraphics g, String lines, int x, int y, int w) {
        String[] s = lines.split("\n");
        g.fill(x, y, x + w, y + 48, STONE_EDGE);
        g.fill(x + 2, y + 2, x + w - 2, y + 46, STONE);
        float[] size = {0.75f, 1.6f, 0.75f};
        int[] at = {6, 17, 35};
        for (int k = 0; k < Math.min(3, s.length); k++) {
            Component c = Component.literal(s[k]);
            float f = Math.min(size[k], (w - 12f) / font.width(c));
            text(g, c, x + (w - font.width(c) * f) / 2, y + at[k] + (size[k] - f) * 4, f, LETTER);
        }
    }
}
