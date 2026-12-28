package io.github.iixtapout.rebuildrome.sea;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.entity.PartEntity;

import java.util.ArrayList;
import java.util.List;

/**
 * A ship or boat on its track ({@link Seaways}). It exists only while somebody is near enough to see it ({@link ShipService}); server and client each work out for
 * themselves where it is, so nothing is sent while it sails and nothing jerks.
 */
public final class ShipEntity extends Entity {
    /** Track and number on it as {@code track * 100 + number}; a moored one: −1 − its number in the list. */
    private static final EntityDataAccessor<Integer> WHICH = SynchedEntityData.defineId(ShipEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<CompoundTag> SHIFTS = SynchedEntityData.defineId(ShipEntity.class, EntityDataSerializers.COMPOUND_TAG);
    /** Top of the water. */
    public static final double WATER = 62.9;

    private final Plank[] planks = new Plank[7];
    private List<Seaways.Shift> shifts = List.of();
    private Seaways.Pose now;
    /** The client's own clock: it runs evenly and only leans towards that of the world, which is corrected in jumps. */
    private double clock = Double.NaN;
    /** Client: how far the sails are set, the mast laid down, the oars taken in (0…1), and as they were a tick ago; where the oars are in their stroke. */
    public float sail, sailO, mast, mastO, still, stillO, stroke, strokeO, list, listO;

    public ShipEntity(EntityType<? extends ShipEntity> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
        for (int i = 0; i < planks.length; i++) planks[i] = new Plank(this);
        setId(ENTITY_COUNTER.getAndAdd(planks.length + 1) + 1);
    }

    @Override
    public void setId(int id) {
        super.setId(id);
        for (int i = 0; i < planks.length; i++) if (planks[i] != null) planks[i].setId(id + i + 1);
    }

    // ------------------------------------------------------------------ which one she is

    /** A ship of a track, where she is at this moment; not yet in the world. */
    public static ShipEntity of(net.minecraft.server.level.ServerLevel level, Seaways.Track t, int ship) {
        ShipEntity s = new ShipEntity(io.github.iixtapout.rebuildrome.core.RRRegistries.SHIP.get(), level);
        s.be(t, ship);
        s.sail(level.getGameTime());
        return s;
    }

    void be(Seaways.Track t, int ship) { entityData.set(WHICH, t.index * 100 + ship); }
    void lie(int moored) { entityData.set(WHICH, -1 - moored); }

    public Seaways.Track track() {
        int w = entityData.get(WHICH);
        return w < 0 || w / 100 >= Seaways.tracks().size() ? null : Seaways.tracks().get(w / 100);
    }

    public int number() { return Math.max(0, entityData.get(WHICH)) % 100; }
    /** Number among the ships that always lie in a harbour, or -1. */
    public int berth() { return moored() == null ? -1 : -1 - entityData.get(WHICH); }

    private Seaways.Moored moored() { int w = -1 - entityData.get(WHICH); return w >= 0 && w < Seaways.moored().size() ? Seaways.moored().get(w) : null; }

    /** Null until the client has heard which ship this is. */
    public Seaways.Hull hull() {
        Seaways.Track t = track();
        if (t != null) return t.hull;
        Seaways.Moored m = moored();
        return m == null ? null : m.hull();
    }

    void shift(List<Seaways.Shift> list) {
        if (list.equals(shifts)) return;
        shifts = List.copyOf(list);
        CompoundTag t = new CompoundTag();
        ListTag l = new ListTag();
        for (Seaways.Shift s : list) { CompoundTag c = new CompoundTag(); c.putDouble("at", s.at()); c.putDouble("x", s.x()); c.putDouble("z", s.z()); c.putDouble("dx", s.dx()); c.putDouble("dz", s.dz()); c.putDouble("by", s.by()); l.add(c); }
        t.put("l", l);
        entityData.set(SHIFTS, t);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (key.equals(SHIFTS) && level().isClientSide) {
            List<Seaways.Shift> out = new ArrayList<>();
            for (Tag e : entityData.get(SHIFTS).getList("l", Tag.TAG_COMPOUND)) { CompoundTag c = (CompoundTag) e; out.add(new Seaways.Shift(c.getDouble("at"), c.getDouble("x"), c.getDouble("z"), c.getDouble("dx"), c.getDouble("dz"), c.getDouble("by"))); }
            shifts = out;
        }
    }

    // ------------------------------------------------------------------ sailing

    public Seaways.Pose pose(double time) {
        Seaways.Track t = track();
        if (t != null) return t.pose(number(), time, shifts);
        Seaways.Moored m = moored();
        return m == null ? null : new Seaways.Pose(m.x(), m.z(), m.yaw(), 0, 0, false);
    }

    /** Where she was a while ago, for the wake. */
    public Seaways.Pose before(double ticks) { return pose((Double.isNaN(clock) ? level().getGameTime() : clock) - ticks); }

    public Seaways.Pose now() { return now; }

    /** The stay she is in: at a quay, at anchor; null under way (and for those that always lie there). */
    public Seaways.Call call() { Seaways.Track t = track(); return t == null ? null : t.call(number(), level().getGameTime()); }

    /** Lies at a quay or jetty: one can go aboard and ashore. */
    public boolean docked() { Seaways.Call c = call(); return c != null && !c.kind().equals("road"); }

    /** The next bridge is so near that the mast has to come down. */
    private boolean bridge(double time) {
        Seaways.Track t = track();
        if (t == null || shifts.isEmpty()) return false;
        double at = t.hour(number(), time) / (t.period() / (double) t.n), way = t.along((int) at);
        for (Seaways.Shift s : shifts) { double q = Math.abs(way - s.at()); if (Math.min(q, t.length() - q) < t.hull.length() / 2 + 34) return true; }
        return false;
    }

    /** Puts her where she has to be at this tick. The server's {@link ShipService} calls it as well: a ship sails on though nobody loads the land around her. */
    void sail(double time) {
        Seaways.Pose p = pose(time);
        if (p == null) return;
        // a client that has not heard the right time yet would put her into land it does not have, where nothing moves any more: she waits instead
        if (level().isClientSide && !level().hasChunk(Mth.floor(p.x()) >> 4, Mth.floor(p.z()) >> 4)) return;
        float before = now == null ? p.yaw() : now.yaw();
        now = p;
        setPos(p.x(), WATER, p.z());
        setYRot(getYRot() + Mth.wrapDegrees(p.yaw() - getYRot()));
        turned = Mth.wrapDegrees(p.yaw() - before);
        lay();
    }

    private float turned;

    @Override
    public void tick() {
        super.baseTick();
        if (!level().isClientSide) return;                                                       // the service moves her
        long world = level().getGameTime();
        // the server tells the time once a second, or less often when it is busy: the ship makes up for the difference by sailing a little faster or slower, she never leaps
        if (Double.isNaN(clock) || Math.abs(world - clock) > 400) clock = world;
        else clock += 1 + Mth.clamp((world - clock) * 0.04, -0.7, 0.7);
        Vec3 was = position();
        float yaw = getYRot();
        sail(clock);
        if (now == null) return;
        sailO = sail; mastO = mast; stillO = still; strokeO = stroke; listO = list;
        boolean set = now.sails();
        if (tickCount <= 2) {                                                                    // as she comes into sight she has long been under way
            sailO = sail = set ? 1 : 0;
            mastO = mast = bridge(clock) ? 1 : 0;
            stillO = still = Math.abs(now.speed()) < 0.025 ? 1 : 0;
        }
        sail += Mth.clamp((set ? 1 : 0) - sail, -0.012f, 0.012f);
        mast += Mth.clamp((bridge(clock) ? 1 : 0) - mast, -0.014f, 0.014f);
        still += Mth.clamp((Math.abs(now.speed()) < 0.025 ? 1 : 0) - still, -0.05f, 0.05f);
        stroke += (float) (now.speed() * 0.85);
        list += (Mth.clamp(now.turn() * (float) now.speed() * 26, -5, 5) - list) * 0.08f;
        io.github.iixtapout.rebuildrome.client.stage.ShipDeck.carry(this, was, yaw);
    }

    /** Server positions are not needed. */
    @Override public void lerpTo(double x, double y, double z, float yaw, float pitch, int steps) {}

    /** The boxes one stands on and clicks at, laid along the keel. */
    private void lay() {
        Seaways.Hull h = hull();
        if (h == null) return;
        double a = Math.toRadians(getYRot()), sx = -Math.sin(a), sz = Math.cos(a);
        for (int i = 0; i < planks.length; i++) {
            double z = h.length() * ((i + 0.5) / planks.length - 0.5) * 0.94, w = Math.max(0.6, 2 * h.half(z) - 0.3);
            planks[i].fit((float) Math.min(w, h.length() / planks.length * 1.7 + 0.6), (float) h.deck(z));
            planks[i].move(getX() + sx * z, WATER, getZ() + sz * z);
        }
    }

    // ------------------------------------------------------------------ on board

    /** A place on board (x to the right of somebody who looks towards the bow … as the model has it: x to port) in the world, without the swell. */
    public Vec3 place(double x, double y, double z, float yaw) {
        double a = Math.toRadians(yaw), c = Math.cos(a), s = Math.sin(a);
        return new Vec3(getX() + x * c - z * s, getY() + y, getZ() + x * s + z * c);
    }

    @Override protected boolean canAddPassenger(Entity e) { return e instanceof Player && hull() != null && getPassengers().size() < hull().seats().length; }

    /** Who comes aboard looks towards the bow. */
    @Override
    protected void addPassenger(Entity e) {
        super.addPassenger(e);
        if (!level().isClientSide) return;
        e.setYRot(getYRot());
        e.yRotO = getYRot();
        e.setYHeadRot(getYRot());
        e.setXRot(4);
    }

    @Override
    protected void positionRider(Entity rider, MoveFunction move) {
        Seaways.Hull h = hull();
        int k = getPassengers().indexOf(rider);
        if (h == null || k < 0) return;
        double[] seat = h.seats()[Math.min(k, h.seats().length - 1)];
        Vec3 p = place(seat[0], seat[1], seat[2], getYRot());
        move.accept(rider, p.x, p.y - 0.55, p.z);
        rider.setYRot(rider.getYRot() + turned);
        rider.setYHeadRot(rider.getYHeadRot() + turned);
    }

    @Override
    public Vec3 getDismountLocationForPassenger(net.minecraft.world.entity.LivingEntity rider) {
        BlockPos p = ShipPassage.ashore(this);
        return p == null ? position().add(0, 1.6, 0) : Vec3.atBottomCenterOf(p);
    }

    InteractionResult clicked(Player p, InteractionHand hand) {
        if (hand == InteractionHand.MAIN_HAND && p instanceof ServerPlayer s) ShipPassage.open(s, this);
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    @Override public InteractionResult interact(Player p, InteractionHand hand) { return clicked(p, hand); }

    // ------------------------------------------------------------------ the rest

    @Override public boolean isMultipartEntity() { return true; }
    @Override public PartEntity<?>[] getParts() { return planks; }
    @Override protected void defineSynchedData(SynchedEntityData.Builder b) { b.define(WHICH, -1000000); b.define(SHIFTS, new CompoundTag()); }
    @Override public boolean isPickable() { return false; }
    @Override public boolean isPushable() { return false; }
    @Override public boolean isIgnoringBlockTriggers() { return true; }
    @Override public boolean hurt(DamageSource source, float amount) { return false; }
    @Override public boolean shouldBeSaved() { return false; }
    @Override public boolean shouldRiderSit() { return true; }
    @Override public boolean fireImmune() { return true; }
    @Override public AABB getBoundingBoxForCulling() { Seaways.Hull h = hull(); double r = h == null ? 4 : h.length() / 2 + 3; return new AABB(getX() - r, getY() - 3, getZ() - r, getX() + r, getY() + (h != null && h.length() > 20 ? 17 : 9), getZ() + r); }
    @Override public boolean shouldRenderAtSqrDistance(double d) { Seaways.Hull h = hull(); double r = h != null && h.length() > 20 ? 320 : 170; return d < r * r; }
    @Override protected void readAdditionalSaveData(CompoundTag t) {}
    @Override protected void addAdditionalSaveData(CompoundTag t) {}

    /** A piece of the deck. */
    public static final class Plank extends PartEntity<ShipEntity> {
        private EntityDimensions size = EntityDimensions.fixed(1, 1);

        Plank(ShipEntity ship) { super(ship); }

        void fit(float w, float h) {
            if (Math.abs(size.width() - w) < 0.01f && Math.abs(size.height() - h) < 0.01f) return;
            size = EntityDimensions.fixed(w, Math.max(0.1f, h));
            refreshDimensions();
        }

        void move(double x, double y, double z) { setOldPosAndRot(); setPos(x, y, z); }

        @Override public EntityDimensions getDimensions(Pose pose) { return size; }
        @Override public boolean isPickable() { return true; }
        @Override public boolean canBeCollidedWith() { return true; }
        @Override public boolean hurt(DamageSource source, float amount) { return false; }
        @Override public boolean is(Entity e) { return this == e || getParent() == e; }
        @Override public InteractionResult interact(Player p, InteractionHand hand) { return getParent().clicked(p, hand); }
        @Override public boolean shouldBeSaved() { return false; }
        @Override protected void defineSynchedData(SynchedEntityData.Builder b) {}
        @Override protected void readAdditionalSaveData(CompoundTag t) {}
        @Override protected void addAdditionalSaveData(CompoundTag t) {}
    }
}
