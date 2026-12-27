package io.github.iixtapout.rebuildrome.client;

import io.github.iixtapout.rebuildrome.people.People;
import io.github.iixtapout.rebuildrome.senate.SenateNetwork;
import io.github.iixtapout.rebuildrome.senate.SenateRules;
import io.github.iixtapout.rebuildrome.senate.SenateRules.Motion;
import io.github.iixtapout.rebuildrome.senate.SenateRules.Office;
import io.github.iixtapout.rebuildrome.senate.SenateRules.Party;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.WanderingTrader;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** The senate: where one stands, what Rome wants done, the offices, and the votes with their benches. */
public final class SenateScreen extends Screen {
    private static final int BORDER = 0xFF3B2414, GOLD = 0xFFC9A43A, PARCHMENT = 0xFFEFE2C0, DARK = 0xFFE2D1A6, CRIMSON = 0xFF7A1712, INK = 0x3B2414, MUTED = 0x7A6446, GOOD = 0x2E6B1F, BAD = 0xA01E14;
    private static final int[] COLOURS = {0xFF6B2A7A, 0xFFB3202A, 0xFF4E6B2E};
    private static final int W = 420, H = 244, SIDE = 112;
    private static final String[] TABS = {"standing", "tasks", "offices", "motions"};

    private static int tab;
    private CompoundTag data;
    private int left, top;
    private WanderingTrader consul;
    /** Motion waiting for the realm it is about, and the page of realms shown. */
    private Motion aimed;
    private int page;
    /** The Rubicon is crossed with a second click. */
    private boolean sure;

    private SenateScreen(CompoundTag data) {
        super(Component.translatable("rebuildrome.senate.title"));
        take(data);
    }

