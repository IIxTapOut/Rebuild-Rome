package io.github.iixtapout.rebuildrome.client;

import io.github.iixtapout.rebuildrome.rome.figures.Figure;
import io.github.iixtapout.rebuildrome.rome.life.RomeNetwork;
import io.github.iixtapout.rebuildrome.rome.trade.TradeRules;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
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
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.StringJoiner;

/** The trading house at the Tiber: prices of the last days, one's own rooms and trains of mules, and customers. */
public final class TradeScreen extends Screen {
    private static final int BORDER = 0xFF3B2414, GOLD = 0xFFC9A43A, PARCHMENT = 0xFFEFE2C0, DARK = 0xFFE2D1A6, LIGHT = 0xFFF6EBCB, HOVER = 0xFFD9C48F, CRIMSON = 0xFF7A1712, INK = 0x3B2414, MUTED = 0x7A6446, GREEN = 0x2E6B1F, RED = 0xA01E14, FAINT = 0xAE9C78;
    private static final int W = 408, H = 254, ROW = 14, LIST = 55, LEFT = 238;
    private static final String[] TABS = {"prices", "trains", "orders"};

    private static int tab, chosen, guards;
    private static boolean toRome = true;
    private static final Map<String, Integer> CARGO = new LinkedHashMap<>();

    private CompoundTag data;
    private final Portrait portrait = new Portrait();
    private int left, top;

    private TradeScreen(CompoundTag data) {
        super(t("title"));
        this.data = data;
    }

