package io.github.iixtapout.rebuildrome.client;

import io.github.iixtapout.rebuildrome.skill.SkillNetwork;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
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
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** The skill tree: three pages (skills, ways of life, deeds), one banner per branch on a wide parchment that can be dragged. */
public final class SkillScreen extends Screen {
    private static final int BRANCH = 86, GAP = 6, NODE = 24, ROW = 38, COLUMN = 27, BANNER = 20, HEADER = 58, FOOTER = 22, TAB = 74;
    private static final int BORDER = 0xFF3B2414, GOLD = 0xFFC9A43A, PARCHMENT = 0xFFEFE2C0, DARK = 0xFFE2D1A6, CRIMSON = 0xFF7A1712, INK = 0x3B2414, MUTED = 0x7A6446;

    /** A skill as drawn: position on the parchment (before dragging). */
    private record Node(CompoundTag s, int color, int x, int y) {
        String id() { return s.getString("id"); }
        int rank() { return s.getInt("rank"); }
        int ranks() { return s.getInt("ranks"); }
        String answer() { return s.getString("answer"); }
    }

    private CompoundTag data;
    private final List<Node> nodes = new ArrayList<>();
    private final Map<String, Node> byId = new HashMap<>();
    private final Map<String, ItemStack> icons = new HashMap<>();
    private int left, top, w, h, treeW, treeH;
    private static double panX, panY;
    private static final String[] PAGES = {"tree", "ways", "deeds"};
    private static int page;
    private double dragged;
    /** Pictures for the documentation: this skill counts as pointed at. */
    public static String devHover = "";

    private SkillScreen(CompoundTag data) {
        super(Component.translatable("rebuildrome.skill.menu"));
        this.data = data;
    }

