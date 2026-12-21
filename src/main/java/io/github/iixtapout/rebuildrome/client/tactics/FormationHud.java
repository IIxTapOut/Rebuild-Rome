package io.github.iixtapout.rebuildrome.client.tactics;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;

/** Small plate at the left edge while the player's soldiers stand in formation: tactic, men, order. */
public final class FormationHud {
    private FormationHud() {}

    private static CompoundTag data = new CompoundTag();
    private static long received;

    public static void update(CompoundTag tag) {
        data = tag;
        received = System.currentTimeMillis();
    }

    public static void render(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (data.isEmpty() || mc.options.hideGui || mc.player == null || System.currentTimeMillis() - received > 3000) return;
        Component name = Component.translatable("rebuildrome.tactic." + data.getString("tactic"));
        Component line = Component.translatable("rebuildrome.tactics.hud", data.getInt("men"), Component.translatable("rebuildrome.tactics.mode." + data.getString("mode")));
        int w = Math.max(96, Math.max(mc.font.width(name), mc.font.width(line)) + 30), h = 32, x = 4, y = g.guiHeight() / 2 - h / 2;
        g.fill(x - 1, y - 1, x + w + 1, y + h + 1, 0xFFC9A43A);
        g.fill(x, y, x + w, y + h, 0xE07A1712);
        g.renderItem(TacticIcons.of(data.getString("tactic")), x + 4, y + 5);
        g.drawString(mc.font, name, x + 25, y + 4, 0xFFE8C766, true);
        g.drawString(mc.font, line, x + 25, y + 14, 0xFFF3E6C4, false);
        // order: how many men stand in their places
        float c = data.getFloat("cohesion");
        g.fill(x + 4, y + 25, x + w - 4, y + 29, 0xFF3B2414);
        g.fill(x + 5, y + 26, x + 5 + (int) ((w - 10) * c), y + 28, c >= 0.8f ? 0xFF6FA84F : c >= 0.4f ? 0xFFC9A43A : 0xFFD0502E);
    }
}
