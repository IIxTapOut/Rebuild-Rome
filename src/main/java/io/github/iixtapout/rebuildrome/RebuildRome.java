package io.github.iixtapout.rebuildrome;

import com.mojang.logging.LogUtils;
import io.github.iixtapout.rebuildrome.core.RRConfig;
import io.github.iixtapout.rebuildrome.culture.CultureRegistry;
import io.github.iixtapout.rebuildrome.integration.Integrations;
import io.github.iixtapout.rebuildrome.settlement.build.PlacementQueue;
import io.github.iixtapout.rebuildrome.settlement.plan.BlueprintPoolRegistry;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import org.slf4j.Logger;

/**
 * Mod entry point. Only wires modules together – no game logic lives here.
 * See docs/ARCHITEKTUR.md for the module layout.
 */
@Mod(RebuildRome.MOD_ID)
public final class RebuildRome {
    public static final String MOD_ID = "rebuildrome";
    public static final Logger LOGGER = LogUtils.getLogger();

    public RebuildRome(IEventBus modBus, ModContainer container) {
        container.registerConfig(ModConfig.Type.COMMON, RRConfig.SPEC);
        container.registerConfig(ModConfig.Type.CLIENT, io.github.iixtapout.rebuildrome.core.RRClientConfig.SPEC);
        io.github.iixtapout.rebuildrome.core.RRRegistries.register(modBus);
        modBus.addListener(io.github.iixtapout.rebuildrome.military.recruit.RecruitmentNetwork::register);
        modBus.addListener(io.github.iixtapout.rebuildrome.map.MapNetwork::register);

        modBus.addListener(io.github.iixtapout.rebuildrome.military.tactics.TacticsNetwork::register);
        modBus.addListener(io.github.iixtapout.rebuildrome.skill.SkillNetwork::register);
        modBus.addListener(io.github.iixtapout.rebuildrome.retinue.RetinueNetwork::register);
        modBus.addListener(io.github.iixtapout.rebuildrome.trade.market.MarketNetwork::register);
        modBus.addListener(io.github.iixtapout.rebuildrome.capital.CapitalNetwork::register);
        modBus.addListener(io.github.iixtapout.rebuildrome.senate.SenateNetwork::register);
        modBus.addListener(io.github.iixtapout.rebuildrome.domus.DomusNetwork::register);
        modBus.addListener(io.github.iixtapout.rebuildrome.rome.life.RomeNetwork::register);
        modBus.addListener(io.github.iixtapout.rebuildrome.arena.ArenaNetwork::register);
        modBus.addListener(io.github.iixtapout.rebuildrome.city.CityNetwork::register);
        modBus.addListener(io.github.iixtapout.rebuildrome.music.MusicNetwork::register);

        modBus.addListener(this::onCommonSetup);
        if (net.neoforged.fml.loading.FMLEnvironment.dist.isClient()) {
            io.github.iixtapout.rebuildrome.client.dev.ClientAutotest.init();
            io.github.iixtapout.rebuildrome.client.ClientSetup.register(modBus, container);
        }
        NeoForge.EVENT_BUS.addListener(this::onAddReloadListeners);
        io.github.iixtapout.rebuildrome.retinue.RetinueCombat.register(NeoForge.EVENT_BUS);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.military.veteran.VeteranService::onIncoming);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.military.training.TrainingService::onServerTick);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.military.training.TrainingService::onIncoming);
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.server.ServerStoppedEvent e) -> io.github.iixtapout.rebuildrome.military.training.TrainingService.clear());
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.military.veteran.VeteranService::onDeath);
        NeoForge.EVENT_BUS.addListener(PlacementQueue::onServerTick);
        NeoForge.EVENT_BUS.addListener(PlacementQueue::onServerStopped);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.city.CityService::onServerTick);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.military.recruit.AuxiliaService::onServerTick);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.arena.ArenaService::onServerTick);
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.HIGH, io.github.iixtapout.rebuildrome.arena.ArenaService::onInteract);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.arena.ArenaService::onJoin);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.arena.ArenaService::onStopping);
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.HIGHEST, io.github.iixtapout.rebuildrome.arena.ArenaService::onIncoming);
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.LOWEST, io.github.iixtapout.rebuildrome.arena.ArenaService::onDamage);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.city.CityService::onServerStopped);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.life.LifeService::onServerTick);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.life.LifeService::onServerStopped);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.life.LifeService::onJoin);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.rome.desk.DeskService::onUse);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.rome.travel.CarriageService::onServerTick);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.diplomacy.province.ProvinceService::onServerTick);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.rome.places.PlaceService::onServerTick);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.rome.places.PlaceService::onServerStopped);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.rome.experts.ExpertService::onServerTick);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.rome.travel.CarriageService::onServerStopped);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.music.MusicService::onServerTick);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.music.MusicService::onLogin);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.music.MusicService::onServerStopped);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.capital.CapitalService::onSpawn);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.military.patrol.Patrols::onHurt);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.military.patrol.Patrols::onDamage);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.rome.life.RomeDays::onServerTick);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.rome.life.RomeDays::onStopping);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.rome.life.RomeDays::onJoin);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.people.People::onJoin);
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.LOWEST, io.github.iixtapout.rebuildrome.people.People::onServerTick);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.settlement.gen.SettlementSpawner::onServerTick);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.settlement.gen.SettlementSpawner::onServerStopped);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.settlement.build.LightCare::onSent);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.settlement.build.LightCare::onServerTick);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.settlement.build.LightCare::onServerStopped);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.capital.CapitalService::onServerTick);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.rome.RomeStart::onCreateSpawn);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.rome.RomeService::onServerTick);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.rome.RomeService::onServerStopped);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.rome.RomeService::onPlace);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.senate.SenateService::onDeath);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.senate.RomeWelcome::onLogin);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.capital.CapitalService::onServerStopped);
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.HIGH, io.github.iixtapout.rebuildrome.capital.RulerService::onInteract);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.capital.CapitalLoot::onOpen);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.palace.ThroneService::onUse);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.palace.ThroneService::onWake);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.domus.DomusService::onWake);
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.HIGH, io.github.iixtapout.rebuildrome.domus.DomusService::onInteract);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.palace.ThroneService::onServerTick);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.palace.ThroneService::onServerStopped);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.military.Duty::onServerTick);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.empire.CityTierService::onServerTick);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.monument.MonumentService::onServerTick);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.monument.HouseService::onServerTick);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.map.MapService::onServerTick);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.bandits.BanditService::onServerTick);
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.LOW, io.github.iixtapout.rebuildrome.captive.CaptiveService::onDeath);
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.HIGHEST, io.github.iixtapout.rebuildrome.captive.CaptiveService::onDrops);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.captive.CaptiveService::onJoin);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.captive.CaptiveService::onServerTick);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.scout.ScoutService::onServerTick);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.hunt.HuntService::onServerTick);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.hunt.HuntService::onDeath);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.hunt.HuntService::onDrops);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.tomb.TombService::onServerTick);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.tomb.TombService::onServerStopped);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.tomb.TombService::onOpen);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.tomb.TombService::onDrops);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.tomb.LegendPowers::onDamage);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.tomb.Legend::onModifiers);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.tomb.LegendPowers::onDamaged);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.tomb.LegendPowers::onDeath);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.tomb.LegendPowers::onBlock);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.tomb.LegendPowers::onTick);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.tomb.LegendPowers::onLogout);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.military.raid.RaidService::onServerTick);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.trade.caravan.CaravanService::onServerTick);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.road.RoadService::onServerTick);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.military.field.CastraService::onServerTick);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.military.field.TriumphService::onServerTick);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.military.field.AquilaItem::onDeath);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.military.combat.UnitAbilities::onIncomingDamage);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.military.combat.UnitAbilities::onServerTick);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.military.combat.UnitAbilities::onDeath);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.military.tactics.FormationService::onServerTick);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.military.tactics.FormationService::onDeath);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.military.cavalry.RiderService::onServerTick);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.military.cavalry.RiderService::onDeath);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.military.elephant.WarElephants::onServerTick);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.military.elephant.WarElephants::onIncomingDamage);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.military.elephant.WarElephants::onDamage);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.military.elephant.WarElephants::onDeath);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.military.elephant.WarElephants::onInteract);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.military.campaign.CampaignService::onServerTick);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.military.campaign.CampaignService::onJoin);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.military.campaign.CampaignService::onDeath);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.trade.caravan.CaravanService::onDeath);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.quest.QuestService::onServerTick);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.bandits.BanditService::onDrops);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.empire.OfficeService::onNameFormat);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.empire.OfficeService::onTabName);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.map.MapService::onLogin);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.map.MapService::onDimension);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.military.recruit.RecruitmentService::onDeath);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.military.recruit.Annona::onServerTick);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.military.recruit.Recovery::onServerTick);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.military.recruit.Recovery::onDamage);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.settlement.SettlementGrowthService::onServerTick);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.settlement.SettlementService::onServerTick);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.diplomacy.DiplomacyService::onServerTick);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.trade.SettlementMarket::onInteract);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.diplomacy.ConquestService::onServerTick);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.trade.SettlementMarket::onTrade);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.core.RRCommands::register);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.trade.MintService::onServerTick);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.military.ArcherPost::onEntityTick);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.military.recruit.Stipendium::onServerTick);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.industry.IndustryService::onServerTick);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.trade.market.CityMarket::onServerTick);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.trade.market.CityMarket::onInteract);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.diplomacy.SpoilsService::onDrops);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.settlement.safety.SpawnGuard::onPosition);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.settlement.safety.SpawnGuard::onSpawn);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.settlement.safety.RepairService::onDetonate);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.settlement.safety.RepairService::onServerTick);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.skill.SkillService::onLogin);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.skill.SkillService::onRespawn);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.skill.SkillService::onDimension);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.skill.SkillService::onTick);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.skill.SkillService::onIncomingDamage);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.skill.SkillService::onDamaged);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.skill.SkillService::onCrit);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.skill.SkillService::onBlock);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.skill.SkillService::onDeath);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.skill.SkillService::onDraw);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.skill.SkillService::onMount);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.skill.ActiveSkills::onServerTick);
        NeoForge.EVENT_BUS.addListener(io.github.iixtapout.rebuildrome.skill.ActiveSkills::onServerStopped);
    }

    private void onCommonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(Integrations::init);
    }

    private void onAddReloadListeners(AddReloadListenerEvent event) {
        event.addListener(CultureRegistry.INSTANCE);
        event.addListener(BlueprintPoolRegistry.INSTANCE);
        event.addListener(io.github.iixtapout.rebuildrome.empire.CityTierRegistry.INSTANCE);
        event.addListener(io.github.iixtapout.rebuildrome.monument.MonumentRegistry.INSTANCE);
        event.addListener(io.github.iixtapout.rebuildrome.arena.Gladiator.Registry.INSTANCE);
        event.addListener(io.github.iixtapout.rebuildrome.tomb.Legend.Registry.INSTANCE);
        event.addListener(io.github.iixtapout.rebuildrome.hunt.BeastKind.Registry.INSTANCE);
        event.addListener(io.github.iixtapout.rebuildrome.tomb.TombType.Registry.INSTANCE);
        event.addListener(io.github.iixtapout.rebuildrome.arena.Gladiator.Career.INSTANCE);
        event.addListener(io.github.iixtapout.rebuildrome.skill.SkillRegistry.INSTANCE);
        event.addListener(io.github.iixtapout.rebuildrome.retinue.RetinueRegistry.INSTANCE);
        event.addListener(io.github.iixtapout.rebuildrome.retinue.MountBreed.Registry.INSTANCE);
        event.addListener(io.github.iixtapout.rebuildrome.industry.Industry.Registry.INSTANCE);
        event.addListener(io.github.iixtapout.rebuildrome.industry.Workshop.Equivalents.INSTANCE);
        event.addListener(io.github.iixtapout.rebuildrome.trade.market.MarketGroup.Registry.INSTANCE);
        event.addListener(io.github.iixtapout.rebuildrome.rome.trade.Ware.Registry.INSTANCE);
        event.addListener(io.github.iixtapout.rebuildrome.city.CityCatalog.INSTANCE);
        event.addListener(io.github.iixtapout.rebuildrome.capital.CapitalDefinition.Registry.INSTANCE);
    }
}
