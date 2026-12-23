package io.github.iixtapout.rebuildrome.client.tactics;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;

/** Small plate at the left edge while the player's soldiers stand in formation: tactic, men, order. */
public final class FormationHud {
    private FormationHud() {}

    /** Foot soldiers and riders. */
    private static final CompoundTag[] DATA = {new CompoundTag(), new CompoundTag()};
    private static final long[] RECEIVED = new long[2];

    public static void update(CompoundTag tag) {
        if (tag.isEmpty()) { DATA[0] = DATA[1] = tag; return; }        // a formation that is still there reports again at once
        int i = tag.getBoolean("mounted") ? 1 : 0;
        DATA[i] = tag;
        RECEIVED[i] = System.currentTimeMillis();
    }

    public static void render(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || mc.player == null) return;
        int y = g.guiHeight() / 2 - 16;
        for (int i = 0; i < 2; i++) if (!DATA[i].isEmpty() && System.currentTimeMillis() - RECEIVED[i] < 3000) { plate(g, mc, DATA[i], y); y += 38; }
    }

    private static void plate(GuiGraphics g, Minecraft mc, CompoundTag data, int y) {
        Component name = Component.translatable("rebuildrome.tactic." + data.getString("tactic") + (data.getBoolean("mounted") ? ".riders" : ""));
        Component line = Component.translatable("rebuildrome.tactics.hud", data.getInt("men"), Component.translatable("rebuildrome.tactics.mode." + data.getString("mode")));
        int w = Math.max(96, Math.max(mc.font.width(name), mc.font.width(line)) + 30), h = 32, x = 4;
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
