package io.github.iixtapout.rebuildrome.life;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.ArrayDeque;
import java.util.Optional;

/**
 * One of the people in the streets. Deliberately no {@code Mob}: no path finding, no collisions, no effects, nothing that is
 * saved. It walks along the ways {@link WalkMap} has worked out and does what its plan says; {@link Crowd} makes the plans.
 */
public final class Townsman extends Entity {
    public enum Wardrobe { MAN, WOMAN, TOGA, ELDER, WATCHMAN, BOY, GIRL, SOLDIER;
        public boolean child() { return this == BOY || this == GIRL; }
        public boolean robe() { return this == WOMAN || this == TOGA || this == ELDER; }
    }

    public enum Pose { STAND, SIT, TALK, LISTEN, PRAY, DRAW, TRADE, CALL, WAVE, FEAR }

    private static final EntityDataAccessor<Integer> LOOK = SynchedEntityData.defineId(Townsman.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Byte> POSE = SynchedEntityData.defineId(Townsman.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<ItemStack> HAND = SynchedEntityData.defineId(Townsman.class, EntityDataSerializers.ITEM_STACK);
    private static final EntityDataAccessor<ItemStack> LOAD = SynchedEntityData.defineId(Townsman.class, EntityDataSerializers.ITEM_STACK);
    private static final EntityDataAccessor<Optional<Component>> SPEECH = SynchedEntityData.defineId(Townsman.class, EntityDataSerializers.OPTIONAL_COMPONENT);

    // ------------------------------------------------------------------ server: what he is about
    Director crowd;
    LifeRules.Role role;
    double pace = 0.075, lane = 0.5, speed;
    boolean hurry;
    final ArrayDeque<Step> plan = new ArrayDeque<>();
    /** Walks beside somebody else; his plan then only counts when he is alone again. */
    Townsman leader;
    int file;
    Spot spot;
    int ticks, stuck, lost, quiet, greeted;
    int route;
    /** Column of the map he last had under his feet. */
    int ground = -1;
    /** Behind a door; has arrived where he stays. */
    boolean inside, there;
    double[] target;
    /** One of those who are known by name (id), and the building he is near. */
    String regular;
    String haunt = "";
    int targetTicks;

    /**
     * @param go    destination (GO, IN, OUT); {@code ticks} how long (DO, IN: until he comes out again, −1 = for good)
     */
    record Step(What what, Spot spot, Door door, int ticks, Pose pose, ItemStack hand, ItemStack load) {
        enum What { GO, DO, IN, OUT, PLAY }
        static Step go(Spot s) { return new Step(What.GO, s, null, 0, Pose.STAND, null, null); }
        static Step go(Door d) { return new Step(What.GO, null, d, 0, Pose.STAND, null, null); }
        static Step stay(Spot s, int ticks, Pose p) { return new Step(What.DO, s, null, ticks, p, null, null); }
        static Step in(Door d, int ticks) { return new Step(What.IN, null, d, ticks, Pose.STAND, null, null); }
        static Step out(Door d) { return new Step(What.OUT, null, d, 0, Pose.STAND, null, null); }
        /** What he carries from here on; null leaves it as it is. */
        Step with(ItemStack hand, ItemStack load) { return new Step(what, spot, door, ticks, pose, hand, load); }
    }

    public String regular() { return regular; }

    /** Joins a scene; without one he is gone at once. */
    public void joins(Director d) { crowd = d; }
    public LifeRules.Role role() { return role; }
    /** Behind a door at the moment. */
    public boolean isInside() { return inside; }
    /** For the log. */
    public String describe() {
        Step s = plan.peekFirst();
        return role + "/" + wardrobe() + (leader != null ? " follows " + leader.getId() : "") + (s == null ? " idle" : " " + s.what() + (s.spot() != null ? " " + s.spot().kind + " at " + (int) s.spot().x + "," + (int) s.spot().y + "," + (int) s.spot().z : "")
                + (s.door() != null ? " " + s.door().use() : "")) + " ticks " + ticks + " stuck " + stuck + " route " + route + (inside ? " inside" : "") + " " + pose() + String.format(java.util.Locale.ROOT, " (%.1f %.1f %.1f)", getX(), getY(), getZ());
    }

    /** What he is at, for tests and the console: kind of the place, or null. */
    public Spot.Kind at() { return spot != null && pose() != Pose.STAND ? spot.kind : null; }

    // ------------------------------------------------------------------ client: how it looks
    private float headYaw, headYawO;
    private int lerpSteps;
    private double lerpX, lerpY, lerpZ;
    private float lerpYaw, lerpHead;
    public float stride, strideO, swing, swingO;
    public int poseSince;

    public Townsman(EntityType<? extends Townsman> type, Level level) {
        super(type, level);
        noPhysics = true;
        blocksBuilding = false;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder b) {
        b.define(LOOK, 0);
        b.define(POSE, (byte) 0);
        b.define(HAND, ItemStack.EMPTY);
        b.define(LOAD, ItemStack.EMPTY);
        b.define(SPEECH, Optional.empty());
    }

    /** @param people 1 = a speaker, whose words can be read from afar */
    public void look(Wardrobe w, int variant, int people) { entityData.set(LOOK, w.ordinal() | variant << 4 | people << 8 | entityData.get(LOOK) & ~0xFFF); }
    /** Clothes of other peoples, first parts of the names of their textures. */
    public static final java.util.List<String> FOLKS = java.util.List.of("", "north", "nile", "punic");
    public void folk(String f) { entityData.set(LOOK, entityData.get(LOOK) & 0xFFF | Math.max(0, FOLKS.indexOf(f)) << 12); }
    public int folk() { return (entityData.get(LOOK) >> 12) % FOLKS.size(); }
    public Wardrobe wardrobe() { return Wardrobe.values()[(entityData.get(LOOK) & 15) % Wardrobe.values().length]; }
    public int variant() { return entityData.get(LOOK) >> 4 & 15; }
    public int people() { return entityData.get(LOOK) >> 8 & 15; }

    public Pose pose() { return Pose.values()[entityData.get(POSE)]; }
    public void pose(Pose p) { entityData.set(POSE, (byte) p.ordinal()); }

    public ItemStack hand() { return entityData.get(HAND); }
    /** Carried on the head or the shoulder. */
    public ItemStack load() { return entityData.get(LOAD); }
    public void carry(ItemStack hand, ItemStack load) {
        if (hand != null) entityData.set(HAND, hand);
        if (load != null) entityData.set(LOAD, load);
    }

    public Component speech() { return entityData.get(SPEECH).orElse(null); }
    public void say(Component c, int ticks) {
        entityData.set(SPEECH, Optional.of(c));
        quiet = ticks;
    }

    // ------------------------------------------------------------------ ticking

    @Override
    public void tick() {
        if (level().isClientSide) { clientTick(); return; }
        if (crowd == null || !crowd.has(this)) { discard(); return; }     // nobody's: left over from somewhere
        if (quiet > 0 && --quiet == 0) entityData.set(SPEECH, Optional.empty());
        crowd.drive(this);
    }

    /** Walks towards a point; true when he is there. */
    public boolean approach(double x, double z, double y, double v, boolean face) {
        double dx = x - getX(), dz = z - getZ(), far = Math.hypot(dx, dz);
        if (far < 0.04) { speed = 0; settle(x, z, y); return true; }
        float want = (float) Math.toDegrees(Math.atan2(-dx, dz));
        float off = Mth.wrapDegrees(want - getYRot());
        // he turns on the spot before he sets off, and slows down in sharp bends
        float turn = Mth.clamp(off, -14, 14);
        if (face) setYRot(getYRot() + turn);
        double most = !face ? v : Math.abs(off) > 100 ? 0 : Math.abs(off) > 50 ? v * 0.55 : v;
        speed += Mth.clamp(most - speed, -0.02, 0.012);
        double s = Math.min(far, speed);
        if (s < 0.001) return false;
        // the last steps straight to the point, otherwise where he looks: a gentle curve
        double a = Math.toRadians(getYRot()), mx = far < 0.8 || !face ? dx / far : -Math.sin(a), mz = far < 0.8 || !face ? dz / far : Math.cos(a);
        settle(getX() + mx * s, getZ() + mz * s, y);
        return Math.hypot(x - getX(), z - getZ()) < 0.05;
    }

    /** Moves there; up and down he goes by and by, like somebody on stairs. */
    public void settle(double x, double z, double y) {
        double dy = y - getY(), run = speed * 1.4;
        setPos(x, getY() + (Math.abs(dy) > 2.2 ? dy : Mth.clamp(dy, -Math.max(0.16, run), Math.max(0.13, run))), z);
    }

    public void lookTo(float yaw) { headYaw = getYRot() + Mth.clamp(Mth.wrapDegrees(yaw - getYRot()), -68, 68); }

    public void turn(float yaw) { setYRot(getYRot() + Mth.clamp(Mth.wrapDegrees(yaw - getYRot()), -11, 11)); }

    @Override public float getYHeadRot() { return headYaw; }
    @Override public void setYHeadRot(float yaw) { headYaw = yaw; }
    /** For a picture of him: looks there at once. */
    public void face(float yaw) { headYaw = headYawO = yaw; }
    public float headYaw(float partial) { return Mth.rotLerp(partial, headYawO, headYaw); }

    // ------------------------------------------------------------------ client

    private void clientTick() {
        headYawO = headYaw;
        if (lerpSteps > 0) {
            double k = 1.0 / lerpSteps;
            setPos(Mth.lerp(k, getX(), lerpX), Mth.lerp(k, getY(), lerpY), Mth.lerp(k, getZ(), lerpZ));
            setYRot((float) Mth.rotLerp(k, getYRot(), lerpYaw));
            lerpSteps--;
        }
        headYaw = Mth.rotLerp(0.3f, headYaw, lerpHead);
        strideO = stride;
        swingO = swing;
        double far = Math.hypot(getX() - xo, getZ() - zo);
        swing += ((float) Math.min(1, far * 9) - swing) * 0.35f;
        stride += (float) Math.min(0.5, far) * (wardrobe().child() ? 3.4f : 2.5f);
        poseSince++;
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (POSE.equals(key)) poseSince = 0;
        if (LOOK.equals(key)) refreshDimensions();
    }

    @Override
    public void lerpTo(double x, double y, double z, float yaw, float pitch, int steps) {
        lerpX = x;
        lerpY = y;
        lerpZ = z;
        lerpYaw = yaw;
        lerpSteps = steps + 1;
        if (tickCount < 2) { setPos(x, y, z); setYRot(yaw); lerpSteps = 0; }
    }

    @Override public void lerpHeadTo(float yaw, int pitch) { lerpHead = yaw; if (tickCount < 2) headYaw = headYawO = yaw; }
    @Override public double lerpTargetX() { return lerpSteps > 0 ? lerpX : getX(); }
    @Override public double lerpTargetY() { return lerpSteps > 0 ? lerpY : getY(); }
    @Override public double lerpTargetZ() { return lerpSteps > 0 ? lerpZ : getZ(); }
    @Override public float lerpTargetYRot() { return lerpSteps > 0 ? lerpYaw : getYRot(); }

    @Override
    public void recreateFromPacket(net.minecraft.network.protocol.game.ClientboundAddEntityPacket p) {
        super.recreateFromPacket(p);
        headYaw = headYawO = lerpHead = p.getYHeadRot();
    }

    // ------------------------------------------------------------------ the player

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (player instanceof ServerPlayer p && crowd != null) crowd.addressed(this, p);
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    /** Nobody kills townspeople; who raises a hand against one sees the street empty. */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (!level().isClientSide && crowd != null && source.getEntity() != null) crowd.scare((ServerLevel) level(), this);
        return false;
    }

    @Override public boolean isPickable() { return !isRemoved(); }
    @Override public boolean isPushable() { return false; }
    @Override public boolean canBeCollidedWith() { return false; }
    @Override public boolean isIgnoringBlockTriggers() { return true; }
    @Override protected MovementEmission getMovementEmission() { return MovementEmission.NONE; }
    @Override public boolean shouldBeSaved() { return false; }
    @Override protected void readAdditionalSaveData(CompoundTag t) {}
    @Override protected void addAdditionalSaveData(CompoundTag t) {}
    @Override public net.minecraft.world.entity.EntityDimensions getDimensions(net.minecraft.world.entity.Pose p) {
        return entityData != null && wardrobe().child() ? super.getDimensions(p).scale(0.68f) : super.getDimensions(p);
    }
}
