package io.github.iixtapout.rebuildrome.client;

import io.github.iixtapout.rebuildrome.capital.CapitalNetwork;
import io.github.iixtapout.rebuildrome.people.People;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.WanderingTrader;
import net.neoforged.neoforge.network.PacketDistributor;

/** Audience with a foreign ruler: who he is, how strong his realm is, what he thinks of you, and what can be agreed. */
public final class AudienceScreen extends Screen {
    private static final int BORDER = 0xFF3B2414, GOLD = 0xFFC9A43A, PARCHMENT = 0xFFEFE2C0, DARK = 0xFFE2D1A6, CRIMSON = 0xFF7A1712, INK = 0x3B2414, MUTED = 0x7A6446;
    private static final int W = 396, H = 214, PICTURE = 116;
    private static final String[] ACTIONS = {"GIFT", "TRADE_AGREEMENT", "ALLIANCE", "OFFER_PEACE", "BUY_PEACE", "DECLARE_WAR"};

    private CompoundTag data;
    private int left, top;
    private WanderingTrader king;
    /** War has to be declared twice. */
    private boolean sure;

    private AudienceScreen(CompoundTag data) {
        super(Component.translatable("rebuildrome.audience.title"));
        take(data);
    }

    public static void show(CompoundTag data) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof AudienceScreen open) {
            open.take(data);
            open.rebuildWidgets();
        } else mc.setScreen(new AudienceScreen(data));
    }

    private void take(CompoundTag d) {
        data = d;
        sure = false;
        var level = Minecraft.getInstance().level;
        king = level == null ? null : EntityType.WANDERING_TRADER.create(level);
        if (king != null) king.getPersistentData().putString(People.KEY, d.getString("look"));
    }

    @Override public boolean isPauseScreen() { return false; }

    @Override
    protected void init() {
        left = (width - W) / 2;
        top = Math.max(4, (height - H) / 2);
        CompoundTag blocked = data.getCompound("blocked");
        int bw = (W - PICTURE - 24) / 2;
        for (int i = 0; i < ACTIONS.length; i++) {
            String a = ACTIONS[i], why = blocked.getString(a);
            boolean war = a.equals("DECLARE_WAR");
            Component label = war && sure ? Component.translatable("rebuildrome.audience.sure").withStyle(ChatFormatting.RED) : a.equals("GIFT") ? Component.translatable("rebuildrome.realms.action.gift", 10)
                    : a.equals("BUY_PEACE") ? Component.translatable("rebuildrome.realms.action.buy_peace", data.getInt("peacePrice"))
                    : Component.translatable("rebuildrome.realms.action." + a.toLowerCase(java.util.Locale.ROOT));
            Button b = RomanButton.builder(label, x -> {
                if (war && !sure) { sure = true; rebuildWidgets(); return; }
                PacketDistributor.sendToServer(new CapitalNetwork.Act(data.getUUID("id"), a));
            }).bounds(left + PICTURE + 12 + i % 2 * (bw + 4), top + H - 66 + i / 2 * 20, bw, 18).build();
            b.active = why.isEmpty();
            b.setTooltip(Tooltip.create(why.isEmpty() ? Component.translatable("rebuildrome.realms.tooltip." + a.toLowerCase(java.util.Locale.ROOT)) : Component.translatable("rebuildrome.diplomacy.blocked." + why)));
            addRenderableWidget(b);
        }
    }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float partial) {
        renderTransparentBackground(g);
        g.fill(left - 4, top - 4, left + W + 4, top + H + 4, BORDER);
        g.fill(left - 2, top - 2, left + W + 2, top + H + 2, GOLD);
        g.fill(left, top, left + W, top + H, PARCHMENT);
        g.fill(left, top, left + W, top + 19, CRIMSON);
        g.fill(left, top + 18, left + W, top + 19, GOLD);
        int px = left + 6, py = top + 26, ph = H - 34;
        g.fill(px - 1, py - 1, px + PICTURE - 11, py + ph + 1, BORDER);
        g.fillGradient(px, py, px + PICTURE - 12, py + ph, 0xFF8A6A42, 0xFF3E2A1A);
        g.fill(px, py + ph - 22, px + PICTURE - 12, py + ph, 0xFFC9B27C);
        if (king != null) InventoryScreen.renderEntityInInventoryFollowsAngle(g, px, py, px + PICTURE - 12, py + ph + 4, 62, 0.02f, 0.35f, 0.05f, king);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        super.render(g, mx, my, partial);
        Component who = Component.translatable("rebuildrome.ruler.name", Component.translatable(data.getString("title")), data.getString("ruler")).withStyle(ChatFormatting.BOLD);
        g.drawString(font, who, left + 8, top + 6, 0xFFE8C766, true);
        Component city = Component.translatable("rebuildrome.audience.city", data.getString("city"));
        g.drawString(font, city, left + W - 8 - font.width(city), top + 6, 0xFFF6E3A8, true);
        int x = left + PICTURE + 12, y = top + 26, w = W - PICTURE - 20;
        String status = data.getString("status").toLowerCase(java.util.Locale.ROOT);
        for (var line : font.split(Component.translatable("rebuildrome.audience." + data.getString("culture") + "." + status), w)) {        // what he says
            g.drawString(font, line, x, y, INK, false);
            y += 10;
        }
        y = Math.max(y + 4, top + 62);
        g.fill(x, y - 3, x + w, y - 2, 0xFFBFAF8A);
        int rep = data.getInt("rep");
        y = row(g, x, y, w, "relation", Component.translatable("rebuildrome.realms.status." + status).append("  " + (rep > 0 ? "+" : "") + rep),
                rep < -10 || status.equals("war") ? 0xA01E14 : rep > 20 ? 0x2E6B1F : INK);
        y = row(g, x, y, w, "garrison", Component.translatable("rebuildrome.audience.men", data.getInt("foot"), data.getInt("riders")), INK);
        y = row(g, x, y, w, "army", Component.literal(Integer.toString(data.getInt("army"))), INK);
        y = row(g, x, y, w, "towns", data.getInt("lost") > 0 ? Component.translatable("rebuildrome.audience.towns_lost", data.getInt("loyal"), data.getInt("lost")) : Component.literal(Integer.toString(data.getInt("loyal"))), INK);
        row(g, x, y, w, "wonder", Component.translatable(data.getString("wonder")), INK);
    }

    private int row(GuiGraphics g, int x, int y, int w, String key, Component value, int colour) {
        g.drawString(font, Component.translatable("rebuildrome.audience." + key), x, y, MUTED, false);
        g.drawString(font, value, x + w - font.width(value), y, colour, false);
        return y + 11;
    }
}
