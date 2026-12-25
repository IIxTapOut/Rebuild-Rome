package io.github.iixtapout.rebuildrome.military.training;

import io.github.iixtapout.rebuildrome.core.RRConfig;
import io.github.iixtapout.rebuildrome.core.RRRegistries;
import io.github.iixtapout.rebuildrome.empire.EmpireState;
import io.github.iixtapout.rebuildrome.integration.Integrations;
import io.github.iixtapout.rebuildrome.military.ai.GoalSwap;
import io.github.iixtapout.rebuildrome.military.combat.PilumEntity;
import io.github.iixtapout.rebuildrome.military.gear.UnitOutfitter;
import io.github.iixtapout.rebuildrome.military.tactics.FormationService;
import io.github.iixtapout.rebuildrome.military.tactics.Stance;
import io.github.iixtapout.rebuildrome.military.training.TrainingRules.Focus;
import io.github.iixtapout.rebuildrome.military.veteran.VeteranService;
import io.github.iixtapout.rebuildrome.monument.MonumentState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * The training ground (Roma building military/campus): soldiers sent there drill by day and grow better at one thing –
 * shield, throwing, marching or the blade. Where they stand is read from the blocks of the building, so it works however the
 * builder turned it: post = stripped spruce wood, butt = target, place = smooth sandstone, track = packed mud.
 * See docs/systeme/uebungsplatz.md.
 */
public final class TrainingService {
    private TrainingService() {}

    public static final String BUILDING = "military/campus";
    /** On the soldier: {focus, mastery} for good, {campus} while he is sent there. */
    public static final String TAG = "rebuildrome_drill";
    private static final int EVERY = 10, RADIUS = 18;
    private static final ResourceLocation SPEED = ResourceLocation.fromNamespaceAndPath("rebuildrome", "drill");

    /** Where to stand, and what to look at (null = straight on). */
    public record Station(Vec3 at, Vec3 target) {}

    /** The stations of one ground by focus; the track is a ring of way points. */
    public record Campus(BlockPos site, Map<Focus, List<Station>> stations) {}

    private static final Map<BlockPos, Campus> KNOWN = new HashMap<>();
    /** Pila and arrows thrown in practice, taken away after a while. */
    private static final Map<Entity, Long> THROWN = new java.util.WeakHashMap<>();

    // ------------------------------------------------------------------ the ground

    /** The colony's training ground, if it has one. */
    public static Optional<BlockPos> campus(ServerLevel level, int colony) {
        return MonumentState.get(level).built(colony).stream().filter(s -> s.path().equals(BUILDING)).map(MonumentState.Site::pos).findFirst();
    }

    /** Reads the stations from the blocks around the building's anchor. */
    public static Campus read(ServerLevel level, BlockPos site) {
        Map<Focus, List<Station>> out = new HashMap<>();
        for (Focus f : Focus.values()) out.put(f, new ArrayList<>());
        List<BlockPos> track = new ArrayList<>();
        int r = 34;
        for (BlockPos p : BlockPos.betweenClosed(site.offset(-r, -2, -r), site.offset(r, 4, r))) {
            var s = level.getBlockState(p);
            if (s.is(Blocks.STRIPPED_SPRUCE_WOOD)) {
                for (Direction d : Direction.Plane.HORIZONTAL)
                    if (level.getBlockState(p.relative(d)).isAir()) out.get(Focus.BLADE).add(new Station(Vec3.atBottomCenterOf(p.relative(d)).add(d.getStepX() * 0.5, 0, d.getStepZ() * 0.5), Vec3.atCenterOf(p.above())));
            } else if (s.is(Blocks.TARGET)) {
                for (Direction d : Direction.Plane.HORIZONTAL) {
                    int free = 0;                                                        // the lane is the side with room before the butt
                    while (free < 10 && level.getBlockState(p.relative(d, free + 1)).isAir() && level.getBlockState(p.relative(d, free + 1).below()).isAir()) free++;
                    if (free < 9) continue;
                    out.get(Focus.THROW).add(new Station(Vec3.atBottomCenterOf(p.relative(d, 9).below()), Vec3.atCenterOf(p)));
                    out.get(Focus.THROW).add(new Station(Vec3.atBottomCenterOf(p.relative(d, 9).below().relative(d.getClockWise())), Vec3.atCenterOf(p)));
                }
            } else if (s.is(Blocks.SMOOTH_SANDSTONE) && level.getBlockState(p.above()).isAir() && level.getBlockState(p.below()).isSolid()
                    && level.getBlockState(p.north()).is(Blocks.SAND) && level.getBlockState(p.south()).is(Blocks.SAND)) out.get(Focus.SHIELD).add(new Station(Vec3.atBottomCenterOf(p.above()), null));
            else if (s.is(Blocks.PACKED_MUD) && level.getBlockState(p.above()).isAir()) track.add(p.immutable());
        }
        if (track.size() > 20) {
            int x0 = Integer.MAX_VALUE, x1 = Integer.MIN_VALUE, z0 = x0, z1 = x1, y = track.getFirst().getY() + 1;
            for (BlockPos p : track) { x0 = Math.min(x0, p.getX()); x1 = Math.max(x1, p.getX()); z0 = Math.min(z0, p.getZ()); z1 = Math.max(z1, p.getZ()); }
            for (int[] c : new int[][]{{x0 + 1, z0 + 1}, {(x0 + x1) / 2, z0 + 1}, {x1, z0 + 1}, {x1, (z0 + z1) / 2}, {x1, z1}, {(x0 + x1) / 2, z1}, {x0 + 1, z1}, {x0 + 1, (z0 + z1) / 2}})
                out.get(Focus.MARCH).add(new Station(new Vec3(c[0], y, c[1]), null));
        }
        return new Campus(site, out);
    }

