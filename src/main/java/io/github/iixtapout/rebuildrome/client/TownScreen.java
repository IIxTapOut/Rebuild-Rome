package io.github.iixtapout.rebuildrome.client;

import io.github.iixtapout.rebuildrome.city.CityNetwork;
import io.github.iixtapout.rebuildrome.city.plan.Lot;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * One's own town: the map to click on, and beside it what a lot is good for, what it costs, and the button that has it built. Before there is a town,
 * the same sheet shows the surveyor's proposal.
 */
public final class TownScreen extends ParchmentScreen {
    private static final int W = 452, H = 262, MAP = 212, MX = 7, MY = 42, RX = MX + MAP + 8, RW = W - RX - 7, BOTTOM = MY + MAP;
    private static final int BUILT = 0xFFB65A3C, WORK = 0xFFE0A23A, OPEN = 0xFFF3E4B4, LATER = 0xFFD3C7A6, SHUT = 0xFFA79F8E, GREENS = 0xFF93AD6B, WARN = 0xFFB3261E;
    static final String[] STUFF = {"minecraft:oak_log", "minecraft:stone_bricks", "minecraft:bricks", "rebuildrome:marble"};
    private static final String[] KEYS = {"wood", "stone", "brick", "marble"};

    private CompoundTag data;
    /** A lot ("12"), a house beside the plan ("@…"), "free" = the page for building freely, "store" = the storehouse, "" = the town as a whole. */
    private String selected = "";
    private int refresh, scroll;
    private double zoom = 1, midX = 0.5, midZ = 0.5;
    private boolean dragged;
    private EditBox name;
    /** Size of the next proposal; frames of the lots in the world. */
    private static int size = 1;
    private static boolean outlines = true;
    /** Colours of the lots of a proposal, by the rank that opens them. */
    private static final int[] TIER = {0xFFB4452F, 0xFFC87A35, 0xFFC4A03C, 0xFF7D9450, 0xFF4F86A3, 0xFF8A609E};
    private final Map<String, ItemStack> items = new HashMap<>();

    private TownScreen(CompoundTag data) {
        super(Component.empty(), W, H);
        this.data = data;
    }

    public static void show(CompoundTag data) {
        Minecraft mc = Minecraft.getInstance();
        CityOutlines.update(data);
        if (mc.screen instanceof TownScreen s) {
            if (!s.state().equals(data.getString("state")) || s.data.getInt("variant") != data.getInt("variant")) { s.selected = ""; s.zoom = 1; s.midX = s.midZ = 0.5; }
            s.data = data;
        } else if (data.getBoolean("open")) {
            TownScreen s = new TownScreen(data);
            s.selected = data.getString("look");
            mc.setScreen(s);
        }
    }

    /** Dev/autotest. */
    public static void devSelect(String what) { if (Minecraft.getInstance().screen instanceof TownScreen s) s.select(what, true); }

    /** Dev/autotest: begins to place this building. */
    public static void devFree(String path) {
        if (Minecraft.getInstance().screen instanceof TownScreen s)
            for (Tag t : s.data.getCompound("free").getList("pieces", Tag.TAG_COMPOUND)) if (((CompoundTag) t).getString("path").equals(path)) { FreePlacer.start((CompoundTag) t, s.data); return; }
    }

    private String state() { return data.getString("state"); }

    private boolean founded() { return state().equals("accepted"); }

    private CitySheet sheet() {
        CitySheet s = CitySheet.current;
        return s != null && s.groma.asLong() == data.getLong("groma") && data.contains("lots") ? s : null;
    }

    static boolean outlinesShown() { return outlines; }

    @Override void send(String command) { PacketDistributor.sendToServer(new CityNetwork.Order(BlockPos.of(data.getLong("groma")), command)); }

    @Override Component head() { return name != null ? Component.empty() : founded() ? Component.literal(data.getString("town")) : Component.translatable("rebuildrome.city.title"); }

    @Override Component corner() { return !founded() ? null : Component.translatable("rebuildrome.city.tier." + data.getInt("tier")); }

    @Override
    protected void init() {
        super.init();
        if (name != null) edit(name.getValue());
    }

    private void edit(String text) {
        clearWidgets();
        name = new EditBox(font, left + 6, top + 3, 160, 13, Component.translatable("rebuildrome.town.rename"));
        name.setMaxLength(28);
        name.setValue(text);
        addRenderableWidget(name);
        setFocused(name);
        name.setFocused(true);
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (name != null) {
            if (key == 257 || key == 335) send("name " + name.getValue());
            if (key == 257 || key == 335 || key == 256) { name = null; clearWidgets(); return true; }
            return super.keyPressed(key, scan, mods) || true;
        }
        if (minecraft.options.keyInventory.matches(key, scan)) { onClose(); return true; }
        return super.keyPressed(key, scan, mods);
    }

    @Override
    public void tick() {
        boolean busy = data.getDouble("works") >= 0 || data.getInt("busy") > 0 || state().equals("survey") || data.getBoolean("searching");
        if (++refresh % (busy ? 10 : 40) == 0 && (!state().equals("none") || data.getBoolean("searching"))) send("refresh");
    }

