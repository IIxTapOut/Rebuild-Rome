package io.github.iixtapout.rebuildrome.client;

import io.github.iixtapout.rebuildrome.rome.life.RomeNetwork;
import io.github.iixtapout.rebuildrome.senate.SenateNetwork;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;

/** What the clerks have laid on the table: the own city on the left, Rome and the realm on the right. A line with a mark leads on. */
public final class DeskScreen extends Screen {
    private static final int BORDER = 0xFF3B2414, GOLD = 0xFFC9A43A, PARCHMENT = 0xFFEFE2C0, LIGHT = 0xFFF6EBCB, HOVER = 0xFFF3DC96, CRIMSON = 0xFF7A1712, INK = 0x3B2414, MUTED = 0x7A6446;
    private static final int[] MOOD = {0x2E6B1F, INK, 0x8A5310, 0xA01E14};
    private static final int W = 424, COL = 204;
    private static final float SIZE = 0.85f;

    private CompoundTag data;
    private int left, top, h;

    private record Line(int x, int y, int h, ItemStack icon, List<FormattedCharSequence> text, int colour, String command) {}

    private final List<Line> lines = new ArrayList<>();

    private DeskScreen(CompoundTag data) {
        super(t("title"));
        this.data = data;
    }

    public static void show(CompoundTag data) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof DeskScreen s) { s.data = data; s.rebuildWidgets(); }
        else mc.setScreen(new DeskScreen(data));
    }

    private static net.minecraft.network.chat.MutableComponent t(String key, Object... args) { return Component.translatable("rebuildrome.desk." + key, args); }

    @Override public boolean isPauseScreen() { return false; }

    @Override
    protected void init() {
        lines.clear();
        int low = 0;
        for (int k = 0; k < 2; k++) {
            int y = 44;
            for (Tag e : data.getList(k == 0 ? "home" : "rome", Tag.TAG_COMPOUND)) {
                CompoundTag c = (CompoundTag) e;
                String command = c.getString("command");
                var text = font.split(Component.Serializer.fromJson(c.getString("text"), minecraft.level.registryAccess()), (int) ((COL - (command.isEmpty() ? 24 : 34)) / SIZE));
                int rh = Math.max(15, text.size() * 9 + 6);
                lines.add(new Line(8 + k * COL, y, rh, new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(c.getString("icon")))), text, MOOD[Math.clamp(c.getInt("mood"), 0, 3)], command));
                y += rh + 1;
            }
            low = Math.max(low, y);
        }
        h = Math.max(150, low + 18);
        left = (width - W) / 2;
        top = Math.max(4, (height - h) / 2);
    }

    private boolean over(Line l, double mx, double my) { return !l.command.isEmpty() && mx >= left + l.x && mx < left + l.x + COL - 4 && my >= top + l.y && my < top + l.y + l.h; }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        for (Line l : lines) if (over(l, mx, my)) {
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 1f));
            if (l.command.equals("senate")) PacketDistributor.sendToServer(new SenateNetwork.Act(""));
            else {
                if (l.command.startsWith("board ")) RecruitmentScreen.selectTab(Integer.parseInt(l.command.substring(6)));
                PacketDistributor.sendToServer(new RomeNetwork.Act(l.command));
            }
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
        for (int k = 0; k < 2; k++) {
            int x = left + 6 + k * COL;
            g.fill(x, top + 24, x + COL - 2, top + h - 14, LIGHT);
            g.renderOutline(x, top + 24, COL - 2, h - 38, 0xFFBFAF8A);
            g.fill(x + 6, top + 40, x + COL - 8, top + 41, GOLD);
        }
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        super.render(g, mx, my, partial);
        g.drawString(font, title.copy().withStyle(ChatFormatting.BOLD), left + 8, top + 6, 0xFFE8C766, true);
        Component day = t("day", data.getLong("day") + 1);
        g.drawString(font, day, left + W - 8 - font.width(day), top + 6, 0xFFF6E3A8, true);
        g.drawString(font, (data.contains("city") ? Component.literal(data.getString("city")) : t("city")).copy().withStyle(ChatFormatting.BOLD), left + 13, top + 29, 0x7A1712, false);
        g.drawString(font, t("realm").withStyle(ChatFormatting.BOLD), left + 13 + COL, top + 29, 0x7A1712, false);
        for (Line l : lines) {
            int x = left + l.x, y = top + l.y;
            if (over(l, mx, my)) g.fill(x, y, x + COL - 6, y + l.h, HOVER);
            g.pose().pushPose();
            g.pose().translate(x + 3, y + (l.h - 12) / 2f, 0);
            g.pose().scale(0.75f, 0.75f, 1);
            g.renderItem(l.icon, 0, 0);
            g.pose().popPose();
            for (int k = 0; k < l.text.size(); k++) {
                g.pose().pushPose();
                g.pose().translate(x + 19, y + (l.h - l.text.size() * 9) / 2f + 1 + k * 9, 0);
                g.pose().scale(SIZE, SIZE, 1);
                g.drawString(font, l.text.get(k), 0, 0, l.colour, false);
                g.pose().popPose();
            }
            if (!l.command.isEmpty()) g.drawString(font, "›", x + COL - 14, y + (l.h - 8) / 2, over(l, mx, my) ? CRIMSON : MUTED, false);
        }
        Component hint = t(data.getInt("level") >= 2 ? "hint.swift" : "hint");
        g.pose().pushPose();
        g.pose().translate(left + 8, top + h - 10, 0);
        g.pose().scale(0.8f, 0.8f, 1);
        g.drawString(font, hint, 0, 0, MUTED, false);
        g.pose().popPose();
    }
}