    public static void show(CompoundTag data) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof SenateScreen open) {
            open.take(data);
            open.rebuildWidgets();
        } else {
            if (!data.getBoolean("met")) tab = 0;
            mc.setScreen(new SenateScreen(data));
        }
    }

    /** For the test client. */
    public static void devTab(int t) {
        tab = t;
        if (Minecraft.getInstance().screen instanceof SenateScreen s) s.rebuildWidgets();
    }

    private void take(CompoundTag d) {
        data = d;
        aimed = null;
        sure = false;
        var level = Minecraft.getInstance().level;
        if (consul == null && level != null) {
            consul = EntityType.WANDERING_TRADER.create(level);
            if (consul != null) consul.getPersistentData().putString(People.KEY, "senator#0");
        }
    }

    @Override public boolean isPauseScreen() { return false; }

    private static void send(String command) { PacketDistributor.sendToServer(new SenateNetwork.Act(command)); }

    private CompoundTag ballot() { return data.contains("ballot") ? data.getCompound("ballot") : null; }

    private Button button(Component text, int x, int y, int w, Runnable does, boolean on, Component hint) {
        Button b = RomanButton.builder(text, q -> does.run()).bounds(x, y, w, 16).build();
        b.active = on;
        if (hint != null) b.setTooltip(Tooltip.create(hint));
        return addRenderableWidget(b);
    }

    private static Component t(String key, Object... args) { return Component.translatable("rebuildrome.senate." + key, args); }

    private static Component office(int i) { return Component.translatable("rebuildrome.office." + Office.of(i).key); }

    // ------------------------------------------------------------------ buttons

    @Override
    protected void init() {
        left = (width - W) / 2;
        top = Math.max(4, (height - H) / 2);
        int x = left + SIDE + 8, w = W - SIDE - 16, tw = (w - 6) / 4;
        for (int i = 0; i < 4; i++) {
            int k = i;
            Button b = RomanButton.builder(t("tab." + TABS[i]), q -> { tab = k; aimed = null; page = 0; rebuildWidgets(); }).bounds(x + i * (tw + 2), top + 23, tw, 16).build();
            b.active = tab != i;
            ((RomanButton) b).chosen = tab == i;
            addRenderableWidget(b);
        }
        if (!data.getBoolean("met")) return;
        if (data.getBoolean("domus") && (data.getInt("office") > 0 || data.getInt("office") == 0 && data.getBoolean("here")))
            button(t("house"), left + 6, top + H - 22, SIDE - 10, () -> PacketDistributor.sendToServer(new io.github.iixtapout.rebuildrome.domus.DomusNetwork.Act("")), true, t("house.hint"));
        switch (tab) {
            case 1 -> tasks(x, top + 46, w);
            case 2 -> { if (ballot() != null && ballot().getString("motion").isEmpty()) vote(x, w); else offices(x, w); }
            case 3 -> { if (ballot() != null && !ballot().getString("motion").isEmpty()) vote(x, w); else motions(x, w); }
            default -> { }
        }
    }

    private void tasks(int x, int y, int w) {
        for (Tag e : data.getList("jobs", Tag.TAG_COMPOUND)) {
            CompoundTag j = (CompoundTag) e;
            int id = j.getInt("id"), bx = x + w - 62;
            boolean goods = j.getString("kind").equals("GOODS");
            if (!j.getBoolean("taken")) button(t("take"), bx, y + 2, 60, () -> send("take " + id), true, null);
            else if (goods) button(t("give"), bx, y + 2, 60, () -> send("give " + id), j.getInt("stock") > 0, t("give.hint", j.getInt("stock")));
            if (j.getBoolean("taken") && !j.getString("kind").equals("FOUND")) button(Component.literal("✕"), bx - 18, y + 2, 16, () -> send("drop " + id), true, t("drop.hint"));
            y += 36;
        }
    }

    private void offices(int x, int w) {
        String missing = data.getString("missing");
        int office = data.getInt("office"), y = top + H - 24;
        if (data.getBoolean("civil") && office >= Office.PRAETOR.ordinal()) {                  // the generals beside it, or alone
            boolean alone = data.getBoolean("emperor");
            int half = alone ? w : (w - 4) / 2;
            button(Component.translatable("rebuildrome.civil.button" + (data.getBoolean("crossed") ? ".war" : alone ? ".empire" : "")), x + w - half, y, half, () -> net.neoforged.neoforge.network.PacketDistributor.sendToServer(new io.github.iixtapout.rebuildrome.rome.life.RomeNetwork.Act("civil")), true, Component.translatable("rebuildrome.civil.button.hint"));
            if (alone) return;
            w = half;
        }
        if (data.getBoolean("crossed")) { button(t("mercy.button", data.getInt("mercy")), x, y, w, () -> send("rubicon"), true, t("mercy.hint", data.getInt("mercy"))); return; }
        if (SenateRules.next(office) != null && data.getBoolean("elections"))
            button(t("stand", office(office + 1)), x, y, w, () -> send("stand"), missing.isEmpty() && data.getBoolean("present"), missing.isEmpty() ? data.getBoolean("present") ? t("stand.hint") : t("come_to_rome") : t("missing." + missing));
        else if (office == Office.CONSUL.ordinal() && data.getBoolean("rubicon"))
            button(sure ? t("rubicon.sure").copy().withStyle(ChatFormatting.RED) : t("rubicon.button"), x, y, w, () -> { if (sure) send("rubicon"); else { sure = true; rebuildWidgets(); } }, true, t("rubicon.hint"));
    }

    private boolean free() { return ballot() == null && !data.getBoolean("crossed") && data.getLong("day") >= data.getLong("nextVote") && data.getBoolean("present"); }

    private void motions(int x, int w) {
        int y = top + 58, office = data.getInt("office");
        if (aimed != null) {
            List<CompoundTag> list = realms();
            for (int i = page * 6; i < Math.min(list.size(), page * 6 + 6); i++) {
                CompoundTag r = list.get(i);
                Component name = Component.literal(r.getString("name")).append(" – ").append(Component.translatable("rebuildrome.culture." + r.getString("culture").replaceAll(".*:", ""))).append("  " + r.getInt("dist") + " m");
                button(name, x, y, w, () -> send("motion " + aimed.name() + " " + r.getUUID("id")), true, Component.translatable("rebuildrome.realms.status." + r.getString("status").toLowerCase(Locale.ROOT)));
                y += 19;
            }
            button(t("back"), x, top + H - 24, 80, () -> { aimed = null; page = 0; rebuildWidgets(); }, true, null);
            if (list.size() > 6) button(Component.literal("›"), x + w - 30, top + H - 24, 30, () -> { page = (page + 1) * 6 < list.size() ? page + 1 : 0; rebuildWidgets(); }, true, null);
            return;
        }
        int i = 0, bw = (w - 4) / 2;
        for (Motion m : Motion.values()) {
            if (m == Motion.FATHER && (data.getBoolean("father") || data.getBoolean("emperor"))) continue;
            boolean may = office >= m.from.ordinal(), extra = m == Motion.LEGION && data.contains("loan") || m == Motion.FATHER && data.getDouble("standing") < 90;
            Component hint = !may ? t("needs", office(m.from.ordinal())) : m == Motion.FATHER && extra ? t("needs_standing", 90) : !data.getBoolean("present") ? t("come_to_rome")
                    : data.getLong("day") < data.getLong("nextVote") ? t("missing.wait") : t("motion." + m.name().toLowerCase(Locale.ROOT) + ".hint");
            button(t("motion." + m.name().toLowerCase(Locale.ROOT) + ".short"), x + i % 2 * (bw + 4), y + i / 2 * 20, bw, () -> {
                if (m.aimed()) { aimed = m; page = 0; rebuildWidgets(); } else send("motion " + m.name());
            }, may && !extra && free(), hint);
            i++;
        }
    }

    private List<CompoundTag> realms() {
        List<CompoundTag> out = new ArrayList<>();
        for (Tag e : data.getList("realms", Tag.TAG_COMPOUND)) {
            CompoundTag r = (CompoundTag) e;
            boolean war = r.getString("status").equals("WAR"), ally = r.getString("status").equals("ALLIANCE");
            if (aimed == Motion.WAR ? !war : aimed == Motion.PEACE ? war : !war && !ally) out.add(r);
        }
        out.sort(java.util.Comparator.comparing((CompoundTag r) -> !r.getBoolean("capital")).thenComparing(r -> r.getInt("dist")));
        return out;
    }

    private void vote(int x, int w) {
        CompoundTag b = ballot();
        boolean here = data.getBoolean("present");
        int[] gifts = b.getIntArray("gifts");
        for (int i = 0; i < 3; i++) {
            Party p = Party.values()[i];
            int y = top + 146 + i * 22;
            button(t("gift." + (b.getString("motion").isEmpty() ? "election." : "") + p.name().toLowerCase(Locale.ROOT)), x + 118, y, 96, () -> send("gift " + p.name()), here && gifts[i] < SenateRules.GIFTS, t("gift.hint", b.getIntArray("prices")[i], gifts[i], SenateRules.GIFTS));
            boolean owed = data.getList("promises", Tag.TAG_COMPOUND).stream().anyMatch(q -> ((CompoundTag) q).getString("party").equals(p.name()));
            button(t("promise"), x + 218, y, w - 218, () -> send("promise " + p.name()), here && !b.getBoolean("promised" + i) && !owed, t("promise." + p.name().toLowerCase(Locale.ROOT), SenateRules.PROMISE_DAYS));
        }
        long wait = b.getLong("day") - data.getLong("day");
        button(t("withdraw"), x, top + H - 24, 90, () -> send("withdraw"), true, t("withdraw.hint"));
        button(wait > 0 ? t("vote.wait", wait) : t("vote"), x + 94, top + H - 24, w - 94, () -> send("vote"), here && wait <= 0, !here ? t("come_to_rome") : wait > 0 ? t("vote.wait.hint") : null);
    }

    // ------------------------------------------------------------------ picture

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float partial) {
        renderTransparentBackground(g);
        g.fill(left - 4, top - 4, left + W + 4, top + H + 4, BORDER);
        g.fill(left - 2, top - 2, left + W + 2, top + H + 2, GOLD);
        g.fill(left, top, left + W, top + H, PARCHMENT);
        g.fill(left, top, left + W, top + 19, CRIMSON);
        g.fill(left, top + 18, left + W, top + 19, GOLD);
        int px = left + 6, py = top + 25, pw = SIDE - 10, ph = 108;
        g.fill(px - 1, py - 1, px + pw + 1, py + ph + 1, BORDER);
        g.fillGradient(px, py, px + pw, py + ph, 0xFFB9A078, 0xFF6E4A34);
        for (int i = 0; i < 4; i++) {                                                 // columns behind him
            int cx = px + 6 + i * 27;
            g.fill(cx, py + 6, cx + 9, py + ph - 16, 0xFFE6DCC4);
            g.fill(cx + 2, py + 8, cx + 3, py + ph - 16, 0xFFCDBF9E);
            g.fill(cx + 6, py + 8, cx + 7, py + ph - 16, 0xFFCDBF9E);
            g.fill(cx - 2, py + 3, cx + 11, py + 7, 0xFFF2EAD6);
        }
        g.fill(px, py + ph - 16, px + pw, py + ph, 0xFF8E2B26);
        if (consul != null) InventoryScreen.renderEntityInInventoryFollowsAngle(g, px, py, px + pw, py + ph + 2, 46, 0.02f, 0.3f, 0.05f, consul);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        super.render(g, mx, my, partial);
        g.drawString(font, title.copy().withStyle(ChatFormatting.BOLD), left + 8, top + 6, 0xFFE8C766, true);
        Component coins = t("purse", data.getInt("denarii"));
        g.drawString(font, coins, left + W - 8 - font.width(coins), top + 6, 0xFFF6E3A8, true);
        side(g);
        int x = left + SIDE + 8, y = top + 46, w = W - SIDE - 16;
        if (!data.getBoolean("met")) {
            y = text(g, t(data.getBoolean("standsYet") ? "stranger" : "stranger_building", data.getString("consul")), x, y, w, INK) + 6;
            text(g, t("far", data.getInt("far"), Component.translatable("rebuildrome.direction." + data.getString("dir"))), x, y, w, MUTED);
            return;
        }
        switch (tab) {
            case 1 -> renderTasks(g, x, y, w);
            case 2 -> { if (ballot() != null && ballot().getString("motion").isEmpty()) renderVote(g, x, y, w); else renderOffices(g, x, y, w); }
            case 3 -> {
                if (ballot() != null && !ballot().getString("motion").isEmpty()) renderVote(g, x, y, w);
                else if (aimed != null) g.drawString(font, t("whom." + aimed.name().toLowerCase(Locale.ROOT)), x, y, INK, false);
                else if (ballot() != null) text(g, t("open_election"), x, y, w, MUTED);
                else {
                    g.drawString(font, t("motions.intro"), x, y, MUTED, false);
                    long wait = data.getLong("nextVote") - data.getLong("day");
                    if (wait > 0) text(g, t("next_vote", wait), x, top + 146, w, MUTED);
                    if (data.contains("loan")) text(g, t("loan", data.getInt("loan"), Math.max(0, data.getInt("loanDays"))), x, top + 170, w, INK);
                }
            }
            default -> renderStanding(g, x, y, w);
        }
    }

    private void side(GuiGraphics g) {
        int x = left + 6, y = top + 138, w = SIDE - 10;
        g.drawString(font, t("standing"), x, y, MUTED, false);
        String n = Integer.toString((int) Math.round(data.getDouble("standing")));
        g.drawString(font, n, x + w - font.width(n), y, INK, false);
        bar(g, x, y + 10, w, data.getDouble("standing") / 100, GOLD);
        Office next = SenateRules.next(data.getInt("office"));
        if (next != null) g.fill(x + w * next.standing / 100, y + 8, x + w * next.standing / 100 + 1, y + 17, CRIMSON);
        y += 22;
        int[] f = data.getIntArray("favour");
        for (int i = 0; i < 3; i++) {
            g.drawString(font, t("party." + Party.values()[i].name().toLowerCase(Locale.ROOT)), x, y, COLOURS[i] & 0xFFFFFF, false);
            int mid = x + w / 2, to = mid + f[i] * (w / 2 - 1) / SenateRules.MAX_FAVOUR;
            g.fill(x, y + 10, x + w, y + 14, 0xFFBFAF8A);
            g.fill(Math.min(mid, to), y + 10, Math.max(mid, to) + 1, y + 14, f[i] < 0 ? 0xFF8A8074 : COLOURS[i]);
            g.fill(mid, y + 9, mid + 1, y + 15, BORDER);
            y += 21;
        }
    }

    private void bar(GuiGraphics g, int x, int y, int w, double share, int colour) {
        g.fill(x, y, x + w, y + 5, BORDER);
        g.fill(x + 1, y + 1, x + w - 1, y + 4, 0xFFBFAF8A);
        g.fill(x + 1, y + 1, x + 1 + (int) Math.round((w - 2) * Math.clamp(share, 0, 1)), y + 4, colour);
    }

    private int text(GuiGraphics g, Component c, int x, int y, int w, int colour) {
        for (var line : font.split(c, w)) {
            g.drawString(font, line, x, y, colour, false);
            y += 10;
        }
        return y;
    }

    private void line(GuiGraphics g, int x, int y, int w) { g.fill(x, y, x + w, y + 1, 0xFFBFAF8A); }

    private void renderStanding(GuiGraphics g, int x, int y, int w) {
        int office = data.getInt("office");
        boolean crossed = data.getBoolean("crossed");
        y = text(g, t(crossed ? "says.enemy" : data.getBoolean("emperor") ? "says.emperor" : data.getBoolean("father") ? "says.father" : data.getDouble("standing") < 20 ? "says.cool" : data.getDouble("standing") < 60 ? "says.warm" : "says.great",
                data.getString("consul")), x, y, w, INK) + 4;
        line(g, x, y, w);
        y += 5;
        g.drawString(font, t("your_office"), x, y, MUTED, false);
        Component o = data.getBoolean("father") && !data.getBoolean("emperor") ? Component.translatable("rebuildrome.office.pater_patriae") : office(office);
        g.drawString(font, o.copy().withStyle(ChatFormatting.BOLD), x + w - font.width(o.copy().withStyle(ChatFormatting.BOLD)), y, INK, false);
        y = text(g, t("power." + Office.of(office).name().toLowerCase(Locale.ROOT)), x, y + 12, w, INK) + 4;
        line(g, x, y, w);
        y += 5;
        Office next = SenateRules.next(office);
        if (next != null && !crossed) {
            g.drawString(font, t("next_office", office(next.ordinal())), x, y, MUTED, false);
            y = need(g, x, y + 12, w, t("need.city", Component.translatable("rebuildrome.city_tier." + new String[]{"vicus", "oppidum", "municipium", "colonia", "urbs", "caput_imperii"}[next.tier])), data.getInt("tier") >= next.tier);
            y = need(g, x, y, w, t("need.standing", next.standing), data.getDouble("standing") >= next.standing);
            if (data.getBoolean("elections")) y = need(g, x, y, w, t("need.election"), false);
            y += 3;
        }
        for (Tag e : data.getList("promises", Tag.TAG_COMPOUND)) {
            CompoundTag q = (CompoundTag) e;
            y = text(g, t("owed." + q.getString("party").toLowerCase(Locale.ROOT), Math.max(0, q.getInt("days"))), x, y, w, BAD);
        }
        if (data.contains("loan")) y = text(g, t("loan", data.getInt("loan"), Math.max(0, data.getInt("loanDays"))), x, y, w, INK);
        if (!data.getBoolean("here")) text(g, t("far", data.getInt("far"), Component.translatable("rebuildrome.direction." + data.getString("dir"))), x, Math.max(y, top + H - 24), w, MUTED);
    }

    private int need(GuiGraphics g, int x, int y, int w, Component c, boolean done) {
        g.drawString(font, done ? "✔" : "•", x + 2, y, done ? GOOD : MUTED, false);
        return text(g, c, x + 14, y, w - 14, done ? GOOD : INK);
    }

    private void renderTasks(GuiGraphics g, int x, int y, int w) {
        var jobs = data.getList("jobs", Tag.TAG_COMPOUND);
        if (jobs.isEmpty()) { text(g, t("no_tasks"), x, y, w, MUTED); return; }
        for (Tag e : jobs) {
            CompoundTag j = (CompoundTag) e;
            boolean taken = j.getBoolean("taken");
            g.fill(x - 2, y - 2, x + w + 2, y + 31, taken ? 0xFFF6E3A8 : DARK);
            g.fill(x - 2, y - 2, x, y + 31, COLOURS[Party.valueOf(j.getString("party")).ordinal()]);
            Component text = Component.Serializer.fromJson(j.getString("text"), Minecraft.getInstance().level.registryAccess());
            int ty = y;
            for (var line : font.split(text == null ? Component.empty() : text, w - (taken && !j.getString("kind").equals("FOUND") ? 86 : 68)).stream().limit(2).toList()) { g.drawString(font, line, x + 3, ty, INK, false); ty += 10; }
            Component pay = t("reward", j.getInt("pay"), j.getInt("standing"));
            long days = j.getLong("until") - data.getLong("day");
            if (taken && j.getInt("goal") > 1) pay = pay.copy().append("   ").append(t("progress", (int) j.getDouble("have"), j.getInt("goal")));
            if (taken && j.getLong("until") >= 0) pay = pay.copy().append("   ").append(t("days", Math.max(0, days)));
            g.drawString(font, pay, x + 3, y + 21, MUTED, false);
            y += 36;
        }
    }

    private void renderOffices(GuiGraphics g, int x, int y, int w) {
        int office = data.getInt("office");
        for (int i = 1; i <= 4; i++) {
            Office o = Office.of(i);
            boolean has = office >= i, next = office + 1 == i;
            g.fill(x - 2, y - 2, x + w + 2, y + 32, has ? 0xFFF6E3A8 : next ? PARCHMENT : DARK);
            g.renderOutline(x - 2, y - 2, w + 4, 34, has ? GOLD : next ? CRIMSON : 0xFFBFAF8A);
            g.drawString(font, office(i).copy().withStyle(ChatFormatting.BOLD), x + 3, y + 1, has || next ? INK : MUTED, false);
            Component r = has ? t("has") : t("needs_short", Component.translatable("rebuildrome.city_tier." + new String[]{"", "oppidum", "municipium", "colonia", "urbs"}[i]), o.standing);
            g.drawString(font, r, x + w - 3 - font.width(r), y + 1, has ? GOOD : MUTED, false);
            int ty = y + 11;
            for (var line : font.split(t("power." + o.name().toLowerCase(Locale.ROOT)), w - 6).stream().limit(2).toList()) { g.drawString(font, line, x + 3, ty, has || next ? INK : MUTED, false); ty += 9; }
            y += 37;
        }
    }

    /** The benches of the senate in half a circle, every seat a dot: lit = votes for it, as far as one can tell. */
    private void renderVote(GuiGraphics g, int x, int y, int w) {
        CompoundTag b = ballot();
        String m = b.getString("motion");
        Component what = m.isEmpty() ? t("election", office(data.getInt("office") + 1)) : Motion.valueOf(m).aimed() ? t("motion." + m.toLowerCase(Locale.ROOT), b.getString("name")) : t("motion." + m.toLowerCase(Locale.ROOT));
        g.drawCenteredString(font, "", 0, 0, 0);
        text(g, what.copy().withStyle(ChatFormatting.BOLD), x, y, w, INK);
        var parties = b.getList("parties", Tag.TAG_COMPOUND);
        List<double[]> seats = new ArrayList<>();                                     // {angle, x, y}
        int rows = 7, cx = x + w / 2, base = top + 138;
        double all = 0;
        for (int r = 0; r < rows; r++) all += 38 + r * 7;
        int left = SenateRules.SEATS;
        for (int r = 0; r < rows; r++) {
            double rad = 38 + r * 7;
            int n = r == rows - 1 ? left : (int) Math.round(SenateRules.SEATS * rad / all);
            left -= n;
            for (int k = 0; k < n; k++) {
                double a = Math.PI * (0.02 + 0.96 * k / (n - 1.0));
                seats.add(new double[]{a, cx - Math.cos(a) * rad, base - Math.sin(a) * rad});
            }
        }
        seats.sort(java.util.Comparator.comparingDouble(s -> s[0]));
        int i = 0;
        for (int p = 0; p < 3; p++) {
            int yes = parties.getCompound(p).getInt("yes"), of = Party.values()[p].seats;
            for (int k = 0; k < of; k++, i++) {
                boolean lit = (int) ((long) (k * 61 + 17) % of) < yes;                     // spread over the benches, always the same men
                int sx = (int) Math.round(seats.get(i)[1]), sy = (int) Math.round(seats.get(i)[2]);
                g.fill(sx - 1, sy - 1, sx + 2, sy + 2, lit ? COLOURS[p] : 0xFFCDBB92);
            }
        }
        int sum = b.getInt("sum");
        Component n = t("about", sum, SenateRules.SEATS - sum);
        g.drawString(font, n, cx - font.width(n) / 2, base - 12, sum > SenateRules.SEATS / 2 + 12 ? GOOD : sum < SenateRules.SEATS / 2 - 12 ? BAD : INK, false);
        int friends = b.getInt("friends"), against = b.getInt("against");         // people he knows, and the one who stands against him
        if (friends != 0) g.drawString(font, t("people", (friends > 0 ? "+" : "") + friends), x, y + 11, friends > 0 ? GOOD : BAD, false);
        if (against > 0) {
            Component foe = t("rival", Component.translatable(b.getString("rival") + ".short"), -against);
            g.drawString(font, foe, x + w - font.width(foe), y + 11, BAD, false);
        }
        for (int p = 0; p < 3; p++) {
            int py = top + 150 + p * 22, yes = parties.getCompound(p).getInt("yes"), of = Party.values()[p].seats;
            g.drawString(font, t("party." + Party.values()[p].name().toLowerCase(Locale.ROOT)), x, py - 4, COLOURS[p] & 0xFFFFFF, false);
            g.drawString(font, yes + " / " + of, x, py + 5, INK, false);
            bar(g, x + 46, py + 6, 66, yes / (double) of, COLOURS[p]);
        }
    }
}
