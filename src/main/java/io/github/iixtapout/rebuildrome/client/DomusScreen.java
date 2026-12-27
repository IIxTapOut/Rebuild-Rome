package io.github.iixtapout.rebuildrome.client;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.domus.DomusNetwork;
import io.github.iixtapout.rebuildrome.domus.DomusRules;
import io.github.iixtapout.rebuildrome.domus.DomusRules.Piece;
import io.github.iixtapout.rebuildrome.domus.DomusRules.Slot;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;

/** Plan of the player's house in Rome: on the left the ground with what stands on it, on the right what can be built there, with a picture of every part. */
public final class DomusScreen extends Screen {
    private static final int BORDER = 0xFF3B2414, GOLD = 0xFFC9A43A, PARCHMENT = 0xFFEFE2C0, DARK = 0xFFE2D1A6, CRIMSON = 0xFF7A1712, INK = 0x3B2414, MUTED = 0x7A6446, BAD = 0xA01E14;
    private static final int W = 428, H = 244, PLAN = 190;
    /** Pictures as {@code tools/roma/aeterna_domus.py} draws them. */
    private static final int PW = 160, PH = 140;

    private static Slot slot = Slot.HOUSE;
    private CompoundTag data;
    private final Map<Slot, Piece> stands = new EnumMap<>(Slot.class);
    private final Map<Slot, Integer> levels = new EnumMap<>(Slot.class);
    /** Wing looked at for the chosen place, null = the choice of them. */
    private Piece look;
    private int left, top;
    private boolean sure;

    private DomusScreen(CompoundTag data) {
        super(Component.translatable("rebuildrome.domus.title"));
        take(data);
    }

