package io.github.iixtapout.rebuildrome.client;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.retinue.RetinueNetwork;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** The stable: breeds of horses and the elephant with his armours, to buy and to saddle. One card each with picture, strength and price. */
public final class StableScreen extends Screen {
    private static final int BORDER = 0xFF3B2414, GOLD = 0xFFC9A43A, PARCHMENT = 0xFFEFE2C0, DARK = 0xFFE2D1A6, CRIMSON = 0xFF7A1712, INK = 0x3B2414, MUTED = 0x7A6446;
    private static final int HEADER = 38, GAP = 5, CARD_W = 148, CARD_H = 106, COLUMNS = 3, TAB = 84;
    private static final String[] MOUNTS = {"equus", "elephas"};
    /** Longest bars: a little above the best there is to buy. */
    private static final double[] BEST = {0.36, 60, 1.05, 8}, BEST_ELEPHANT = {0.36, 190, 0, 18};
    private static final String[] VALUES = {"speed", "health", "jump", "armor"};

    private static int tab;
    private CompoundTag data;
    private int left, top, w, h;
    private final Map<String, LivingEntity> bodies = new HashMap<>();

    private StableScreen(CompoundTag data) {
        super(Component.translatable("rebuildrome.stable.title"));
        take(data);
    }

    public static void show(CompoundTag data) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof StableScreen open) {
            open.take(data);
            open.rebuildWidgets();
        } else mc.setScreen(new StableScreen(data));
    }

    /** For pictures: 0 horses, 1 elephant. */
    public static void devTab(int t) {
        tab = t;
        if (Minecraft.getInstance().screen instanceof StableScreen open) open.rebuildWidgets();
    }

    private void take(CompoundTag d) {
        data = d;
        for (Tag t : d.getList("breeds", Tag.TAG_COMPOUND)) {
            CompoundTag b = (CompoundTag) t;
            if (b.getCompound("body").isEmpty() || Minecraft.getInstance().level == null) continue;
            try {
                if (!(EntityType.create(b.getCompound("body"), Minecraft.getInstance().level).orElse(null) instanceof LivingEntity l)) continue;
                l.setPose(Pose.STANDING);
                l.setCustomName(null);
                bodies.put(b.getString("id"), l);
            } catch (RuntimeException e) {
                RebuildRome.LOGGER.warn("No picture of {}: {}", b.getString("id"), e.toString());
            }
        }
    }

    /** Cards of the open page; the animal the player tamed himself comes last. */
    private List<CompoundTag> cards() {
        List<CompoundTag> l = new ArrayList<>();
        for (Tag t : data.getList("breeds", Tag.TAG_COMPOUND)) if (((CompoundTag) t).getString("mount").equals(MOUNTS[tab])) l.add((CompoundTag) t);
        CompoundTag own = data.getCompound("own");
        if (own.contains(MOUNTS[tab])) {
            CompoundTag c = own.getCompound(MOUNTS[tab]).copy();
            c.putString("id", "own");
            c.putString("mount", MOUNTS[tab]);
            c.putString("status", "OWNED");
            l.add(c);
        }
        return l;
    }

    private static void send(String order) { PacketDistributor.sendToServer(new RetinueNetwork.Order(order)); }

    private int cardX(int i) { return left + 8 + i % COLUMNS * (CARD_W + GAP); }
    private int cardY(int i) { return top + HEADER + i / COLUMNS * (CARD_H + GAP); }

    @Override public boolean isPauseScreen() { return false; }

    @Override
    protected void init() {
        w = COLUMNS * CARD_W + (COLUMNS - 1) * GAP + 16;
        h = HEADER + 2 * CARD_H + GAP + 6;
        left = (width - w) / 2;
        top = Math.max(2, (height - h) / 2);
        addRenderableWidget(RomanButton.builder(Component.translatable("rebuildrome.skill.page.retinue"), b -> send("menu")).bounds(left + w - 78, top + 20, 70, 14).build());
        var cards = cards();
        for (int i = 0; i < cards.size(); i++) {
            CompoundTag c = cards.get(i);
            String id = c.getString("id"), status = c.getString("status");
            boolean owned = status.equals("OWNED"), saddled = c.getBoolean("saddled");
            Component label = Component.translatable(saddled ? "rebuildrome.stable.saddled" : owned ? "rebuildrome.stable.saddle" : "rebuildrome.stable.buy", c.getInt("price"));
            Button b = RomanButton.builder(label, x -> {
                send(owned ? "saddle " + c.getString("mount") + (id.equals("own") ? "" : " " + id) : "buy " + id);
                Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(owned ? SoundEvents.HORSE_SADDLE : SoundEvents.VILLAGER_YES, 1f));
            }).bounds(cardX(i) + 4, cardY(i) + CARD_H - 19, CARD_W - 8, 16).build();
            b.active = owned ? !saddled : status.equals("OK");
            if (!owned && !b.active) b.setTooltip(Tooltip.create(why(c)));
            addRenderableWidget(b);
        }
    }

    private Component why(CompoundTag c) {
        String key = "rebuildrome.stable.status." + c.getString("status").toLowerCase(java.util.Locale.ROOT);
        return switch (c.getString("status")) {
            case "TIER" -> Component.translatable(key, Component.translatable(c.getString("needTier")));
            case "AFTER" -> Component.translatable(key, Component.translatable("rebuildrome.mount." + c.getString("after")));
            case "PLACE" -> {
                MutableComponent m = Component.translatable(key);
                var peoples = c.getList("peoples", Tag.TAG_STRING);
                for (int i = 0; i < peoples.size(); i++) m.append(" ").append(Component.translatable("rebuildrome.stable.at." + peoples.getString(i)));
                yield m;
            }
            default -> Component.translatable(key);
        };
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        for (int i = 0; i < MOUNTS.length; i++)
            if (i != tab && my >= top + 19 && my < top + 34 && mx >= left + 8 + i * TAB && mx < left + 6 + (i + 1) * TAB) {
                tab = i;
                Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 1f));
                rebuildWidgets();
                return true;
            }
        return super.mouseClicked(mx, my, button);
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
        for (int i = 0; i < MOUNTS.length; i++) {
            int x = left + 8 + i * TAB;
            g.fill(x, top + 19, x + TAB - 2, top + 34, i == tab ? GOLD : BORDER);
            g.fill(x + 1, top + 19, x + TAB - 3, top + 33, i == tab ? CRIMSON : 0xFFCDB887);
            Component name = Component.translatable("rebuildrome.stable.tab." + MOUNTS[i]);
            g.drawString(font, name, x + (TAB - 2 - font.width(name)) / 2, top + 22, i == tab ? 0xFFF6E3A8 : 0xFF000000 | INK, false);
        }
        var cards = cards();
        for (int i = 0; i < cards.size(); i++) card(g, cards.get(i), cardX(i), cardY(i));
        if (cards.size() <= COLUMNS)                                          // one row only: room to say what the animals can do
            for (int i = 0; i < cards.size(); i++) {
                if (cards.get(i).getString("id").equals("own")) continue;
                int y = cardY(COLUMNS) + 2;
                for (var line : font.split(Component.translatable("rebuildrome.mount." + cards.get(i).getString("id") + ".desc"), CARD_W - 6)) {
                    if (y > top + h - 12) break;
                    g.drawString(font, line, cardX(i) + 3, y, INK, false);
                    y += 10;
                }
            }
    }

    private void card(GuiGraphics g, CompoundTag c, int x, int y) {
        boolean owned = c.getString("status").equals("OWNED"), on = c.getBoolean("saddled"), own = c.getString("id").equals("own");
        g.fill(x - 1, y - 1, x + CARD_W + 1, y + CARD_H + 1, on ? GOLD : BORDER);
        g.fill(x, y, x + CARD_W, y + CARD_H, DARK);
        g.fill(x, y, x + CARD_W, y + 14, owned ? CRIMSON : 0xFF6E5A3C);
        Component name = own ? Component.literal(c.getString("name")) : Component.translatable("rebuildrome.mount." + c.getString("id"));
        g.drawString(font, name, x + 4, y + 3, 0xFFF6E3A8, false);
        int px = x + 1, pw = 62, ph = 71;
        g.fillGradient(px, y + 14, px + pw, y + 14 + ph, 0xFFB9D2DE, 0xFFE9D9AE);
        g.fill(px, y + 14 + ph - 9, px + pw, y + 14 + ph, 0xFFC9B27C);
        LivingEntity body = bodies.get(own ? "none" : c.getString("id"));
        if (body != null) {
            boolean big = body.getBbHeight() > 2.2f;
            InventoryScreen.renderEntityInInventoryFollowsAngle(g, px, y + 14, px + pw, y + 14 + ph + 2, big ? c.getString("id").endsWith("turris") ? 10 : 12 : 21, 0.02f, 1.35f, 0.05f, body);
        } else {
            g.pose().pushPose();
            g.pose().translate(px + pw / 2f - 16, y + 32, 0);
            g.pose().scale(2, 2, 1);
            g.renderItem(new ItemStack(net.minecraft.world.item.Items.SADDLE), 0, 0);
            g.pose().popPose();
        }
        int vx = x + pw + 6, vy = y + 17;
        boolean elephant = c.getString("mount").equals("elephas");
        double[] best = elephant ? BEST_ELEPHANT : BEST;
        for (int k = 0; k < VALUES.length; k++) {
            if (best[k] == 0) continue;
            double v = c.getDouble(VALUES[k]);
            String text = switch (k) {
                case 0 -> String.format("%.1f", v * 43.2);                       // blocks per second on level ground
                case 2 -> String.format("%.1f", jump(v));
                default -> Integer.toString((int) Math.round(v));
            };
            g.drawString(font, Component.translatable("rebuildrome.stable.value." + VALUES[k]), vx, vy, INK, false);
            g.drawString(font, elephant && k == 0 ? "" : text, x + CARD_W - 4 - font.width(elephant && k == 0 ? "" : text), vy, INK, false);
            int bw = CARD_W - pw - 10;
            g.fill(vx, vy + 9, vx + bw, vy + 12, 0xFFBFAF8A);
            g.fill(vx, vy + 9, vx + (int) (bw * Math.min(1, v / best[k])), vy + 12, k == 1 ? 0xFFC0392B : k == 3 ? 0xFF4A6A8A : GOLD);
            vy += 14;
        }
        if (own) return;
        Component extra = Component.translatable("rebuildrome.mount." + c.getString("id") + ".short");
        int ty = vy + 1;
        for (var line : font.split(extra, CARD_W - pw - 8)) {
            if (ty > y + CARD_H - 28) break;
            g.drawString(font, line, vx, ty, MUTED, false);
            ty += 9;
        }
    }

    /** Height in blocks a horse of this jump strength clears. */
    static double jump(double s) { return -0.1817584952 * s * s * s + 3.689713992 * s * s + 2.128599134 * s - 0.343930367; }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        super.render(g, mx, my, partial);
        g.drawString(font, title.copy().withStyle(ChatFormatting.BOLD), left + 8, top + 6, 0xFFE8C766, true);
        String money = Integer.toString(data.getInt("denarii"));
        g.renderItem(new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath(RebuildRome.MOD_ID, "denarius"))), left + w - 24, top + 1);
        g.drawString(font, money, left + w - 27 - font.width(money), top + 6, 0xFFFFFFFF, true);
        var cards = cards();
        for (int i = 0; i < cards.size(); i++) {
            CompoundTag c = cards.get(i);
            int x = cardX(i), y = cardY(i);
            if (c.getString("id").equals("own") || mx < x || mx >= x + CARD_W || my < y || my >= y + CARD_H - 20) continue;
            List<Component> tip = new ArrayList<>();
            tip.add(Component.translatable("rebuildrome.mount." + c.getString("id")).withStyle(ChatFormatting.GOLD));
            for (var line : font.getSplitter().splitLines(Component.translatable("rebuildrome.mount." + c.getString("id") + ".desc"), 190, net.minecraft.network.chat.Style.EMPTY)) tip.add(Component.literal(line.getString()));
            if (c.getInt("price") < c.getInt("list")) tip.add(Component.translatable("rebuildrome.stable.cheaper", c.getInt("list")).withStyle(ChatFormatting.GREEN));
            if (!c.getString("status").equals("OWNED") && !c.getString("status").equals("OK")) for (var line : font.getSplitter().splitLines(why(c), 190, net.minecraft.network.chat.Style.EMPTY)) tip.add(Component.literal(line.getString()).withStyle(ChatFormatting.RED));
            g.renderComponentTooltip(font, tip, mx, my);
        }
    }
}
