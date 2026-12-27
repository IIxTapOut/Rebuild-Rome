package io.github.iixtapout.rebuildrome.client;

import io.github.iixtapout.rebuildrome.trade.market.CityMarketRules;
import io.github.iixtapout.rebuildrome.trade.market.MarketNetwork;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;

/** The market of the own city: five counters, two columns of goods, how many at a time and where they go. */
public final class MarketScreen extends Screen {
    private static final int BORDER = 0xFF3B2414, GOLD = 0xFFC9A43A, PARCHMENT = 0xFFEFE2C0, DARK = 0xFFE2D1A6, HOVER = 0xFFD9C48F, CRIMSON = 0xFF7A1712, INK = 0x3B2414, MUTED = 0x7A6446,
            GREEN = 0x2F6B1E, RED = 0x9A1B12;
    private static final int W = 380, H = 252, TOP = 62, ROW = 18, ROWS = 9, COL = (W - 12) / 2, TAB_W = 71;
    private static final int[] AMOUNTS = {1, 8, 32};
    private static int group, amount;
    private static boolean pocket;

    private CompoundTag data;
    private int left, top;

    private MarketScreen(CompoundTag data) {
        super(Component.translatable("rebuildrome.market.title"));
        this.data = data;
    }

    public static void show(CompoundTag data) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof MarketScreen s) {
            s.data = data;
            s.rebuildWidgets();
        } else mc.setScreen(new MarketScreen(data));
    }

    /** Dev/autotest: another counter. */
    public static void select(int g) {
        group = g;
        if (Minecraft.getInstance().screen instanceof MarketScreen s) s.rebuildWidgets();
    }

    private ListTag groups() { return data.getList("groups", Tag.TAG_COMPOUND); }

    private CompoundTag counter() { return groups().getCompound(Math.min(group, groups().size() - 1)); }

    private static ItemStack stack(String id) { return new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(id))); }

    @Override public boolean isPauseScreen() { return false; }

    @Override
    protected void init() {
        left = (width - W) / 2;
        top = Math.max(2, (height - H) / 2);
        int y = top + H - 24;
        addRenderableWidget(RomanButton.builder(Component.translatable("rebuildrome.market.amount", AMOUNTS[amount]), b -> {
            amount = (amount + 1) % AMOUNTS.length;
            rebuildWidgets();
        }).bounds(left + 6, y, 72, 18).build());
        boolean always = counter().getBoolean("pocket");
        var to = addRenderableWidget(RomanButton.builder(Component.translatable(always || pocket ? "rebuildrome.market.to_pocket" : "rebuildrome.market.to_store"), b -> {
            pocket = !pocket;
            rebuildWidgets();
        }).bounds(left + 81, y, 138, 18).build());
        to.active = !always;
        Button stable = RomanButton.builder(Component.translatable("rebuildrome.stable.open"), b -> PacketDistributor.sendToServer(new io.github.iixtapout.rebuildrome.retinue.RetinueNetwork.Order("stable")))
                .bounds(left + 222, y, 46, 18).build();
        stable.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.translatable("rebuildrome.stable.open.hint")));
        addRenderableWidget(stable);
        if (data.getBoolean("rome")) {
            Button rome = RomanButton.builder(Component.translatable("rebuildrome.market.rome"), b -> PacketDistributor.sendToServer(new io.github.iixtapout.rebuildrome.rome.life.RomeNetwork.Act("trade")))
                    .bounds(left + 271, y, 46, 18).build();
            rome.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.translatable("rebuildrome.market.rome.hint")));
            addRenderableWidget(rome);
        }
        addRenderableWidget(RomanButton.builder(Component.translatable("gui.done"), b -> onClose()).bounds(left + W - 60, y, 54, 18).build());
    }

    private CompoundTag lotAt(double mx, double my) {
        ListTag lots = counter().getList("lots", Tag.TAG_COMPOUND);
        for (int i = 0; i < lots.size(); i++) {
            int x = left + 6 + i / ROWS * COL, y = top + TOP + i % ROWS * ROW;
            if (mx >= x && mx < x + COL - 2 && my >= y && my < y + ROW - 1) return lots.getCompound(i);
        }
        return null;
    }

    private int cost(CompoundTag lot, int lots) { return CityMarketRules.cost(lot.getInt("price"), lots, data.getDouble("factor")); }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        for (int i = 0; i < groups().size(); i++) {
            int x = left + 6 + i * (TAB_W + 3), y = top + 36;
            if (mx >= x && mx < x + TAB_W && my >= y && my < y + 20 && i != group) {
                group = i;
                sound(SoundEvents.UI_BUTTON_CLICK.value());
                rebuildWidgets();
                return true;
            }
        }
        CompoundTag lot = lotAt(mx, my);
        if (lot != null && button == 1 && lot.getInt("stock") > 0) {
            send("take " + lot.getString("item") + " " + (hasShiftDown() ? 320 : 64));
            sound(SoundEvents.ITEM_PICKUP);
            return true;
        }
        if (lot != null && button == 0 && lot.getInt("tier") <= data.getInt("tier")) {
            send("buy " + counter().getString("id") + " " + lot.getInt("index") + " " + AMOUNTS[amount] + " " + (pocket ? "pocket" : "store"));
            sound(cost(lot, 1) <= data.getInt("denarii") ? SoundEvents.VILLAGER_YES : SoundEvents.VILLAGER_NO);
            return true;
        }
        return super.mouseClicked(mx, my, button);
    }

    private void send(String command) { PacketDistributor.sendToServer(new MarketNetwork.Order(data.getInt("colony"), command)); }

    private void sound(net.minecraft.sounds.SoundEvent s) { Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(s, 1f)); }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partial) {
        super.renderBackground(g, mouseX, mouseY, partial);
        g.fill(left - 2, top - 2, left + W + 2, top + H + 2, BORDER);
        g.fill(left - 1, top - 1, left + W + 1, top + H + 1, GOLD);
        g.fill(left, top, left + W, top + H, PARCHMENT);
        g.fill(left, top, left + W, top + 56, CRIMSON);
        for (int i = 0; i < groups().size(); i++) {
            int x = left + 6 + i * (TAB_W + 3), y = top + 36;
            g.fill(x - 1, y - 1, x + TAB_W + 1, top + 56, GOLD);
            g.fill(x, y, x + TAB_W, top + (i == group ? 57 : 55), i == group ? PARCHMENT : 0xFF5A120E);
        }
        int n = counter().getList("lots", Tag.TAG_COMPOUND).size();
        for (int i = 0; i < n; i++) {
            int x = left + 6 + i / ROWS * COL, y = top + TOP + i % ROWS * ROW;
            g.fill(x, y, x + COL - 2, y + ROW - 1, (i % ROWS) % 2 == 0 ? DARK : PARCHMENT);
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        super.render(g, mouseX, mouseY, partial);
        g.drawCenteredString(font, title.copy().withStyle(ChatFormatting.BOLD), left + W / 2, top + 7, 0xE8C766);
        g.renderItem(stack("rebuildrome:denarius"), left + 8, top + 16);
        g.drawString(font, Component.literal(Integer.toString(data.getInt("denarii"))), left + 27, top + 21, 0xFFFFFF, true);
        if (data.getInt("off") > 0) {
            Component off = Component.translatable("rebuildrome.market.off", data.getInt("off"));
            g.drawString(font, off, left + W - 8 - font.width(off), top + 21, 0xE8C766, true);
        }
        for (int i = 0; i < groups().size(); i++) {
            Component name = Component.translatable("rebuildrome.market.group." + groups().getCompound(i).getString("id"));
            g.drawString(font, name, left + 6 + i * (TAB_W + 3) + (TAB_W - font.width(name)) / 2, top + 42, i == group ? 0x3B2414 : 0xE8C766, i != group);
        }
        ListTag lots = counter().getList("lots", Tag.TAG_COMPOUND);
        CompoundTag hover = lotAt(mouseX, mouseY);
        int tier = data.getInt("tier"), money = data.getInt("denarii");
        for (int i = 0; i < lots.size(); i++) {
            CompoundTag l = lots.getCompound(i);
            int x = left + 6 + i / ROWS * COL, y = top + TOP + i % ROWS * ROW;
            boolean open = l.getInt("tier") <= tier;
            if (l == hover) g.fill(x, y, x + COL - 2, y + ROW - 1, HOVER);
            ItemStack s = stack(l.getString("item"));
            g.renderItem(s, x + 1, y);
            int all = l.getInt("count") * AMOUNTS[amount];
            Component price = Component.literal(Integer.toString(cost(l, AMOUNTS[amount])));
            int px = x + COL - 18 - font.width(price);
            String name = all + " " + s.getHoverName().getString();
            int room = px - x - 24;
            if (font.width(name) > room) name = font.plainSubstrByWidth(name, room - font.width("…")) + "…";
            g.drawString(font, name, x + 20, y + 5, open ? INK : MUTED, false);
            g.drawString(font, price, px, y + 5, !open ? MUTED : cost(l, AMOUNTS[amount]) <= money ? GREEN : RED, false);
            g.pose().pushPose();
            g.pose().translate(x + COL - 16, y + 3, 0);
            g.pose().scale(0.7f, 0.7f, 1);
            g.renderItem(stack("rebuildrome:denarius"), 0, 0);
            g.pose().popPose();
        }
        if (hover != null) {
            List<Component> tip = new ArrayList<>();
            tip.add(stack(hover.getString("item")).getHoverName());
            if (hover.getInt("tier") > tier) tip.add(Component.translatable("rebuildrome.market.needs", Component.translatable(hover.getString("needs"))).withStyle(ChatFormatting.RED));
            else tip.add(Component.translatable("rebuildrome.market.buy", hover.getInt("count") * AMOUNTS[amount], cost(hover, AMOUNTS[amount])).withStyle(ChatFormatting.GRAY));
            if (!counter().getBoolean("pocket")) tip.add(Component.translatable("rebuildrome.market.stock", hover.getInt("stock"), data.getInt("capacity")).withStyle(ChatFormatting.GRAY));
            if (hover.getInt("stock") > 0) tip.add(Component.translatable("rebuildrome.market.take").withStyle(ChatFormatting.DARK_GRAY));
            g.renderComponentTooltip(font, tip, mouseX, mouseY);
        }
    }
}
