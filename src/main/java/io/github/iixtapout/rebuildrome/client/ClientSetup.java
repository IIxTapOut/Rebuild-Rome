package io.github.iixtapout.rebuildrome.client;

import io.github.iixtapout.rebuildrome.core.RRRegistries;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** Client-only registrations (only touched on the physical client). */
public final class ClientSetup {
    private ClientSetup() {}

    public static void register(IEventBus modBus, net.neoforged.fml.ModContainer container) {
        container.registerExtensionPoint(net.neoforged.neoforge.client.gui.IConfigScreenFactory.class, (mod, before) -> new SettingsScreen(before));
        modBus.addListener(ClientSetup::renderers);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(CityOutlines::render);
        io.github.iixtapout.rebuildrome.client.tactics.TacticsClient.register(modBus);
    }

    private static void renderers(EntityRenderersEvent.RegisterRenderers e) {
        e.registerEntityRenderer(RRRegistries.PILUM_ENTITY.get(), PilumRenderer::new);
    }
}
