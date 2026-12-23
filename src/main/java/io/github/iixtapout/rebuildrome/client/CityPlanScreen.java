package io.github.iixtapout.rebuildrome.client;

import io.github.iixtapout.rebuildrome.city.CityNetwork;
import io.github.iixtapout.rebuildrome.city.plan.Lot;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;

/** The city plan at the groma: a map of the land with streets, lots and wall, and everything one can do with it. */
public final class CityPlanScreen extends Screen {
    private static final int BORDER = 0xFF3B2414, GOLD = 0xFFC9A43A, PARCHMENT = 0xFFEFE2C0, CRIMSON = 0xFF7A1712, INK = 0x3B2414, MUTED = 0x7A6446;
    private static final int SIDE = 138, HEAD = 22;
    /** Colours of the lots by tier. */
    private static final int[] TIER = {0xFFB4452F, 0xFFC87A35, 0xFFC4A03C, 0xFF7D9450, 0xFF4F86A3, 0xFF8A609E};
    private static int size = 1;
    private static boolean outlines = true;

    private CompoundTag data;
    private int left, top, map, selected = -1, refresh;
    private double zoom = 1, midX, midZ;

    private CityPlanScreen(CompoundTag data) {
        super(Component.translatable("rebuildrome.city.title"));
        this.data = data;
    }

    public static void show(CompoundTag data) {
        Minecraft mc = Minecraft.getInstance();
        CityOutlines.update(data);
        if (mc.screen instanceof CityPlanScreen s) {
            boolean other = !s.data.getString("state").equals(data.getString("state")) || s.data.getInt("variant") != data.getInt("variant");
            if (other) { s.selected = -1; s.whole(); }
            s.data = data;
            s.rebuildWidgets();
        } else if (data.getBoolean("open")) mc.setScreen(new CityPlanScreen(data));
    }

    /** Dev/autotest. */
    public static void devSelect(int lot) {
        if (Minecraft.getInstance().screen instanceof CityPlanScreen s) { s.selected = lot; s.rebuildWidgets(); }
    }

    public static boolean outlinesShown() { return outlines; }

    private CitySheet sheet() {
        CitySheet s = CitySheet.current;
        return s != null && s.groma.asLong() == data.getLong("groma") && has() ? s : null;
    }

    private boolean has() { return data.contains("lots"); }

    private String state() { return data.getString("state"); }

    private void whole() { zoom = 1; midX = midZ = 0.5; }

    @Override public boolean isPauseScreen() { return false; }

