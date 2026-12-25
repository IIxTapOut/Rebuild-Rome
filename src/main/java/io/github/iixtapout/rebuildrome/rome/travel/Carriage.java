package io.github.iixtapout.rebuildrome.rome.travel;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

/** A covered travelling wagon with two horses and its driver, waiting by the road; {@link CarriageService} puts it there and takes it away. */
public final class Carriage extends Entity {
    private static final EntityDataAccessor<Integer> LOOK = SynchedEntityData.defineId(Carriage.class, EntityDataSerializers.INT);
    /** Where it waits: −1 = Rome, otherwise the colony. */
    public int place = Integer.MIN_VALUE;
    /** The service says every few seconds that it is still wanted. */
    int heard;

    public Carriage(EntityType<? extends Carriage> type, Level level) {
        super(type, level);
        noPhysics = true;
    }

    public void look(int n) { entityData.set(LOOK, n); }
    public int look() { return entityData.get(LOOK); }

    @Override
    public void tick() {
        super.baseTick();
        if (!level().isClientSide && tickCount - heard > 300) discard();
    }

    @Override
    public InteractionResult interact(Player p, InteractionHand hand) {
        if (hand == InteractionHand.MAIN_HAND && p instanceof ServerPlayer s) CarriageService.open(s, this);
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    @Override protected void defineSynchedData(SynchedEntityData.Builder b) { b.define(LOOK, 0); }
    @Override public boolean isPickable() { return true; }
    @Override public boolean isPushable() { return false; }
    @Override public boolean canBeCollidedWith() { return true; }
    @Override public boolean isIgnoringBlockTriggers() { return true; }
    @Override public boolean hurt(DamageSource source, float amount) { return false; }
    @Override public boolean shouldBeSaved() { return false; }
    @Override public AABB getBoundingBoxForCulling() { return getBoundingBox().inflate(3, 1, 3); }
    @Override public boolean shouldRenderAtSqrDistance(double d) { return d < 160 * 160; }
    @Override protected void readAdditionalSaveData(CompoundTag t) {}
    @Override protected void addAdditionalSaveData(CompoundTag t) {}
}
