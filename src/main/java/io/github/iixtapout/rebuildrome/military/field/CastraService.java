package io.github.iixtapout.rebuildrome.military.field;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.diplomacy.DiplomacyService;
import io.github.iixtapout.rebuildrome.diplomacy.DiplomacyState;
import io.github.iixtapout.rebuildrome.integration.Integrations;
import io.github.iixtapout.rebuildrome.settlement.build.BlueprintLocator;
import io.github.iixtapout.rebuildrome.settlement.build.BlueprintPlacer;
import io.github.iixtapout.rebuildrome.settlement.sim.SettlementManager;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Field camps (Feldlager): the player pitches a marching camp with the camp kit; inside, men and soldiers heal;
 * from a camp or an own colony the player can march (fast travel) to any other of them, taking along the own soldiers
 * around him. See docs/systeme/feldzug.md.
 */
public final class CastraService {
    private CastraService() {}

    public static final String BLUEPRINT = "rebuildrome/castra/castra_aestiva.blueprint";
    private static final Map<UUID, Long> LAST_TRAVEL = new HashMap<>();

    // ------------------------------------------------------------------ pitching

    /** Pitches a camp in front of the player at {@code at}; the main gate faces the player. Empty + message if refused. */
    public static Optional<CastraState.Camp> pitch(ServerPlayer player, BlockPos at) {
        ServerLevel level = player.serverLevel();
        String refusal = refusal(level, at);
        if (refusal != null) {
            player.displayClientMessage(Component.translatable(refusal).withStyle(ChatFormatting.RED), true);
            return Optional.empty();
        }
        var bp = BlueprintLocator.load(BLUEPRINT);
        if (bp.isEmpty()) return Optional.empty();
        int[] h = heights(level, at);
        int y = h[2] - 1;   // ground layer = median surface
        Direction gate = player.getDirection().getOpposite();
        Rotation rot = switch (gate) {
            case WEST -> Rotation.CLOCKWISE_90;
            case NORTH -> Rotation.CLOCKWISE_180;
            case EAST -> Rotation.COUNTERCLOCKWISE_90;
            default -> Rotation.NONE;
        };
        BlockPos anchor = new BlockPos(at.getX() - bp.get().sizeX() / 2, y, at.getZ() - bp.get().sizeZ() / 2);
        clearTrees(level, at, y, bp.get().sizeX() / 2 + 2);
        BlueprintPlacer.place(level, bp.get(), anchor, rot);
        CastraState st = CastraState.get(level);
        List<CastraState.Camp> mine = new ArrayList<>(st.of(player.getUUID()));
        while (mine.size() >= CastraRules.MAX_CAMPS) st.remove(mine.remove(0));   // the oldest is given up
        var camp = new CastraState.Camp(UUID.randomUUID(), player.getUUID(), "Castra " + CastraRules.roman(st.nextNumber()),
                new BlockPos(at.getX(), y + 1, at.getZ()), DiplomacyService.day(level));
        st.add(camp);
        player.sendSystemMessage(Component.translatable("rebuildrome.castra.pitched", camp.name()).withStyle(ChatFormatting.GOLD));
        DiplomacyState.get(level).addChronicle(DiplomacyService.day(level), "rebuildrome.chronicle.castra",
                player.getGameProfile().getName(), camp.name());
        RebuildRome.LOGGER.info("{} pitched {} at {}", player.getGameProfile().getName(), camp.name(), camp.center());
        return Optional.of(camp);
    }

