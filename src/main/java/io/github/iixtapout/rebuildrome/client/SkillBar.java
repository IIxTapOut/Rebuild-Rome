package io.github.iixtapout.rebuildrome.client;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;

/** The active skills beside the hotbar: icon, key, and a shade that sinks while the skill rests. */
public final class SkillBar {
    private SkillBar() {}

    private record Slot(ItemStack icon, long readyAt, int all) {}

    private static final List<Slot> SLOTS = new ArrayList<>();

    public static void update(CompoundTag data) {
        SLOTS.clear();
        long now = clock();
        ListTag list = data.getList("slots", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag t = list.getCompound(i);
            SLOTS.add(t.getString("id").isEmpty() ? null : new Slot(BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(t.getString("icon"))).map(ItemStack::new)
                    .orElseGet(() -> new ItemStack(Items.BOOK)), now + t.getInt("left"), t.getInt("all")));
        }
    }

    private static long clock() {
        var level = Minecraft.getInstance().level;
        return level == null ? 0 : level.getGameTime();
    }

    public static void render(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || mc.player == null || mc.player.isSpectator()) return;
        int n = (int) SLOTS.stream().filter(java.util.Objects::nonNull).count();
        if (n == 0) return;
        int x = Math.min(g.guiWidth() / 2 + 91 + 26, g.guiWidth() - n * 22 - 2), y = g.guiHeight() - 22;
        for (int i = 0; i < SLOTS.size(); i++) {
            Slot s = SLOTS.get(i);
            if (s == null) continue;
            float left = Math.max(0, s.readyAt - clock() - delta.getGameTimeDeltaPartialTick(false));
            g.fill(x, y, x + 20, y + 20, 0xFF3B2414);
            g.fill(x + 1, y + 1, x + 19, y + 19, left > 0 ? 0xFF6E5A3C : 0xFFC9A43A);
            g.fill(x + 2, y + 2, x + 18, y + 18, 0xE07A1712);
            g.renderItem(s.icon, x + 2, y + 2);
            g.pose().pushPose();
            g.pose().translate(0, 0, 200);
            if (left > 0) {
                int h = (int) Math.ceil(16 * Math.min(1, left / Math.max(1, s.all)));
                g.fill(x + 2, y + 18 - h, x + 18, y + 18, 0xB0000000);
                String sec = Integer.toString((int) Math.ceil(left / 20));
                g.drawString(mc.font, sec, x + 10 - mc.font.width(sec) / 2, y + 6, 0xFFFFFFFF, true);
            }
            String key = io.github.iixtapout.rebuildrome.client.tactics.TacticsClient.ACTIVE[i].getTranslatedKeyMessage().getString();
            if (key.length() > 3) key = key.substring(0, 3);
            g.pose().translate(x + 19 - mc.font.width(key) * 0.6f, y - 3, 0);
            g.pose().scale(0.6f, 0.6f, 1);
            g.drawString(mc.font, key, 0, 0, 0xFFFFE27A, true);
            g.pose().popPose();
            x += 22;
        }
    }
}
