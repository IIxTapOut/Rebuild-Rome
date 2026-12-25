package io.github.iixtapout.rebuildrome.military.raid;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.core.RRRegistries;
import io.github.iixtapout.rebuildrome.culture.CultureDefinition;
import io.github.iixtapout.rebuildrome.culture.CultureRegistry;
import io.github.iixtapout.rebuildrome.diplomacy.DiplomacyService;
import io.github.iixtapout.rebuildrome.diplomacy.DiplomacyState;
import io.github.iixtapout.rebuildrome.diplomacy.Relation;
import io.github.iixtapout.rebuildrome.integration.Integrations;
import io.github.iixtapout.rebuildrome.military.Garrison;
import io.github.iixtapout.rebuildrome.military.campaign.CampaignService;
import io.github.iixtapout.rebuildrome.settlement.sim.SettlementManager;
import io.github.iixtapout.rebuildrome.settlement.sim.SettlementState;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * Raids on player colonies. Once per in-game day realms at war with the player (and now and then hostile ones)
 * announce a raid party; it appears 70 blocks in front of the colony, coming from its home, as soon as a member of the
 * colony is near – raiders attack everything not allied (citizens, guards, livestock) and march on the town centre.
 * All dead → repelled (spoils to the warehouse). Still alive after 6 minutes → they plunder food and denarii from the
 * warehouse and withdraw; the rest is gone 2 minutes later.
 */
public final class RaidService {
    public static final String TAG = "rebuildrome_raid";
    private static final int CHECK = 100;
    private static final Predicate<ItemStack> FOOD = s -> s.has(net.minecraft.core.component.DataComponents.FOOD);

    private RaidService() {}

    // ------------------------------------------------------------------ daily decisions

    /** Called once per in-game day by the diplomacy day loop. */
    public static void onNewDay(ServerLevel level, long day, Random rnd) {
        RaidState st = RaidState.get(level);
        st.raids().removeIf(r -> !r.started && day - r.announcedDay > 2); // nobody came home: the party gave up
        DiplomacyState ds = DiplomacyState.get(level);
        for (var colony : Integrations.colonies().colonies(level)) {
            if (st.raids().stream().anyMatch(r -> r.colony == colony.id()) || CampaignService.against(level, colony.id())) continue;
            for (ServerPlayer p : level.getServer().getPlayerList().getPlayers()) {
                if (!Integrations.colonies().isMember(level, colony.id(), p)) continue;
                String pf = ds.playerFaction(p.getUUID());
                if (pf == null) continue;
                SettlementState best = null;
                for (SettlementState s : SettlementManager.get(level).all()) {
                    if (s.factionId() == null || s.factionId().equals(pf) || io.github.iixtapout.rebuildrome.senate.SenateService.isRome(s)) continue;
                    Relation rel = ds.relation(pf, s.factionId());
                    double dist = Math.sqrt(s.center().distSqr(colony.center()));
                    double chance = RaidRules.dailyChance(rel.war(), rel.status() == Relation.Status.HOSTILE && barbarian(s), aggression(s), dist);
                    if (chance > 0 && rnd.nextDouble() < chance) { best = s; break; }
                }
                if (best != null) {
                    // a realm at war sends its army down the road, small and hostile ones a raid party
                    boolean war = ds.relation(pf, best.factionId()).war();
                    if (!war || best.tier() < 2 || CampaignService.launch(level, best, colony).isEmpty()) announce(level, colony.id(), best, day);
                    break;
                }
            }
        }
    }

    public static RaidState.Raid announce(ServerLevel level, int colonyId, SettlementState attacker, long day) {
        RaidState.Raid r = new RaidState.Raid(UUID.randomUUID(), colonyId, attacker.id(), day);
        RaidState.get(level).add(r);
        io.github.iixtapout.rebuildrome.rome.experts.ExpertService.warn(level, colonyId, attacker);
        RebuildRome.LOGGER.info("Raid announced: {} against colony {}", attacker.name(), colonyId);
        return r;
    }

    // ------------------------------------------------------------------ running raids

    public static void onServerTick(ServerTickEvent.Post event) {
        ServerLevel level = event.getServer().overworld();
        if (level.getGameTime() % CHECK != 0) return;
        update(level);
    }