    /** Opens the tree, or refreshes it in place. */
    public static void show(CompoundTag data) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof SkillScreen open) {
            open.data = data;
            open.rebuildWidgets();
        } else mc.setScreen(new SkillScreen(data));
    }

    /** The branches of the open page. */
    private ListTag branches() {
        ListTag all = data.getList("branches", Tag.TAG_COMPOUND), out = new ListTag();
        for (Tag t : all) if (((CompoundTag) t).getString("page").equals(PAGES[page])) out.add(t);
        return out;
    }

    /** Pictures for the documentation: opens a page. */
    public static void devPage(int p) {
        page = Math.floorMod(p, PAGES.length);
        panX = panY = 0;
        if (Minecraft.getInstance().screen instanceof SkillScreen open) open.rebuildWidgets();
    }

    @Override
    protected void init() {
        nodes.clear();
        byId.clear();
        int n = branches().size(), rows = 1;
        for (int b = 0; b < n; b++) {
            CompoundTag branch = branches().getCompound(b);
            for (Tag t : branch.getList("skills", Tag.TAG_COMPOUND)) {
                CompoundTag s = (CompoundTag) t;
                rows = Math.max(rows, s.getInt("row") + 1);
                Node node = new Node(s, branch.getInt("color") | 0xFF000000, b * (BRANCH + GAP) + (BRANCH - 3 * COLUMN) / 2 + s.getInt("column") * COLUMN + (COLUMN - NODE) / 2,
                        BANNER + 8 + s.getInt("row") * ROW);
                nodes.add(node);
                byId.put(node.id(), node);
            }
        }
        treeW = n * (BRANCH + GAP) - GAP;
        treeH = BANNER + 8 + rows * ROW;
        w = Math.min(width - 16, Math.max(6 * (BRANCH + GAP) + 10, treeW + 16));
        h = Math.min(height - 16, HEADER + BANNER + 8 + 5 * ROW + 8 + FOOTER);          // the same size on every page
        left = (width - w) / 2;
        top = (height - h) / 2;
        clampPan();
        Component again = Component.translatable("rebuildrome.skill.reset", data.getInt("reset"));
        int rw = font.width(again) + 14;
        Button reset = RomanButton.builder(again, b -> PacketDistributor.sendToServer(new SkillNetwork.Request("reset")))
                .bounds(left + w - rw - 6, top + h - FOOTER + 3, rw, 16).build();
        reset.active = data.getBoolean("mayReset");
        reset.setTooltip(Tooltip.create(Component.translatable("rebuildrome.skill.reset.hint", data.getInt("reset"))));
        addRenderableWidget(reset);
        Component settings = Component.translatable("rebuildrome.settings.button");
        int sw = font.width(settings) + 14;
        addRenderableWidget(RomanButton.builder(settings, b -> minecraft.setScreen(new SettingsScreen(this))).bounds(left + w - rw - sw - 10, top + h - FOOTER + 3, sw, 16).build());
    }

    // ------------------------------------------------------------------ the parchment

    private int viewX() { return left + 8; }
    private int viewY() { return top + HEADER; }
    private int viewW() { return w - 16; }
    private int viewH() { return h - HEADER - FOOTER; }

    private void clampPan() {
        if (treeW < viewW()) panX = (viewW() - treeW) / 2.0;                              // few banners stand in the middle
        else panX = Math.max(viewW() - treeW, Math.min(0, panX));
        panY = Math.max(Math.min(0, viewH() - treeH), Math.min(0, panY));
    }

    private Node at(double mx, double my) {
        if (mx < viewX() || my < viewY() || mx >= viewX() + viewW() || my >= viewY() + viewH()) return null;
        double x = mx - viewX() - panX, y = my - viewY() - panY;
        for (Node n : nodes) if (x >= n.x && x < n.x + NODE && y >= n.y && y < n.y + NODE) return n;
        return null;
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (super.mouseDragged(mx, my, button, dx, dy)) return true;
        panX += dx;
        panY += dy;
        dragged += Math.abs(dx) + Math.abs(dy);
        clampPan();
        return true;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        if (treeH > viewH() && !hasShiftDown()) panY += sy * 16;
        else panX += (sy + sx) * 24;
        clampPan();
        return true;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        dragged = 0;
        if (my >= top + 19 && my < top + 34 && mx >= left + 8 + 3 * TAB && mx < left + 6 + 4 * TAB) {
            PacketDistributor.sendToServer(new io.github.iixtapout.rebuildrome.retinue.RetinueNetwork.Order("menu"));
            Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 1f));
            return true;
        }
        for (int i = 0; i < PAGES.length; i++)
            if (my >= top + 19 && my < top + 34 && mx >= left + 8 + i * TAB && mx < left + 8 + i * TAB + TAB - 2 && page != i) {
                Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 1f));
                devPage(i);
                return true;
            }
        return super.mouseClicked(mx, my, button) || at(mx, my) != null;
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        Node n = at(mx, my);
        if (n != null && dragged < 4 && button == 1 && n.s.getInt("cooldown") > 0 && n.rank() > 0) {
            PacketDistributor.sendToServer(new SkillNetwork.Request("slot " + n.id()));
            Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1f));
            return true;
        }
        if (n != null && dragged < 4 && button == 0) {
            if (n.answer().equals("OK")) PacketDistributor.sendToServer(new SkillNetwork.Request("learn " + n.id()));
            else Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.VILLAGER_NO, 1f, 0.5f));
            return true;
        }
        return super.mouseReleased(mx, my, button);
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (io.github.iixtapout.rebuildrome.client.tactics.TacticsClient.SKILLS.matches(key, scan)) { onClose(); return true; }
        return super.keyPressed(key, scan, mods);
    }

    // ------------------------------------------------------------------ drawing

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float partial) {
        renderTransparentBackground(g);
        g.fill(left - 4, top - 4, left + w + 4, top + h + 4, BORDER);
        g.fill(left - 2, top - 2, left + w + 2, top + h + 2, GOLD);
        g.fill(left, top, left + w, top + h, PARCHMENT);
        g.fill(left, top, left + w, top + 19, CRIMSON);
        g.fill(left, top + 18, left + w, top + 19, GOLD);
        for (int i = 0; i <= PAGES.length; i++) {                                          // tabs; the last one leads to the retinue
            int x = left + 8 + i * TAB;
            boolean on = i == page;
            g.fill(x, top + 19, x + TAB - 2, top + 34, on ? GOLD : BORDER);
            g.fill(x + 1, top + 19, x + TAB - 3, top + 33, on ? CRIMSON : 0xFFCDB887);
            Component name = Component.translatable("rebuildrome.skill.page." + (i < PAGES.length ? PAGES[i] : "retinue"));
            g.drawString(font, name, x + (TAB - 2 - font.width(name)) / 2, top + 22, on ? 0xFFF6E3A8 : 0xFF000000 | INK, false);
        }
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        super.render(g, mx, my, partial);
        header(g);
        g.enableScissor(viewX(), viewY(), viewX() + viewW(), viewY() + viewH());
        g.pose().pushPose();
        g.pose().translate(viewX() + (int) panX, viewY() + (int) panY, 0);
        for (int b = 0; b < branches().size(); b++) banner(g, branches().getCompound(b), b * (BRANCH + GAP));
        for (Node n : nodes) lines(g, n);
        Node hover = devHover.isEmpty() ? at(mx, my) : byId.get(devHover);
        for (Node n : nodes) node(g, n, n == hover);
        g.pose().popPose();
        g.disableScissor();
        if (treeW > viewW()) {                                         // there is more to the side
            if (panX < 0) g.drawString(font, "«", viewX() - 6, viewY() + viewH() / 2, INK, false);
            if (panX > viewW() - treeW) g.drawString(font, "»", viewX() + viewW() + 1, viewY() + viewH() / 2, INK, false);
        }
        g.drawString(font, Component.translatable("rebuildrome.skill.hint"), left + 8, top + h - FOOTER + 8, MUTED, false);
        if (hover != null) {
            boolean dev = !devHover.isEmpty();
            g.renderComponentTooltip(font, tooltip(hover), dev ? viewX() + (int) panX + hover.x + 12 : mx, dev ? viewY() + (int) panY + hover.y + 12 : my);
        }
    }

    private void header(GuiGraphics g) {
        Component rank = Component.translatable("rebuildrome.skill.title." + data.getString("title"));
        g.drawString(font, title.copy().withStyle(ChatFormatting.BOLD), left + 8, top + 6, 0xFFE8C766, true);
        g.drawString(font, rank, left + (w - font.width(rank)) / 2, top + 6, 0xFFF3E6C4, false);
        int free = data.getInt("free");
        Component points = Component.translatable("rebuildrome.skill.free", free);
        g.drawString(font, points, left + w - 8 - font.width(points), top + 6, free > 0 ? 0xFFFFE27A : 0xFFCBB48A, false);
        // glory towards the next point
        int bx = left + 8, bw = w - 16, by = top + 40, next = data.getInt("next"), cost = Math.max(1, data.getInt("cost"));
        g.fill(bx - 1, by - 1, bx + bw + 1, by + 9, BORDER);
        g.fill(bx, by, bx + bw, by + 8, 0xFFBFAF8A);
        int len = (int) (bw * Math.min(1, next / (double) cost));
        g.fill(bx, by, bx + len, by + 8, 0xFF9A6A12);
        g.fill(bx, by, bx + len, by + 3, GOLD);
        Component glory = Component.translatable("rebuildrome.skill.glory", next, cost);
        g.drawString(font, glory, left + (w - font.width(glory)) / 2, by, 0xFFFFFFFF, true);
    }

    private void banner(GuiGraphics g, CompoundTag b, int x) {
        int c = b.getInt("color") | 0xFF000000;
        g.fill(x, 0, x + BRANCH, treeH, DARK);
        g.fill(x, 0, x + BRANCH, BANNER, c);
        g.fill(x, BANNER - 2, x + BRANCH, BANNER - 1, GOLD);
        for (int i = 0; i < 4; i++) g.fill(x + 4 + i, BANNER + i, x + BRANCH - 4 - i, BANNER + 1 + i, c);   // tip of the pennant
        Component name = Component.translatable("rebuildrome.skill.branch." + b.getString("id"));
        int tw = font.width(name) + 18, tx = x + (BRANCH - tw) / 2;
        g.renderItem(icon(b.getString("icon")), tx, 1);
        g.drawString(font, name, tx + 18, 6, 0xFFF6E3A8, true);
    }

    /** Lines from the skills it needs; golden once they are learnt. */
    private void lines(GuiGraphics g, Node n) {
        for (Tag t : n.s.getList("requires", Tag.TAG_STRING)) {
            Node from = byId.get(t.getAsString());
            if (from == null) continue;
            int c = from.rank() > 0 ? GOLD : 0xFFA89468;
            int x0 = from.x + NODE / 2, y0 = from.y + NODE, x1 = n.x + NODE / 2, y1 = n.y, ym = y1 - 5;
            g.fill(x0 - 1, y0, x0 + 1, ym + 1, c);
            g.fill(Math.min(x0, x1) - 1, ym - 1, Math.max(x0, x1) + 1, ym + 1, c);
            g.fill(x1 - 1, ym, x1 + 1, y1, c);
        }
    }

    private void node(GuiGraphics g, Node n, boolean hover) {
        boolean locked = java.util.Set.of("LOCKED", "GATE", "POINTS", "WAY").contains(n.answer()) && n.rank() == 0, maxed = maxed(n), ready = n.answer().equals("OK");
        if (ready) {
            int glow = (int) (90 + 80 * Math.sin(Util.getMillis() / 260.0));
            g.fill(n.x - 3, n.y - 3, n.x + NODE + 3, n.y + NODE + 3, glow << 24 | 0xFFC83A);
        }
        g.fill(n.x - 1, n.y - 1, n.x + NODE + 1, n.y + NODE + 1, hover ? 0xFFFFFFFF : maxed || n.rank() > 0 ? GOLD : BORDER);
        g.fill(n.x, n.y, n.x + NODE, n.y + NODE, n.rank() > 0 ? n.color : locked ? 0xFF8A7A5C : 0xFFF6EBCB);
        g.fill(n.x + 2, n.y + 2, n.x + NODE - 2, n.y + NODE - 2, maxed ? 0xFFF3D98A : n.rank() > 0 ? 0xFFF6E3A8 : locked ? 0xFF9C8C6C : PARCHMENT);
        g.renderItem(icon(n.s.getString("icon")), n.x + 4, n.y + 4);
        if (locked) {
            g.pose().pushPose();
            g.pose().translate(0, 0, 200);
            g.fill(n.x + 1, n.y + 1, n.x + NODE - 1, n.y + NODE - 1, 0x908A7A5C);
            g.pose().popPose();
        }
        int slot = n.s.getInt("slot"), cd = n.s.getInt("cooldown");
        if (cd > 0) {                                                                       // active: marked corner with its key
            g.pose().pushPose();
            g.pose().translate(0, 0, 210);
            g.fill(n.x + NODE - 9, n.y - 3, n.x + NODE + 3, n.y + 7, CRIMSON);
            String k = n.rank() > 0 && slot >= 0 ? key(slot) : "✦";
            g.drawString(font, k, n.x + NODE - 3 - font.width(k) / 2, n.y - 2, 0xFFFFE27A, false);
            g.pose().popPose();
        }
        int py = n.y + NODE + 2;
        if (!n.s.getString("deed").isEmpty()) {                                              // a deed grows: bar towards the next rank, rank beside the icon
            int done = n.s.getInt("done"), before = n.s.getInt("before"), goal = Math.max(before + 1, n.s.getInt("goal"));
            float part = maxed(n) ? 1 : Math.min(1, (done - before) / (float) (goal - before));
            g.fill(n.x - 1, py - 1, n.x + NODE + 1, py + 4, BORDER);
            g.fill(n.x, py, n.x + NODE, py + 3, 0xFFBFAF8A);
            g.fill(n.x, py, n.x + (int) (NODE * part), py + 3, 0xFFFFD24A);
            String r = Integer.toString(n.rank());
            g.pose().pushPose();
            g.pose().translate(0, 0, 210);
            g.drawString(font, r, n.x + NODE - 1 - font.width(r), n.y + NODE - 9, 0xFFFFFFFF, true);
            g.pose().popPose();
            return;
        }
        int pw = n.ranks() * 5 - 1, px = n.x + (NODE - pw) / 2;
        for (int i = 0; i < n.ranks(); i++) {
            g.fill(px + i * 5 - 1, py - 1, px + i * 5 + 4, py + 4, BORDER);
            g.fill(px + i * 5, py, px + i * 5 + 3, py + 3, i < n.rank() ? 0xFFFFD24A : 0xFFBFAF8A);
        }
    }

    private static boolean maxed(Node n) { return n.rank() >= n.ranks(); }

    private static String key(int slot) {
        String k = io.github.iixtapout.rebuildrome.client.tactics.TacticsClient.ACTIVE[slot].getTranslatedKeyMessage().getString();
        return k.length() > 3 ? k.substring(0, 3) : k;
    }

    private ItemStack icon(String id) {
        return icons.computeIfAbsent(id, k -> BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(k)).map(ItemStack::new)
                .orElseGet(() -> new ItemStack(net.minecraft.world.item.Items.BOOK)));
    }

    private static String amount(Node n, int rank) {
        double v = Math.abs(n.s.getDouble("amount") * rank);
        String text = switch (n.s.getString("unit")) {
            case "percent" -> Math.round(v * 100) + " %";
            case "points" -> Math.round(v) + " %";
            case "hearts" -> number(v / 2) + " ❤";
            case "seconds" -> v >= 120 ? number(v / 60) + " min" : number(v) + " s";
            default -> number(v);
        };
        return text;
    }

    private static String number(double v) {
        return v == Math.rint(v) ? Long.toString(Math.round(v)) : String.format(java.util.Locale.ROOT, "%.2f", v).replaceAll("0$", "");
    }

    private List<Component> tooltip(Node n) {
        List<Component> out = new ArrayList<>();
        String latin = Character.toUpperCase(n.id().charAt(0)) + n.id().substring(1).replace('_', ' ');
        out.add(Component.translatable("rebuildrome.skill." + n.id()).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)
                .append(Component.literal("  " + n.rank() + "/" + n.ranks()).withStyle(s -> s.withBold(false).withColor(ChatFormatting.GRAY))));
        out.add(Component.literal(latin).withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
        int shown = Math.max(1, n.rank());
        String text = Component.translatable("rebuildrome.skill." + n.id() + ".desc", amount(n, shown)).getString();
        font.getSplitter().splitLines(text, 190, net.minecraft.network.chat.Style.EMPTY).forEach(l -> out.add(Component.literal(l.getString()).withStyle(ChatFormatting.WHITE)));
        int cd = n.s.getInt("cooldown"), slot = n.s.getInt("slot");
        if (cd > 0) {
            out.add(Component.translatable("rebuildrome.skill.active", cd).withStyle(ChatFormatting.LIGHT_PURPLE));
            if (n.rank() > 0) out.add((slot >= 0 ? Component.translatable("rebuildrome.skill.slot", key(slot)) : Component.translatable("rebuildrome.skill.slot.none")).withStyle(ChatFormatting.GRAY));
        }
        if (n.rank() > 0 && n.rank() < n.ranks()) out.add(Component.translatable("rebuildrome.skill.next", amount(n, n.rank() + 1)).withStyle(ChatFormatting.AQUA));
        MutableComponent state = switch (n.answer()) {
            case "OK" -> Component.translatable("rebuildrome.skill.learn").withStyle(ChatFormatting.GREEN);
            case "MAXED" -> Component.translatable("rebuildrome.skill.maxed").withStyle(ChatFormatting.GOLD);
            case "LOCKED" -> Component.translatable("rebuildrome.skill.locked", needs(n)).withStyle(ChatFormatting.RED);
            case "GATE" -> Component.translatable("rebuildrome.skill.gate", n.s.getInt("gate")).withStyle(ChatFormatting.RED);
            case "POINTS" -> Component.translatable("rebuildrome.skill.points_needed", branchPoints(n)).withStyle(ChatFormatting.RED);
            case "WAY" -> Component.translatable("rebuildrome.skill.way_taken").withStyle(ChatFormatting.RED);
            case "EARNED" -> maxed(n) ? Component.translatable("rebuildrome.skill.maxed").withStyle(ChatFormatting.GOLD)
                    : Component.translatable("rebuildrome.deed." + n.s.getString("deed"), n.s.getInt("done"), n.s.getInt("goal")).withStyle(ChatFormatting.GREEN);
            default -> Component.translatable("rebuildrome.skill.no_points").withStyle(ChatFormatting.GRAY);
        };
        font.getSplitter().splitLines(state, 210, net.minecraft.network.chat.Style.EMPTY).forEach(l -> out.add(Component.literal(l.getString()).withStyle(state.getStyle())));
        if (n.answer().equals("EARNED")) out.add(Component.translatable("rebuildrome.skill.by_deed").withStyle(ChatFormatting.DARK_GRAY));
        return out;
    }

    private int branchPoints(Node n) {
        for (Tag b : branches()) for (Tag t : ((CompoundTag) b).getList("skills", Tag.TAG_COMPOUND)) if (t == n.s) return ((CompoundTag) b).getInt("points");
        return 0;
    }

    private String needs(Node n) {
        List<String> names = new ArrayList<>();
        for (Tag t : n.s.getList("requires", Tag.TAG_STRING)) {
            Node r = byId.get(t.getAsString());
            if (r == null || r.rank() < 1) names.add(Component.translatable("rebuildrome.skill." + t.getAsString()).getString());
        }
        return String.join(", ", names);
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
