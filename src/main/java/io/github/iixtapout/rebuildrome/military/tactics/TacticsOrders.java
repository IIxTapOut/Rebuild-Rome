package io.github.iixtapout.rebuildrome.military.tactics;

import io.github.iixtapout.rebuildrome.culture.CultureDefinition;
import io.github.iixtapout.rebuildrome.integration.Integrations;
import io.github.iixtapout.rebuildrome.military.gear.UnitOutfitter;
import io.github.iixtapout.rebuildrome.military.recruit.RecruitmentService;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * The player as commander: forms up his soldiers within earshot, marches the block to where he looks, lets it follow,
 * hold, charge or fall out. Archers, skirmishers and riders are placed behind and beside the block.
 */
public final class TacticsOrders {
    private TacticsOrders() {}

    public static final double EARSHOT = 80, POINTING = 64;

    /** All loaded soldiers of the player nearby. */
    public static List<Mob> soldiers(ServerPlayer p) {
        return p.serverLevel().getEntitiesOfClass(Mob.class, new AABB(p.blockPosition()).inflate(EARSHOT, 40, EARSHOT),
                m -> m.isAlive() && m.getPersistentData().contains(UnitOutfitter.UNIT_KEY) && !io.github.iixtapout.rebuildrome.retinue.RetinueService.is(m) && Integrations.units().isOwnedBy(m, p.getUUID()));
    }

    private static List<Tactic> known() {
        return RecruitmentService.playerCulture().map(CultureDefinition::tactics).orElse(List.of());
    }

    /** Men for the ranks: soldiers of the line; skirmishers with a shield only if there are too few others. */
    private static List<Mob> ranks(Tactic t, List<Mob> all) {
        List<Mob> line = new ArrayList<>(all.stream().filter(FormationService::linesman).toList());
        if (t == Tactic.SHIELDWALL && FormationService.suited(t, line) < t.minMen)
            for (Mob m : all) if ("skirmisher".equals(UnitOutfitter.type(m)) && FormationService.suited(t, List.of(m)) == 1) line.add(m);
        return line;
    }

    /** Executes an order from the command menu, the recruitment board or a key. Returns the number of men it reached. */
    public static int order(ServerPlayer p, String cmd) {
        Vec3 look = p.getLookAngle().multiply(1, 0, 1);
        look = look.lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : look.normalize();
        return order(p, cmd, p.position().add(look.scale(4)), p.getYRot());
    }

    public static int order(ServerPlayer p, String cmd, Vec3 place, double yaw) {
        ServerLevel level = p.serverLevel();
        FormationState st = FormationState.get(level);
        Formation f = st.ownedBy(p.getUUID());
        var tactic = Tactic.byId(cmd);
        if (tactic.isPresent() && tactic.get() != Tactic.LOOSE) return formUp(p, tactic.get(), f, place, yaw);
        List<Mob> all = soldiers(p);
        all.forEach(io.github.iixtapout.rebuildrome.military.training.TrainingService::dismiss);
        if (all.isEmpty()) {
            say(p, Component.translatable("rebuildrome.tactics.nobody").withStyle(ChatFormatting.RED));
            return 0;
        }
        switch (cmd) {
            case "advance" -> {
                Vec3 to = pointed(p);
                if (f != null) f.march(to.x, to.y, to.z);
                else scatter(level, all, to, p.getYRot());
            }
            case "follow" -> {
                if (f != null) f.mode = Formation.Mode.FOLLOW;
                else all.forEach(Integrations.units()::followOwner);
            }
            case "hold" -> {
                if (f != null) f.hold();
                else all.forEach(m -> Integrations.units().holdPosition(m, m.blockPosition()));
            }
            case "charge" -> {
                if (f != null) FormationService.dissolve(level, f);
                Vec3 to = pointed(p);
                scatter(level, all, to, p.getYRot());
                charge(level, all, to);
            }
            case "loose" -> {
                if (f != null) FormationService.dissolve(level, f);
                all.forEach(m -> Integrations.units().holdPosition(m, m.blockPosition()));
            }
            default -> { return 0; }
        }
        if (st.ownedBy(p.getUUID()) == null) PacketDistributor.sendToPlayer(p, new TacticsNetwork.Status(new CompoundTag()));
        st.setDirty();
        horn(p, cmd.equals("charge") ? 1.2f : 0.95f);
        say(p, Component.translatable("rebuildrome.tactics.shout." + cmd, all.size()).withStyle(ChatFormatting.GOLD));
        return all.size();
    }

