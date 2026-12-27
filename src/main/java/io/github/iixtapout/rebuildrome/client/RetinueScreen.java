package io.github.iixtapout.rebuildrome.client;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.retinue.RetinueNetwork;
import io.github.iixtapout.rebuildrome.skill.SkillNetwork;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** The retinue: one card each for the two bodyguards and for the own mount (horse or elephant), with picture, rank, traits and orders. */
public final class RetinueScreen extends Screen {
    private static final int BORDER = 0xFF3B2414, GOLD = 0xFFC9A43A, PARCHMENT = 0xFFEFE2C0, DARK = 0xFFE2D1A6, CRIMSON = 0xFF7A1712, INK = 0x3B2414, MUTED = 0x7A6446;
    private static final int HEADER = 38, GAP = 6, NODE = 22, CARD_H = 224, TAB = 74;
    private static final List<String> COLORS = List.of("purple", "red", "blue", "cyan", "green", "orange", "white", "black");
    private static final int[] CLOTH = {0x5B1F6B, 0x9E1B1B, 0x1F3F8F, 0x16606A, 0x2E6B1F, 0xB8601A, 0xE8E2D0, 0x2B2B2B};
    /** Width of the small buttons for horse and elephant in the head of the card. */
    private static final int SWITCH = 20;
    private static final String[] TABS = {"tree", "ways", "deeds", "retinue"};

    private record Node(CompoundTag trait, String who, boolean owned, int x, int y) {}

    private CompoundTag data;
    private int left, top, w, card;
    private long received;
    private final List<Node> nodes = new ArrayList<>();
    private final Map<String, LivingEntity> bodies = new HashMap<>();
    /** Pictures for the documentation: this trait counts as pointed at ("guard/trait"). */
    public static String devHover = "";

    private RetinueScreen(CompoundTag data) {
        super(Component.translatable("rebuildrome.retinue.title"));
        take(data);
    }

