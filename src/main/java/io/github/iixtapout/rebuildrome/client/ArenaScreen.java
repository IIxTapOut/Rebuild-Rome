package io.github.iixtapout.rebuildrome.client;

import io.github.iixtapout.rebuildrome.arena.ArenaNetwork;
import io.github.iixtapout.rebuildrome.arena.ArenaRules;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;

/** The lanista's menu: the career in the arena on the left, today's pair with its odds and the great games on the right. */
public final class ArenaScreen extends Screen {
    private static final int BORDER = 0xFF3B2414, GOLD = 0xFFC9A43A, PARCHMENT = 0xFFEFE2C0, DARK = 0xFFE2D1A6, HOVER = 0xFFD9C48F, CRIMSON = 0xFF7A1712, INK = 0x3B2414, MUTED = 0x7A6446,
            GREEN = 0x2F6B1E, RED = 0x9A1B12;
    private static final int W = 392, H = 286, HEAD = 46, ROW = 15, LIST_W = 212;

    private CompoundTag data;
    private int left, top, selected = -1;

    private ArenaScreen(CompoundTag data) {
        super(Component.translatable("rebuildrome.arena.title"));
        this.data = data;
    }

    public static void show(CompoundTag data) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof ArenaScreen s) {
            s.data = data;
            s.rebuildWidgets();
        } else mc.setScreen(new ArenaScreen(data));
    }

    private ListTag bouts() { return data.getList("bouts", Tag.TAG_COMPOUND); }

    private ListTag pair() { return data.getList("pair", Tag.TAG_COMPOUND); }

    private int stage() { return data.getInt("stage"); }

    /** The career, and behind it the challenge that never ends. */
    private int rows() { return bouts().size() + 1; }

    private boolean open(int row) { return row <= stage(); }

    private static ItemStack stack(String id) { return new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(id))); }

    private int cardTop(int side) { return top + HEAD + 18 + side * 52; }

    private int right() { return left + LIST_W + 10; }

    private void send(String command) {
        PacketDistributor.sendToServer(new ArenaNetwork.Order(data.getInt("colony"), command));
        onClose();
    }

    @Override
    protected void init() {
        left = (width - W) / 2;
        top = Math.max(2, (height - H) / 2);
        if (selected < 0 || selected >= rows()) selected = Math.min(stage(), bouts().size());
        boolean busy = data.getBoolean("busy");
        Button fight = RomanButton.builder(Component.translatable(selected < stage() ? "rebuildrome.arena.again" : "rebuildrome.arena.enter"),
                b -> send(selected == bouts().size() ? "challenge" : "fight " + selected)).bounds(left + 8, top + H - 28, LIST_W - 8, 20).build();
        fight.active = !busy && open(selected);
        fight.setTooltip(Tooltip.create(Component.translatable("rebuildrome.arena.enter.hint")));
        addRenderableWidget(fight);
        int x = right(), w = left + W - 8 - x;
        for (int s = 0; s < Math.min(2, pair().size()); s++)
            for (int k = 0; k < ArenaRules.STAKES.length; k++) {
                int side = s, stake = ArenaRules.STAKES[k], bw = (w - 34) / 3;
                Button b = RomanButton.builder(Component.literal(stake + " D"), q -> send("bet " + side + " " + stake)).bounds(x + 30 + k * (bw + 2), cardTop(s) + 27, bw, 16).build();
                b.active = !busy && data.getInt("denarii") >= stake;
                b.setTooltip(Tooltip.create(Component.translatable("rebuildrome.arena.bet.hint", stake, ArenaRules.payout(stake, pair().getCompound(s).getInt("odds")))));
                addRenderableWidget(b);
            }
        Button watch = RomanButton.builder(Component.translatable("rebuildrome.arena.just_watch"), b -> send("watch")).bounds(x, cardTop(2) + 2, w, 18).build();
        watch.active = !busy;
        addRenderableWidget(watch);
        int rest = data.getInt("rest"), price = data.getInt("games");
        Button games = RomanButton.builder(rest > 0 ? Component.translatable("rebuildrome.arena.games.wait", rest) : Component.translatable("rebuildrome.arena.games.button", price), b -> send("games"))
                .bounds(x, top + H - 28, w, 20).build();
        games.active = !busy && rest == 0 && data.getInt("denarii") >= price;
        games.setTooltip(Tooltip.create(Component.translatable("rebuildrome.arena.games.hint")));
        if (data.getInt("colony") >= 0) addRenderableWidget(games);        // in Rome the aedile gives them, by a vote of the senate
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        int row = (int) Math.floor((my - top - HEAD - 16) / ROW);
        if (mx >= left + 6 && mx < left + LIST_W && row >= 0 && row < rows() && row != selected) {
            selected = row;
            rebuildWidgets();
            Minecraft.getInstance().getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK, 1f));
            return true;
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float pt) {
        super.renderBackground(g, mx, my, pt);
        g.fill(left - 4, top - 4, left + W + 4, top + H + 4, BORDER);
        g.fill(left - 2, top - 2, left + W + 2, top + H + 2, GOLD);
        g.fill(left, top, left + W, top + H, PARCHMENT);
        g.fill(left, top, left + W, top + HEAD - 6, CRIMSON);
        g.fill(left, top + HEAD - 7, left + W, top + HEAD - 6, GOLD);
        g.fill(left + LIST_W + 3, top + HEAD, left + LIST_W + 4, top + H - 6, 0xFFBFAF8A);
        for (int s = 0; s < Math.min(2, pair().size()); s++) g.fill(right(), cardTop(s), left + W - 8, cardTop(s) + 48, DARK);       // under the buttons
    }

    private MutableComponent names(ListTag foes) {
        MutableComponent c = Component.empty();
        for (int i = 0; i < foes.size(); i++) c.append(i > 0 ? ", " : "").append(Component.translatable("rebuildrome.unit." + foes.getCompound(i).getString("id")));
        return c;
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        super.render(g, mx, my, pt);
        g.drawCenteredString(font, Component.translatable("rebuildrome.arena.title").withStyle(ChatFormatting.BOLD), left + W / 2, top + 6, 0xFFE8C766);
        // favour of the crowd
        int bx = left + W / 2 - 60, favour = (int) Math.round(data.getDouble("favour"));
        Component f = Component.translatable("rebuildrome.arena.favour", favour);
        g.drawString(font, f, bx - font.width(f) - 8, top + 23, 0xFFF3E6C4, false);
        g.fill(bx - 1, top + 23, bx + 121, top + 31, GOLD);
        g.fill(bx, top + 24, bx + 120, top + 30, 0xFF4A1410);
        g.fill(bx, top + 24, bx + favour * 120 / 100, top + 30, 0xFFE0A93A);
        Component money = Component.translatable("rebuildrome.recruit.denarii", data.getInt("denarii"));
        g.drawString(font, money, left + W - 10 - font.width(money), top + 23, 0xFFF3E6C4, false);

        List<Component> tip = new ArrayList<>();
        if (mx >= bx && mx < bx + 120 && my >= top + 21 && my < top + 33) tip.add(Component.translatable("rebuildrome.arena.favour.hint"));
        // the career
        g.drawString(font, Component.translatable("rebuildrome.arena.career", data.getInt("wins")).withStyle(ChatFormatting.BOLD), left + 8, top + HEAD + 3, INK, false);
        for (int i = 0; i < rows(); i++) {
            int y = top + HEAD + 16 + i * ROW;
            boolean endless = i == bouts().size(), won = i < stage(), can = open(i);
            CompoundTag b = endless ? new CompoundTag() : bouts().getCompound(i);
            ListTag foes = endless ? data.getList("challengers", Tag.TAG_COMPOUND) : b.getList("foes", Tag.TAG_COMPOUND);
            boolean over = mx >= left + 6 && mx < left + LIST_W && my >= y && my < y + ROW;
            g.fill(left + 6, y, left + LIST_W, y + ROW - 1, i == selected ? HOVER : i % 2 == 0 ? DARK : PARCHMENT);
            g.drawString(font, won ? "✔" : can ? "▶" : "·", left + 9, y + 4, won ? GREEN : can ? 0xB07A10 : MUTED, false);
            for (int k = 0; k < Math.min(endless ? 1 : 2, foes.size()); k++) g.renderItem(stack(foes.getCompound(k).getString(foes.getCompound(k).getString("id").equals("tiro") || foes.getCompound(k).getString("id").equals("retiarius") ? "weapon" : "icon")), left + 19 + k * 13, y);
            Component name = endless ? Component.translatable("rebuildrome.arena.challenge") : names(foes);
            g.drawString(font, font.plainSubstrByWidth(name.getString(), 112), left + 50, y + 4, can ? INK : MUTED, false);
            String pay = (endless ? data.getInt("challenge") : b.getInt("denarii")) + " D";
            g.drawString(font, pay, left + LIST_W - 6 - font.width(pay), y + 4, can ? 0x8A6410 : MUTED, false);
            if (over) {
                if (endless) {
                    tip.add(Component.translatable(can ? "rebuildrome.arena.challenge.hint" : "rebuildrome.arena.challenge.locked", data.getInt("row"), data.getInt("best")));
                    if (can) tip.add(names(foes).withStyle(ChatFormatting.GRAY));
                } else {
                    tip.add(Component.translatable("rebuildrome.arena.bout", i + 1).append(": ").append(names(foes)));
                    for (int k = 0; k < foes.size(); k++) if (k == 0 || !foes.getCompound(k).getString("id").equals(foes.getCompound(0).getString("id")))
                        tip.add(Component.translatable("rebuildrome.arena.kind." + foes.getCompound(k).getString("id")).withStyle(ChatFormatting.GRAY));
                    if (!won) {
                        tip.add(Component.translatable("rebuildrome.arena.glory", b.getInt("glory")).withStyle(ChatFormatting.GOLD));
                        if (!b.getString("gift").isEmpty()) tip.add(Component.translatable("rebuildrome.arena.first_gift", stack(b.getString("gift")).getHoverName()).withStyle(ChatFormatting.GOLD));
                    }
                }
            }
        }
        // today's pair
        int x = right(), w = left + W - 8 - x;
        g.drawString(font, Component.translatable("rebuildrome.arena.today").withStyle(ChatFormatting.BOLD), x, top + HEAD + 3, INK, false);
        for (int s = 0; s < Math.min(2, pair().size()); s++) {
            CompoundTag c = pair().getCompound(s);
            int y = cardTop(s);
            g.renderItem(stack(c.getString("icon")), x + 6, y + 5);
            g.renderItem(stack(c.getString("weapon")), x + 6, y + 25);
            g.drawString(font, Component.literal(c.getString("name")).withStyle(ChatFormatting.BOLD), x + 30, y + 5, INK, false);
            g.drawString(font, Component.translatable("rebuildrome.unit." + c.getString("id")), x + 30, y + 16, MUTED, false);
            Component odds = Component.translatable("rebuildrome.arena.odds", c.getInt("odds") / 10 + "," + c.getInt("odds") % 10);
            g.drawString(font, odds, x + w - 5 - font.width(odds), y + 5, 0x8A6410, false);
            if (mx >= x && mx < x + w && my >= y && my < y + 26) tip.add(Component.translatable("rebuildrome.arena.kind." + c.getString("id")));
        }
        int y = cardTop(2) + 28;
        g.drawString(font, Component.translatable("rebuildrome.arena.games").withStyle(ChatFormatting.BOLD), x, y, INK, false);
        for (var line : font.split(Component.translatable(data.getInt("colony") >= 0 ? "rebuildrome.arena.games.text" : "rebuildrome.arena.games.rome"), w)) g.drawString(font, line, x, y += 11, MUTED, false);
        if (data.getBoolean("busy")) g.drawCenteredString(font, Component.translatable("rebuildrome.arena.busy"), left + LIST_W / 2, top + H - 40, RED);
        if (!tip.isEmpty()) g.renderComponentTooltip(font, tip, mx, my);
    }

    @Override public boolean isPauseScreen() { return false; }
}
