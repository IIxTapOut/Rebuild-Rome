package io.github.iixtapout.rebuildrome.client;

import io.github.iixtapout.rebuildrome.military.recruit.RecruitmentNetwork;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

/** Recruitment menu ("Tabula conscriptionis"): parchment panel with one row per unit role. */
public final class RecruitmentScreen extends Screen {
    private static final int W = 372, ROW = 30, HEADER = 44, INFO = 30;
    private static final int BORDER = 0xFF3B2414, GOLD = 0xFFC9A43A, PARCHMENT = 0xFFEFE2C0, PARCHMENT_DARK = 0xFFE2D1A6,
            CRIMSON = 0xFF7A1712, INK = 0x3B2414, MUTED = 0x7A6446, RED = 0xA01E14, GREEN = 0x2E6B1F;

    private CompoundTag data;
    private int left, top, height;

    private RecruitmentScreen(CompoundTag data) {
        super(Component.translatable("rebuildrome.recruit.title"));
        this.data = data;
    }

    /** Opens the menu, or refreshes it in place if it is already open. */
    public static void show(CompoundTag data) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof RecruitmentScreen open) {
            open.data = data;
            open.rebuildWidgets();
        } else {
            mc.setScreen(new RecruitmentScreen(data));
        }
    }

    private ListTag units() {
        return data.getList("units", Tag.TAG_COMPOUND);
    }

    @Override
    protected void init() {
        height = HEADER + INFO + units().size() * ROW + 12;
        left = (width - W) / 2;
        top = Math.max(4, (super.height - height) / 2);
        BlockPos board = BlockPos.of(data.getLong("board"));
        for (int i = 0; i < units().size(); i++) {
            CompoundTag u = units().getCompound(i);
            String status = u.getString("status");
            int y = top + HEADER + INFO + i * ROW;
            Button b = Button.builder(status.equals("OK") || status.equals("COST") ? Component.translatable("rebuildrome.recruit.button") : shortReason(u),
                            btn -> PacketDistributor.sendToServer(new RecruitmentNetwork.Recruit(board, u.getString("id"))))
                    .bounds(left + W - 92, y + 5, 84, 20).build();
            b.active = status.equals("OK");
            if (!b.active) b.setTooltip(Tooltip.create(reason(u)));
            addRenderableWidget(b);
        }
    }

    /** Label of a locked button: what is missing, in two or three words. */
    private Component shortReason(CompoundTag u) {
        return switch (u.getString("status")) {
            case "CITY_TIER" -> Component.translatable("rebuildrome.recruit.short_tier", Component.translatable(u.getString("needTier") + ".short"));
            case "BARRACKS" -> Component.translatable("rebuildrome.recruit.short_barracks", u.getInt("needBarracks"));
            case "ARMY_LIMIT" -> Component.translatable("rebuildrome.recruit.short_army");
            default -> Component.translatable("rebuildrome.recruit.button");
        };
    }

    private Component reason(CompoundTag u) {
        return switch (u.getString("status")) {
            case "CITY_TIER" -> Component.translatable("rebuildrome.recruit.need_tier", Component.translatable(u.getString("needTier")));
            case "BARRACKS" -> Component.translatable("rebuildrome.recruit.need_barracks", u.getInt("needBarracks"));
            case "ARMY_LIMIT" -> Component.translatable("rebuildrome.recruit.status.army_limit");
            case "COST" -> Component.translatable("rebuildrome.recruit.status.cost");
            default -> Component.empty();
        };
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(g, mouseX, mouseY, partialTick);
        // frame: dark wood, gold inlay, parchment
        g.fill(left - 4, top - 4, left + W + 4, top + height + 4, BORDER);
        g.fill(left - 2, top - 2, left + W + 2, top + height + 2, GOLD);
        g.fill(left, top, left + W, top + height, PARCHMENT);
        // header band
        g.fill(left, top, left + W, top + HEADER - 6, CRIMSON);
        g.fill(left, top + HEADER - 6, left + W, top + HEADER - 5, GOLD);
        // alternating rows
        for (int i = 0; i < units().size(); i++) {
            int y = top + HEADER + INFO + i * ROW;
            if (i % 2 == 0) g.fill(left + 4, y, left + W - 4, y + ROW, PARCHMENT_DARK);
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        var font = this.font;
        g.drawCenteredString(font, Component.translatable("rebuildrome.recruit.title").withStyle(ChatFormatting.BOLD), left + W / 2, top + 7, 0xFFE8C766);
        g.drawCenteredString(font, Component.literal(data.getString("colony")).append(" · ").append(Component.translatable(data.getString("tier"))),
                left + W / 2, top + 21, 0xFFF3E6C4);

        int iy = top + HEADER;
        Component army = Component.translatable("rebuildrome.recruit.army", data.getInt("army"), data.getInt("armyLimit"));
        Component money = Component.translatable("rebuildrome.recruit.denarii", data.getInt("denarii"));
        Component barracks = Component.translatable("rebuildrome.recruit.barracks", data.getInt("barracks"));
        g.drawString(font, army, left + 8, iy, INK, false);
        g.drawString(font, money, left + 8 + font.width(army) + 14, iy, INK, false);
        g.drawString(font, barracks, left + W - 8 - font.width(barracks), iy, INK, false);
        if (!data.getString("next").isEmpty()) {
            Component next = Component.translatable("rebuildrome.recruit.next", Component.translatable(data.getString("next")),
                    data.getInt("nextCitizens"), data.getInt("nextTownHall"), data.getInt("citizens"));
            g.drawString(font, next, left + 8, iy + 12, MUTED, false);
        }

        for (int i = 0; i < units().size(); i++) {
            CompoundTag u = units().getCompound(i);
            int y = top + HEADER + INFO + i * ROW;
            boolean ok = u.getString("status").equals("OK");
            g.renderItem(stack(u.getString("icon")), left + 8, y + 7);
            if (!u.getString("weapon").isEmpty()) g.renderItem(stack(u.getString("weapon")), left + 26, y + 7);
            g.drawString(font, Component.translatable("rebuildrome.unit." + u.getString("id")).withStyle(ChatFormatting.BOLD),
                    left + 46, y + 5, ok ? INK : MUTED, false);
            g.drawString(font, Component.translatable("rebuildrome.role." + u.getString("role")), left + 46, y + 17, MUTED, false);
            // costs: denarius + goods; red when the colony and you together have too little
            int x = left + 146;
            x = cost(g, "rebuildrome:denarius", u.getInt("denarii"), data.getInt("denarii"), x, y + 7, mouseX, mouseY);
            for (Tag t : u.getList("items", Tag.TAG_COMPOUND)) {
                CompoundTag it = (CompoundTag) t;
                x = cost(g, it.getString("id"), it.getInt("count"), it.getInt("have"), x, y + 7, mouseX, mouseY);
            }
        }
    }

    private int cost(GuiGraphics g, String id, int need, int have, int x, int y, int mouseX, int mouseY) {
        if (need <= 0) return x;
        ItemStack st = stack(id);
        g.renderItem(st, x, y);
        String n = String.valueOf(need);
        g.drawString(font, n, x + 17, y + 5, have >= need ? GREEN : RED, false);
        int w = 17 + font.width(n) + 6;
        if (mouseX >= x && mouseX < x + 16 && mouseY >= y && mouseY < y + 16) {
            g.renderTooltip(font, Component.translatable("rebuildrome.recruit.cost_tooltip", st.getHoverName(), need, have), mouseX, mouseY);
        }
        return x + w;
    }

    private static ItemStack stack(String id) {
        return BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(id)).map(i -> i.getDefaultInstance()).orElse(ItemStack.EMPTY);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
