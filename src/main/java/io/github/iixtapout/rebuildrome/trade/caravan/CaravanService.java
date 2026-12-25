package io.github.iixtapout.rebuildrome.trade.caravan;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.bandits.BanditState;
import io.github.iixtapout.rebuildrome.core.RRRegistries;
import io.github.iixtapout.rebuildrome.culture.CultureDefinition;
import io.github.iixtapout.rebuildrome.culture.CultureRegistry;
import io.github.iixtapout.rebuildrome.diplomacy.DiplomacyService;
import io.github.iixtapout.rebuildrome.diplomacy.DiplomacyState;
import io.github.iixtapout.rebuildrome.diplomacy.Relation;
import io.github.iixtapout.rebuildrome.integration.Integrations;
import io.github.iixtapout.rebuildrome.military.Garrison;
import io.github.iixtapout.rebuildrome.settlement.sim.SettlementManager;
import io.github.iixtapout.rebuildrome.settlement.sim.SettlementState;
import io.github.iixtapout.rebuildrome.trade.SettlementMarket;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.animal.horse.Mule;
import net.minecraft.world.entity.npc.WanderingTrader;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.UUID;

/**
 * Trade caravans. Once per in-game day realms send caravans to friendly realms and – with a trade agreement or an
 * alliance – to the player's colony. A caravan is data on the road (position from time); near a player it appears as a
 * merchant (who trades like the home market), two mules with packed chests and two guards, and walks its route.
 * Arrival: prosperity for both realms, or goods and denarii in the player's warehouse; a player who escorted it to the
 * end is paid. Bandits may rob caravans passing a camp; a player who kills the merchant robs it (the mules' chests
 * are the loot) and loses much reputation.
 */
public final class CaravanService {
    public static final String TAG = "rebuildrome_caravan";
    private static final int CHECK = 40;

    private CaravanService() {}

    // ------------------------------------------------------------------ daily

    public static void onNewDay(ServerLevel level, long day, Random rnd) {
        CaravanState st = CaravanState.get(level);
        DiplomacyState ds = DiplomacyState.get(level);
        List<SettlementState> all = new ArrayList<>(SettlementManager.get(level).all());
        for (SettlementState a : all) {
            if (st.caravans().size() >= CaravanRules.MAX_CARAVANS || a.factionId() == null) continue;
            // to the player's colonies
            for (var colony : Integrations.colonies().colonies(level)) {
                for (ServerPlayer p : level.getServer().getPlayerList().getPlayers()) {
                    String pf = ds.playerFaction(p.getUUID());
                    if (pf == null || !Integrations.colonies().isMember(level, colony.id(), p) || pf.equals(a.factionId())) continue;
                    Relation r = ds.relation(pf, a.factionId());
                    double dist = Math.sqrt(a.center().distSqr(colony.center()));
                    if (r.status() == Relation.Status.TRADE || r.status() == Relation.Status.ALLIANCE)
                        if (rnd.nextDouble() < CaravanRules.dailyChance(r.status().name(), dist)) {
                            send(level, a, null, colony.id(), colony.center());
                            break;
                        }
                }
            }
            // to other realms
            for (SettlementState b : all) {
                if (b == a || b.factionId() == null || st.caravans().size() >= CaravanRules.MAX_CARAVANS) continue;
                String status = a.factionId().equals(b.factionId()) ? "ALLIANCE" : ds.relation(a.factionId(), b.factionId()).status().name();
                if (rnd.nextDouble() < CaravanRules.dailyChance(status, Math.sqrt(a.center().distSqr(b.center()))) / 3) {
                    send(level, a, b.id(), 0, b.center());
                    break;
                }
            }
        }
    }

    public static CaravanState.Caravan send(ServerLevel level, SettlementState from, UUID toSettlement, int toColony, BlockPos toPos) {
        long now = level.getGameTime();
        double dist = Math.sqrt(from.center().distSqr(toPos));
        // along a finished road if there is one: longer way, but quicker on the paving
        String toNode = toSettlement != null ? io.github.iixtapout.rebuildrome.road.RoadState.settlementNode(toSettlement)
                : io.github.iixtapout.rebuildrome.road.RoadState.colonyNode(toColony);
        List<double[]> route = route(level, from, toNode, toPos);
        long duration = route == null ? CaravanRules.duration(dist) : CaravanRules.durationOnRoad(io.github.iixtapout.rebuildrome.road.RoadRules.length(route));
        var c = new CaravanState.Caravan(UUID.randomUUID(), from.id(), toSettlement, toColony, from.center(), toPos, now, now + duration);
        c.route = route;
        CaravanState.get(level).add(c);
        RebuildRome.LOGGER.info("Caravan from {} to {} ({} blocks)", from.name(), toSettlement != null ? toSettlement : "colony " + toColony, (int) dist);
        return c;
    }

