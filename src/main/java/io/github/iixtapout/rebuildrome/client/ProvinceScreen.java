package io.github.iixtapout.rebuildrome.client;

import io.github.iixtapout.rebuildrome.diplomacy.province.ProvinceRules;
import io.github.iixtapout.rebuildrome.diplomacy.province.ProvinceRules.Tax;
import io.github.iixtapout.rebuildrome.diplomacy.province.ProvinceRules.Watch;
import io.github.iixtapout.rebuildrome.rome.figures.Figure;
import io.github.iixtapout.rebuildrome.rome.life.RomeNetwork;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** The provinces of the player: all of them at the left, how the chosen one is governed at the right. */
public final class ProvinceScreen extends Screen {
    private static final int BORDER = 0xFF3B2414, GOLD = 0xFFC9A43A, PARCHMENT = 0xFFEFE2C0, DARK = 0xFFE2D1A6, LIGHT = 0xFFF6EBCB, OFF = 0xFFE9DCB8, OVER = 0xFFF3DC96, EDGE = 0xFFBFAF8A, CRIMSON = 0xFF7A1712,
            INK = 0x3B2414, MUTED = 0x7A6446, FAINT = 0xAE9C78, GREEN = 0x2E6B1F, RED = 0xA01E14;
    private static final int W = 408, H = 244, LIST = 122, ROW = 27, SHOWN = 6;

    private CompoundTag data;
    private int left, top, first;
    private UUID pick;
    /** The senators are shown instead of the works. */
    /** The list of senators (test console). */
    public static void devChoose() { if (net.minecraft.client.Minecraft.getInstance().screen instanceof ProvinceScreen q) q.choosing = true; }

    private boolean choosing;
    private final Portrait portrait = new Portrait();
    private record Spot(int x, int y, int w, int h, String command, Runnable own, boolean on) {}
    private final List<Spot> spots = new ArrayList<>();
    private Component hint;

    private ProvinceScreen(CompoundTag data) {
        super(t("title"));
        take(data);
    }

