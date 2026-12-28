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
        modBus.addListener(ClientSetup::layers);
        modBus.addListener(io.github.iixtapout.rebuildrome.client.legend.LegendArmorModel::layers);
        modBus.addListener(io.github.iixtapout.rebuildrome.client.legend.LegendArmorModel::extensions);
        modBus.addListener(io.github.iixtapout.rebuildrome.client.legend.LegendModels::register);
        modBus.addListener(io.github.iixtapout.rebuildrome.client.legend.LegendModels::baked);
        modBus.addListener((EntityRenderersEvent.AddLayers e) -> io.github.iixtapout.rebuildrome.client.elephant.HowdahLayer.attach(e));
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(CityOutlines::render);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(SmokeColumns::render);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(MenuFit::onFrame);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(FreePlacer::onClick);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(FreePlacer::onKey);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(FreePlacer::onWheel);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(FreePlacer::onRender);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(FreePlacer::onHud);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.client.event.RenderHandEvent e) -> {      // both hands on the reins
            var p = net.minecraft.client.Minecraft.getInstance().player;
            if (p != null && p.getVehicle() instanceof io.github.iixtapout.rebuildrome.rome.race.Chariot) e.setCanceled(true);
        });
        io.github.iixtapout.rebuildrome.client.tactics.TacticsClient.register(modBus);
        io.github.iixtapout.rebuildrome.client.music.TownMusic.register();
        if (net.neoforged.fml.ModList.get().isLoaded("iris")) io.github.iixtapout.rebuildrome.integration.iris.ShaderKeys.register();
    }

    private static void renderers(EntityRenderersEvent.RegisterRenderers e) {
        e.registerEntityRenderer(RRRegistries.PILUM_ENTITY.get(), PilumRenderer::new);
        e.registerEntityRenderer(RRRegistries.TOWNSMAN.get(), io.github.iixtapout.rebuildrome.client.life.TownsmanRenderer::new);
        e.registerEntityRenderer(RRRegistries.CHARIOT.get(), io.github.iixtapout.rebuildrome.client.stage.ChariotRenderer::new);
        e.registerEntityRenderer(RRRegistries.CARRIAGE.get(), io.github.iixtapout.rebuildrome.client.stage.CarriageRenderer::new);
        e.registerEntityRenderer(RRRegistries.SHIP.get(), io.github.iixtapout.rebuildrome.client.stage.ShipRenderer::new);
        e.registerEntityRenderer(RRRegistries.AUDIENCE.get(), io.github.iixtapout.rebuildrome.client.stage.AudienceRenderer::new);
        e.registerEntityRenderer(net.minecraft.world.entity.EntityType.WANDERING_TRADER, io.github.iixtapout.rebuildrome.client.people.MerchantRenderer::new);
        io.github.iixtapout.rebuildrome.integration.recruits.client.SoldierRenderer.register(e);
    }

    private static void layers(EntityRenderersEvent.RegisterLayerDefinitions e) {
        io.github.iixtapout.rebuildrome.client.elephant.HowdahLayer.layers(e);
        e.registerLayerDefinition(io.github.iixtapout.rebuildrome.client.people.PersonLooks.LAYER, io.github.iixtapout.rebuildrome.client.people.PersonModel::layer);
        e.registerLayerDefinition(io.github.iixtapout.rebuildrome.client.stage.ChariotRenderer.LAYER, io.github.iixtapout.rebuildrome.client.stage.ChariotRenderer::layer);
        e.registerLayerDefinition(io.github.iixtapout.rebuildrome.client.stage.CarriageRenderer.LAYER, io.github.iixtapout.rebuildrome.client.stage.CarriageRenderer::layer);
        e.registerLayerDefinition(io.github.iixtapout.rebuildrome.client.life.TownsmanRenderer.WIDE, () -> io.github.iixtapout.rebuildrome.client.life.TownsmanModel.layer(false));
        e.registerLayerDefinition(io.github.iixtapout.rebuildrome.client.life.TownsmanRenderer.SLIM, () -> io.github.iixtapout.rebuildrome.client.life.TownsmanModel.layer(true));
    }
}
