package io.github.iixtapout.rebuildrome.client;

import io.github.iixtapout.rebuildrome.rome.figures.Figure;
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
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;

/** Something has happened in Rome: who brings the news, what it is, and the ways to deal with it, each with everything that comes of it. */
public final class AffairScreen extends Screen {
    private static final int BORDER = 0xFF3B2414, GOLD = 0xFFC9A43A, PARCHMENT = 0xFFEFE2C0, DARK = 0xFFE2D1A6, LIGHT = 0xFFF6EBCB, CRIMSON = 0xFF7A1712, INK = 0x3B2414, FAINT = 0xAE9C78;
    private static final int W = 392, SIDE = 84;
    private static final float SMALL = 0.8f;

    private CompoundTag data;
    private final Portrait portrait = new Portrait();
    private int left, top, h, body;
    private List<FormattedCharSequence> text = List.of();

    /** An option on the screen. */
    private record Row(String id, Component label, List<FormattedCharSequence> lines, boolean on, int y, int h) {}

    private final List<Row> rows = new ArrayList<>();

    private AffairScreen(CompoundTag data) {
        super(Component.empty());
        this.data = data;
    }

    public static void show(CompoundTag data) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof AffairScreen s) { s.data = data; s.rebuildWidgets(); }
        else mc.setScreen(new AffairScreen(data));
    }

    @Override public boolean isPauseScreen() { return false; }

    private Component json(String s) { return Component.Serializer.fromJson(s, minecraft.level.registryAccess()); }

    @Override
    protected void init() {
        rows.clear();
        text = font.split(json(data.getString("text")), W - SIDE - 24);
        body = Math.max(44, text.size() * 10 + 10);
        int y = 26 + body + 6;
        ListTag l = data.getList("options", Tag.TAG_COMPOUND);
        for (int k = 0; k < l.size(); k++) {
            CompoundTag c = l.getCompound(k);
            var lines = font.split(json(c.getString("lines")), (int) ((W - SIDE - 28) / SMALL));
            int rh = 14 + (int) Math.ceil(lines.size() * 10 * SMALL) + 2;
            rows.add(new Row(c.getString("id"), json(c.getString("label")), lines, c.getBoolean("on"), y, rh));
            y += rh + 3;
        }
        h = Math.max(150, y + (l.isEmpty() ? 26 : 5));
        left = (width - W) / 2;
        top = Math.max(4, (height - h) / 2);
        if (l.isEmpty()) addRenderableWidget(RomanButton.builder(Component.translatable("rebuildrome.affair.close"), b -> onClose()).bounds(left + W - 118, top + h - 24, 110, 18).build());
    }

    private boolean over(Row r, double mx, double my) { return mx >= left + SIDE + 8 && mx < left + W - 8 && my >= top + r.y && my < top + r.y + r.h; }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        for (Row r : rows) if (over(r, mx, my)) {
            minecraft.getSoundManager().play(r.on ? SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.1f) : SimpleSoundInstance.forUI(SoundEvents.VILLAGER_NO, 1f));
            if (r.on) PacketDistributor.sendToServer(new RomeNetwork.Act("affair " + r.id));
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

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        super.render(g, mx, my, partial);
        g.drawString(font, json(data.getString("title")).copy().withStyle(ChatFormatting.BOLD), left + 8, top + 6, 0xFFE8C766, true);
        if (!rows.isEmpty()) {
            Component time = Component.translatable("rebuildrome.affair.days." + Math.min(2, data.getInt("days")), data.getInt("days"));
            g.drawString(font, time, left + W - 8 - font.width(time), top + 6, 0xFFF6E3A8, true);
        }
        Figure from = Figure.of(data.getString("from"));
        int x = left + 6;
        g.fill(x, top + 25, x + SIDE - 4, top + 117, DARK);
        g.renderOutline(x, top + 25, SIDE - 4, 92, GOLD);
        if (from != null) {
            portrait.body(g, from, x + (SIDE - 4) / 2, top + 111, 40, mx);
            int y = top + 121;
            for (var line : font.split(Component.translatable(from.key("short")), SIDE - 4)) { g.drawString(font, line, x, y, INK, false); y += 10; }
        }
        int rx = left + SIDE + 8, rw = W - SIDE - 16, ty = top + 31;
        g.fill(rx, top + 25, rx + rw, top + 25 + body, LIGHT);
        g.renderOutline(rx, top + 25, rw, body, 0xFFBFAF8A);
        for (var line : text) { g.drawString(font, line, rx + 5, ty, INK, false); ty += 10; }
        for (Row r : rows) {
            boolean over = r.on && over(r, mx, my);
            int y = top + r.y;
            g.fill(rx, y, rx + rw, y + r.h, over ? 0xFFF3DC96 : r.on ? DARK : 0xFFE9DCB8);
            g.renderOutline(rx, y, rw, r.h, over ? CRIMSON : r.on ? GOLD : 0xFFD2C49E);
            g.drawString(font, r.label, rx + 6, y + 3, r.on ? INK : FAINT, false);
            g.pose().pushPose();
            g.pose().translate(rx + 6, y + 14, 0);
            g.pose().scale(SMALL, SMALL, 1);
            for (int k = 0; k < r.lines.size(); k++) g.drawString(font, r.lines.get(k), 0, k * 10, INK, false);
            g.pose().popPose();
        }
    }
}