    public static void show(CompoundTag data) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof TradeScreen s) { s.data = data; s.rebuildWidgets(); }
        else { CARGO.clear(); mc.setScreen(new TradeScreen(data)); }
    }

    /** Console of the test client: page, ware, cargo ("wheat:3"). */
    public static void dev(int page, int ware, String cargo) {
        tab = page;
        chosen = ware;
        for (String s : cargo.split(",")) if (s.contains(":")) CARGO.put(s.split(":")[0], Integer.parseInt(s.split(":")[1]));
        if (Minecraft.getInstance().screen instanceof TradeScreen s) s.rebuildWidgets();
    }

    private static net.minecraft.network.chat.MutableComponent t(String key, Object... args) { return Component.translatable("rebuildrome.trade." + key, args); }

    private static void send(String command) { PacketDistributor.sendToServer(new RomeNetwork.Act("trade " + command)); }

    private ListTag list(String key) { return data.getList(key, Tag.TAG_COMPOUND); }

    private CompoundTag ware(int k) { return list("wares").getCompound(k); }

    private CompoundTag ware(String id) {
        for (Tag e : list("wares")) if (((CompoundTag) e).getString("id").equals(id)) return (CompoundTag) e;
        return new CompoundTag();
    }

    private static ItemStack stack(CompoundTag w) { return new ItemStack(w.isEmpty() ? Items.BARREL : BuiltInRegistries.ITEM.get(ResourceLocation.parse(w.getString("item")))); }

    private Component json(String s) { return Component.Serializer.fromJson(s, minecraft.level.registryAccess()); }

    private int sale(CompoundTag w, int n) { return TradeRules.sale(w.getDouble("base"), w.getDouble("mood"), w.getDouble("want"), w.getDouble("glut"), n, data.getDouble("factor")); }
    private int cost(CompoundTag w, int n) { return TradeRules.purchase(w.getDouble("base"), w.getDouble("mood"), w.getDouble("want"), w.getDouble("glut"), n, data.getDouble("spread"), data.getDouble("factor")); }
    private double price(CompoundTag w) { return TradeRules.price(w.getDouble("base"), w.getDouble("mood"), w.getDouble("want"), w.getDouble("glut")) * data.getDouble("factor"); }

    @Override public boolean isPauseScreen() { return false; }

    // ------------------------------------------------------------------ buttons

    @Override
    protected void init() {
        left = (width - W) / 2;
        top = Math.max(4, (height - H) / 2);
        chosen = Math.min(chosen, Math.max(0, list("wares").size() - 1));
        switch (TABS[tab]) {
            case "prices" -> prices();
            case "trains" -> trains();
            default -> {}
        }
    }

    private Button small(int x, int y, int w, Component label, boolean on, String command, Component tip) {
        Button b = RomanButton.builder(label, q -> send(command)).bounds(x, y, w, 15).build();
        b.active = on;
        if (tip != null) b.setTooltip(Tooltip.create(tip));
        return addRenderableWidget(b);
    }

    private void prices() {
        CompoundTag w = ware(chosen);
        String id = w.getString("id");
        int x = left + LEFT + 8, y = top + 156, stock = w.getInt("stock"), pocket = w.getInt("pocket"), room = data.getInt("space") - data.getInt("full"), purse = data.getInt("denarii");
        boolean here = data.getBoolean("here");
        // out of the rooms, out of the pockets, into the rooms
        int[] n = {1, 5, Math.max(1, stock)};
        for (int k = 0; k < 3; k++) small(x + 40 + k * 38, y, 37, Component.literal(k == 2 ? "" : n[k] + "×").append(k == 2 ? t("all") : Component.empty()), stock >= n[k] && stock > 0, "sell " + id + " " + n[k], t("sell.tip", n[k], sale(w, n[k])));
        int[] m = {1, 5, Math.max(1, pocket)};
        for (int k = 0; k < 3; k++) small(x + 40 + k * 38, y + 17, 37, Component.literal(k == 2 ? "" : m[k] + "×").append(k == 2 ? t("all") : Component.empty()), here && pocket >= m[k] && pocket > 0, "sell " + id + " " + m[k] + " pocket", here ? t("sell.tip", m[k], sale(w, m[k])) : t("only_rome"));
        int[] b = {1, 5};
        for (int k = 0; k < 2; k++) small(x + 40 + k * 57, y + 38, 56, Component.literal(b[k] + "× (" + cost(w, b[k]) + ")"), room >= b[k] && purse >= cost(w, b[k]), "buy " + id + " " + b[k], t("buy.tip", b[k], cost(w, b[k])));
        small(x, y + 59, 76, t("stow"), here && pocket > 0 && room > 0, "stow " + id + " 99", here ? t("stow.tip") : t("only_rome"));
        small(x + 78, y + 59, 76, t("take"), here && stock > 0, "take " + id + " " + stock, here ? t("take.tip") : t("only_rome"));
    }

    private int loads() { return CARGO.values().stream().mapToInt(Integer::intValue).sum(); }

    private void trains() {
        int x = left + LEFT + 8, y = top + 42;
        if (data.contains("more")) small(left + LEFT + 8, top + H - 21, 156, t("room.more", data.getInt("more")), data.getInt("denarii") >= data.getInt("more"), "room", t("room.tip", TradeRules.ROOM[data.getInt("rooms") + 1]));
        if (!data.contains("city")) return;
        Button way = RomanButton.builder(t(toRome ? "to_rome" : "to_home"), b -> { toRome = !toRome; CARGO.clear(); rebuildWidgets(); }).bounds(x, y, 156, 16).build();
        way.setTooltip(Tooltip.create(t("way.tip")));
        addRenderableWidget(way);
        for (int d : new int[]{-1, 1}) {
            Button b = RomanButton.builder(Component.literal(d < 0 ? "−" : "+"), q -> { guards = Math.clamp(guards + d, 0, TradeRules.GUARDS); rebuildWidgets(); }).bounds(x + (d < 0 ? 112 : 142), y + 20, 14, 14).build();
            b.active = d < 0 ? guards > 0 : guards < TradeRules.GUARDS;
            addRenderableWidget(b);
        }
        StringJoiner c = new StringJoiner(",");
        CARGO.forEach((id, n) -> { if (n > 0) c.add(id + ":" + n); });
        int cost = freight();
        Button go = RomanButton.builder(t("send", cost), b -> { send("send " + (toRome ? "rome " : "home ") + data.getInt("city") + " " + guards + " " + c); CARGO.clear(); }).bounds(x, y + 84, 156, 18).build();
        go.active = loads() > 0 && cost <= data.getInt("denarii") && list("trains").size() < 3;
        addRenderableWidget(go);
    }

    private int freight() { return loads() == 0 ? 0 : Math.max(1, (int) Math.round(TradeRules.freight(loads(), data.getDouble("distance"), guards) * data.getDouble("price"))); }

    // ------------------------------------------------------------------ clicks

    private static boolean in(double mx, double my, int x, int y, int w, int h) { return mx >= x && my >= y && mx < x + w && my < y + h; }

    private void click(boolean yes) { minecraft.getSoundManager().play(yes ? SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.1f) : SimpleSoundInstance.forUI(SoundEvents.VILLAGER_NO, 1f)); }

    private int[] order(int k) { return new int[]{left + 6, top + 42 + k * 35, W - 12, 33}; }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        for (int k = 0; k < TABS.length; k++) if (in(mx, my, left + 6 + k * 133, top + 22, 130, 16)) { tab = k; click(true); rebuildWidgets(); return true; }
        int rows = list("wares").size();
        if (TABS[tab].equals("prices")) for (int k = 0; k < rows; k++) if (in(mx, my, left + 6, top + LIST + k * ROW, LEFT - 4, ROW)) { chosen = k; click(true); rebuildWidgets(); return true; }
        if (TABS[tab].equals("trains") && data.contains("city")) for (int k = 0; k < rows; k++) {
            CompoundTag w = ware(k);
            int most = w.getInt(toRome ? "home" : "stock"), now = CARGO.getOrDefault(w.getString("id"), 0), by = hasShiftDown() ? 5 : 1;
            boolean less = in(mx, my, left + LEFT - 48, top + LIST + k * ROW, 14, ROW), more = in(mx, my, left + LEFT - 16, top + LIST + k * ROW, 14, ROW);
            if (!less && !more) continue;
            int next = less ? Math.max(0, now - by) : Math.min(now + by, Math.min(most, now + TradeRules.WAGON * TradeRules.WAGONS - loads()));
            click(next != now);
            if (next > 0) CARGO.put(w.getString("id"), next); else CARGO.remove(w.getString("id"));
            rebuildWidgets();
            return true;
        }
        if (TABS[tab].equals("orders")) for (int k = 0; k < list("orders").size(); k++) {
            CompoundTag o = list("orders").getCompound(k);
            int[] b = order(k);
            if (!in(mx, my, b[0] + b[2] - 78, b[1] + 8, 72, 17)) continue;
            boolean on = ready(o);
            click(on);
            if (on) send((o.getBoolean("taken") ? "deliver " : "accept ") + o.getInt("id"));
            return true;
        }
        return super.mouseClicked(mx, my, button);
    }

    private boolean ready(CompoundTag o) { return o.getBoolean("taken") ? ware(o.getString("ware")).getInt("stock") >= o.getInt("loads") : !data.getBoolean("busy"); }

    // ------------------------------------------------------------------ drawing

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float partial) {
        renderTransparentBackground(g);
        g.fill(left - 4, top - 4, left + W + 4, top + H + 4, BORDER);
        g.fill(left - 2, top - 2, left + W + 2, top + H + 2, GOLD);
        g.fill(left, top, left + W, top + H, PARCHMENT);
        g.fill(left, top, left + W, top + 19, CRIMSON);
        g.fill(left, top + 18, left + W, top + 19, GOLD);
        for (int k = 0; k < TABS.length; k++) {
            int x = left + 6 + k * 133;
            boolean over = in(mx, my, x, top + 22, 130, 16);
            g.fill(x, top + 22, x + 130, top + 38, k == tab ? CRIMSON : over ? HOVER : DARK);
            g.renderOutline(x, top + 22, 130, 16, GOLD);
        }
        if (!TABS[tab].equals("prices")) return;
        g.fill(left + LEFT + 5, top + 42, left + W - 6, top + H - 6, LIGHT);
        g.renderOutline(left + LEFT + 5, top + 42, W - LEFT - 11, H - 48, 0xFFBFAF8A);
    }

    /** Text that shrinks until it fits. */
    private void fit(GuiGraphics g, Component c, int x, int y, int most, float size, int colour) {
        float s = Math.min(size, most / (float) Math.max(1, font.width(c)));
        g.pose().pushPose();
        g.pose().translate(x, y + (1 - s) * 4, 0);
        g.pose().scale(s, s, 1);
        g.drawString(font, c, 0, 0, colour, false);
        g.pose().popPose();
    }

    private void right(GuiGraphics g, String s, int x, int y, int colour) { g.drawString(font, s, x - font.width(s), y, colour, false); }

    private void icon(GuiGraphics g, ItemStack s, int x, int y) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(0.75f, 0.75f, 1);
        g.renderItem(s, 0, 0);
        g.pose().popPose();
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        super.render(g, mx, my, partial);
        g.drawString(font, title.copy().withStyle(ChatFormatting.BOLD), left + 8, top + 6, 0xFFE8C766, true);
        Component purse = Component.translatable("rebuildrome.senate.purse", data.getInt("denarii"));
        g.drawString(font, purse, left + W - 8 - font.width(purse), top + 6, 0xFFF6E3A8, true);
        int taken = 0;
        for (Tag e : list("orders")) if (((CompoundTag) e).getBoolean("taken") && ready((CompoundTag) e)) taken++;
        for (int k = 0; k < TABS.length; k++) {
            Component c = t("tab." + TABS[k]);
            if (k == 2 && taken > 0) c = c.copy().append(" (" + taken + ")");
            g.drawString(font, c, left + 6 + k * 133 + (130 - font.width(c)) / 2, top + 26, k == tab ? 0xFFF6E3A8 : INK, false);
        }
        switch (TABS[tab]) {
            case "prices" -> prices(g, mx, my);
            case "trains" -> trains(g, mx, my);
            default -> orders(g, mx, my);
        }
    }

    private static final int UP = 0xFF2E6B1F, DOWN = 0xFFA01E14;

    /** The way of a price as a line; the newest day at the right. */
    private static void line(GuiGraphics g, int[] past, int x, int y, int w, int h, double low, double high, int colour, int thick) {
        for (int k = 0; k + 1 < past.length; k++) {
            int x0 = x + k * w / (past.length - 1), x1 = x + (k + 1) * w / (past.length - 1);
            double a = (past[k] - low) / Math.max(1, high - low), b = (past[k + 1] - low) / Math.max(1, high - low);
            for (int q = x0; q < x1; q++) {
                double u = (q - x0) / (double) Math.max(1, x1 - x0);
                int v = y + h - 1 - (int) Math.round((a + (b - a) * u) * (h - thick));
                int next = y + h - 1 - (int) Math.round((a + (b - a) * (u + 1.0 / Math.max(1, x1 - x0))) * (h - thick));
                g.fill(q, Math.min(v, next), q + 1, Math.max(v, next) + thick, colour);
            }
        }
    }

    private void prices(GuiGraphics g, int mx, int my) {
        int y0 = top + 44;
        fit(g, t("head.ware"), left + 22, y0, 70, 0.75f, MUTED);
        fit(g, t("head.days", TradeRules.DAYS), left + 100, y0, 44, 0.75f, MUTED);
        fit(g, t("head.price"), left + 151, y0, 32, 0.75f, MUTED);
        fit(g, t("head.stock"), left + 186, y0, 24, 0.75f, MUTED);
        fit(g, t("head.pocket"), left + 212, y0, 26, 0.75f, MUTED);
        ListTag l = list("wares");
        for (int k = 0; k < l.size(); k++) {
            CompoundTag w = l.getCompound(k);
            int x = left + 6, y = top + LIST + k * ROW;
            g.fill(x, y, x + LEFT - 4, y + ROW, k == chosen ? 0xFFF3DC96 : in(mx, my, x, y, LEFT - 4, ROW) ? HOVER : k % 2 == 0 ? DARK : PARCHMENT);
            icon(g, stack(w), x + 2, y + 1);
            fit(g, t("ware." + w.getString("id")), x + 17, y + 3, 74, 1, INK);
            int[] past = w.getIntArray("past");
            double low = Double.MAX_VALUE, high = 0;
            for (int v : past) { low = Math.min(low, v); high = Math.max(high, v); }
            double mid = w.getDouble("base") * 100, span = Math.max(mid * 0.35, Math.max(high - mid, mid - low));
            line(g, past, x + 95, y + 2, 44, ROW - 4, mid - span, mid + span, w.getDouble("base") * data.getDouble("factor") > price(w) ? DOWN : UP, 1);
            double now = price(w), usual = w.getDouble("base") * data.getDouble("factor");
            right(g, Integer.toString((int) Math.floor(now + 1e-6)), x + 164, y + 3, now > usual * 1.12 ? GREEN : now < usual * 0.88 ? RED : INK);
            if (now > usual * 1.12 || now < usual * 0.88) g.drawString(font, now > usual ? "▲" : "▼", x + 167, y + 3, now > usual ? GREEN : RED, false);
            if (w.getInt("stock") > 0) right(g, "" + w.getInt("stock"), x + 198, y + 3, INK);
            if (w.getInt("pocket") > 0) right(g, "" + w.getInt("pocket"), x + 226, y + 3, MUTED);
        }
        // the one he looks at
        CompoundTag w = ware(chosen);
        int x = left + LEFT + 8, y = top + 42, rw = W - LEFT - 14;
        g.renderItem(stack(w), x, y + 3);
        fit(g, t("ware." + w.getString("id")).withStyle(ChatFormatting.BOLD), x + 20, y + 4, rw - 24, 1, INK);
        fit(g, t("load", w.getInt("pack"), stack(w).getHoverName()), x + 20, y + 14, rw - 24, 0.75f, MUTED);
        int cx = x + 1, cy = y + 26, cw = rw - 6, ch = 44;
        g.fill(cx, cy, cx + cw, cy + ch, PARCHMENT);
        g.renderOutline(cx, cy, cw, ch, 0xFFBFAF8A);
        int[] past = w.getIntArray("past");
        double usual = w.getDouble("base") * 100, low = usual * 0.8, high = usual * 1.25;
        for (int v : past) { low = Math.min(low, v); high = Math.max(high, v); }
        int mid = cy + ch - 3 - (int) Math.round((usual - low) / (high - low) * (ch - 6));
        for (int q = cx + 2; q < cx + cw - 2; q += 4) g.fill(q, mid, q + 2, mid + 1, 0xFFBFAF8A);
        line(g, past, cx + 2, cy + 3, cw - 4, ch - 6, low, high, 0xFF7A1712, 2);
        double f = data.getDouble("factor");
        fit(g, Component.literal("" + Math.round(high * f / 100)), cx + 3, cy + 1, 20, 0.75f, MUTED);
        fit(g, Component.literal("" + Math.round(low * f / 100)), cx + 3, cy + ch - 9, 20, 0.75f, MUTED);
        int yy = cy + ch + 4;
        for (Tag e : w.getList("why", Tag.TAG_STRING)) {
            if (yy > top + 140) break;
            Component c = json(e.getAsString());
            for (var line : font.split(c, (int) (cw / 0.8f))) {
                if (yy > top + 144) break;
                g.pose().pushPose();
                g.pose().translate(cx + 1, yy, 0);
                g.pose().scale(0.8f, 0.8f, 1);
                g.drawString(font, line, 0, 0, INK, false);
                g.pose().popPose();
                yy += 8;
            }
        }
        if (data.getBoolean("market") && yy < top + 142) fit(g, t("market_day"), cx + 1, yy, cw, 0.8f, GREEN);
        fit(g, t("sell"), x, top + 147, 100, 0.8f, MUTED);
        fit(g, t("from.stock"), x, top + 160, 38, 0.8f, INK);
        fit(g, t("from.pocket"), x, top + 177, 38, 0.8f, INK);
        fit(g, t("buy"), x, top + 198, 38, 0.8f, INK);
        fit(g, t("space", data.getInt("full"), data.getInt("space")), x, top + 235, rw - 6, 0.8f, data.getInt("full") >= data.getInt("space") ? RED : MUTED);
    }

    private void trains(GuiGraphics g, int mx, int my) {
        int y0 = top + 44, x0 = left + 6;
        boolean city = data.contains("city");
        fit(g, t("head.ware"), x0 + 16, y0, 60, 0.75f, MUTED);
        fit(g, city ? Component.literal(data.getString("cityName")) : t("no_city"), x0 + 92, y0, 44, 0.75f, MUTED);
        fit(g, t("head.rome"), x0 + 142, y0, 34, 0.75f, MUTED);
        fit(g, t("head.cargo"), x0 + 188, y0, 44, 0.75f, MUTED);
        ListTag l = list("wares");
        for (int k = 0; k < l.size(); k++) {
            CompoundTag w = l.getCompound(k);
            int y = top + LIST + k * ROW, now = CARGO.getOrDefault(w.getString("id"), 0), most = w.getInt(toRome ? "home" : "stock");
            g.fill(x0, y, x0 + LEFT - 4, y + ROW, now > 0 ? 0xFFF3DC96 : k % 2 == 0 ? DARK : PARCHMENT);
            icon(g, stack(w), x0 + 2, y + 1);
            fit(g, t("ware." + w.getString("id")), x0 + 17, y + 3, 74, 1, INK);
            right(g, "" + w.getInt("home"), x0 + 124, y + 3, w.getInt("home") == 0 ? FAINT : toRome ? INK : MUTED);
            right(g, "" + w.getInt("stock"), x0 + 166, y + 3, w.getInt("stock") == 0 ? FAINT : toRome ? MUTED : INK);
            if (!city) continue;
            for (int d : new int[]{0, 32}) {
                boolean on = d == 0 ? now > 0 : now < most && loads() < TradeRules.WAGON * TradeRules.WAGONS, over = on && in(mx, my, x0 + LEFT - 54 + d, y, 14, ROW);
                g.drawString(font, d == 0 ? "−" : "+", x0 + LEFT - 50 + d, y + 3, over ? CRIMSON : on ? INK : 0xCDBD96, false);
            }
            String n = "" + now;
            g.drawString(font, n, x0 + LEFT - 32 - font.width(n) / 2, y + 3, now > 0 ? CRIMSON : FAINT, false);
        }
        int x = left + LEFT + 8, y = top + 42, rw = 156;
        if (!city) {
            int yy = y + 4;
            for (var line : font.split(t("no_city.text"), rw)) { g.drawString(font, line, x, yy, INK, false); yy += 10; }
        } else {
            g.drawString(font, t("guards"), x, y + 23, INK, false);
            g.drawString(font, "" + guards, x + 134 - font.width("" + guards) / 2, y + 23, CRIMSON, false);
            int n = loads(), camps = data.getInt("camps");
            fit(g, t("wagons", n, TradeRules.WAGON * TradeRules.WAGONS, TradeRules.wagons(n)), x, y + 40, rw, 0.85f, INK);
            fit(g, t("hours", data.getInt("hours")), x, y + 50, rw, 0.85f, INK);
            int risk = (int) Math.round(TradeRules.risk(camps, guards) * 100);
            fit(g, camps == 0 ? t("safe") : t("camps", camps), x, y + 60, rw, 0.85f, camps == 0 ? GREEN : RED);
            if (camps > 0) fit(g, t("risk", risk), x, y + 70, rw, 0.85f, risk > 25 ? RED : INK);
        }
        int yy = y + 107;
        g.drawString(font, t("under_way").withStyle(ChatFormatting.BOLD), x, yy, INK, false);
        yy += 12;
        ListTag trains = list("trains");
        if (trains.isEmpty()) fit(g, t("under_way.none"), x, yy, rw, 0.85f, MUTED);
        for (int k = 0; k < trains.size(); k++) {
            CompoundTag c = trains.getCompound(k);
            fit(g, t(c.getBoolean("rome") ? "train.to_rome" : "train.to_home", c.getInt("loads"), c.getInt("hours")), x, yy, rw, 0.85f, INK);
            g.fill(x, yy + 10, x + rw, yy + 15, 0xFFBFAF8A);
            g.fill(x, yy + 10, x + (int) (rw * c.getDouble("way")), yy + 15, 0xFF9C6B1E);
            yy += 20;
        }
        fit(g, t("space", data.getInt("full"), data.getInt("space")), x, top + H - (data.contains("more") ? 32 : 16), rw, 0.85f, data.getInt("full") >= data.getInt("space") ? RED : INK);
        if (city && mx >= x && mx < x + rw && my >= y + 58 && my < y + 80) g.renderTooltip(font, font.split(t(data.getInt("camps") == 0 ? "safe.tip" : "camps.tip"), 200), mx, my);
    }

    private void orders(GuiGraphics g, int mx, int my) {
        ListTag l = list("orders");
        for (int k = 0; k < l.size(); k++) {
            CompoundTag o = l.getCompound(k), w = ware(o.getString("ware"));
            int[] b = order(k);
            boolean taken = o.getBoolean("taken"), on = ready(o), over = on && in(mx, my, b[0] + b[2] - 78, b[1] + 8, 72, 17);
            g.fill(b[0], b[1], b[0] + b[2], b[1] + b[3], taken ? 0xFFF3DC96 : DARK);
            g.renderOutline(b[0], b[1], b[2], b[3], taken ? CRIMSON : 0xFFBFAF8A);
            Figure f = Figure.of(o.getString("customer"));
            if (f != null) portrait.head(g, f, b[0] + 16, b[1] + 27, 1.1f); else g.renderItem(new ItemStack(Items.WHEAT), b[0] + 8, b[1] + 8);
            Component name = json(o.getString("name"));
            fit(g, t("order.line", name, o.getInt("loads"), t("ware." + o.getString("ware"))), b[0] + 34, b[1] + 5, 270, 1, INK);
            Component pays = f == null ? t("order.pays.state", o.getInt("reward")) : t("order.pays", o.getInt("reward"), o.getInt("regard"), name);
            fit(g, pays, b[0] + 34, b[1] + 15, 270, 0.8f, GREEN);
            int days = o.getInt("days"), have = w.getInt("stock");
            fit(g, t(taken ? days == 0 ? "order.today_left" : "order.left" : "order.time", days).append(" · ").append(t("order.have", have, o.getInt("loads"))), b[0] + 34, b[1] + 23, 270, 0.8f, taken && days <= 1 ? RED : MUTED);
            int bx = b[0] + b[2] - 78, by = b[1] + 8;
            g.fill(bx, by, bx + 72, by + 17, over ? 0xFFF6E3A8 : on ? GOLD : 0xFFD2C49E);
            g.renderOutline(bx, by, 72, 17, on ? BORDER : 0xFFBFAF8A);
            Component c = t(taken ? "order.deliver" : "order.accept");
            g.drawString(font, c, bx + (72 - font.width(c)) / 2, by + 5, on ? INK : FAINT, false);
        }
        if (l.isEmpty()) g.drawCenteredString(font, t("order.none"), left + W / 2, top + 90, MUTED);
        fit(g, t("order.hint"), left + 8, top + H - 24, W - 16, 0.85f, MUTED);
        fit(g, t("earned", data.getLong("earned"), data.getInt("served")), left + 8, top + H - 13, W - 16, 0.85f, INK);
    }
}