    public static void update(ServerLevel level) {
        RaidState st = RaidState.get(level);
        for (RaidState.Raid r : List.copyOf(st.raids())) {
            var colony = Integrations.colonies().colonies(level).stream().filter(c -> c.id() == r.colony).findFirst();
            var attacker = SettlementManager.get(level).all().stream().filter(s -> s.id().equals(r.attacker)).findFirst();
            if (colony.isEmpty() || attacker.isEmpty()) { st.remove(r); continue; }
            if (!r.started) {
                tryStart(level, r, colony.get(), attacker.get());
                continue;
            }
            if (!level.isLoaded(colony.get().center())) continue;
            int alive = raiders(level, r).size();
            long now = level.getGameTime();
            if (alive == 0) {
                st.remove(r);
                if (!r.retreating) repelled(level, r, colony.get(), attacker.get());
                continue;
            }
            if (!r.retreating && now - r.startTick > RaidRules.PLUNDER_AFTER) {
                plunder(level, r, colony.get(), attacker.get());
            } else if (r.retreating && now - r.retreatTick > RaidRules.GONE_AFTER) {
                raiders(level, r).forEach(Mob::discard);
                st.remove(r);
            }
        }
    }

    private static void tryStart(ServerLevel level, RaidState.Raid r, io.github.iixtapout.rebuildrome.api.ColonyAccess.ColonyInfo colony, SettlementState attacker) {
        BlockPos c = colony.center();
        boolean memberHome = level.players().stream().anyMatch(p -> Integrations.colonies().isMember(level, colony.id(), p)
                && p.distanceToSqr(c.getX(), c.getY(), c.getZ()) < 120 * 120);
        if (!memberHome) return;
        double dx = attacker.center().getX() - c.getX(), dz = attacker.center().getZ() - c.getZ(), len = Math.max(1, Math.hypot(dx, dz));
        BlockPos origin = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                c.offset((int) (dx / len * 70), 0, (int) (dz / len * 70)));
        if (!level.isLoaded(origin)) return;
        start(level, r, colony, attacker, origin);
    }

    /** Spawns the party at {@code origin} and sends it against the colony centre. */
    public static List<Mob> start(ServerLevel level, RaidState.Raid r, io.github.iixtapout.rebuildrome.api.ColonyAccess.ColonyInfo colony,
                                  SettlementState attacker, BlockPos origin) {
        Optional<CultureDefinition> culture = CultureRegistry.INSTANCE.get(ResourceLocation.fromNamespaceAndPath(RebuildRome.MOD_ID, attacker.culture()));
        if (culture.isEmpty()) { RaidState.get(level).remove(r); return List.of(); }
        var roles = culture.get().unitRoles().stream().filter(u -> u.minTier() <= Math.max(1, attacker.tier()) && (r.men > 0 || !u.mounted())).toList();
        if (roles.isEmpty()) { RaidState.get(level).remove(r); return List.of(); }
        Random rnd = new Random(r.id.getMostSignificantBits());
        int n = r.men > 0 ? r.men : RaidRules.partySize(attacker.rank());
        List<Mob> party = new java.util.ArrayList<>();
        for (int i = 0; i < n; i++) {
            var role = Garrison.pick(roles, i);
            if (role == null) break;
            BlockPos at = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, origin.offset(rnd.nextInt(9) - 4, 0, rnd.nextInt(9) - 4));
            Mob m = Garrison.spawnUnit(level, role, at, attacker.factionId());
            if (m == null) continue;
            var t = new net.minecraft.nbt.CompoundTag();
            t.putString("raid", r.id.toString());
            m.getPersistentData().put(TAG, t);
            m.setCustomName(Component.translatable("rebuildrome.raid.raider", Component.translatable("rebuildrome.unit." + role.id())));
            Garrison.provide(level, m, role, rnd);
            Integrations.units().setRaiding(m);
            Integrations.units().holdPosition(m, colony.center());
            party.add(m);
        }
        r.started = true;
        r.startTick = level.getGameTime();
        r.origin = origin;
        RaidState.get(level).setDirty();
        String dir = compass(origin.getX() - colony.center().getX(), origin.getZ() - colony.center().getZ());
        for (ServerPlayer p : level.players()) {
            if (!Integrations.colonies().isMember(level, colony.id(), p)) continue;
            p.connection.send(new ClientboundSetTitlesAnimationPacket(10, 70, 20));
            p.connection.send(new ClientboundSetTitleTextPacket(Component.translatable("rebuildrome.raid.title").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD)));
            p.connection.send(new ClientboundSetSubtitleTextPacket(Component.translatable("rebuildrome.raid.subtitle", attacker.name(),
                    Component.translatable("rebuildrome.compass." + dir))));
            p.sendSystemMessage(Component.translatable("rebuildrome.raid.chat", party.size(), attacker.name(), colony.name(),
                    Component.translatable("rebuildrome.compass." + dir)).withStyle(ChatFormatting.RED));
            level.playSound(null, p.blockPosition(), SoundEvents.RAID_HORN.value(), SoundSource.HOSTILE, 2f, 0.9f);
        }
        DiplomacyState.get(level).addChronicle(DiplomacyService.day(level), "rebuildrome.chronicle.raid", attacker.name(), colony.name());
        RebuildRome.LOGGER.info("Raid of {} ({} men) against {} from {}", attacker.name(), party.size(), colony.name(), origin);
        return party;
    }

    public static List<Mob> raiders(ServerLevel level, RaidState.Raid r) {
        BlockPos around = r.origin.equals(BlockPos.ZERO) ? BlockPos.ZERO : r.origin;
        return level.getEntitiesOfClass(Mob.class, new AABB(around).inflate(220), m -> m.isAlive()
                && m.getPersistentData().getCompound(TAG).getString("raid").equals(r.id.toString()));
    }

    private static void repelled(ServerLevel level, RaidState.Raid r, io.github.iixtapout.rebuildrome.api.ColonyAccess.ColonyInfo colony, SettlementState attacker) {
        int spoils = io.github.iixtapout.rebuildrome.core.Pace.reward(RaidRules.partySize(attacker.rank()) * io.github.iixtapout.rebuildrome.diplomacy.WarSpoils.PER_ATTACKER);
        Integrations.colonies().putInStorage(level, colony.id(), new ItemStack(RRRegistries.DENARIUS.get(), spoils));
        attacker.setProsperity(0);
        SettlementManager.get(level).setDirty();
        DiplomacyState.get(level).addChronicle(DiplomacyService.day(level), "rebuildrome.chronicle.raid_repelled", colony.name(), attacker.name());
        io.github.iixtapout.rebuildrome.rome.civil.CivilService.march(level, attacker, colony.id(), true);
        tell(level, colony.id(), Component.translatable("rebuildrome.raid.repelled", attacker.name(), spoils).withStyle(ChatFormatting.GOLD));
    }

    private static void plunder(ServerLevel level, RaidState.Raid r, io.github.iixtapout.rebuildrome.api.ColonyAccess.ColonyInfo colony, SettlementState attacker) {
        int food = 0;
        for (int i = 0; i < 4; i++) {
            ItemStack s = Integrations.colonies().takeMatching(level, colony.id(), FOOD, 8);
            if (s.isEmpty()) break;
            food += s.getCount();
        }
        int coins = Integrations.colonies().takeFromStorage(level, colony.id(), RRRegistries.DENARIUS.get(), 12);
        r.retreating = true;
        r.retreatTick = level.getGameTime();
        RaidState.get(level).setDirty();
        BlockPos home = attacker.center();
        for (Mob m : raiders(level, r)) Integrations.units().holdPosition(m, r.origin.offset((r.origin.getX() - colony.center().getX()) * 2, 0,
                (r.origin.getZ() - colony.center().getZ()) * 2));
        DiplomacyState.get(level).addChronicle(DiplomacyService.day(level), "rebuildrome.chronicle.raid_plundered", attacker.name(), colony.name());
        io.github.iixtapout.rebuildrome.rome.civil.CivilService.march(level, attacker, colony.id(), false);
        tell(level, colony.id(), Component.translatable("rebuildrome.raid.plundered", attacker.name(), food, coins).withStyle(ChatFormatting.RED));
        RebuildRome.LOGGER.info("Raid of {} plundered {} food, {} denarii (home {})", attacker.name(), food, coins, home);
    }

    private static void tell(ServerLevel level, int colonyId, Component c) {
        for (ServerPlayer p : level.getServer().getPlayerList().getPlayers())
            if (Integrations.colonies().isMember(level, colonyId, p)) p.sendSystemMessage(c);
    }

    private static boolean barbarian(SettlementState s) {
        return switch (s.culture()) {
            case "gallic", "germanic", "thracian", "scythian", "illyrian" -> true;
            default -> false;
        };
    }

    private static double aggression(SettlementState s) {
        return CultureRegistry.INSTANCE.get(ResourceLocation.fromNamespaceAndPath(RebuildRome.MOD_ID, s.culture()))
                .map(c -> (double) c.personality().aggression()).orElse(0.5);
    }

    public static String compass(int dx, int dz) {
        double a = Math.toDegrees(Math.atan2(dx, -dz));
        String[] n = {"n", "ne", "e", "se", "s", "sw", "w", "nw"};
        return n[(int) Math.round(((a % 360) + 360) % 360 / 45.0) % 8];
    }
}