    // ------------------------------------------------------------------ orders

    private static CompoundTag tag(Entity e) {
        var d = e.getPersistentData();
        if (!d.contains(TAG)) d.put(TAG, new CompoundTag());
        return d.getCompound(TAG);
    }

    public static Focus focus(Entity e) { return Focus.byId(e.getPersistentData().getCompound(TAG).getString("focus")); }

    public static double mastery(Entity e) { return e.getPersistentData().getCompound(TAG).getDouble("mastery"); }

    private static double mastery(Entity e, Focus f) { return focus(e) == f ? mastery(e) : 0; }

    /** Can he drill this? Riders march on their own; only men with something to throw or shoot practise throwing. */
    static boolean suited(Mob m, Focus f) {
        String type = UnitOutfitter.type(m);
        if (type == null || type.equals("cavalry") || type.equals("horse_archer")) return false;
        String ability = m.getPersistentData().getCompound(UnitOutfitter.UNIT_KEY).getString("ability");
        return switch (f) {
            case THROW -> type.equals("archer") || ability.equals("pilum") || ability.equals("javelin");
            case SHIELD -> m.getOffhandItem().getItem() instanceof net.minecraft.world.item.ShieldItem;
            case BLADE -> !type.equals("archer");
            case MARCH -> true;
        };
    }

    /** Sends the colony's soldiers near the ground to drill; returns how many go. */
    public static int send(ServerLevel level, int colony, Focus f) {
        var site = campus(level, colony);
        if (site.isEmpty()) return 0;
        int n = 0;
        for (var id : EmpireState.get(level).army(colony)) {
            if (n >= TrainingRules.PLACES) break;
            if (!(level.getEntity(id) instanceof Mob m) || !m.isAlive() || m.blockPosition().distSqr(site.get()) > 96 * 96) continue;
            if (!suited(m, f)) continue;
            enlist(m, site.get(), f);
            n++;
        }
        return n;
    }

    /** One man starts to drill (also used by tests and pictures). */
    public static void enlist(Mob m, BlockPos site, Focus f) {
        CompoundTag t = tag(m);
        if (focus(m) != f) {
            t.putDouble("mastery", TrainingRules.change(t.getDouble("mastery")));
            t.putString("focus", f.id);
            apply(m);
        }
        t.putLong("campus", site.asLong());
        t.remove("place");
    }

    /** Any other order ends the drill. */
    public static void dismiss(Mob m) {
        if (!m.getPersistentData().contains(TAG)) return;
        CompoundTag t = tag(m);
        if (!t.contains("campus")) return;
        t.remove("campus");
        t.remove("place");
        FormationService.stance(m, Stance.NONE);
    }

    public static boolean drilling(Entity e) { return e.getPersistentData().getCompound(TAG).contains("campus"); }

    // ------------------------------------------------------------------ drill