    /** The finished road between a settlement and another place, or null. */
    private static List<double[]> route(ServerLevel level, SettlementState from, String toNode, BlockPos toPos) {
        var road = io.github.iixtapout.rebuildrome.road.RoadService.route(level, io.github.iixtapout.rebuildrome.road.RoadState.settlementNode(from.id()), toNode);
        if (road.isEmpty()) return null;
        List<double[]> route = new ArrayList<>();
        route.add(new double[]{from.center().getX() + 0.5, from.center().getZ() + 0.5});
        route.addAll(road.get());
        route.add(new double[]{toPos.getX() + 0.5, toPos.getZ() + 0.5});
        return route;
    }

    /** Ticks a train needs between Rome and a player's city. */
    public static long time(ServerLevel level, SettlementState rome, int colony, BlockPos city) {
        List<double[]> r = route(level, rome, io.github.iixtapout.rebuildrome.road.RoadState.colonyNode(colony), city);
        return r == null ? CaravanRules.duration(Math.sqrt(rome.center().distSqr(city))) : CaravanRules.durationOnRoad(io.github.iixtapout.rebuildrome.road.RoadRules.length(r));
    }

    /** A train of mules with a player's own goods, from his city to Rome or back. */
    public static CaravanState.Caravan freight(ServerLevel level, SettlementState rome, int colony, BlockPos city, boolean toRome, UUID owner, java.util.Map<String, Integer> cargo, int guards, long time) {
        long now = level.getGameTime();
        List<double[]> r = route(level, rome, io.github.iixtapout.rebuildrome.road.RoadState.colonyNode(colony), city);
        var c = new CaravanState.Caravan(UUID.randomUUID(), rome.id(), null, colony, toRome ? city : rome.center(), toRome ? rome.center() : city, now, now + time);
        c.owner = owner;
        c.toRome = toRome;
        c.guards = guards;
        c.cargo.putAll(cargo);
        c.route = r == null ? null : toRome ? r.reversed() : r;
        CaravanState.get(level).add(c);
        RebuildRome.LOGGER.info("[Trade] train {} colony {}: {} with {} guards", toRome ? "to Rome from" : "from Rome to", colony, cargo, guards);
        return c;
    }

    // ------------------------------------------------------------------ on the road

    public static void onServerTick(ServerTickEvent.Post event) {
        ServerLevel level = event.getServer().overworld();
        if (level.getGameTime() % CHECK != 0) return;
        update(level);
    }

