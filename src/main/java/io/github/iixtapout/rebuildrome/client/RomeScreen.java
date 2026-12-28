package io.github.iixtapout.rebuildrome.client;

import io.github.iixtapout.rebuildrome.arena.ArenaRules;
import io.github.iixtapout.rebuildrome.rome.life.Calendar;
import io.github.iixtapout.rebuildrome.rome.life.Calendar.Event;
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
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.network.PacketDistributor;

/** Three small pages of parchment: the calendar of Rome, the bookmaker's list, and what the senate wants to know. */
public final class RomeScreen extends Screen {
    private static final int BORDER = 0xFF3B2414, GOLD = 0xFFC9A43A, PARCHMENT = 0xFFEFE2C0, DARK = 0xFFE2D1A6, CRIMSON = 0xFF7A1712, INK = 0x3B2414, MUTED = 0x7A6446, GREEN = 0x2E6B1F;

    private final String kind;
    private CompoundTag data;
    private int left, top, w, h, chosen, stake = ArenaRules.STAKES[1];
    private long came;

    private RomeScreen(String kind, CompoundTag data) {
        super(Component.translatable("rebuildrome.rome.page." + kind));
        this.kind = kind;
        this.data = data;
        came = System.currentTimeMillis();
    }

    public static void show(String kind, CompoundTag data) {
        if (kind.equals("people") || kind.equals("figure")) { FigureScreen.show(kind.equals("people"), data); return; }
        if (kind.equals("affair")) { AffairScreen.show(data); return; }
        if (kind.equals("trade")) { TradeScreen.show(data); return; }
        if (kind.equals("desk")) { DeskScreen.show(data); return; }
        if (kind.equals("place") || kind.equals("places")) { PlaceScreen.show(data); return; }
        if (kind.equals("traces")) { TraceScreen.show(data); return; }
        if (kind.equals("ludus")) { LudusScreen.show(data); return; }
        if (kind.equals("civil")) { CivilScreen.show(data); return; }
        if (kind.equals("provinces")) { ProvinceScreen.show(data); return; }
        if (kind.equals("experts")) { ExpertScreen.show(data); return; }
        if (kind.equals("arrived")) { TravelScreen.arrived(); return; }
        if (kind.equals("harbour") || kind.equals("aboard")) { HarbourScreen.show(kind.equals("aboard"), data); return; }
        if (kind.equals("carriage") || kind.equals("ride")) { TravelScreen.show(kind.equals("ride"), data); return; }
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof RomeScreen s && s.kind.equals(kind)) {
            s.data = data;
            s.came = System.currentTimeMillis();
            s.rebuildWidgets();
        } else mc.setScreen(new RomeScreen(kind, data));
    }

    @Override public boolean isPauseScreen() { return false; }

    private static Component t(String key, Object... args) { return Component.translatable("rebuildrome.rome." + key, args); }

    private static void send(String command) { PacketDistributor.sendToServer(new RomeNetwork.Act(command)); }

    private Component text(String json) { return Component.Serializer.fromJson(json, minecraft.level.registryAccess()); }

    static ItemStack icon(Event e) {
        return new ItemStack(switch (e) { case MARKET -> Items.EMERALD; case SENATE -> Items.WRITABLE_BOOK; case GAMES -> Items.IRON_SWORD; case FORUM -> Items.CAMPFIRE; case RACES -> Items.GOLDEN_HORSE_ARMOR; });
    }

    private Event event(int k) { return Event.valueOf(data.getList("days", Tag.TAG_COMPOUND).getCompound(k).getString("event")); }

    @Override
    protected void init() {
        ListTag runners = data.getList("runners", Tag.TAG_COMPOUND);
        w = kind.equals("calendar") ? 372 : kind.equals("counsel") ? 320 : 286;
        h = switch (kind) { case "calendar" -> 208; case "bets" -> 82 + 24 * runners.size() + (data.getBoolean("races") ? 10 : 0); default -> 170; };
        left = (width - w) / 2;
        top = Math.max(4, (height - h) / 2);
        switch (kind) {
            case "calendar" -> {
                addRenderableWidget(RomanButton.builder(t("people.button"), b -> send("people")).bounds(left + 8, top + h - 24, 74, 18).build());
                addRenderableWidget(RomanButton.builder(t("places.button"), b -> send("place")).bounds(left + 140, top + h - 24, 42, 18).build());
                if (data.getBoolean("affair")) addRenderableWidget(RomanButton.builder(t("affair.button"), b -> send("affair")).bounds(left + 185, top + h - 24, 66, 18).build());
                addRenderableWidget(RomanButton.builder(t("trade.button"), b -> send("trade")).bounds(left + 85, top + h - 24, 52, 18).build());
                Event e = event(chosen);
                int time = data.getInt("time");
                if (chosen == 0 && data.getBoolean("here") && (e == Event.GAMES || e == Event.RACES) && !data.getBoolean("held") && time >= e.from - 1500 && time < e.to || data.getBoolean("running") && (e == Event.GAMES || e == Event.RACES) && chosen == 0)
                    addRenderableWidget(RomanButton.builder(t("seat"), b -> { send("seat " + (e == Event.RACES ? "circus" : "colosseum")); onClose(); }).bounds(left + w - 118, top + h - 24, 110, 18).build());
                else if (data.getBoolean("desk")) addRenderableWidget(RomanButton.builder(t("desk.button"), b -> send("desk")).bounds(left + w - 98, top + h - 24, 90, 18).build());
            }
            case "bets" -> {
                int on = data.getInt("on");
                for (int k = 0; k < ArenaRules.STAKES.length; k++) {
                    int s = ArenaRules.STAKES[k];
                    Button b = RomanButton.builder(t("bet.stake", s), q -> { stake = s; rebuildWidgets(); }).bounds(left + 8 + k * 60, top + h - 24, 56, 18).build();
                    b.active = on < 0 && stake != s && data.getInt("denarii") >= s;
                    addRenderableWidget(b);
                }
                boolean races = data.getBoolean("races");
                for (int k = 0; k < runners.size(); k++) {
                    int n = k;
                    if (races) {
                        Button f = RomanButton.builder(Component.literal(data.getInt("stable") == k ? "★" : "☆"), q -> send("stable " + n)).bounds(left + w - 92, top + 46 + k * 24, 18, 18).tooltip(net.minecraft.client.gui.components.Tooltip.create(t(data.getInt("stable") == k ? "stable.mine" : "stable.join"))).build();
                        addRenderableWidget(f);
                    }
                    Button b = RomanButton.builder(t(on == k ? "bet.yours" : "bet.on"), q -> send("bet " + n + " " + stake)).bounds(left + w - 70, top + 46 + k * 24, 62, 18).build();
                    b.active = on < 0 && data.getInt("denarii") >= stake;
                    addRenderableWidget(b);
                }
            }
            default -> {
                String topic = data.getString("topic");
                for (int k = 0; k < 3; k++) {
                    int n = k;
                    addRenderableWidget(RomanButton.builder(t("senate.topic." + topic + "." + PARTY[k]), b -> { send("advise " + n); onClose(); }).bounds(left + 8, top + 62 + k * 34, w - 16, 18).build());
                }
            }
        }
    }

    private static final String[] PARTY = {"optimates", "populares", "militares"};

    private void counsel(GuiGraphics g) {
        String topic = data.getString("topic");
        int ticks = Math.max(0, data.getInt("ticks") - (int) ((System.currentTimeMillis() - came) / 50));
        Component rest = t("bet.closes", ticks / 20 + 1);
        if (ticks == 0) { onClose(); return; }
        g.drawString(font, rest, left + w - 8 - font.width(rest), top + 6, 0xFFF6E3A8, true);
        g.drawString(font, t("senate.topic." + topic + ".title").copy().withStyle(ChatFormatting.BOLD), left + 8, top + 25, INK, false);
        int y = top + 37;
        for (var line : font.split(t("senate.topic." + topic + ".question"), w - 16)) { g.drawString(font, line, left + 8, y, INK, false); y += 10; }
        for (int k = 0; k < 3; k++) g.drawString(font, t("senate.pleases." + PARTY[k]), left + 12, top + 82 + k * 34, MUTED, false);
    }

    private int[] cell(int k) { return new int[]{left + 8 + k % 4 * 90, top + 26 + k / 4 * 56, 86, 52}; }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (super.mouseClicked(mx, my, button)) return true;
        if (kind.equals("calendar")) for (int k = 0; k < Calendar.DAYS; k++) {
            int[] c = cell(k);
            if (mx < c[0] || my < c[1] || mx >= c[0] + c[2] || my >= c[1] + c[3]) continue;
            chosen = k;
            rebuildWidgets();
            return true;
        }
        return false;
    }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float partial) {
        renderTransparentBackground(g);
        g.fill(left - 4, top - 4, left + w + 4, top + h + 4, BORDER);
        g.fill(left - 2, top - 2, left + w + 2, top + h + 2, GOLD);
        g.fill(left, top, left + w, top + h, PARCHMENT);
        g.fill(left, top, left + w, top + 19, CRIMSON);
        g.fill(left, top + 18, left + w, top + 19, GOLD);
        if (kind.equals("calendar")) for (int k = 0; k < Calendar.DAYS; k++) {
            int[] c = cell(k);
            boolean hover = mx >= c[0] && my >= c[1] && mx < c[0] + c[2] && my < c[1] + c[3];
            g.fill(c[0], c[1], c[0] + c[2], c[1] + c[3], k == 0 ? 0xFFF3DC96 : hover ? 0xFFF1E3B6 : DARK);
            g.renderOutline(c[0], c[1], c[2], c[3], k == chosen ? CRIMSON : k == 0 ? GOLD : 0xFFBFAF8A);
        }
        if (kind.equals("bets")) for (int k = 0; k < data.getList("runners", Tag.TAG_COMPOUND).size(); k++) {
            int y = top + 44 + k * 24;
            g.fill(left + 8, y, left + w - (data.getBoolean("races") ? 96 : 74), y + 22, data.getInt("on") == k ? 0xFFF3DC96 : DARK);
            g.fill(left + 8, y, left + 13, y + 22, 0xFF000000 | data.getList("runners", Tag.TAG_COMPOUND).getCompound(k).getInt("colour"));
        }
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        super.render(g, mx, my, partial);
        g.drawString(font, title.copy().withStyle(ChatFormatting.BOLD), left + 8, top + 6, 0xFFE8C766, true);
        if (kind.equals("calendar")) calendar(g); else if (kind.equals("bets")) bets(g); else counsel(g);
    }

    private void calendar(GuiGraphics g) {
        ListTag days = data.getList("days", Tag.TAG_COMPOUND);
        int time = data.getInt("time") + (int) ((System.currentTimeMillis() - came) / 50);
        String now = Calendar.clock(time % Calendar.DAY);
        g.drawString(font, t("clock", now), left + w - 8 - font.width(t("clock", now)), top + 6, 0xFFF6E3A8, true);
        for (int k = 0; k < days.size(); k++) {
            int[] c = cell(k);
            Event e = event(k);
            Component when = k == 0 ? t("day.today") : k == 1 ? t("day.tomorrow") : t("day.in", k);
            g.drawString(font, when, c[0] + 5, c[1] + 4, k == 0 ? 0x7A1712 : MUTED, false);
            g.renderItem(icon(e), c[0] + 4, c[1] + 17);
            var lines = font.split(Component.translatable(e.key() + ".short"), 60);
            int y = c[1] + (lines.size() > 1 ? 16 : 21);
            for (var line : lines) { g.drawString(font, line, c[0] + 23, y, INK, false); y += 10; }
            g.drawString(font, Calendar.clock(e.from), c[0] + 23, c[1] + 40, MUTED, false);
        }
        Event e = event(chosen);
        int y = top + 142;
        g.drawString(font, Component.translatable(e.key()).copy().withStyle(ChatFormatting.BOLD), left + 8, y, INK, false);
        String sponsor = days.getCompound(chosen).getString("sponsor");
        Component state = chosen > 0 ? t("day.from", Calendar.clock(e.from), Calendar.clock(e.to)) : data.getBoolean("running") ? t("day.running") : data.getBoolean("held") || time >= e.to ? t("day.over") : t("day.from", Calendar.clock(e.from), Calendar.clock(e.to));
        g.drawString(font, state, left + w - 8 - font.width(state), y, chosen == 0 && data.getBoolean("running") ? GREEN : MUTED, false);
        y += 12;
        if (!sponsor.isEmpty()) { g.drawString(font, t("games.given", sponsor), left + 8, y, GREEN, false); y += 11; }
        for (var line : font.split(Component.translatable(e.key() + ".text"), w - 16)) { g.drawString(font, line, left + 8, y, INK, false); y += 10; }
    }

    private void bets(GuiGraphics g) {
        int coins = data.getInt("denarii"), ticks = Math.max(0, data.getInt("ticks") - (int) ((System.currentTimeMillis() - came) / 50));
        Component purse = Component.translatable("rebuildrome.senate.purse", coins);
        g.drawString(font, purse, left + w - 8 - font.width(purse), top + 6, 0xFFF6E3A8, true);
        g.drawString(font, text(data.getString("title")), left + 8, top + 26, INK, false);
        Component rest = ticks == 0 ? t("bet.closed") : t("bet.closes", ticks / 20 + 1);
        g.drawString(font, rest, left + w - 8 - font.width(rest), top + 26, ticks < 100 ? 0xA01E14 : MUTED, false);
        ListTag l = data.getList("runners", Tag.TAG_COMPOUND);
        for (int k = 0; k < l.size(); k++) {
            CompoundTag c = l.getCompound(k);
            int y = top + 50 + k * 24, odds = c.getInt("odds"), bet = data.getInt("on") == k ? data.getInt("stake") : stake;
            g.drawString(font, text(c.getString("name")), left + 18, y, INK, false);
            Component pay = t("bet.pays", ArenaRules.payout(bet, odds));
            g.drawString(font, pay, left + w - (data.getBoolean("races") ? 102 : 80) - font.width(pay), y, GREEN, false);
        }
        if (data.getBoolean("races")) g.drawString(font, t("stable.hint"), left + 8, top + h - 37, MUTED, false);
    }
}
