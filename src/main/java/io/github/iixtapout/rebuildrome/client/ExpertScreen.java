package io.github.iixtapout.rebuildrome.client;

import io.github.iixtapout.rebuildrome.rome.experts.ExpertRules;
import io.github.iixtapout.rebuildrome.rome.experts.ExpertRules.Craft;
import io.github.iixtapout.rebuildrome.rome.experts.ExpertRules.Mission;
import io.github.iixtapout.rebuildrome.rome.experts.ExpertService;
import io.github.iixtapout.rebuildrome.rome.life.RomeNetwork;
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
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;

/** The experts of the player: who works for him, what they do and cost, who looks for work, and where the spy is sent. */
public final class ExpertScreen extends Screen {
    private static final int BORDER = 0xFF3B2414, GOLD = 0xFFC9A43A, PARCHMENT = 0xFFEFE2C0, DARK = 0xFFE2D1A6, LIGHT = 0xFFF6EBCB, OFF = 0xFFE9DCB8, OVER = 0xFFF3DC96, EDGE = 0xFFBFAF8A, CRIMSON = 0xFF7A1712,
            INK = 0x3B2414, MUTED = 0x7A6446, FAINT = 0xAE9C78, GREEN = 0x2E6B1F, RED = 0xA01E14;
    private static final int W = 372, H = 236, CELL = 70, UP = 64;

    private CompoundTag data;
    private int left, top;
    /** Id of the man whose page is open, 0 = who looks for work. */
    private int pick, target;
    private final Portrait portrait = new Portrait();
    private record Spot(int x, int y, int w, int h, String command, Runnable own, boolean on) {}
    private final List<Spot> spots = new ArrayList<>();
    private Component hint;

    private ExpertScreen(CompoundTag data) {
        super(t("title"));
        take(data);
    }

