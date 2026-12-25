package io.github.iixtapout.rebuildrome.client;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.math.Axis;
import io.github.iixtapout.rebuildrome.core.RRRegistries;
import io.github.iixtapout.rebuildrome.life.Townsman;
import io.github.iixtapout.rebuildrome.rome.figures.Figure;
import io.github.iixtapout.rebuildrome.rome.figures.FigureRules;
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
import net.minecraft.sounds.SoundEvents;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;

/** The people of Rome one knows by name: all of them at a glance, or one of them with what he says and what one can do. */
public final class FigureScreen extends Screen {
    private static final int BORDER = 0xFF3B2414, GOLD = 0xFFC9A43A, PARCHMENT = 0xFFEFE2C0, DARK = 0xFFE2D1A6, LIGHT = 0xFFF6EBCB, CRIMSON = 0xFF7A1712, INK = 0x3B2414, MUTED = 0x7A6446, FAINT = 0xAE9C78, GREEN = 0x2E6B1F, RED = 0xA01E14;
    private static final int SIDE = 92, ROW = 23, COLS = 4, CELL_W = 94, CELL_H = 58;

    private final boolean all;
    private CompoundTag data;
    private int left, top, w, h;
    private final Townsman[] models = new Townsman[Figure.values().length];

    private FigureScreen(boolean all, CompoundTag data) {
        super(all ? Component.translatable("rebuildrome.figure.list") : Component.empty());
        this.all = all;
        this.data = data;
    }