    private void select(String what, boolean go) {
        selected = what;
        scroll = 0;
        if (!founded()) return;
        send("look " + (what.isEmpty() ? "-1" : what));
        int[] r = go && zoom > 1 && sheet() != null ? rect(what) : null;
        if (r != null) { midX = (r[0] + r[2] + 1) / 2.0 / sheet().plan.w; midZ = (r[1] + r[3] + 1) / 2.0 / sheet().plan.d; }
    }

    /** Ground of a lot or house in columns of the plan. */
    private int[] rect(String what) {
        for (int i = 0; i < sheet().plan.lots.size(); i++) if (what.equals(String.valueOf(i))) {
            var r = sheet().plan.lots.get(i).rect();
            return new int[]{r.minX(), r.minZ(), r.maxX(), r.maxZ()};
        }
        for (Tag t : data.getList("extra", Tag.TAG_COMPOUND)) if (((CompoundTag) t).getString("id").equals(what)) return rect((CompoundTag) t);
        return null;
    }

    private int[] rect(CompoundTag extra) {
        int[] r = extra.getIntArray("rect");
        return new int[]{r[0] - sheet().x0, r[1] - sheet().z0, r[2] - sheet().x0, r[3] - sheet().z0};
    }

    // ------------------------------------------------------------------ map

    private double scale() { return MAP / (double) Math.max(sheet().plan.w, sheet().plan.d) * zoom; }

    private double sx(double column) { return left + MX + MAP / 2.0 + (column - midX * sheet().plan.w) * scale(); }

    private double sz(double row) { return top + MY + MAP / 2.0 + (row - midZ * sheet().plan.d) * scale(); }

    private boolean onMap(double mx, double my) { return mx >= left + MX && mx < left + MX + MAP && my >= top + MY && my < top + MY + MAP; }

    private boolean over(int[] r, double mx, double my) { return mx >= sx(r[0]) && mx < sx(r[2] + 1) && my >= sz(r[1]) && my < sz(r[3] + 1); }

    private String at(double mx, double my) {
        if (sheet() == null || !onMap(mx, my)) return "";
        for (Tag t : data.getList("extra", Tag.TAG_COMPOUND)) if (over(rect((CompoundTag) t), mx, my)) return ((CompoundTag) t).getString("id");
        for (int i = 0; i < sheet().plan.lots.size(); i++) if (over(rect(String.valueOf(i)), mx, my)) return String.valueOf(i);
        return "";
    }