    public static void show(CompoundTag data) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof RetinueScreen open) {
            open.take(data);
            open.rebuildWidgets();
        } else mc.setScreen(new RetinueScreen(data));
    }

    private void take(CompoundTag d) {
        data = d;
        received = net.minecraft.Util.getMillis();
        bodies.clear();
        for (Tag t : everything()) {
            CompoundTag p = (CompoundTag) t, body = p.getCompound("body");
            if (body.isEmpty() || Minecraft.getInstance().level == null) continue;
            try {
                var e = EntityType.create(body, Minecraft.getInstance().level).orElse(null);
                if (!(e instanceof LivingEntity l)) continue;
                l.setPose(Pose.STANDING);
                l.setCustomNameVisible(false);
                l.setCustomName(null);
                bodies.put(p.getString("id"), l);
            } catch (RuntimeException ex) {
                RebuildRome.LOGGER.warn("No picture of {}: {}", p.getString("id"), ex.toString());
            }
        }
    }

    /** Which mount the last card shows. */
    private static int mount;

    private ListTag everything() { return data.getList("places", Tag.TAG_COMPOUND); }

    private List<CompoundTag> mounts() { return everything().stream().map(t -> (CompoundTag) t).filter(t -> t.getBoolean("horse")).toList(); }

    /** The cards: guards, and the chosen one of the mounts. */
    private ListTag places() {
        ListTag l = new ListTag();
        for (Tag t : everything()) if (!((CompoundTag) t).getBoolean("horse")) l.add(t);
        var m = mounts();
        if (!m.isEmpty()) l.add(m.get(Math.floorMod(mount, m.size())));
        return l;
    }

    /** For pictures of the menu: 0 horse, 1 elephant. */
    public static void devMount(int m) { mount = m; }

    private static void send(String order) { PacketDistributor.sendToServer(new RetinueNetwork.Order(order)); }

    private int cardX(int i) { return left + 8 + i * (card + GAP); }

    @Override
    protected void init() {
        nodes.clear();
        int n = Math.max(1, places().size());
        w = Math.min(width - 16, 3 * 196 + 28);
        card = (w - 16 - (n - 1) * GAP) / n;
        left = (width - w) / 2;
        top = Math.max(4, (height - HEADER - CARD_H - 8) / 2);
        for (int i = 0; i < places().size(); i++) {
            CompoundTag p = places().getCompound(i);
            String id = p.getString("id");
            int x = cardX(i), y = top + HEADER, bottom = y + CARD_H - 20;
            boolean owned = p.getBoolean("owned"), horse = p.getBoolean("horse");
            if (horse) {
                Button stable = RomanButton.builder(Component.translatable("rebuildrome.stable.open"), b -> send("stable")).bounds(x + 4, owned ? y + 54 : bottom, owned ? 38 : card - 8, owned ? 14 : 17).build();
                stable.setTooltip(Tooltip.create(Component.translatable("rebuildrome.stable.open.hint")));
                addRenderableWidget(stable);
            }
            // traits: two rows
            ListTag traits = p.getList("traits", Tag.TAG_COMPOUND);
            int per = (traits.size() + 1) / 2;
            for (int k = 0; k < traits.size(); k++) {
                int row = k / per, inRow = row == 0 ? per : traits.size() - per, step = Math.min(36, (card - 8) / per);
                nodes.add(new Node(traits.getCompound(k), id, owned, x + (card - inRow * step) / 2 + (k % per) * step + (step - NODE) / 2, y + 136 + row * 33));
            }
            if (!owned) {
                if (horse) continue;
                String status = p.getString("status");
                boolean rome = status.equals("ROME");
                Button hire = RomanButton.builder(Component.translatable(rome ? "rebuildrome.oath.find" : "rebuildrome.retinue.hire"), b -> send("hire " + id)).bounds(x + 4, bottom, card - 8, 17).build();
                hire.active = rome || status.equals("OK");
                if (rome) hire.setTooltip(Tooltip.create(Component.translatable("rebuildrome.oath.find.hint")));
                if (!hire.active) hire.setTooltip(Tooltip.create(Component.translatable("rebuildrome.retinue.status." + status.toLowerCase(java.util.Locale.ROOT), Component.translatable(p.getString("needTier")))));
                addRenderableWidget(hire);
                continue;
            }
            EditBox name = new EditBox(font, x + 24, y + 4, card - (horse ? 24 + 2 * SWITCH : 30), 12, Component.empty()) {
                @Override public boolean keyPressed(int key, int scan, int mods) {
                    if (key == org.lwjgl.glfw.GLFW.GLFW_KEY_ENTER || key == org.lwjgl.glfw.GLFW.GLFW_KEY_KP_ENTER) { setFocused(false); return true; }
                    return super.keyPressed(key, scan, mods);
                }
                @Override public void setFocused(boolean on) {
                    boolean was = isFocused();
                    super.setFocused(on);
                    if (was && !on && !getValue().trim().isEmpty() && !getValue().equals(p.getString("name"))) send("name " + id + " " + getValue().trim());
                }
            };
            name.setMaxLength(24);
            name.setBordered(false);
            name.setTextColor(0xF6E3A8);
            name.setValue(p.getString("name"));
            name.setTooltip(Tooltip.create(Component.translatable("rebuildrome.retinue.rename")));
            addRenderableWidget(name);
            boolean well = p.getInt("left") == 0;
            int bw = (card - 12) / 2;
            Button call = RomanButton.builder(Component.translatable("rebuildrome.retinue.call"), b -> send("call " + id)).bounds(x + 4, bottom, bw, 17).build();
            Button rest = RomanButton.builder(Component.translatable("rebuildrome.retinue.rest"), b -> send("rest " + id)).bounds(x + 8 + bw, bottom, bw, 17).build();
            call.active = well;
            rest.active = well && p.getInt("dist") >= 0;
            rest.setTooltip(Tooltip.create(Component.translatable("rebuildrome.retinue.rest.hint")));
            addRenderableWidget(call);
            addRenderableWidget(rest);
            if (horse) {
                boolean coats = p.getString("id").equals("equus");
                Button coat = RomanButton.builder(Component.translatable("rebuildrome.retinue.coat"), b -> send("coat " + id)).bounds(x + 4, y + 22, 38, 14).build();
                Button marks = RomanButton.builder(Component.translatable("rebuildrome.retinue.marks"), b -> send("marks " + id)).bounds(x + 4, y + 38, 38, 14).build();
                coat.active = marks.active = well && p.getInt("dist") >= 0;
                coat.setTooltip(Tooltip.create(Component.translatable("rebuildrome.retinue.coat.hint")));
                marks.setTooltip(Tooltip.create(Component.translatable("rebuildrome.retinue.marks.hint")));
                if (coats) {
                    addRenderableWidget(coat);
                    addRenderableWidget(marks);
                }
            }
        }
    }

    // ------------------------------------------------------------------ input

    private Node at(double mx, double my) {
        for (Node n : nodes) if (mx >= n.x && mx < n.x + NODE && my >= n.y && my < n.y + NODE) return n;
        return null;
    }

    /** Colour field of card {@code i}, or −1. */
    private int colorAt(int i, double mx, double my) {
        int x = cardX(i) + card - 14, y = top + HEADER + 22;
        for (int c = 0; c < COLORS.size(); c++) if (mx >= x && mx < x + 8 && my >= y + c * 9 && my < y + c * 9 + 8) return c;
        return -1;
    }

    /** Mount button under the mouse, or −1. */
    private int switchAt(double mx, double my) {
        int n = mounts().size(), x = cardX(places().size() - 1) + card - n * SWITCH, y = top + HEADER;
        return n > 1 && my >= y && my < y + 17 && mx >= x && mx < x + n * SWITCH ? (int) (mx - x) / SWITCH : -1;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        int other = switchAt(mx, my);
        if (other >= 0) {
            mount = other;
            click(SoundEvents.UI_BUTTON_CLICK.value(), 1);
            rebuildWidgets();
            return true;
        }
        for (int i = 0; i < 3; i++)
            if (my >= top + 19 && my < top + 34 && mx >= left + 8 + i * TAB && mx < left + 8 + i * TAB + TAB - 2) {
                SkillScreen.devPage(i);
                PacketDistributor.sendToServer(new SkillNetwork.Request("menu"));
                click(SoundEvents.BOOK_PAGE_TURN, 1);
                return true;
            }
        Node n = at(mx, my);
        if (n != null && n.owned) {
            boolean back = button == 1;
            if (back ? n.trait.getInt("rank") > 0 : n.trait.getString("answer").equals("OK")) {
                send((back ? "unlearn " : "learn ") + n.who + " " + n.trait.getString("id"));
                click(SoundEvents.UI_BUTTON_CLICK.value(), 1);
            } else click(SoundEvents.VILLAGER_NO, 0.5f);
            return true;
        }
        for (int i = 0; i < places().size(); i++) {
            CompoundTag p = places().getCompound(i);
            int c = p.getBoolean("owned") ? colorAt(i, mx, my) : -1;
            if (c >= 0) {
                send("color " + p.getString("id") + " " + COLORS.get(c));
                click(SoundEvents.DYE_USE, 1);
                return true;
            }
        }
        setFocused(null);
        return super.mouseClicked(mx, my, button);
    }

    private static void click(net.minecraft.sounds.SoundEvent s, float volume) {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(s, 1, volume));
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (!(getFocused() instanceof EditBox) && io.github.iixtapout.rebuildrome.client.tactics.TacticsClient.SKILLS.matches(key, scan)) { onClose(); return true; }
        return super.keyPressed(key, scan, mods);
    }

    @Override public boolean isPauseScreen() { return false; }

    // ------------------------------------------------------------------ drawing

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float partial) {
        renderTransparentBackground(g);
        int h = HEADER + CARD_H + 6;
        g.fill(left - 4, top - 4, left + w + 4, top + h + 4, BORDER);
        g.fill(left - 2, top - 2, left + w + 2, top + h + 2, GOLD);
        g.fill(left, top, left + w, top + h, PARCHMENT);
        g.fill(left, top, left + w, top + 19, CRIMSON);
        g.fill(left, top + 18, left + w, top + 19, GOLD);
        for (int i = 0; i < TABS.length; i++) {
            int x = left + 8 + i * TAB;
            boolean on = i == 3;
            g.fill(x, top + 19, x + TAB - 2, top + 34, on ? GOLD : BORDER);
            g.fill(x + 1, top + 19, x + TAB - 3, top + 33, on ? CRIMSON : 0xFFCDB887);
            Component name = Component.translatable("rebuildrome.skill.page." + TABS[i]);
            g.drawString(font, name, x + (TAB - 2 - font.width(name)) / 2, top + 22, on ? 0xFFF6E3A8 : 0xFF000000 | INK, false);
        }
        for (int i = 0; i < places().size(); i++) card(g, places().getCompound(i), cardX(i), top + HEADER);
    }

    private void card(GuiGraphics g, CompoundTag p, int x, int y) {
        boolean owned = p.getBoolean("owned"), horse = p.getBoolean("horse");
        String id = p.getString("id");
        int c = COLORS.indexOf(p.getString("color"));
        int cloth = 0xFF000000 | (owned && c >= 0 && c < 6 ? CLOTH[c] : owned ? 0x7A1712 : 0x6E5A3C);
        g.fill(x - 1, y - 1, x + card + 1, y + CARD_H + 1, BORDER);
        g.fill(x, y, x + card, y + CARD_H, DARK);
        g.fill(x, y, x + card, y + 18, cloth);
        g.fill(x, y + 17, x + card, y + 18, GOLD);
        g.renderItem(new ItemStack(BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(p.getString("icon"))).orElse(Items.BOOK)), x + 3, y + 1);
        if (!owned) g.drawString(font, Component.translatable(p.getString("legend").isEmpty() ? "rebuildrome.retinue." + id : "rebuildrome.figure." + p.getString("legend")), x + 24, y + 5, 0xFFF6E3A8, false);
        if (horse) {
            var all = mounts();
            for (int k = 0; k < all.size() && all.size() > 1; k++) {
                int sx = x + card - (all.size() - k) * SWITCH;
                boolean on = all.get(k).getString("id").equals(id);
                g.fill(sx, y, sx + SWITCH, y + 17, BORDER);
                g.fill(sx + 1, y + 1, sx + SWITCH - 1, y + 16, on ? 0xFFF3D98A : 0xFF9C8C6C);
                g.renderItem(new ItemStack(BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(all.get(k).getString("icon"))).orElse(Items.BOOK)), sx + 2, y);
            }
        }
        // picture
        g.fillGradient(x + 1, y + 18, x + card - 1, y + 104, 0xFFB9D2DE, 0xFFE9D9AE);
        g.fill(x + 1, y + 96, x + card - 1, y + 104, 0xFFC9B27C);
        LivingEntity body = bodies.get(id);
        if (body != null) {
            float turn = horse ? 60 : 25;
            boolean big = horse && body.getBbHeight() > 2.2f;
            InventoryScreen.renderEntityInInventoryFollowsAngle(g, x + (horse ? 44 : 30), y + 16, x + card - 14, y + 106, big ? 14 : horse ? 25 : 32, horse ? 0.02f : 0.1f, turn / 40f, 0.05f, body);
        }
        if (!owned) {
            g.pose().pushPose();
            g.pose().translate(0, 0, 150);
            g.fill(x + 1, y + 18, x + card - 1, y + 104, 0x70402E1A);
            g.pose().popPose();
        }
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        super.render(g, mx, my, partial);
        g.drawString(font, title.copy().withStyle(ChatFormatting.BOLD), left + 8, top + 6, 0xFFE8C766, true);
        List<Component> tip = null;
        for (int i = 0; i < places().size(); i++) {
            CompoundTag p = places().getCompound(i);
            int x = cardX(i), y = top + HEADER;
            if (p.getBoolean("owned")) owned(g, p, x, y);
            else free(g, p, x, y);
            if (p.getBoolean("owned")) {
                int over = colorAt(i, mx, my);
                for (int c = 0; c < COLORS.size(); c++) {
                    int cx = x + card - 14, cy = y + 22 + c * 9;
                    boolean on = COLORS.get(c).equals(p.getString("color"));
                    g.fill(cx, cy, cx + 8, cy + 8, on ? 0xFFFFE27A : over == c ? 0xFFFFFFFF : BORDER);
                    g.fill(cx + 1, cy + 1, cx + 7, cy + 7, 0xFF000000 | CLOTH[c]);
                }
                if (over >= 0) tip = List.of(Component.translatable(p.getBoolean("horse") ? "rebuildrome.retinue.color." + (p.getString("id").equals("equus") ? "horse" : "elephant") : "rebuildrome.retinue.color.guard"));
            }
        }
        for (int i = 0; i < places().size(); i++) {
            CompoundTag p = places().getCompound(i);
            if (p.getString("legend").isEmpty()) continue;
            int[] b = book(i);
            boolean over = mx >= b[0] && my >= b[1] && mx < b[0] + 16 && my < b[1] + 16 || devHover.equals(p.getString("id") + "/story");
            g.pose().pushPose();
            g.pose().translate(0, 0, 160);
            g.fill(b[0] - 1, b[1] - 1, b[0] + 17, b[1] + 17, over ? 0xFFFFFFFF : BORDER);
            g.fill(b[0], b[1], b[0] + 16, b[1] + 16, over ? 0xFFF3D98A : PARCHMENT);
            g.renderItem(new ItemStack(Items.BOOK), b[0], b[1]);
            g.pose().popPose();
            if (over) tip = story(p);
        }
        int other = switchAt(mx, my);
        if (other >= 0) tip = List.of(Component.translatable("rebuildrome.retinue." + mounts().get(other).getString("id")));
        Node hover = devHover.isEmpty() ? at(mx, my) : nodes.stream().filter(n -> (n.who + "/" + n.trait.getString("id")).equals(devHover)).findFirst().orElse(null);
        for (Node n : nodes) node(g, n, n == hover);
        if (hover != null) g.renderComponentTooltip(font, tooltip(hover), devHover.isEmpty() ? mx : hover.x + 12, devHover.isEmpty() ? my : hover.y + 12);
        else if (tip != null) g.renderComponentTooltip(font, tip, mx, my);
    }

    /** The small book on the picture of card {@code i}. */
    private int[] book(int i) { return new int[]{cardX(i) + 4, top + HEADER + 22}; }

    /** Who he is and what he has done. */
    private List<Component> story(CompoundTag p) {
        var l = io.github.iixtapout.rebuildrome.retinue.Legend.of(p.getString("legend"));
        if (l == null) return List.of();
        String key = "rebuildrome.legend." + l.id();
        List<Component> out = new ArrayList<>();
        out.add(Component.literal(l.called).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
        for (var line : font.getSplitter().splitLines(Component.translatable(key, p.getString("past")), 200, net.minecraft.network.chat.Style.EMPTY)) out.add(Component.literal(line.getString()));
        if (p.getString("past").equals("oath")) for (var line : font.getSplitter().splitLines(Component.translatable(key + ".oath"), 200, net.minecraft.network.chat.Style.EMPTY)) out.add(Component.literal(line.getString()).withStyle(ChatFormatting.YELLOW));
        return out;
    }

    private void owned(GuiGraphics g, CompoundTag p, int x, int y) {
        int level = p.getInt("level"), free = p.getInt("free"), by = y + 108;
        g.drawString(font, Component.translatable("rebuildrome.retinue.level", level), x + 5, by, INK, false);
        Component points = Component.translatable("rebuildrome.retinue.free", free);
        g.drawString(font, points, x + card - 5 - font.width(points), by, free > 0 ? 0x9A5A00 : MUTED, false);
        // experience, health
        int from = p.getInt("from"), to = p.getInt("to");
        bar(g, x + 5, by + 11, card - 10, to == 0 ? 1 : (p.getInt("xp") - from) / (double) Math.max(1, to - from), 0xFF9A6A12, GOLD);
        // status over the picture
        int left = Math.max(0, p.getInt("left") - (int) ((net.minecraft.Util.getMillis() - received) / 50));
        MutableComponent status = p.getInt("left") > 0 ? Component.translatable(p.getString("place").isEmpty() ? "rebuildrome.retinue.state.wounded" : "rebuildrome.retinue.state.wounded_at",
                String.format("%d:%02d", left / 1200, left / 20 % 60), p.getString("place"))
                : p.getInt("dist") >= 0 ? p.getInt("dist") < 24 ? Component.translatable(p.getBoolean("follow") || p.getBoolean("horse") ? "rebuildrome.retinue.state.with_you" : "rebuildrome.retinue.state.holds")
                : Component.translatable("rebuildrome.retinue.state.away", p.getInt("dist")) : Component.translatable("rebuildrome.retinue.state.resting");
        double share = p.getFloat("health") / Math.max(1, p.getFloat("maxHealth"));
        if (p.getInt("left") > 0) share = Math.min(1, share + (p.getInt("left") - left) / (double) Math.max(1, p.getInt("left")) * (1 - share));
        g.pose().pushPose();
        g.pose().translate(0, 0, 300);
        bar(g, x + 5, y + 97, card - 10, Math.min(1, share), 0xFF7A1712, 0xFFC0392B);
        g.drawString(font, status, x + 5, y + 87, p.getInt("left") > 0 ? 0xFFFFD28A : 0xFFFFFFFF, true);
        g.pose().popPose();
    }

    private void free(GuiGraphics g, CompoundTag p, int x, int y) {
        if (p.getBoolean("horse")) {
            int ty = y + 26;
            g.pose().pushPose();
            g.pose().translate(0, 0, 300);
            for (var line : font.split(Component.translatable(p.getString("id").equals("equus") ? "rebuildrome.retinue.horse.how" : "rebuildrome.retinue.elephant.how", io.github.iixtapout.rebuildrome.client.tactics.TacticsClient.HORSE.getTranslatedKeyMessage()), card - 14)) {
                g.drawString(font, line, x + 7, ty, 0xFFFFFFFF, true);
                ty += 10;
            }
            g.pose().popPose();
            return;
        }
        if (p.getString("status").equals("ROME")) {                                    // he lives in Rome: how far one has got with him
            Component told = Component.Serializer.fromJson(p.getString("oath"), minecraft.level.registryAccess());
            int ty = y + 107;
            for (var line : font.split(told == null ? Component.empty() : told, card - 10)) { if (ty < y + 134) g.drawString(font, line, x + 5, ty, INK, false); ty += 9; }
            g.pose().pushPose();
            g.pose().translate(0, 0, 300);
            g.drawCenteredString(font, Component.translatable("rebuildrome.oath.in_rome"), x + card / 2, y + 90, 0xFFFFFFFF);
            g.pose().popPose();
            return;
        }
        ListTag price = p.getList("price", Tag.TAG_COMPOUND);
        int step = (card - 8) / Math.max(1, price.size()), py = y + 107;
        for (int i = 0; i < price.size(); i++) {
            CompoundTag e = price.getCompound(i);
            int px = x + 4 + i * step;
            g.renderItem(new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(e.getString("id")))), px, py);
            g.drawString(font, Integer.toString(e.getInt("need")), px + 17, py + 5, e.getInt("have") >= e.getInt("need") ? 0x2E6B1F : 0xA01E14, false);
        }
        g.pose().pushPose();
        g.pose().translate(0, 0, 300);
        Component tier = Component.translatable("rebuildrome.retinue.from_tier", Component.translatable(p.getString("needTier")));
        float f = Math.min(1, (card - 6f) / Math.max(1, font.width(tier)));
        g.pose().pushPose();
        g.pose().translate(x + card / 2f, y + 90 + (1 - f) * 4, 0);
        g.pose().scale(f, f, 1);
        g.drawCenteredString(font, tier, 0, 0, p.getString("status").equals("TIER") ? 0xFFFFB0A0 : 0xFFFFFFFF);
        g.pose().popPose();
        g.pose().popPose();
    }

    private static void bar(GuiGraphics g, int x, int y, int w, double share, int dark, int light) {
        g.fill(x - 1, y - 1, x + w + 1, y + 5, BORDER);
        g.fill(x, y, x + w, y + 4, 0xFFBFAF8A);
        int len = (int) (w * Math.max(0, Math.min(1, share)));
        g.fill(x, y, x + len, y + 4, dark);
        g.fill(x, y, x + len, y + 2, light);
    }

    private void node(GuiGraphics g, Node n, boolean hover) {
        int rank = n.trait.getInt("rank"), ranks = n.trait.getInt("ranks");
        boolean ready = n.trait.getString("answer").equals("OK"), locked = rank == 0 && !ready;
        if (ready) {
            int glow = (int) (90 + 80 * Math.sin(net.minecraft.Util.getMillis() / 260.0));
            g.fill(n.x - 2, n.y - 2, n.x + NODE + 2, n.y + NODE + 2, glow << 24 | 0xFFC83A);
        }
        g.fill(n.x - 1, n.y - 1, n.x + NODE + 1, n.y + NODE + 1, hover ? 0xFFFFFFFF : rank > 0 ? GOLD : BORDER);
        g.fill(n.x, n.y, n.x + NODE, n.y + NODE, rank > 0 ? 0xFFF3D98A : locked ? 0xFF9C8C6C : PARCHMENT);
        g.renderItem(new ItemStack(BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(n.trait.getString("icon"))).orElse(Items.BOOK)), n.x + 3, n.y + 3);
        if (locked) {
            g.pose().pushPose();
            g.pose().translate(0, 0, 200);
            g.fill(n.x, n.y, n.x + NODE, n.y + NODE, 0x808A7A5C);
            g.pose().popPose();
        }
        int px = n.x + (NODE - ranks * 5 + 1) / 2, py = n.y + NODE + 2;
        for (int i = 0; i < ranks; i++) {
            g.fill(px + i * 5 - 1, py - 1, px + i * 5 + 4, py + 4, BORDER);
            g.fill(px + i * 5, py, px + i * 5 + 3, py + 3, i < rank ? 0xFFFFD24A : 0xFFBFAF8A);
        }
    }

    private static String amount(CompoundTag t, int rank) {
        double v = t.getDouble("amount") * Math.max(1, rank);
        if (t.getString("unit").equals("percent")) v *= 100;
        v = Math.round(v * 10) / 10.0;
        return v == Math.rint(v) ? Integer.toString((int) v) : String.format("%.1f", v);
    }

    private List<Component> tooltip(Node n) {
        CompoundTag t = n.trait;
        String key = "rebuildrome.retinue.trait." + t.getString("id");
        int rank = t.getInt("rank"), ranks = t.getInt("ranks");
        List<Component> l = new ArrayList<>();
        l.add(Component.translatable(key).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD).append(Component.literal("  " + rank + "/" + ranks).withStyle(s -> s.withBold(false).withColor(ChatFormatting.GRAY))));
        for (var line : font.getSplitter().splitLines(Component.translatable(key + ".desc", amount(t, rank)), 180, net.minecraft.network.chat.Style.EMPTY)) l.add(Component.literal(line.getString()));
        if (rank > 0 && rank < ranks) l.add(Component.translatable("rebuildrome.retinue.next_rank", amount(t, rank + 1) + (t.getString("unit").equals("percent") ? " %" : "")).withStyle(ChatFormatting.AQUA));
        switch (t.getString("answer")) {
            case "OK" -> l.add(Component.translatable("rebuildrome.retinue.answer.ok").withStyle(ChatFormatting.GREEN));
            case "LEVEL" -> l.add(Component.translatable("rebuildrome.retinue.answer.level", t.getInt("level")).withStyle(ChatFormatting.RED));
            case "NO_POINTS" -> l.add(Component.translatable("rebuildrome.retinue.answer.no_points").withStyle(ChatFormatting.RED));
            default -> { }
        }
        if (rank > 0) l.add(Component.translatable("rebuildrome.retinue.answer.back").withStyle(ChatFormatting.DARK_GRAY));
        return l;
    }
}