    public static void show(CompoundTag data) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof ProvinceScreen s) s.take(data); else mc.setScreen(new ProvinceScreen(data));
    }

    private void take(CompoundTag d) {
        data = d;
        if (d.hasUUID("pick")) pick = d.getUUID("pick");
        if (chosen() == null) pick = all().isEmpty() ? null : all().getCompound(0).getUUID("id");
        choosing = false;
    }

    private ListTag all() { return data.getList("provinces", Tag.TAG_COMPOUND); }

    private CompoundTag chosen() {
        for (int k = 0; k < all().size(); k++) if (all().getCompound(k).getUUID("id").equals(pick)) return all().getCompound(k);
        return null;
    }

    @Override public boolean isPauseScreen() { return false; }

    private static MutableComponent t(String key, Object... args) { return Component.translatable("rebuildrome.province." + key, args); }

    private Component json(String s) { return s.isEmpty() ? Component.empty() : Component.Serializer.fromJson(s, minecraft.level.registryAccess()); }

    @Override
    protected void init() {
        left = (width - W) / 2;
        top = Math.max(4, (height - H) / 2);
    }

    // ------------------------------------------------------------------ mouse and small things

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        for (Spot s : spots) if (mx >= s.x && my >= s.y && mx < s.x + s.w && my < s.y + s.h) {
            minecraft.getSoundManager().play(s.on ? SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.1f) : SimpleSoundInstance.forUI(SoundEvents.VILLAGER_NO, 1f));
            if (s.on && s.own != null) s.own.run();
            if (s.on && s.command != null) PacketDistributor.sendToServer(new RomeNetwork.Act(s.command));
            return true;
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double dx, double dy) {
        first = Math.clamp(first - (int) Math.signum(dy), 0, Math.max(0, all().size() - SHOWN));
        return true;
    }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float partial) {
        renderTransparentBackground(g);
        g.fill(left - 4, top - 4, left + W + 4, top + H + 4, BORDER);
        g.fill(left - 2, top - 2, left + W + 2, top + H + 2, GOLD);
        g.fill(left, top, left + W, top + H, PARCHMENT);
        g.fill(left, top, left + W, top + 19, CRIMSON);
        g.fill(left, top + 18, left + W, top + 19, GOLD);
    }

    private boolean field(GuiGraphics g, int x, int y, int w, int h, boolean on, int mx, int my, String command, Runnable own, Component tip) {
        boolean in = mx >= x && my >= y && mx < x + w && my < y + h, over = on && in;
        g.fill(x, y, x + w, y + h, over ? OVER : on ? DARK : OFF);
        g.renderOutline(x, y, w, h, over ? CRIMSON : on ? GOLD : 0xFFD2C49E);
        spots.add(new Spot(x, y, w, h, command, own, on));
        if (in && tip != null) hint = tip;
        return over;
    }

    /** @param chosen it is what is set now */
    private void button(GuiGraphics g, Component label, int x, int y, int w, int h, boolean on, boolean chosen, int mx, int my, String command, Runnable own, Component tip) {
        field(g, x, y, w, h, on, mx, my, command, own, tip);
        if (chosen) { g.fill(x, y, x + w, y + h, CRIMSON); g.renderOutline(x, y, w, h, GOLD); }
        float s = Math.min(0.9f, (w - 6f) / Math.max(1, font.width(label)));
        text(g, label, x + (w - font.width(label) * s) / 2, y + (h - 8 * s) / 2 + 0.5f, s, chosen ? 0xF6E3A8 : on ? INK : FAINT);
    }

    private void text(GuiGraphics g, Component c, float x, float y, float s, int colour) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(s, s, 1);
        g.drawString(font, c, 0, 0, colour, false);
        g.pose().popPose();
    }

    private void fit(GuiGraphics g, Component c, int x, int y, int most, float size, int colour) { text(g, c, x, y, Math.min(size, most / (float) Math.max(1, font.width(c))), colour); }

    private int lines(GuiGraphics g, Component c, int x, int y, int w, float s, int colour, int most) {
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

    private static int colour(double unrest) { return unrest >= ProvinceRules.REVOLT ? 0xFF8E1410 : unrest >= ProvinceRules.WARNING ? 0xFFC0392B : unrest >= 50 ? 0xFFD08A2C : unrest >= 30 ? 0xFFC9A43A : 0xFF4C9A48; }

    private static void bar(GuiGraphics g, double value, int x, int y, int w, int h, int colour) {
        g.fill(x, y, x + w, y + h, EDGE);
        g.fill(x, y, x + (int) Math.round(w * value / 100), y + h, colour);
        g.renderOutline(x - 1, y - 1, w + 2, h + 2, BORDER);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        super.render(g, mx, my, partial);
        spots.clear();
        hint = null;
        g.drawString(font, title.copy().withStyle(ChatFormatting.BOLD), left + 8, top + 6, 0xFFE8C766, true);
        Component purse = Component.translatable("rebuildrome.senate.purse", data.getInt("denarii"));
        g.drawString(font, purse, left + W - 8 - font.width(purse), top + 6, 0xFFF6E3A8, true);
        list(g, mx, my);
        CompoundTag c = chosen();
        if (c == null) lines(g, t("none"), left + LIST + 16, top + 30, W - LIST - 30, 1, MUTED, 9);
        else one(g, c, mx, my);
        if (hint != null) g.renderTooltip(font, hint.getString().contains("\n") ? split(hint) : font.split(hint, 210), mx, my);
    }

    /** Reasons come line by line with their colours. */
    private List<net.minecraft.util.FormattedCharSequence> split(Component c) {
        return font.getSplitter().splitLines(c, 230, net.minecraft.network.chat.Style.EMPTY).stream().map(net.minecraft.locale.Language.getInstance()::getVisualOrder).toList();
    }

    // ------------------------------------------------------------------ all of them

    private void list(GuiGraphics g, int mx, int my) {
        int x = left + 6, y = top + 24;
        ListTag l = all();
        for (int k = first; k < Math.min(l.size(), first + SHOWN); k++) {
            CompoundTag c = l.getCompound(k);
            UUID id = c.getUUID("id");
            boolean now = id.equals(pick);
            field(g, x, y, LIST, ROW - 2, true, mx, my, null, () -> { pick = id; choosing = false; }, null);
            if (now) { g.fill(x + 1, y + 1, x + LIST - 1, y + ROW - 3, OVER); g.renderOutline(x, y, LIST, ROW - 2, CRIMSON); }
            boolean roman = c.getDouble("loyalty") >= ProvinceRules.CIVITAS;
            fit(g, Component.literal((c.getBoolean("capital") ? "♛ " : "") + c.getString("name")).withStyle(roman ? ChatFormatting.BOLD : ChatFormatting.RESET), x + 5, y + 4, LIST - 40, 1, INK);
            int net = c.getInt("income") - c.getInt("pay");
            Component coins = Component.literal((net >= 0 ? "+" : "−") + Math.abs(net) + " D");
            text(g, coins, x + LIST - 5 - font.width(coins) * 0.85f, y + 5, 0.85f, net >= 0 ? GREEN : RED);
            bar(g, c.getDouble("unrest"), x + 6, y + 17, LIST - 12, 4, colour(c.getDouble("unrest")));
            y += ROW;
        }
        if (l.size() > SHOWN) fit(g, t("scroll", l.size()), x + 2, y + 1, LIST - 4, 0.75f, FAINT);
        int by = top + H - 44, pot = data.getInt("tribute");
        fit(g, t("pot", pot), x + 2, by, LIST - 4, 0.9f, pot > 0 ? INK : MUTED);
        button(g, t("collect"), x, by + 12, LIST, 17, pot > 0, false, mx, my, "province collect", null, t("collect.hint"));
    }

    // ------------------------------------------------------------------ one of them

    private void one(GuiGraphics g, CompoundTag c, int mx, int my) {
        int x = left + LIST + 13, w = W - LIST - 19, y = top + 24;
        String id = "province " + c.getUUID("id") + " ";
        double unrest = c.getDouble("unrest"), heading = c.getDouble("heading"), loyalty = c.getDouble("loyalty");
        boolean roman = loyalty >= ProvinceRules.CIVITAS;
        g.drawString(font, Component.literal(c.getString("name")).withStyle(ChatFormatting.BOLD), x, y, 0x7A1712, false);
        Component who = t(roman ? "who.roman" : "who", Component.translatable("rebuildrome.culture." + c.getString("culture")), c.getInt("far"));
        fit(g, who, x + w - (int) Math.min(150, font.width(who) * 0.8f), y + 1, 150, 0.8f, roman ? GREEN : MUTED);
        g.fill(x, y + 10, x + w, y + 11, GOLD);
        // the mood
        int bx = x + 48, bw = w - 48 - 78;
        fit(g, t("unrest"), x, y + 16, 46, 0.9f, INK);
        bar(g, unrest, bx, y + 16, bw, 7, colour(unrest));
        for (int m : new int[]{ProvinceRules.WARNING, ProvinceRules.REVOLT}) g.fill(bx + bw * m / 100, y + 14, bx + bw * m / 100 + 1, y + 25, CRIMSON);
        int to = bx + (int) Math.round(bw * heading / 100);
        g.fill(to - 1, y + 24, to + 2, y + 26, BORDER);
        g.fill(to, y + 22, to + 1, y + 24, BORDER);
        fit(g, t(Math.abs(heading - unrest) < 3 ? "stays" : heading > unrest ? "rises" : "falls", Math.round(unrest), Math.round(heading)), bx + bw + 6, y + 16, 72, 0.85f, heading >= ProvinceRules.WARNING ? RED : heading < unrest ? GREEN : INK);
        if (mx >= x && mx < x + w && my >= y + 13 && my < y + 27) hint = json(c.getString("reasons"));
        fit(g, t("loyalty"), x, y + 30, 46, 0.9f, INK);
        bar(g, loyalty, bx, y + 30, bw, 7, 0xFF6A7FB0);
        fit(g, roman ? t("citizens") : Component.literal(Math.round(loyalty) + " / 100"), bx + bw + 6, y + 30, 72, 0.85f, roman ? GREEN : INK);
        if (mx >= x && mx < x + w && my >= y + 28 && my < y + 40) hint = t("loyalty.hint");
        // taxes, soldiers, what they pay in
        int cy = y + 44, cw = (w - 48 - 6) / 3;
        fit(g, t("tax"), x, cy + 4, 46, 0.9f, INK);
        for (Tax q : Tax.values()) button(g, t("tax." + q.id()), bx + q.ordinal() * (cw + 3), cy, cw, 15, true, q.id().equals(c.getString("tax")), mx, my, id + "tax " + q.id(), null, t("tax." + q.id() + ".hint"));
        cy += 18;
        fit(g, t("watch"), x, cy + 4, 46, 0.9f, INK);
        for (Watch q : Watch.values()) button(g, t("watch." + q.id()), bx + q.ordinal() * (cw + 3), cy, cw, 15, true, q.id().equals(c.getString("watch")), mx, my, id + "watch " + q.id(), null, t("watch." + q.id() + ".hint", q.pay));
        cy += 18;
        fit(g, t("kind"), x, cy + 4, 46, 0.9f, INK);
        boolean kind = c.getBoolean("kind"), trade = data.getBoolean("trade");
        button(g, t("kind.coins"), bx, cy, cw, 15, true, !kind, mx, my, kind ? id + "kind" : null, null, null);
        button(g, t("kind.goods"), bx + cw + 3, cy, cw, 15, trade, kind, mx, my, kind ? null : id + "kind", null, t("kind.goods.hint", json(c.getString("goods"))));
        int in = c.getInt("income"), pay = c.getInt("pay");
        fit(g, t("day", in - pay), bx + 2 * (cw + 3) + 2, cy + 4, cw - 2, 0.85f, in >= pay ? GREEN : RED);
        cy += 21;
        if (choosing) { senators(g, id, x, cy, w, mx, my); return; }
        governor(g, c, id, x, cy, w, mx, my);
        works(g, c, id, x, cy + 41, w, mx, my);
    }

    private void governor(GuiGraphics g, CompoundTag c, String id, int x, int y, int w, int mx, int my) {
        Figure f = Figure.of(c.getString("governor"));
        boolean senate = !data.getList("men", Tag.TAG_COMPOUND).isEmpty();
        g.fill(x, y, x + w, y + 37, LIGHT);
        g.renderOutline(x, y, w, 37, EDGE);
        if (f != null) portrait.head(g, f, x + 15, y + 29, 1);
        int tx = x + (f == null ? 7 : 31), tw = w - 100 - (tx - x);
        fit(g, f == null ? t("nobody") : t("governor", Component.translatable(f.key("short"))).withStyle(ChatFormatting.BOLD), tx, y + 5, tw, 1, f == null ? RED : INK);
        lines(g, f == null ? t(senate ? "nobody.hint" : "nobody.senate") : t("style." + f.id()), tx, y + 16, tw, 0.8f, MUTED, 2);
        if (!senate) return;
        button(g, t(f == null ? "appoint" : "change"), x + w - 92, y + (f == null ? 10 : 3), 88, 15, true, false, mx, my, null, () -> choosing = true, null);
        if (f != null) button(g, t("recall"), x + w - 92, y + 20, 88, 14, true, false, mx, my, id + "governor none", null, t("recall.hint"));
    }

    private void senators(GuiGraphics g, String id, int x, int y, int w, int mx, int my) {
        ListTag l = data.getList("men", Tag.TAG_COMPOUND);
        int cw = (w - 5) / 2, ch = 31;
        for (int k = 0; k < l.size(); k++) {
            CompoundTag c = l.getCompound(k);
            Figure f = Figure.of(c.getString("id"));
            String no = c.getString("no");
            int cx = x + k % 2 * (cw + 5), cy = y + k / 2 * (ch + 2);
            boolean on = no.isEmpty(), rival = c.getBoolean("rival");
            field(g, cx, cy, cw, ch, on, mx, my, id + "governor " + f.id(), null, on ? rival ? t("rival.hint") : t("goes.hint") : t("no." + no, c.getString("in")));
            portrait.head(g, f, cx + 13, cy + 24, on ? 1 : 0.5f);
            fit(g, Component.translatable(f.key("short")), cx + 27, cy + 3, cw - 31, 0.9f, rival ? RED : on ? INK : FAINT);
            lines(g, t("style." + f.id()), cx + 27, cy + 13, cw - 31, 0.72f, on ? MUTED : FAINT, 2);
        }
        button(g, t("back"), x + w - 70, top + H - 21, 70, 14, true, false, mx, my, null, () -> choosing = false, null);
    }

    private static ItemStack icon(String work) {
        return new ItemStack(switch (work) { case "road" -> Items.COBBLESTONE; case "temple" -> Items.CANDLE; case "market" -> Items.BARREL; case "baths" -> Items.WATER_BUCKET; default -> Items.STONE_BRICKS; });
    }

    private void works(GuiGraphics g, CompoundTag c, String id, int x, int y, int w, int mx, int my) {
        ListTag l = c.getList("works", Tag.TAG_COMPOUND);
        boolean busy = false;
        for (int k = 0; k < l.size(); k++) busy |= l.getCompound(k).getString("state").equals("building");
        int cw = (w - (l.size() - 1) * 3) / l.size(), ch = top + H - 7 - y;
        for (int k = 0; k < l.size(); k++) {
            CompoundTag b = l.getCompound(k);
            String name = b.getString("id"), state = b.getString("state");
            boolean done = state.equals("done"), building = state.equals("building"), on = !done && !building && !busy && b.getBoolean("have");
            int cx = x + k * (cw + 3);
            Component tip = done ? t("work." + name + ".hint") : building ? t("work.left", b.getInt("left")) : t("work.cost", t("work." + name + ".hint"), b.getInt("price"), json(b.getString("need")), b.getInt("days"));
            field(g, cx, y, cw, ch, on, mx, my, id + "build " + name, null, tip);
            if (done) { g.fill(cx + 1, y + 1, cx + cw - 1, y + ch - 1, LIGHT); g.renderOutline(cx, y, cw, ch, 0xFF4C9A48); }
            g.renderItem(icon(name), cx + (cw - 16) / 2, y + 4);
            Component n = t("work." + name);
            float s = Math.min(0.85f, (cw - 4f) / font.width(n));
            text(g, n, cx + (cw - font.width(n) * s) / 2, y + 23, s, done ? GREEN : on ? INK : building ? 0x8A6A12 : FAINT);
            Component st = done ? Component.literal("✔") : building ? t("work.days", b.getInt("left")) : Component.literal(b.getInt("price") + " D");
            float q = Math.min(0.8f, (cw - 4f) / font.width(st));
            text(g, st, cx + (cw - font.width(st) * q) / 2, y + 33, q, done ? GREEN : building ? 0x8A6A12 : on ? MUTED : FAINT);
        }
    }
}
