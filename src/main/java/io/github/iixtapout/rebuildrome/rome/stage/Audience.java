package io.github.iixtapout.rebuildrome.rome.stage;

import io.github.iixtapout.rebuildrome.core.RRRegistries;
import io.github.iixtapout.rebuildrome.core.RRSounds;
import io.github.iixtapout.rebuildrome.rome.life.Venue;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * All the people on the seats of one building, as a single thing: the server only knows how full it is and in what mood, everybody in
 * it is made up and drawn on the player's side ({@code client/stage/AudienceRenderer}). Two thousand people cost the server nothing.
 */
public final class Audience extends Entity {
    public enum Mood { CALM, CHEER, WAVE, ROAR, GASP }

    private static final EntityDataAccessor<String> PATH = SynchedEntityData.defineId(Audience.class, EntityDataSerializers.STRING);
    /** Height of the building's anchor: the thing itself hangs above the sky, see {@link #of}. */
    private static final EntityDataAccessor<Integer> BASE = SynchedEntityData.defineId(Audience.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> TURNS = SynchedEntityData.defineId(Audience.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> FILL = SynchedEntityData.defineId(Audience.class, EntityDataSerializers.INT);
    /** Mood and a counter, so that the same mood can begin anew. */
    private static final EntityDataAccessor<Integer> MOOD = SynchedEntityData.defineId(Audience.class, EntityDataSerializers.INT);
    /** 1 = in the colours of the four stables of the circus. */
    private static final EntityDataAccessor<Integer> COLOURS = SynchedEntityData.defineId(Audience.class, EntityDataSerializers.INT);

    /** Client: ticks since the mood began, and how full it looks at the moment. */
    public int since;
    public float shown = -1;
    private int left, serial, murmur;
    private Vec3 middle = Vec3.ZERO;
    private long until;

    public Audience(EntityType<? extends Audience> type, Level level) {
        super(type, level);
        noPhysics = true;
        noCulling = true;
        blocksBuilding = false;
    }

    /**
     * It is kept above the sky, because the client leaves out whatever stands in a part of the world it has not yet drawn – and Sodium does
     * not draw what has never been in sight, say the cellar under the seats.
     *
     * @param middle where the noise comes from
     */
    public static Audience of(ServerLevel level, Venue v, Vec3 middle, boolean colours) {
        Audience a = RRRegistries.AUDIENCE.get().create(level);
        if (a == null) return null;
        a.setPos(v.anchor().getX() + 0.5, level.getMaxBuildHeight() + 8, v.anchor().getZ() + 0.5);
        a.entityData.set(BASE, v.anchor().getY());
        a.entityData.set(PATH, v.path());
        a.entityData.set(TURNS, v.turns());
        a.entityData.set(COLOURS, colours ? 1 : 0);
        a.middle = middle;
        a.until = level.getGameTime() + 100;
        level.addFreshEntity(a);
        return a;
    }

    /** People standing in rows in the open. {@code yaw}: where they look. */
    public record Row(Vec3 from, Vec3 to, double step, float yaw) {}

    public static Audience of(ServerLevel level, java.util.List<Row> rows, Vec3 middle) {
        Audience a = RRRegistries.AUDIENCE.get().create(level);
        if (a == null || rows.isEmpty()) return null;
        BlockPos at = BlockPos.containing(rows.getFirst().from);
        a.setPos(at.getX() + 0.5, level.getMaxBuildHeight() + 8, at.getZ() + 0.5);
        a.entityData.set(BASE, at.getY());
        StringBuilder b = new StringBuilder("@");
        for (Row r : rows) b.append(String.format(java.util.Locale.ROOT, "%.1f %.1f %.1f %.1f %.1f %.2f %.0f;", r.from.x - a.getX(), r.from.y, r.from.z - a.getZ(), r.to.x - a.getX(), r.to.z - a.getZ(), r.step, r.yaw));
        a.entityData.set(PATH, b.toString());
        a.middle = middle;
        a.until = level.getGameTime() + 100;
        level.addFreshEntity(a);
        return a;
    }

    /** Where the noise comes from now. */
    public void middle(Vec3 at) { middle = at; }

    /** Has to be called now and then, or everybody goes home. */
    public void keep() { until = level().getGameTime() + 100; }

    public String path() { return entityData.get(PATH); }
    public int base() { return entityData.get(BASE); }
    public int turns() { return entityData.get(TURNS); }
    public boolean colours() { return entityData.get(COLOURS) == 1; }
    public float fill() { return entityData.get(FILL) / 100f; }
    public void fill(double share) { entityData.set(FILL, (int) Math.round(Math.clamp(share, 0, 1) * 100)); }
    public Mood mood() { return Mood.values()[(entityData.get(MOOD) & 7) % Mood.values().length]; }

    /** The crowd is moved; {@code ticks} later it sits down again. */
    public void mood(Mood m, int ticks) {
        if (m.ordinal() < mood().ordinal() && left > 20 && mood() != Mood.GASP) return;       // it is roaring already
        entityData.set(MOOD, m.ordinal() | ++serial << 3);
        left = ticks;
        if (fill() < 0.05) return;
        float v = 0.6f + 0.4f * fill();
        switch (m) {
            case CHEER, WAVE -> sound(RRSounds.CHEER.get(), v, 0.94f + random.nextFloat() * 0.12f);
            case ROAR -> sound(RRSounds.ROAR.get(), 1.2f * v, 0.95f + random.nextFloat() * 0.1f);
            case GASP -> sound(RRSounds.GASP.get(), v, 0.95f + random.nextFloat() * 0.1f);
            default -> { }
        }
    }

    private void sound(SoundEvent s, float volume, float pitch) { level().playSound(null, middle.x, middle.y + 6, middle.z, s, SoundSource.AMBIENT, volume, pitch); }

    @Override
    public void tick() {
        since++;
        if (level().isClientSide) {
            shown = shown < 0 ? fill() : shown + net.minecraft.util.Mth.clamp(fill() - shown, -0.004f, 0.004f);
            return;
        }
        if (level().getGameTime() > until) { discard(); return; }
        if (left > 0 && --left == 0) entityData.set(MOOD, ++serial << 3);
        if (fill() > 0.04 && --murmur <= 0) {
            murmur = 112;                                                // the sound lasts six seconds and runs into the next one
            sound(RRSounds.MURMUR.get(), 0.25f + 0.65f * fill(), 0.96f + random.nextFloat() * 0.08f);
        }
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (MOOD.equals(key)) since = 0;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder b) {
        b.define(PATH, "");
        b.define(BASE, 0);
        b.define(TURNS, 0);
        b.define(FILL, 0);
        b.define(MOOD, 0);
        b.define(COLOURS, 0);
    }

    @Override public boolean shouldRenderAtSqrDistance(double d) { return d < 260 * 260; }
    @Override public AABB getBoundingBoxForCulling() { return getBoundingBox().inflate(120, 600, 120); }
    @Override public boolean isPickable() { return false; }
    @Override public boolean isPushable() { return false; }
    @Override public boolean isIgnoringBlockTriggers() { return true; }
    @Override public boolean shouldBeSaved() { return false; }
    @Override protected void readAdditionalSaveData(CompoundTag t) {}
    @Override protected void addAdditionalSaveData(CompoundTag t) {}
}
