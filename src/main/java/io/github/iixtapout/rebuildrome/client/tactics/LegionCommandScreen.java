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

/** Command menu of the legion in the field: whom it concerns, tactics, orders; click or press the number, Tab changes the group. */
public final class LegionCommandScreen extends Screen {
    private static final int CARD = 78, GAP = 6, TACTIC_H = 58, ORDER_H = 40, PAD = 10, TAB_H = 18;
    private static final int BORDER = 0xFF3B2414, GOLD = 0xFFC9A43A, PARCHMENT = 0xFFEFE2C0, DARK = 0xFFE2D1A6, CRIMSON = 0xFF7A1712,
            INK = 0x3B2414, MUTED = 0x7A6446, RED = 0xA01E14, GREEN = 0x2E6B1F;
    private static final String[] ORDERS = {"advance", "follow", "hold", "patrol", "charge", "loose"};

    private static final String[] GROUPS = {"all", "foot", "shooters", "riders"};
    /** Group the next order is for; stays as it was last time. */
    private static String group = "all";

    private record Card(String id, int x, int y, int w, int h, boolean tactic, boolean active, int men, int min) {}

    private final CompoundTag data;
    private final List<Card> cards = new ArrayList<>();
    private int left, top, w, h, card;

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
        card = Math.min(CARD, (width - 16 - 2 * PAD - (ORDERS.length - 1) * GAP) / ORDERS.length);
        w = ORDERS.length * card + (ORDERS.length - 1) * GAP + 2 * PAD;
        h = 26 + TAB_H + 8 + TACTIC_H + 14 + ORDER_H + 22 + PAD;
        if (men(group) == 0) group = "all";
        boolean riders = group.equals("riders");
        String now = data.getString(riders ? "riderActive" : "active"), mode = data.getString(riders ? "riderMode" : "mode");
        int row = top() + 26 + TAB_H + 8;
        left = (width - w) / 2;
        ListTag tactics = group.equals("shooters") ? new ListTag() : data.getList(riders ? "riderTactics" : "tactics", Tag.TAG_COMPOUND);
        int n = tactics.size(), tw = n == 0 ? 0 : Math.min(98, (w - 2 * PAD - (n - 1) * GAP) / n);
        int x = left + (w - (n * tw + (n - 1) * GAP)) / 2;
        for (Tag t : tactics) {
            CompoundTag c = (CompoundTag) t;
            cards.add(new Card(c.getString("id"), x, row, tw, TACTIC_H, true, c.getString("id").equals(now), c.getInt("men"), c.getInt("min")));
            x += tw + GAP;
        }
        x = left + PAD;
        for (String o : ORDERS) {
            boolean active = !group.equals("shooters") && !now.isEmpty() && (o.equals("hold") && mode.equals("hold") || o.equals("follow") && mode.equals("follow") || o.equals("advance") && mode.equals("march"));
            cards.add(new Card(o, x, row + TACTIC_H + 14, card, ORDER_H, false, active, o.equals("patrol") && !data.getBoolean("town") ? 0 : men(group), 1));
            x += card + GAP;
        }
    }

    /** Low on the screen, so the battlefield stays visible. */
    private int top() { return top = height - h - 48; }

    private int men(String g) { return data.getCompound("groups").getInt(g); }

    private int tabWidth() { return (w - 2 * PAD - 3 * GAP) / 4; }

    private void turnTo(String g) {
        if (men(g) == 0) return;
        group = g;
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.2f));
        init();
    }

    private boolean usable(Card c) {
        return c.men() >= c.min();
    }

    private void choose(Card c) {
        if (!usable(c)) {
            Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.VILLAGER_NO, 1f));
            return;
        }
        PacketDistributor.sendToServer(new TacticsNetwork.Order(group.equals("all") ? c.id() : group + "/" + c.id()));
        onClose();
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        for (int i = 0; i < 4; i++) {
            int x = left + PAD + i * (tabWidth() + GAP);
            if (mx >= x && mx < x + tabWidth() && my >= top + 26 && my < top + 26 + TAB_H) { turnTo(GROUPS[i]); return true; }
        }
        for (Card c : cards) if (mx >= c.x() && mx < c.x() + c.w() && my >= c.y() && my < c.y() + c.h()) { choose(c); return true; }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        int i = key == GLFW.GLFW_KEY_0 ? 9 : key >= GLFW.GLFW_KEY_1 && key <= GLFW.GLFW_KEY_9 ? key - GLFW.GLFW_KEY_1 : -1;
        if (i >= 0 && i < cards.size()) { choose(cards.get(i)); return true; }
        if (key == GLFW.GLFW_KEY_TAB || key == GLFW.GLFW_KEY_LEFT || key == GLFW.GLFW_KEY_RIGHT) {
            int at = List.of(GROUPS).indexOf(group), step = key == GLFW.GLFW_KEY_LEFT ? 3 : 1;
            for (int k = 1; k < 4; k++) if (men(GROUPS[(at + k * step) % 4]) > 0) { turnTo(GROUPS[(at + k * step) % 4]); break; }
            return true;
        }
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
        for (int i = 0; i < 4; i++) {
            int x = left + PAD + i * (tabWidth() + GAP), y = top + 26, n = men(GROUPS[i]);
            boolean on = GROUPS[i].equals(group), over = mx >= x && mx < x + tabWidth() && my >= y && my < y + TAB_H;
            g.fill(x - 1, y - 1, x + tabWidth() + 1, y + TAB_H + 1, on ? CRIMSON : over && n > 0 ? GOLD : BORDER);
            g.fill(x, y, x + tabWidth(), y + TAB_H, on ? CRIMSON : DARK);
            Component label = Component.translatable("rebuildrome.tactics.group." + GROUPS[i], n);
            g.drawString(font, label, x + (tabWidth() - font.width(label)) / 2, y + 5, on ? 0xFFE8C766 : n > 0 ? INK : 0xB0A080, false);
        }
        if (group.equals("shooters")) {
            int y = top + 26 + TAB_H + 14;
            for (FormattedCharSequence line : font.split(Component.translatable("rebuildrome.tactics.shooters"), w - 6 * PAD)) { g.drawString(font, line, left + (w - font.width(line)) / 2, y, INK, false); y += 11; }
        }
        Card hover = null;
        for (int i = 0; i < cards.size(); i++) {
            Card c = cards.get(i);
            boolean over = mx >= c.x() && mx < c.x() + c.w() && my >= c.y() && my < c.y() + c.h(), ok = usable(c);
            if (over) hover = c;
            g.fill(c.x() - 1, c.y() - 1, c.x() + c.w() + 1, c.y() + c.h() + 1, c.active() ? CRIMSON : over && ok ? GOLD : BORDER);
            g.fill(c.x(), c.y(), c.x() + c.w(), c.y() + c.h(), c.active() ? 0xFFF6E3A8 : over && ok ? 0xFFF6EBCB : DARK);
            g.drawString(font, String.valueOf((i + 1) % 10), c.x() + 3, c.y() + 3, MUTED, false);
            float scale = c.tactic() ? 1.6f : 1.1f;
            g.pose().pushPose();
            g.pose().translate(c.x() + c.w() / 2f - 8 * scale, c.y() + (c.tactic() ? 5 : 5), 0);
            g.pose().scale(scale, scale, 1);
            g.renderItem(TacticIcons.of(c.id()), 0, 0);
            g.pose().popPose();
            Component name = Component.translatable(c.tactic() ? "rebuildrome.tactic." + c.id() : "rebuildrome.tactics.order." + c.id());
            float fit = Math.min(1, (c.w() - 6f) / font.width(name));
            g.pose().pushPose();
            g.pose().translate(c.x() + (c.w() - font.width(name) * fit) / 2, c.y() + (c.tactic() ? 34 : 27) + (1 - fit) * 4, 0);
            g.pose().scale(fit, fit, 1);
            g.drawString(font, name, 0, 0, ok ? INK : MUTED, false);
            g.pose().popPose();
            if (c.tactic()) {
                Component need = Component.translatable("rebuildrome.tactics.men", c.men(), c.min());
                g.drawString(font, need, c.x() + (c.w() - font.width(need)) / 2, c.y() + 46, ok ? GREEN : RED, false);
            }
        }
        Component hint = hover == null ? Component.translatable("rebuildrome.tactics.hint")
                : Component.translatable("rebuildrome.tactics.help." + hover.id() + (group.equals("riders") && hover.tactic() ? ".riders" : ""));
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