    private static int formUp(ServerPlayer p, Tactic t, Formation old, Vec3 place, double yaw) {
        ServerLevel level = p.serverLevel();
        List<Mob> all = soldiers(p);
        List<Mob> ranks = ranks(t, all);
        int suited = FormationService.suited(t, ranks);
        if (!known().contains(t) || suited < t.minMen) {
            say(p, Component.translatable("rebuildrome.tactics.too_few." + t.id(), t.minMen, suited).withStyle(ChatFormatting.RED));
            return 0;
        }
        // men who cannot do anything in this block stay out of it (standard bearers and officers always belong in)
        ranks.removeIf(m -> FormationService.suited(t, List.of(m)) == 0
                && !m.getPersistentData().getCompound(UnitOutfitter.UNIT_KEY).getBoolean("officer")
                && !(t == Tactic.TESTUDO && FormationService.suited(Tactic.SHIELDWALL, List.of(m)) == 1));
        Formation.Mode mode = Formation.Mode.HOLD;
        if (old != null) {                                             // change of order on the spot
            place = new Vec3(old.x, old.y, old.z);
            yaw = old.yaw;
            mode = old.mode;
            FormationService.dissolve(level, old);
        }
        Formation f = FormationService.form(level, p.getUUID(), t, ranks, place, yaw);
        if (mode == Formation.Mode.FOLLOW) f.mode = mode;
        else if (mode == Formation.Mode.MARCH && old != null) f.march(old.targetX, old.targetY, old.targetZ);
        for (Mob m : all) if (!ranks.contains(m)) f.support.add(m.getUUID());
        placeSupport(level, f);
        horn(p, 0.8f);
        say(p, Component.translatable("rebuildrome.tactics.shout." + t.id(), ranks.size()).withStyle(ChatFormatting.GOLD));
        status(p, f, ranks.size());
        return ranks.size();
    }

