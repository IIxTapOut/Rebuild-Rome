package io.github.iixtapout.rebuildrome.siege;

import io.github.iixtapout.rebuildrome.core.RRRegistries;
import io.github.iixtapout.rebuildrome.integration.Integrations;
import io.github.iixtapout.rebuildrome.military.ai.GoalSwap;
import io.github.iixtapout.rebuildrome.military.campaign.MarchGoal;
import io.github.iixtapout.rebuildrome.military.gear.UnitOutfitter;
import io.github.iixtapout.rebuildrome.military.tactics.FormationService;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Aries, the battering ram: a beam with an iron head under a roof of hides, on four wheels. It does nothing without men: up to six soldiers
 * push it and swing the beam, its owner may lend a hand. It goes for the nearest shut gate of the enemy or follows its owner.
 */
public final class BatteringRam extends PathfinderMob {
    public enum Mode { FOLLOW, ATTACK, STAND }

    /** Middle of the ram to the gate while it strikes. */
    static final double REACH = 2.9;
    private static final double SIGHT = 80;
    private static final byte SWING = 60;

    private UUID owner;
    /** Realm whose men push it (scoreboard team). */
    private String army = "";
    private Mode mode = Mode.ATTACK;
    private final List<Mob> crew = new ArrayList<>();
    private int hands, cycle = -1, idle, nav;
    /** Client: ticks since the beam was drawn back. */
    public int swing = 1000;

