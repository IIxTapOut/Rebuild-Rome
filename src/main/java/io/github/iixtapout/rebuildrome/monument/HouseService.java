package io.github.iixtapout.rebuildrome.monument;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.api.ColonyAccess;
import io.github.iixtapout.rebuildrome.empire.EmpireState;
import io.github.iixtapout.rebuildrome.integration.Integrations;
import io.github.iixtapout.rebuildrome.settlement.build.Blueprint;
import io.github.iixtapout.rebuildrome.settlement.build.BlueprintLocator;
import io.github.iixtapout.rebuildrome.settlement.build.BlueprintPlacer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Town houses that grow with the city: a domus or insula built by the colony's builders is remembered; when the city
 * reaches a higher tier, the player can have all of them rebuilt to the next level with one click. All levels share
 * footprint and anchor, so the builders work on the spot. {@code /domus} lists them, {@code /domus upgrade} gives the orders.
 */
public final class HouseService {
    private static final int INTERVAL = 100;
    /** Share of the blocks that must fit exactly for a finished house. */
    private static final double FINISHED = 0.85;

    private HouseService() {}

    public static void onServerTick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % INTERVAL != 50) return;
        for (ServerLevel level : event.getServer().getAllLevels()) update(level);
    }

    public static void update(ServerLevel level) {
        HouseState st = HouseState.get(level);
        var colonies = Integrations.colonies().colonies(level);
        for (int id : st.colonies()) if (colonies.stream().noneMatch(c -> c.id() == id)) st.forgetColony(id);
        long day = level.getDayTime() / 24000L;
        boolean verify = st.lastVerifyDay() != day;
        if (verify) st.setLastVerifyDay(day);
        for (ColonyAccess.ColonyInfo c : colonies) {
            Map<BlockPos, ColonyAccess.StructureOrder> orders = new HashMap<>();
            for (var o : Integrations.colonies().structureOrders(level, c.id())) {
                if (o.pack() == null || !o.pack().toLowerCase(java.util.Locale.ROOT).contains("roma")) continue;
                var h = HouseRules.parse(o.path());
                if (h == null) continue;
                orders.put(o.pos(), o);
                var known = st.at(c.id(), o.pos());
                st.put(c.id(), new HouseState.Entry(o.pos(), h.kind(), known == null ? 0 : known.level(), h.level(), o.pack(), o.orientation()));
            }
            int finished = 0;
            for (var e : st.of(c.id())) {
                if (!level.isLoaded(e.pos())) continue;                // looked at when somebody is there again
                if (e.ordered() > 0 && !orders.containsKey(e.pos())) finished += close(level, c.id(), e) ? 1 : 0;
                else if (verify && e.ordered() == 0 && !stands(level, e)) st.remove(c.id(), e.pos());
            }
            if (finished > 0) offer(level, c.id());
        }
    }

    /** Compares a house with how it was at the last check; false = destroyed. */
    private static boolean stands(ServerLevel level, HouseState.Entry e) {
        HouseState st = HouseState.get(level);
        Baseline now = Baseline.check(st.baseline(e.pos()), blueprint(e.kind(), e.level()).map(Blueprint::print).orElse(0), share(level, e, e.level(), 0));
        if (now != null) st.setBaseline(e.pos(), now);
        return now != null;
    }

    /** The order is gone: is the house finished, or was the order cancelled? */
    private static boolean close(ServerLevel level, int colony, HouseState.Entry e) {
        double done = share(level, e, e.ordered(), e.level());
        RebuildRome.LOGGER.info("House {} at {}: level {} is {}% there", e.kind(), e.pos(), e.ordered(), Math.round(done * 100));
        if (done >= FINISHED) {
            HouseState.get(level).put(colony, e.with(e.ordered(), 0));
            HouseState.get(level).setBaseline(e.pos(), null);
            return true;
        }
        if (e.level() == 0) HouseState.get(level).remove(colony, e.pos());
        else HouseState.get(level).put(colony, e.with(e.level(), 0));
        return false;
    }

    /**
     * Share of the blueprint's blocks standing in their exact places (0..1). With {@code before} > 0 only the blocks in which
     * the two levels differ count – otherwise every old house would pass for a nearly finished new one.
     */
    public static double share(ServerLevel level, HouseState.Entry e, int houseLevel, int before) {
        Optional<Blueprint> now = blueprint(e.kind(), houseLevel), old = before > 0 ? blueprint(e.kind(), before) : Optional.empty();
        if (now.isEmpty()) return 0;
        Blueprint b = now.get(), o = old.filter(x -> x.sizeX() == b.sizeX() && x.sizeZ() == b.sizeZ()).orElse(null);
        int[] a = b.anchor();
        int need = 0, have = 0;
        for (int y = 0; y < b.sizeY(); y++) for (int z = 0; z < b.sizeZ(); z++) for (int x = 0; x < b.sizeX(); x++) {
            String id = b.blockId(x, y, z);
            if (id.equals("minecraft:air") || id.equals("minecraft:grass_block") || id.equals("minecraft:dirt")
                    || BlueprintPlacer.classify(id) != BlueprintPlacer.Kind.NORMAL) continue;
            if (o != null && y < o.sizeY() && o.blockId(x, y, z).equals(id)) continue;
            BlockPos at = e.pos().offset(Integrations.colonies().turn(new BlockPos(x - a[0], y - a[1], z - a[2]), e.orientation()));
            need++;
            if (BuiltInRegistries.BLOCK.getKey(level.getBlockState(at).getBlock()).toString().equals(id)) have++;
        }
        return need == 0 ? 0 : (double) have / need;
    }

    private static Optional<Blueprint> blueprint(String kind, int level) {
        return BlueprintLocator.load("rebuildrome/roma/" + kind + level + ".blueprint");
    }

    // ------------------------------------------------------------------ upgrades

    /** Houses that may grow: they stand, nobody works on them and the city tier allows more. */
    public static List<HouseState.Entry> upgradable(ServerLevel level, int colony) {
        int allowed = HouseRules.allowed(EmpireState.get(level).tierOrder(colony));
        return HouseState.get(level).of(colony).stream().filter(e -> e.level() > 0 && e.ordered() == 0 && e.level() < allowed).toList();
    }

    /** Orders every upgradable house to the level of the city; returns how many orders the builders got. */
    public static int upgrade(ServerLevel level, int colony) {
        int n = 0;
        for (var e : upgradable(level, colony)) if (upgrade(level, colony, e)) n++;
        return n;
    }

    /** Orders one house to the level of the city. */
    public static boolean upgrade(ServerLevel level, int colony, HouseState.Entry e) {
        int allowed = HouseRules.allowed(EmpireState.get(level).tierOrder(colony));
        var to = new ColonyAccess.StructureOrder(e.pack(), e.kind() + allowed + ".blueprint", e.pos(), e.orientation());
        if (!Integrations.colonies().orderUpgrade(level, colony, to, "rebuildrome.house." + new HouseRules.House(e.kind(), allowed).name(), allowed - 1)) return false;
        HouseState.get(level).put(colony, e.with(e.level(), allowed));
        return true;
    }

    public static int prestige(ServerLevel level, int colony) {
        return HouseRules.prestige(HouseState.get(level).of(colony).stream().map(HouseState.Entry::level).toList());
    }

    /** Tells the members of the colony that houses can grow, with a button in the chat. */
    public static void offer(ServerLevel level, int colony) {
        int n = upgradable(level, colony).size();
        if (n == 0) return;
        var city = io.github.iixtapout.rebuildrome.city.CityState.get(level).of(colony);
        if (city != null && city.grow) return;                           // the builders see to it by themselves
        for (ServerPlayer p : level.players()) if (Integrations.colonies().isMember(level, colony, p)) p.sendSystemMessage(offer(level, colony, n));
    }

    private static Component offer(ServerLevel level, int colony, int n) {
        return Component.translatable("rebuildrome.house.offer", n, HouseRules.allowed(EmpireState.get(level).tierOrder(colony))).withStyle(ChatFormatting.GOLD)
                .append(" ").append(Component.translatable("rebuildrome.house.button").withStyle(s -> s.withColor(ChatFormatting.GREEN).withBold(true)
                        .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/domus upgrade"))
                        .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.translatable("rebuildrome.house.hint")))));
    }

    // ------------------------------------------------------------------ /domus

    public static int list(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        int shown = 0;
        for (var c : Integrations.colonies().colonies(level)) {
            if (!Integrations.colonies().isMember(level, c.id(), p)) continue;
            Map<String, Integer> n = new java.util.TreeMap<>();
            HouseState.get(level).of(c.id()).stream().filter(e -> e.level() > 0).forEach(e -> n.merge(new HouseRules.House(e.kind(), e.level()).name() + " " + e.level(), 1, Integer::sum));
            p.sendSystemMessage(Component.translatable("rebuildrome.house.list", c.name(), n.values().stream().mapToInt(Integer::intValue).sum(), prestige(level, c.id())).withStyle(ChatFormatting.GOLD));
            n.forEach((k, v) -> p.sendSystemMessage(Component.literal("  " + v + " × ").append(Component.translatable("rebuildrome.house." + k.split(" ")[0]))
                    .append(" ").append(Component.translatable("rebuildrome.house.level", k.split(" ")[1])).withStyle(ChatFormatting.GRAY)));
            int grow = upgradable(level, c.id()).size();
            if (grow > 0) p.sendSystemMessage(offer(level, c.id(), grow));
            shown++;
        }
        if (shown == 0) p.sendSystemMessage(Component.translatable("rebuildrome.house.no_colony").withStyle(ChatFormatting.RED));
        return shown;
    }

    public static int upgrade(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        int n = 0;
        for (var c : Integrations.colonies().colonies(level))
            if (Integrations.colonies().isMember(level, c.id(), p)) n += upgrade(level, c.id());
        p.sendSystemMessage(n > 0 ? Component.translatable("rebuildrome.house.ordered", n).withStyle(ChatFormatting.GREEN)
                : Component.translatable("rebuildrome.house.nothing").withStyle(ChatFormatting.GRAY));
        return n;
    }
}
