package io.github.iixtapout.rebuildrome.client.tactics;

import io.github.iixtapout.rebuildrome.military.tactics.TacticsNetwork;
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
import net.minecraft.util.FormattedCharSequence;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

/** Command menu of the legion in the field: tactics on top, orders below; click or press the number. */
public final class LegionCommandScreen extends Screen {
    private static final int CARD = 78, GAP = 6, TACTIC_H = 58, ORDER_H = 40, PAD = 10;
    private static final int BORDER = 0xFF3B2414, GOLD = 0xFFC9A43A, PARCHMENT = 0xFFEFE2C0, DARK = 0xFFE2D1A6, CRIMSON = 0xFF7A1712,
            INK = 0x3B2414, MUTED = 0x7A6446, RED = 0xA01E14, GREEN = 0x2E6B1F;
    private static final String[] ORDERS = {"advance", "follow", "hold", "charge", "loose"};

    private record Card(String id, int x, int y, int w, int h, boolean tactic, boolean active, int men, int min) {}

    private final CompoundTag data;
    private final List<Card> cards = new ArrayList<>();
    private int left, top, w, h;

    private LegionCommandScreen(CompoundTag data) {
        super(Component.translatable("rebuildrome.tactics.title"));
        this.data = data;
    }

    public static void show(CompoundTag data) {
        Minecraft.getInstance().setScreen(new LegionCommandScreen(data));
    }

    @Override
    protected void init() {
        cards.clear();
        w = ORDERS.length * CARD + (ORDERS.length - 1) * GAP + 2 * PAD;
        h = 26 + TACTIC_H + 14 + ORDER_H + 22 + PAD;
        left = (width - w) / 2;
        top = height - h - 48;                                         // low, so the battlefield stays visible
        ListTag tactics = data.getList("tactics", Tag.TAG_COMPOUND);
        int n = tactics.size(), tw = n == 0 ? 0 : Math.min(130, (w - 2 * PAD - (n - 1) * GAP) / n);
        int x = left + (w - (n * tw + (n - 1) * GAP)) / 2;
        for (Tag t : tactics) {
            CompoundTag c = (CompoundTag) t;
            cards.add(new Card(c.getString("id"), x, top + 26, tw, TACTIC_H, true, c.getString("id").equals(data.getString("active")), c.getInt("men"), c.getInt("min")));
            x += tw + GAP;
        }
        x = left + PAD;
        for (String o : ORDERS) {
            boolean active = !data.getString("active").isEmpty() && (o.equals("hold") && data.getString("mode").equals("hold")
                    || o.equals("follow") && data.getString("mode").equals("follow") || o.equals("advance") && data.getString("mode").equals("march"));
            cards.add(new Card(o, x, top + 26 + TACTIC_H + 14, CARD, ORDER_H, false, active, data.getInt("soldiers"), 1));
            x += CARD + GAP;
        }
    }

    private boolean usable(Card c) {
        return c.men() >= c.min();
    }

    private void choose(Card c) {
        if (!usable(c)) {
            Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.VILLAGER_NO, 1f));
            return;
        }
        PacketDistributor.sendToServer(new TacticsNetwork.Order(c.id()));
        onClose();
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        for (Card c : cards) if (mx >= c.x() && mx < c.x() + c.w() && my >= c.y() && my < c.y() + c.h()) { choose(c); return true; }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        int i = key >= GLFW.GLFW_KEY_1 && key <= GLFW.GLFW_KEY_9 ? key - GLFW.GLFW_KEY_1 : -1;
        if (i >= 0 && i < cards.size()) { choose(cards.get(i)); return true; }
        if (TacticsClient.MENU.matches(key, scan)) { onClose(); return true; }
        return super.keyPressed(key, scan, mods);
    }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float partial) {
        g.fill(left - 4, top - 4, left + w + 4, top + h + 4, BORDER);
        g.fill(left - 2, top - 2, left + w + 2, top + h + 2, GOLD);
        g.fill(left, top, left + w, top + h, PARCHMENT);
        g.fill(left, top, left + w, top + 19, CRIMSON);
        g.fill(left, top + 18, left + w, top + 19, GOLD);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        super.render(g, mx, my, partial);
        g.drawString(font, title.copy().withStyle(ChatFormatting.BOLD), left + PAD, top + 6, 0xFFE8C766, true);
        Component men = Component.translatable("rebuildrome.tactics.soldiers", data.getInt("soldiers"), data.getInt("riders"));
        g.drawString(font, men, left + w - PAD - font.width(men), top + 6, 0xFFF3E6C4, false);
        Card hover = null;
        for (int i = 0; i < cards.size(); i++) {
            Card c = cards.get(i);
            boolean over = mx >= c.x() && mx < c.x() + c.w() && my >= c.y() && my < c.y() + c.h(), ok = usable(c);
            if (over) hover = c;
            g.fill(c.x() - 1, c.y() - 1, c.x() + c.w() + 1, c.y() + c.h() + 1, c.active() ? CRIMSON : over && ok ? GOLD : BORDER);
            g.fill(c.x(), c.y(), c.x() + c.w(), c.y() + c.h(), c.active() ? 0xFFF6E3A8 : over && ok ? 0xFFF6EBCB : DARK);
            g.drawString(font, String.valueOf(i + 1), c.x() + 3, c.y() + 3, MUTED, false);
            float scale = c.tactic() ? 1.6f : 1.1f;
            g.pose().pushPose();
            g.pose().translate(c.x() + c.w() / 2f - 8 * scale, c.y() + (c.tactic() ? 5 : 5), 0);
            g.pose().scale(scale, scale, 1);
            g.renderItem(TacticIcons.of(c.id()), 0, 0);
            g.pose().popPose();
            Component name = Component.translatable(c.tactic() ? "rebuildrome.tactic." + c.id() : "rebuildrome.tactics.order." + c.id());
            g.drawString(font, name, c.x() + (c.w() - font.width(name)) / 2, c.y() + (c.tactic() ? 34 : 27), ok ? INK : MUTED, false);
            if (c.tactic()) {
                Component need = Component.translatable("rebuildrome.tactics.men", c.men(), c.min());
                g.drawString(font, need, c.x() + (c.w() - font.width(need)) / 2, c.y() + 46, ok ? GREEN : RED, false);
            }
        }
        Component hint = hover == null ? Component.translatable("rebuildrome.tactics.hint")
                : Component.translatable("rebuildrome.tactics.help." + hover.id());
        int y = top + h - 24;
        for (FormattedCharSequence line : font.split(hint, w - 2 * PAD)) {
            g.drawString(font, line, left + PAD, y, MUTED, false);
            y += 10;
            if (y > top + h - 10) break;
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