    /** Fells the trees standing on the camp ground (else the blueprint cuts their trunks and the crowns float). */
    private static void clearTrees(ServerLevel level, BlockPos at, int ground, int half) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int dx = -half; dx <= half; dx++)
            for (int dz = -half; dz <= half; dz++)
                for (int y = ground; y < ground + 32; y++) {
                    p.set(at.getX() + dx, y, at.getZ() + dz);
                    var s = level.getBlockState(p);
                    if (s.is(net.minecraft.tags.BlockTags.LOGS)) io.github.iixtapout.rebuildrome.road.RoadBuilder.removeTree(level, p.immutable());
                    else if (s.is(net.minecraft.tags.BlockTags.LEAVES)) level.setBlock(p, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
                }
    }

    /** Why a camp cannot stand here (translation key), or null. */
    static String refusal(ServerLevel level, BlockPos at) {
        int[] h = heights(level, at);
        if (h[1] - h[0] > CastraRules.MAX_SPAN) return "rebuildrome.castra.too_steep";
        if (h[3] > 0) return "rebuildrome.castra.water";
        if (level.getBiome(at).is(BiomeTags.IS_OCEAN) || level.getBiome(at).is(BiomeTags.IS_RIVER)) return "rebuildrome.castra.water";
        int min = CastraRules.MIN_DISTANCE;
        for (var c : CastraState.get(level).camps())
            if (horizontal(c.center(), at) < min) return "rebuildrome.castra.too_close";
        for (var s : SettlementManager.get(level).all())
            if (horizontal(s.center(), at) < min + 40) return "rebuildrome.castra.too_close";
        for (BlockPos p : Integrations.colonies().colonyCenters(level))
            if (horizontal(p, at) < min) return "rebuildrome.castra.too_close";
        return null;
    }

    /** {min, max, median, wet} of the surface over the camp area. */
    private static int[] heights(ServerLevel level, BlockPos at) {
        List<Integer> hs = new ArrayList<>();
        int wet = 0;
        for (int dx = -15; dx <= 15; dx += 5)
            for (int dz = -15; dz <= 15; dz += 5) {
                int[] col = io.github.iixtapout.rebuildrome.road.RoadService.realColumn(level, at.getX() + dx, at.getZ() + dz);
                hs.add(col[0] + 1);   // first free block above the ground (trees and plants ignored)
                if (col[1] != Integer.MIN_VALUE) wet++;
            }
        hs.sort(Integer::compare);
        return new int[]{hs.get(0), hs.get(hs.size() - 1), hs.get(hs.size() / 2), wet};
    }

    private static double horizontal(BlockPos a, BlockPos b) {
        return Math.hypot(a.getX() - b.getX(), a.getZ() - b.getZ());
    }

    // ------------------------------------------------------------------ resting

    public static void onServerTick(ServerTickEvent.Post event) {
        ServerLevel level = event.getServer().overworld();
        if (level.getGameTime() % 40 != 13) return;
        for (var camp : CastraState.get(level).camps()) {
            if (!level.hasChunkAt(camp.center())) continue;
            var box = new net.minecraft.world.phys.AABB(camp.center()).inflate(CastraRules.RADIUS, 6, CastraRules.RADIUS);
            for (ServerPlayer p : level.getEntitiesOfClass(ServerPlayer.class, box))
                p.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100, 0, true, false, true));
            for (Mob m : level.getEntitiesOfClass(Mob.class, box, m -> Integrations.units().isOwnedBy(m, camp.owner())))
                m.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100, 0, true, false));
        }
    }

    // ------------------------------------------------------------------ marching (fast travel)

    /** A place the player can march to: own camps and own colonies. */
    public record Destination(String name, BlockPos pos) {}

    public static List<Destination> destinations(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        List<Destination> out = new ArrayList<>();
        for (var c : CastraState.get(level).of(player.getUUID())) out.add(new Destination(c.name(), c.center()));
        for (var col : Integrations.colonies().colonies(level))
            if (Integrations.colonies().isMember(level, col.id(), player)) out.add(new Destination(col.name(), col.center()));
        return out;
    }

    /** Where the player may set out from: inside an own camp or an own colony. */
    public static boolean canSetOut(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        var camp = CastraState.get(level).at(player.blockPosition());
        if (camp.isPresent() && camp.get().owner().equals(player.getUUID())) return true;
        var col = Integrations.colonies().colonyAt(level, player.blockPosition());
        return col.isPresent() && Integrations.colonies().isMember(level, col.get().id(), player);
    }

    /** Chat list of destinations with clickable entries. */
    public static void showDestinations(ServerPlayer player) {
        var list = destinations(player);
        player.sendSystemMessage(Component.translatable("rebuildrome.castra.destinations").withStyle(ChatFormatting.GOLD));
        for (int i = 0; i < list.size(); i++) {
            var d = list.get(i);
            final int idx = i;
            int dist = (int) horizontal(d.pos(), player.blockPosition());
            MutableComponent line = Component.literal(" ▶ " + d.name() + " (" + dist + " m)")
                    .withStyle(s -> s.withColor(ChatFormatting.YELLOW)
                            .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/castra travel " + idx))
                            .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.translatable("rebuildrome.castra.travel_hover"))));
            player.sendSystemMessage(dist < 30 ? Component.literal(" · " + d.name()).withStyle(ChatFormatting.GRAY) : line);
        }
        if (!canSetOut(player)) player.sendSystemMessage(Component.translatable("rebuildrome.castra.not_here").withStyle(ChatFormatting.GRAY));
    }

    /** Marches the player and the own soldiers around him to destination {@code index}. */
    public static boolean travel(ServerPlayer player, int index) {
        ServerLevel level = player.serverLevel();
        var list = destinations(player);
        if (index < 0 || index >= list.size()) return false;
        if (!canSetOut(player)) {
            player.displayClientMessage(Component.translatable("rebuildrome.castra.not_here").withStyle(ChatFormatting.RED), true);
            return false;
        }
        long now = level.getGameTime();
        Long last = LAST_TRAVEL.get(player.getUUID());
        if (last != null && now - last < CastraRules.TRAVEL_COOLDOWN && !player.isCreative()) {
            player.displayClientMessage(Component.translatable("rebuildrome.castra.tired", (CastraRules.TRAVEL_COOLDOWN - (now - last)) / 20), true);
            return false;
        }
        var dest = list.get(index);
        level.getChunkAt(dest.pos());
        BlockPos target = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, dest.pos().offset(0, 0, 3));
        List<Mob> escort = level.getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(CastraRules.ESCORT_RADIUS),
                m -> Integrations.units().isOwnedBy(m, player.getUUID()));
        player.teleportTo(level, target.getX() + 0.5, target.getY(), target.getZ() + 0.5, player.getYRot(), player.getXRot());
        int i = 0;
        for (Mob m : escort) {
            double a = i++ * 2.4;
            BlockPos at = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                    target.offset((int) (Math.cos(a) * (2 + i / 4)), 0, (int) (Math.sin(a) * (2 + i / 4))));
            if (m.getVehicle() != null) {
                var horse = m.getVehicle();
                horse.teleportTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
            } else m.teleportTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
            Integrations.units().followOwner(m);
        }
        LAST_TRAVEL.put(player.getUUID(), now);
        player.sendSystemMessage(Component.translatable("rebuildrome.castra.arrived", dest.name(), escort.size()).withStyle(ChatFormatting.GOLD));
        return true;
    }
}
