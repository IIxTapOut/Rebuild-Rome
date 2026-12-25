package io.github.iixtapout.rebuildrome.client;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.rome.figures.Figure;
import io.github.iixtapout.rebuildrome.rome.figures.FigureRules;
import io.github.iixtapout.rebuildrome.rome.life.RomeNetwork;
import io.github.iixtapout.rebuildrome.rome.places.PlaceRules;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;

/** Tavern, baths, temple and library of Rome, each under a picture of its own; and all four at a glance. */
public final class PlaceScreen extends Screen {
    private static final int BORDER = 0xFF3B2414, GOLD = 0xFFC9A43A, PARCHMENT = 0xFFEFE2C0, DARK = 0xFFE2D1A6, LIGHT = 0xFFF6EBCB, OFF = 0xFFE9DCB8, OVER = 0xFFF3DC96, EDGE = 0xFFBFAF8A, CRIMSON = 0xFF7A1712,
            INK = 0x3B2414, MUTED = 0x7A6446, FAINT = 0xAE9C78, GREEN = 0x2E6B1F, RED = 0xA01E14;
    private static final int W = 356, PIC_W = 344, PIC_H = 50, BODY = 80;

    private final String kind;
    private CompoundTag data;
    private int left, top, h;
    private final Portrait portrait = new Portrait();
    /** What can be clicked in the picture that is drawn at the moment. */
    private record Spot(int x, int y, int w, int h, String command, Runnable own, boolean on, Component tip) {}
    private final List<Spot> spots = new ArrayList<>();
    /** The god chosen for the sacrifice; which dice to throw again; when they were thrown last. */
    private int god, mask;
    private long thrown;
    private String dice = "";

    private PlaceScreen(String kind, CompoundTag data) {
        super(Component.translatable(kind.isEmpty() ? "rebuildrome.place.list" : "rebuildrome.place." + kind));
        this.kind = kind;
        this.data = data;
        refresh(true);
    }

    public static void show(CompoundTag data) {
        Minecraft mc = Minecraft.getInstance();
        String kind = data.getString("place");
        if (mc.screen instanceof PlaceScreen s && s.kind.equals(kind)) { s.data = data; s.refresh(false); s.init(); }
        else mc.setScreen(new PlaceScreen(kind, data));
    }

    private void refresh(boolean first) {
        CompoundTag d = data.getCompound("dice");
        String now = d.toString();
        if (!first && !now.equals(dice)) { thrown = System.currentTimeMillis(); if (d.getInt("phase") == 0) mask = 7; }
        dice = now;
        if (!first) return;
        for (int k = 0; k < PlaceRules.God.values().length; k++) if (PlaceRules.God.values()[k].id().equals(data.getString("god"))) god = k;
    }

    @Override public boolean isPauseScreen() { return false; }

    private static MutableComponent t(String key, Object... args) { return Component.translatable("rebuildrome.place." + key, args); }

    private Component json(String s) { return s.isEmpty() ? Component.empty() : Component.Serializer.fromJson(s, minecraft.level.registryAccess()); }

