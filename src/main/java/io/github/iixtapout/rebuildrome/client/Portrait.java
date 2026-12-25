package io.github.iixtapout.rebuildrome.client;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.math.Axis;
import io.github.iixtapout.rebuildrome.core.RRRegistries;
import io.github.iixtapout.rebuildrome.life.Townsman;
import io.github.iixtapout.rebuildrome.rome.figures.Figure;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

/** Pictures of the people of Rome for the menus: they stand there and turn a little towards the mouse. */
final class Portrait {
    private final Townsman[] models = new Townsman[Figure.values().length];

    private Townsman model(Figure f) {
        Townsman t = models[f.ordinal()];
        if (t == null) {
            t = models[f.ordinal()] = RRRegistries.TOWNSMAN.get().create(Minecraft.getInstance().level);
            t.look(f.wardrobe, f.face, 0);
        }
        return t;
    }

    /** From head to foot; (x, y) is where he stands. */
    void body(GuiGraphics g, Figure f, int x, int y, float scale, int mx) { draw(g, f, x, y, scale, Math.clamp((mx - x) / 60f, -1, 1) * 28, 1); }

    /** Head and shoulders. */
    void head(GuiGraphics g, Figure f, int x, int y, float light) {
        g.enableScissor(x - 10, y - 21, x + 10, y + 7);
        draw(g, f, x, y + 32, 27, 14, light);
        g.disableScissor();
    }

    private void draw(GuiGraphics g, Figure f, int x, int y, float scale, float turn, float light) {
        Townsman t = model(f);
        g.pose().pushPose();
        g.pose().translate(x, y, 60);
        g.pose().scale(scale, scale, -scale);
        g.pose().mulPose(Axis.ZP.rotationDegrees(180));
        t.setYRot(180 + turn);
        t.yRotO = 180 + turn;
        t.face(180 + turn * 1.5f);
        Lighting.setupForEntityInInventory();
        var d = Minecraft.getInstance().getEntityRenderDispatcher();
        d.setRenderShadow(false);
        if (light < 1) RenderSystem.setShaderColor(light, light, light, 1);
        d.render(t, 0, 0, 0, 0, 1, g.pose(), g.bufferSource(), 0xF000F0);
        g.flush();
        RenderSystem.setShaderColor(1, 1, 1, 1);
        d.setRenderShadow(true);
        Lighting.setupFor3DItems();
        g.pose().popPose();
    }
}