    public static void show(CompoundTag data) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof ExpertScreen s) s.take(data); else mc.setScreen(new ExpertScreen(data));
    }

    private void take(CompoundTag d) {
        data = d;
        String p = d.getString("pick");
        if (p.startsWith("expert:")) pick = Integer.parseInt(p.substring(7));
        if (man() == null) pick = 0;
        if (pick == 0 && list("offers").isEmpty() && !list("staff").isEmpty()) pick = list("staff").getCompound(0).getInt("id");
        target = Math.min(target, Math.max(0, list("targets").size() - 1));
    }

    private ListTag list(String key) { return data.getList(key, Tag.TAG_COMPOUND); }

    private CompoundTag man() {
        for (int k = 0; k < list("staff").size(); k++) if (list("staff").getCompound(k).getInt("id") == pick) return list("staff").getCompound(k);
        return null;
    }

    @Override public boolean isPauseScreen() { return false; }

    private static MutableComponent t(String key, Object... args) { return Component.translatable("rebuildrome.expert." + key, args); }

    private Component json(String s) { return Component.Serializer.fromJson(s, minecraft.level.registryAccess()); }

    @Override
    protected void init() {
        left = (width - W) / 2;
        top = Math.max(4, (height - H) / 2);
    }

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

    private void button(GuiGraphics g, Component label, int x, int y, int w, int h, boolean on, int mx, int my, String command, Runnable own, Component tip) {
        field(g, x, y, w, h, on, mx, my, command, own, tip);
        float s = Math.min(1, (w - 6f) / Math.max(1, font.width(label)));
        text(g, label, x + (w - font.width(label) * s) / 2, y + (h - 8 * s) / 2 + 0.5f, s, on ? INK : FAINT);
    }

    private void text(GuiGraphics g, Component c, float x, float y, float s, int colour) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(s, s, 1);
        g.drawString(font, c, 0, 0, colour, false);
        g.pose().popPose();
    }

    private void fit(GuiGraphics g, Component c, int x, int y, int most, float size, int colour) { text(g, c, x, y, Math.min(size, most / (float) Math.max(1, font.width(c))), colour); }

    /** Text over several lines; returns where the next one would be. */
    private int lines(GuiGraphics g, Component c, int x, int y, int w, float s, int colour) {
        for (var line : font.split(c, (int) (w / s))) {
            g.pose().pushPose();
            g.pose().translate(x, y, 0);
            g.pose().scale(s, s, 1);
            g.drawString(font, line, 0, 0, colour, false);
            g.pose().popPose();
            y += (int) Math.ceil(10 * s);
        }
        return y;
    }

    private static ItemStack stack(String id) { return new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(id))); }

    private static Craft craft(CompoundTag c) { return Craft.of(c.getString("craft")); }

    private static Component craftName(CompoundTag c) { return t("craft." + c.getString("craft")); }

    private void stars(GuiGraphics g, int level, int x, int y) { for (int k = 0; k < ExpertRules.BEST; k++) g.drawString(font, "★", x + k * 8, y, k < level ? 0xC98A12 : 0xCDBE98, false); }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        super.render(g, mx, my, partial);
        spots.clear();
        hint = null;
        g.drawString(font, title.copy().withStyle(ChatFormatting.BOLD), left + 8, top + 6, 0xFFE8C766, true);
        Component purse = Component.translatable("rebuildrome.senate.purse", data.getInt("denarii"));
        g.drawString(font, purse, left + W - 8 - font.width(purse), top + 6, 0xFFF6E3A8, true);
        ListTag staff = list("staff");
        int places = data.getInt("places");
        for (int k = 0; k < Craft.values().length; k++) {
            int x = left + 6 + k * (CELL + 2), y = top + 24;
            if (k < staff.size()) {
                CompoundTag c = staff.getCompound(k);
                int id = c.getInt("id");
                boolean away = c.contains("away");
                field(g, x, y, CELL, UP, true, mx, my, null, () -> pick = id, null);
                if (pick == id) { g.fill(x + 1, y + 1, x + CELL - 1, y + UP - 1, OVER); g.renderOutline(x, y, CELL, UP, CRIMSON); }
                portrait.head(g, ExpertService.wardrobe(craft(c)), c.getInt("face"), x + 14, y + 26, away ? 0.45f : 1);
                stars(g, c.getInt("level"), x + 32, y + 6);
                g.renderItem(stack(craft(c).icon), x + 36, y + 16);
                fit(g, Component.literal(c.getString("name")), x + 4, y + 38, CELL - 8, 0.85f, INK);
                fit(g, away ? t("away") : c.getInt("unpaid") > 0 ? t("angry") : craftName(c), x + 4, y + 50, CELL - 8, 0.8f, away || c.getInt("unpaid") > 0 ? RED : MUTED);
            } else {
                boolean open = k < places;
                field(g, x, y, CELL, UP, open, mx, my, null, () -> pick = 0, null);
                Component c = open ? t("free") : t("locked." + k);
                int ty = y + UP / 2 - font.split(c, (int) ((CELL - 8) / 0.8f)).size() * 4;
                for (var line : font.split(c, (int) ((CELL - 8) / 0.8f))) {
                    g.pose().pushPose();
                    g.pose().translate(x + CELL / 2f - font.width(line) * 0.4f, ty, 0);
                    g.pose().scale(0.8f, 0.8f, 1);
                    g.drawString(font, line, 0, 0, open ? MUTED : FAINT, false);
                    g.pose().popPose();
                    ty += 9;
                }
            }
        }
        CompoundTag m = man();
        if (m == null) offers(g, mx, my); else one(g, m, mx, my);
        if (hint != null) g.renderTooltip(font, font.split(hint, 210), mx, my);
    }

    private void head(GuiGraphics g, Component c, int x, int y, int w) {
        g.drawString(font, c.copy().withStyle(ChatFormatting.BOLD), x, y, 0x7A1712, false);
        g.fill(x, y + 10, x + w, y + 11, GOLD);
    }

    // ------------------------------------------------------------------ who looks for work

    private void offers(GuiGraphics g, int mx, int my) {
        int y = top + 24 + UP + 7;
        head(g, t("offers"), left + 6, y, W - 12);
        Component fresh = t("offers.fresh", data.getInt("fresh"));
        fit(g, fresh, left + W - 6 - (int) (font.width(fresh) * 0.8f), y + 1, 150, 0.8f, MUTED);
        ListTag l = list("offers");
        int cw = (W - 12 - 10) / 3, ch = 106;
        y += 15;
        for (int k = 0; k < l.size(); k++) {
            CompoundTag c = l.getCompound(k);
            int x = left + 6 + k * (cw + 5);
            g.fill(x, y, x + cw, y + ch, LIGHT);
            g.renderOutline(x, y, cw, ch, EDGE);
            portrait.head(g, ExpertService.wardrobe(craft(c)), c.getInt("face"), x + 14, y + 26, 1);
            fit(g, Component.literal(c.getString("name")).withStyle(ChatFormatting.BOLD), x + 28, y + 5, cw - 32, 1, INK);
            fit(g, craftName(c), x + 28, y + 15, cw - 32, 0.9f, MUTED);
            stars(g, c.getInt("level"), x + 28, y + 24);
            int ty = lines(g, json(c.getString("does")), x + 5, y + 36, cw - 10, 0.75f, INK);
            lines(g, t("trait." + c.getString("trait")), x + 5, ty + 1, cw - 10, 0.75f, MUTED);
            String no = c.getString("no");
            button(g, t("hire", c.getInt("advance")), x + 4, y + ch - 19, cw - 8, 15, no.isEmpty(), mx, my, "expert hire " + c.getInt("id"), null, no.isEmpty() ? t("hire.hint", c.getInt("wage"), ExpertRules.ADVANCE) : t("no." + no));
        }
        fit(g, t(data.getBoolean("city") ? data.getBoolean("tavern") ? "words" : "words.away" : "words.city"), left + 8, top + H - 13, W - 16, 0.8f, MUTED);
    }

    // ------------------------------------------------------------------ one of them

    private void one(GuiGraphics g, CompoundTag c, int mx, int my) {
        int y = top + 24 + UP + 7, x = left + 6, bottom = top + H - 7;
        boolean spy = craft(c) == Craft.SPY, away = c.contains("away");
        int w = spy ? 150 : W - 12;
        g.fill(x, y, x + 58, bottom, DARK);
        g.renderOutline(x, y, 58, bottom - y, GOLD);
        portrait.body(g, ExpertService.wardrobe(craft(c)), c.getInt("face"), x + 29, y + 84, 36, mx);
        stars(g, c.getInt("level"), x + 18, y + 92);
        fit(g, t("title." + c.getInt("level"), craftName(c)), x + 4, y + 104, 50, 0.75f, INK);
        int tx = x + 64, tw = w - 64, ty = y;
        fit(g, Component.literal(c.getString("name")).withStyle(ChatFormatting.BOLD), tx, ty, tw, 1, 0x7A1712);
        ty = lines(g, json(c.getString("does")), tx, ty + 12, tw, 0.8f, INK) + 2;
        ty = lines(g, t("trait." + c.getString("trait")), tx, ty, tw, 0.8f, MUTED) + 3;
        fit(g, t("wage", c.getInt("wage")), tx, ty, tw, 0.85f, c.getInt("unpaid") > 0 ? RED : INK);
        ty += 11;
        if (away) { ty = lines(g, json(c.getString("away")), tx, ty, tw, 0.8f, 0x8A6A12); fit(g, t("back.in", c.getInt("back")), tx, ty, tw, 0.8f, 0x8A6A12); }
        if (c.getInt("level") < ExpertRules.BEST) {
            int by = bottom - 34;
            fit(g, t("learns"), tx, by, tw, 0.75f, MUTED);
            g.fill(tx, by + 8, tx + tw - (spy ? 4 : 120), by + 12, EDGE);
            g.fill(tx, by + 8, tx + (int) ((tw - (spy ? 4 : 120)) * c.getDouble("learns")), by + 12, 0xFFC98A12);
        }
        int id = c.getInt("id");
        button(g, t("fire"), tx, bottom - 16, spy ? tw - 4 : 90, 15, !away, mx, my, "expert fire " + id, () -> pick = 0, t("fire.hint"));
        if (!spy) button(g, t("offers.show"), tx + 96, bottom - 16, 120, 15, true, mx, my, null, () -> pick = 0, null);
        else missions(g, c, left + w + 14, y, W - w - 20, bottom, away, mx, my);
    }

    private void missions(GuiGraphics g, CompoundTag c, int x, int y, int w, int bottom, boolean away, int mx, int my) {
        head(g, t("mission"), x, y, w);
        ListTag l = list("targets");
        int ry = y + 14;
        for (int k = 0; k < l.size(); k++) {
            CompoundTag s = l.getCompound(k);
            int kk = k;
            field(g, x, ry, w, 12, true, mx, my, null, () -> target = kk, null);
            if (target == k) { g.fill(x + 1, ry + 1, x + w - 1, ry + 11, OVER); g.renderOutline(x, ry, w, 12, CRIMSON); }
            String st = s.getString("status");
            int colour = st.equals("WAR") || st.equals("HOSTILE") ? RED : st.equals("ALLIANCE") || st.equals("TRADE") ? GREEN : INK;
            fit(g, Component.literal(s.getString("name")), x + 4, ry + 2, 82, 0.85f, INK);
            fit(g, Component.translatable("rebuildrome.realms.status." + st.toLowerCase(java.util.Locale.ROOT)), x + 90, ry + 2, 58, 0.8f, colour);
            Component far = Component.literal(s.getInt("far") + " m");
            text(g, far, x + w - 4 - font.width(far) * 0.8f, ry + 2, 0.8f, MUTED);
            ry += 13;
        }
        if (l.isEmpty()) fit(g, t("mission.none"), x, ry + 2, w, 0.85f, MUTED);
        CompoundTag m = data.getCompound("missions");
        int n = Mission.values().length, bw = (w - (n - 1) * 3) / n, money = minecraft.player.getAbilities().instabuild ? 9999 : data.getInt("denarii");
        for (int k = 0; k < n; k++) {
            Mission q = Mission.values()[k];
            int[] v = m.getIntArray(q.id());
            if (v.length < 3) continue;
            boolean on = !away && !l.isEmpty() && c.getInt("unpaid") == 0 && money >= v[0];
            button(g, t("mission." + q.id()), x + k * (bw + 3), bottom - 16, bw, 15, on, mx, my, l.isEmpty() ? null : "expert send " + q.id() + " " + l.getCompound(target).getUUID("id"), null, t("mission." + q.id() + ".hint", v[0], v[1], v[2]));
        }
    }
}