    public static void show(boolean all, CompoundTag data) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof FigureScreen s && s.all == all) { s.data = data; s.init(); }
        else mc.setScreen(new FigureScreen(all, data));
    }

    @Override public boolean isPauseScreen() { return false; }

    private static Component t(String key, Object... args) { return Component.translatable("rebuildrome.figure." + key, args); }

    private Component text(String json) { return Component.Serializer.fromJson(json, minecraft.level.registryAccess()); }

    private ListTag list(String key) { return data.getList(key, Tag.TAG_COMPOUND); }

    @Override
    protected void init() {
        w = all ? COLS * CELL_W + 14 : 348;
        h = all ? 24 + 3 * CELL_H + 18 : Math.max(178, 76 + list("choices").size() * ROW + 4);
        left = (width - w) / 2;
        top = Math.max(4, (height - h) / 2);
    }

    private int[] cell(int k) { return new int[]{left + 8 + k % COLS * CELL_W, top + 24 + k / COLS * CELL_H, CELL_W - 4, CELL_H - 4}; }

    private int[] choice(int k) { return new int[]{left + SIDE + 8, top + 74 + k * ROW, w - SIDE - 16, ROW - 2}; }

    private static boolean in(int[] c, double mx, double my) { return mx >= c[0] && my >= c[1] && mx < c[0] + c[2] && my < c[1] + c[3]; }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (all) for (int k = 0; k < list("people").size(); k++) {
            CompoundTag c = list("people").getCompound(k);
            if (!in(cell(k), mx, my)) continue;
            boolean here = c.contains("far");
            click(here);
            if (here) send("figure " + c.getString("id") + (c.getInt("far") > 10 ? " find" : ""));
            if (here && c.getInt("far") > 10) onClose();
            return true;
        }
        else for (int k = 0; k < list("choices").size(); k++) {
            CompoundTag c = list("choices").getCompound(k);
            if (!in(choice(k), mx, my)) continue;
            click(c.getBoolean("on"));
            if (c.getBoolean("on")) send("figure " + data.getString("id") + " " + c.getString("id"));
            return true;
        }
        return super.mouseClicked(mx, my, button);
    }

    private void click(boolean yes) { minecraft.getSoundManager().play(yes ? SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.1f) : SimpleSoundInstance.forUI(SoundEvents.VILLAGER_NO, 1f)); }

    private static void send(String command) { PacketDistributor.sendToServer(new RomeNetwork.Act(command)); }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float partial) {
        renderTransparentBackground(g);
        g.fill(left - 4, top - 4, left + w + 4, top + h + 4, BORDER);
        g.fill(left - 2, top - 2, left + w + 2, top + h + 2, GOLD);
        g.fill(left, top, left + w, top + h, PARCHMENT);
        g.fill(left, top, left + w, top + 19, CRIMSON);
        g.fill(left, top + 18, left + w, top + 19, GOLD);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        super.render(g, mx, my, partial);
        if (all) people(g, mx, my); else one(g, mx, my);
    }

    // ------------------------------------------------------------------ everybody

    private void people(GuiGraphics g, int mx, int my) {
        g.drawString(font, title.copy().withStyle(ChatFormatting.BOLD), left + 8, top + 6, 0xFFE8C766, true);
        int votes = data.getInt("votes");
        Component sum = t("list.votes", (votes > 0 ? "+" : "") + votes);
        g.drawString(font, sum, left + w - 8 - font.width(sum), top + 6, 0xFFF6E3A8, true);
        ListTag l = list("people");
        for (int k = 0; k < l.size(); k++) {
            CompoundTag c = l.getCompound(k);
            Figure f = Figure.of(c.getString("id"));
            int[] b = cell(k);
            boolean here = c.contains("far"), over = in(b, mx, my), met = c.getBoolean("met");
            g.fill(b[0], b[1], b[0] + b[2], b[1] + b[3], over ? LIGHT : DARK);
            g.renderOutline(b[0], b[1], b[2], b[3], c.getBoolean("rival") ? CRIMSON : over ? GOLD : 0xFFBFAF8A);
            head(g, f, b[0] + 13, b[1] + 25, met ? 1 : 0.35f);
            var name = font.split(Component.translatable(f.key("short")), b[2] - 28);
            for (int i = 0; i < Math.min(2, name.size()); i++) g.drawString(font, name.get(i), b[0] + 26, b[1] + 4 + i * 9, c.getBoolean("rival") ? RED : INK, false);
            small(g, met ? Component.translatable(f.key("role")) : t("stranger"), b[0] + 26, b[1] + 24, b[2] - 28, MUTED);
            small(g, here ? t("near", place(c), c.getInt("far"), Component.translatable("rebuildrome.compass." + c.getString("dir"))) : place(c), b[0] + 4, b[1] + 37, b[2] - 8, here ? GREEN : MUTED);
            bar(g, c.getInt("regard"), b[0] + 4, b[1] + 47, b[2] - 8);
        }
        Component hint = t(data.getBoolean("here") ? "list.hint" : "list.away");
        g.drawString(font, hint, left + (w - font.width(hint)) / 2, top + h - 12, MUTED, false);
    }

    private static Component place(CompoundTag c) { return Component.translatable("rebuildrome.figure.at." + c.getString("where")); }

    /** Text that shrinks until it fits. */
    private void small(GuiGraphics g, Component c, int x, int y, int most, int colour) {
        float s = Math.min(0.75f, most / (float) Math.max(1, font.width(c)));
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(s, s, 1);
        g.drawString(font, c, 0, 0, colour, false);
        g.pose().popPose();
    }

    private static void bar(GuiGraphics g, int regard, int x, int y, int w) {
        g.fill(x, y, x + w, y + 4, 0xFFBFAF8A);
        int mid = x + w / 2, to = mid + regard * (w / 2) / 100;
        g.fill(Math.min(mid, to), y, Math.max(mid, to), y + 4, regard <= FigureRules.ENEMY ? 0xFFA01E14 : regard < 0 ? 0xFFC2703A : regard < FigureRules.FRIEND ? 0xFFC9A43A : 0xFF4C9A48);
        g.fill(mid, y - 1, mid + 1, y + 5, BORDER);
    }

    // ------------------------------------------------------------------ one of them

    private void one(GuiGraphics g, int mx, int my) {
        Figure f = Figure.of(data.getString("id"));
        boolean rival = data.getBoolean("rival");
        g.drawString(font, Component.translatable(f.key("")).withStyle(ChatFormatting.BOLD), left + 8, top + 6, 0xFFE8C766, true);
        Component purse = Component.translatable("rebuildrome.senate.purse", data.getInt("denarii"));
        g.drawString(font, purse, left + w - 8 - font.width(purse), top + 6, 0xFFF6E3A8, true);
        // who he is
        int x = left + 6, regard = data.getInt("regard");
        g.fill(x, top + 25, x + SIDE - 6, top + 117, DARK);
        g.renderOutline(x, top + 25, SIDE - 6, 92, rival ? CRIMSON : GOLD);
        body(g, f, x + (SIDE - 6) / 2, top + 111, 40, mx, my);
        int y = top + 121;
        List<net.minecraft.util.FormattedCharSequence> role = font.split(rival ? t("rival", Component.translatable("rebuildrome.office." + io.github.iixtapout.rebuildrome.senate.SenateRules.Office.of(data.getInt("office")).key)) : Component.translatable(f.key("role")), SIDE - 6);
        for (var line : role) { g.drawString(font, line, x, y, rival ? RED : INK, false); y += 10; }
        Component mood = t("mood." + FigureRules.mood(regard), regard);
        g.drawString(font, mood, x, y + 1, regard < 0 ? RED : regard >= FigureRules.FRIEND ? GREEN : MUTED, false);
        bar(g, regard, x, y + 12, SIDE - 6);
        int bottom = y + 18;
        if (f.votes > 0) {
            int v = data.getInt("votes");
            g.drawString(font, t(data.getBoolean("sworn") ? "votes.sworn" : "votes", (v > 0 ? "+" : "") + v), x, y + 20, v > 0 ? GREEN : v < 0 ? RED : MUTED, false);
            bottom += 12;
        }
        // what he says
        int rx = left + SIDE + 8, rw = w - SIDE - 16;
        g.fill(rx, top + 25, rx + rw, top + 70, LIGHT);
        g.renderOutline(rx, top + 25, rw, 45, 0xFFBFAF8A);
        int ty = top + 30;
        for (var line : font.split(text(data.getString("words")).copy().withStyle(ChatFormatting.ITALIC), rw - 10)) { if (ty > top + 62) break; g.drawString(font, line, rx + 5, ty, INK, false); ty += 10; }
        ListTag l = list("choices");
        for (int k = 0; k < l.size(); k++) {
            CompoundTag c = l.getCompound(k);
            int[] b = choice(k);
            boolean on = c.getBoolean("on"), over = on && in(b, mx, my);
            g.fill(b[0], b[1], b[0] + b[2], b[1] + b[3], over ? 0xFFF3DC96 : on ? DARK : 0xFFE9DCB8);
            g.renderOutline(b[0], b[1], b[2], b[3], over ? CRIMSON : on ? GOLD : 0xFFD2C49E);
            g.drawString(font, text(c.getString("label")), b[0] + 6, b[1] + 3, on ? INK : FAINT, false);
            small(g, text(c.getString("hint")), b[0] + 6, b[1] + 13, b[2] - 12, on ? GREEN : FAINT);
        }
        if (mx >= x && mx < x + SIDE - 6 && my >= top + 25 && my < bottom) {
            List<Component> lines = new ArrayList<>();
            ListTag mem = list("memories");
            lines.add(t(mem.isEmpty() ? "memory.none" : "memory").copy().withStyle(ChatFormatting.GOLD));
            for (int k = 0; k < mem.size(); k++) {
                CompoundTag c = mem.getCompound(k);
                int by = c.getInt("by");
                lines.add(Component.literal((by > 0 ? "+" : "") + by + " ").withStyle(by > 0 ? ChatFormatting.GREEN : by < 0 ? ChatFormatting.RED : ChatFormatting.GRAY).append(text(c.getString("text")).copy().withStyle(ChatFormatting.WHITE)));
            }
            g.renderComponentTooltip(font, lines, mx, my);
        }
    }

    // ------------------------------------------------------------------ what they look like

    private Townsman model(Figure f) {
        Townsman t = models[f.ordinal()];
        if (t == null) {
            t = models[f.ordinal()] = RRRegistries.TOWNSMAN.get().create(minecraft.level);
            t.look(f.wardrobe, f.face, 0);
        }
        return t;
    }

    private void body(GuiGraphics g, Figure f, int x, int y, float scale, int mx, int my) {
        float turn = Math.clamp((mx - x) / 60f, -1, 1) * 28;
        draw(g, f, x, y, scale, turn, 1);
    }

    private void head(GuiGraphics g, Figure f, int x, int y, float light) {
        g.enableScissor(x - 10, y - 21, x + 10, y + 7);
        draw(g, f, x, y + 32, 27, 14, light);
        g.disableScissor();
    }

    private void draw(GuiGraphics g, Figure f, int x, int y, float scale, float turn, float light) {
        Townsman t = model(f);
        g.pose().pushPose();
        g.pose().translate(x, y, 60);
        g.pose().scale(scale, scale, -scale);
        g.pose().mulPose(Axis.ZP.rotationDegrees(180));
        t.setYRot(turn);
        t.yRotO = turn;
        t.setYHeadRot(turn * 1.5f);
        Lighting.setupForEntityInInventory();
        var d = minecraft.getEntityRenderDispatcher();
        d.setRenderShadow(false);
        if (light < 1) com.mojang.blaze3d.systems.RenderSystem.setShaderColor(light, light, light, 1);
        d.render(t, 0, 0, 0, 0, 1, g.pose(), g.bufferSource(), 0xF000F0);
        g.flush();
        com.mojang.blaze3d.systems.RenderSystem.setShaderColor(1, 1, 1, 1);
        d.setRenderShadow(true);
        Lighting.setupFor3DItems();
        g.pose().popPose();
    }
}
