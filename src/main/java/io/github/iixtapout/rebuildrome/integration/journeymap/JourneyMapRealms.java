package io.github.iixtapout.rebuildrome.integration.journeymap;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.client.MapMarkers;
import journeymap.api.v2.client.display.Context;
import journeymap.api.v2.client.display.PolygonOverlay;
import journeymap.api.v2.client.model.MapPolygon;
import journeymap.api.v2.client.model.ShapeProperties;
import journeymap.api.v2.client.model.TextProperties;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;

/**
 * The realms on JourneyMap's big map: soft patches of colour with a name, over unexplored land too. Three layers, one within the other,
 * so that the colour fades towards the border: nobody knows it exactly. The small map stays clear.
 */
final class JourneyMapRealms {
    private JourneyMapRealms() {}

    private static final double[] LAYERS = {1.0, 0.85, 0.68};
    private static final List<PolygonOverlay> SHOWN = new ArrayList<>();
    private static List<MapMarkers.Realm> drawn = List.of();

    /** Land inside the outline, in blocks. */
    private static double size(MapMarkers.Realm r) {
        double a = 0;
        for (int i = 0, n = r.xs().size(); i < n; i++) a += r.xs().get(i) * (double) r.zs().get((i + 1) % n) - r.xs().get((i + 1) % n) * (double) r.zs().get(i);
        return Math.abs(a) / 2;
    }

    static void redraw(List<MapMarkers.Realm> realms) {
        var api = RRJourneyMapPlugin.api;
        if (api == null || realms.equals(drawn)) return;
        SHOWN.forEach(api::remove);
        SHOWN.clear();
        try {
            for (MapMarkers.Realm r : realms) {
                ResourceKey<net.minecraft.world.level.Level> dim = ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse(r.dim()));
                boolean named = true;                                         // a people that lives in many places is named where it has most land, and not on every island
                for (MapMarkers.Realm o : realms) if (o != r && o.culture().equals(r.culture()))
                    named &= size(o) * 0.4 < size(r) && (Math.hypot(o.x() - r.x(), o.z() - r.z()) > 1600 || size(o) < size(r) || size(o) == size(r) && realms.indexOf(o) > realms.indexOf(r));
                String name = named ? I18n.get("rebuildrome.realm." + r.culture()) : "";
                for (int k = 0; k < LAYERS.length; k++) {
                    List<BlockPos> line = new ArrayList<>();
                    for (int i = 0; i < r.xs().size(); i++)
                        line.add(new BlockPos((int) (r.x() + (r.xs().get(i) - r.x()) * LAYERS[k]), 64, (int) (r.z() + (r.zs().get(i) - r.z()) * LAYERS[k])));
                    boolean rim = k == 0, middle = k == LAYERS.length - 1;
                    PolygonOverlay o = new PolygonOverlay(RebuildRome.MOD_ID, dim, new ShapeProperties().setFillColor(r.color()).setFillOpacity(0.13f)
                            .setStrokeColor(r.color()).setStrokeOpacity(rim ? 0.55f : 0f).setStrokeWidth(rim ? 1.5f : 0.1f), new MapPolygon(line));
                    o.setOverlayGroupName("realms").setActiveUIs(Context.UI.Fullscreen).setDisplayOrder(k);
                    if (middle && named) o.setLabel(name).setTextProperties(new TextProperties().setColor(0xFFFFFF).setOpacity(1f).setBackgroundColor(0x101010).setBackgroundOpacity(0.55f)
                            .setScale(1.6f).setFontShadow(true).setActiveUIs(Context.UI.Fullscreen));
                    api.show(o);
                    SHOWN.add(o);
                }
            }
            drawn = realms;
            RebuildRome.LOGGER.info("JourneyMap: {} realms", realms.size());
        } catch (Throwable t) {
            RebuildRome.LOGGER.warn("JourneyMap realms failed: {}", t.toString());
        }
    }
}
