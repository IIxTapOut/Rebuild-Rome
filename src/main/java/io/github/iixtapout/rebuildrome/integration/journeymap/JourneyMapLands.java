package io.github.iixtapout.rebuildrome.integration.journeymap;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.mare.MareLands;
import journeymap.api.v2.client.display.Context;
import journeymap.api.v2.client.display.MarkerOverlay;
import journeymap.api.v2.client.model.MapImage;
import journeymap.api.v2.client.model.TextProperties;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.List;

/** The names of the seas, rivers and mountains of the drawn world on JourneyMap's big map, as on an old map: only letters, no symbol, over unexplored parts too. */
final class JourneyMapLands {
    private JourneyMapLands() {}

    private static final List<MarkerOverlay> SHOWN = new ArrayList<>();
    private static boolean drawn;

    static void redraw(boolean mare) {
        var api = RRJourneyMapPlugin.api;
        if (api == null || mare == drawn) return;
        SHOWN.forEach(api::remove);
        SHOWN.clear();
        drawn = mare;
        if (!mare) return;
        try {
            for (MareLands.Land l : MareLands.get().all) {
                if (l.weight() < 2) continue;
                int colour = switch (l.kind()) { case "sea" -> 0xA9D2FF; case "river", "lake" -> 0x9FE0FF; case "mountain" -> 0xF0DDBE; case "volcano" -> 0xFF9C6A; case "rock", "gorge" -> 0xF0DDBE; default -> 0xF6EFB4; };
                float size = l.weight() == 3 ? l.kind().equals("sea") ? 1.9f : 1.5f : l.kind().equals("sea") ? 1.3f : 1.1f;
                for (int i : l.labels()) {
                    MapImage none = new MapImage(ResourceLocation.fromNamespaceAndPath(RebuildRome.MOD_ID, "textures/map/blank.png"), 4, 4).setDisplayWidth(4).setDisplayHeight(4).centerAnchors();
                    MarkerOverlay o = new MarkerOverlay(RebuildRome.MOD_ID, new BlockPos(l.at()[2 * i], 64, l.at()[2 * i + 1]), none);
                    TextProperties text = new TextProperties().setColor(colour).setOpacity(1).setBackgroundOpacity(0).setScale(size).setFontShadow(true).setActiveUIs(Context.UI.Fullscreen);
                    if (l.weight() == 2) text.setMinZoom(NEAR);
                    o.setDimension(Level.OVERWORLD).setOverlayGroupName("lands").setLabel(I18n.get(l.key())).setTitle(l.latin()).setActiveUIs(Context.UI.Fullscreen).setDisplayOrder(l.weight() == 3 ? 40 : 30).setTextProperties(text);
                    api.show(o);
                    SHOWN.add(o);
                }
            }
            RebuildRome.LOGGER.info("JourneyMap: {} names of the land", SHOWN.size());
        } catch (Throwable t) {
            RebuildRome.LOGGER.warn("JourneyMap names of the land failed: {}", t.toString());
        }
    }

    /** From this zoom on the lesser names are shown. */
    private static final int NEAR = 64;
}