    @Override public boolean mouseClicked(double mx, double my, int button) {
        dragged = false;
        return onMap(mx, my) && button == 0 || super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        if (button == 0 && onMap(mx, my) && !dragged && sheet() != null) {
            minecraft.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK, 1.2f));
            select(at(mx, my), false);
            return true;
        }
        return super.mouseReleased(mx, my, button);
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (sheet() == null || !onMap(mx, my)) return super.mouseDragged(mx, my, button, dx, dy);
        if (Math.abs(dx) + Math.abs(dy) > 0.6) dragged = true;
        midX = Math.clamp(midX - dx / (MAP * zoom), 0, 1);
        midZ = Math.clamp(midZ - dy / (MAP * zoom), 0, 1);
        return true;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double h, double v) {
        if ((selected.equals("free") || selected.equals("store")) && !onMap(mx, my)) { scroll = Math.max(0, scroll - (int) Math.signum(v) * 2); return true; }
        if (sheet() == null || !onMap(mx, my)) return super.mouseScrolled(mx, my, h, v);
        double was = zoom, px = (mx - left - MX - MAP / 2.0) / MAP, pz = (my - top - MY - MAP / 2.0) / MAP;
        zoom = Math.clamp(zoom * (v > 0 ? 1.25 : 0.8), 1, 6);
        midX = Math.clamp(midX + px / was - px / zoom, 0, 1);
        midZ = Math.clamp(midZ + pz / was - pz / zoom, 0, 1);
        if (zoom == 1) midX = midZ = 0.5;
        return true;
    }

    private void map(GuiGraphics g, int mx, int my) {
        CitySheet s = sheet();
        g.fill(left + MX - 1, top + MY - 1, left + MX + MAP + 1, top + MY + MAP + 1, BORDER);
        g.fill(left + MX, top + MY, left + MX + MAP, top + MY + MAP, 0xFFDFCFA4);
        if (s == null) return;
        g.enableScissor(left + MX, top + MY, left + MX + MAP, top + MY + MAP);
        g.pose().pushPose();
        g.pose().translate(sx(0), sz(0), 0);
        g.pose().scale((float) scale(), (float) scale(), 1);
        g.blit(CitySheet.MAP, 0, 0, 0, 0, s.plan.w, s.plan.d, s.plan.w, s.plan.d);
        g.pose().popPose();
        String hover = at(mx, my);
        int opened = data.getInt("opened");
        int[] lots = data.getIntArray("lots"), levels = data.getIntArray("levels"), done = data.getIntArray("done");
        ListTag icons = data.getList("icons", Tag.TAG_STRING), names = data.getList("names", Tag.TAG_STRING);
        String over = null;
        for (int i = 0; i < s.plan.lots.size() && i < lots.length; i++) {
            Lot l = s.plan.lots.get(i);
            boolean later = l.opens() > opened, green = icons.getString(i).equals("minecraft:poppy");
            int colour = !founded() ? lots[i] == 3 ? SHUT : TIER[Math.clamp(l.opens(), 0, 5)] : green ? GREENS : lots[i] == 2 ? BUILT : lots[i] == 3 ? SHUT : later ? LATER : OPEN;
            if (lots[i] != 2 && lots[i] != 1 && founded()) colour = colour & 0xFFFFFF | (later ? 0x90000000 : 0xF0000000);
            cell(g, rect(String.valueOf(i)), String.valueOf(i), hover, colour, founded() && (later || green), green ? "" : icons.getString(i), levels.length > i ? levels[i] : 0, done.length > i ? done[i] : -1);
            if (hover.equals(String.valueOf(i))) over = names.getString(i);
        }
        for (Tag t : data.getList("extra", Tag.TAG_COMPOUND)) {
            CompoundTag e = (CompoundTag) t;
            cell(g, rect(e), e.getString("id"), hover, e.getInt("done") >= 0 && e.getInt("level") <= 0 ? OPEN : BUILT, false, e.getString("icon"), e.getInt("level"), e.getInt("done"));
            if (hover.equals(e.getString("id"))) over = e.getString("name");
        }
        var me = minecraft.player;
        if (me != null) {
            int px = (int) Math.round(sx(me.getX() - s.x0)), pz = (int) Math.round(sz(me.getZ() - s.z0));
            g.pose().pushPose();
            g.pose().translate(0, 0, 200);
            g.fill(px - 2, pz - 2, px + 2, pz + 2, 0xFF000000);
            g.fill(px - 1, pz - 1, px + 1, pz + 1, 0xFF6FE06F);
            g.pose().popPose();
        }
        g.disableScissor();
        double works = data.getDouble("works");
        if (works >= 0) {
            g.pose().pushPose();
            g.pose().translate(0, 0, 210);
            g.fill(left + MX, top + BOTTOM - 14, left + MX + MAP, top + BOTTOM, 0xE8EFE2C0);
            text(g, Component.translatable("rebuildrome.city.building"), left + MX + 4, top + BOTTOM - 11, 0.9f, INK);
            bar(g, left + MX + MAP - 84, top + BOTTOM - 10, 78, 6, works);
            g.pose().popPose();
        }
        if (over != null) hint = Component.translatable(over).withStyle(ChatFormatting.WHITE);
    }

    /** One building or lot on the map. */
    private void cell(GuiGraphics g, int[] r, String id, String hover, int colour, boolean faint, String icon, int level, int done) {
        int a = (int) Math.round(sx(r[0])), b = (int) Math.round(sz(r[1])), c = (int) Math.round(sx(r[2] + 1)), d = (int) Math.round(sz(r[3] + 1));
        g.fill(a, b, c, d, colour);
        if (done >= 0) g.fill(a, (int) Math.round(d - (d - b) * (0.08 + 0.92 * done / 100.0)), c, d, WORK);
        g.renderOutline(a, b, c - a, d - b, id.equals(selected) ? 0xFFFFFFFF : id.equals(hover) ? CRIMSON : faint ? 0xFF9C8B66 : BORDER);
        if (id.equals(selected)) g.renderOutline(a - 1, b - 1, c - a + 2, d - b + 2, CRIMSON);
        int room = Math.min(c - a, d - b);
        if (room >= 9 && !icon.isEmpty()) icon(g, icon, (a + c) / 2f, (b + d) / 2f, Math.min(room - 2, 20) / 16f);
        if (room >= 20 && level > 1) text(g, Component.literal("" + level), c - 6, d - 8, 0.8f, 0xFFFFFF);
    }

    // ------------------------------------------------------------------ page

    private void icon(GuiGraphics g, String id, float cx, float cy, float s) {
        g.pose().pushPose();
        g.pose().translate(cx - 8 * s, cy - 8 * s, 0);
        g.pose().scale(s, s, 0.2f);
        g.renderItem(items.computeIfAbsent(id, k -> new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(k)))), 0, 0);
        g.pose().popPose();
    }

    private void bar(GuiGraphics g, int x, int y, int w, int h, double part) {
        g.fill(x - 1, y - 1, x + w + 1, y + h + 1, BORDER);
        g.fill(x, y, x + w, y + h, 0xFFD9C48F);
        g.fill(x, y, x + (int) (w * Math.clamp(part, 0, 1)), y + h, CRIMSON);
    }

    private int stat(GuiGraphics g, int x, String icon, String text, int colour, int mx, int my, Component tip) {
        icon(g, icon, x + 6, top + 30, 0.75f);
        text(g, Component.literal(text), x + 14, top + 27, 0.9f, colour);
        int w = 14 + (int) (font.width(text) * 0.9f);
        if (in(mx, my, x, top + 22, w, 16)) hint = tip;
        if (!icon.equals("minecraft:player_head") && !icon.equals("minecraft:sunflower")) spot(x, top + 22, w, 16, () -> select("store", false));
        return x + w + 9;
    }

    private static String number(int n) { return n >= 100_000 ? n / 1000 + "k" : n >= 10_000 ? n / 1000 + "." + n % 1000 / 100 + "k" : String.valueOf(n); }

    @Override
    void page(GuiGraphics g, int mx, int my) {
        g.fill(left, top + 19, left + W, top + 38, DARK);
        g.fill(left, top + 38, left + W, top + 39, EDGE);
        if (!founded()) { plan(g, mx, my); return; }
        int people = data.getInt("people"), homes = data.getInt("homes"), mood = data.getInt("mood");
        int x = left + 8;
        x = stat(g, x, "minecraft:player_head", people + "/" + homes, people < homes ? INK : GREEN, mx, my, Component.translatable("rebuildrome.town.tip.people", people, homes, data.getInt("room")));
        x = stat(g, x, "minecraft:sunflower", mood + "%", mood >= 60 ? GREEN : mood < 45 ? RED : INK, mx, my, Component.translatable("rebuildrome.town.tip.mood"));
        x = stat(g, x, "rebuildrome:denarius", number(data.getInt("coins")), INK, mx, my, Component.translatable("rebuildrome.town.tip.coins", data.getInt("coins"), data.getInt("tax"), data.getInt("purse") - data.getInt("coins")));
        int[] stock = data.getIntArray("stock");
        for (int k = 0; k < 4 && k < stock.length; k++)
            x = stat(g, x, STUFF[k], number(stock[k]), INK, mx, my, Component.translatable("rebuildrome.town.tip.stuff", Component.translatable("rebuildrome.town.stuff." + KEYS[k]), stock[k]));
        if (name == null) button(g, Component.literal("✎"), left + 11 + font.width(head().copy().withStyle(ChatFormatting.BOLD)), top + 3, 13, 12, true, false, mx, my, null, () -> edit(data.getString("town")), Component.translatable("rebuildrome.town.rename"));
        map(g, mx, my);
        if (selected.equals("free")) free(g, mx, my);
        else if (selected.equals("store")) store(g, mx, my);
        else if (!selected.isEmpty() && data.getCompound("detail").getString("id").equals(selected)) detail(g, mx, my, data.getCompound("detail"));
        else town(g, mx, my);
    }

    /** Before the town is founded: the surveyor's proposal. */
    private void plan(GuiGraphics g, int mx, int my) {
        CitySheet s = sheet();
        boolean survey = state().equals("survey"), proposal = state().equals("proposal") && s != null;
        fit(g, Component.translatable(survey ? "rebuildrome.city.surveying" : proposal ? "rebuildrome.city.head.proposal" : "rebuildrome.city.head.none"), left + 8, top + 25, W - 16, 1, INK);
        map(g, mx, my);
        int x = left + RX, y = top + MY, by = top + BOTTOM;
        if (survey) {
            y = lines(g, Component.translatable("rebuildrome.city.survey.about"), x, y, RW, 0.95f, INK, 8) + 8;
            bar(g, x + 1, y, RW - 2, 6, data.getDouble("progress"));
            text(g, Component.translatable(data.getDouble("progress") < 1 ? "rebuildrome.city.surveying" : "rebuildrome.city.drawing"), x, y + 11, 0.9f, MUTED);
            return;
        }
        int lot = proposal && !selected.isEmpty() && !selected.startsWith("@") && !selected.equals("free") ? Integer.parseInt(selected) : -1;
        if (lot >= 0 && lot < s.plan.lots.size()) {
            Lot l = s.plan.lots.get(lot);
            boolean shut = data.getIntArray("lots")[lot] == 3;
            icon(g, data.getList("icons", Tag.TAG_STRING).getString(lot), x + 10, y + 9, 1.15f);
            fit(g, Component.translatable(data.getList("names", Tag.TAG_STRING).getString(lot)).withStyle(ChatFormatting.BOLD), x + 23, y + 1, RW - 40, 1, INK);
            fit(g, Component.translatable(shut ? "rebuildrome.town.state.shut" : "rebuildrome.town.state.later", Component.translatable("rebuildrome.city.tier." + Math.clamp(l.opens(), 0, 5))), x + 23, y + 11, RW - 40, 0.9f, MUTED);
            button(g, Component.literal("✕"), x + RW - 14, y, 14, 13, true, false, mx, my, null, () -> selected = "", Component.translatable("rebuildrome.town.back"));
            y += 26;
            if (lot > 0) {
                int half = (RW - 4) / 2;
                button(g, Component.translatable("rebuildrome.city.lot.swap"), x, y, half, 16, true, false, mx, my, "lot " + lot + " swap", null, Component.translatable("rebuildrome.city.lot.swap.hint"));
                button(g, Component.translatable(shut ? "rebuildrome.city.lot.open" : "rebuildrome.city.lot.close"), x + half + 4, y, half, 16, true, false, mx, my, "lot " + lot + (shut ? " open" : " close"), null, Component.translatable("rebuildrome.town.close.hint"));
            }
        } else if (proposal) {
            y = lines(g, Component.translatable("rebuildrome.city.proposal.about"), x, y, RW, 0.95f, INK, 6) + 5;
            text(g, Component.translatable("rebuildrome.city.lots", s.plan.lots.size()).append(" · ").append(Component.translatable("rebuildrome.city.gates", s.plan.wall.gates().size(), s.plan.wall.towers().size())), x, y, 0.9f, MUTED);
            y += 14;
            text(g, Component.translatable("rebuildrome.city.legend"), x, y, 0.9f, MUTED);
            y += 11;
            for (int t = 0; t < 6; t++) {
                int a = x + t % 2 * (RW / 2), b = y + t / 2 * 11;
                g.fill(a, b, a + 8, b + 8, BORDER);
                g.fill(a + 1, b + 1, a + 7, b + 7, TIER[t]);
                fit(g, Component.translatable("rebuildrome.city.tier." + t), a + 12, b, RW / 2 - 14, 0.9f, INK);
            }
            y += 36;
        } else y = lines(g, Component.translatable("rebuildrome.city.intro"), x, y, RW, 0.95f, INK, 12) + 6;
        if (lot < 0) {
            int land = data.getInt("land");
            box(g, x, y, RW, 24);
            g.fill(x + 5, y + 8, x + 13, y + 16, BORDER);
            g.fill(x + 6, y + 9, x + 12, y + 15, new int[]{0xFF4E8A3A, 0xFF7FA23C, 0xFFD0982E, 0xFFB03A2A, 0xFF3C78A8}[Math.clamp(land, 0, 4)]);
            fit(g, Component.translatable("rebuildrome.city.land").append(" ").append(Component.translatable("rebuildrome.city.land." + land)), x + 18, y + 4, RW - 22, 0.95f, INK);
            fit(g, Component.translatable("rebuildrome.city.land.span", data.getInt("span")), x + 18, y + 14, RW - 22, 0.8f, MUTED);
            if (in(mx, my, x, y, RW, 24)) hint = Component.translatable("rebuildrome.city.land.hint." + land);
        }
        // from below: found, propose, size
        by -= 24;
        if (proposal) {
            big(g, Component.translatable("rebuildrome.city.accept"), x, by, RW, 24, true, mx, my, "accept", Component.translatable("rebuildrome.city.accept.hint"));
            by -= 20;
        }
        String propose = "propose " + size + " " + (proposal && data.getInt("radius") == io.github.iixtapout.rebuildrome.city.CityMenu.SIZES[size] ? data.getInt("variant") + 1 : 0);
        if (proposal) button(g, Component.translatable("rebuildrome.city.again"), x, by, RW, 16, true, false, mx, my, propose, null, Component.translatable("rebuildrome.city.again.hint"));
        else big(g, Component.translatable("rebuildrome.city.survey"), x, by, RW, 24, true, mx, my, propose, Component.translatable("rebuildrome.city.survey.hint"));
        by -= 19;
        int third = (RW - 6) / 3;
        for (int k = 0; k < 3; k++) {
            int n = k;
            button(g, Component.translatable("rebuildrome.city.size." + k), x + k * (third + 3), by, third, 16, true, size == k, mx, my, null, () -> size = n, Component.translatable("rebuildrome.city.size.hint", 2 * io.github.iixtapout.rebuildrome.city.CityMenu.SIZES[k]));
        }
        if (!proposal || data.getInt("land") >= 2) button(g, Component.translatable(data.getBoolean("searching") ? "rebuildrome.city.site.searching" : "rebuildrome.city.site"), x, by - (proposal ? 38 : 19), RW, 16, !data.getBoolean("searching"), false, mx, my, "site", null, Component.translatable("rebuildrome.city.site.hint"));
        if (proposal) button(g, Component.translatable(outlines ? "rebuildrome.city.outlines_on" : "rebuildrome.city.outlines_off"), x, by - 19, RW, 16, true, false, mx, my, null, () -> outlines = !outlines, Component.translatable("rebuildrome.city.outlines.hint"));
    }

    /** Nothing chosen: what comes next, what the next rank asks for, and what concerns the whole town. */
    private void town(GuiGraphics g, int mx, int my) {
        int x = left + RX, y = top + MY;
        text(g, Component.translatable("rebuildrome.town.next").withStyle(ChatFormatting.BOLD), x, y, 1, INK);
        y += 12;
        int[] next = data.getIntArray("next");
        ListTag names = data.getList("names", Tag.TAG_STRING), icons = data.getList("icons", Tag.TAG_STRING);
        for (int i : next) {
            field(g, x, y, RW, 16, true, mx, my, null, () -> select(String.valueOf(i), true), Component.translatable("rebuildrome.town.next.hint"));
            icon(g, icons.getString(i), x + 10, y + 8, 0.8f);
            fit(g, Component.translatable(names.getString(i)), x + 22, y + 4, RW - 26, 0.95f, INK);
            y += 18;
        }
        if (next.length == 0) y = lines(g, Component.translatable("rebuildrome.town.next.none"), x, y, RW, 0.9f, MUTED, 3);
        y += 5;
        if (data.contains("goal")) {
            text(g, Component.translatable("rebuildrome.town.goal", Component.translatable(data.getString("goal"))).withStyle(ChatFormatting.BOLD), x, y, 1, INK);
            y += 12;
            for (Tag e : data.getList("goals", Tag.TAG_COMPOUND)) {
                CompoundTag t = (CompoundTag) e;
                boolean done = t.getBoolean("done");
                text(g, Component.literal(done ? "✔" : "•"), x + 1, y, 0.9f, done ? GREEN : MUTED);
                fit(g, json(t.getString("text")), x + 12, y, RW - 12, 0.9f, done ? GREEN : INK);
                y += 10;
            }
        } else y = lines(g, Component.translatable("rebuildrome.town.goal.highest"), x, y, RW, 0.9f, MUTED, 2);
        // buttons from below
        int half = (RW - 4) / 2, by = top + BOTTOM - 16;
        boolean wall = data.getBoolean("wall");
        button(g, Component.translatable("rebuildrome.town.store"), x + (wall ? 0 : half + 4), by, wall ? RW : half, 16, true, false, mx, my, null, () -> select("store", false), Component.translatable("rebuildrome.town.store.hint"));
        if (!wall) button(g, Component.translatable("rebuildrome.city.wall"), x, by, half, 16, data.getDouble("works") < 0 && data.getInt("wallCoins") <= data.getInt("purse"), false, mx, my, "wall", null,
                Component.translatable("rebuildrome.town.wall.hint", data.getInt("wallStone"), data.getInt("wallCoins")));
        by -= 19;
        boolean auto = data.getBoolean("auto");
        button(g, Component.translatable("rebuildrome.town.free"), x + half + 4, by, half, 16, true, false, mx, my, null, () -> select("free", false), Component.translatable("rebuildrome.town.free.hint"));
        button(g, Component.translatable(auto ? "rebuildrome.town.auto_on" : "rebuildrome.town.auto_off"), x, by, half, 16, true, auto, mx, my, "auto", null, Component.translatable("rebuildrome.town.auto.hint"));
        fit(g, Component.translatable("rebuildrome.town.crews", data.getInt("busy"), data.getInt("crews")), x, by - 11, RW, 0.9f, MUTED);
    }

    private static final int ROW = 19;

    /** Everything that can be put where one likes; a click closes the map and shows the building in the world. */
    private void free(GuiGraphics g, int mx, int my) {
        int x = left + RX, y = top + MY;
        text(g, Component.translatable("rebuildrome.town.free").withStyle(ChatFormatting.BOLD), x, y + 2, 1, INK);
        button(g, Component.literal("✕"), x + RW - 14, y, 14, 13, true, false, mx, my, null, () -> select("", false), Component.translatable("rebuildrome.town.back"));
        y = lines(g, Component.translatable("rebuildrome.town.free.about"), x, y + 15, RW, 0.85f, MUTED, 3) + 3;
        ListTag l = data.getCompound("free").getList("pieces", Tag.TAG_COMPOUND);
        int fits = (top + BOTTOM - y) / ROW;
        scroll = Math.clamp(scroll, 0, Math.max(0, l.size() - fits));
        for (int k = 0; k < fits && k + scroll < l.size(); k++) {
            CompoundTag e = l.getCompound(k + scroll);
            boolean later = e.getInt("tier") > data.getInt("tier"), can = !later && e.getBoolean("enough");
            int[] cost = e.getIntArray("cost");
            Component price = Component.translatable("rebuildrome.town.free.price", cost[0], cost[1], cost[2], cost[3], e.getInt("coins"), clock(e.getInt("seconds")));
            field(g, x, y, RW - 7, ROW - 2, can, mx, my, null, () -> FreePlacer.start(e, data), later ? Component.translatable("rebuildrome.town.why.later", Component.translatable("rebuildrome.city.tier." + e.getInt("tier"))) : price);
            icon(g, e.getString("icon"), x + 10, y + 8.5f, 0.8f);
            fit(g, Component.translatable(e.getString("name")), x + 21, y + 5, RW - 74, 0.92f, later ? FAINT : INK);
            if (later) fit(g, Component.translatable("rebuildrome.city.tier." + e.getInt("tier")), x + RW - 50, y + 5, 40, 0.8f, FAINT);
            else {
                icon(g, "rebuildrome:denarius", x + RW - 44, y + 8.5f, 0.6f);
                text(g, Component.literal(number(e.getInt("coins"))), x + RW - 37, y + 5, 0.85f, can ? INK : RED);
            }
            y += ROW;
        }
        if (l.size() > fits) {
            int h = fits * ROW - 2, y0 = y - fits * ROW, bar = Math.max(12, h * fits / l.size());
            g.fill(x + RW - 4, y0, x + RW, y0 + h, 0xFFD9C48F);
            g.fill(x + RW - 4, y0 + (h - bar) * scroll / (l.size() - fits), x + RW, y0 + (h - bar) * scroll / (l.size() - fits) + bar, BORDER);
        }
    }

    /** All goods of the town: what there is, what comes in every day; a click takes some of it. */
    private void store(GuiGraphics g, int mx, int my) {
        int x = left + RX, y = top + MY, cols = 5, cw = (RW - 7) / cols, ch = 25;
        text(g, Component.translatable("rebuildrome.town.store").withStyle(ChatFormatting.BOLD), x, y + 2, 1, INK);
        button(g, Component.literal("✕"), x + RW - 14, y, 14, 13, true, false, mx, my, null, () -> select("", false), Component.translatable("rebuildrome.town.back"));
        CompoundTag d = data.getCompound("store");
        y = lines(g, Component.translatable(d.getBoolean("house") ? "rebuildrome.town.store.about" : "rebuildrome.town.store.small", d.getInt("capacity")), x, y + 15, RW, 0.85f, MUTED, 3) + 3;
        ListTag l = d.getList("goods", Tag.TAG_COMPOUND);
        int by = top + BOTTOM - 35, fits = (by - y - 2) / ch, rows = (l.size() + cols - 1) / cols;
        scroll = Math.clamp(scroll, 0, Math.max(0, rows - fits));
        for (int k = scroll * cols; k < l.size() && k < (scroll + fits) * cols; k++) {
            CompoundTag e = l.getCompound(k);
            int a = x + k % cols * cw, b = y + (k / cols - scroll) * ch, stock = e.getInt("stock"), day = e.getInt("day");
            String id = e.getString("id");
            ItemStack item = items.computeIfAbsent(id, i -> new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(i))));
            var tip = Component.empty().append(item.getHoverName()).append("\n").append(Component.translatable("rebuildrome.town.store.has", stock).withStyle(ChatFormatting.GRAY));
            if (day > 0) tip.append("\n").append(Component.translatable("rebuildrome.town.store.day", day).withStyle(ChatFormatting.GREEN));
            tip.append("\n").append(Component.translatable("rebuildrome.town.store.take", item.getMaxStackSize(), 5 * item.getMaxStackSize()).withStyle(ChatFormatting.DARK_GRAY));
            field(g, a, b, cw - 2, ch - 2, stock > 0, mx, my, null, () -> send("take " + id + " " + (hasShiftDown() ? 5 : 1) * item.getMaxStackSize()), tip);
            icon(g, id, a + (cw - 2) / 2f, b + 8, 0.85f);
            Component n = Component.literal(number(stock));
            text(g, n, a + (cw - 2 - font.width(n) * 0.75f) / 2, b + 16, 0.75f, stock > 0 ? INK : FAINT);
            if (day > 0) text(g, Component.literal("+"), a + cw - 9, b + 2, 0.8f, GREEN);
        }
        if (l.isEmpty()) lines(g, Component.translatable("rebuildrome.town.store.empty"), x, y, RW, 0.9f, MUTED, 3);
        if (rows > fits) {
            int h = fits * ch - 2, bar = Math.max(12, h * fits / rows);
            g.fill(x + RW - 4, y, x + RW, y + h, 0xFFD9C48F);
            g.fill(x + RW - 4, y + (h - bar) * scroll / (rows - fits), x + RW, y + (h - bar) * scroll / (rows - fits) + bar, BORDER);
        }
        int half = (RW - 4) / 2;
        button(g, Component.translatable("rebuildrome.town.unload"), x, by, RW, 16, true, false, mx, my, "unload", null, Component.translatable("rebuildrome.town.unload.hint"));
        button(g, Component.translatable("rebuildrome.town.coins_in"), x, by + 19, half, 16, data.getInt("purse") > data.getInt("coins"), false, mx, my, "coins in", null, Component.translatable("rebuildrome.town.coins_in.hint"));
        button(g, Component.translatable("rebuildrome.town.coins_out"), x + half + 4, by + 19, half, 16, data.getInt("coins") > 0, false, mx, my, "coins out", null, Component.translatable("rebuildrome.town.coins_out.hint"));
    }

    private static String clock(int seconds) { return seconds / 60 + ":" + (seconds % 60 < 10 ? "0" : "") + seconds % 60; }

    private void detail(GuiGraphics g, int mx, int my, CompoundTag d) {
        boolean lot = !selected.startsWith("@");
        String order = lot ? "lot " + selected : "at " + selected.substring(1);
        int x = left + RX, y = top + MY, state = lot ? data.getIntArray("lots")[Integer.parseInt(selected)] : 2, level = d.getInt("level");
        icon(g, d.getString("icon"), x + 10, y + 9, 1.15f);
        fit(g, Component.translatable(d.getString("name")).withStyle(ChatFormatting.BOLD), x + 23, y + 1, RW - 40, 1, INK);
        Component how = d.contains("part") ? Component.translatable(d.getInt("to") > 1 ? "rebuildrome.town.state.raising" : "rebuildrome.town.state.building", d.getInt("to"))
                : d.getBoolean("laid") ? Component.translatable("rebuildrome.town.state.laid")
                : level > 0 ? d.getBoolean("leveled") ? Component.translatable("rebuildrome.town.state.level", level, d.getInt("top")) : Component.translatable("rebuildrome.town.state.stands")
                : Component.translatable(state == 3 ? "rebuildrome.town.state.shut" : d.getInt("opens") > data.getInt("opened") ? "rebuildrome.town.state.later" : "rebuildrome.town.state.open", Component.translatable("rebuildrome.city.tier." + d.getInt("opens")));
        fit(g, how, x + 23, y + 11, RW - 40, 0.9f, MUTED);
        button(g, Component.literal("✕"), x + RW - 14, y, 14, 13, true, false, mx, my, null, () -> select("", false), Component.translatable("rebuildrome.town.back"));
        y += 25;
        String about = d.getString("about");
        if (net.minecraft.client.resources.language.I18n.exists(about)) y = lines(g, Component.translatable(about), x, y, RW, 0.9f, INK, 4) + 3;
        y = effects(g, x, y, level > 0 ? "rebuildrome.town.gives" : null, d.getList("does", Tag.TAG_STRING), INK);
        int half = (RW - 4) / 2, by = top + BOTTOM - 16;
        if (d.contains("part")) {
            box(g, x, y, RW, 30);
            fit(g, Component.translatable(d.getBoolean("waits") ? "rebuildrome.town.waits" : "rebuildrome.town.left", clock(d.getInt("left"))), x + 6, y + 5, RW - 12, 0.95f, INK);
            bar(g, x + 7, y + 18, RW - 14, 6, d.getDouble("part"));
            button(g, Component.translatable("rebuildrome.town.cancel"), x, by, RW, 16, true, false, mx, my, order + " cancel", null, Component.translatable("rebuildrome.town.cancel.hint"));
            return;
        }
        if (d.getBoolean("laid")) return;
        if (d.contains("cost")) {
            y = effects(g, x, y, level > 0 ? "rebuildrome.town.then" : "rebuildrome.town.will", d.getList("will", Tag.TAG_STRING), GREEN) + 2;
            int[] cost = d.getIntArray("cost"), stock = data.getIntArray("stock");
            boolean lack = false;
            int cx = x, rows = 0;
            box(g, x, y, RW, 45);
            for (int k = 0; k < 4; k++) if (cost[k] > 0) {
                boolean ok = stock[k] >= cost[k];
                lack |= !ok;
                int px = x + 5 + rows % 2 * (RW / 2), py = y + 3 + rows / 2 * 13;
                icon(g, STUFF[k], px + 6, py + 6, 0.75f);
                fit(g, Component.translatable("rebuildrome.town.amount", number(cost[k]), Component.translatable("rebuildrome.town.stuff." + KEYS[k])), px + 15, py + 3, RW / 2 - 22, 0.9f, ok ? INK : RED);
                rows++;
            }
            int coins = d.getInt("coins"), py = y + 31;
            icon(g, "rebuildrome:denarius", x + 11, py + 5, 0.75f);
            fit(g, coins == 0 ? Component.translatable("rebuildrome.town.no_coins") : Component.translatable(lack ? "rebuildrome.town.coins_lack" : "rebuildrome.town.coins", coins), x + 20, py + 2, RW - 62, 0.9f, coins <= data.getInt("purse") ? INK : RED);
            Component time = Component.literal(clock(d.getInt("seconds")));
            icon(g, "minecraft:clock", x + RW - 32, py + 5, 0.7f);
            text(g, time, x + RW - 24, py + 2, 0.9f, INK);
            if (in(mx, my, x, y, RW, 45)) hint = Component.translatable(lack ? "rebuildrome.town.price.lack" : "rebuildrome.town.price", data.getInt("purse"));
            boolean later = level == 0 && d.getInt("opens") > data.getInt("opened"), first = d.getBoolean("tierfirst"), can = d.getBoolean("enough") && !later && !first && state != 3 && data.getDouble("works") < 0;
            Component label = level > 0 ? Component.translatable("rebuildrome.town.raise", level + 1) : Component.translatable("rebuildrome.town.build");
            Component why = later ? Component.translatable("rebuildrome.town.why.later", Component.translatable("rebuildrome.city.tier." + d.getInt("opens"))) : first ? Component.translatable("rebuildrome.town.why.tier")
                    : state == 3 ? Component.translatable("rebuildrome.town.why.shut") : data.getDouble("works") >= 0 ? Component.translatable("rebuildrome.town.why.works") : !d.getBoolean("enough") ? Component.translatable("rebuildrome.town.answer.poor") : null;
            big(g, label, x, by - 23, RW, 20, can, mx, my, order + (level > 0 ? " up" : " build"), why);
            if (why != null) fit(g, why, x, by - 34, RW, 0.85f, RED);
        } else if (level > 0) text(g, Component.translatable("rebuildrome.town.finest"), x, y + 2, 0.9f, MUTED);
        if (level == 0 && lot && !selected.equals("0")) {
            button(g, Component.translatable("rebuildrome.city.lot.swap"), x, by, half, 16, true, false, mx, my, order + " swap", null, Component.translatable("rebuildrome.city.lot.swap.hint"));
            button(g, Component.translatable(state == 3 ? "rebuildrome.city.lot.open" : "rebuildrome.city.lot.close"), x + half + 4, by, half, 16, true, false, mx, my, order + (state == 3 ? " open" : " close"), null, Component.translatable("rebuildrome.town.close.hint"));
        } else if (level > 0 && !selected.equals("0") && !d.getString("role").equals("townhall"))
            button(g, Component.translatable(hasShiftDown() ? "rebuildrome.town.down" : "rebuildrome.town.down.first"), x, by, RW, 16, hasShiftDown(), false, mx, my, order + " down", null, Component.translatable("rebuildrome.town.down.hint"));
    }

    private void big(GuiGraphics g, Component label, int x, int y, int w, int h, boolean on, int mx, int my, String command, Component tip) {
        boolean over = field(g, x, y, w, h, on, mx, my, command, null, tip);
        if (on) { g.fill(x, y, x + w, y + h, over ? 0xFF96261D : CRIMSON); g.renderOutline(x, y, w, h, GOLD); g.renderOutline(x + 1, y + 1, w - 2, h - 2, 0x60FFE9A0); }
        text(g, label.copy().withStyle(ChatFormatting.BOLD), x + (w - font.width(label.copy().withStyle(ChatFormatting.BOLD))) / 2f, y + (h - 8) / 2f, 1, on ? 0xF6E3A8 : FAINT);
    }

    private int effects(GuiGraphics g, int x, int y, String title, ListTag l, int colour) {
        if (l.isEmpty()) return y;
        if (title != null) { text(g, Component.translatable(title), x, y, 0.9f, MUTED); y += 10; }
        for (Tag t : l) {
            text(g, Component.literal("•"), x + 1, y, 0.9f, MUTED);
            y = lines(g, json(t.getAsString()), x + 9, y, RW - 9, 0.9f, colour, 2) + 1;
        }
        return y + 2;
    }
}
