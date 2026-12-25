package io.github.iixtapout.rebuildrome.military.field;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.diplomacy.DiplomacyService;
import io.github.iixtapout.rebuildrome.diplomacy.DiplomacyState;
import io.github.iixtapout.rebuildrome.integration.Integrations;
import io.github.iixtapout.rebuildrome.monument.MonumentState;
import io.github.iixtapout.rebuildrome.settlement.sim.SettlementManager;
import it.unimi.dsi.fastutil.ints.IntList;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.FireworkExplosion;
import net.minecraft.world.item.component.Fireworks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Triumph: a conquest earns the player a triumph. When he next enters one of his colonies with at least three own
 * soldiers, the procession begins: the soldiers march in a column of twos to the colony centre – through the
 * triumphal arch if the colony has one – under fireworks. Afterwards every realm thinks better of Rome.
 */
public final class TriumphService {
    private TriumphService() {}

    public static final int MIN_SOLDIERS = 3;

    private static final class Procession {
        final UUID player;
        final ServerPlayer ref;
        final List<double[]> route;
        final double length;
        final List<Mob> soldiers;
        final List<String> victories;
        final boolean arch;
        double head;
        long started;

        Procession(ServerPlayer ref, UUID player, List<double[]> route, List<Mob> soldiers, List<String> victories, boolean arch, long now) {
            this.ref = ref;
            this.player = player; this.route = route; this.soldiers = soldiers; this.victories = victories; this.arch = arch;
            this.length = io.github.iixtapout.rebuildrome.road.RoadRules.length(route);
            this.started = now;
        }
    }

    private static final Map<UUID, Procession> ACTIVE = new HashMap<>();

    /** A victory worth a triumph (called on conquest). */
    public static void earn(ServerLevel level, ServerPlayer player, String victory) {
        TriumphState.get(level).earn(player.getUUID(), victory);
        if (io.github.iixtapout.rebuildrome.rome.life.RomeDays.celebrates(player)) TriumphState.get(level).owe(player.getUUID(), victory);
        player.sendSystemMessage(Component.translatable("rebuildrome.triumph.earned", victory).withStyle(ChatFormatting.GOLD));
    }

    public static void onServerTick(ServerTickEvent.Post event) {
        ServerLevel level = event.getServer().overworld();
        long now = level.getGameTime();
        if (now % 20 == 5) for (ServerPlayer p : level.players()) tryStart(level, p, now);
        if (now % 10 == 0) for (var pr : List.copyOf(ACTIVE.values())) step(level, pr, now);
    }

