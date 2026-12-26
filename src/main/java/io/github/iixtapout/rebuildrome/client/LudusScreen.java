package io.github.iixtapout.rebuildrome.client;

import io.github.iixtapout.rebuildrome.rome.ludus.LudusRules;
import io.github.iixtapout.rebuildrome.rome.ludus.LudusRules.Craft;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** The player's school of gladiators: his men at the left, at the right one of them, the fights that are offered, or those who look for a school. */
public final class LudusScreen extends ParchmentScreen {
    private static final int W = 418, H = 248, LIST = 130, ROW = 26;
    private static final int[] BARS = {0xFFA8342A, 0xFF4A6E9C, 0xFF8A5CA8, 0xFFC9A43A};

    private CompoundTag data;
    private int pick = -1, offer = -1, tab;
    /** Second man of a pair: his number, −1 = the player himself. */
    private int mate = -1;
    private boolean freeing;
    private final Map<CompoundTag, LivingEntity> bodies = new HashMap<>();

    private LudusScreen(CompoundTag data) {
        super(t("title"), W, H);
        take(data);
    }

    public static void show(CompoundTag data) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof LudusScreen s) s.take(data); else mc.setScreen(new LudusScreen(data));
    }

    /** Page, man and offer (test console). */
    public static void devPage(int tab, int man, int offer, boolean freeing) {
        if (!(Minecraft.getInstance().screen instanceof LudusScreen s)) return;
        s.tab = tab;
        if (man < s.list("men").size() && man >= 0) s.pick = s.list("men").getCompound(man).getInt("id");
        if (offer < s.list("offers").size() && offer >= 0) s.offer = s.list("offers").getCompound(offer).getInt("id");
        s.freeing = freeing;
    }

    private void take(CompoundTag d) {
        data = d;
        if (d.getInt("pick") > 0) { pick = d.getInt("pick"); tab = 0; }
        if (find("men", pick) == null) { pick = list("men").isEmpty() ? -1 : list("men").getCompound(0).getInt("id"); freeing = false; }
        if (find("offers", offer) == null) offer = list("offers").isEmpty() ? -1 : list("offers").getCompound(0).getInt("id");
        if (list("men").isEmpty() && tab == 0) tab = 2;
    }

    private static MutableComponent t(String key, Object... args) { return Component.translatable("rebuildrome.ludus." + key, args); }

    private static Component kind(CompoundTag c) { return Component.translatable("rebuildrome.unit." + c.getString("kind")); }

    private ListTag list(String key) { return data.getList(key, Tag.TAG_COMPOUND); }

    private CompoundTag find(String key, int id) {
        for (Tag x : list(key)) if (((CompoundTag) x).getInt("id") == id) return (CompoundTag) x;
        return null;
    }

    @Override void send(String command) { act("ludus " + command); }

    @Override Component corner() { return Component.translatable("rebuildrome.senate.purse", data.getInt("denarii")); }

    @Override
    void page(GuiGraphics g, int mx, int my) {
        if (data.getInt("stage") < 1) { sale(g, mx, my); return; }
        men(g, mx, my);
        int x = left + LIST + 14, w = W - LIST - 20, y = top + 24, bw = (w - 4) / 3;
        String[] tabs = {"man", "fights", "market"};
        for (int i = 0; i < 3; i++) {
            int n = i;
            button(g, t("tab." + tabs[i]), x + i * (bw + 2), y, bw, 14, i > 0 || !list("men").isEmpty(), tab == i, mx, my, null, () -> { tab = n; freeing = false; }, null);
        }
        y += 19;
        CompoundTag m = find("men", pick);
        if (tab == 0 && m != null) man(g, m, x, y, w, mx, my);
        else if (tab == 1) fights(g, m, x, y, w, mx, my);
        else market(g, x, y, w, mx, my);
    }

    /** Somebody in his gear. */
    private void body(GuiGraphics g, CompoundTag look, int x, int y, int w, int h, int size, float turn) {
        g.fillGradient(x, y, x + w, y + h, 0xFFCBD9D8, 0xFFE9D9AE);
        g.fill(x, y + h - 6, x + w, y + h, 0xFFC9B27C);
        g.renderOutline(x - 1, y - 1, w + 2, h + 2, BORDER);
        LivingEntity e = look.isEmpty() ? null : bodies.computeIfAbsent(look, k -> EntityType.create(k, minecraft.level).filter(LivingEntity.class::isInstance).map(LivingEntity.class::cast).orElse(null));
        if (e != null) InventoryScreen.renderEntityInInventoryFollowsAngle(g, x + 1, y + 1, x + w - 1, y + h + 2, e.getBbHeight() < 1.6f ? size * 2 / 3 : size, 0.06f, turn, 0.05f, e);
    }

    // ------------------------------------------------------------------ before he has one

    private void sale(GuiGraphics g, int mx, int my) {
        ListTag l = list("samples");
        int x = left + 10, y = top + 29, pw = 88, ph = 172;
        for (int k = 0; k < Math.min(2, l.size()); k++) body(g, l.getCompound(k), x + k * (pw + 4), y, pw, ph, 72, k == 0 ? 0.5f : -0.5f);
        int tx = x + 2 * pw + 18, w = left + W - 10 - tx;
        g.drawString(font, t("sale.title").withStyle(ChatFormatting.BOLD), tx, y, 0x7A1712, false);
        g.fill(tx, y + 11, tx + w, y + 12, GOLD);
        int ty = lines(g, t("sale.text"), tx, y + 17, w, 0.85f, INK, 9);
        for (int k = 0; k < 4; k++) ty = lines(g, Component.literal("• ").append(t("sale.point." + k)), tx, ty + 3, w, 0.8f, MUTED, 2);
        int price = data.getInt("price");
        boolean here = data.getBoolean("here"), rich = data.getInt("denarii") >= price || minecraft.player.getAbilities().instabuild;
        button(g, t("sale.buy", price), left + W / 2 - 80, top + H - 32, 160, 18, here && rich, false, mx, my, "buy", null, !here ? t("far") : !rich ? t("no_money") : t("sale.hint"));
    }

    // ------------------------------------------------------------------ all of them

    private void men(GuiGraphics g, int mx, int my) {
        ListTag l = list("men");
        int cells = data.getInt("cells");
        for (int k = 0; k < cells; k++) {
            int x = left + 6, y = top + 24 + k * (ROW + 1);
            if (k >= l.size()) {
                field(g, x, y, LIST, ROW - 1, false, mx, my, null, null, null);
                text(g, t("cell"), x + (LIST - font.width(t("cell")) * 0.8f) / 2, y + 9, 0.8f, FAINT);
                continue;
            }
            CompoundTag c = l.getCompound(k);
            int id = c.getInt("id");
            field(g, x, y, LIST, ROW - 1, true, mx, my, null, () -> { pick = id; freeing = false; if (tab == 2) tab = 0; }, null);
            if (id == pick) { g.fill(x + 1, y + 1, x + LIST - 1, y + ROW - 2, OVER); g.renderOutline(x, y, LIST, ROW - 1, CRIMSON); }
            fit(g, Component.literal(c.getString("name")), x + 5, y + 4, 62, 0.95f, INK);
            Component kind = kind(c);
            float s = Math.min(0.75f, 54f / Math.max(1, font.width(kind)));
            text(g, kind, x + LIST - 5 - font.width(kind) * s, y + 5, s, MUTED);
            int hurt = c.getInt("hurt");
            Component state = hurt > 0 ? t("state.hurt", hurt) : c.getBoolean("tired") ? t("state.tired") : t("grade." + c.getString("grade"));
            fit(g, state, x + 5, y + 15, 62, 0.75f, hurt > 0 ? RED : MUTED);
            // power, guard, show and fame at a glance
            for (int i = 0; i < 4; i++) {
                int v = i < 3 ? c.getInt(Craft.values()[i].id()) : c.getInt("fame"), bx = x + 74 + i * 13;
                g.fill(bx, y + 16, bx + 11, y + 20, EDGE);
                g.fill(bx, y + 16, bx + Math.round(11 * v / 100f), y + 20, BARS[i]);
            }
        }
        int y = top + H - 27, chest = data.getInt("chest");
        box(g, left + 6, y, LIST, 21);
        fit(g, t("chest", chest), left + 11, y + 4, 66, 0.85f, INK);
        fit(g, t("keep", data.getInt("keep")), left + 11, y + 12, 66, 0.7f, MUTED);
        button(g, t("collect"), left + 80, y + 3, 53, 15, chest > 0, false, mx, my, "collect", null, t("collect.hint"));
    }

    // ------------------------------------------------------------------ one of them

    private void man(GuiGraphics g, CompoundTag c, int x, int y, int w, int mx, int my) {
        int id = c.getInt("id"), pw = 74, ph = 104, tx = x + pw + 9, tw = w - pw - 9;
        body(g, c.getCompound("look"), x + 1, y + 1, pw, ph, 44, 0.45f);
        g.drawString(font, Component.literal(c.getString("name")).withStyle(ChatFormatting.BOLD), tx, y, 0x7A1712, false);
        g.fill(tx, y + 10, tx + tw, y + 11, GOLD);
        fit(g, Component.empty().append(kind(c)).append(", ").append(t("grade." + c.getString("grade"))), tx, y + 14, tw, 0.85f, INK);
        String from = c.getString("from");
        fit(g, t(from.isEmpty() ? "from.free" : "from." + from), tx, y + 23, tw, 0.75f, MUTED);
        fit(g, t("record", c.getInt("wins"), c.getInt("losses")), tx, y + 32, tw, 0.75f, MUTED);
        if (in(mx, my, tx, y + 12, tw, 28)) hint = Component.translatable("rebuildrome.ludus.kind." + c.getString("kind"));
        for (int i = 0; i < 4; i++) {
            int by = y + 43 + i * 16, v = i < 3 ? c.getInt(Craft.values()[i].id()) : c.getInt("fame");
            String key = i < 3 ? Craft.values()[i].id() : "fame";
            fit(g, t(key), tx, by + 1, 44, 0.85f, INK);
            int bx = tx + 46, bw = tw - 66;
            g.fill(bx, by, bx + bw, by + 8, EDGE);
            g.fill(bx, by, bx + bw * v / 100, by + 8, BARS[i]);
            if (i < 3) { int cap = bx + bw * c.getInt("most") / 100; if (c.getInt("most") < 100) g.fill(cap, by, bx + bw, by + 8, 0xFFCDBE9A); g.fill(cap - 1, by - 1, cap, by + 9, BORDER); }
            g.renderOutline(bx - 1, by - 1, bw + 2, 10, BORDER);
            text(g, Component.literal("" + v), bx + bw + 5, by + 1, 0.85f, INK);
            if (in(mx, my, tx, by - 2, tw, 14)) hint = i < 3 ? t(key + ".hint").append(" ").append(t("most", c.getInt("most"))) : t("fame.hint");
        }
        y += ph + 8;
        fit(g, t("practises"), x, y + 4, 44, 0.85f, INK);
        int cw = (w - 46 - 4) / 3;
        for (int i = 0; i < 3; i++) button(g, t(Craft.values()[i].id()), x + 46 + i * (cw + 2), y, cw, 15, true, c.getInt("craft") == i, mx, my, "craft " + id + " " + i, null, t("practise.hint"));
        y += 20;
        boolean games = c.getBoolean("games");
        button(g, t(games ? "games.yes" : "games.no"), x, y, w, 15, true, false, mx, my, "games " + id, null, t("games.hint"));
        int until = data.getInt("until");
        lines(g, data.getBoolean("games") ? t("games.now") : until == 0 ? t("games.today") : until == 1 ? t("games.tomorrow") : t("games.in", until), x, y + 19, w, 0.75f, MUTED, 1);
        y = top + H - 22;
        boolean earned = c.getBoolean("earned"), here = data.getBoolean("here"), busy = data.getBoolean("busy");
        if (freeing && earned) {
            String[] how = {"guard", "teacher", "soldier", "home"};
            int bw = (w - 6) / 4;
            for (int i = 0; i < 4; i++) button(g, t("free." + how[i]), x + i * (bw + 2), y, bw, 16, i > 0 || !data.getBoolean("guard"), false, mx, my, "free " + id + " " + how[i], () -> freeing = false,
                    i == 0 && data.getBoolean("guard") ? t("free.guard.has") : t("free." + how[i] + ".hint", io.github.iixtapout.rebuildrome.retinue.Legend.in("rudiarius", c.getString("kind")).called));
            return;
        }
        int bw = (w - 4) / 2;
        button(g, t("pass", c.getInt("worth")), x, y, bw, 16, here && !busy, false, mx, my, "pass " + id, null, here ? t("pass.hint") : t("far"));
        button(g, t("free"), x + bw + 4, y, bw, 16, here && earned && !busy, false, mx, my, null, () -> freeing = true, !earned ? t("free.not_yet") : here ? t("free.hint") : t("far"));
    }

    // ------------------------------------------------------------------ the fights

    private void fights(GuiGraphics g, CompoundTag m, int x, int y, int w, int mx, int my) {
        ListTag l = list("offers");
        if (l.isEmpty()) { box(g, x, y, w, 40); lines(g, t("offers.none"), x + 6, y + 6, w - 12, 0.85f, INK, 3); return; }
        for (int k = 0; k < l.size(); k++) {
            CompoundTag c = l.getCompound(k);
            int id = c.getInt("id"), cy = y + k * 32;
            field(g, x, cy, w, 30, true, mx, my, null, () -> offer = id, t("terms." + c.getString("terms") + ".hint"));
            if (id == offer) { g.fill(x + 1, cy + 1, x + w - 1, cy + 29, OVER); g.renderOutline(x, cy, w, 30, CRIMSON); }
            fit(g, json(c.getString("school")), x + 5, cy + 5, w - 70, 0.9f, c.getBoolean("rival") ? RED : INK);
            Component purse = t("purse", c.getInt("purse"));
            text(g, purse, x + w - 5 - font.width(purse) * 0.85f, cy + 5, 0.85f, 0x8A6A12);
            MutableComponent what = Component.empty().append(t("terms." + c.getString("terms"))).append(": ");
            ListTag foes = c.getList("foes", Tag.TAG_COMPOUND);
            for (int i = 0; i < foes.size(); i++) {
                CompoundTag f = foes.getCompound(i);
                if (i > 0) what.append(", ");
                what.append(f.getString("name").isEmpty() ? kind(f) : Component.translatable("rebuildrome.arena.fighter", f.getString("name"), kind(f)));
            }
            fit(g, what, x + 5, cy + 17, w - 10, 0.8f, c.getString("terms").equals("last") ? RED : MUTED);
        }
        CompoundTag o = find("offers", offer);
        y += l.size() * 32 + 3;
        if (o == null || m == null) return;
        ListTag foes = o.getList("foes", Tag.TAG_COMPOUND);
        boolean pair = o.getString("terms").equals("pair");
        int ph = 62, pw = 42, mid = x + w / 2;
        CompoundTag second = pair ? find("men", mate) : null;
        if (pair && (second == null || mate == pick)) mate = -1;
        body(g, m.getCompound("look"), x + 1, y + 1, pw, ph, 27, 0.6f);
        if (pair) {
            if (mate > 0) body(g, second.getCompound("look"), x + pw + 5, y + 1, pw, ph, 27, 0.6f);
            else {
                g.fillGradient(x + pw + 5, y + 1, x + 2 * pw + 5, y + 1 + ph, 0xFFCBD9D8, 0xFFE9D9AE);
                g.renderOutline(x + pw + 4, y, pw + 2, ph + 2, BORDER);
                InventoryScreen.renderEntityInInventoryFollowsAngle(g, x + pw + 6, y + 2, x + 2 * pw + 4, y + ph + 2, 27, 0.06f, 0.6f, 0.05f, minecraft.player);
            }
        }
        for (int i = 0; i < foes.size(); i++) body(g, foes.getCompound(i).getCompound("look"), x + w - 1 - (i + 1) * pw - i * 4, y + 1, pw, ph, 27, -0.6f);
        int cx = x + (pair ? 2 : 1) * (pw + 4) + 3, cw = x + w - (foes.size() * (pw + 4)) - 3 - cx, at = -1;
        for (int k = 0; k < list("men").size(); k++) if (list("men").getCompound(k).getInt("id") == pick) at = k;
        boolean self = pair && mate < 0;
        if (self) lines(g, t("odds.self"), cx + 2, y + 8, cw - 4, 0.75f, MUTED, 6);
        else {
            int odds = pair ? (int) Math.round(100 * LudusRules.chance(0.5, (m.getDouble("rate") + second.getDouble("rate")) / (foes.getCompound(0).getDouble("rate") + foes.getCompound(1).getDouble("rate")), 1))
                    : at < o.getIntArray("odds").length ? o.getIntArray("odds")[at] : 50;
            Component big = Component.literal(odds + " %");
            text(g, big, cx + (cw - font.width(big) * 1.4f) / 2, y + 6, 1.4f, odds >= 55 ? GREEN : odds >= 40 ? 0x8A6A12 : RED);
            Component word = t("odds");
            text(g, word, cx + (cw - font.width(word) * 0.75f) / 2, y + 20, 0.75f, MUTED);
            int[] death = o.getIntArray("death");
            if (death.length > at && at >= 0) lines(g, t("odds.death", death[at]), cx + 3, y + 32, cw - 6, 0.75f, RED, 4);
        }
        y += ph + 6;
        if (pair) button(g, mate < 0 ? t("mate.self") : t("mate", Component.literal(second.getString("name"))), x, y, w / 2 - 2, 14, true, false, mx, my, null, this::nextMate, t("mate.hint"));
        else fit(g, t("sends", Component.literal(m.getString("name"))), x, y + 4, w / 2 - 4, 0.8f, MUTED);
        Component why = m.getInt("hurt") > 0 || second != null && second.getInt("hurt") > 0 ? t("is_hurt", (m.getInt("hurt") > 0 ? m : second).getString("name"))
                : m.getBoolean("tired") || second != null && second.getBoolean("tired") ? t("is_tired", (m.getBoolean("tired") ? m : second).getString("name"))
                : !data.getBoolean("here") ? t("far") : data.getBoolean("busy") || data.getBoolean("games") ? t("taken") : data.getBoolean("night") ? t("night") : null;
        button(g, t("fight"), mid + 2, y, w / 2 - 2, 14, why == null, false, mx, my, "fight " + offer + " " + pick + (pair ? " " + (mate < 0 ? "me" : mate) : ""), null, why != null ? why : t(self ? "fight.hint.self" : "fight.hint"));
    }

    private void nextMate() {
        ListTag l = list("men");
        int at = -1;
        for (int k = 0; k < l.size(); k++) if (l.getCompound(k).getInt("id") == mate) at = k;
        do at++; while (at < l.size() && l.getCompound(at).getInt("id") == pick);
        mate = at >= l.size() ? -1 : l.getCompound(at).getInt("id");
    }

    // ------------------------------------------------------------------ those who look for a school

    private void market(GuiGraphics g, int x, int y, int w, int mx, int my) {
        ListTag l = list("market");
        boolean here = data.getBoolean("here"), room = list("men").size() < data.getInt("cells"), free = minecraft.player.getAbilities().instabuild;
        for (int k = 0; k < 3; k++) {
            int cy = y + k * 37;
            field(g, x, cy, w, 35, false, mx, my, null, null, null);
            if (k >= l.size()) { text(g, t("market.gone"), x + 8, cy + 14, 0.8f, FAINT); continue; }
            CompoundTag c = l.getCompound(k);
            body(g, c.getCompound("look"), x + 3, cy + 3, 27, 29, 15, 0.5f);
            fit(g, Component.literal(c.getString("name")).append(", ").append(kind(c)), x + 36, cy + 4, 118, 0.85f, INK);
            String from = c.getString("from");
            fit(g, t(from.isEmpty() ? "from.free" : "from." + from), x + 36, cy + 14, 118, 0.7f, MUTED);
            fit(g, t("talent." + c.getInt("talent")), x + 36, cy + 24, 118, 0.7f, c.getInt("talent") > 1 ? GREEN : MUTED);
            for (int i = 0; i < 3; i++) {
                int v = c.getInt(Craft.values()[i].id()), bx = x + 158, by = cy + 6 + i * 9;
                g.fill(bx, by, bx + 34, by + 5, EDGE);
                g.fill(bx, by, bx + 34 * v / 100, by + 5, BARS[i]);
                if (in(mx, my, bx - 1, by - 2, 36, 9)) hint = Component.empty().append(t(Craft.values()[i].id())).append(": " + v);
            }
            int price = c.getInt("price");
            boolean rich = free || data.getInt("denarii") >= price;
            button(g, t("sign", price), x + w - 64, cy + 9, 60, 17, here && room && rich, false, mx, my, "sign " + c.getInt("id"), null, !here ? t("far") : !room ? t("full") : !rich ? t("no_money") : t("sign.hint"));
        }
        y += 113;
        ListTag q = list("captives");
        if (q.isEmpty()) { fit(g, t("captives.none"), x, y + 3, w, 0.75f, MUTED); y += 14; }
        for (int k = 0; k < Math.min(2, q.size()); k++) {
            CompoundTag c = q.getCompound(k);
            Component unit = Component.translatable("rebuildrome.unit." + c.getString("unit"));
            fit(g, t("captive", c.getString("name").isEmpty() ? unit : Component.literal(c.getString("name")).append(", ").append(unit), t("from." + c.getString("culture"))), x, y + 4, w - 70, 0.75f, INK);
            button(g, t("captive.take"), x + w - 64, y, 60, 13, here && room, false, mx, my, "captive " + c.getInt("colony") + " " + c.getString("id"), null, !here ? t("far") : !room ? t("full") : t("captive.hint"));
            y += 15;
        }
        y = top + H - 50;
        box(g, x, y, w, 44);
        int build = data.getInt("build");
        fit(g, t("house", data.getInt("stage"), list("men").size(), data.getInt("cells")), x + 6, y + 6, w - 116, 0.85f, INK);
        String teacher = data.getString("teacher");
        fit(g, teacher.isEmpty() ? t("teacher.none") : t("teacher.is", teacher, Math.round(data.getDouble("lessons") * 30)), x + 6, y + 18, w - 12, 0.75f, MUTED);
        fit(g, t("glory", data.getInt("wins"), data.getInt("freed")), x + 6, y + 30, w - 12, 0.75f, MUTED);
        if (build > 0) button(g, t("build", build), x + w - 106, y + 3, 102, 14, here && (free || data.getInt("denarii") >= build), false, mx, my, "build", null, here ? t("build.hint", LudusRules.cells(data.getInt("stage") + 1)) : t("far"));
    }
}
