package io.github.iixtapout.rebuildrome.military.combat;

import io.github.iixtapout.rebuildrome.core.RRRegistries;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;

/**
 * A thrown pilum or javelin. Heavy, short range; a pilum that hits a raised shield makes it useless for a moment
 * (the soft iron shank bends in it – the reason the Romans threw them before the clash).
 */
public class PilumEntity extends AbstractArrow {
    public PilumEntity(EntityType<? extends PilumEntity> type, Level level) {
        super(type, level);
    }

    public PilumEntity(Level level, LivingEntity thrower, ItemStack stack) {
        super(RRRegistries.PILUM_ENTITY.get(), thrower, level, stack, null);
    }

    @Override
    protected ItemStack getDefaultPickupItem() {
        return new ItemStack(RRRegistries.PILUM.get());
    }

    @Override
    protected void onHitEntity(EntityHitResult hit) {
        if (hit.getEntity() instanceof Player p && p.isBlocking()) p.disableShield();
        super.onHitEntity(hit);
    }

    @Override
    protected SoundEvent getDefaultHitGroundSoundEvent() {
        return SoundEvents.TRIDENT_HIT_GROUND;
    }

    /** A real pilum (not a light javelin). */
    boolean heavy() {
        return getPickupItemStackOrigin().is(RRRegistries.PILUM.get());
    }

    /** The stack it shows (pilum or javelin look). */
    public ItemStack shownItem() {
        return getPickupItemStackOrigin();
    }
}