    private static ItemStack stack(String id) { return new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(id))); }

    private static ResourceLocation picture(String id) { return ResourceLocation.fromNamespaceAndPath(RebuildRome.MOD_ID, "textures/gui/place/" + id + ".png"); }

    @Override
    protected void init() {
        h = switch (kind) { case "" -> 24 + 4 * 44 + 26; case "tavern" -> 248; case "baths" -> 246; case "temple" -> 238; default -> BODY + 30 + PlaceRules.Scroll.values().length * 14 + 8; };
        left = (width - W) / 2;
        top = Math.max(4, (height - h) / 2);
    }

    // ------------------------------------------------------------------ frame and mouse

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
    public void renderBackground(GuiGraphics g, int mx, int my, float partial) {
        renderTransparentBackground(g);
        g.fill(left - 4, top - 4, left + W + 4, top + h + 4, BORDER);
        g.fill(left - 2, top - 2, left + W + 2, top + h + 2, GOLD);
        g.fill(left, top, left + W, top + h, PARCHMENT);
        g.fill(left, top, left + W, top + 19, CRIMSON);
        g.fill(left, top + 18, left + W, top + 19, GOLD);
    }

    /** A field one can click: frame, colour under the mouse; returns whether the mouse is on it. */
    private boolean field(GuiGraphics g, int x, int y, int w, int hh, boolean on, int mx, int my, String command, Runnable own, Component tip) {
        boolean in = mx >= x && my >= y && mx < x + w && my < y + hh, over = on && in;
        g.fill(x, y, x + w, y + hh, over ? OVER : on ? DARK : OFF);
        g.renderOutline(x, y, w, hh, over ? CRIMSON : on ? GOLD : 0xFFD2C49E);
        spots.add(new Spot(x, y, w, hh, command, own, on, tip));
        if (in && tip != null) hint = tip;
        return over;
    }

    private Component hint;

    private void button(GuiGraphics g, Component label, int x, int y, int w, int hh, boolean on, int mx, int my, String command, Runnable own, Component tip) {
        field(g, x, y, w, hh, on, mx, my, command, own, tip);
        float s = Math.min(1, (w - 6f) / Math.max(1, font.width(label)));
        text(g, label, x + (w - font.width(label) * s) / 2, y + (hh - 8 * s) / 2 + 0.5f, s, on ? INK : FAINT);
    }

    private void text(GuiGraphics g, Component c, float x, float y, float s, int colour) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(s, s, 1);
        g.drawString(font, c, 0, 0, colour, false);
        g.pose().popPose();
    }

    /** One line that shrinks until it fits. */
    private void fit(GuiGraphics g, Component c, int x, int y, int most, float size, int colour) { text(g, c, x, y, Math.min(size, most / (float) Math.max(1, font.width(c))), colour); }

    private void head(GuiGraphics g, Component c, int x, int y, int w) {
        g.drawString(font, c.copy().withStyle(ChatFormatting.BOLD), x, y, 0x7A1712, false);
        g.fill(x, y + 10, x + w, y + 11, GOLD);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        super.render(g, mx, my, partial);
        spots.clear();
        hint = null;
        g.drawString(font, title.copy().withStyle(ChatFormatting.BOLD), left + 8, top + 6, 0xFFE8C766, true);
        Component purse = Component.translatable("rebuildrome.senate.purse", data.getInt("denarii"));
        g.drawString(font, purse, left + W - 8 - font.width(purse), top + 6, 0xFFF6E3A8, true);
        if (kind.isEmpty()) places(g, mx, my);
        else {
            g.renderOutline(left + 5, top + 23, PIC_W + 2, PIC_H + 2, BORDER);
            g.blit(picture(kind), left + 6, top + 24, 0, 0, PIC_W, PIC_H, PIC_W, PIC_H);
            switch (kind) { case "tavern" -> tavern(g, mx, my); case "baths" -> baths(g, mx, my); case "temple" -> temple(g, mx, my); default -> library(g, mx, my); }
        }
        if (hint != null) g.renderTooltip(font, font.split(hint, 210), mx, my);
    }

    /** What was said last, or what this place is there for. */
    private int words(GuiGraphics g, int y, int lines) {
        Component said = json(data.getString("said"));
        boolean own = !data.getString("said").isEmpty();
        g.fill(left + 6, y, left + W - 6, y + lines * 10 + 5, LIGHT);
        g.renderOutline(left + 6, y, W - 12, lines * 10 + 5, own ? GOLD : EDGE);
        var all = font.split(own ? said.copy().withStyle(ChatFormatting.ITALIC) : t(kind + ".words"), W - 22);
        for (int k = 0; k < Math.min(lines, all.size()); k++) g.drawString(font, all.get(k), left + 11, y + 3 + k * 10, own ? INK : MUTED, false);
        return y + lines * 10 + 9;
    }

    // ------------------------------------------------------------------ all of them

    private void places(GuiGraphics g, int mx, int my) {
        ListTag l = data.getList("places", Tag.TAG_COMPOUND);
        for (int k = 0; k < l.size(); k++) {
            CompoundTag c = l.getCompound(k);
            String id = c.getString("id");
            int x = left + 6, y = top + 24 + k * 44;
            boolean near = c.getBoolean("near"), there = c.contains("far");
            boolean over = field(g, x, y, W - 12, 41, there, mx, my, near ? "place " + id : null, near ? null : this::onClose, near || !there ? null : t("list.far"));
            int from = switch (id) { case "tavern" -> 14; case "baths" -> 60; case "temple" -> 124; default -> 8; };
            g.renderOutline(x + 3, y + 3, 98, 36, BORDER);
            g.enableScissor(x + 4, y + 4, x + 100, y + 38);
            g.blit(picture(id), x + 4, y - (id.equals("temple") ? 1 : 6), from, 0, 96, PIC_H, PIC_W, PIC_H);
            g.disableScissor();
            g.drawString(font, t(id).withStyle(ChatFormatting.BOLD), x + 107, y + 5, over ? 0x7A1712 : INK, false);
            Component where = !there ? t("none") : near ? t("here") : t("far", c.getInt("far"), json(c.getString("way")));
            fit(g, where, x + W - 18 - (int) (font.width(where) * 0.8f), y + 6, 200, 0.8f, near ? GREEN : MUTED);
            int ty = y + 18;
            for (var line : font.split(json(c.getString("now")), (int) ((W - 130) / 0.85f))) {
                g.pose().pushPose();
                g.pose().translate(x + 107, ty, 0);
                g.pose().scale(0.85f, 0.85f, 1);
                g.drawString(font, line, 0, 0, MUTED, false);
                g.pose().popPose();
                ty += 9;
            }
        }
        Component boons = json(data.getString("boons"));
        boolean none = boons.getString().isEmpty();
        int y = top + h - 24;
        fit(g, none ? t("list.none") : t("list.boons", boons), left + 8, y + 2, W - 16, 0.85f, none ? MUTED : GREEN);
        fit(g, t(data.getBoolean("here") ? "list.hint" : "list.away"), left + 8, y + 13, W - 16, 0.8f, FAINT);
    }

    // ------------------------------------------------------------------ the tavern

    private void tavern(GuiGraphics g, int mx, int my) {
        int y = words(g, top + BODY, 2), x = left + 6, w = 184;
        int money = minecraft.player.getAbilities().instabuild ? 9999 : data.getInt("denarii");
        head(g, t("tavern.rumours"), x, y, w);
        ListTag l = data.getList("rumours", Tag.TAG_COMPOUND);
        int ry = y + 15;
        for (int k = 0; k < l.size(); k++) {
            CompoundTag c = l.getCompound(k);
            boolean known = c.getBoolean("known"), on = !known && money >= c.getInt("price");
            field(g, x, ry, w, 17, on, mx, my, "place tavern rumour " + c.getString("id"), null, known ? t("tavern.known") : null);
            fit(g, json(c.getString("label")), x + 5, ry + 5, w - 40, 0.85f, on ? INK : FAINT);
            Component price = known ? Component.literal("✔") : Component.literal(String.valueOf(c.getInt("price")));
            g.drawString(font, price, x + w - (known ? 8 : 19) - font.width(price), ry + 5, known ? GREEN : on ? INK : FAINT, false);
            if (!known) coin(g, x + w - 16, ry + 3);
            ry += 19;
        }
        if (l.isEmpty()) { fit(g, t("tavern.quiet"), x + 2, ry + 4, w - 4, 0.85f, MUTED); ry += 19; }
        int by = top + h - 44;
        boolean treated = data.getBoolean("treated");
        button(g, t("tavern.round", data.getInt("round")), x, by, w, 17, !treated && money >= data.getInt("round"), mx, my, "place tavern round", null, t(treated ? "tavern.round.done" : "tavern.round.hint"));
        if (data.getBoolean("experts")) button(g, t("tavern.experts"), x, by + 20, w, 17, true, mx, my, "place tavern experts", null, t("tavern.experts.hint"));
        dice(g, left + w + 14, y, W - w - 20, mx, my, money);
    }

    private void coin(GuiGraphics g, int x, int y) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(0.7f, 0.7f, 1);
        g.renderItem(stack("rebuildrome:denarius"), 0, 0);
        g.pose().popPose();
    }

    private void dice(GuiGraphics g, int x, int y, int w, int mx, int my, int money) {
        head(g, t("dice"), x, y, w);
        CompoundTag d = data.getCompound("dice");
        int games = data.getInt("games"), low = top + h - 8;
        boolean playing = data.contains("dice"), choose = playing && d.getInt("phase") == 0;
        if (playing) {
            int[] mine = d.getIntArray("mine"), his = d.getIntArray("his");
            float roll = Mth.clamp((System.currentTimeMillis() - thrown) / 700f, 0, 1);
            fit(g, json(d.getString("who")), x, y + 15, w, 0.85f, MUTED);
            int turn = d.getInt("turn"), cx = x + (w - 3 * 28 + 6) / 2;
            for (int k = 0; k < 3; k++) die(g, cx + k * 28, y + 25, choose ? 0 : his[k], roll, !choose && (turn >> 3 + k & 1) == 1, false, false);
            fit(g, t("dice.you", d.getInt("stake")), x, y + 53, w, 0.85f, MUTED);
            for (int k = 0; k < 3; k++) {
                int kk = k, dx = cx + k * 28;
                boolean over = choose && mx >= dx && mx < dx + 22 && my >= y + 63 && my < y + 85;
                die(g, dx, y + 63, mine[k], roll, choose ? thrown > 0 && roll < 1 : (turn >> k & 1) == 1, choose && (mask >> k & 1) == 1, over);
                if (choose) spots.add(new Spot(dx, y + 63, 22, 22, null, () -> mask ^= 1 << kk, true, null));
            }
            if (choose) {
                fit(g, t("dice.choose"), x, y + 90, w, 0.8f, MUTED);
                button(g, t(mask == 0 ? "dice.stay" : "dice.again", Integer.bitCount(mask)), x, y + 101, w, 17, true, mx, my, "place tavern throw " + mask, null, null);
                return;
            }
            int won = d.getInt("won");
            if (roll >= 1) { Component r = t("dice.won." + (won + 1), d.getInt("stake")).withStyle(ChatFormatting.BOLD); g.drawString(font, r, x + (w - font.width(r)) / 2, y + 89, won > 0 ? GREEN : won < 0 ? RED : MUTED, false); }
        } else {
            int ty = y + 16;
            for (var line : font.split(t("dice.rules"), (int) (w / 0.85f))) {
                g.pose().pushPose();
                g.pose().translate(x, ty, 0);
                g.pose().scale(0.85f, 0.85f, 1);
                g.drawString(font, line, 0, 0, MUTED, false);
                g.pose().popPose();
                ty += 9;
            }
        }
        int n = PlaceRules.STAKES.length, bw = (w - (n - 1) * 3) / n;
        for (int k = 0; k < n; k++) button(g, Component.literal(PlaceRules.STAKES[k] + " D"), x + k * (bw + 3), low - 28, bw, 17, games > 0 && money >= PlaceRules.STAKES[k], mx, my, "place tavern dice " + PlaceRules.STAKES[k], null, null);
        fit(g, t(games > 0 ? "dice.left" : "dice.enough", games), x, low - 7, w, 0.8f, games > 0 ? MUTED : RED);
    }

    private static final int[][] EYES = {{}, {4}, {0, 8}, {0, 4, 8}, {0, 2, 6, 8}, {0, 2, 4, 6, 8}, {0, 2, 3, 5, 6, 8}};

    /** A die of bone; while it rolls it shows other eyes every moment. {@code eyes} 0 = under the cup. */
    private void die(GuiGraphics g, int x, int y, int eyes, float roll, boolean rolls, boolean picked, boolean over) {
        boolean moves = rolls && roll < 1;
        int hop = moves ? (int) (Math.abs(Mth.sin(roll * 9)) * 6 * (1 - roll)) : picked ? 3 : 0;
        g.fill(x + 2, y + 21, x + 21, y + 23, 0x40201008);
        y -= hop;
        if (eyes == 0) {                                                          // the cup
            g.fill(x + 1, y + 2, x + 21, y + 22, 0xFF6E3F22);
            g.fill(x + 3, y + 2, x + 19, y + 22, 0xFF8A5230);
            g.fill(x + 6, y + 2, x + 9, y + 22, 0xFFA8683E);
            g.fill(x, y, x + 22, y + 3, 0xFF5A311A);
            g.fill(x + 1, y + 13, x + 21, y + 15, 0xFFC9A43A);
            return;
        }
        if (moves) eyes = 1 + (int) Math.floorMod(System.currentTimeMillis() / 70 + x, 6L);
        g.fill(x, y, x + 22, y + 22, picked ? CRIMSON : over ? GOLD : 0xFF8C7650);
        g.fill(x + 1, y + 1, x + 21, y + 21, 0xFFF4EBD2);
        g.fill(x + 1, y + 18, x + 21, y + 21, 0xFFDCCDA6);
        g.fill(x + 18, y + 1, x + 21, y + 21, 0xFFE4D7B4);
        for (int e : EYES[eyes]) { int ex = x + 4 + e % 3 * 6, ey = y + 4 + e / 3 * 6; g.fill(ex, ey, ex + 3, ey + 3, eyes == 6 ? 0xFF8C1C14 : 0xFF3B2414); }
    }

    // ------------------------------------------------------------------ the baths

    private void baths(GuiGraphics g, int mx, int my) {
        int y = words(g, top + BODY, 2);
        boolean bathed = data.getBoolean("bathed");
        int fee = data.getInt("fee"), money = minecraft.player.getAbilities().instabuild ? 9999 : data.getInt("denarii");
        button(g, bathed ? t("baths.bathed") : t("baths.enter", fee), left + 6, y, W - 12, 17, !bathed && money >= fee, mx, my, "place baths bathe", null, bathed ? null : t("baths.enter.hint"));
        y += 22;
        ListTag l = data.getList("people", Tag.TAG_COMPOUND);
        int cw = (W - 12 - 2 * 5) / 3;
        for (int k = 0; k < l.size(); k++) {
            CompoundTag c = l.getCompound(k);
            Figure f = Figure.of(c.getString("id"));
            int x = left + 6 + k * (cw + 5), ch = top + h - 8 - y;
            boolean talked = c.getBoolean("talked"), rival = c.getBoolean("rival");
            g.fill(x, y, x + cw, y + ch, LIGHT);
            g.renderOutline(x, y, cw, ch, rival ? CRIMSON : GOLD);
            portrait.head(g, f, x + 14, y + 26, 1);
            var name = font.split(Component.translatable(f.key("short")), cw - 30);
            for (int i = 0; i < Math.min(2, name.size()); i++) g.drawString(font, name.get(i), x + 28, y + 5 + i * 9, rival ? RED : INK, false);
            bar(g, c.getInt("regard"), x + 28, y + 26, cw - 34);
            ListTag q = c.getList("topics", Tag.TAG_COMPOUND);
            for (int i = 0; i < q.size(); i++) {
                CompoundTag e = q.getCompound(i);
                int taste = e.getInt("taste"), ty = y + 36 + i * 16;
                boolean on = bathed && !talked;
                field(g, x + 4, ty, cw - 8, 14, on, mx, my, "place baths talk " + f.id() + " " + e.getString("id"), null, on ? null : t(talked ? "baths.tomorrow" : "baths.first"));
                fit(g, Component.translatable("rebuildrome.topic." + e.getString("id")), x + 8, ty + 3, cw - 26, 0.9f, on ? INK : FAINT);
                if (taste != 2) g.drawString(font, taste > 0 ? "♥" : taste < 0 ? "✖" : "·", x + cw - 15, ty + 3, taste > 0 ? GREEN : taste < 0 ? RED : MUTED, false);
            }
        }
        if (l.isEmpty()) g.drawString(font, t("baths.nobody"), left + 8, y + 4, MUTED, false);
    }

    private static void bar(GuiGraphics g, int regard, int x, int y, int w) {
        g.fill(x, y, x + w, y + 4, EDGE);
        int mid = x + w / 2, to = mid + regard * (w / 2) / 100;
        g.fill(Math.min(mid, to), y, Math.max(mid, to), y + 4, regard <= FigureRules.ENEMY ? 0xFFA01E14 : regard < 0 ? 0xFFC2703A : regard < FigureRules.FRIEND ? 0xFFC9A43A : 0xFF4C9A48);
        g.fill(mid, y - 1, mid + 1, y + 5, BORDER);
    }

    // ------------------------------------------------------------------ the temple

    private void temple(GuiGraphics g, int mx, int my) {
        int y = words(g, top + BODY, 2);
        ListTag gods = data.getList("gods", Tag.TAG_COMPOUND);
        int cw = (W - 12 - 10) / 3, ch = 40;
        for (int k = 0; k < gods.size(); k++) {
            CompoundTag c = gods.getCompound(k);
            int kk = k, x = left + 6 + k % 3 * (cw + 5), gy = y + k / 3 * (ch + 4);
            boolean with = c.getString("id").equals(data.getString("god"));
            field(g, x, gy, cw, ch, true, mx, my, null, () -> god = kk, null);
            if (god == k) { g.fill(x + 1, gy + 1, x + cw - 1, gy + ch - 1, OVER); g.renderOutline(x, gy, cw, ch, CRIMSON); g.renderOutline(x + 1, gy + 1, cw - 2, ch - 2, CRIMSON); }
            g.renderItem(stack(c.getString("icon")), x + 4, gy + 3);
            fit(g, Component.translatable("rebuildrome.god." + c.getString("id")).withStyle(ChatFormatting.BOLD), x + 23, gy + 4, cw - 27, 1, INK);
            if (with) fit(g, t("temple.with", data.getInt("left")), x + 23, gy + 13, cw - 27, 0.75f, GREEN);
            int ty = gy + 22;
            for (var line : font.split(json(c.getString("does")), (int) ((cw - 8) / 0.75f))) {
                if (ty > gy + ch - 7) break;
                g.pose().pushPose();
                g.pose().translate(x + 5, ty, 0);
                g.pose().scale(0.75f, 0.75f, 1);
                g.drawString(font, line, 0, 0, MUTED, false);
                g.pose().popPose();
                ty += 8;
            }
        }
        int oy = y + 2 * (ch + 4) + 1;
        boolean done = data.getBoolean("done");
        ListTag l = data.getList("offerings", Tag.TAG_COMPOUND);
        for (int k = 0; k < l.size(); k++) {
            CompoundTag c = l.getCompound(k);
            String id = c.getString("id");
            int x = left + 6 + k * (cw + 5);
            boolean on = !done && c.getBoolean("have");
            field(g, x, oy, cw, 30, on, mx, my, "place temple " + PlaceRules.God.values()[god].id() + " " + id, null, t(done ? "temple.done" : "offering." + id + ".hint"));
            fit(g, t("offering." + id), x + 5, oy + 5, cw - 10, 0.9f, on ? INK : FAINT);
            fit(g, t("temple.chance", c.getInt("chance")), x + 5, oy + 17, cw - 10, 0.8f, on ? GREEN : FAINT);
        }
    }

    // ------------------------------------------------------------------ the library

    private void library(GuiGraphics g, int mx, int my) {
        int y = words(g, top + BODY, 2) - 1;
        ListTag l = data.getList("scrolls", Tag.TAG_COMPOUND);
        int money = minecraft.player.getAbilities().instabuild ? 9999 : data.getInt("denarii"), free = data.getInt("free");
        for (int k = 0; k < l.size(); k++) {
            CompoundTag c = l.getCompound(k);
            boolean read = c.getBoolean("read"), copying = c.contains("left"), on = !read && !copying && free > 0 && money >= c.getInt("price");
            int x = left + 6, w = W - 12, ry = y + k * 14;
            field(g, x, ry, w, 13, on, mx, my, "place library " + c.getString("id"), null, read || copying ? null : free <= 0 ? t(data.getInt("copies") > 1 ? "library.busy.both" : "library.busy") : t("library.hint", c.getInt("days")));
            fit(g, Component.translatable("rebuildrome.scroll." + c.getString("id")), x + 5, ry + 3, 158, 0.85f, read ? GREEN : on ? INK : copying ? INK : FAINT);
            fit(g, json(c.getString("does")), x + 166, ry + 3, 114, 0.8f, read ? GREEN : MUTED);
            Component state = read ? t("library.read") : copying ? t("library.left", c.getInt("left")) : Component.literal(c.getInt("price") + " D");
            float s = Math.min(0.85f, 52f / font.width(state));
            text(g, state, x + w - 5 - font.width(state) * s, ry + 3, s, read ? GREEN : copying ? 0x8A6A12 : on ? INK : FAINT);
        }
    }
}
