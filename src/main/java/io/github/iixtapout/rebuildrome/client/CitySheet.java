package io.github.iixtapout.rebuildrome.client;

import com.mojang.blaze3d.platform.NativeImage;
import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.city.CityNetwork;
import io.github.iixtapout.rebuildrome.city.plan.CityPlan;
import io.github.iixtapout.rebuildrome.city.plan.Street;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;

import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.util.zip.GZIPInputStream;

/** The plan as the client knows it: the drawing (one pixel per column) and the lots; also used for the outlines in the world. */
public final class CitySheet {
    static final ResourceLocation MAP = ResourceLocation.fromNamespaceAndPath(RebuildRome.MOD_ID, "city_plan_map");
    static CitySheet current;

    final BlockPos groma;
    final int x0, z0;
    final CityPlan plan;

    private CitySheet(BlockPos groma, int x0, int z0, CityPlan plan) {
        this.groma = groma;
        this.x0 = x0;
        this.z0 = z0;
        this.plan = plan;
    }

    public static void receive(CityNetwork.Sheet s) {
        try (DataInputStream in = new DataInputStream(new GZIPInputStream(new ByteArrayInputStream(s.plan())));
             DataInputStream land = new DataInputStream(new GZIPInputStream(new ByteArrayInputStream(s.ground())))) {
            CityPlan p = CityPlan.read(in);
            short[] ground = new short[p.w * p.d];
            for (int i = 0; i < ground.length; i++) ground[i] = land.readShort();
            current = new CitySheet(s.groma(), s.x0(), s.z0(), p);
            Minecraft.getInstance().getTextureManager().register(MAP, new DynamicTexture(draw(p, ground)));
        } catch (IOException e) {
            RebuildRome.LOGGER.error("City plan could not be read", e);
        }
    }

    /** Like an old map: parchment for the land, darker with height, contour lines every four blocks, ink for streets and wall. */
    private static NativeImage draw(CityPlan p, short[] ground) {
        NativeImage img = new NativeImage(p.w, p.d, false);
        for (int z = 0; z < p.d; z++)
            for (int x = 0; x < p.w; x++) {
                int i = z * p.w + x, h = ground[i], c;
                if (p.use[i] == CityPlan.WALL) c = 0x6B2A1E;
                else if (p.streetKind[i] >= 0) c = p.streetKind[i] == Street.Kind.MAIN.ordinal() ? 0x5B4A3A : p.streetKind[i] == Street.Kind.OUTSIDE.ordinal() ? 0xA88C5E : 0x85705A;
                else if (h == Short.MIN_VALUE) c = 0x8FB3BE;
                else {
                    int r = x + 1 < p.w && ground[i + 1] != Short.MIN_VALUE ? ground[i + 1] : h, b = z + 1 < p.d && ground[i + p.w] != Short.MIN_VALUE ? ground[i + p.w] : h;
                    boolean line = Math.floorDiv(h, 4) != Math.floorDiv(r, 4) || Math.floorDiv(h, 4) != Math.floorDiv(b, 4);
                    double light = 1 + 0.035 * Math.clamp((r - h) + (b - h), -4, 4), tone = 1 - Math.clamp((h - 62) / 260.0, 0, 0.35);
                    if (line) light -= 0.09;
                    boolean in = p.inside[i];
                    c = rgb((in ? 0xEE : 0xDF) * light * tone, (in ? 0xE0 : 0xCF) * light * tone, (in ? 0xBB : 0xA4) * light * tone);
                }
                img.setPixelRGBA(x, z, 0xFF000000 | (c & 0xFF) << 16 | c & 0xFF00 | c >> 16 & 0xFF);
            }
        return img;
    }

    private static int rgb(double r, double g, double b) {
        return Math.clamp((int) r, 0, 255) << 16 | Math.clamp((int) g, 0, 255) << 8 | Math.clamp((int) b, 0, 255);
    }
}