    public static void onServerTick(ServerTickEvent.Post event) {
        for (ServerLevel level : event.getServer().getAllLevels()) {
            long now = level.getGameTime();
            if (now % EVERY != 6) continue;
            if (!THROWN.isEmpty()) THROWN.entrySet().removeIf(e -> {
                if (e.getKey().level() != level || now < e.getValue()) return e.getKey().isRemoved();
                e.getKey().discard();
                return true;
            });
            Map<BlockPos, List<Mob>> by = new HashMap<>();
            EmpireState st = EmpireState.get(level);
            for (int colony : st.colonyIds()) for (var id : st.army(colony))
                if (level.getEntity(id) instanceof Mob m && m.isAlive() && drilling(m)) by.computeIfAbsent(BlockPos.of(tag(m).getLong("campus")), k -> new ArrayList<>()).add(m);
            by.forEach((site, men) -> drill(level, site, men, now));
        }
    }

    /** Half a second of drill for everyone on this ground. */
    public static void drill(ServerLevel level, BlockPos site, List<Mob> men, long now) {
        if (!level.isPositionEntityTicking(site)) return;
        Campus c = KNOWN.get(site);
        if (c == null || now % 1200 < EVERY) KNOWN.put(site, c = read(level, site));             // the ground may have been changed
        boolean day = TrainingRules.daytime(level.getDayTime());
        boolean centurion = men.stream().anyMatch(m -> m.getPersistentData().getCompound(UnitOutfitter.UNIT_KEY).getBoolean("officer"));
        Map<Focus, Integer> taken = new HashMap<>();
        for (Mob m : men) {
            Focus f = focus(m);
            List<Station> places = f == null ? List.of() : c.stations.get(f);
            if (places.isEmpty() || m.getTarget() != null && m.getTarget().isAlive()) continue;   // the enemy comes first
            if (GoalSwap.active(m) != null) continue;
            int i = taken.merge(f, 1, Integer::sum) - 1;
            if (!day) {                                                                          // evening: they stand easy where they are
                FormationService.stance(m, Stance.NONE);
                continue;
            }
            CompoundTag t = tag(m);
            boolean there;
            if (f == Focus.MARCH) there = march(m, t, places, i);
            else {
                Station s = places.get(i % places.size());
                Vec3 at = i < places.size() ? s.at : s.at.add((i / places.size()) * 1.2, 0, 0.6);      // more men than places: they stand beside it
                double off = Math.hypot(m.getX() - at.x, m.getZ() - at.z);
                Vec3 post = Vec3.atBottomCenterOf(BlockPos.containing(at));                     // Recruits stop up to two blocks before the middle of their post's block
                there = off < 2.4 || Math.hypot(m.getX() - post.x, m.getZ() - post.z) < 2.4;
                if (there && off > 0.35) m.getMoveControl().setWantedPosition(at.x, at.y, at.z, 0.7);
                if (t.getInt("place") != i + 1 || !there && now % 100 < EVERY) {
                    Integrations.units().holdPosition(m, BlockPos.containing(at));
                    t.putInt("place", i + 1);
                }
                if (there) act(level, m, f, s, now, i);
            }
            if (!there) continue;
            double speed = RRConfig.RETINUE_XP.get(), seconds = EVERY / 20.0;
            double before = t.getDouble("mastery"), after = TrainingRules.practise(before, seconds * speed, centurion);
            t.putDouble("mastery", after);
            if ((int) (after * 10) != (int) (before * 10)) apply(m);
            if (before < 1 && after >= 1) level.sendParticles(ParticleTypes.HAPPY_VILLAGER, m.getX(), m.getY(1), m.getZ(), 8, 0.4, 0.4, 0.4, 0);
            VeteranService.practise(m, TrainingRules.experience(VeteranService.xp(m), seconds, centurion));
        }
    }

    /** Round the track, one behind the other. */
    private static boolean march(Mob m, CompoundTag t, List<Station> way, int i) {
        int at = t.getInt("place") - 1;
        if (at < 0 || at >= way.size()) at = Math.floorMod(-i, way.size());
        Vec3 p = way.get(at).at;
        if (Math.hypot(m.getX() - p.x, m.getZ() - p.z) < 2.6) at = (at + 1) % way.size();
        if (t.getInt("place") != at + 1) Integrations.units().holdPosition(m, BlockPos.containing(way.get(at).at));
        t.putInt("place", at + 1);
        return true;
    }