    @Override
    protected void init() {
        if (midX == 0) whole();
        map = Math.min(height - HEAD - 16, width - SIDE - 24);
        int w = map + SIDE + 12;
        left = (width - w) / 2;
        top = Math.max(2, (height - map - HEAD - 6) / 2);
        int x = left + map + 8, y = top + map + HEAD, bw = SIDE - 2;
        List<Button> buttons = new ArrayList<>();                          // from the bottom up
        buttons.add(button("gui.done", null, bw, b -> onClose()));
        switch (state()) {
            case "none", "proposal" -> {
                boolean plan = has();
                if (plan) buttons.add(button("rebuildrome.city.accept", "rebuildrome.city.accept.hint", bw, b -> send("accept")));
                buttons.add(button(plan ? "rebuildrome.city.again" : "rebuildrome.city.survey", plan ? "rebuildrome.city.again.hint" : "rebuildrome.city.survey.hint", bw,
                        b -> send("propose " + size + " " + (plan && data.getInt("radius") == io.github.iixtapout.rebuildrome.city.CityMenu.SIZES[size] ? data.getInt("variant") + 1 : 0))));
                buttons.add(Button.builder(Component.translatable("rebuildrome.city.size." + size), b -> { size = (size + 1) % 3; rebuildWidgets(); }).size(bw, 18).build());
            }
            case "accepted" -> {
                boolean busy = data.getDouble("works") >= 0;
                if (!data.getBoolean("wall")) {
                    Button b = button("rebuildrome.city.wall", null, bw, k -> send("wall"));
                    b.setTooltip(Tooltip.create(Component.translatable("rebuildrome.city.wall.hint", data.getInt("bricks"), Math.min(data.getInt("bricksThere"), 99999))));
                    b.active = !busy && data.getInt("bricksThere") >= data.getInt("bricks");
                    buttons.add(b);
                }
                Button next = button("rebuildrome.city.next", "rebuildrome.city.next.hint", bw, k -> send("next"));
                next.active = !busy && data.getInt("opened") < data.getInt("allowed");
                if (data.getInt("opened") < 5) buttons.add(next);
                buttons.add(button(data.getBoolean("grow") ? "rebuildrome.city.grow_on" : "rebuildrome.city.grow_off", "rebuildrome.city.grow.hint", bw, k -> send("grow")));
                buttons.add(button(data.getBoolean("auto") ? "rebuildrome.city.auto_on" : "rebuildrome.city.auto_off", "rebuildrome.city.auto.hint", bw, k -> send("auto")));
            }
            default -> { }
        }
        if (has()) buttons.add(Button.builder(Component.translatable(outlines ? "rebuildrome.city.outlines_on" : "rebuildrome.city.outlines_off"), b -> { outlines = !outlines; rebuildWidgets(); }).size(bw, 18).build());
        for (Button b : buttons) {
            b.setPosition(x, y -= 20);
            addRenderableWidget(b);
        }
        if (selected >= 0 && sheet() != null && selected < sheet().plan.lots.size() && !state().equals("survey")) {
            int st = data.getIntArray("lots")[selected], by = top + HEAD + 78;
            if (selected > 0 && st != 1 && st != 2) {
                addRenderableWidget(button("rebuildrome.city.lot.swap", "rebuildrome.city.lot.swap.hint", bw / 2 - 1, b -> send("lot " + selected + " swap"))).setPosition(x, by);
                addRenderableWidget(button(st == 3 ? "rebuildrome.city.lot.open" : "rebuildrome.city.lot.close", null, bw / 2 - 1, b -> send("lot " + selected + (st == 3 ? " open" : " close")))).setPosition(x + bw / 2 + 1, by);
            }
            if (state().equals("accepted") && st == 0) {
                Button b = button("rebuildrome.city.lot.build", null, bw, k -> send("lot " + selected + " build"));
                b.active = sheet().plan.lots.get(selected).opens() <= data.getInt("opened");
                b.setPosition(x, by + 20);
                addRenderableWidget(b);
            }
        }
    }

    private Button button(String key, String hint, int w, Button.OnPress press) {
        Button.Builder b = Button.builder(Component.translatable(key), press).size(w, 18);
        if (hint != null) b.tooltip(Tooltip.create(Component.translatable(hint)));
        return b.build();
    }

    private void send(String command) { PacketDistributor.sendToServer(new CityNetwork.Order(BlockPos.of(data.getLong("groma")), command)); }

    @Override
    public void tick() {
        boolean busy = state().equals("survey") || data.getDouble("works") >= 0 && has();
        if (++refresh % (busy ? 10 : 60) == 0) send("refresh");
    }

    // ------------------------------------------------------------------ map

    /** Pixels per column. */
    private double scale() { return map / (double) sheet().plan.w * zoom; }

    private double sx(double column) { return left + 2 + map / 2.0 + (column - midX * sheet().plan.w) * scale(); }

    private double sz(double row) { return top + HEAD + map / 2.0 + (row - midZ * sheet().plan.d) * scale(); }

    private boolean onMap(double mx, double my) { return mx >= left + 2 && mx < left + 2 + map && my >= top + HEAD && my < top + HEAD + map; }