    public BatteringRam(EntityType<? extends BatteringRam> type, Level level) {
        super(type, level);
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder attributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 160).add(Attributes.MOVEMENT_SPEED, 0.2).add(Attributes.KNOCKBACK_RESISTANCE, 1)
                .add(Attributes.STEP_HEIGHT, 1.1).add(Attributes.ARMOR, 6).add(Attributes.FOLLOW_RANGE, 96);
    }

    /** @param owner the player it belongs to, or null for an army without one */
    public static BatteringRam place(ServerLevel level, Vec3 at, float yaw, UUID owner, String army, Mode mode) {
        BatteringRam r = RRRegistries.BATTERING_RAM.get().create(level);
        if (r == null) return null;
        r.moveTo(at.x, at.y, at.z, yaw, 0);
        r.yBodyRot = r.yHeadRot = yaw;
        r.owner = owner;
        r.army = army == null ? "" : army;
        r.mode = mode;
        level.addFreshEntity(r);
        if (!r.army.isEmpty()) Integrations.factions().assignToFaction(r, r.army);
        level.playSound(null, r.blockPosition(), SoundEvents.WOOD_PLACE, SoundSource.BLOCKS, 1.5f, 0.6f);
        return r;
    }

    public UUID owner() { return owner; }
    public String army() { return army; }
    public Mode mode() { return mode; }
    public int hands() { return hands; }
    public List<Mob> crew() { return crew; }

    // ------------------------------------------------------------------ work

    @Override
    protected void customServerAiStep() {
        ServerLevel level = (ServerLevel) level();
        Player boss = owner == null ? null : level.getPlayerByUUID(owner);
        TownGate gate = mode == Mode.ATTACK ? target(level) : null;
        boolean busy = gate != null || mode == Mode.FOLLOW && boss != null;
        if (tickCount % 10 == 0) muster(level, busy);
        hands = crew.size() + (boss != null && !boss.isSpectator() && boss.distanceToSqr(this) < 3.8 * 3.8 ? 2 : 0);
        idle = busy && hands >= SiegeRules.LEAST ? 0 : idle + 1;
        if (owner == null && idle > 900) { discard(); return; }        // the army has gone or fallen
        if (gate == null) cycle = -1;
        if (!busy || hands < SiegeRules.LEAST) { getNavigation().stop(); return; }
        if (gate != null) {
            Vec3 at = gate.before(REACH);
            double far = Math.hypot(at.x - getX(), at.z - getZ());
            float face = (float) Math.toDegrees(Math.atan2(gate.out.getStepX(), -gate.out.getStepZ()));
            if (far > 1.0) { cycle = -1; roll(gate.before(far > 9 ? 7 : REACH), hands); return; }
            getNavigation().stop();
            setYRot(Mth.approachDegrees(getYRot(), face, 4));
            yBodyRot = yHeadRot = getYRot();
            Vec3 m = getDeltaMovement();
            setDeltaMovement(Mth.clamp((at.x - getX()) * 0.2, -0.05, 0.05), m.y, Mth.clamp((at.z - getZ()) * 0.2, -0.05, 0.05));
            if (Mth.degreesDifferenceAbs(getYRot(), face) > 12) return;
            if (++cycle >= SiegeRules.SWING) cycle = 0;
            if (cycle == 0) level.broadcastEntityEvent(this, SWING);
            if (cycle == HIT) GateService.hit(level, gate, SiegeRules.blow(hands), owner != null && boss != null ? boss : this);
        } else if (boss != null) {
            if (distanceToSqr(boss) > 6 * 6) roll(boss.position(), hands); else getNavigation().stop();
        }
    }

    /** Tick of the swing at which the head strikes. */
    public static final int HIT = 30;

    private void roll(Vec3 to, int hands) {
        // a mob of speed v ends up at v² / 0.454 blocks per tick
        double modifier = Math.sqrt(0.454 * SiegeRules.pace(hands)) / Math.max(0.01, getAttributeValue(Attributes.MOVEMENT_SPEED));
        if (--nav <= 0 || getNavigation().isDone()) { getNavigation().moveTo(to.x, to.y, to.z, modifier); nav = 30; }
        else getNavigation().setSpeedModifier(modifier);
        if (tickCount % 5 == 0) {
            brushwood();
            if (getDeltaMovement().horizontalDistanceSqr() > 1e-4 && tickCount % 20 == 0) playSound(SoundEvents.MINECART_INSIDE, 0.35f, 0.5f);
        }
    }

    /** Twigs and saplings do not stop it. */
    private void brushwood() {
        for (BlockPos p : BlockPos.betweenClosed(BlockPos.containing(getBoundingBox().inflate(0.6, 0, 0.6).getMinPosition()), BlockPos.containing(getBoundingBox().inflate(0.6, 0.4, 0.6).getMaxPosition()))) {
            var s = level().getBlockState(p);
            if (s.is(BlockTags.LEAVES) || s.is(BlockTags.SAPLINGS)) level().destroyBlock(p, false);
        }
    }

    private TownGate target(ServerLevel level) {
        TownGate best = null;
        double bd = SIGHT * SIGHT;
        for (TownGate g : SiegeState.get(level).gates()) {
            if (!g.holds() || army.isEmpty()) continue;
            double d = g.foot.distToCenterSqr(position());
            if (d < bd && SiegeWorks.hostile(level, g, army)) { bd = d; best = g; }
        }
        return best;
    }

    /** Calls men to the beams, sends those away who are needed elsewhere. */
    private void muster(ServerLevel level, boolean busy) {
        crew.removeIf(m -> {
            boolean go = !busy || !m.isAlive() || m.isRemoved() || !(GoalSwap.active(m) instanceof CrewGoal c && c.ram == this) || m.distanceToSqr(this) > 20 * 20
                    || m.hurtTime > 0 && m.getLastHurtByMob() != null && m.getLastHurtByMob().distanceToSqr(m) < 9;       // somebody is at his throat
            if (go) GoalSwap.giveBack(m, CrewGoal.class);
            return go;
        });
        if (!busy || crew.size() >= SiegeRules.CREW) return;
        List<Mob> men = level.getEntitiesOfClass(Mob.class, getBoundingBox().inflate(14, 5, 14), m -> m != this && fit(m));
        men.sort(java.util.Comparator.comparingDouble(m -> m.distanceToSqr(this)));
        for (Mob m : men) {
            if (crew.size() >= SiegeRules.CREW) break;
            if (GoalSwap.active(m) instanceof MarchGoal g) { g.stop(); GoalSwap.giveBack(m, MarchGoal.class); }
            m.setTarget(null);
            int slot = 0;
            while (taken(slot)) slot++;
            if (GoalSwap.take(m, new CrewGoal(m, this, slot))) crew.add(m);
        }
    }

    private boolean taken(int slot) {
        for (Mob m : crew) if (GoalSwap.active(m) instanceof CrewGoal c && c.slot == slot) return true;
        return false;
    }

    private boolean fit(Mob m) {
        if (!m.isAlive() || m.isPassenger() || m.isVehicle() || !FormationService.linesman(m) || FormationService.of(m) != null) return false;
        if (m.getTarget() != null && m.getTarget().isAlive() && m.getTarget().distanceToSqr(m) < 7 * 7 && m.hasLineOfSight(m.getTarget())) return false;
        var busy = GoalSwap.active(m);
        if (busy != null && !(busy instanceof MarchGoal)) return false;
        return owner != null ? Integrations.units().isOwnedBy(m, owner) : m.getTeam() != null && m.getTeam().getName().equals(army) && !Integrations.units().owned(m);
    }

    // ------------------------------------------------------------------ orders

    @Override
    protected InteractionResult mobInteract(Player p, InteractionHand hand) {
        if (owner == null || !owner.equals(p.getUUID()) || hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (!(p instanceof ServerPlayer sp)) return InteractionResult.SUCCESS;
        if (p.isSecondaryUseActive()) {
            if (getHealth() < getMaxHealth() * 0.5f) { sp.displayClientMessage(Component.translatable("rebuildrome.ram.damaged").withStyle(ChatFormatting.RED), true); return InteractionResult.CONSUME; }
            sp.getInventory().placeItemBackInInventory(new ItemStack(RRRegistries.RAM_KIT.get()));
            discard();
            return InteractionResult.CONSUME;
        }
        mode = switch (mode) { case FOLLOW -> Mode.ATTACK; case ATTACK -> Mode.STAND; case STAND -> Mode.FOLLOW; };
        String word = mode == Mode.ATTACK && target((ServerLevel) level()) == null ? "attack_none" : mode.name().toLowerCase(java.util.Locale.ROOT);
        sp.displayClientMessage(Component.translatable("rebuildrome.ram." + word, SiegeRules.LEAST).withStyle(ChatFormatting.GOLD), true);
        return InteractionResult.CONSUME;
    }

    @Override
    public void remove(RemovalReason reason) {
        crew.forEach(m -> GoalSwap.giveBack(m, CrewGoal.class));
        crew.clear();
        super.remove(reason);
    }

    // ------------------------------------------------------------------ wood and hides

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (source.is(DamageTypeTags.IS_FALL) || source.is(DamageTypeTags.IS_DROWNING)) return false;
        if (source.getEntity() instanceof Player p && p.getUUID().equals(owner)) return false;
        if (source.is(DamageTypeTags.IS_PROJECTILE)) amount *= 0.2f;                 // wet hides
        return super.hurt(source, amount);
    }

    @Override protected void tickDeath() {
        if (level() instanceof ServerLevel l) {
            l.sendParticles(new net.minecraft.core.particles.BlockParticleOption(net.minecraft.core.particles.ParticleTypes.BLOCK, net.minecraft.world.level.block.Blocks.SPRUCE_LOG.defaultBlockState()),
                    getX(), getY() + 1, getZ(), 60, 0.9, 0.7, 0.9, 0.05);
            l.playSound(null, blockPosition(), SoundEvents.ZOMBIE_BREAK_WOODEN_DOOR, SoundSource.BLOCKS, 1.5f, 0.7f);
            remove(RemovalReason.KILLED);
        }
    }

    @Override public boolean isPushable() { return false; }
    @Override protected void doPush(Entity e) {}
    @Override public boolean removeWhenFarAway(double d) { return false; }
    @Override public boolean canBeLeashed() { return false; }
    @Override protected SoundEvent getHurtSound(DamageSource s) { return SoundEvents.ZOMBIE_ATTACK_WOODEN_DOOR; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.ZOMBIE_BREAK_WOODEN_DOOR; }
    @Override protected float getSoundVolume() { return 0.5f; }
    @Override public boolean isAffectedByPotions() { return false; }

    @Override
    public void handleEntityEvent(byte id) {
        if (id == SWING) swing = 0; else super.handleEntityEvent(id);
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            swing++;
            if (swing == HIT) for (int i = 0; i < 12; i++) {
                double r = Math.toRadians(yBodyRot), x = getX() - Math.sin(r) * REACH, z = getZ() + Math.cos(r) * REACH;
                level().addParticle(new net.minecraft.core.particles.BlockParticleOption(net.minecraft.core.particles.ParticleTypes.BLOCK, net.minecraft.world.level.block.Blocks.OAK_PLANKS.defaultBlockState()),
                        x + (random.nextDouble() - 0.5) * 1.2, getY() + 1 + random.nextDouble(), z + (random.nextDouble() - 0.5) * 1.2, 0, 0.05, 0);
            }
        }
    }

    @Override
    public void addAdditionalSaveData(CompoundTag t) {
        super.addAdditionalSaveData(t);
        if (owner != null) t.putUUID("ramOwner", owner);
        t.putString("army", army);
        t.putString("mode", mode.name());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag t) {
        super.readAdditionalSaveData(t);
        owner = t.hasUUID("ramOwner") ? t.getUUID("ramOwner") : null;
        army = t.getString("army");
        try { mode = Mode.valueOf(t.getString("mode")); } catch (IllegalArgumentException e) { mode = Mode.STAND; }
    }
}
