package io.github.iixtapout.rebuildrome.palace;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.integration.Integrations;
import io.github.iixtapout.rebuildrome.military.recruit.RecruitmentService;
import io.github.iixtapout.rebuildrome.monument.MonumentState;
import io.github.iixtapout.rebuildrome.retinue.RetinueService;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.entity.player.PlayerWakeUpEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Living in the palace ({@code docs/systeme/palast.md}): the ruler sits down on his throne, his bodyguards take their posts beside
 * him, and from there he governs the realm; a night in the palace leaves him rested for a day.
 */
public final class ThroneService {
    private ThroneService() {}

    /** On the seat a throne is made of. */
    public static final String KEY = "rebuildrome_throne";
    /** Blueprint of the palace below the Roma pack. */
    public static final String PALACE = "civic/palatium";
    private static final int RESTED = 24000;

    /** @param guards bodyguards who stand by and follow again when he gets up */
    private record Seat(UUID entity, List<UUID> guards) {}

    private static final Map<UUID, Seat> SEATS = new HashMap<>();

    /** The golden seat of the palace: copper steps between two gilded arms, purple cloth behind. */
    public static boolean isThrone(Level level, BlockPos pos) {
        BlockState s = level.getBlockState(pos);
        if (!s.is(Blocks.WAXED_CUT_COPPER_STAIRS)) return false;
        Direction back = s.getValue(StairBlock.FACING);
        return gilded(level, pos.relative(back.getClockWise())) && gilded(level, pos.relative(back.getCounterClockWise())) && level.getBlockState(pos.relative(back).above()).is(Blocks.PURPLE_WOOL);
    }