    private int lotAt(double mx, double my) {
        if (sheet() == null || !onMap(mx, my)) return -1;
        for (int i = 0; i < sheet().plan.lots.size(); i++) {
            var r = sheet().plan.lots.get(i).rect();
            if (mx >= sx(r.minX()) && mx < sx(r.maxX() + 1) && my >= sz(r.minZ()) && my < sz(r.maxZ() + 1)) return i;
        }
        return -1;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button == 0 && onMap(mx, my) && sheet() != null) {
            selected = lotAt(mx, my);
            rebuildWidgets();
            return true;
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (sheet() != null && onMap(mx, my)) {
            midX = Math.clamp(midX - dx / (map * zoom), 0, 1);
            midZ = Math.clamp(midZ - dy / (map * zoom), 0, 1);
            return true;
        }
        return super.mouseDragged(mx, my, button, dx, dy);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double h, double v) {
        if (sheet() == null || !onMap(mx, my)) return super.mouseScrolled(mx, my, h, v);
        double was = zoom, px = (mx - left - 2 - map / 2.0) / map, pz = (my - top - HEAD - map / 2.0) / map;
        zoom = Math.clamp(zoom * (v > 0 ? 1.25 : 0.8), 1, 6);
        midX = Math.clamp(midX + px / was - px / zoom, 0, 1);            // the spot under the pointer stays where it is
        midZ = Math.clamp(midZ + pz / was - pz / zoom, 0, 1);
        if (zoom == 1) whole();
        return true;
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partial) {
        super.renderBackground(g, mouseX, mouseY, partial);
        int w = map + SIDE + 12, h = map + HEAD + 2;
        g.fill(left - 2, top - 2, left + w + 2, top + h + 2, BORDER);
        g.fill(left - 1, top - 1, left + w + 1, top + h + 1, GOLD);
        g.fill(left, top, left + w, top + h, PARCHMENT);
        g.fill(left, top, left + w, top + HEAD - 2, CRIMSON);
        g.fill(left + 1, top + HEAD - 1, left + 3 + map, top + HEAD + map + 1, BORDER);
        if (sheet() == null) g.fill(left + 2, top + HEAD, left + 2 + map, top + HEAD + map, 0xFFDFCFA4);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        super.render(g, mouseX, mouseY, partial);
        g.drawCenteredString(font, title.copy().withStyle(ChatFormatting.BOLD), left + (map + SIDE + 12) / 2, top + 6, 0xE8C766);
        CitySheet s = sheet();
        int x = left + map + 8, y = top + HEAD + 4;
        if (s == null) {
            boolean survey = state().equals("survey");
            Component t = Component.translatable(survey ? data.getDouble("progress") < 1 ? "rebuildrome.city.surveying" : "rebuildrome.city.drawing" : "rebuildrome.city.intro");
            text(g, t, left + 2 + map / 2 - 90, top + HEAD + map / 2 - 20, 180);
            if (survey) bar(g, left + 2 + map / 2 - 90, top + HEAD + map / 2 + 14, 180, data.getDouble("progress"));
            return;
        }
        g.enableScissor(left + 2, top + HEAD, left + 2 + map, top + HEAD + map);
        g.pose().pushPose();
        g.pose().translate(sx(0), sz(0), 0);
        g.pose().scale((float) scale(), (float) scale(), 1);
        g.blit(CitySheet.MAP, 0, 0, 0, 0, s.plan.w, s.plan.d, s.plan.w, s.plan.d);
        g.pose().popPose();
        int hover = lotAt(mouseX, mouseY);
        int[] lots = data.getIntArray("lots");
        for (int i = 0; i < s.plan.lots.size() && i < lots.length; i++) {
            Lot l = s.plan.lots.get(i);
            int a = (int) Math.round(sx(l.rect().minX())), b = (int) Math.round(sz(l.rect().minZ())), c = (int) Math.round(sx(l.rect().maxX() + 1)), d = (int) Math.round(sz(l.rect().maxZ() + 1));
            int colour = TIER[Math.clamp(l.tier(), 0, 5)], st = lots[i];
            if (st == 3) colour = 0xFF9B9384;
            g.fill(a, b, c, d, st == 2 ? colour : colour & 0xFFFFFF | (st == 1 ? 0xD0000000 : 0x80000000));
            g.renderOutline(a, b, c - a, d - b, i == selected ? 0xFFFFFFFF : i == hover ? 0xFFFFE9A0 : BORDER);
            int px = (int) Math.round(sx(l.doorX() + 0.5)), pz = (int) Math.round(sz(l.doorZ() + 0.5));
            g.fill(px - 1, pz - 1, px + 1, pz + 1, 0xFFFFFFFF);
        }
        // where the player stands
        var me = Minecraft.getInstance().player;
        if (me != null) {
            int px = (int) Math.round(sx(me.getX() - s.x0)), pz = (int) Math.round(sz(me.getZ() - s.z0));
            g.fill(px - 2, pz - 2, px + 2, pz + 2, 0xFF000000);
            g.fill(px - 1, pz - 1, px + 1, pz + 1, 0xFF6FE06F);
        }
        g.disableScissor();

        if (selected >= 0 && selected < s.plan.lots.size()) {
            Lot l = s.plan.lots.get(selected);
            y += text(g, name(selected).copy().withStyle(ChatFormatting.BOLD), x, y, SIDE - 4);
            y += text(g, Component.translatable("rebuildrome.city.lot.size", l.rect().sizeX(), l.rect().sizeZ()), x, y, SIDE - 4);
            y += text(g, Component.translatable("rebuildrome.city.lot.tier", Component.translatable("rebuildrome.city.tier." + Math.clamp(l.tier(), 0, 5))), x, y, SIDE - 4);
            int[] levels = data.getIntArray("levels");
            int lv = selected < levels.length ? levels[selected] : 0, rising = io.github.iixtapout.rebuildrome.city.CityMenu.RISING;
            text(g, lv > rising ? Component.translatable("rebuildrome.city.lot.rising", lv - rising, lv - rising + 1) : lv > 0 ? Component.translatable("rebuildrome.city.lot.level", lv)
                    : Component.translatable("rebuildrome.city.lot.state." + lots[selected]), x, y, SIDE - 4);
        } else {
            int built = 0;
            for (int v : lots) if (v == 2) built++;
            y += text(g, Component.translatable("rebuildrome.city.lots", s.plan.lots.size(), built), x, y, SIDE - 4);
            y += text(g, Component.translatable("rebuildrome.city.gates", s.plan.wall.gates().size(), s.plan.wall.towers().size()), x, y, SIDE - 4) + 3;
            for (int t = 0; t < 6; t++) {
                g.fill(x, y + 1, x + 7, y + 8, TIER[t]);
                g.drawString(font, Component.translatable("rebuildrome.city.tier." + t), x + 11, y, t <= data.getInt("opened") ? INK : MUTED, false);
                y += 10;
            }
        }
        double works = data.getDouble("works");
        if (state().equals("accepted") && works >= 0) {
            g.fill(left + 2, top + HEAD + map - 14, left + 2 + map, top + HEAD + map, 0xC0EFE2C0);
            g.drawString(font, Component.translatable("rebuildrome.city.building"), left + 7, top + HEAD + map - 11, INK, false);
            bar(g, left + map - 104, top + HEAD + map - 11, 100, works);
        }
        if (state().equals("survey")) {
            g.fill(left + 2, top + HEAD + map - 14, left + 2 + map, top + HEAD + map, 0xC0EFE2C0);
            g.drawString(font, Component.translatable("rebuildrome.city.surveying"), left + 7, top + HEAD + map - 11, INK, false);
        }
        if (hover >= 0 && hover != selected) g.renderTooltip(font, name(hover), mouseX, mouseY);
    }

    private Component name(int lot) {
        var names = data.getList("names", Tag.TAG_STRING);
        return lot < names.size() ? Component.translatable(names.getString(lot)) : Component.empty();
    }

    private void bar(GuiGraphics g, int x, int y, int w, double part) {
        g.fill(x - 1, y - 1, x + w + 1, y + 7, BORDER);
        g.fill(x, y, x + w, y + 6, 0xFFD9C48F);
        g.fill(x, y, x + (int) (w * Math.clamp(part, 0, 1)), y + 6, CRIMSON);
    }

    /** Wrapped text; returns its height. */
    private int text(GuiGraphics g, Component t, int x, int y, int w) {
        int h = 0;
        for (FormattedCharSequence l : font.split(t, w)) { g.drawString(font, l, x, y + h, INK, false); h += 10; }
        return h + 1;
    }
}
