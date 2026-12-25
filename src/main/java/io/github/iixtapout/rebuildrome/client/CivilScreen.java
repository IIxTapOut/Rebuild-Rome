package io.github.iixtapout.rebuildrome.client;

import io.github.iixtapout.rebuildrome.rome.civil.CivilRules;
import io.github.iixtapout.rebuildrome.rome.civil.CivilRules.Side;
import io.github.iixtapout.rebuildrome.rome.civil.General;
import io.github.iixtapout.rebuildrome.senate.SenateRules.Party;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/** The generals of Rome and where they stand; in the war also how it goes, for an emperor what he rules with. */
public final class CivilScreen extends ParchmentScreen {
    private static final int W = 412, H = 246, LIST = 148, ROW = 43;
    private static final int YOURS = 0xFF4C8A3E, WAITS = 0xFFC9A43A, ROME = 0xFFA8342A;

    private CompoundTag data;
    private String pick = General.VARRO.id();
    private final Portrait portrait = new Portrait();

    private CivilScreen(CompoundTag data) {
        super(t("title"), W, H);
        this.data = data;
    }

    public static void show(CompoundTag data) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof CivilScreen s) s.data = data; else mc.setScreen(new CivilScreen(data));
    }

    /** Chooses a general (test console). */
    public static void devPick(String id) { if (Minecraft.getInstance().screen instanceof CivilScreen s) s.pick = id; }

    private static MutableComponent t(String key, Object... args) { return Component.translatable("rebuildrome.civil." + key, args); }

    @Override void send(String command) { act(command); }

    private boolean war() { return data.getBoolean("on"); }
    private boolean emperor() { return data.getBoolean("emperor"); }

    @Override Component head() { return t(war() ? "title.war" : emperor() ? "title.empire" : "title"); }

    @Override Component corner() { return Component.translatable("rebuildrome.senate.purse", data.getInt("denarii")); }

    /** The same on parchment: gold cannot be read there. */
    private static int ink(Side s) { return s == Side.YOURS ? GREEN : s == Side.ROME ? RED : 0x8A6A12; }

    private static int colour(Side s) { return s == Side.YOURS ? YOURS : s == Side.ROME ? ROME : WAITS; }

    private CompoundTag chosen() {
        ListTag l = data.getList("generals", Tag.TAG_COMPOUND);
        for (int k = 0; k < l.size(); k++) if (l.getCompound(k).getString("id").equals(pick)) return l.getCompound(k);
        return l.getCompound(0);
    }

    @Override
    void page(GuiGraphics g, int mx, int my) {
        generals(g, mx, my);
        int x = left + LIST + 14, w = W - LIST - 20, y = top + 25;
        y = emperor() ? empire(g, x, y, w, mx, my) : balance(g, x, y, w, mx, my);
        one(g, chosen(), x, y, w, mx, my);
    }

    // ------------------------------------------------------------------ all five

    private void generals(GuiGraphics g, int mx, int my) {
        ListTag l = data.getList("generals", Tag.TAG_COMPOUND);
        for (int k = 0; k < l.size(); k++) {
            CompoundTag c = l.getCompound(k);
            General who = General.of(c.getString("id"));
            int x = left + 6, y = top + 24 + k * (ROW + 1);
            boolean now = c.getString("id").equals(pick);
            field(g, x, y, LIST, ROW - 1, true, mx, my, null, () -> pick = who.id(), null);
            if (now) { g.fill(x + 1, y + 1, x + LIST - 1, y + ROW - 2, OVER); g.renderOutline(x, y, LIST, ROW - 1, CRIMSON); }
            portrait.head(g, who.wardrobe, who.face, x + 16, y + 28, 1);
            fit(g, json(c.getString("name")), x + 32, y + 5, LIST - 37, 0.95f, c.getBoolean("rival") ? RED : INK);
            Side s = Side.valueOf(c.getString("side"));
            fit(g, t("men", c.getInt("men")), x + 32, y + 16, 44, 0.8f, MUTED);
            Component word = c.getBoolean("rises") ? t("word.rises") : t("word." + s.name().toLowerCase(java.util.Locale.ROOT) + (c.getBoolean("sure") ? "" : ".maybe"));
            float f = Math.min(0.8f, 62f / Math.max(1, font.width(word)));
            text(g, word, x + LIST - 5 - font.width(word) * f, y + 16, f, ink(s));
            scale(g, x + 32, y + 29, LIST - 38, c.getInt("lean"), s);
        }
    }

    /** From Rome at the left to the player at the right; the marks are where he takes a side. */
    private static void scale(GuiGraphics g, int x, int y, int w, int lean, Side s) {
        g.fill(x, y, x + w, y + 5, EDGE);
        int a = x + w * (100 + CivilRules.AGAINST) / 200, b = x + w * (100 + CivilRules.YOURS) / 200, at = x + w * (100 + lean) / 200;
        g.fill(x, y, a, y + 5, 0xFFD9A79C);
        g.fill(b, y, x + w, y + 5, 0xFFB4C9A0);
        g.renderOutline(x - 1, y - 1, w + 2, 7, BORDER);
        g.fill(at - 1, y - 3, at + 2, y + 8, BORDER);
        g.fill(at, y - 2, at + 1, y + 7, colour(s));
    }

    // ------------------------------------------------------------------ before and during the war

    private int balance(GuiGraphics g, int x, int y, int w, int mx, int my) {
        int[] n = new int[3];
        ListTag l = data.getList("generals", Tag.TAG_COMPOUND);
        for (int k = 0; k < l.size(); k++) n[Side.valueOf(l.getCompound(k).getString("side")).ordinal()] += l.getCompound(k).getInt("men");
        int all = Math.max(1, n[0] + n[1] + n[2]), at = x;
        for (int i = 0; i < 3; i++) {
            int len = i == 2 ? x + w - at : w * n[i] / all;
            g.fill(at, y, at + len, y + 13, colour(Side.values()[i]));
            Component c = Component.literal("" + n[i]);
            if (len > font.width(c) + 4) g.drawString(font, c, at + (len - font.width(c)) / 2, y + 3, 0xFFF6EBCB, true);
            at += len;
        }
        g.renderOutline(x, y, w, 13, BORDER);
        String[] k = {"yours", "waits", "rome"};
        for (int i = 0; i < 3; i++) {
            Component c = t("balance." + k[i]);
            float s = Math.min(0.75f, (w / 3f - 4) / font.width(c));
            text(g, c, i == 0 ? x : i == 1 ? x + (w - font.width(c) * s) / 2 : x + w - font.width(c) * s, y + 16, s, ink(Side.values()[i]));
        }
        y += 27;
        box(g, x, y, w, 66);
        if (!war()) {
            lines(g, t(data.getBoolean("known") ? "peace" : "peace.early", data.getInt("strike"), data.getInt("allies")), x + 6, y + 5, w - 12, 0.85f, INK, 7);
            return y + 71;
        }
        // army, gate, street, forum
        int section = data.getInt("section"), sw = (w - 12) / 4;
        for (int i = 0; i < 4; i++) {
            boolean done = section >= i, now = section == i - 1;
            int sx = x + 6 + i * sw;
            g.fill(sx, y + 6, sx + sw - 4, y + 18, done ? YOURS : now ? ROME : DARK);
            g.renderOutline(sx, y + 6, sw - 4, 12, now ? CRIMSON : EDGE);
            Component c = t("step." + i);
            float s = Math.min(0.8f, (sw - 8f) / font.width(c));
            text(g, c, sx + (sw - 4 - font.width(c) * s) / 2, y + 9.5f, s, done || now ? 0xF6EBCB : MUTED);
        }
        lines(g, json(data.getString("state")), x + 6, y + 23, w - 12, 0.85f, INK, 3);
        fit(g, t("score", data.getInt("won"), data.getInt("lost")), x + 6, y + 54, w - 104, 0.8f, MUTED);
        button(g, t("mercy"), x + w - 94, y + 50, 90, 13, true, false, mx, my, null, () -> net.neoforged.neoforge.network.PacketDistributor.sendToServer(new io.github.iixtapout.rebuildrome.senate.SenateNetwork.Act("")), t("mercy.hint", data.getInt("mercy")));
        return y + 71;
    }

    // ------------------------------------------------------------------ the emperor

    private int empire(GuiGraphics g, int x, int y, int w, int mx, int my) {
        int[] rule = data.getIntArray("rule"), favour = data.getIntArray("favour");
        String[] rows = {"tax", "dole", "pay", "court"};
        Party[] who = {null, Party.POPULARES, Party.MILITARES, Party.OPTIMATES};
        int label = 46, bars = 52, cw = (w - label - bars - 8) / 3;
        for (int i = 0; i < 4; i++) {
            fit(g, t(rows[i]), x, y + 4, label - 3, 0.85f, INK);
            for (int v = 0; v < 3; v++) button(g, t(rows[i] + "." + v), x + label + v * (cw + 2), y, cw, 14, true, rule[i] == v, mx, my, "civil " + rows[i] + " " + v, null,
                    i == 0 ? t("tax.hint", CivilRules.TAX[v]).append(" ").append(t("tax.mood." + v)) : t("spent.hint", CivilRules.SPENT[v]).append(" ").append(t("mood." + v, Component.translatable("rebuildrome.senate.party." + who[i].name().toLowerCase(java.util.Locale.ROOT)))));
            int bx = x + w - bars + 2, bw = bars - 4;
            if (i == 0) {
                int net = data.getInt("net");
                Component c = Component.literal((net >= 0 ? "+" : "−") + Math.abs(net) + " D");
                text(g, c, x + w - font.width(c) * 0.95f, y + 3, 0.95f, net >= 0 ? GREEN : RED);
                if (in(mx, my, bx, y, bw, 14)) hint = t("net.hint");
            } else {
                int f = favour[who[i].ordinal()], mid = bx + bw / 2, to = mid + f * (bw / 2) / 50;
                g.fill(bx, y + 4, bx + bw, y + 10, EDGE);
                g.fill(Math.min(mid, to), y + 4, Math.max(mid, to), y + 10, f >= 0 ? YOURS : ROME);
                g.fill(mid, y + 3, mid + 1, y + 11, BORDER);
                g.renderOutline(bx - 1, y + 3, bw + 2, 8, BORDER);
                if (in(mx, my, bx, y, bw, 14)) hint = Component.translatable("rebuildrome.senate.party." + who[i].name().toLowerCase(java.util.Locale.ROOT)).append(" " + (f > 0 ? "+" : "") + f);
            }
            y += 16;
        }
        int pot = data.getInt("tribute");
        fit(g, Component.translatable("rebuildrome.province.pot", pot), x, y + 4, w - 84, 0.85f, pot > 0 ? INK : MUTED);
        button(g, t("collect"), x + w - 80, y, 80, 14, pot > 0, false, mx, my, "civil collect", null, null);
        y += 18;
        box(g, x, y, w, 26);
        lines(g, json(data.getString("state")), x + 5, y + 5, w - 10, 0.8f, INK, 2);
        return y + 31;
    }

    // ------------------------------------------------------------------ one of them

    private void one(GuiGraphics g, CompoundTag c, int x, int y, int w, int mx, int my) {
        General who = General.of(c.getString("id"));
        g.drawString(font, json(c.getString("name")).copy().withStyle(ChatFormatting.BOLD), x, y, 0x7A1712, false);
        g.fill(x, y + 10, x + w, y + 11, GOLD);
        int room = top + H - 8 - y, ty = lines(g, Component.translatable(who.key("text")), x, y + 14, w, 0.8f, INK, emperor() ? 3 : 4);
        boolean promised = c.getBoolean("promised"), kept = c.getBoolean("kept"), known = data.getBoolean("known"), rises = c.getBoolean("rises"), rival = c.getBoolean("rival");
        MutableComponent want = kept ? t("want.kept") : t(promised ? emperor() ? "want.due" : "want.promised" : "want", json(c.getString("want")), Math.max(0, c.getInt("due")));
        if (rival && !emperor()) want = t("want.rival");
        if (rises) want = t("want.rises");
        lines(g, want, x, ty + 1, w, 0.8f, promised && !kept ? 0x8A6A12 : MUTED, 3);
        int by = y + room - 16, bw = (w - 4) / 2, wait = c.getInt("wait"), price = c.getInt("present");
        boolean coins = data.getInt("denarii") >= price || minecraft.player.getAbilities().instabuild;
        button(g, t("gift", price), x, by, bw, 16, known && wait == 0 && coins && !rises, false, mx, my, "civil gift " + who.id(), null,
                !known ? t("early") : wait > 0 ? t("gift.wait", wait) : t("gift.hint"));
        if (emperor()) { if (promised && !kept) button(g, t("keep"), x + bw + 4, by, bw, 16, c.getBoolean("able"), false, mx, my, "civil keep " + who.id(), null, json(c.getString("want"))); }
        else if (!promised && !kept) button(g, t("promise"), x + bw + 4, by, bw, 16, known && !rival, false, mx, my, "civil promise " + who.id(), null, !known ? t("early") : rival ? t("want.rival") : t("promise.hint", json(c.getString("want"))));
    }
}
