package io.github.iixtapout.rebuildrome.client;

import io.github.iixtapout.rebuildrome.rome.life.RomeNetwork;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.neoforged.neoforge.network.PacketDistributor;

/** At the bell of a harbour: which ships come and go, where to, for how much. On board: how long it still takes, and the ways to leave. */
public final class HarbourScreen extends Screen {
    private static final int BORDER = 0xFF3B2414, GOLD = 0xFFC9A43A, PARCHMENT = 0xFFEFE2C0, DARK = 0xFFE2D1A6, BLUE = 0xFF1F4668, INK = 0x3B2414, MUTED = 0x7A6446, GREEN = 0x3C6A2A;
    private static final int W = 318, ROW = 30;

    private final boolean aboard;
    private final CompoundTag data;
    private final long since = System.currentTimeMillis();
    private int left, top, h;

    private HarbourScreen(boolean aboard, CompoundTag data) {
        super(t(aboard ? "deck" : "harbour"));
        this.aboard = aboard;
        this.data = data;
    }

    static void show(boolean aboard, CompoundTag data) { Minecraft.getInstance().setScreen(new HarbourScreen(aboard, data)); }

    private static MutableComponent t(String key, Object... args) { return Component.translatable("rebuildrome.ship." + key, args); }

    private Component json(String s) { return Component.Serializer.fromJson(s, minecraft.level.registryAccess()); }

    private ListTag lines() { return data.getList("lines", Tag.TAG_COMPOUND); }

    private void send(String s) { PacketDistributor.sendToServer(new RomeNetwork.Act("sail " + s)); onClose(); }

    @Override public boolean isPauseScreen() { return false; }

    /** Seconds from now on: the page stays open while the clock runs. */
    private int left(int seconds) { return Math.max(0, seconds - (int) ((System.currentTimeMillis() - since) / 1000)); }

    private static Component span(int s) { return s >= 90 ? t("minutes", (s + 30) / 60) : t("seconds", s); }

    @Override
    protected void init() {
        h = aboard ? 92 : 62 + Math.max(1, lines().size()) * ROW + 14;
        left = (width - W) / 2;
        top = Math.max(4, (height - h) / 2);
        if (aboard) {
            boolean docked = data.getBoolean("docked");
            addRenderableWidget(RomanButton.builder(t("skip"), b -> send("skip")).bounds(left + 8, top + 66, 98, 18).build());
            addRenderableWidget(RomanButton.builder(t(docked ? "ashore" : "overboard"), b -> send(docked ? "ashore" : "overboard")).bounds(left + 110, top + 66, 98, 18).build());
            addRenderableWidget(RomanButton.builder(t("stay_on"), b -> onClose()).bounds(left + 212, top + 66, 98, 18).build());
            return;
        }
        boolean rich = minecraft.player != null && minecraft.player.getAbilities().instabuild;
        for (int k = 0; k < lines().size(); k++) {
            CompoundTag c = lines().getCompound(k);
            boolean can = rich || data.getInt("denarii") >= c.getInt("fare");
            Button go = RomanButton.builder(t("board"), b -> send("board " + c.getInt("ship") + " " + c.getString("goal"))).bounds(left + W - 134, top + 50 + k * ROW, 63, 18).build();
            go.active = can && c.getBoolean("here");
            go.setTooltip(net.minecraft.client.gui.components.Tooltip.create(t(c.getBoolean("here") ? "board.hint" : "board.wait")));
            Button fast = RomanButton.builder(t("skip"), b -> send("skip " + data.getString("from") + " " + c.getString("goal"))).bounds(left + W - 69, top + 50 + k * ROW, 63, 18).build();
            fast.active = can;
            fast.setTooltip(net.minecraft.client.gui.components.Tooltip.create(t("skip.hint")));
            addRenderableWidget(go);
            addRenderableWidget(fast);
        }
    }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float partial) {
        renderTransparentBackground(g);
        g.fill(left - 4, top - 4, left + W + 4, top + h + 4, BORDER);
        g.fill(left - 2, top - 2, left + W + 2, top + h + 2, GOLD);
        g.fill(left, top, left + W, top + h, PARCHMENT);
        g.fill(left, top, left + W, top + 19, BLUE);
        g.fill(left, top + 18, left + W, top + 19, GOLD);
        if (!aboard) for (int k = 0; k < lines().size(); k++) g.fill(left + 4, top + 45 + k * ROW, left + W - 4, top + 45 + (k + 1) * ROW - 2, DARK);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        super.render(g, mx, my, partial);
        Component head = aboard ? t("kind." + data.getString("kind")) : t("harbour.of", json(data.getString("name")));
        g.drawString(font, head.copy().withStyle(ChatFormatting.BOLD), left + 8, top + 6, 0xFFE8C766, true);
        if (aboard) {
            int y = top + 26;
            for (var line : font.split(t("deck.words", json(data.getString("name")), span(left(data.getInt("way")))), W - 16)) { g.drawString(font, line, left + 8, y, INK, false); y += 10; }
            g.drawString(font, t("deck.walk"), left + 8, top + 50, MUTED, false);
            return;
        }
        Component purse = Component.translatable("rebuildrome.senate.purse", data.getInt("denarii"));
        g.drawString(font, purse, left + W - 8 - font.width(purse), top + 6, 0xFFF6E3A8, true);
        int y = top + 24;
        for (var line : font.split(t("words"), W - 16)) { g.drawString(font, line, left + 8, y, INK, false); y += 10; }
        for (int k = 0; k < lines().size(); k++) {
            CompoundTag c = lines().getCompound(k);
            boolean here = c.getBoolean("here");
            int at = top + 49 + k * ROW;
            g.drawString(font, json(c.getString("name")).copy().withStyle(ChatFormatting.BOLD).append(Component.literal("  " + c.getInt("fare") + " D").withStyle(s -> s.withBold(false).withColor(MUTED))), left + 10, at, INK, false);
            Component when = t(here ? "leaves" : "comes", t("kind." + c.getString("kind")), span(left(c.getInt("wait"))));
            float fit = Math.min(1, (W - 148f) / font.width(when));                                  // long names in small letters, not under the button
            g.pose().pushPose();
            g.pose().translate(left + 10, at + 10 + (1 - fit) * 4, 0);
            g.pose().scale(fit, fit, 1);
            g.drawString(font, when, 0, 0, here ? GREEN : MUTED, false);
            g.pose().popPose();
        }
        if (lines().isEmpty()) g.drawString(font, t("none"), left + 10, top + 52, MUTED, false);
        int men = data.getInt("men");
        g.drawString(font, men == 0 ? t("alone") : t("men", men), left + 8, top + h - 13, MUTED, false);
    }
}
