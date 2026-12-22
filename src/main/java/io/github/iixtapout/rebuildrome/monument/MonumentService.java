package io.github.iixtapout.rebuildrome.monument;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.api.ColonyAccess;
import io.github.iixtapout.rebuildrome.integration.Integrations;
import io.github.iixtapout.rebuildrome.settlement.build.Blueprint;
import io.github.iixtapout.rebuildrome.settlement.build.BlueprintLocator;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Prestige buildings of the Roma pack built by a colony's builders. MineColonies has no event for finished
 * decorations, so every 5 s the colony's work orders are read: a Roma order is remembered; when it is gone, the area
 * is checked against the blueprint (block counts, rotation does not matter). Finished buildings give the bonuses of
 * their {@link MonumentDefinition}. Once per in-game day every building is checked again (destroyed = bonus gone).
 */
public final class MonumentService {
    private static final int INTERVAL = 100;
    /** Blocks that terrain has anyway; they do not prove anything was built. */
    private static final Set<String> IGNORE = Set.of("minecraft:air", "minecraft:grass_block", "minecraft:dirt",
            "minecraft:coarse_dirt", "minecraft:dirt_path", "minecraft:water", "minecraft:sand", "minecraft:gravel",
            "minecraft:short_grass", "minecraft:stone", "structurize:blocksubstitution", "structurize:blocksolidsubstitution");

    private MonumentService() {}

