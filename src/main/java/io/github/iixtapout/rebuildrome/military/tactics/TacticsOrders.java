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

    static List<Tactic> known() {
        return RecruitmentService.playerCulture().map(CultureDefinition::tactics).orElse(List.of());
    }

    /** Men for the ranks: soldiers of the line; skirmishers with a shield only if there are too few others. */
    private static List<Mob> ranks(Tactic t, List<Mob> all) {
        List<Mob> line = new ArrayList<>(all.stream().filter(FormationService::linesman).toList());
        if (t == Tactic.SHIELDWALL && FormationService.suited(t, line) < t.minMen)
            for (Mob m : all) if ("skirmisher".equals(UnitOutfitter.type(m)) && FormationService.suited(t, List.of(m)) == 1) line.add(m);
        return line;
    }

    // ------------------------------------------------------------------ groups

    /** Whom an order is meant for. */
    public enum Group {
        ALL, FOOT, SHOOTERS, RIDERS;

        public String id() { return name().toLowerCase(java.util.Locale.ROOT); }

        static Group byId(String id) {
            for (Group g : values()) if (g.id().equals(id)) return g;
            return ALL;
        }

        public boolean has(Mob m) { return this == ALL || group(m) == this; }
    }

    public static Group group(Mob m) {
        String type = String.valueOf(UnitOutfitter.type(m));
        return switch (type) {
            case "cavalry", "horse_archer", "elephant" -> Group.RIDERS;
            case "archer", "skirmisher" -> Group.SHOOTERS;
            default -> Group.FOOT;
        };
    }

    /** On a soldier: he has orders of his own and does not tag along with the formation. */
    private static final String APART = "rebuildrome_apart";

    private static void apart(Mob m, boolean own) {
        if (own) m.getPersistentData().putBoolean(APART, true);
        else m.getPersistentData().remove(APART);
    }

    /** Riders fit for a squadron: with sword or lance, in the saddle. */
    private static List<Mob> squadron(List<Mob> all) {
        return new ArrayList<>(all.stream().filter(m -> "cavalry".equals(UnitOutfitter.type(m)) && m.getVehicle() instanceof net.minecraft.world.entity.animal.horse.AbstractHorse).toList());
    }

    // ------------------------------------------------------------------ orders

    /**
     * Executes an order from the command menu, the recruitment board or a key: {@code order} for everybody or {@code group/order}
     * for the foot soldiers, the shooters or the riders. Returns the number of men it reached.
     */
    public static int order(ServerPlayer p, String cmd) {
        Vec3 look = p.getLookAngle().multiply(1, 0, 1);
        look = look.lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : look.normalize();
        return order(p, cmd, p.position().add(look.scale(4)), p.getYRot());
    }

    public static int order(ServerPlayer p, String text, Vec3 place, double yaw) {
        int slash = text.indexOf('/');
        Group group = slash < 0 ? Group.ALL : Group.byId(text.substring(0, slash));
        String cmd = text.substring(slash + 1);
        ServerLevel level = p.serverLevel();
        FormationState st = FormationState.get(level);
        var tactic = Tactic.byId(cmd);
        if (tactic.isPresent() && tactic.get() != Tactic.LOOSE) return formUp(p, group, tactic.get(), place, yaw);

        List<Mob> all = new ArrayList<>(soldiers(p).stream().filter(group::has).toList());
        all.forEach(io.github.iixtapout.rebuildrome.military.training.TrainingService::dismiss);
        if (cmd.equals("patrol")) all.removeIf(m -> "elephant".equals(UnitOutfitter.type(m)));
        if (all.isEmpty()) {
            say(p, Component.translatable("rebuildrome.tactics.nobody").withStyle(ChatFormatting.RED));
            return 0;
        }
        if (!List.of("advance", "follow", "hold", "charge", "loose", "patrol").contains(cmd)) return 0;
        if (cmd.equals("patrol") && !town(p)) {
            say(p, Component.translatable("rebuildrome.tactics.no_town").withStyle(ChatFormatting.RED));
            return 0;
        }
        all.forEach(io.github.iixtapout.rebuildrome.military.patrol.Patrols::leave);
        Formation foot = st.ownedBy(p.getUUID(), false), riders = st.ownedBy(p.getUUID(), true);
        if (group == Group.FOOT && foot != null)                       // the men behind and beside the block are not meant: they stay
            for (UUID u : List.copyOf(foot.support)) if (level.getEntity(u) instanceof Mob m) { foot.support.remove(u); apart(m, true); Integrations.units().holdPosition(m, m.blockPosition()); }
        for (Mob m : all) {
            apart(m, group != Group.ALL);
            if (group != Group.ALL && foot != null) foot.support.remove(m.getUUID());
        }
        boolean ends = cmd.equals("charge") || cmd.equals("loose") || cmd.equals("patrol");
        List<Mob> single = new ArrayList<>(all);
        for (Formation f : new Formation[]{foot, riders}) {
            if (f == null || group != Group.ALL && group != (f.mounted ? Group.RIDERS : Group.FOOT)) continue;
            if (ends) { FormationService.dissolve(level, f); continue; }
            single.removeIf(m -> f.men.contains(m.getUUID()) || f.support.contains(m.getUUID()));
            f.resume = false;
            switch (cmd) {
                case "advance" -> { Vec3 to = pointed(p); f.march(to.x, to.y, to.z); }
                case "follow" -> f.mode = Formation.Mode.FOLLOW;
                default -> f.hold();
            }
        }
        switch (cmd) {
            case "advance" -> scatter(level, single, pointed(p), p.getYRot());
            case "follow" -> single.forEach(Integrations.units()::followOwner);
            case "patrol" -> single.forEach(io.github.iixtapout.rebuildrome.military.Duty::streets);
            case "charge" -> { Vec3 to = pointed(p); scatter(level, single, to, p.getYRot()); charge(level, single, to); }
            default -> single.forEach(m -> Integrations.units().holdPosition(m, m.blockPosition()));
        }
        if (group == Group.ALL && foot != null && !ends)               // everybody again: stragglers fall in behind the block
            for (Mob m : all) if (!foot.men.contains(m.getUUID()) && (riders == null || !riders.men.contains(m.getUUID())) && !foot.support.contains(m.getUUID())) foot.support.add(m.getUUID());
        if (ends) PacketDistributor.sendToPlayer(p, new TacticsNetwork.Status(new CompoundTag()));
        st.setDirty();
        horn(p, cmd.equals("charge") ? 1.2f : 0.95f);
        say(p, Component.translatable("rebuildrome.tactics.shout." + cmd, all.size()).withStyle(ChatFormatting.GOLD));
        return all.size();
    }

    private static int formUp(ServerPlayer p, Group group, Tactic t, Vec3 place, double yaw) {
        ServerLevel level = p.serverLevel();
        boolean mounted = group == Group.RIDERS;
        List<Mob> all = soldiers(p);
        List<Mob> ranks = mounted ? squadron(all) : ranks(t, all);
        int suited = FormationService.suited(t, ranks);
        if (!known().contains(t) || suited < t.minMen || group == Group.SHOOTERS || mounted && t != Tactic.WEDGE) {
            say(p, Component.translatable("rebuildrome.tactics.too_few." + (mounted ? "riders" : t.id()), t.minMen, suited).withStyle(ChatFormatting.RED));
            return 0;
        }
        // men who cannot do anything in this block stay out of it (standard bearers and officers always belong in)
        if (!mounted) ranks.removeIf(m -> FormationService.suited(t, List.of(m)) == 0
                && !m.getPersistentData().getCompound(UnitOutfitter.UNIT_KEY).getBoolean("officer")
                && !(t == Tactic.TESTUDO && FormationService.suited(Tactic.SHIELDWALL, List.of(m)) == 1));
        FormationState st = FormationState.get(level);
        Formation old = st.ownedBy(p.getUUID(), mounted);
        Formation.Mode mode = Formation.Mode.HOLD;
        if (old != null) {                                             // change of order on the spot
            place = new Vec3(old.x, old.y, old.z);
            yaw = old.yaw;
            mode = old.mode;
            FormationService.dissolve(level, old);
        } else if (mounted) {                                          // where the horses are, not in front of the foot soldiers' noses
            double x = 0, z = 0;
            for (Mob m : ranks) { x += m.getX(); z += m.getZ(); }
            Vec3 c = new Vec3(x / ranks.size(), p.getY(), z / ranks.size());
            if (c.distanceTo(p.position()) < 40) place = c;
        }
        all.forEach(m -> { if (ranks.contains(m) || group == Group.ALL) io.github.iixtapout.rebuildrome.military.patrol.Patrols.leave(m); });
        ranks.forEach(io.github.iixtapout.rebuildrome.military.cavalry.RiderService::off);
        Formation f = FormationService.form(level, p.getUUID(), t, ranks, place, yaw, mounted);
        if (t == Tactic.WEDGE) FormationMind.engage(f, level.getGameTime(), place.x, place.y, place.z, false);   // the wedge looks for its prey
        else if (mode == Formation.Mode.FOLLOW) f.mode = mode;
        else if (mode == Formation.Mode.MARCH && old != null) f.march(old.targetX, old.targetY, old.targetZ);
        if (mounted) {
            Formation foot = st.ownedBy(p.getUUID(), false);
            if (foot != null) foot.support.removeAll(f.men);
            ranks.forEach(m -> apart(m, true));
        } else {
            Formation riders = st.ownedBy(p.getUUID(), true);
            for (Mob m : all) {
                if (ranks.contains(m) || riders != null && riders.men.contains(m.getUUID())) continue;
                if (group == Group.ALL) apart(m, false);
                if (!m.getPersistentData().getBoolean(APART)) f.support.add(m.getUUID());
            }
            placeSupport(level, f);
        }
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
        foot.sort(java.util.Comparator.comparingInt(m -> switch (String.valueOf(UnitOutfitter.type(m))) { case "archer" -> 2; case "skirmisher" -> 1; default -> 0; }));    // reserve, javelins, bows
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

    /** What the leader of a formation has to say: retreat, rallied, roof closed. */
    static void report(ServerPlayer p, Formation f, String what) {
        say(p, Component.translatable("rebuildrome.tactics.report." + what, Component.translatable("rebuildrome.tactic." + f.tactic.id() + (f.mounted ? ".riders" : "")))
                .withStyle(what.equals("retreat") ? ChatFormatting.RED : ChatFormatting.GOLD));
    }

    static void status(ServerPlayer p, Formation f, int men) {
        CompoundTag t = new CompoundTag();
        t.putString("tactic", f.tactic.id());
        t.putString("mode", f.mode == Formation.Mode.ATTACK ? "attack." + f.act.id() : f.flanked() ? "flanked" : f.contact ? "contact" : f.mode.name().toLowerCase(java.util.Locale.ROOT));
        t.putInt("men", men);
        t.putBoolean("mounted", f.mounted);
        t.putFloat("cohesion", (float) f.cohesion);
        PacketDistributor.sendToPlayer(p, new TacticsNetwork.Status(t));
    }

    /** Is he in a city of his own, whose streets his men can watch? */
    private static boolean town(ServerPlayer p) {
        return io.github.iixtapout.rebuildrome.city.CityState.get(p.serverLevel()).cities().stream().anyMatch(c -> c.colony >= 0 && c.opened >= 0 && !c.foreign() && c.contains(p.blockPosition())
                && Integrations.colonies().isMember(p.serverLevel(), c.colony, p));
    }

    /** What the command menu shows: known tactics with men/needed, soldiers by kind, current formation. */
    public static CompoundTag menu(ServerPlayer p) {
        CompoundTag t = new CompoundTag();
        List<Mob> all = soldiers(p);
        t.putInt("soldiers", all.size());
        t.putBoolean("town", town(p));
        t.putInt("riders", (int) all.stream().filter(m -> group(m) == Group.RIDERS).count());
        CompoundTag groups = new CompoundTag();
        for (Group g : Group.values()) groups.putInt(g.id(), (int) all.stream().filter(g::has).count());
        t.put("groups", groups);
        t.put("tactics", tactics(known(), all, false));
        t.put("riderTactics", tactics(known().contains(Tactic.WEDGE) ? List.of(Tactic.WEDGE) : List.of(), all, true));
        for (boolean mounted : new boolean[]{false, true}) {
            Formation f = FormationState.get(p.serverLevel()).ownedBy(p.getUUID(), mounted);
            String mode = f == null ? "" : f.mode == Formation.Mode.ATTACK ? "march" : f.mode.name().toLowerCase(java.util.Locale.ROOT);
            t.putString(mounted ? "riderActive" : "active", f == null ? "" : f.tactic.id());
            t.putString(mounted ? "riderMode" : "mode", mode);
        }
        return t;
    }

    private static ListTag tactics(List<Tactic> known, List<Mob> all, boolean mounted) {
        ListTag list = new ListTag();
        for (Tactic k : known) {
            CompoundTag e = new CompoundTag();
            e.putString("id", k.id());
            e.putInt("men", FormationService.suited(k, mounted ? squadron(all) : ranks(k, all)));
            e.putInt("min", k.minMen);
            list.add(e);
        }
        return list;
    }

    private static void horn(ServerPlayer p, float pitch) {
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.RAID_HORN.value(), SoundSource.PLAYERS, 16f, pitch);
    }

    private static void say(ServerPlayer p, Component c) {
        p.displayClientMessage(c, true);
    }
}