    public static void show(CompoundTag data) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof DomusScreen open) {
            open.take(data);
            open.rebuildWidgets();
        } else mc.setScreen(new DomusScreen(data));
    }

    /** For the test client: {@code <slot> [piece]}. */
    public static void devPick(String s, String p) {
        if (!(Minecraft.getInstance().screen instanceof DomusScreen d)) return;
        slot = Slot.valueOf(s);
        d.look = p == null ? d.stands.get(slot) : Piece.valueOf(p);
        d.rebuildWidgets();
    }

    private void take(CompoundTag d) {
        data = d;
        stands.clear();
        levels.clear();
        sure = false;
        CompoundTag s = d.getCompound("stands");
        for (String k : s.getAllKeys()) {
            String[] v = s.getString(k).split(":");
            stands.put(Slot.valueOf(k), Piece.valueOf(v[0]));
            levels.put(Slot.valueOf(k), Integer.parseInt(v[1]));
        }
        look = stands.get(slot);
    }

    @Override public boolean isPauseScreen() { return false; }

    private static Component t(String key, Object... args) { return Component.translatable("rebuildrome.domus." + key, args); }

    private static Component name(Piece p, int level) { return level > 1 ? t("gilded", t("piece." + p.path())) : t("piece." + p.path()); }

    private int price(Piece p, int level) { return data.getList("prices", Tag.TAG_COMPOUND).getCompound(p.ordinal()).getInt(Integer.toString(level)); }

    private String blocked(Piece p) {
        int next = stands.get(slot) == p ? levels.getOrDefault(slot, 1) + 1 : 1;
        return !data.getBoolean("mine") ? "not_yours" : !data.getBoolean("here") ? "come" : DomusRules.blocked(data.getInt("office"), stands, levels, slot, p, data.getInt("denarii"), next > 2 ? 0 : price(p, next));
    }

    private Piece piece() { return slot == Slot.HOUSE ? Piece.ATRIUM : slot == Slot.COURT ? Piece.PERISTYL : look; }

    @Override
    protected void init() {
        left = (width - W) / 2;
        top = Math.max(4, (height - H) / 2);
        int x = left + PLAN + 16, w = W - PLAN - 24, y = top + H - 24;
        Piece p = piece();
        if (p == null) return;
        boolean here = stands.get(slot) == p;
        int now = here ? levels.getOrDefault(slot, 1) : 0;
        String why = blocked(p);
        if (now < DomusRules.LEVELS) {
            Component label = t(now == 0 ? stands.containsKey(slot) ? "swap" : "build" : "gild", price(p, now + 1));
            Button b = RomanButton.builder(label, q -> PacketDistributor.sendToServer(new DomusNetwork.Act("build " + slot + " " + p))).bounds(x, y, here && slot.wing() ? w - 74 : w, 18).build();
            b.active = why.isEmpty();
            if (!why.isEmpty()) b.setTooltip(Tooltip.create(why.equals("not_yours") ? t("not_yours") : why.equals("come") ? t("come") : t("blocked." + why)));
            addRenderableWidget(b);
        }
        if (slot.wing() && here) {
            Button raze = RomanButton.builder(sure ? t("raze.sure").copy().withStyle(ChatFormatting.RED) : t("raze"), q -> {
                if (sure) PacketDistributor.sendToServer(new DomusNetwork.Act("raze " + slot)); else { sure = true; rebuildWidgets(); }
            }).bounds(now < DomusRules.LEVELS ? x + w - 70 : x, y, now < DomusRules.LEVELS ? 70 : w, 18).build();
            raze.active = data.getBoolean("mine") && data.getBoolean("here");
            raze.setTooltip(Tooltip.create(t("raze.hint")));
            addRenderableWidget(raze);
        }
        if (slot.wing()) addRenderableWidget(RomanButton.builder(t(here ? "others" : "back"), q -> { look = null; rebuildWidgets(); }).bounds(x + w - 58, top + 23, 58, 14).build());
    }

    // ------------------------------------------------------------------ the ground

    private static final double SCALE = 2.95;

    private int px(double v) { return left + 9 + (int) Math.round(v * SCALE); }

    private int py(double v) { return top + 60 + (int) Math.round(v * SCALE); }

    private static int[] rect(Slot s) { return s.wing() ? new int[]{s.x + (s.turned ? 1 : 0), s.z, s.x + (s.turned ? 20 : 19), s.z + 21} : new int[]{s.x, s.z, s.x + 21, s.z + (s == Slot.HOUSE ? 22 : 21)}; }

    private static ResourceLocation picture(String name) { return ResourceLocation.fromNamespaceAndPath(RebuildRome.MOD_ID, "textures/gui/domus/" + name + ".png"); }

    private static void picture(GuiGraphics g, String name, int x, int y, int w) {
        int h = w * PH / PW;
        g.blit(picture(name), x, y, w, h, 0, 0, PW, PH, PW, PH);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (super.mouseClicked(mx, my, button)) return true;
        for (Slot s : Slot.values()) {
            int[] r = rect(s);
            if (mx < px(r[0]) || mx >= px(r[2]) || my < py(r[1]) || my >= py(r[3])) continue;
            slot = s;
            look = stands.get(s);
            sure = false;
            click();
            rebuildWidgets();
            return true;
        }
        if (slot.wing() && look == null) for (int i = 0; i < Piece.WINGS.size(); i++) {
            int[] c = cell(i);
            if (mx < c[0] || mx >= c[0] + c[2] || my < c[1] || my >= c[1] + c[3]) continue;
            look = Piece.WINGS.get(i);
            click();
            rebuildWidgets();
            return true;
        }
        return false;
    }

    private void click() { minecraft.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1)); }

    private int[] cell(int i) {
        int x = left + PLAN + 16, w = (W - PLAN - 24 - 9) / 4;
        return new int[]{x + i % 4 * (w + 3), top + 42 + i / 4 * 64, w, 61};
    }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float partial) {
        renderTransparentBackground(g);
        g.fill(left - 4, top - 4, left + W + 4, top + H + 4, BORDER);
        g.fill(left - 2, top - 2, left + W + 2, top + H + 2, GOLD);
        g.fill(left, top, left + W, top + H, PARCHMENT);
        g.fill(left, top, left + W, top + 19, CRIMSON);
        g.fill(left, top + 18, left + W, top + 19, GOLD);
        // the ground with its wall
        g.fill(px(0) - 2, py(0) - 2, px(61) + 2, py(45) + 2, BORDER);
        g.fill(px(0), py(0), px(61), py(45), 0xFF7E9A4C);
        for (int i = 0; i < 90; i++) g.fill(px((i * 37) % 61), py((i * 23) % 45), px((i * 37) % 61) + 1, py((i * 23) % 45) + 1, i % 3 == 0 ? 0xFFB8C46A : 0xFF6B8640);
        g.fill(px(27), py(44), px(34), py(45) + 2, 0xFFD9C9A0);                       // way to the street
        Slot over = null;
        for (Slot s : Slot.values()) {
            int[] r = rect(s);
            int x0 = px(r[0]), y0 = py(r[1]), x1 = px(r[2]), y1 = py(r[3]);
            boolean hover = mx >= x0 && mx < x1 && my >= y0 && my < y1, has = stands.containsKey(s);
            if (hover) over = s;
            if (has) g.fill(x0 + 1, y0 + 1, x1 - 1, y1 - 1, levels.getOrDefault(s, 1) > 1 ? 0xFFF0D98A : 0xFFE6D3B4);
            else if (hover || s == slot) g.fill(x0 + 1, y0 + 1, x1 - 1, y1 - 1, 0x40FFFFFF);
            if (has) picture(g, stands.get(s).path() + levels.getOrDefault(s, 1), x0 + 1, y0 + (y1 - y0 - (x1 - x0 - 2) * PH / PW) / 2, x1 - x0 - 2);
            else if (!open(s)) g.drawCenteredString(font, "–", (x0 + x1) / 2, (y0 + y1) / 2 - 4, 0xFFD8D2B0);
            else g.drawCenteredString(font, "+", (x0 + x1) / 2, (y0 + y1) / 2 - 4, 0xFFFFFFFF);
            g.renderOutline(x0, y0, x1 - x0, y1 - y0, s == slot ? CRIMSON : hover ? GOLD : 0x603B2414);
            if (s == slot) g.renderOutline(x0 + 1, y0 + 1, x1 - x0 - 2, y1 - y0 - 2, GOLD);
        }
        if (slot.wing() && look == null) for (int i = 0; i < Piece.WINGS.size(); i++) {
            int[] c = cell(i);
            boolean hover = mx >= c[0] && mx < c[0] + c[2] && my >= c[1] && my < c[1] + c[3], used = stands.containsValue(Piece.WINGS.get(i));
            g.fill(c[0], c[1], c[0] + c[2], c[1] + c[3], hover ? 0xFFF6E3A8 : DARK);
            g.renderOutline(c[0], c[1], c[2], c[3], hover ? CRIMSON : used ? GOLD : 0xFFBFAF8A);
            picture(g, Piece.WINGS.get(i).path() + "1", c[0] + (c[2] - 52) / 2, c[1] + 2, 52);
        }
    }

    private boolean open(Slot s) { return s.needs() == null || stands.containsKey(s.needs()); }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        super.render(g, mx, my, partial);
        g.drawString(font, title.copy().withStyle(ChatFormatting.BOLD), left + 8, top + 6, 0xFFE8C766, true);
        int coins = data.getInt("denarii");
        Component purse = coins > 900000 ? Component.empty() : Component.translatable("rebuildrome.senate.purse", coins);
        g.drawString(font, purse, left + W - 8 - font.width(purse), top + 6, 0xFFF6E3A8, true);
        Component whose = data.getBoolean("free") ? t("free") : data.getBoolean("mine") ? t("yours") : t("owned", data.getString("owner"));
        int y = top + 26;
        for (var line : font.split(whose, PLAN - 6)) { g.drawString(font, line, left + 9, y, MUTED, false); y += 10; }
        int wings = (int) stands.keySet().stream().filter(Slot::wing).count(), may = DomusRules.wings(data.getInt("office"));
        g.drawString(font, t("wings", wings, may), left + 9, top + H - 46, INK, false);
        int ny = top + H - 34;
        for (var line : font.split(data.getInt("office") <= 0 ? t(data.getBoolean("senate") ? "blocked.office" : "blocked.office_city") : t("street"), PLAN - 6).stream().limit(3).toList()) { g.drawString(font, line, left + 9, ny, MUTED, false); ny += 10; }
        int x = left + PLAN + 16, w = W - PLAN - 24;
        Piece p = piece();
        g.drawString(font, t("slot." + slot.name().toLowerCase(Locale.ROOT)), x, top + 26, MUTED, false);
        if (p == null) {
            for (int i = 0; i < Piece.WINGS.size(); i++) {
                int[] c = cell(i);
                Component n = t("piece." + Piece.WINGS.get(i).path());
                float s = Math.min(1, (c[2] - 4) / (float) font.width(n));
                g.pose().pushPose();
                g.pose().translate(c[0] + (c[2] - font.width(n) * s) / 2, c[1] + 50 + (1 - s) * 4, 0);
                g.pose().scale(s, s, 1);
                g.drawString(font, n, 0, 0, stands.containsValue(Piece.WINGS.get(i)) ? 0x9A7A20 : INK, false);
                g.pose().popPose();
            }
            return;
        }
        boolean here = stands.get(slot) == p;
        int now = here ? levels.getOrDefault(slot, 1) : 0, shown = now == 0 ? 1 : hoverUpgrade(mx, my) && now < 2 ? now + 1 : now;
        picture(g, p.path() + shown, x + (w - 104) / 2, top + 40, 104);
        y = top + 134;
        g.drawString(font, name(p, shown).copy().withStyle(ChatFormatting.BOLD), x, y, INK, false);
        y += 12;
        for (var line : font.split(t("piece." + p.path() + ".text"), w)) { g.drawString(font, line, x, y, INK, false); y += 10; }
        y += 2;
        for (var line : font.split(t("piece." + p.path() + ".use"), w)) { g.drawString(font, line, x, y, 0x2E6B1F, false); y += 10; }
        String why = blocked(p);
        if (!why.isEmpty() && now < 2) {
            Component c = why.equals("not_yours") || why.equals("come") ? t(why) : t("blocked." + why);
            var lines = font.split(c, w);
            y = Math.max(y + 2, top + H - 28 - 10 * lines.size());
            for (var line : lines) { g.drawString(font, line, x, y, BAD, false); y += 10; }
        }
    }

    /** Over the button that gilds a part its next look is shown. */
    private boolean hoverUpgrade(int mx, int my) { return my >= top + H - 24 && my < top + H - 6 && mx >= left + PLAN + 16 && mx < left + W - 82; }
}