    private static void tryStart(ServerLevel level, ServerPlayer p, long now) {
        if (ACTIVE.containsKey(p.getUUID()) || TriumphState.get(level).pending(p.getUUID()).isEmpty()) return;
        var col = Integrations.colonies().colonyAt(level, p.blockPosition());
        if (col.isEmpty() || !Integrations.colonies().isMember(level, col.get().id(), p)) return;
        BlockPos center = col.get().center();
        if (p.blockPosition().distSqr(center) < 25 * 25 || p.blockPosition().distSqr(center) > 90 * 90) return;   // enter from outside
        List<Mob> own = new ArrayList<>(level.getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(24),
                m -> Integrations.units().isOwnedBy(m, p.getUUID())));
        if (own.size() < MIN_SOLDIERS) return;
        start(level, p, col.get().id(), center, own, now);
    }

    /** Starts the procession from the player's position to {@code center} (debug command uses it directly). */
    public static void start(ServerLevel level, ServerPlayer p, int colony, BlockPos center, List<Mob> own, long now) {
        io.github.iixtapout.rebuildrome.skill.Deeds.count(p, "triumphs");
        io.github.iixtapout.rebuildrome.military.veteran.VeteranService.triumph(own, p);
        own.removeIf(net.minecraft.world.entity.Entity::isRemoved);
        List<double[]> route = new ArrayList<>();
        route.add(new double[]{p.getX(), p.getZ()});
        boolean arch = false;
        for (var site : MonumentState.get(level).built(colony)) {
            if (!site.path().contains("arcus")) continue;
            if (site.pos().distSqr(center) < 150 * 150) {
                route.add(new double[]{site.pos().getX() + 0.5, site.pos().getZ() + 0.5});
                arch = true;
                break;
            }
        }
        route.add(new double[]{center.getX() + 0.5, center.getZ() + 0.5});
        own.sort((a, b) -> Double.compare(a.distanceToSqr(p), b.distanceToSqr(p)));
        List<String> victories = TriumphState.get(level).take(p.getUUID());
        var pr = new Procession(p, p.getUUID(), route, own, victories, arch, now);
        ACTIVE.put(p.getUUID(), pr);
        p.connection.send(new ClientboundSetTitleTextPacket(Component.literal("TRIUMPHUS").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)));
        p.connection.send(new ClientboundSetSubtitleTextPacket(Component.translatable("rebuildrome.triumph.subtitle", String.join(", ", victories))));
        level.playSound(null, p.blockPosition(), SoundEvents.RAID_HORN.value(), SoundSource.PLAYERS, 3f, 1.2f);
        RebuildRome.LOGGER.info("Triumph of {} ({} soldiers, arch {}) for {}", p.getGameProfile().getName(), own.size(), arch, victories);
    }

    private static void step(ServerLevel level, Procession pr, long now) {
        ServerPlayer p = level.getServer().getPlayerList().getPlayer(pr.player);
        if (p == null && !pr.ref.isRemoved()) p = pr.ref;   // fake players (tests) are not in the list
        pr.soldiers.removeIf(m -> !m.isAlive());
        if (p == null || pr.soldiers.isEmpty() || now - pr.started > 20 * 240) { finish(level, pr, p, false); return; }
        pr.head += CastraRules.TRIUMPH_SPEED * 10;
        // the column: two abreast behind the head
        for (int i = 0; i < pr.soldiers.size(); i++) {
            double along = Math.min(pr.length, Math.max(0, pr.head - 3 - 2.5 * (i / 2)));
            double[] q = io.github.iixtapout.rebuildrome.road.RoadRules.pointAt(pr.route, along / Math.max(1, pr.length));
            double[] q2 = io.github.iixtapout.rebuildrome.road.RoadRules.pointAt(pr.route, Math.min(1, (along + 1) / Math.max(1, pr.length)));
            double dx = q2[0] - q[0], dz = q2[1] - q[1], len = Math.max(1e-6, Math.hypot(dx, dz));
            double side = (i % 2 == 0 ? 1 : -1) * 1.0;
            BlockPos at = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                    BlockPos.containing(q[0] - dz / len * side, 0, q[1] + dx / len * side));
            Integrations.units().holdPosition(pr.soldiers.get(i), at);
        }
        if (now % 40 == 0) {
            double[] h = io.github.iixtapout.rebuildrome.road.RoadRules.pointAt(pr.route, Math.min(1, pr.head / Math.max(1, pr.length)));
            BlockPos ground = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, BlockPos.containing(h[0], 0, h[1]));
            for (int s = -1; s <= 1; s += 2) firework(level, h[0] + s * 5, ground.getY() + 1, h[1] + s * 3, s > 0);
        }
        if (pr.head >= pr.length + 3 + 2.5 * (pr.soldiers.size() / 2)) finish(level, pr, p, true);
    }

    private static void finish(ServerLevel level, Procession pr, ServerPlayer p, boolean done) {
        ACTIVE.remove(pr.player);
        for (Mob m : pr.soldiers) if (m.isAlive()) Integrations.units().followOwner(m);
        if (!done || p == null) return;
        int rep = CastraRules.triumphReputation(pr.victories.size(), pr.arch);
        var pf = DiplomacyService.playerFaction(p);
        if (pf.isPresent()) {
            DiplomacyState ds = DiplomacyState.get(level);
            Set<String> seen = new HashSet<>();
            for (var s : SettlementManager.get(level).all()) {
                String f = s.factionId();
                if (f == null || f.equals(pf.get()) || !seen.add(f)) continue;
                var r = ds.relation(pf.get(), f);
                DiplomacyService.set(level, pf.get(), f, r.withReputation(Math.min(100, r.reputation() + rep)));
            }
        }
        for (int k = 0; k < 6; k++) firework(level, p.getX() + (k - 3) * 2, p.getY() + 1, p.getZ() + (k % 2) * 3, k % 2 == 0);
        p.sendSystemMessage(Component.translatable(pr.arch ? "rebuildrome.triumph.done_arch" : "rebuildrome.triumph.done", rep).withStyle(ChatFormatting.GOLD));
        DiplomacyState.get(level).addChronicle(DiplomacyService.day(level), "rebuildrome.chronicle.triumph",
                p.getGameProfile().getName(), String.join(", ", pr.victories));
    }

    public static void firework(ServerLevel level, double x, double y, double z, boolean gold) {
        ItemStack rocket = new ItemStack(Items.FIREWORK_ROCKET);
        IntList colors = gold ? IntList.of(0xFFD24A, 0xFFF2B0) : IntList.of(0xB0151C, 0xFFFFFF);
        rocket.set(DataComponents.FIREWORKS, new Fireworks(1, List.of(
                new FireworkExplosion(gold ? FireworkExplosion.Shape.STAR : FireworkExplosion.Shape.LARGE_BALL, colors, IntList.of(0xFFFFFF), true, gold))));
        level.addFreshEntity(new FireworkRocketEntity(level, x, y, z, rocket));
    }

    public static boolean active(UUID player) { return ACTIVE.containsKey(player); }
}