    /** Where the player points: the block or enemy in his line of sight, at most 64 blocks away. */
    static Vec3 pointed(ServerPlayer p) {
        Vec3 eye = p.getEyePosition(), end = eye.add(p.getLookAngle().scale(POINTING));
        HitResult hit = p.level().clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, p));
        Vec3 at = hit.getLocation();
        int x = (int) Math.floor(at.x), z = (int) Math.floor(at.z);
        BlockPos top = io.github.iixtapout.rebuildrome.military.Duty.surface(p.serverLevel(), x, z);
        double y = hit.getType() == HitResult.Type.MISS || at.y < top.getY() - 4 && p.getY() >= top.getY() - 2 ? top.getY() : at.y;
        return new Vec3(at.x, y, at.z);
    }

    private static void scatter(ServerLevel level, List<Mob> men, Vec3 to, double yaw) {
        double r = Math.toRadians(yaw), sin = Math.sin(r), cos = Math.cos(r);
        int per = Math.max(5, (int) Math.ceil(Math.sqrt(men.size() * 2.0)));
        for (int i = 0; i < men.size(); i++) {
            double right = (i % per - (Math.min(per, men.size()) - 1) / 2.0) * 1.8, back = (i / per) * 1.8;
            stand(level, men.get(i), to.x - cos * right + sin * back, to.y, to.z - sin * right - cos * back);
        }
    }

    private static void stand(ServerLevel level, Mob m, double x, double y, double z) {
        double g = FormationService.ground(level, x, z, y);
        Integrations.units().holdPosition(m, BlockPos.containing(x, Double.isNaN(g) ? y : g + 0.01, z));
    }

    private static void charge(ServerLevel level, List<Mob> men, Vec3 to) {
        for (Mob m : men) {
            Integrations.units().setAggressive(m);
            LivingEntity best = null;
            double bd = Double.MAX_VALUE;
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(to, to).inflate(20, 8, 20), LivingEntity::isAlive)) {
                double d = e.distanceToSqr(m);
                if (d < bd && FormationService.hostile(m, e)) { bd = d; best = e; }
            }
            if (best != null) m.setTarget(best);
        }
    }

    /** Archers in open order behind the block, riders on both flanks; repeated as the block moves on. */
    static void placeSupport(ServerLevel level, Formation f) {
        if (f.support.isEmpty() || !Double.isNaN(f.supportX) && Math.hypot(f.x - f.supportX, f.z - f.supportZ) < 2.5 && level.getGameTime() < f.supportAt) return;
        f.supportX = f.x;
        f.supportZ = f.z;
        f.supportAt = level.getGameTime() + 200;
        double depth = 0, half = 0;
        for (var s : f.places.values()) { depth = Math.min(depth, s.forward()); half = Math.max(half, Math.abs(s.right())); }
        List<Mob> foot = new ArrayList<>(), riders = new ArrayList<>();
        for (UUID u : f.support) if (level.getEntity(u) instanceof Mob m && m.isAlive()) (m.isPassenger() ? riders : foot).add(m);
        for (int i = 0; i < foot.size(); i++) {
            int per = 8, row = i / per, inRow = Math.min(per, foot.size() - row * per);
            place(level, f, foot.get(i), (i % per - (inRow - 1) / 2.0) * 1.6, depth - 3.5 - row * 1.6);
        }
        for (int i = 0; i < riders.size(); i++)
            place(level, f, riders.get(i), (i % 2 == 0 ? 1 : -1) * (half + 4 + (i / 2) * 2.2), depth / 2);
    }

    private static void place(ServerLevel level, Formation f, Mob m, double right, double forward) {
        double[] w = FormationLayout.world(new FormationLayout.Slot(right, forward, 0, 0, Stance.NONE), f.x, f.z, f.yaw);
        stand(level, m, w[0], f.y, w[1]);
    }

    // ------------------------------------------------------------------ messages

    static void broken(ServerPlayer p, Formation f) {
        say(p, Component.translatable("rebuildrome.tactics.broken", Component.translatable("rebuildrome.tactic." + f.tactic.id())).withStyle(ChatFormatting.RED));
        PacketDistributor.sendToPlayer(p, new TacticsNetwork.Status(new CompoundTag()));
    }

    static void status(ServerPlayer p, Formation f, int men) {
        CompoundTag t = new CompoundTag();
        t.putString("tactic", f.tactic.id());
        t.putString("mode", f.flanked() ? "flanked" : f.contact ? "contact" : f.mode.name().toLowerCase(java.util.Locale.ROOT));
        t.putInt("men", men);
        t.putFloat("cohesion", (float) f.cohesion);
        PacketDistributor.sendToPlayer(p, new TacticsNetwork.Status(t));
    }

    /** What the command menu shows: known tactics with men/needed, soldiers by kind, current formation. */
    public static CompoundTag menu(ServerPlayer p) {
        CompoundTag t = new CompoundTag();
        List<Mob> all = soldiers(p);
        t.putInt("soldiers", all.size());
        t.putInt("line", (int) all.stream().filter(FormationService::linesman).count());
        t.putInt("riders", (int) all.stream().filter(m -> m.isPassenger()).count());
        ListTag list = new ListTag();
        for (Tactic k : known()) {
            CompoundTag e = new CompoundTag();
            e.putString("id", k.id());
            e.putInt("men", FormationService.suited(k, ranks(k, all)));
            e.putInt("min", k.minMen);
            list.add(e);
        }
        t.put("tactics", list);
        Formation f = FormationState.get(p.serverLevel()).ownedBy(p.getUUID());
        t.putString("active", f == null ? "" : f.tactic.id());
        t.putString("mode", f == null ? "" : f.mode.name().toLowerCase(java.util.Locale.ROOT));
        return t;
    }

    private static void horn(ServerPlayer p, float pitch) {
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.RAID_HORN.value(), SoundSource.PLAYERS, 16f, pitch);
    }

    private static void say(ServerPlayer p, Component c) {
        p.displayClientMessage(c, true);
    }
}