    private static void face(Mob m, Vec3 to) {
        float yaw = (float) Math.toDegrees(Math.atan2(-(to.x - m.getX()), to.z - m.getZ()));
        m.setYRot(yaw);
        m.setYBodyRot(yaw);
        m.setYHeadRot(yaw);
        m.getLookControl().setLookAt(to.x, to.y, to.z);
    }

    private static void act(ServerLevel level, Mob m, Focus f, Station s, long now, int i) {
        long beat = now / EVERY + i;
        switch (f) {
            case BLADE -> {
                face(m, s.target);
                if (beat % 3 != 0) return;
                m.swing(InteractionHand.MAIN_HAND);
                level.playSound(null, BlockPos.containing(s.target), SoundEvents.WOOD_HIT, SoundSource.NEUTRAL, 0.5f, 0.8f + 0.1f * (beat % 4));
                level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.HAY_BLOCK.defaultBlockState()), s.target.x, s.target.y, s.target.z, 5, 0.25, 0.25, 0.25, 0.02);
            }
            case SHIELD -> {
                if (beat % 12 == 0) level.playSound(null, m, SoundEvents.SHIELD_BLOCK, SoundSource.NEUTRAL, 0.35f, 1);
                FormationService.stance(m, beat % 12 < 7 ? Stance.SHIELD_FRONT : Stance.NONE);
            }
            case THROW -> {
                face(m, s.target);
                if (beat % 7 == 0) shoot(level, m, s.target, now);
            }
            default -> { }
        }
    }

    private static void shoot(ServerLevel level, Mob m, Vec3 at, long now) {
        boolean bow = m.getMainHandItem().getItem() instanceof ProjectileWeaponItem;
        AbstractArrow a = bow ? new Arrow(level, m, new ItemStack(Items.ARROW), m.getMainHandItem()) : new PilumEntity(level, m,
                new ItemStack(m.getPersistentData().getCompound(UnitOutfitter.UNIT_KEY).getString("ability").equals("javelin") ? RRRegistries.JAVELIN.get() : RRRegistries.PILUM.get()));
        double dx = at.x - m.getX(), dz = at.z - m.getZ(), dy = at.y - a.getY(), far = Math.hypot(dx, dz);
        a.shoot(dx, dy + far * (bow ? 0.06 : 0.1), dz, bow ? 2.2f : 1.6f, (float) (5 - 4 * mastery(m, Focus.THROW)));       // the trained hit the middle
        a.setBaseDamage(0);
        a.pickup = AbstractArrow.Pickup.DISALLOWED;
        level.addFreshEntity(a);
        THROWN.put(a, now + 120);
        m.swing(InteractionHand.MAIN_HAND);
        level.playSound(null, m, bow ? SoundEvents.ARROW_SHOOT : SoundEvents.TRIDENT_THROW.value(), SoundSource.NEUTRAL, 0.5f, 1);
    }

    // ------------------------------------------------------------------ what it is good for

    /** Speed of the good marchers. */
    public static void apply(Mob m) {
        var a = m.getAttribute(Attributes.MOVEMENT_SPEED);
        if (a == null) return;
        a.removeModifier(SPEED);
        double v = TrainingRules.MARCH * mastery(m, Focus.MARCH);
        if (v > 0) a.addPermanentModifier(new AttributeModifier(SPEED, v, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
    }

    public static void onIncoming(LivingIncomingDamageEvent event) {
        LivingEntity target = event.getEntity();
        if (target.level().isClientSide) return;
        Entity by = event.getSource().getEntity(), direct = event.getSource().getDirectEntity();
        double m = 1;
        if (by != null && by.getPersistentData().contains(TAG)) {
            if (direct instanceof Projectile) m *= 1 + TrainingRules.THROW * mastery(by, Focus.THROW);
            else if (direct == by) m *= 1 + TrainingRules.BLADE * mastery(by, Focus.BLADE);
        }
        if (direct == by && by != null && target.getPersistentData().contains(TAG)) m *= 1 - TrainingRules.SHIELD * mastery(target, Focus.SHIELD);
        if (m != 1) event.setAmount((float) (event.getAmount() * m));
    }

    public static void clear() {
        KNOWN.clear();
        THROWN.clear();
    }

    /** Block that marks a station, for tests of the blueprint. */
    public static final List<Block> MARKERS = List.of(Blocks.STRIPPED_SPRUCE_WOOD, Blocks.TARGET, Blocks.SMOOTH_SANDSTONE, Blocks.PACKED_MUD);
}