    public static void update(ServerLevel level) {
        CaravanState st = CaravanState.get(level);
        long now = level.getGameTime();
        for (var c : List.copyOf(st.caravans())) {
            var from = SettlementManager.get(level).get(c.from);
            if (from.isEmpty()) { dematerialize(level, c); st.remove(c); continue; }
            double x = c.x(now), z = c.z(now);
            if (now >= c.end) {
                arrive(level, c, from.get());
                continue;
            }
            if (!c.materialized && !c.banditCheckDone) {
                for (var camp : BanditState.get(level).camps()) {
                    if (camp.cleared) continue;
                    if (CaravanRules.distanceToRoute(c.fromPos.getX(), c.fromPos.getZ(), c.toPos.getX(), c.toPos.getZ(), camp.center.getX(), camp.center.getZ()) < 100
                            && Math.hypot(x - camp.center.getX(), z - camp.center.getZ()) < 100) {
                        c.banditCheckDone = true;
                        st.setDirty();
                        if (new Random(c.id.getLeastSignificantBits()).nextDouble() < (c.owner == null ? 0.4 : io.github.iixtapout.rebuildrome.rome.trade.TradeRules.robbery(c.guards) * (1 - io.github.iixtapout.rebuildrome.rome.places.Boons.value(level.getServer().getPlayerList().getPlayer(c.owner), "safe_roads")))) {
                            robbed(level, c, from.get(), null, "rebuildrome.chronicle.caravan_bandits");
                            break;
                        }
                    }
                }
                if (!st.caravans().contains(c)) continue;
            }
            Player near = nearest(level, x, z, Double.MAX_VALUE);
            boolean close = near != null && Math.hypot(near.getX() - x, near.getZ() - z) < 96;
            BlockPos ground = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, BlockPos.containing(x, 0, z));
            if (close && !c.materialized && level.isLoaded(ground)) materialize(level, c, from.get(), ground);
            else if (c.materialized && (near == null || Math.hypot(near.getX() - x, near.getZ() - z) > 160)) dematerialize(level, c);
            else if (c.materialized) steer(level, c, ground, now);
        }
    }

    private static List<Entity> members(ServerLevel level, CaravanState.Caravan c, BlockPos around) {
        return level.getEntitiesOfClass(Entity.class, new AABB(around).inflate(80),
                e -> e.isAlive() && e.getPersistentData().getCompound(TAG).getString("id").equals(c.id.toString()));
    }

    private static void tag(Entity e, CaravanState.Caravan c, String role) {
        var t = new net.minecraft.nbt.CompoundTag();
        t.putString("id", c.id.toString());
        t.putString("role", role);
        e.getPersistentData().put(TAG, t);
    }

    public static void materialize(ServerLevel level, CaravanState.Caravan c, SettlementState from, BlockPos at) {
        c.materialized = true;
        RebuildRome.LOGGER.debug("Caravan {} appears at {}", c.id, at);
        if (!members(level, c, at).isEmpty()) return;   // still there from before a reload
        Optional<CultureDefinition> culture = CultureRegistry.INSTANCE.get(ResourceLocation.fromNamespaceAndPath(RebuildRome.MOD_ID, from.culture()));
        var trader = SettlementMarket.spawnTrader(level, from, at).orElse(null);
        if (trader == null) return;
        trader.setNoAi(false);
        trader.setCustomName(c.owner != null ? Component.translatable("rebuildrome.trade.train.name", level.getServer().getProfileCache() == null ? "" : level.getServer().getProfileCache().get(c.owner).map(com.mojang.authlib.GameProfile::getName).orElse("")) : Component.translatable("rebuildrome.caravan.name", from.name()));
        List<ItemStack> own = new ArrayList<>();
        c.cargo.forEach((id, n) -> {
            var w = io.github.iixtapout.rebuildrome.rome.trade.Ware.Registry.INSTANCE.of(id);
            for (int left = w == null ? 0 : n * w.pack(); left > 0; left -= w.thing().getDefaultMaxStackSize()) own.add(new ItemStack(w.thing(), Math.min(left, w.thing().getDefaultMaxStackSize())));
        });
        tag(trader, c, "merchant");
        Random rnd = new Random(c.id.getMostSignificantBits());
        int mules = c.owner == null ? 2 : 1 + io.github.iixtapout.rebuildrome.rome.trade.TradeRules.wagons(c.cargo.values().stream().mapToInt(Integer::intValue).sum());
        for (int i = 0; i < mules; i++) {
            Mule mule = EntityType.MULE.spawn(level, at.offset(-2 - i * 2, 0, 1), MobSpawnType.EVENT);
            if (mule == null) continue;
            mule.setTamed(true);
            mule.setChest(true);
            mule.equipSaddle(new ItemStack(net.minecraft.world.item.Items.SADDLE), null);
            mule.setPersistenceRequired();
            mule.setLeashedTo(trader, true);
            tag(mule, c, "mule");
            // pack the chest the way a saved mule is loaded (the chest inventory only exists after createInventory)
            var data = mule.saveWithoutId(new net.minecraft.nbt.CompoundTag());
            data.putBoolean("ChestedHorse", true);
            var items = new net.minecraft.nbt.ListTag();
            if (c.owner != null) for (int slot = 0; slot < 15 && !own.isEmpty(); slot++) {
                var tag = (net.minecraft.nbt.CompoundTag) own.removeFirst().save(level.registryAccess());
                tag.putByte("Slot", (byte) slot);
                items.add(tag);
            }
            else culture.ifPresent(cu -> {
                int slot = 0;
                for (var lot : cu.marketSell()) {
                    if (rnd.nextDouble() < 0.4 || slot >= 15) continue;
                    var item = BuiltInRegistries.ITEM.getOptional(lot.item());
                    if (item.isEmpty()) continue;
                    var tag = (net.minecraft.nbt.CompoundTag) new ItemStack(item.get(), Math.min(64, lot.count() * (1 + rnd.nextInt(3))))
                            .save(level.registryAccess());
                    tag.putByte("Slot", (byte) slot++);
                    items.add(tag);
                }
            });
            data.put("Items", items);
            mule.load(data);
        }
        culture.ifPresent(cu -> {
            var guards = cu.unitRoles().stream().filter(u -> u.role().equals("infantry") && !u.elite() && u.officer() == 0).toList();
            for (int i = 0; i < (c.owner == null ? 2 : c.guards) && !guards.isEmpty(); i++) {
                Mob g = Garrison.spawnUnit(level, guards.get(0), at.offset(2, 0, i * 2 - 1), from.factionId());
                if (g == null) continue;
                tag(g, c, "guard");
                Integrations.units().holdPosition(g, at);
            }
        });
        CaravanState.get(level).setDirty();
    }

    static void dematerialize(ServerLevel level, CaravanState.Caravan c) {
        if (!c.materialized) return;
        long now = level.getGameTime();
        for (Entity e : members(level, c, BlockPos.containing(c.x(now), 70, c.z(now)))) e.discard();
        c.materialized = false;
        CaravanState.get(level).setDirty();
    }

    /** Keeps the caravan on its route: target 16 blocks ahead; stragglers far behind are put back on the road. */
    private static void steer(ServerLevel level, CaravanState.Caravan c, BlockPos here, long now) {
        double dx = c.toPos.getX() - c.fromPos.getX(), dz = c.toPos.getZ() - c.fromPos.getZ(), len = Math.max(1, Math.hypot(dx, dz));
        BlockPos ahead = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, here.offset((int) (dx / len * 16), 0, (int) (dz / len * 16)));
        var all = members(level, c, here);
        boolean merchantAlive = false;
        for (Entity e : all) {
            String role = e.getPersistentData().getCompound(TAG).getString("role");
            if (e.distanceToSqr(here.getX(), e.getY(), here.getZ()) > 24 * 24) e.teleportTo(here.getX() + 0.5, here.getY() + 1, here.getZ() + 0.5);
            if (role.equals("merchant") && e instanceof WanderingTrader t) {
                merchantAlive = true;
                t.getNavigation().moveTo(ahead.getX() + 0.5, ahead.getY() + 1, ahead.getZ() + 0.5, 0.6);
            } else if (role.equals("guard") && e instanceof Mob m) {
                Integrations.units().holdPosition(m, ahead.offset(1, 0, 1));
            }
        }
        if (!merchantAlive && !all.isEmpty()) CaravanState.get(level).setDirty();
    }

    public static void arrive(ServerLevel level, CaravanState.Caravan c, SettlementState from) {
        CaravanState st = CaravanState.get(level);
        BlockPos end = c.toPos;
        Player escort = c.materialized ? nearest(level, end.getX(), end.getZ(), 64) : null;
        dematerialize(level, c);
        st.remove(c);
        if (c.owner != null) {
            io.github.iixtapout.rebuildrome.rome.trade.TradeService.arrived(level, c);
            if (escort instanceof ServerPlayer sp && sp.getUUID().equals(c.owner)) io.github.iixtapout.rebuildrome.skill.Deeds.count(sp, "trades");
            return;
        }
        from.setProsperity(from.prosperity() + 0.3);
        if (c.to != null) SettlementManager.get(level).get(c.to).ifPresent(t -> t.setProsperity(t.prosperity() + 0.3));
        SettlementManager.get(level).setDirty();
        if (c.to == null) {
            Integrations.colonies().wake(level, c.toColony);
            var culture = CultureRegistry.INSTANCE.get(ResourceLocation.fromNamespaceAndPath(RebuildRome.MOD_ID, from.culture()));
            Random rnd = new Random(c.id.getMostSignificantBits());
            int coins = 4 + 2 * from.tier();
            Integrations.colonies().putInStorage(level, c.toColony, new ItemStack(RRRegistries.DENARIUS.get(), coins));
            List<String> goods = new ArrayList<>();
            culture.ifPresent(cu -> {
                for (var lot : cu.marketSell()) {
                    if (rnd.nextDouble() < 0.6) continue;
                    BuiltInRegistries.ITEM.getOptional(lot.item()).ifPresent(item -> {
                        Integrations.colonies().putInStorage(level, c.toColony, new ItemStack(item, lot.count()));
                        goods.add(new ItemStack(item).getHoverName().getString());
                    });
                }
            });
            for (ServerPlayer p : level.getServer().getPlayerList().getPlayers())
                if (Integrations.colonies().isMember(level, c.toColony, p))
                    p.sendSystemMessage(Component.translatable("rebuildrome.caravan.arrived", from.name(), coins, String.join(", ", goods)).withStyle(ChatFormatting.GREEN));
        }
        if (escort instanceof ServerPlayer sp) {
            sp.getInventory().add(new ItemStack(RRRegistries.DENARIUS.get(), io.github.iixtapout.rebuildrome.skill.SkillService.more(sp, "quest_reward", io.github.iixtapout.rebuildrome.core.Pace.reward(15))));
            DiplomacyService.playerFaction(sp).ifPresent(pf -> {
                if (from.factionId() == null || pf.equals(from.factionId())) return;
                var r = DiplomacyState.get(level).relation(pf, from.factionId());
                DiplomacyService.set(level, pf, from.factionId(), r.withReputation(r.reputation() + io.github.iixtapout.rebuildrome.skill.SkillService.more(sp, "reputation_gain", 6)));
            });
            sp.sendSystemMessage(Component.translatable("rebuildrome.caravan.escorted", from.name()).withStyle(ChatFormatting.GOLD));
            io.github.iixtapout.rebuildrome.quest.QuestService.onEscort(sp, from);
        }
    }

    private static void robbed(ServerLevel level, CaravanState.Caravan c, SettlementState from, ServerPlayer by, String key) {
        dematerialize(level, c);
        CaravanState.get(level).remove(c);
        if (c.owner != null) { io.github.iixtapout.rebuildrome.rome.trade.TradeService.robbed(level, c); return; }
        DiplomacyState.get(level).addChronicle(DiplomacyService.day(level), key, by != null ? by.getGameProfile().getName() : from.name(), from.name());
        RebuildRome.LOGGER.info("Caravan of {} robbed ({})", from.name(), key);
    }

    /** The merchant died: robbed. By a player → reputation −40 with the caravan's realm; the mules stay as loot. */
    public static void onDeath(LivingDeathEvent event) {
        var t = event.getEntity().getPersistentData().getCompound(TAG);
        if (t.isEmpty() || !t.getString("role").equals("merchant") || !(event.getEntity().level() instanceof ServerLevel level)) return;
        CaravanState st = CaravanState.get(level);
        var c = st.caravans().stream().filter(x -> x.id.toString().equals(t.getString("id"))).findFirst();
        if (c.isEmpty()) return;
        var from = SettlementManager.get(level).get(c.get().from);
        if (from.isEmpty()) return;
        ServerPlayer by = event.getSource().getEntity() instanceof ServerPlayer p ? p : null;
        // the mules stay (their chests are the loot): untag them so they are not removed with the caravan
        for (Entity e : members(level, c.get(), event.getEntity().blockPosition()))
            if (e instanceof Mule m) { m.getPersistentData().remove(TAG); m.dropLeash(true, false); }
        c.get().materialized = false;
        st.remove(c.get());
        if (c.get().owner != null) { io.github.iixtapout.rebuildrome.rome.trade.TradeService.robbed(level, c.get()); return; }
        DiplomacyState.get(level).addChronicle(DiplomacyService.day(level),
                by != null ? "rebuildrome.chronicle.caravan_robbed_player" : "rebuildrome.chronicle.caravan_robbed",
                by != null ? by.getGameProfile().getName() : from.get().name(), from.get().name());
        if (by != null) DiplomacyService.playerFaction(by).ifPresent(pf -> {
            if (from.get().factionId() == null || pf.equals(from.get().factionId())) return;
            var r = DiplomacyState.get(level).relation(pf, from.get().factionId());
            DiplomacyService.set(level, pf, from.get().factionId(), r.withReputation(r.reputation() - 40));
            by.sendSystemMessage(Component.translatable("rebuildrome.caravan.robbed_by_you", from.get().name()).withStyle(ChatFormatting.RED));
        });
    }

    /** Nearest player in the horizontal plane (spectators too: they watch the caravan pass). */
    private static Player nearest(ServerLevel level, double x, double z, double max) {
        Player best = null;
        double bd = max * max;
        for (Player p : level.players()) {
            double d = (p.getX() - x) * (p.getX() - x) + (p.getZ() - z) * (p.getZ() - z);
            if (d < bd) { bd = d; best = p; }
        }
        return best;
    }
}