    private static boolean gilded(Level level, BlockPos pos) {
        return net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos).getBlock()).equals(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(RebuildRome.MOD_ID, "gilded_stone"));
    }

    public static void onUse(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !(event.getLevel() instanceof ServerLevel level) || p.isSpectator() || p.isShiftKeyDown()) return;
        boolean sits = SEATS.containsKey(p.getUUID()) && p.isPassenger();
        if (!sits && !isThrone(level, event.getPos())) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (event.getHand() != net.minecraft.world.InteractionHand.MAIN_HAND) return;
        if (sits) RecruitmentService.open(p, p.blockPosition());                 // whoever sits there already governs
        else sit(p, event.getPos());
    }

    /** Takes his seat; false if the throne is not his or somebody sits there. */
    public static boolean sit(ServerPlayer p, BlockPos throne) {
        ServerLevel level = p.serverLevel();
        var colony = Integrations.colonies().colonyAt(level, throne);
        if (colony.isPresent() && !Integrations.colonies().isMember(level, colony.get().id(), p)) {
            p.displayClientMessage(Component.translatable("rebuildrome.palace.not_yours").withStyle(ChatFormatting.RED), true);
            return false;
        }
        for (ArmorStand s : level.getEntitiesOfClass(ArmorStand.class, new net.minecraft.world.phys.AABB(throne), e -> e.getPersistentData().contains(KEY))) {
            if (s.isVehicle()) return false;
            s.discard();
        }
        ArmorStand seat = seat(level, throne);
        if (seat == null) return false;
        Direction look = level.getBlockState(throne).getValue(StairBlock.FACING).getOpposite();
        p.connection.teleport(seat.getX(), seat.getY(), seat.getZ(), look.toYRot(), 0);
        if (!p.startRiding(seat, true)) {
            seat.discard();
            return false;
        }
        SEATS.put(p.getUUID(), new Seat(seat.getUUID(), post(p, throne, look)));
        level.playSound(null, throne, SoundEvents.ARMOR_EQUIP_GOLD.value(), SoundSource.PLAYERS, 0.8f, 0.8f);
        p.displayClientMessage(Component.translatable("rebuildrome.palace.throne").withStyle(ChatFormatting.GOLD), true);
        return true;
    }

    /** What he sits on: an invisible stand in the seat that looks down the hall. */
    public static ArmorStand seat(ServerLevel level, BlockPos throne) {
        ArmorStand seat = EntityType.ARMOR_STAND.create(level);
        if (seat == null) return null;
        Direction look = level.getBlockState(throne).getValue(StairBlock.FACING).getOpposite();
        CompoundTag t = new CompoundTag();
        seat.addAdditionalSaveData(t);
        t.putBoolean("Invisible", true);
        t.putBoolean("Marker", true);
        t.putBoolean("Small", true);
        t.putBoolean("NoGravity", true);
        seat.readAdditionalSaveData(t);
        seat.setInvulnerable(true);
        seat.moveTo(throne.getX() + 0.5 + look.getStepX() * 0.1, throne.getY() - 0.05, throne.getZ() + 0.5 + look.getStepZ() * 0.1, look.toYRot(), 0);
        seat.getPersistentData().putBoolean(KEY, true);
        level.addFreshEntity(seat);
        return seat;
    }

    /** Two guards beside the seat, the others at the foot of the steps. */
    private static List<UUID> post(ServerPlayer p, BlockPos throne, Direction look) {
        List<UUID> out = new ArrayList<>();
        Direction right = look.getClockWise();
        int[][] posts = {{2, 2, 0}, {-2, 2, 0}, {5, 6, -2}, {-5, 6, -2}};
        for (LivingEntity e : RetinueService.beside(p, 40)) {
            if (!(e instanceof Mob m) || out.size() >= posts.length) continue;
            int[] q = posts[out.size()];
            BlockPos at = throne.relative(right, q[0]).relative(look, q[1]).above(q[2]);
            for (int k = 0; k < 3 && p.level().getBlockState(at).blocksMotion(); k++) at = at.above();
            Integrations.units().holdPosition(m, at);
            out.add(m.getUUID());
        }
        return out;
    }

    public static void onServerTick(ServerTickEvent.Post event) {
        if (SEATS.isEmpty() || event.getServer().getTickCount() % 10 != 3) return;
        for (UUID id : List.copyOf(SEATS.keySet())) {
            ServerPlayer p = event.getServer().getPlayerList().getPlayer(id);
            Seat s = SEATS.get(id);
            if (p != null && p.getVehicle() != null && p.getVehicle().getUUID().equals(s.entity)) continue;
            SEATS.remove(id);
            for (ServerLevel level : event.getServer().getAllLevels()) {
                var seat = level.getEntity(s.entity);
                if (seat != null) seat.discard();
                if (p == null) continue;
                for (UUID g : s.guards) if (level.getEntity(g) instanceof Mob m && m.isAlive()) Integrations.units().followOwner(m);
            }
        }
    }

    /** Is he at home? Inside a finished palace of a colony he belongs to. */
    public static boolean atHome(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        for (var c : Integrations.colonies().colonies(level)) {
            if (!Integrations.colonies().isMember(level, c.id(), p)) continue;
            for (var s : MonumentState.get(level).built(c.id()))
                if (s.path().equals(PALACE) && Math.abs(p.getX() - s.pos().getX()) < 52 && Math.abs(p.getZ() - s.pos().getZ()) < 52 && Math.abs(p.getY() - s.pos().getY()) < 24) return true;
        }
        return false;
    }

    /** Who has slept in his palace until the morning is rested for the whole day. */
    public static void onWake(PlayerWakeUpEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !p.serverLevel().isDay() || !atHome(p)) return;
        rested(p);
    }

    public static void rested(ServerPlayer p) {
        p.addEffect(new MobEffectInstance(MobEffects.HEALTH_BOOST, RESTED, 0, true, false, true));
        p.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 200, 0, true, false, true));
        p.displayClientMessage(Component.translatable("rebuildrome.palace.rested").withStyle(ChatFormatting.GOLD), false);
    }

    public static void onServerStopped(ServerStoppedEvent event) { SEATS.clear(); }
}
