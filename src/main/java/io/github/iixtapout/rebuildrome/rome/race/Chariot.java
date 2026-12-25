package io.github.iixtapout.rebuildrome.rome.race;

import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * A quadriga with its four horses, one entity. It has no mind of its own: races and triumphs move it ({@link #drive}). A player can stand on
 * it in place of the driver.
 */
public final class Chariot extends Entity {
    /** Stable 0-3 (white, red, blue, green), 4 = the gilded one of a triumph; horses in bits 4-7; 1 << 8 = without a driver. */
    private static final EntityDataAccessor<Integer> LOOK = SynchedEntityData.defineId(Chariot.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> WRECK = SynchedEntityData.defineId(Chariot.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Float> DRIFT = SynchedEntityData.defineId(Chariot.class, EntityDataSerializers.FLOAT);

    /** Client: way the wheels have rolled, speed, how far it has fallen over, how far it slides. */
    public float roll, rollO, pace, fallen, fallenO, slide;
    private int lerpSteps;
    private double lerpX, lerpY, lerpZ;
    private float lerpYaw;
    /** Whoever moves it says so every tick, or it is gone. */
    private int heard;

    public Chariot(EntityType<? extends Chariot> type, Level level) {
        super(type, level);
        noPhysics = true;
        blocksBuilding = false;
    }

    public void look(int stable, int horses, boolean driver) { entityData.set(LOOK, stable | horses << 4 | (driver ? 0 : 1 << 8)); }
    public int stable() { return entityData.get(LOOK) & 15; }
    public int horses() { return entityData.get(LOOK) >> 4 & 15; }
    public boolean driver() { return (entityData.get(LOOK) >> 8 & 1) == 0 && getPassengers().isEmpty(); }
    public boolean wreck() { return entityData.get(WRECK); }
    public void wreck(boolean on) { entityData.set(WRECK, on); }
    public float drift() { return entityData.get(DRIFT); }

    /** Puts it there. */
    public void drive(Vec3 at, float yaw, float drift) {
        heard = tickCount;
        setPos(at);
        setYRot(yaw);
        if (Math.abs(drift - drift()) > 0.05f) entityData.set(DRIFT, drift);
    }

    @Override
    public void tick() {
        super.baseTick();
        if (!level().isClientSide) {
            if (tickCount - heard > 60) discard();
            return;
        }
        double x0 = getX(), z0 = getZ();
        if (lerpSteps > 0) {
            double k = 1.0 / lerpSteps;
            setPos(Mth.lerp(k, getX(), lerpX), Mth.lerp(k, getY(), lerpY), Mth.lerp(k, getZ(), lerpZ));
            setYRot((float) Mth.rotLerp(k, getYRot(), lerpYaw));
            lerpSteps--;
        }
        rollO = roll;
        fallenO = fallen;
        float far = (float) Math.hypot(getX() - x0, getZ() - z0);
        pace += (Math.min(far, 1.5f) - pace) * 0.35f;
        roll += far;
        fallen += ((wreck() ? 1 : 0) - fallen) * 0.16f;
        slide += (drift() - slide) * 0.2f;
        if (pace > 0.25f && random.nextFloat() < pace * 0.8f || wreck() && pace > 0.05f) {
            double a = Math.toRadians(getYRot()), side = random.nextBoolean() ? 0.8 : -0.8;
            var sand = level().getBlockState(getOnPos());
            level().addParticle(new BlockParticleOption(ParticleTypes.BLOCK, sand.isAir() ? Blocks.SAND.defaultBlockState() : sand), getX() + Math.cos(a) * side + Math.sin(a) * 0.5, getY() + 0.1, getZ() + Math.sin(a) * side - Math.cos(a) * 0.5, Math.sin(a) * pace * 2, 0.6 + pace, -Math.cos(a) * pace * 2);
            if (slide > 0.25f || wreck()) level().addParticle(ParticleTypes.CLOUD, getX() - Math.cos(a) * side, getY() + 0.2, getZ() - Math.sin(a) * side, 0, 0.03, 0);
        }
    }

    @Override protected void defineSynchedData(SynchedEntityData.Builder b) { b.define(LOOK, 0); b.define(WRECK, false); b.define(DRIFT, 0f); }

    @Override
    public void lerpTo(double x, double y, double z, float yaw, float pitch, int steps) {
        lerpX = x;
        lerpY = y;
        lerpZ = z;
        lerpYaw = yaw;
        lerpSteps = 3;
        if (tickCount < 2) { setPos(x, y, z); setYRot(yaw); lerpSteps = 0; }
    }

    @Override public double lerpTargetX() { return lerpSteps > 0 ? lerpX : getX(); }
    @Override public double lerpTargetY() { return lerpSteps > 0 ? lerpY : getY(); }
    @Override public double lerpTargetZ() { return lerpSteps > 0 ? lerpZ : getZ(); }
    @Override public float lerpTargetYRot() { return lerpSteps > 0 ? lerpYaw : getYRot(); }

    // ------------------------------------------------------------------ whoever stands on it

    @Override protected boolean canAddPassenger(Entity e) { return getPassengers().isEmpty(); }
    @Override public boolean shouldRiderSit() { return false; }
    @Override protected Vec3 getPassengerAttachmentPoint(Entity e, net.minecraft.world.entity.EntityDimensions d, float scale) { return new Vec3(0, 0.76 + e.getVehicleAttachmentPoint(this).y, -0.12).yRot(-getYRot() * Mth.DEG_TO_RAD); }

    /** He is turned with the chariot. */
    @Override
    protected void positionRider(Entity rider, MoveFunction move) {
        super.positionRider(rider, move);
        float turn = Mth.wrapDegrees(getYRot() - yRotO);
        if (Math.abs(turn) < 30) { rider.setYRot(rider.getYRot() + turn); rider.setYHeadRot(rider.getYHeadRot() + turn); }
        rider.setYBodyRot(getYRot());
    }

    @Override public Vec3 getDismountLocationForPassenger(net.minecraft.world.entity.LivingEntity e) { return new Vec3(getX(), getY() + 0.1, getZ()); }
    @Override public AABB getBoundingBoxForCulling() { return getBoundingBox().inflate(4, 1, 4); }
    @Override public boolean shouldRenderAtSqrDistance(double d) { return d < 220 * 220; }
    @Override public boolean isPickable() { return false; }
    @Override public boolean isPushable() { return false; }
    @Override public boolean isIgnoringBlockTriggers() { return true; }
    @Override public boolean shouldBeSaved() { return false; }
    @Override protected void readAdditionalSaveData(CompoundTag t) {}
    @Override protected void addAdditionalSaveData(CompoundTag t) {}
}