    public static void onServerTick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % INTERVAL != 0) return;
        for (ServerLevel level : event.getServer().getAllLevels()) update(level);
    }

    public static void update(ServerLevel level) {
        var defs = MonumentRegistry.INSTANCE.all();
        if (defs.isEmpty()) return;
        MonumentState st = MonumentState.get(level);
        var colonies = Integrations.colonies().colonies(level);
        Set<Integer> alive = new HashSet<>();
        for (ColonyAccess.ColonyInfo c : colonies) alive.add(c.id());
        for (int id : st.colonies()) if (!alive.contains(id)) st.forgetColony(id);
        for (ColonyAccess.ColonyInfo c : colonies) {
            Set<MonumentState.Site> current = new HashSet<>();
            for (var o : Integrations.colonies().structureOrders(level, c.id())) {
                if (o.pack() == null || !o.pack().toLowerCase(java.util.Locale.ROOT).contains("roma")) continue;
                String path = MonumentRules.normalise(o.path());
                if (MonumentRules.definitionFor(path, defs).isEmpty() && !wall(path)) continue;
                MonumentState.Site s = new MonumentState.Site(path, o.pos());
                current.add(s);
                st.addPending(c.id(), s);
            }
            for (MonumentState.Site s : st.pending(c.id())) {
                if (current.contains(s)) continue;
                if (!loaded(level, s)) continue;            // check later when the area is loaded again
                st.removePending(c.id(), s);
                finish(level, c.id(), c.name(), s);
            }
        }
        long day = level.getDayTime() / 24000L;
        if (st.lastVerifyDay() != day) {
            st.setLastVerifyDay(day);
            for (ColonyAccess.ColonyInfo c : colonies)
                for (MonumentState.Site s : st.built(c.id()))
                    if (loaded(level, s) && !stands(level, s)) {
                        st.removeBuilt(c.id(), s);
                        tell(level, c.id(), Component.translatable("rebuildrome.monument.lost", name(s), c.name()).withStyle(ChatFormatting.RED));
                    }
        }
    }

    /** Piece of the city wall: remembered even without a bonus, see {@link io.github.iixtapout.rebuildrome.settlement.safety.SpawnGuard}. */
    private static boolean wall(String path) { return path.startsWith("walls/"); }

    /** Compares a finished building with how it was at the last check; false = destroyed. */
    static boolean stands(ServerLevel level, MonumentState.Site s) {
        MonumentState st = MonumentState.get(level);
        int print = BlueprintLocator.load("rebuildrome/roma/" + s.path() + ".blueprint").map(Blueprint::print).orElse(0);
        Baseline now = Baseline.check(st.baseline(s), print, measure(level, s));
        if (now != null) st.setBaseline(s, now);
        return now != null;
    }

    /** Checks a site now and records it if it is finished; returns whether it counts. Used by the tick and tests. */
    public static boolean finish(ServerLevel level, int colonyId, String colonyName, MonumentState.Site s) {
        double done = measure(level, s);
        RebuildRome.LOGGER.info("Monument check {} at {} in colony {}: {}%", s.path(), s.pos(), colonyId, Math.round(done * 100));
        if (done < MonumentRules.FINISHED) return false;
        if (wall(s.path())) {
            MonumentState.get(level).addWall(colonyId, s);
            if (MonumentRules.definitionFor(s.path(), MonumentRegistry.INSTANCE.all()).isEmpty()) return true;
        }
        if (MonumentState.get(level).addBuilt(colonyId, s)) {
            announce(level, colonyId, colonyName, s);
            io.github.iixtapout.rebuildrome.skill.Deeds.countForColony(level, colonyId, "monuments");
            MonumentRules.definitionFor(s.path(), MonumentRegistry.INSTANCE.all()).ifPresent(d ->
                    io.github.iixtapout.rebuildrome.diplomacy.DiplomacyState.get(level).addChronicle(
                            io.github.iixtapout.rebuildrome.diplomacy.DiplomacyService.day(level), "rebuildrome.chronicle.monument", colonyName, "#" + d.translationKey()));
        }
        return true;
    }

    /** Share of the blueprint's blocks standing around the site (0..1). */
    public static double measure(ServerLevel level, MonumentState.Site s) {
        Optional<Blueprint> bp = BlueprintLocator.load("rebuildrome/roma/" + s.path() + ".blueprint");
        if (bp.isEmpty()) return 0;
        Blueprint b = bp.get();
        Map<String, Integer> expected = new HashMap<>();
        for (int y = 0; y < b.sizeY(); y++)
            for (int z = 0; z < b.sizeZ(); z++)
                for (int x = 0; x < b.sizeX(); x++) {
                    String id = b.blockId(x, y, z);
                    if (!IGNORE.contains(id)) expected.merge(id, 1, Integer::sum);
                }
        int r = Math.max(b.sizeX(), b.sizeZ());
        int y0 = s.pos().getY() - b.groundLevel() - 1, y1 = y0 + b.sizeY() + 1;
        Map<String, Integer> actual = new HashMap<>();
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int x = s.pos().getX() - r; x <= s.pos().getX() + r; x++)
            for (int z = s.pos().getZ() - r; z <= s.pos().getZ() + r; z++)
                for (int y = y0; y <= y1; y++) {
                    var state = level.getBlockState(p.set(x, y, z));
                    if (state.isAir()) continue;
                    String id = BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString();
                    if (expected.containsKey(id)) actual.merge(id, 1, Integer::sum);
                }
        return MonumentRules.completeness(expected, actual);
    }

    private static boolean loaded(ServerLevel level, MonumentState.Site s) {
        return level.isLoaded(s.pos());
    }

    /** Number of finished buildings per definition id. */
    public static Map<String, Integer> counts(ServerLevel level, int colonyId) {
        Map<String, Integer> n = new HashMap<>();
        for (MonumentState.Site s : MonumentState.get(level).built(colonyId))
            MonumentRules.definitionFor(s.path(), MonumentRegistry.INSTANCE.all()).ifPresent(d -> n.merge(d.id(), 1, Integer::sum));
        return n;
    }

    /** Bonuses of a colony: its finished monuments plus the offices of the city tiers it has reached. */
    public static Map<Bonus, Integer> bonuses(ServerLevel level, int colonyId) {
        int tier = io.github.iixtapout.rebuildrome.empire.EmpireState.get(level).tierOrder(colonyId);
        Map<String, Integer> office = io.github.iixtapout.rebuildrome.empire.CityTiers.officeBonuses(
                io.github.iixtapout.rebuildrome.empire.CityTierRegistry.INSTANCE.all(), tier);
        Map<Bonus, Integer> sum = MonumentRules.withExtra(MonumentRules.total(counts(level, colonyId), MonumentRegistry.INSTANCE.all()), office);
        return MonumentRules.withExtra(sum, Map.of(Bonus.PRESTIGE.key(), HouseService.prestige(level, colonyId)));
    }

    public static int bonus(ServerLevel level, int colonyId, Bonus b) {
        return bonuses(level, colonyId).getOrDefault(b, 0);
    }

    /** Best value of a bonus over all colonies the player belongs to (trade and reputation are per player). */
    public static int bestBonus(ServerPlayer player, Bonus b) {
        ServerLevel level = player.serverLevel();
        int best = 0;
        for (var c : Integrations.colonies().colonies(level))
            if (Integrations.colonies().isMember(level, c.id(), player)) best = Math.max(best, bonus(level, c.id(), b));
        return best;
    }

    /** "+2 Legion, −15 % Sold …" for chat and the board. */
    public static MutableComponent describe(Map<Bonus, Integer> bonuses) {
        MutableComponent out = Component.empty();
        boolean first = true;
        for (var e : bonuses.entrySet()) {
            if (e.getValue() == 0) continue;
            if (!first) out.append(", ");
            out.append(Component.translatable("rebuildrome.bonus." + e.getKey().key(), e.getValue()));
            first = false;
        }
        return out;
    }

    private static Component name(MonumentState.Site s) {
        return MonumentRules.definitionFor(s.path(), MonumentRegistry.INSTANCE.all())
                .<Component>map(d -> Component.translatable(d.translationKey()))
                .orElse(Component.literal(s.path()));
    }

    private static void announce(ServerLevel level, int colonyId, String colonyName, MonumentState.Site s) {
        var def = MonumentRules.definitionFor(s.path(), MonumentRegistry.INSTANCE.all());
        Component title = name(s).copy().withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD);
        Component gain = def.map(d -> describe(new EnumMap<>(d.bonuses().isEmpty() ? Map.of(Bonus.PRESTIGE, 0) : d.bonuses())))
                .orElse(Component.empty());
        for (var p : level.players()) {
            if (!Integrations.colonies().isMember(level, colonyId, p)) continue;
            p.connection.send(new ClientboundSetTitlesAnimationPacket(10, 60, 20));
            p.connection.send(new ClientboundSetTitleTextPacket(title));
            p.connection.send(new ClientboundSetSubtitleTextPacket(Component.translatable("rebuildrome.monument.finished_sub", colonyName)));
            p.sendSystemMessage(Component.translatable("rebuildrome.monument.finished", name(s), colonyName, gain).withStyle(ChatFormatting.GOLD));
            level.playSound(null, p.blockPosition(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 1f, 1.2f);
        }
    }

    private static void tell(ServerLevel level, int colonyId, Component c) {
        for (var p : level.players())
            if (Integrations.colonies().isMember(level, colonyId, p)) p.sendSystemMessage(c);
    }
}
